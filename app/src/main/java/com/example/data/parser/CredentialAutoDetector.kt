package com.example.data.parser

import com.example.data.stalker.StalkerPortalClient
import java.net.URI
import java.net.URLEncoder

/**
 * Result of analyzing raw user-pasted IPTV credentials text.
 */
sealed interface DetectedCredentials {

    data class StalkerPortal(
        val name: String,
        val portalUrl: String,
        val macAddress: String,
        val serialNumber: String = "",
        val deviceId1: String = "",
        val deviceId2: String = ""
    ) : DetectedCredentials

    data class M3uLink(
        val name: String,
        val m3uUrl: String,
        val derivedFromXtream: Boolean = false
    ) : DetectedCredentials

    data class RawM3u(
        val name: String,
        val rawText: String,
        val estimatedEntries: Int
    ) : DetectedCredentials

    data class Incomplete(
        val hint: String,
        val detectedUrl: String? = null,
        val detectedMac: String? = null
    ) : DetectedCredentials
}

/**
 * Deterministic smart credential detector for pasted IPTV provider messages.
 *
 * Recognizes:
 * - Stalker / Ministra MAG Portal blocks (Portal URL + MAC + optional SN, Device ID 1 & 2, Name)
 * - Direct M3U / M3U8 playlist links (bare URLs or labeled messages)
 * - Xtream Codes login blocks (Server/Host + Username + Password -> M3U Plus URL)
 * - Raw #EXTM3U playlist content
 */
object CredentialAutoDetector {

    private val fullUrlRegex = Regex("""https?://[^\s<>"'`)\]]+""", RegexOption.IGNORE_CASE)

    // Matches scheme-less domain:port/path or domain/path after a URL/Portal/Host label
    private val labeledHostRegex = Regex(
        """(?im)(?:portal|server|host|url|link|address|dns|stalker|mag)[^\n:=]{0,20}[:=]\s*([^\s<>"'`)\]]+)"""
    )

    // Standard colon or hyphen separated MAC address (e.g. 00:1A:79:AB:CD:EF or 00-1a-79-ab-cd-ef)
    private val separatedMacRegex = Regex("""\b(?:[0-9A-Fa-f]{2}[:-]){5}[0-9A-Fa-f]{2}\b""")

    // Bare 12-hex MAC explicitly following a MAC label (e.g. MAC: 001A79ABCDEF)
    private val labeledCompactMacRegex = Regex(
        """(?im)\bmac(?:\s*address|\s*id)?\s*[:=\-]\s*([0-9A-Fa-f]{12})\b"""
    )

    private val nameRegex = Regex(
        """(?im)^[^a-zA-Z0-9\n]*(?:portal\s*name|playlist\s*name|server\s*name|provider|name|title)\s*[:=\-]\s*(.+)$"""
    )

    private val serialRegex = Regex(
        """(?im)(?:serial(?:\s*number)?|s/n|\bsn)\s*[:=\-]\s*([A-Za-z0-9\-]{6,40})\b"""
    )

    private val deviceId1Regex = Regex(
        """(?im)(?:device[_\s-]*id[_\s-]*1|dev[_\s-]*id[_\s-]*1|dev1|id1)\s*[:=\-]\s*([A-Za-z0-9]{8,128})\b"""
    )

    private val deviceId2Regex = Regex(
        """(?im)(?:device[_\s-]*id[_\s-]*2|dev[_\s-]*id[_\s-]*2|dev2|id2)\s*[:=\-]\s*([A-Za-z0-9]{8,128})\b"""
    )

    private val genericDeviceIdRegex = Regex(
        """(?im)\bdevice[_\s-]*id\s*[:=\-]\s*([A-Za-z0-9]{8,128})\b"""
    )

    private val usernameRegex = Regex(
        """(?im)(?:username|user(?:\s*name)?|login|u/n)\s*[:=\-]\s*([^\s,;"']+)"""
    )

    private val passwordRegex = Regex(
        """(?im)(?:password|pass(?:word)?|pwd|p/w)\s*[:=\-]\s*([^\s,;"']+)"""
    )

    private val stalkerPathHints = listOf(
        "/stalker_portal",
        "/c/",
        "/c",
        "portal.php",
        "load.php",
        "/mag",
        "/ministra"
    )

    private val m3uUrlHints = listOf(
        ".m3u8",
        ".m3u",
        "get.php",
        "type=m3u",
        "output=ts",
        "output=m3u8",
        "output=hls",
        "playlist"
    )

