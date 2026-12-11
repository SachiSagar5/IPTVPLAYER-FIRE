package com.example.data.network

import androidx.compose.runtime.Immutable
import com.example.data.parser.CredentialAutoDetector
import com.example.data.parser.DetectedCredentials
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
    val autoConnect: Boolean,
    val m3uUrl: String = ""
) {
    val isM3uLink: Boolean
        get() = m3uUrl.isNotBlank() && macAddress.isBlank()
}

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

                    val rawSmartPaste = formParams["smart_paste"].orEmpty().trim().take(8_192)
                    var name = formParams["name"].orEmpty().trim().take(80)
                    var portalUrl = formParams["portal_url"].orEmpty().trim().take(512)
                    var rawMac = formParams["mac_address"].orEmpty().trim().take(32)
                    var serial = formParams["serial_number"].orEmpty().trim().uppercase().take(64)
                    var deviceId1 = formParams["device_id1"].orEmpty().trim().uppercase().take(128)
                    var deviceId2 = formParams["device_id2"].orEmpty().trim().uppercase().take(128)
                    var m3uUrl = formParams["m3u_url"].orEmpty().trim().take(1024)
                    val autoConnect = formParams["auto_connect"] == "1"

                    // Server-side Auto-Detect: fill missing primary AND advanced fields (SN, Device ID 1 & 2) from Smart Paste
                    if (rawSmartPaste.isNotBlank()) {
                        when (val detected = CredentialAutoDetector.detect(rawSmartPaste)) {
                            is DetectedCredentials.StalkerPortal -> {
                                if (name.isBlank()) name = detected.name
                                if (portalUrl.isBlank()) portalUrl = detected.portalUrl
                                if (rawMac.isBlank() || rawMac == "00:1A:79:") rawMac = detected.macAddress
                                if (serial.isBlank()) serial = detected.serialNumber
                                if (deviceId1.isBlank()) deviceId1 = detected.deviceId1
                                if (deviceId2.isBlank()) deviceId2 = detected.deviceId2
                            }
                            is DetectedCredentials.M3uLink -> {
                                if (portalUrl.isBlank() && m3uUrl.isBlank()) {
                                    if (name.isBlank()) name = detected.name
                                    m3uUrl = detected.m3uUrl
                                    rawMac = ""
                                }
                            }
                            is DetectedCredentials.Incomplete -> {
                                if (serial.isBlank()) serial = detected.detectedSerial
                                if (deviceId1.isBlank()) deviceId1 = detected.detectedDeviceId1
                                if (deviceId2.isBlank()) deviceId2 = detected.detectedDeviceId2
                            }
                            else -> Unit
                        }
                    }

                    val isM3uSubmission = m3uUrl.isNotBlank() && (portalUrl.isBlank() || !StalkerPortalClient.isValidMac(StalkerPortalClient.normalizeMac(rawMac)))
                    val normalizedMac = if (isM3uSubmission) "" else StalkerPortalClient.normalizeMac(rawMac)
                    val validationError = if (isM3uSubmission) {
                        validateM3uSubmission(m3uUrl)
                    } else {
                        validateSubmission(portalUrl, normalizedMac)
                    }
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
                                m3uUrl = m3uUrl,
                                smartPaste = rawSmartPaste,
                                autoConnect = autoConnect
                            )
                        )
                        return
                    }

                    val synced = if (isM3uSubmission) {
                        PhoneSyncedMacCredentials(
                            name = name,
                            portalUrl = "",
                            macAddress = "",
                            serialNumber = "",
                            deviceId1 = "",
                            deviceId2 = "",
                            autoConnect = autoConnect,
                            m3uUrl = m3uUrl
                        )
                    } else {
                        PhoneSyncedMacCredentials(
                            name = name,
                            portalUrl = portalUrl,
                            macAddress = normalizedMac,
                            serialNumber = serial,
                            deviceId1 = deviceId1,
                            deviceId2 = deviceId2.ifBlank { deviceId1 },
                            autoConnect = autoConnect,
                            m3uUrl = ""
                        )
                    }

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

    private fun validateM3uSubmission(m3uUrl: String): String? {
        val parsedUri = runCatching { URI(m3uUrl) }.getOrNull()
        val scheme = parsedUri?.scheme?.lowercase().orEmpty()
        if ((scheme != "http" && scheme != "https") || parsedUri?.host.isNullOrBlank()) {
            return "M3U link must be a valid http:// or https:// URL."
        }
        return null
    }

    private fun validateSubmission(portalUrl: String, normalizedMac: String): String? {
        if (portalUrl.isBlank()) {
            return "Please paste credentials in Auto-Detect or enter your Portal URL."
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
        macAddress: String = "",
        serialNumber: String = "",
        deviceId1: String = "",
        deviceId2: String = "",
        m3uUrl: String = "",
        smartPaste: String = "",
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
    input[type="text"], input[type="url"], textarea {
      width: 100%;
      padding: 13px 14px;
      background: #0D0D0D;
      border: 1px solid #353535;
      border-radius: 10px;
      color: #FFFFFF;
      font-size: 15px;
      font-family: inherit;
      outline: none;
    }
    input:focus, textarea:focus {
      border-color: #E50914;
    }
    .detect-box {
      background: rgba(229, 9, 20, 0.08);
      border: 1px solid rgba(229, 9, 20, 0.45);
      border-radius: 12px;
      padding: 12px;
      margin-bottom: 14px;
    }
    .detect-badge {
      display: none;
      margin-top: 8px;
      font-size: 12px;
      font-weight: 700;
      color: #46D369;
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
    <p class="subtitle">Paste raw provider text into Auto-Detect below (works for both M3U links and Stalker MAC portals), or enter fields manually.</p>
    $errorHtml
    <form method="POST" action="/submit">
      <input type="hidden" name="token" value="${escapeHtml(token)}" />

      <div class="detect-box">
        <label for="smart_paste" style="margin-top:0;color:#FFFFFF;">Auto-Detect Paste Box (M3U / Xtream / Stalker MAC)</label>
        <textarea id="smart_paste" name="smart_paste" rows="3" placeholder="Paste any M3U link, Xtream credentials, or Stalker Portal + MAC text here..." oninput="autoDetect(this.value)">${escapeHtml(smartPaste)}</textarea>
        <div id="detect_badge" class="detect-badge"></div>
      </div>

      <label for="name">Portal / Playlist Name (Optional)</label>
      <input id="name" name="name" type="text" value="${escapeHtml(name)}" placeholder="e.g. Living Room IPTV" />

      <label for="m3u_url">M3U Playlist Link (Auto-filled if M3U / Xtream pasted)</label>
      <input id="m3u_url" name="m3u_url" type="url" value="${escapeHtml(m3uUrl)}" placeholder="https://provider.example.com/playlist.m3u8" />

      <label for="portal_url">Stalker / MAC Portal URL</label>
      <input id="portal_url" name="portal_url" type="url" value="${escapeHtml(portalUrl)}" placeholder="http://portal.example.com/stalker_portal/server/load.php" />

      <label for="mac_address">MAG MAC Address</label>
      <div class="row">
        <input id="mac_address" name="mac_address" type="text" value="${escapeHtml(macAddress)}" placeholder="00:1A:79:XX:XX:XX" autocapitalize="characters" />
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
        <span>Connect immediately on StreamFlix</span>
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
    function autoDetect(text) {
      var badge = document.getElementById('detect_badge');
      if (!text) { badge.style.display = 'none'; return; }
      text = text.replace(/[\u200B-\u200F\u202A-\u202E\u2060\u2066-\u2069\uFEFF]/g, '').replace(/\u00A0/g, ' ').replace(/\uFF1A/g, ':');
      if (!text.trim()) { badge.style.display = 'none'; return; }
      var rawUrls = text.match(/https?:\/\/[^\s<>"'`)\]*|]+/gi) || [];
      var urls = rawUrls.map(function(u) {
        u = u.replace(/[,.;)\]}>"'`*_~|:]+$/, '');
        u = u.replace(/(?:\bmac(?:[_\s.-]*(?:address|addr))?[:=\-\s]*)?\b(?:[0-9a-f]{2}[:-]){5}[0-9a-f]{2}\b.*$/i, '').replace(/[,.;|:\-]+$/, '');
        return u;
      }).filter(function(u) { return /^https?:\/\/[^/\s]+/i.test(u); });
      var socialRe = /^https?:\/\/(?:www\.)?(?:t\.me|telegram\.me|telegram\.org|wa\.me|whatsapp\.com|discord\.gg|discord\.com|youtube\.com|youtu\.be|facebook\.com|instagram\.com|twitter\.com|x\.com)(?:\/|$)/i;
      var nonSocialUrls = urls.filter(function(u) { return !socialRe.test(u); });
      var bestUrl = (nonSocialUrls.find(function(u) { return /\/c(?:\/|$|\?)|stalker_portal|portal\.php|load\.php/i.test(u); }) || nonSocialUrls[0] || urls[0] || '');
      var macMatch = text.match(/\b(?:[0-9a-f]{2}[ \t]*[:\-][ \t]*){5}[0-9a-f]{2}\b/i) || text.match(/\b(?:[0-9a-f]{2}\.){5}[0-9a-f]{2}\b/i);
      var noUrl = text.replace(/https?:\/\/[^\s<>"'`)\]*|]+/gi, ' ');
      var inlineSep = '["\'`* \\t]*(?:[:=\\-–—|•➤➔➜»]+|->|=>)["\'`* \\t]*';
      var nextLineSep = '["\'`* \\t]*[:=]?[ \\t"\'`*]*\\r?\\n[ \\t"\'`*]*';
      var sep = '(?:' + inlineSep + '|' + nextLineSep + ')';
      var dateRe = /^(?:\d{4}[-_]\d{1,2}[-_]\d{1,2}|\d{1,2}[-_]\d{1,2}[-_]\d{2,4})$/;
      var hyphenMacRe = /^(?:[0-9a-f]{2}-){5}[0-9a-f]{2}$/i;
      var badWords = { NUMBER:1, ADDRESS:1, PORTAL:1, STALKER:1, DEVICE:1, SERIAL:1, ACTIVE:1, EXPIRED:1, EXPIRES:1, EXPIRY:1, EXPIRE:1, VALID:1, STATUS:1 };
      function cleanCred(v, minLen) {
        if (!v) return '';
        var c = v.trim().replace(/^["'`*,;]+|["'`*,;]+$/g, '').toUpperCase();
        if (c.length < minLen || !/\d/.test(c) || badWords[c] || dateRe.test(c) || hyphenMacRe.test(c)) return '';
        return c;
      }
      var snRe = new RegExp('(?:\\b(?:stb|mag|box)[_ \\t.-]*)?(?:\\bserial(?:[_ \\t.-]*(?:number|no\\.?|num|#))?|\\bs[./]n\\.?|\\bsn#?)' + sep + '([a-z0-9][a-z0-9\\-_]{5,39})(?![ \\t]*[:=])\\b', 'i');
      var dev1Re = new RegExp('(?:\\b(?:device|dev)(?:[_ \\t.-]*id)?[_ \\t.#-]*1|\\bdid[_ \\t.#-]*1|\\bid[_ \\t.#-]*1)' + sep + '([a-z0-9][a-z0-9\\-_]{7,127})(?![ \\t]*[:=])\\b', 'i');
      var dev2Re = new RegExp('(?:\\b(?:device|dev)(?:[_ \\t.-]*id)?[_ \\t.#-]*2|\\bdid[_ \\t.#-]*2|\\bid[_ \\t.#-]*2)' + sep + '([a-z0-9][a-z0-9\\-_]{7,127})(?![ \\t]*[:=])\\b', 'i');
      var genDevRe = new RegExp('(?:\\b(?:device|dev)[_ \\t.-]*id|\\bdid|\\bhwid)(?![_ \\t.#-]*[12])' + sep + '([a-z0-9][a-z0-9\\-_]{7,127})(?![ \\t]*[:=])\\b', 'gi');
      var snMatch = text.match(snRe);
      var dev1Match = text.match(dev1Re);
      var dev2Match = text.match(dev2Re);
      var dev1 = cleanCred(dev1Match ? dev1Match[1] : '', 8);
      var dev2 = cleanCred(dev2Match ? dev2Match[1] : '', 8);
      var genList = [];
      var gm;
      while ((gm = genDevRe.exec(text)) !== null) {
        var cleanedGen = cleanCred(gm[1], 8);
        if (cleanedGen) genList.push(cleanedGen);
      }
      if (!dev1 && genList.length > 0) dev1 = genList[0];
      if (!dev2 && genList.length > 1) dev2 = genList[1];
      var hexes = noUrl.match(/^[ \t"'`*]*[0-9a-f]{32,64}[ \t"'`*,;]*$/gim) || [];
      hexes = hexes.map(function(h) { return cleanCred(h, 32); }).filter(Boolean);
      if (!dev1 && hexes.length > 0) dev1 = hexes[0];
      if (!dev2 && hexes.length > 1 && hexes[1] !== dev1) dev2 = hexes[1];
      if (dev1 && !dev2) dev2 = dev1;
      var sn = cleanCred(snMatch ? snMatch[1] : '', 6);
      if (!sn) {
        var compactMac = macMatch ? macMatch[0].replace(/[^0-9a-f]/gi, '').toUpperCase() : '';
        var magLines = (noUrl.match(/^[ \t"'`*]*[0-9a-f]{12,16}[ \t"'`*,;]*$/gim) || []);
        var magSn = magLines.map(function(t) { return cleanCred(t, 12); }).find(function(u) {
          return u && u !== compactMac && u !== dev1 && u !== dev2 && /\d/.test(u) && /[A-F]/.test(u);
        });
        if (magSn) sn = magSn;
      }
      var userMatch = text.match(/(?:username|user(?:[ \t]*name)?|login)[ \t]*[:=\-➤➔»]+[ \t]*([^\s,;"']+)/i);
      var passMatch = text.match(/(?:password|pass(?:word)?|pwd)[ \t]*[:=\-➤➔»]+[ \t]*([^\s,;"']+)/i);

      if (macMatch && bestUrl) {
        var mac = macMatch[0].replace(/[ \t]+/g, '').replace(/[-.]/g, ':').toUpperCase();
        document.getElementById('portal_url').value = bestUrl;
        document.getElementById('mac_address').value = mac;
        document.getElementById('m3u_url').value = '';
        document.getElementById('serial_number').value = sn;
        document.getElementById('device_id1').value = dev1;
        document.getElementById('device_id2').value = dev2;
        var advNote = (sn || dev1) ? ' + Advanced (SN/DevID)' : '';
        badge.textContent = 'Auto-detected: MAC / Stalker Portal (' + mac + ')' + advNote;
        badge.style.display = 'block';
        return;
      }
      if (bestUrl && userMatch && passMatch && !/get\.php/i.test(bestUrl)) {
        var base = bestUrl.replace(/\/+$/, '');
        var m3u = base + '/get.php?username=' + encodeURIComponent(userMatch[1]) + '&password=' + encodeURIComponent(passMatch[1]) + '&type=m3u_plus&output=m3u8';
        document.getElementById('m3u_url').value = m3u;
        document.getElementById('portal_url').value = '';
        document.getElementById('mac_address').value = '';
        badge.textContent = 'Auto-detected: Xtream Codes → M3U Link';
        badge.style.display = 'block';
        return;
      }
      if (bestUrl) {
        document.getElementById('m3u_url').value = bestUrl;
        document.getElementById('portal_url').value = '';
        document.getElementById('mac_address').value = '';
        badge.textContent = 'Auto-detected: M3U Playlist Link';
        badge.style.display = 'block';
      } else {
        badge.style.display = 'none';
      }
    }
  </script>
</body>
</html>
        """.trimIndent()
    }

    private fun renderSuccessPage(creds: PhoneSyncedMacCredentials): String {
        val actionMsg = if (creds.isM3uLink) {
            if (creds.autoConnect) {
                "StreamFlix is now loading your M3U playlist."
            } else {
                "Your M3U link has been filled into the Add M3U Playlist form on StreamFlix."
            }
        } else {
            if (creds.autoConnect) {
                "StreamFlix is now authenticating and syncing your Live TV, Movies, and Series."
            } else {
                "Your credentials have been filled into the Stalker Portal form on StreamFlix."
            }
        }
        val detailsHtml = if (creds.isM3uLink) {
            """<div><strong>M3U Link:</strong> ${escapeHtml(creds.m3uUrl)}</div>"""
        } else {
            """<div><strong>Portal:</strong> ${escapeHtml(creds.portalUrl)}</div>
      <div style="margin-top:6px;"><strong>MAC:</strong> ${escapeHtml(creds.macAddress)}</div>"""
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
      $detailsHtml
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
