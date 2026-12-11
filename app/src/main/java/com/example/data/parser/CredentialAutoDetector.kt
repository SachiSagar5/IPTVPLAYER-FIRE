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
        val detectedMac: String? = null,
        val detectedSerial: String = "",
        val detectedDeviceId1: String = "",
        val detectedDeviceId2: String = ""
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

    private val invisibleUnicodeRegex = Regex("""[\u200B-\u200F\u202A-\u202E\u2060\u2066-\u2069\uFEFF]""")

    private val fullUrlRegex = Regex("""https?://[^\s<>"'`)\]*|]+""", RegexOption.IGNORE_CASE)

    // Matches scheme-less domain:port/path or domain/path after a URL/Portal/Host label
    private val labeledHostRegex = Regex(
        """(?im)(?:portal|server|host|url|link|address|dns|stalker|mag)[^\n:=➤➔»\-]{0,20}[:=\-–—➤➔»][ \t"'`*]*([^\s<>"'`)\]*|]+)"""
    )

    // Standard colon or hyphen separated MAC address (also tolerates spaces around colons/hyphens).
    // Uses full alphanumeric boundaries so "MAC: 00:1A:79:..." never matches "AC:" from the word "MAC"!
    private val separatedMacRegex = Regex(
        """(?<![A-Za-z0-9])(?:[0-9A-Fa-f]{2}[ \t]*[:\-][ \t]*){5}[0-9A-Fa-f]{2}(?![A-Za-z0-9])"""
    )

    // Dotted 6-octet MAC address (e.g. 00.1A.79.80.E5.14)
    private val dottedMacRegex = Regex(
        """(?<![A-Za-z0-9])(?:[0-9A-Fa-f]{2}\.){5}[0-9A-Fa-f]{2}(?![A-Za-z0-9])"""
    )

    // Bare 12-hex MAC explicitly following a MAC label (e.g. MAC: 001A79ABCDEF)
    private val labeledCompactMacRegex = Regex(
        """(?im)\bmac(?:[_\t .-]*(?:address|addr|id))?["'`* \t]*(?:[:=\-–—>|➤➔»]|->|=>|\r?\n[ \t]*|[ \t]+)["'`* \t]*([0-9A-Fa-f]{12})\b"""
    )

    // Glued MAC / label tail inside a captured URL (e.g. http://host:80/c/MAC:00:1A:79:...)
    // Requires an actual 6-octet MAC address so domains containing "mac" (e.g. tv.macserver.com) are never stripped.
    private val gluedMacInUrlRegex = Regex(
        """(?i)(?:(?<![A-Za-z0-9])mac(?:[_\s.-]*(?:address|addr))?[:=\-\s]*)?(?<![A-Za-z0-9])(?:[0-9A-F]{2}[:-]){5}[0-9A-F]{2}(?![A-Za-z0-9]).*$"""
    )

    private val nameRegex = Regex(
        """(?im)^[^a-zA-Z0-9\n]*(?:portal[ \t]*name|playlist[ \t]*name|server[ \t]*name|provider|name|title)["'`* \t]*[:=\-➤➔»]+["'`* \t]*(.+)$"""
    )

    // Inline separator on the SAME line (horizontal whitespace only — never bleeds across an empty value to the next line!)
    private const val INLINE_SEP = """["'`* \t]*(?:[:=\-–—|•➤➔➜»👉]+|->|=>)["'`* \t]*"""

    // Multiline separator ONLY when the label is alone on its line (with optional trailing `:`/`=`) and the value is alone on the next line (no `:`/`=` on next line)
    private const val NEXT_LINE_SEP = """["'`* \t]*[:=]?[ \t"'`*]*\r?\n[ \t"'`*]*"""

    private const val SAFE_SEP = """(?:$INLINE_SEP|$NEXT_LINE_SEP)"""

    // Serial Number: SN, S/N, S.N., Serial, Serial Number, Serial_Number, Serial No., STB SN, Box SN
    private val serialRegex = Regex(
        """(?im)(?:\b(?:stb|mag|box)[_ \t.-]*)?(?:\bserial(?:[_ \t.-]*(?:number|no\.?|num|#))?|\bs[./]n\.?|\bsn#?)$SAFE_SEP([A-Za-z0-9][A-Za-z0-9\-_]{5,39})(?![ \t]*[:=])\b"""
    )

    // Space-separated single-line SN fallback (e.g. "SN 3CD783AD56872")
    private val serialSpaceRegex = Regex(
        """(?im)(?:\bserial[_ \t.-]*(?:number|no\.?)?|\bs/n|\bsn)[ \t]+([A-Fa-f0-9]{8,24})\b"""
    )

    // Device ID 1: Device ID 1, Device_Id1, DeviceID1, Dev ID 1, Device #1, Device 1, DID1, ID 1, ID1
    private val deviceId1Regex = Regex(
        """(?im)(?:\b(?:device|dev)(?:[_ \t.-]*id)?[_ \t.#-]*1|\bdid[_ \t.#-]*1|\bid[_ \t.#-]*1)$SAFE_SEP([A-Za-z0-9][A-Za-z0-9\-_]{7,127})(?![ \t]*[:=])\b"""
    )

    // Device ID 2: Device ID 2, Device_Id2, DeviceID2, Dev ID 2, Device #2, Device 2, DID2, ID 2, ID2
    private val deviceId2Regex = Regex(
        """(?im)(?:\b(?:device|dev)(?:[_ \t.-]*id)?[_ \t.#-]*2|\bdid[_ \t.#-]*2|\bid[_ \t.#-]*2)$SAFE_SEP([A-Za-z0-9][A-Za-z0-9\-_]{7,127})(?![ \t]*[:=])\b"""
    )

    // Generic Device ID (without 1/2 suffix): Device ID, Device_Id, DeviceId, Dev ID, DevID, DID, HWID
    private val genericDeviceIdRegex = Regex(
        """(?im)(?:\b(?:device|dev)[_ \t.-]*id|\bdid|\bhwid|\bhardware[_ \t.-]*id)(?![_ \t.#-]*[12])$SAFE_SEP([A-Za-z0-9][A-Za-z0-9\-_]{7,127})(?![ \t]*[:=])\b"""
    )

    // Space-separated single-line Device ID fallback (e.g. "Device ID 1 4F8A9C...")
    private val deviceId1SpaceRegex = Regex(
        """(?im)(?:\b(?:device|dev)(?:[_ \t.-]*id)?[_ \t.#-]*1|\bdid1|\bid1)[ \t]+([A-Fa-f0-9]{16,128})\b"""
    )
    private val deviceId2SpaceRegex = Regex(
        """(?im)(?:\b(?:device|dev)(?:[_ \t.-]*id)?[_ \t.#-]*2|\bdid2|\bid2)[ \t]+([A-Fa-f0-9]{16,128})\b"""
    )
    private val genericDeviceIdSpaceRegex = Regex(
        """(?im)(?:\b(?:device|dev)[_ \t.-]*id|\bdid)(?![_ \t.#-]*[12])[ \t]+([A-Fa-f0-9]{16,128})\b"""
    )

    // Standalone 32-char or 64-char hex token on its own line (standard SHA-256 MAG Device ID format)
    private val standaloneLongHexLineRegex = Regex("""(?m)^[ \t"'`*]*([0-9A-Fa-f]{32,64})[ \t"'`*,;]*$""")

    // Standalone 12-16 char MAG hex serial on its own line (must contain both hex letters and digits)
    private val standaloneMagSerialLineRegex = Regex("""(?m)^[ \t"'`*]*([0-9A-Fa-f]{12,16})[ \t"'`*,;]*$""")

    // Date patterns (e.g. 2027-01-15, 15-01-2027, 2026_12_31) that must NEVER be mistaken for SN or Device ID
    private val dateLikeRegex = Regex("""^(?:\d{4}[-_]\d{1,2}[-_]\d{1,2}|\d{1,2}[-_]\d{1,2}[-_]\d{2,4})$""")

    // Hyphenated MAC (e.g. 00-1A-79-80-E5-14) that must NEVER be mistaken for SN or Device ID
    private val hyphenMacLikeRegex = Regex("""^(?:[0-9A-Fa-f]{2}-){5}[0-9A-Fa-f]{2}$""")

    private val usernameRegex = Regex(
        """(?im)(?:username|user(?:[ \t]*name)?|login|u/n)["'`* \t]*[:=\-➤➔»]+["'`* \t]*([^\s,;'"`]+)"""
    )

    private val passwordRegex = Regex(
        """(?im)(?:password|pass(?:word)?|pwd|p/w)["'`* \t]*[:=\-➤➔»]+["'`* \t]*([^\s,;'"`]+)"""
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

    private val socialOrPromoHosts = setOf(
        "t.me", "telegram.me", "telegram.org",
        "wa.me", "whatsapp.com", "chat.whatsapp.com",
        "discord.gg", "discord.com",
        "youtube.com", "youtu.be",
        "facebook.com", "fb.com", "instagram.com",
        "twitter.com", "x.com", "tiktok.com",
        "google.com", "play.google.com"
    )

    private val reservedNonCredentialWords = setOf(
        "NUMBER", "ADDRESS", "PORTAL", "STALKER", "DEVICE", "SERIAL",
        "ACTIVE", "EXPIRED", "EXPIRES", "EXPIRY", "EXPIRE", "VALID",
        "UNLIMITED", "DEFAULT", "AUTO", "NONE", "NULL", "TRUE", "FALSE",
        "ONLINE", "OFFLINE", "STATUS", "CONNECTIONS", "TIMEZONE", "CHANNEL", "CHANNELS"
    )

    /**
     * Strips invisible Unicode / zero-width / BiDi formatting characters commonly injected by
     * WhatsApp, Telegram, and web clipboards, and normalizes non-breaking spaces and full-width colons.
     */
    fun sanitizeInputText(rawInput: String): String {
        return invisibleUnicodeRegex.replace(rawInput, "")
            .replace('\u00A0', ' ')
            .replace('\uFF1A', ':')
            .trim()
    }

    fun detect(rawInput: String): DetectedCredentials {
        val text = sanitizeInputText(rawInput)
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

        // 2. Extract URLs (BOTH explicit http/https URLs AND labeled scheme-less hosts so promo links never hide the portal!)
        val urls = extractUrls(text)

        // 3. Extract MAC address (prioritize MAG 00:1A:79 prefix if multiple MACs exist)
        val macAddress = extractMac(text)

        // 4. Extract optional metadata & advanced Stalker credentials (Serial, Device ID 1, Device ID 2)
        val explicitName = extractName(text)
        val textWithoutUrls = fullUrlRegex.replace(text, " ")
        val compactMacHex = macAddress?.replace(":", "").orEmpty()

        val (dev1, dev2) = extractDeviceIds(textWithoutUrls, text, compactMacHex)
        val serialNumber = extractSerialNumber(
            textWithoutUrls = textWithoutUrls,
            fullText = text,
            compactMacHex = compactMacHex,
            deviceId1 = dev1,
            deviceId2 = dev2,
            hasStalkerContext = macAddress != null || urls.any { isClearlyStalkerUrl(it) }
        )

        // 5. MAC + URL -> Stalker / MAG Portal
        if (macAddress != null && urls.isNotEmpty()) {
            val portalUrl = pickBestStalkerUrl(urls, text)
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
        val nonSocialUrls = urls.filterNot { isSocialOrPromoUrl(it) }.ifEmpty { urls }
        if (nonSocialUrls.isNotEmpty() && username.isNotBlank() && password.isNotBlank()) {
            val hostBase = normalizeXtreamBaseUrl(nonSocialUrls.first())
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

        // 8. MAC found without a portal URL -> prompt user for URL (preserve any SN/Device IDs found!)
        if (macAddress != null) {
            return DetectedCredentials.Incomplete(
                hint = "MAC $macAddress detected. Include your Stalker Portal URL (http://...) to auto-fill.",
                detectedMac = macAddress,
                detectedSerial = serialNumber,
                detectedDeviceId1 = dev1,
                detectedDeviceId2 = dev2
            )
        }

        // 9. Single URL with no MAC: if it clearly looks like a Stalker endpoint, hint for MAC;
        //    otherwise treat as an M3U / shortened playlist URL.
        val firstUrl = nonSocialUrls.firstOrNull()
        if (firstUrl != null) {
            if (isClearlyStalkerUrl(firstUrl) || serialNumber.isNotBlank() || dev1.isNotBlank()) {
                return DetectedCredentials.Incomplete(
                    hint = "Stalker Portal URL detected. Paste the MAG MAC address (00:1A:79:...) too.",
                    detectedUrl = firstUrl,
                    detectedSerial = serialNumber,
                    detectedDeviceId1 = dev1,
                    detectedDeviceId2 = dev2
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
            hint = "No valid URL or MAC address found yet. Paste your provider message or M3U link.",
            detectedSerial = serialNumber,
            detectedDeviceId1 = dev1,
            detectedDeviceId2 = dev2
        )
    }

    private fun extractDeviceIds(
        textWithoutUrls: String,
        fullText: String,
        compactMacHex: String
    ): Pair<String, String> {
        fun cleanCandidate(raw: String?): String {
            val cleaned = raw.orEmpty().trim().trim('"', '\'', '`', ',', ';', '*').uppercase()
            if (cleaned.length < 8) return ""
            if (cleaned in reservedNonCredentialWords) return ""
            if (dateLikeRegex.matches(cleaned)) return ""
            if (hyphenMacLikeRegex.matches(cleaned)) return ""
            if (compactMacHex.isNotBlank() && cleaned.replace("-", "") == compactMacHex) return ""
            // Reject plain English words without any digit (Device IDs always contain digits/hex)
            if (cleaned.none { it.isDigit() }) return ""
            return cleaned
        }

        var dev1 = cleanCandidate(deviceId1Regex.find(fullText)?.groupValues?.getOrNull(1))
            .ifBlank { cleanCandidate(deviceId1SpaceRegex.find(fullText)?.groupValues?.getOrNull(1)) }
        var dev2 = cleanCandidate(deviceId2Regex.find(fullText)?.groupValues?.getOrNull(1))
            .ifBlank { cleanCandidate(deviceId2SpaceRegex.find(fullText)?.groupValues?.getOrNull(1)) }

        // Check generic "Device ID:" / "Dev ID:" matches (supports 1 or 2 unlabeled generic Device ID lines)
        if (dev1.isBlank() || dev2.isBlank()) {
            val genericMatches = (genericDeviceIdRegex.findAll(fullText) + genericDeviceIdSpaceRegex.findAll(fullText))
                .map { cleanCandidate(it.groupValues.getOrNull(1)) }
                .filter { it.isNotBlank() }
                .distinct()
                .toList()

            if (dev1.isBlank() && genericMatches.isNotEmpty()) {
                dev1 = genericMatches[0]
            }
            if (dev2.isBlank() && genericMatches.size >= 2) {
                dev2 = genericMatches[1]
            }
        }

        // Fallback: detect unlabeled standalone 32–64 char SHA-256 / hex Device IDs on their own lines
        if (dev1.isBlank() || dev2.isBlank()) {
            val standaloneHexes = standaloneLongHexLineRegex.findAll(textWithoutUrls)
                .map { it.groupValues[1].uppercase() }
                .filter { hex -> hex.any { it.isDigit() } && hex.any { it in 'A'..'F' } }
                .distinct()
                .toList()

            if (dev1.isBlank() && standaloneHexes.isNotEmpty()) {
                dev1 = standaloneHexes[0]
            }
            if (dev2.isBlank() && standaloneHexes.size >= 2) {
                val second = standaloneHexes.firstOrNull { it != dev1 }
                if (!second.isNullOrBlank()) {
                    dev2 = second
                }
            }
        }

        // Standard Stalker/MAG behavior: Device ID 2 defaults to Device ID 1 when only 1 ID is provided
        if (dev1.isNotBlank() && dev2.isBlank()) {
            dev2 = dev1
        } else if (dev1.isBlank() && dev2.isNotBlank()) {
            dev1 = dev2
        }

        return dev1 to dev2
    }

    private fun extractSerialNumber(
        textWithoutUrls: String,
        fullText: String,
        compactMacHex: String,
        deviceId1: String,
        deviceId2: String,
        hasStalkerContext: Boolean
    ): String {
        fun cleanSerial(raw: String?): String {
            val cleaned = raw.orEmpty().trim().trim('"', '\'', '`', ',', ';', '*').uppercase()
            if (cleaned.length < 6) return ""
            if (cleaned in reservedNonCredentialWords) return ""
            if (dateLikeRegex.matches(cleaned)) return ""
            if (hyphenMacLikeRegex.matches(cleaned)) return ""
            if (cleaned.none { it.isDigit() }) return ""
            if (compactMacHex.isNotBlank() && cleaned.replace("-", "") == compactMacHex) return ""
            if (cleaned == deviceId1 || cleaned == deviceId2) return ""
            return cleaned
        }

        val labeled = cleanSerial(serialRegex.find(fullText)?.groupValues?.getOrNull(1))
            .ifBlank { cleanSerial(serialSpaceRegex.find(fullText)?.groupValues?.getOrNull(1)) }
        if (labeled.isNotBlank()) return labeled

        // Fallback for unlabeled Stalker blocks containing a standalone 12–16 char hex MAG serial on its own line
        if (hasStalkerContext) {
            val standalone = standaloneMagSerialLineRegex.findAll(textWithoutUrls)
                .map { it.groupValues[1].uppercase() }
                .firstOrNull { token ->
                    token.length in 12..16 &&
                        token != compactMacHex &&
                        token != deviceId1 &&
                        token != deviceId2 &&
                        token.any { it.isDigit() } &&
                        token.any { it in 'A'..'F' }
                }
            if (!standalone.isNullOrBlank()) return standalone
        }

        return ""
    }

    private fun extractUrls(text: String): List<String> {
        val found = LinkedHashSet<String>()

        fullUrlRegex.findAll(text).forEach { match ->
            val cleaned = cleanUrlToken(match.value)
            if (isValidHttpUrl(cleaned)) {
                found.add(cleaned)
            }
        }

        // Always also inspect labeled scheme-less hosts (e.g., "Portal: server.tv:80/c/") so an
        // unrelated promo link (like https://t.me/...) never masks a scheme-less portal URL.
        labeledHostRegex.findAll(text).forEach { match ->
            val raw = cleanUrlToken(match.groupValues[1])
            if (raw.contains('.') && !raw.contains('@') && !StalkerPortalClient.isValidMac(StalkerPortalClient.normalizeMac(raw))) {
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

        return found.toList()
    }

    private fun extractMac(text: String): String? {
        val separatedMatches = (separatedMacRegex.findAll(text) + dottedMacRegex.findAll(text))
            .map { match ->
                val raw = match.value.replace(Regex("[ \t]+"), "").replace('.', ':')
                StalkerPortalClient.normalizeMac(raw)
            }
            .filter { StalkerPortalClient.isValidMac(it) }
            .distinct()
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
        val raw = nameRegex.find(text)?.groupValues?.getOrNull(1)?.trim()
            ?.trim('"', '\'', '`', '*')?.trim().orEmpty()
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

    private fun pickBestStalkerUrl(urls: List<String>, fullText: String): String {
        val candidates = urls.filterNot { isSocialOrPromoUrl(it) }.ifEmpty { urls }
        // 1. Explicitly labeled portal/server/host/url line that isn't a social link
        val labeledUrl = labeledHostRegex.findAll(fullText)
            .map { cleanUrlToken(it.groupValues[1]) }
            .map { raw ->
                if (raw.startsWith("http://", ignoreCase = true) || raw.startsWith("https://", ignoreCase = true)) {
                    raw
                } else {
                    "http://$raw"
                }
            }
            .firstOrNull { candidate ->
                isValidHttpUrl(candidate) && !isSocialOrPromoUrl(candidate) && !isLikelyM3uUrl(candidate)
            }

        return labeledUrl?.takeIf { isClearlyStalkerUrl(it) }
            ?: candidates.firstOrNull { isClearlyStalkerUrl(it) }
            ?: labeledUrl
            ?: candidates.firstOrNull { !isLikelyM3uUrl(it) && hasExplicitPort(it) }
            ?: candidates.firstOrNull { !isLikelyM3uUrl(it) }
            ?: candidates.first()
    }

    private fun isSocialOrPromoUrl(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase()?.removePrefix("www.") }.getOrNull().orEmpty()
        if (host.isBlank()) return false
        return host in socialOrPromoHosts || socialOrPromoHosts.any { host.endsWith(".$it") }
    }

    private fun hasExplicitPort(url: String): Boolean {
        return runCatching { URI(url).port > 0 }.getOrDefault(false)
    }

    private fun isClearlyStalkerUrl(url: String): Boolean {
        val lower = url.lowercase()
        return stalkerPathHints.any { hint ->
            if (hint == "/c") {
                lower.endsWith("/c") || lower.contains("/c?") || lower.contains("/c/index")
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
        var cleaned = sanitizeInputText(token)
            .trimStart('*', '_', '~', '`', '"', '\'', '(', '[', '<', '{')
            .trimEnd(',', '.', ';', ')', ']', '>', '}', '"', '\'', '*', '_', '~', '`', '|', ':')

        // If a MAC address or "MAC:..." was glued directly onto the end of the URL with no space,
        // strip the glued MAC tail while preserving the actual portal path (e.g. .../c/).
        val gluedMatch = gluedMacInUrlRegex.find(cleaned)
        if (gluedMatch != null && gluedMatch.range.first > 8) {
            cleaned = cleaned.substring(0, gluedMatch.range.first)
                .trimEnd(',', '.', ';', '|', '-', ':')
        }

        // Strip trailing non-ASCII / emoji punctuation stuck to URL end
        while (cleaned.isNotEmpty() && cleaned.last().code > 127) {
            cleaned = cleaned.dropLast(1)
        }

        return cleaned.trim()
    }

    private fun isValidHttpUrl(url: String): Boolean {
        val uri = runCatching { URI(url) }.getOrNull() ?: return false
        val scheme = uri.scheme?.lowercase().orEmpty()
        return (scheme == "http" || scheme == "https") && !uri.host.isNullOrBlank()
    }
}
