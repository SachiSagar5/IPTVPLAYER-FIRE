package com.example.data.network

import androidx.compose.runtime.Immutable
import com.example.data.stalker.StalkerPortalClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.net.URI
import java.net.URLDecoder
import java.security.MessageDigest
import java.security.SecureRandom

@Immutable
data class PhoneSyncedMacCredentials(
    val name: String,
    val portalUrl: String,
    val macAddress: String,
    val serialNumber: String,
    val deviceId1: String,
    val deviceId2: String,
    val autoConnect: Boolean
)

@Immutable
data class QrSyncSessionState(
    val isVisible: Boolean = false,
    val isRunning: Boolean = false,
    val pairingUrl: String = "",
    val localIp: String = "",
    val port: Int = 0,
    val isLoopbackFallback: Boolean = false,
    val syncedCredentials: PhoneSyncedMacCredentials? = null,
    val errorMessage: String? = null
)

/**
 * Lightweight, zero-dependency local Wi-Fi HTTP companion server for QR-code phone pairing.
 *
 * When open, StreamFlix hosts a mobile-optimized credential entry page protected by a
 * single-session cryptographic token. Scanning the QR code on a phone on the same Wi-Fi
 * opens the form in the phone's browser and syncs MAC / Stalker credentials directly to the TV app.
 */
class PhoneCredentialSyncServer {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val secureRandom = SecureRandom()

    private val _state = MutableStateFlow(QrSyncSessionState())
    val state: StateFlow<QrSyncSessionState> = _state.asStateFlow()

    @Volatile
    private var serverSocket: ServerSocket? = null

    @Volatile
    private var acceptJob: Job? = null

    @Volatile
    private var activeToken: String = ""

    @Volatile
    private var onCredentialsReceived: ((PhoneSyncedMacCredentials) -> Unit)? = null

    fun start(onReceived: (PhoneSyncedMacCredentials) -> Unit) {
        stopInternal(hideDialog = false)
        onCredentialsReceived = onReceived

        val token = generateSessionToken()
        activeToken = token

        acceptJob = scope.launch {
            try {
                val socket = openServerSocket()
                serverSocket = socket
                val port = socket.localPort
                val (ip, isLoopback) = detectBestLanIpAddress()
                val pairingUrl = "http://$ip:$port/?t=$token"

                _state.value = QrSyncSessionState(
                    isVisible = true,
                    isRunning = true,
                    pairingUrl = pairingUrl,
                    localIp = ip,
                    port = port,
                    isLoopbackFallback = isLoopback,
                    syncedCredentials = null,
                    errorMessage = null
                )

                while (isActive && !socket.isClosed) {
                    val client = try {
                        socket.accept()
                    } catch (_: Exception) {
                        break
                    }
                    launch {
                        handleClient(client, token)
                    }
                }
            } catch (e: Exception) {
                _state.value = QrSyncSessionState(
                    isVisible = true,
                    isRunning = false,
                    errorMessage = "Could not start local QR sync server: ${e.localizedMessage ?: "Network unavailable"}"
                )
            }
        }
    }

    fun stop() {
        stopInternal(hideDialog = true)
    }

    private fun stopInternal(hideDialog: Boolean) {
        activeToken = ""
        onCredentialsReceived = null
        acceptJob?.cancel()
        acceptJob = null
        runCatching { serverSocket?.close() }
        serverSocket = null
        if (hideDialog) {
            _state.value = QrSyncSessionState(isVisible = false, isRunning = false)
        }
    }

    private fun openServerSocket(): ServerSocket {
        return try {
            ServerSocket(PREFERRED_PORT).apply { reuseAddress = true }
        } catch (_: Exception) {
            ServerSocket(0).apply { reuseAddress = true }
        }
    }

