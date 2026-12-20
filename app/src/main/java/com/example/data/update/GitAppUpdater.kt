package com.example.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import com.example.data.network.AppHttpClient
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.util.Locale
import java.util.concurrent.TimeUnit

data class GitReleaseInfo(
    val tagName: String,
    val versionName: String,
    val title: String,
    val releaseNotes: String,
    val publishedAt: String,
    val apkDownloadUrl: String,
    val apkFileName: String,
    val apkSizeBytes: Long,
    val htmlUrl: String
)

data class ApkAssetInfo(
    val name: String,
    val downloadUrl: String,
    val sizeBytes: Long
)

sealed interface AppUpdateState {
    data object Idle : AppUpdateState
    data object Checking : AppUpdateState
    data class UpToDate(val currentVersion: String, val latestTag: String? = null) : AppUpdateState
    data class UpdateAvailable(val release: GitReleaseInfo) : AppUpdateState
    data class Downloading(
        val release: GitReleaseInfo,
        val progress: Float,
        val downloadedBytes: Long,
        val totalBytes: Long
    ) : AppUpdateState
    data class PermissionRequired(val release: GitReleaseInfo, val apkFile: File) : AppUpdateState
    data class ReadyToInstall(val release: GitReleaseInfo, val apkFile: File) : AppUpdateState
    data class Error(val message: String, val release: GitReleaseInfo? = null) : AppUpdateState
}

/**
 * Checks a configured GitHub repository's Releases API for a newer signed APK,
 * downloads it into app-private cache, and launches Android's standard in-place
 * package installer so app data (profiles, playlists, settings) is preserved without uninstalling.
 */
object GitAppUpdater {

    const val DEFAULT_UPDATE_REPO_URL = "https://github.com/SachiSagar5/IPTVPLAYER-FIRE"
    const val DEFAULT_UPDATE_REPO_SLUG = "SachiSagar5/IPTVPLAYER-FIRE"

    private const val DEFAULT_GITHUB_API_BASE = "https://api.github.com"
    private const val UPDATES_SUBDIR = "updates"
    private val REPO_SEGMENT_REGEX = Regex("^[A-Za-z0-9._-]+$")
    private val GITHUB_HTTPS_REGEX = Regex(
        """^(?:https?://)?(?:www\.)?github\.com/([^/\s]+)/([^/\s#?]+).*$""",
        RegexOption.IGNORE_CASE
    )
    private val GITHUB_SSH_REGEX = Regex(
        """^git@github\.com:([^/\s]+)/([^/\s#?]+)$""",
        RegexOption.IGNORE_CASE
    )
    private val SIMPLE_SLUG_REGEX = Regex("""^([^/\s]+)/([^/\s#?]+)$""")

    private val downloadClient: OkHttpClient by lazy {
        AppHttpClient.shared.newBuilder()
            .connectTimeout(20, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            .build()
    }

    /**
     * Parses `owner/repo`, `https://github.com/owner/repo`, `https://github.com/owner/repo.git`,
     * `https://github.com/owner/repo/releases`, or `git@github.com:owner/repo.git` into `owner/repo`.
     */
    fun parseGitHubRepoSlug(input: String): String? {
        val trimmed = input.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null

        val match = GITHUB_HTTPS_REGEX.matchEntire(trimmed)
            ?: GITHUB_SSH_REGEX.matchEntire(trimmed)
            ?: SIMPLE_SLUG_REGEX.matchEntire(trimmed)
            ?: return null

        val owner = match.groupValues[1].trim()
        var repo = match.groupValues[2].trim()
        if (repo.endsWith(".git", ignoreCase = true)) {
            repo = repo.dropLast(4)
        }
        if (owner.isEmpty() || repo.isEmpty()) return null
        if (owner == "." || owner == ".." || repo == "." || repo == "..") return null
        if (!REPO_SEGMENT_REGEX.matches(owner) || !REPO_SEGMENT_REGEX.matches(repo)) return null

        return "$owner/$repo"
    }

    fun normalizeVersion(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.startsWith("v", ignoreCase = true) && trimmed.length > 1 && trimmed[1].isDigit()) {
            return trimmed.substring(1)
        }
        return trimmed
    }

    private data class ParsedVersion(
        val numbers: List<Int>,
        val hasPreRelease: Boolean
    )

    private fun parseVersion(raw: String): ParsedVersion? {
        val normalized = normalizeVersion(raw)
        if (normalized.isEmpty()) return null
        val withoutBuildMeta = normalized.substringBefore('+')
        val dashIdx = withoutBuildMeta.indexOf('-')
        val core = if (dashIdx >= 0) withoutBuildMeta.substring(0, dashIdx) else withoutBuildMeta
        val hasPreRelease = dashIdx >= 0 && withoutBuildMeta.substring(dashIdx + 1).isNotBlank()
        val parts = core.split('.')
        if (parts.isEmpty()) return null
        val numbers = parts.map { part ->
            val digits = part.takeWhile { it.isDigit() }
            if (digits.isEmpty()) return null
            digits.toIntOrNull() ?: return null
        }
        return ParsedVersion(numbers = numbers, hasPreRelease = hasPreRelease)
    }