    fun detect(rawInput: String): DetectedCredentials {
        val text = rawInput.trim()
        if (text.isBlank()) {
            return DetectedCredentials.Incomplete(
                hint = "Paste an M3U link, Xtream login, or Stalker Portal URL & MAC address."
            )
        }

        // 1. Check for raw #EXTM3U / #EXTINF playlist content
        if (text.contains("#EXTM3U", ignoreCase = true) ||
            (text.contains("#EXTINF:", ignoreCase = true) && fullUrlRegex.containsMatchIn(text))
        ) {
            val entries = Regex("""#EXTINF:""", RegexOption.IGNORE_CASE).findAll(text).count()
                .coerceAtLeast(1)
            val customName = extractName(text).ifBlank { "Pasted M3U Playlist" }
            return DetectedCredentials.RawM3u(
                name = customName,
                rawText = text,
                estimatedEntries = entries
            )
        }

        // 2. Extract URLs (full http/https URLs + labeled scheme-less hosts)
        val urls = extractUrls(text)

        // 3. Extract MAC address (prioritize MAG 00:1A:79 prefix if multiple MACs exist)
        val macAddress = extractMac(text)

        // 4. Extract optional metadata fields
        val explicitName = extractName(text)
        val serialNumber = serialRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.uppercase().orEmpty()
        val dev1 = deviceId1Regex.find(text)?.groupValues?.getOrNull(1)?.trim()?.uppercase()
            ?: genericDeviceIdRegex.find(text)?.groupValues?.getOrNull(1)?.trim()?.uppercase().orEmpty()
        val dev2 = deviceId2Regex.find(text)?.groupValues?.getOrNull(1)?.trim()?.uppercase().orEmpty()
            .ifBlank { dev1 }

        // 5. MAC + URL -> Stalker / MAG Portal
        if (macAddress != null && urls.isNotEmpty()) {
            val portalUrl = pickBestStalkerUrl(urls)
            val portalName = explicitName.ifBlank { deriveFriendlyName(portalUrl, "Stalker Portal") }
            return DetectedCredentials.StalkerPortal(
                name = portalName,
                portalUrl = portalUrl,
                macAddress = macAddress,
                serialNumber = serialNumber,
                deviceId1 = dev1,
                deviceId2 = dev2
            )
        }

        // 6. Direct M3U / M3U8 URL (when no MAC is present)
        val explicitM3uUrl = urls.firstOrNull { isLikelyM3uUrl(it) }
        if (explicitM3uUrl != null) {
            val name = explicitName.ifBlank { deriveFriendlyName(explicitM3uUrl, "M3U Playlist") }
            return DetectedCredentials.M3uLink(
                name = name,
                m3uUrl = explicitM3uUrl,
                derivedFromXtream = false
            )
        }

        // 7. Xtream Codes credentials (Host/Server + Username + Password) -> Build M3U Plus URL
        val username = usernameRegex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        val password = passwordRegex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (urls.isNotEmpty() && username.isNotBlank() && password.isNotBlank()) {
            val hostBase = normalizeXtreamBaseUrl(urls.first())
            val encodedUser = URLEncoder.encode(username, "UTF-8")
            val encodedPass = URLEncoder.encode(password, "UTF-8")
            val generatedM3u = "$hostBase/get.php?username=$encodedUser&password=$encodedPass&type=m3u_plus&output=m3u8"
            val name = explicitName.ifBlank { deriveFriendlyName(hostBase, "Xtream Playlist") }
            return DetectedCredentials.M3uLink(
                name = name,
                m3uUrl = generatedM3u,
                derivedFromXtream = true
            )
        }

        // 8. MAC found without a portal URL -> prompt user for URL
        if (macAddress != null) {
            return DetectedCredentials.Incomplete(
                hint = "MAC $macAddress detected. Include your Stalker Portal URL (http://...) to auto-fill.",
                detectedMac = macAddress
            )
        }

        // 9. Single URL with no MAC: if it clearly looks like a Stalker endpoint, hint for MAC;
        //    otherwise treat as an M3U / shortened playlist URL.
        val firstUrl = urls.firstOrNull()
        if (firstUrl != null) {
            if (isClearlyStalkerUrl(firstUrl)) {
                return DetectedCredentials.Incomplete(
                    hint = "Stalker Portal URL detected. Paste the MAG MAC address (00:1A:79:...) too.",
                    detectedUrl = firstUrl
                )
            }
            val name = explicitName.ifBlank { deriveFriendlyName(firstUrl, "M3U Playlist") }
            return DetectedCredentials.M3uLink(
                name = name,
                m3uUrl = firstUrl,
                derivedFromXtream = false
            )
        }

        return DetectedCredentials.Incomplete(
            hint = "No valid URL or MAC address found yet. Paste your provider message or M3U link."
        )
    }