    private fun handleClient(client: Socket, expectedToken: String) {
        client.use { socket ->
            socket.soTimeout = SOCKET_TIMEOUT_MS
            val input = BufferedInputStream(socket.getInputStream())
            val output = socket.getOutputStream()

            val request = parseHttpRequest(input) ?: run {
                writeHtmlResponse(output, 400, "Bad Request", renderErrorPage("Invalid request."))
                return
            }

            val path = request.path
            val queryParams = parseFormOrQuery(request.queryString)

            when {
                request.method == "GET" && (path == "/" || path.isEmpty()) -> {
                    val providedToken = queryParams["t"].orEmpty()
                    if (!constantTimeEquals(providedToken, expectedToken)) {
                        writeHtmlResponse(
                            output,
                            403,
                            "Forbidden",
                            renderErrorPage("Invalid or expired QR pairing session. Please scan the latest QR code on your TV.")
                        )
                        return
                    }
                    writeHtmlResponse(
                        output,
                        200,
                        "OK",
                        renderCredentialFormHtml(token = expectedToken)
                    )
                }

                request.method == "POST" && path == "/submit" -> {
                    val formParams = parseFormOrQuery(request.body)
                    val providedToken = formParams["token"].orEmpty().ifBlank { queryParams["t"].orEmpty() }
                    if (!constantTimeEquals(providedToken, expectedToken)) {
                        writeHtmlResponse(
                            output,
                            403,
                            "Forbidden",
                            renderErrorPage("Session expired. Please scan the QR code on StreamFlix again.")
                        )
                        return
                    }

                    val name = formParams["name"].orEmpty().trim().take(80)
                    val portalUrl = formParams["portal_url"].orEmpty().trim().take(512)
                    val rawMac = formParams["mac_address"].orEmpty().trim().take(32)
                    val serial = formParams["serial_number"].orEmpty().trim().uppercase().take(64)
                    val deviceId1 = formParams["device_id1"].orEmpty().trim().uppercase().take(128)
                    val deviceId2 = formParams["device_id2"].orEmpty().trim().uppercase().take(128)
                    val autoConnect = formParams["auto_connect"] == "1"

                    val normalizedMac = StalkerPortalClient.normalizeMac(rawMac)
                    val validationError = validateSubmission(portalUrl, normalizedMac)
                    if (validationError != null) {
                        writeHtmlResponse(
                            output,
                            400,
                            "Bad Request",
                            renderCredentialFormHtml(
                                token = expectedToken,
                                errorBanner = validationError,
                                name = name,
                                portalUrl = portalUrl,
                                macAddress = rawMac,
                                serialNumber = serial,
                                deviceId1 = deviceId1,
                                deviceId2 = deviceId2,
                                autoConnect = autoConnect
                            )
                        )
                        return
                    }

                    val synced = PhoneSyncedMacCredentials(
                        name = name,
                        portalUrl = portalUrl,
                        macAddress = normalizedMac,
                        serialNumber = serial,
                        deviceId1 = deviceId1,
                        deviceId2 = deviceId2.ifBlank { deviceId1 },
                        autoConnect = autoConnect
                    )

                    _state.value = _state.value.copy(
                        isRunning = false,
                        syncedCredentials = synced,
                        errorMessage = null
                    )

                    writeHtmlResponse(
                        output,
                        200,
                        "OK",
                        renderSuccessPage(synced)
                    )

                    val callback = onCredentialsReceived
                    onCredentialsReceived = null
                    activeToken = ""
                    callback?.invoke(synced)

                    // Allow the mobile browser to finish reading the confirmation response before closing socket
                    scope.launch {
                        delay(1200L)
                        runCatching { serverSocket?.close() }
                        serverSocket = null
                    }
                }

                else -> {
                    writeHtmlResponse(
                        output,
                        404,
                        "Not Found",
                        renderErrorPage("Page not found. Scan the QR code shown in StreamFlix.")
                    )
                }
            }
        }
    }