    /**
     * Returns true when [remoteTag] represents a strictly newer version than [currentVersion].
     */
    fun isNewerVersion(remoteTag: String, currentVersion: String): Boolean {
        val remote = parseVersion(remoteTag) ?: return false
        val current = parseVersion(currentVersion) ?: return false

        val maxLen = maxOf(remote.numbers.size, current.numbers.size)
        for (i in 0 until maxLen) {
            val r = remote.numbers.getOrElse(i) { 0 }
            val c = current.numbers.getOrElse(i) { 0 }
            if (r != c) return r > c
        }
        // Same numeric core: stable release beats pre-release (e.g., 1.2.0 > 1.2.0-beta1)
        if (current.hasPreRelease && !remote.hasPreRelease) return true
        return false
    }

    /**
     * Selects the best installable `.apk` asset from a GitHub release `assets` array,
     * preferring release / universal / arm64 APKs over debug or test APKs.
     */
    fun selectBestApkAsset(assetsJson: JSONArray): ApkAssetInfo? {
        val candidates = mutableListOf<ApkAssetInfo>()
        for (i in 0 until assetsJson.length()) {
            val obj = assetsJson.optJSONObject(i) ?: continue
            val name = obj.optString("name").trim()
            val url = obj.optString("browser_download_url").trim()
            val size = obj.optLong("size", 0L).coerceAtLeast(0L)
            if (name.endsWith(".apk", ignoreCase = true) && url.isNotBlank()) {
                candidates.add(ApkAssetInfo(name = name, downloadUrl = url, sizeBytes = size))
            }
        }
        if (candidates.isEmpty()) return null

        return candidates.maxByOrNull { scoreApkAsset(it.name) }
    }

    private fun scoreApkAsset(fileName: String): Int {
        val lower = fileName.lowercase(Locale.ROOT)
        var score = 0
        if ("release" in lower) score += 40
        if ("universal" in lower) score += 30
        if ("arm64" in lower || "v8a" in lower) score += 15
        if ("unsigned" in lower) score -= 50
        if ("debug" in lower) score -= 35
        if ("androidtest" in lower || "-test" in lower) score -= 100
        return score
    }

    fun parseLatestReleaseJson(
        jsonBody: String,
        currentVersionName: String
    ): Result<GitReleaseInfo?> = runCatching {
        val root = JSONObject(jsonBody)
        if (root.optBoolean("draft", false)) {
            return@runCatching null
        }
        val tagName = root.optString("tag_name").trim()
        if (tagName.isEmpty()) {
            throw IOException("Latest GitHub release is missing a version tag.")
        }
        if (!isNewerVersion(tagName, currentVersionName)) {
            return@runCatching null
        }

        val assets = root.optJSONArray("assets") ?: JSONArray()
        val bestApk = selectBestApkAsset(assets)
            ?: throw IOException("New release $tagName was found, but it has no attached .apk file.")

        if (!bestApk.downloadUrl.startsWith("https://", ignoreCase = true)) {
            throw IOException("Refusing to download APK from non-HTTPS URL.")
        }

        val title = root.optString("name").trim().ifEmpty { "Version ${normalizeVersion(tagName)}" }
        val notes = root.optString("body").trim()
        val publishedAt = root.optString("published_at").trim()
        val htmlUrl = root.optString("html_url").trim()

        GitReleaseInfo(
            tagName = tagName,
            versionName = normalizeVersion(tagName),
            title = title,
            releaseNotes = notes,
            publishedAt = publishedAt,
            apkDownloadUrl = bestApk.downloadUrl,
            apkFileName = bestApk.name,
            apkSizeBytes = bestApk.sizeBytes,
            htmlUrl = htmlUrl
        )
    }

    fun sanitizeApkFileName(rawName: String, tagName: String): String {
        val base = rawName.substringAfterLast('/').substringAfterLast('\\').trim()
        val safe = base.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return if (safe.endsWith(".apk", ignoreCase = true) && safe.length > 4) {
            safe
        } else {
            val safeTag = normalizeVersion(tagName).replace(Regex("[^A-Za-z0-9._-]"), "_")
            "update_${safeTag.ifEmpty { "latest" }}.apk"
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes <= 0L) return "Unknown size"
        val kb = bytes / 1024.0
        val mb = kb / 1024.0
        return when {
            mb >= 1.0 -> String.format(Locale.US, "%.1f MB", mb)
            kb >= 1.0 -> String.format(Locale.US, "%.0f KB", kb)
            else -> "$bytes B"
        }
    }

