package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.backup.StreamFlixBackupManager
import com.example.data.model.AppSettings
import com.example.data.model.ContentType
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.model.UserProfile
import com.example.data.parser.M3uParser
import com.example.data.parser.StarterCatalogM3u
import com.example.data.stalker.StalkerPortalClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @Test
    fun `read app name string from context`() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        val appName = context.getString(R.string.app_name)
        assertEquals("StreamFlix", appName)
    }

    @Test
    fun `m3u parser classifies live tv, movies, series, and adult items`() {
        val items = M3uParser.parse(StarterCatalogM3u.SAMPLE_M3U_CONTENT, playlistId = 1L)
        assertTrue(items.any { it.contentType == ContentType.LIVE_TV })
        assertTrue(items.any { it.contentType == ContentType.MOVIE })
        assertTrue(items.any { it.contentType == ContentType.SERIES && it.seriesName == "Neon Horizon" && it.seasonNumber == 2 })
        assertTrue(items.any { it.isAdult })
    }

    @Test
    fun `stalker portal utilities validate mac and parse ffmpeg cmd urls`() {
        val normalized = StalkerPortalClient.normalizeMac("00-1a-79-ab-cd-ef")
        assertEquals("00:1A:79:AB:CD:EF", normalized)
        assertTrue(StalkerPortalClient.isValidMac(normalized))
        assertTrue(StalkerPortalClient.isValidMac(StalkerPortalClient.generateRandomMagMac()))
        assertEquals(
            "http://stream.example.com/live/101.m3u8",
            StalkerPortalClient.cleanCmdUrl("ffrt http://stream.example.com/live/101.m3u8")
        )
    }

    @Test
    fun `backup manager round trips portals, settings, and remaps favorite channel ids`() {
        val macPortal = PlaylistEntity(
            id = 7L,
            name = "Living Room MAG",
            sourceUrl = "http://portal.example.com/stalker_portal/c/",
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            macAddress = "00:1A:79:AB:CD:EF",
            serialNumber = "3CD783AD56872",
            deviceId1 = "DEV1HEX",
            deviceId2 = "DEV2HEX",
            portalEndpoint = "http://portal.example.com/stalker_portal/server/load.php",
            isActive = true
        )
        val builtIn = PlaylistEntity(
            id = 99L,
            name = "Starter",
            sourceUrl = "local://starter",
            isBuiltIn = true
        )
        val settings = AppSettings(
            parentalEnabled = true,
            parentalPinHash = "hash123",
            kidsModeEnabled = false,
            lockedGroups = setOf("Adult 18+"),
            playerMode = PlayerMode.ALWAYS_ASK,
            preferredExternalPackage = "org.videolan.vlc",
            profileName = "Ravi",
            activeProfileId = "p_ravi",
            profiles = listOf(
                UserProfile("p_ravi", "Ravi", avatarIndex = 2, isKids = false),
                UserProfile("p_kids", "Kids", avatarIndex = 4, isKids = true)
            ),
            favoriteChannelKeys = setOf("7:udaya tv hd"),
            hiddenCategories = setOf("News 24x7"),
            pinnedCategories = listOf("IN | KANNADA", "Sports HD"),
            autoPlayNextEpisode = false,
            autoRefreshIntervalHours = 72
        )

        val json = StreamFlixBackupManager.serializeBackup(
            playlists = listOf(macPortal, builtIn),
            settings = settings,
            exportedAtMs = 1_750_000_000_000L
        )
        val parsed = StreamFlixBackupManager.parseBackup(json).getOrThrow()
        assertEquals(StreamFlixBackupManager.BACKUP_SCHEMA_VERSION, parsed.schemaVersion)
        assertEquals(1, parsed.playlists.size)
        val restoredPortal = parsed.playlists.first()
        assertEquals("Living Room MAG", restoredPortal.name)
        assertEquals("00:1A:79:AB:CD:EF", restoredPortal.macAddress)
        assertEquals("3CD783AD56872", restoredPortal.serialNumber)
        assertEquals("DEV1HEX", restoredPortal.deviceId1)
        assertEquals("DEV2HEX", restoredPortal.deviceId2)

        assertEquals(72, parsed.settings.autoRefreshIntervalHours)
        assertFalse(parsed.settings.autoPlayNextEpisode)
        assertEquals(listOf("IN | KANNADA", "Sports HD"), parsed.settings.pinnedCategories)
        assertEquals(setOf("News 24x7"), parsed.settings.hiddenCategories)
        assertEquals(setOf("Adult 18+"), parsed.settings.lockedGroups)
        assertEquals(PlayerMode.ALWAYS_ASK, parsed.settings.playerMode)
        assertEquals(2, parsed.settings.profiles.size)

        val matchKey = StreamFlixBackupManager.playlistMatchKey(
            restoredPortal.sourceType,
            restoredPortal.sourceUrl,
            restoredPortal.macAddress
        )
        val remapped = StreamFlixBackupManager.remapFavoriteKeys(
            portableEntries = parsed.portableFavorites,
            fallbackRawKeys = parsed.settings.favoriteChannelKeys,
            playlistIdByMatchKey = mapOf(matchKey to 42L)
        )
        assertEquals(setOf("42:udaya tv hd"), remapped)
        assertTrue(StreamFlixBackupManager.parseBackup("not a backup").isFailure)
    }
}