    private fun validateSubmission(portalUrl: String, normalizedMac: String): String? {
        if (portalUrl.isBlank()) {
            return "Please enter your Stalker / MAC Portal URL."
        }
        val parsedUri = runCatching { URI(portalUrl) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase().orEmpty()
        if (scheme != "http" && scheme != "https" || parsedUri?.host.isNullOrBlank()) {
            return "Portal URL must be a valid http:// or https:// web address."
        }
        if (!StalkerPortalClient.isValidMac(normalizedMac)) {
            return "Please enter a valid MAC address (for example 00:1A:79:12:34:56)."
        }
        return null
    }

    private data class ParsedHttpRequest(
        val method: String,
        val path: String,
        val queryString: String,
        val headers: Map<String, String>,
        val body: String
    )

    private fun parseHttpRequest(input: BufferedInputStream): ParsedHttpRequest? {
        val headerBytes = ByteArrayOutputStream()
        var prev3 = 0
        var prev2 = 0
        var prev1 = 0
        var count = 0
        var foundEnd = false

        while (count < MAX_HEADER_BYTES) {
            val b = input.read()
            if (b == -1) break
            headerBytes.write(b)
            count++
            if (prev3 == '\r'.code && prev2 == '\n'.code && prev1 == '\r'.code && b == '\n'.code) {
                foundEnd = true
                break
            }
            prev3 = prev2
            prev2 = prev1
            prev1 = b
        }
        if (!foundEnd) return null

        val headerText = headerBytes.toString(Charsets.UTF_8.name())
        val lines = headerText.split("\r\n").filter { it.isNotEmpty() }
        if (lines.isEmpty()) return null

        val requestLineParts = lines[0].split(" ")
        if (requestLineParts.size < 2) return null

        val method = requestLineParts[0].uppercase()
        val rawTarget = requestLineParts[1]
        val qIdx = rawTarget.indexOf('?')
        val path = if (qIdx >= 0) rawTarget.substring(0, qIdx) else rawTarget
        val queryString = if (qIdx >= 0) rawTarget.substring(qIdx + 1) else ""

        val headers = LinkedHashMap<String, String>()
        for (i in 1 until lines.size) {
            val colon = lines[i].indexOf(':')
            if (colon > 0) {
                headers[lines[i].substring(0, colon).trim().lowercase()] =
                    lines[i].substring(colon + 1).trim()
            }
        }

        val contentLength = headers["content-length"]?.toIntOrNull()?.coerceIn(0, MAX_BODY_BYTES) ?: 0
        val body = if (contentLength > 0) {
            val buf = ByteArray(contentLength)
            var readTotal = 0
            while (readTotal < contentLength) {
                val n = input.read(buf, readTotal, contentLength - readTotal)
                if (n <= 0) break
                readTotal += n
            }
            String(buf, 0, readTotal, Charsets.UTF_8)
        } else {
            ""
        }

        return ParsedHttpRequest(
            method = method,
            path = path,
            queryString = queryString,
            headers = headers,
            body = body
        )
    }

    private fun writeHtmlResponse(
        output: java.io.OutputStream,
        statusCode: Int,
        statusText: String,
        htmlBody: String
    ) {
        val bodyBytes = htmlBody.toByteArray(Charsets.UTF_8)
        val headers = buildString {
            append("HTTP/1.1 ").append(statusCode).append(" ").append(statusText).append("\r\n")
            append("Content-Type: text/html; charset=utf-8\r\n")
            append("Content-Length: ").append(bodyBytes.size).append("\r\n")
            append("Cache-Control: no-store, no-cache, must-revalidate\r\n")
            append("X-Content-Type-Options: nosniff\r\n")
            append("X-Frame-Options: DENY\r\n")
            append("Content-Security-Policy: default-src 'none'; style-src 'unsafe-inline'; script-src 'unsafe-inline'; form-action 'self'\r\n")
            append("Connection: close\r\n\r\n")
        }.toByteArray(Charsets.UTF_8)

        output.write(headers)
        output.write(bodyBytes)
        output.flush()
    }

    private fun generateSessionToken(): String {
        val bytes = ByteArray(16)
        secureRandom.nextBytes(bytes)
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun constantTimeEquals(a: String, b: String): Boolean {
        if (a.isEmpty() || b.isEmpty()) return false
        return MessageDigest.isEqual(a.toByteArray(Charsets.UTF_8), b.toByteArray(Charsets.UTF_8))
    }

    private fun renderCredentialFormHtml(
        token: String,
        errorBanner: String? = null,
        name: String = "",
        portalUrl: String = "",
        macAddress: String = "00:1A:79:",
        serialNumber: String = "",
        deviceId1: String = "",
        deviceId2: String = "",
        autoConnect: Boolean = true
    ): String {
        val errorHtml = if (!errorBanner.isNullOrBlank()) {
            """<div class="error-box">${escapeHtml(errorBanner)}</div>"""
        } else {
            ""
        }
        val checkedAttr = if (autoConnect) "checked" else ""

        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1, maximum-scale=1" />
  <title>StreamFlix · MAC Portal Phone Sync</title>
  <style>
    * { box-sizing: border-box; }
    body {
      margin: 0;
      padding: 20px 16px 40px;
      background: #0F0F0F;
      color: #FFFFFF;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      line-height: 1.45;
    }
    .container {
      max-width: 480px;
      margin: 0 auto;
      background: #181818;
      border: 1px solid #2D2D2D;
      border-radius: 16px;
      padding: 22px 20px;
      box-shadow: 0 18px 42px rgba(0, 0, 0, 0.55);
    }
    .brand {
      color: #E50914;
      font-weight: 900;
      font-size: 22px;
      letter-spacing: 2px;
      margin-bottom: 4px;
    }
    h1 {
      margin: 0 0 6px;
      font-size: 20px;
      font-weight: 700;
    }
    .subtitle {
      margin: 0 0 18px;
      color: #B3B3B3;
      font-size: 13px;
    }
    .error-box {
      background: rgba(229, 9, 20, 0.16);
      border: 1px solid #E50914;
      color: #FFD6D9;
      padding: 10px 12px;
      border-radius: 10px;
      font-size: 13px;
      margin-bottom: 14px;
    }
    label {
      display: block;
      font-size: 12px;
      font-weight: 600;
      color: #D4D4D4;
      margin: 12px 0 6px;
    }
    input[type="text"], input[type="url"] {
      width: 100%;
      padding: 13px 14px;
      background: #0D0D0D;
      border: 1px solid #353535;
      border-radius: 10px;
      color: #FFFFFF;
      font-size: 16px;
      outline: none;
    }
    input:focus {
      border-color: #E50914;
    }
    .row {
      display: flex;
      gap: 8px;
      align-items: center;
    }
    .row input { flex: 1; }
    .mini-btn {
      background: #272727;
      border: 1px solid #3F3F3F;
      color: #FFFFFF;
      border-radius: 10px;
      padding: 13px 12px;
      font-size: 13px;
      font-weight: 600;
      white-space: nowrap;
      cursor: pointer;
    }
    .check-row {
      display: flex;
      align-items: center;
      gap: 10px;
      margin: 16px 0 18px;
      font-size: 14px;
      color: #E6E6E6;
    }
    .check-row input {
      width: 20px;
      height: 20px;
      accent-color: #E50914;
    }
    .submit-btn {
      width: 100%;
      padding: 15px;
      border: none;
      border-radius: 10px;
      background: #E50914;
      color: #FFFFFF;
      font-size: 16px;
      font-weight: 700;
      cursor: pointer;
    }
    .hint {
      margin-top: 12px;
      font-size: 12px;
      color: #888888;
      text-align: center;
    }
  </style>
</head>
<body>
  <div class="container">
    <div class="brand">STREAMFLIX</div>
    <h1>Sync MAC Portal to TV</h1>
    <p class="subtitle">Paste or type your Stalker / MAG portal details below. They will transfer directly over your local Wi-Fi.</p>
    $errorHtml
    <form method="POST" action="/submit">
      <input type="hidden" name="token" value="${escapeHtml(token)}" />

      <label for="name">Portal Name (Optional)</label>
      <input id="name" name="name" type="text" value="${escapeHtml(name)}" placeholder="e.g. Living Room Stalker TV" />

      <label for="portal_url">Stalker / MAC Portal URL *</label>
      <input id="portal_url" name="portal_url" type="url" required value="${escapeHtml(portalUrl)}" placeholder="http://portal.example.com/stalker_portal/server/load.php" />

      <label for="mac_address">MAG MAC Address *</label>
      <div class="row">
        <input id="mac_address" name="mac_address" type="text" required value="${escapeHtml(macAddress)}" placeholder="00:1A:79:XX:XX:XX" autocapitalize="characters" />
        <button type="button" class="mini-btn" onclick="genMac()">Random</button>
      </div>

      <label for="serial_number">Serial Number / SN (Optional)</label>
      <input id="serial_number" name="serial_number" type="text" value="${escapeHtml(serialNumber)}" placeholder="Leave blank to auto-derive" autocapitalize="characters" />

      <label for="device_id1">Device ID 1 (Optional)</label>
      <input id="device_id1" name="device_id1" type="text" value="${escapeHtml(deviceId1)}" placeholder="64-character hex Device ID 1" autocapitalize="characters" />

      <label for="device_id2">Device ID 2 (Optional)</label>
      <div class="row">
        <input id="device_id2" name="device_id2" type="text" value="${escapeHtml(deviceId2)}" placeholder="Defaults to Device ID 1" autocapitalize="characters" />
        <button type="button" class="mini-btn" onclick="copyDev1()">Same</button>
      </div>

      <label class="check-row">
        <input type="checkbox" name="auto_connect" value="1" $checkedAttr />
        <span>Connect portal immediately on StreamFlix</span>
      </label>

      <button type="submit" class="submit-btn">Sync Credentials to App</button>
    </form>
    <div class="hint">Local Wi-Fi session · Credentials never leave your network</div>
  </div>
  <script>
    function genMac() {
      var h = function() { return Math.floor(Math.random() * 256).toString(16).padStart(2, '0').toUpperCase(); };
      document.getElementById('mac_address').value = '00:1A:79:' + h() + ':' + h() + ':' + h();
    }
    function copyDev1() {
      document.getElementById('device_id2').value = document.getElementById('device_id1').value;
    }
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun renderSuccessPage(creds: PhoneSyncedMacCredentials): String {
        val actionMsg = if (creds.autoConnect) {
            "StreamFlix is now authenticating and syncing your Live TV, Movies, and Series."
        } else {
            "Your credentials have been filled into the Stalker Portal form on StreamFlix."
        }
        return """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>Synced to StreamFlix</title>
  <style>
    body {
      margin: 0;
      padding: 36px 18px;
      background: #0F0F0F;
      color: #FFFFFF;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      text-align: center;
    }
    .card {
      max-width: 440px;
      margin: 0 auto;
      background: #181818;
      border: 1px solid #2D2D2D;
      border-radius: 16px;
      padding: 28px 22px;
    }
    .check {
      width: 58px;
      height: 58px;
      border-radius: 50%;
      background: rgba(70, 211, 105, 0.16);
      color: #46D369;
      font-size: 30px;
      line-height: 58px;
      margin: 0 auto 14px;
    }
    h1 { margin: 0 0 8px; font-size: 22px; }
    p { color: #B3B3B3; font-size: 14px; margin: 0 0 14px; }
    .meta {
      background: #0E0E0E;
      border: 1px solid #2A2A2A;
      border-radius: 10px;
      padding: 12px;
      font-size: 13px;
      color: #E0E0E0;
      word-break: break-all;
      text-align: left;
    }
  </style>
</head>
<body>
  <div class="card">
    <div class="check">&#10003;</div>
    <h1>Synced to StreamFlix!</h1>
    <p>${escapeHtml(actionMsg)}</p>
    <div class="meta">
      <div><strong>Portal:</strong> ${escapeHtml(creds.portalUrl)}</div>
      <div style="margin-top:6px;"><strong>MAC:</strong> ${escapeHtml(creds.macAddress)}</div>
    </div>
    <p style="margin-top:16px;font-size:12px;">You can now close this browser tab.</p>
  </div>
</body>
</html>
        """.trimIndent()
    }

    private fun renderErrorPage(message: String): String = """
<!DOCTYPE html>
<html lang="en">
<head>
  <meta charset="utf-8" />
  <meta name="viewport" content="width=device-width, initial-scale=1" />
  <title>StreamFlix Pairing</title>
  <style>
    body {
      margin: 0;
      padding: 36px 18px;
      background: #0F0F0F;
      color: #FFFFFF;
      font-family: -apple-system, BlinkMacSystemFont, "Segoe UI", Roboto, sans-serif;
      text-align: center;
    }
    .card {
      max-width: 420px;
      margin: 0 auto;
      background: #181818;
      border: 1px solid #E50914;
      border-radius: 14px;
      padding: 24px 20px;
    }
    h1 { color: #E50914; margin: 0 0 10px; font-size: 20px; }
    p { color: #CCCCCC; font-size: 14px; margin: 0; }
  </style>
</head>
<body>
  <div class="card">
    <h1>Pairing Notice</h1>
    <p>${escapeHtml(message)}</p>
  </div>
</body>
</html>
    """.trimIndent()

    companion object {
        private const val PREFERRED_PORT = 8765
        private const val SOCKET_TIMEOUT_MS = 10_000
        private const val MAX_HEADER_BYTES = 8_192
        private const val MAX_BODY_BYTES = 16_384

        fun parseFormOrQuery(encoded: String): Map<String, String> {
            if (encoded.isBlank()) return emptyMap()
            val result = LinkedHashMap<String, String>()
            for (pair in encoded.split('&')) {
                if (pair.isBlank()) continue
                val eq = pair.indexOf('=')
                val rawKey = if (eq >= 0) pair.substring(0, eq) else pair
                val rawVal = if (eq >= 0) pair.substring(eq + 1) else ""
                val key = runCatching { URLDecoder.decode(rawKey, "UTF-8") }.getOrDefault(rawKey)
                val value = runCatching { URLDecoder.decode(rawVal, "UTF-8") }.getOrDefault(rawVal)
                if (key.isNotEmpty()) {
                    result[key] = value
                }
            }
            return result
        }

        fun escapeHtml(input: String): String = buildString(input.length) {
            for (ch in input) {
                when (ch) {
                    '&' -> append("&amp;")
                    '<' -> append("&lt;")
                    '>' -> append("&gt;")
                    '"' -> append("&quot;")
                    '\'' -> append("&#39;")
                    else -> append(ch)
                }
            }
        }

        fun detectBestLanIpAddress(): Pair<String, Boolean> {
            var fallbackIp: String? = null
            runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces() ?: return@runCatching
                while (interfaces.hasMoreElements()) {
                    val iface = interfaces.nextElement()
                    if (!iface.isUp || iface.isLoopback || iface.isVirtual) continue
                    val name = iface.name.lowercase()
                    val preferredInterface = name.startsWith("wlan") || name.startsWith("eth") || name.startsWith("en")
                    val addresses = iface.inetAddresses
                    while (addresses.hasMoreElements()) {
                        val addr = addresses.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            val hostAddr = addr.hostAddress ?: continue
                            if (addr.isSiteLocalAddress && preferredInterface) {
                                return hostAddr to false
                            }
                            if (addr.isSiteLocalAddress && fallbackIp == null) {
                                fallbackIp = hostAddr
                            } else if (fallbackIp == null) {
                                fallbackIp = hostAddr
                            }
                        }
                    }
                }
            }
            return if (fallbackIp != null) {
                fallbackIp!! to false
            } else {
                "127.0.0.1" to true
            }
        }
    }
}