    suspend fun checkForUpdate(
        repoInput: String,
        currentVersionName: String,
        apiBaseUrl: String = DEFAULT_GITHUB_API_BASE
    ): Result<GitReleaseInfo?> = withContext(Dispatchers.IO) {
        runCatching {
            val slug = parseGitHubRepoSlug(repoInput)
                ?: throw IllegalArgumentException("Enter a valid GitHub repo (example: owner/repo).")
            val cleanBase = apiBaseUrl.trimEnd('/')
            val endpoint = "$cleanBase/repos/$slug/releases/latest"

            val request = Request.Builder()
                .url(endpoint)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "VistaarApp/$currentVersionName")
                .build()

            AppHttpClient.shared.newCall(request).execute().use { response ->
                when (response.code) {
                    200 -> {
                        val body = response.body?.string().orEmpty()
                        if (body.isBlank()) {
                            throw IOException("Empty response from GitHub Releases API.")
                        }
                        parseLatestReleaseJson(body, currentVersionName).getOrThrow()
                    }
                    404 -> throw IOException(
                        "No published release found for $slug. Verify the repository name and that a release is published."
                    )
                    403, 429 -> throw IOException(
                        "GitHub API rate limit reached. Please wait a bit and try again."
                    )
                    else -> throw IOException(
                        "GitHub returned HTTP ${response.code} while checking for updates."
                    )
                }
            }
        }
    }

    suspend fun downloadApk(
        release: GitReleaseInfo,
        cacheDir: File,
        allowInsecureForTesting: Boolean = false,
        onProgress: (progress: Float, downloadedBytes: Long, totalBytes: Long) -> Unit = { _, _, _ -> }
    ): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            if (!allowInsecureForTesting &&
                !release.apkDownloadUrl.startsWith("https://", ignoreCase = true)
            ) {
                throw IOException("Refusing to download APK over an insecure connection.")
            }

            val updatesDir = File(cacheDir, UPDATES_SUBDIR).apply {
                if (!exists() && !mkdirs()) {
                    throw IOException("Could not create update cache folder.")
                }
            }
            // Remove stale cached APKs before downloading the new release
            updatesDir.listFiles()?.forEach { oldFile ->
                if (oldFile.isFile) oldFile.delete()
            }

            val safeName = sanitizeApkFileName(release.apkFileName, release.tagName)
            val targetFile = File(updatesDir, safeName)
            val partFile = File(updatesDir, "$safeName.part")

            val request = Request.Builder()
                .url(release.apkDownloadUrl)
                .header("Accept", "application/octet-stream")
                .header("User-Agent", "VistaarApp/${release.versionName}")
                .build()

            try {
                downloadClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        throw IOException("Download failed with HTTP ${response.code}.")
                    }
                    val body = response.body ?: throw IOException("Downloaded APK response was empty.")
                    val contentLength = if (body.contentLength() > 0L) body.contentLength() else release.apkSizeBytes

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buffer = ByteArray(16 * 1024)
                            var downloaded = 0L
                            var lastEmitMs = 0L
                            while (true) {
                                val read = input.read(buffer)
                                if (read == -1) break
                                output.write(buffer, 0, read)
                                downloaded += read
                                val now = System.currentTimeMillis()
                                if (now - lastEmitMs >= 120L) {
                                    lastEmitMs = now
                                    val fraction = if (contentLength > 0L) {
                                        (downloaded.toFloat() / contentLength.toFloat()).coerceIn(0f, 0.99f)
                                    } else {
                                        -1f
                                    }
                                    onProgress(fraction, downloaded, contentLength)
                                }
                            }
                            output.flush()
                            onProgress(1f, downloaded, maxOf(contentLength, downloaded))
                        }
                    }
                }

                if (!isValidApkZipHeader(partFile)) {
                    throw IOException("Downloaded file is not a valid Android APK package.")
                }

                if (targetFile.exists()) targetFile.delete()
                if (!partFile.renameTo(targetFile)) {
                    partFile.copyTo(targetFile, overwrite = true)
                    partFile.delete()
                }
                targetFile
            } catch (e: Exception) {
                partFile.delete()
                throw e
            }
        }
    }

    internal fun isValidApkZipHeader(file: File): Boolean {
        if (!file.exists() || file.length() < 4L) return false
        return runCatching {
            file.inputStream().use { input ->
                val header = ByteArray(4)
                val read = input.read(header)
                read == 4 &&
                    header[0] == 0x50.toByte() && // 'P'
                    header[1] == 0x4B.toByte() && // 'K'
                    (header[2] == 0x03.toByte() || header[2] == 0x05.toByte() || header[2] == 0x07.toByte())
            }
        }.getOrDefault(false)
    }

    fun canRequestPackageInstalls(context: Context): Boolean {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            context.packageManager.canRequestPackageInstalls()
        } else {
            true
        }
    }

    fun createInstallUnknownAppsIntent(context: Context): Intent {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            )
        } else {
            Intent(Settings.ACTION_SECURITY_SETTINGS)
        }
    }

    fun createApkInstallIntent(context: Context, apkFile: File): Intent {
        val apkUri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            apkFile
        )
        return Intent(Intent.ACTION_VIEW).apply {
            setDataAndType(apkUri, "application/vnd.android.package-archive")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
    }

    fun launchApkInstaller(context: Context, apkFile: File): Result<Unit> = runCatching {
        if (!apkFile.exists()) {
            throw IOException("Update APK file was removed. Please download it again.")
        }
        val intent = createApkInstallIntent(context, apkFile)
        context.startActivity(intent)
    }
}
