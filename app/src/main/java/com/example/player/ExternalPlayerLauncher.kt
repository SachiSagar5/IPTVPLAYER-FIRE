package com.example.player

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import com.example.data.model.ExternalPlayerInfo
import com.example.data.model.MediaItemEntity

object ExternalPlayerLauncher {

    private val knownPlayers = listOf(
        ExternalPlayerInfo(
            id = "chooser",
            displayName = "Android System Chooser",
            packageName = null,
            tagline = "Pick any installed video app on your Android or Fire TV"
        ),
        ExternalPlayerInfo(
            id = "vlc",
            displayName = "VLC Media Player",
            packageName = "org.videolan.vlc",
            tagline = "Universal codec & HLS/RTSP support"
        ),
        ExternalPlayerInfo(
            id = "mx_free",
            displayName = "MX Player",
            packageName = "com.mxtech.videoplayer.ad",
            tagline = "Hardware-accelerated IPTV & VOD playback"
        ),
        ExternalPlayerInfo(
            id = "mx_pro",
            displayName = "MX Player Pro",
            packageName = "com.mxtech.videoplayer.pro",
            tagline = "Ad-free hardware decoder"
        ),
        ExternalPlayerInfo(
            id = "nova",
            displayName = "Nova Video Player",
            packageName = "org.courville.nova",
            tagline = "Optimized for Android TV & Fire TV remotes"
        ),
        ExternalPlayerInfo(
            id = "kodi",
            displayName = "Kodi",
            packageName = "org.xbmc.kodi",
            tagline = "Home theater media center"
        ),
        ExternalPlayerInfo(
            id = "just_player",
            displayName = "Just (Video) Player",
            packageName = "com.brouken.player",
            tagline = "Lightweight HDR & Dolby Vision ExoPlayer"
        )
    )

    fun getAvailablePlayers(context: Context): List<ExternalPlayerInfo> {
        val pm = context.packageManager
        return knownPlayers.map { player ->
            val installed = if (player.packageName == null) {
                true
            } else {
                isPackageInstalled(pm, player.packageName)
            }
            player.copy(isInstalled = installed)
        }
    }

    private fun isPackageInstalled(pm: PackageManager, packageName: String): Boolean {
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageInfo(packageName, PackageManager.PackageInfoFlags.of(0))
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageInfo(packageName, 0)
            }
            true
        } catch (_: PackageManager.NameNotFoundException) {
            false
        }
    }

    fun launchExternalPlayer(
        context: Context,
        item: MediaItemEntity,
        preferredPackage: String? = null
    ): Result<String> {
        return runCatching {
            val streamUri = Uri.parse(item.streamUrl)
            val mimeType = detectMimeType(item.streamUrl)
            val baseIntent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(streamUri, mimeType)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                // Standard & VLC / MX Player compatible metadata extras
                putExtra("title", item.title)
                if (item.lastPositionMs > 0L) {
                    putExtra("position", item.lastPositionMs.toInt())
                    putExtra("from_start", false)
                }
                if (item.userAgent.isNotBlank()) {
                    putExtra("headers", arrayOf("User-Agent", item.userAgent))
                }
            }

            val targetPkg = preferredPackage?.takeIf { it.isNotBlank() }
            if (targetPkg != null && isPackageInstalled(context.packageManager, targetPkg)) {
                baseIntent.setPackage(targetPkg)
                context.startActivity(baseIntent)
                val label = knownPlayers.firstOrNull { it.packageName == targetPkg }?.displayName ?: targetPkg
                "Launched in $label"
            } else {
                val chooser = Intent.createChooser(baseIntent, "Open \"${item.title}\" with…").apply {
                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                }
                context.startActivity(chooser)
                "Opened system player chooser"
            }
        }
    }

    private fun detectMimeType(url: String): String {
        val clean = url.lowercase().substringBefore('?')
        return when {
            clean.endsWith(".m3u8") || clean.endsWith(".m3u") -> "application/x-mpegURL"
            clean.endsWith(".mpd") -> "application/dash+xml"
            clean.endsWith(".mp4") -> "video/mp4"
            clean.endsWith(".mkv") -> "video/x-matroska"
            clean.endsWith(".ts") -> "video/mp2t"
            else -> "video/*"
        }
    }
}
