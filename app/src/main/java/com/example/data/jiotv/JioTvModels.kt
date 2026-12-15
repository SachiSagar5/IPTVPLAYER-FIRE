package com.example.data.jiotv

import androidx.compose.runtime.Immutable

@Immutable
data class JioTvSession(
    val mobileNumber: String = "",
    val ssoToken: String = "",
    val authToken: String = "",
    val refreshToken: String = "",
    val crmid: String = "",
    val uniqueId: String = "",
    val deviceId: String = "",
    val subscriberId: String = "",
    val userName: String = "",
    val lastRefreshedMs: Long = 0L
) {
    val isLoggedIn: Boolean
        get() = ssoToken.isNotBlank() && (authToken.isNotBlank() || refreshToken.isNotBlank())

    val maskedMobileNumber: String
        get() {
            val digits = mobileNumber.filter { it.isDigit() }
            return if (digits.length >= 10) {
                val tail = digits.takeLast(4)
                val head = digits.takeLast(10).take(2)
                "+91 ${head}XXXX$tail"
            } else if (digits.isNotBlank()) {
                "+91 $digits"
            } else {
                ""
            }
        }
}

enum class JioTvLoginStep {
    PHONE_ENTRY,
    OTP_VERIFICATION,
    DEVICE_LIMIT_REACHED,
    SIGNED_IN
}

@Immutable
data class JioTvPlaybackResult(
    val streamUrl: String,
    val cookieHeader: String,
    val userAgent: String,
    val headers: Map<String, String>,
    val isDash: Boolean = false,
    val drmLicenseUrl: String = "",
    val useMinimalCdnHeaders: Boolean = false,
    val fallbackHlsUrl: String = ""
) {
    companion object {
        const val DRM_LICENSE_HEADER_KEY = "X-StreamFlix-Drm-License-Url"
        const val MINIMAL_CDN_HEADERS_KEY = "X-StreamFlix-Minimal-Cdn-Headers"
        const val FALLBACK_HLS_HEADER_KEY = "X-StreamFlix-Fallback-Hls-Url"
    }

    fun serializedHeaders(): String {
        val all = linkedMapOf<String, String>()
        all.putAll(headers)
        if (drmLicenseUrl.isNotBlank()) {
            all[DRM_LICENSE_HEADER_KEY] = drmLicenseUrl.trim()
        }
        if (useMinimalCdnHeaders) {
            all[MINIMAL_CDN_HEADERS_KEY] = "true"
        }
        if (fallbackHlsUrl.isNotBlank()) {
            all[FALLBACK_HLS_HEADER_KEY] = fallbackHlsUrl.trim()
        }
        return all.entries
            .filter { it.key.isNotBlank() && it.value.isNotBlank() }
            .joinToString("\n") { "${it.key}: ${it.value}" }
    }
}

/**
 * Official JioTV category & language ID mappings aligned with the JioTV mobile API
 * and Vistaar's genre/language channel browser.
 */
object JioTvMetadata {
    val categoryMap: Map<Int, String> = mapOf(
        5 to "Entertainment",
        6 to "Movies",
        7 to "Kids",
        8 to "Sports",
        9 to "Lifestyle",
        10 to "Infotainment",
        12 to "News",
        13 to "Music",
        15 to "Devotional",
        16 to "Business",
        17 to "Educational",
        18 to "Shopping",
        19 to "JioDarshan"
    )

    val languageMap: Map<Int, String> = mapOf(
        1 to "Hindi",
        2 to "Marathi",
        3 to "Punjabi",
        4 to "Urdu",
        5 to "Bengali",
        6 to "English",
        7 to "Malayalam",
        8 to "Tamil",
        9 to "Gujarati",
        10 to "Odia",
        11 to "Telugu",
        12 to "Bhojpuri",
        13 to "Kannada",
        14 to "Assamese",
        15 to "Nepali",
        16 to "French",
        18 to "Other"
    )

    val preferredLanguageOrder: List<String> = listOf(
        "Kannada",
        "Hindi",
        "English",
        "Telugu",
        "Tamil",
        "Malayalam",
        "Marathi",
        "Bengali",
        "Punjabi",
        "Gujarati",
        "Odia",
        "Bhojpuri",
        "Urdu",
        "Assamese",
        "Nepali"
    )

    fun categoryNameFor(id: Int): String = categoryMap[id] ?: "Live TV"

    fun languageNameFor(id: Int): String = languageMap[id] ?: "Other"

    fun normalizeIndianMobile(raw: String): String {
        val digits = raw.filter { it.isDigit() }
        return when {
            digits.length == 10 -> digits
            digits.length == 12 && digits.startsWith("91") -> digits.substring(2)
            digits.length == 11 && digits.startsWith("0") -> digits.substring(1)
            else -> digits
        }
    }

    fun isValidIndianMobile(raw: String): Boolean {
        val clean = normalizeIndianMobile(raw)
        return clean.length == 10 && clean.first() in '6'..'9'
    }

    fun isValidOtp(raw: String): Boolean {
        val digits = raw.filter { it.isDigit() }
        return digits.length == 6
    }

    /**
     * Infers a channel's language label from explicit metadata or title/group keywords
     * so Vistaar's Language Filter works across JioTV, MAC Portals, and M3U channels alike.
     */
    fun inferLanguage(explicitLanguage: String, groupTitle: String, title: String): String {
        if (explicitLanguage.isNotBlank() && !explicitLanguage.equals("Other", ignoreCase = true)) {
            return explicitLanguage
        }
        val combined = "$groupTitle $title".lowercase()
        return when {
            combined.contains("kannada") || combined.contains("udaya") || combined.contains("suvarna") || combined.contains("chandana") -> "Kannada"
            combined.contains("hindi") || combined.contains("aaj tak") || combined.contains("zee tv") || combined.contains("colors hd") || combined.contains("sony sab") -> "Hindi"
            combined.contains("telugu") || combined.contains("gemini") || combined.contains("etv telugu") || combined.contains("maa tv") -> "Telugu"
            combined.contains("tamil") || combined.contains("sun tv") || combined.contains("vijay tv") || combined.contains("polimer") -> "Tamil"
            combined.contains("malayalam") || combined.contains("asianet") || combined.contains("mazhavil") || combined.contains("surya tv") -> "Malayalam"
            combined.contains("marathi") || combined.contains("lokmat") -> "Marathi"
            combined.contains("bengali") || combined.contains("bangla") -> "Bengali"
            combined.contains("punjabi") -> "Punjabi"
            combined.contains("gujarati") -> "Gujarati"
            combined.contains("odia") || combined.contains("oriya") -> "Odia"
            combined.contains("bhojpuri") -> "Bhojpuri"
            combined.contains("urdu") -> "Urdu"
            combined.contains("english") || combined.contains("bbc") || combined.contains("cnn") || combined.contains("hbo") || combined.contains("star world") || combined.contains("mn+") -> "English"
            else -> ""
        }
    }
}