    private fun extractUrls(text: String): List<String> {
        val found = LinkedHashSet<String>()

        fullUrlRegex.findAll(text).forEach { match ->
            val cleaned = cleanUrlToken(match.value)
            if (isValidHttpUrl(cleaned)) {
                found.add(cleaned)
            }
        }

        if (found.isEmpty()) {
            labeledHostRegex.findAll(text).forEach { match ->
                val raw = cleanUrlToken(match.groupValues[1])
                if (raw.contains('.') && !raw.contains('@')) {
                    val candidate = if (raw.startsWith("http://", ignoreCase = true) ||
                        raw.startsWith("https://", ignoreCase = true)
                    ) {
                        raw
                    } else {
                        "http://$raw"
                    }
                    if (isValidHttpUrl(candidate)) {
                        found.add(candidate)
                    }
                }
            }
        }

        return found.toList()
    }

    private fun extractMac(text: String): String? {
        val separatedMatches = separatedMacRegex.findAll(text)
            .map { StalkerPortalClient.normalizeMac(it.value) }
            .filter { StalkerPortalClient.isValidMac(it) }
            .toList()

        if (separatedMatches.isNotEmpty()) {
            return separatedMatches.firstOrNull { it.startsWith("00:1A:79:") }
                ?: separatedMatches.first()
        }

        val compact = labeledCompactMacRegex.find(text)?.groupValues?.getOrNull(1)
        if (!compact.isNullOrBlank()) {
            val normalized = StalkerPortalClient.normalizeMac(compact)
            if (StalkerPortalClient.isValidMac(normalized)) {
                return normalized
            }
        }
        return null
    }

    private fun extractName(text: String): String {
        val raw = nameRegex.find(text)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        if (raw.isBlank()) return ""
        // Do not accidentally treat a URL or MAC as the friendly display name
        if (raw.startsWith("http://", ignoreCase = true) ||
            raw.startsWith("https://", ignoreCase = true) ||
            separatedMacRegex.containsMatchIn(raw)
        ) {
            return ""
        }
        return raw.take(60)
    }

    private fun pickBestStalkerUrl(urls: List<String>): String {
        return urls.firstOrNull { isClearlyStalkerUrl(it) }
            ?: urls.firstOrNull { !isLikelyM3uUrl(it) }
            ?: urls.first()
    }

    private fun isClearlyStalkerUrl(url: String): Boolean {
        val lower = url.lowercase()
        return stalkerPathHints.any { hint ->
            if (hint == "/c") {
                lower.endsWith("/c") || lower.contains("/c?")
            } else {
                lower.contains(hint)
            }
        }
    }

    private fun isLikelyM3uUrl(url: String): Boolean {
        val lower = url.lowercase()
        if (lower.contains("xmltv.php")) return false
        return m3uUrlHints.any { lower.contains(it) }
    }

    private fun normalizeXtreamBaseUrl(url: String): String {
        val uri = runCatching { URI(url) }.getOrNull() ?: return url.trimEnd('/')
        val scheme = uri.scheme?.lowercase() ?: "http"
        val host = uri.host ?: return url.trimEnd('/')
        val portPart = if (uri.port > 0) ":${uri.port}" else ""
        return "$scheme://$host$portPart"
    }

    private fun deriveFriendlyName(url: String, fallback: String): String {
        val host = runCatching { URI(url).host }.getOrNull().orEmpty()
        if (host.isBlank()) return fallback
        val cleaned = host
            .removePrefix("www.")
            .removePrefix("tv.")
            .removePrefix("portal.")
            .removePrefix("line.")
            .substringBefore('.')
            .trim()
        if (cleaned.isBlank() || cleaned.all { it.isDigit() }) {
            return host.take(32)
        }
        return cleaned.replaceFirstChar { it.uppercase() }
    }

    private fun cleanUrlToken(token: String): String {
        return token.trim().trimEnd(',', '.', ';', ')', ']', '>', '"', '\'')
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }
}
