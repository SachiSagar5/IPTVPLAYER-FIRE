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
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.unit.dp
import com.example.data.model.MediaItemEntity
import com.example.ui.screens.LiveTvChannelsScreen
import com.example.ui.screens.VistaarLiveTab
import com.example.ui.theme.StreamFlixTheme
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.StreamFlixUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

    @get:Rule
    val composeRule = createComposeRule()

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

    @Test
    fun `stalker portal client handles raw mac cookie, redirects, profile negotiation, and channel fallbacks`() {
        val expectedMac = "00:1A:79:F5:8F:95"
        val expectedSn = "99EB2A8128098"
        val expectedDevId = "01F71B517FE629CE5FB7158273354EDF361793DC5BB6C481C4957C3356040ABA"
        val expectedToken = "MAX4K_TOK_7788"

        val serverSocket = java.net.ServerSocket(0)
        val port = serverSocket.localPort
        val observedHandshakes = java.util.concurrent.atomic.AtomicInteger(0)
        val serverErrors = java.util.Collections.synchronizedList(mutableListOf<String>())
        val running = java.util.concurrent.atomic.AtomicBoolean(true)

        val serverThread = Thread {
            while (running.get()) {
                val client = try {
                    serverSocket.accept()
                } catch (_: Throwable) {
                    break
                }
                try {
                    client.use { socket ->
                        socket.soTimeout = 3000
                        val reader = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                        val requestLine = reader.readLine() ?: return@use
                        val headers = linkedMapOf<String, String>()
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                            val idx = line.indexOf(':')
                            if (idx > 0) {
                                headers[line.substring(0, idx).trim().lowercase()] =
                                    line.substring(idx + 1).trim()
                            }
                        }

                        val pathAndQuery = requestLine.split(' ').getOrNull(1).orEmpty()
                        val cookie = headers["cookie"].orEmpty()
                        val auth = headers["authorization"].orEmpty()

                        if (!cookie.contains("mac=$expectedMac")) {
                            serverErrors.add("Missing raw MAC cookie on $pathAndQuery: cookie='$cookie'")
                        }

                        fun sendResponse(status: String, extraHeaders: List<String>, body: String) {
                            val bodyBytes = body.toByteArray(Charsets.UTF_8)
                            val out = socket.getOutputStream()
                            val headerBlock = buildString {
                                append("HTTP/1.1 ").append(status).append("\r\n")
                                append("Content-Type: application/json; charset=utf-8\r\n")
                                append("Content-Length: ").append(bodyBytes.size).append("\r\n")
                                extraHeaders.forEach { append(it).append("\r\n") }
                                append("Connection: close\r\n\r\n")
                            }
                            out.write(headerBlock.toByteArray(Charsets.UTF_8))
                            out.write(bodyBytes)
                            out.flush()
                        }

                        when {
                            pathAndQuery.startsWith("/stalker_portal/server/load.php") -> {
                                sendResponse(
                                    "302 Found",
                                    listOf(
                                        "Location: http://127.0.0.1:$port/portal2/server/load.php?type=stb&action=handshake&token=&prehash=0&JsHttpRequest=1-xml",
                                        "Set-Cookie: mac=deleted",
                                        "Set-Cookie: PHPSESSID=sess9988"
                                    ),
                                    ""
                                )
                            }

                            pathAndQuery.startsWith("/portal2/server/load.php") &&
                                pathAndQuery.contains("action=handshake") -> {
                                observedHandshakes.incrementAndGet()
                                sendResponse(
                                    "200 OK",
                                    listOf("Set-Cookie: PHPSESSID=sess9988"),
                                    """{"js":{"token":"$expectedToken","random":"rnd123"}}"""
                                )
                            }

                            pathAndQuery.startsWith("/portal2/server/load.php") &&
                                pathAndQuery.contains("action=get_profile") -> {
                                if (auth != "Bearer $expectedToken") {
                                    serverErrors.add("Missing/wrong Authorization on get_profile: '$auth'")
                                }
                                if (!pathAndQuery.contains("sn=$expectedSn") ||
                                    !pathAndQuery.contains("device_id=$expectedDevId") ||
                                    !pathAndQuery.contains("device_id2=$expectedDevId")
                                ) {
                                    serverErrors.add("Missing SN/DeviceIDs on get_profile: $pathAndQuery")
                                }
                                sendResponse(
                                    "200 OK",
                                    emptyList(),
                                    """{"js":{"status":1,"mac":"$expectedMac","fname":"Max4K User"}}"""
                                )
                            }

                            pathAndQuery.startsWith("/portal2/server/load.php") &&
                                pathAndQuery.contains("action=get_genres") -> {
                                if (auth != "Bearer $expectedToken") {
                                    serverErrors.add("Missing Authorization on get_genres: '$auth'")
                                }
                                val body = if (pathAndQuery.contains("type=itv")) {
                                    """{"js":[{"id":"10","title":"Sports HD"}]}"""
                                } else {
                                    """{"js":[]}"""
                                }
                                sendResponse("200 OK", emptyList(), body)
                            }

                            pathAndQuery.startsWith("/portal2/server/load.php") &&
                                pathAndQuery.contains("action=get_all_channels") -> {
                                sendResponse("200 OK", emptyList(), """{"js":{"data":[]}}""")
                            }

                            pathAndQuery.startsWith("/portal2/server/load.php") &&
                                pathAndQuery.contains("action=get_ordered_list") &&
                                pathAndQuery.contains("type=itv") -> {
                                val body = if (pathAndQuery.contains("genre=10")) {
                                    """{"js":{"data":[{"id":"501","name":"Max4K Sports 1","number":"1","tv_genre_id":"10","cmds":[{"url":"http://cdn.max4k.test/live/501.m3u8"}]}]}}"""
                                } else {
                                    """{"js":{"data":[]}}"""
                                }
                                sendResponse("200 OK", emptyList(), body)
                            }

                            else -> sendResponse("200 OK", emptyList(), """{"js":{"data":[]}}""")
                        }
                    }
                } catch (_: Throwable) {
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            val client = StalkerPortalClient()
            val creds = com.example.data.stalker.StalkerCredentials(
                portalUrl = "http://127.0.0.1:$port/stalker_portal/c/",
                macAddress = expectedMac,
                serialNumber = expectedSn,
                deviceId1 = expectedDevId,
                deviceId2 = expectedDevId
            )

            val result = client.syncCatalog(creds, playlistId = 7L)
            assertEquals("http://127.0.0.1:$port/portal2/server/load.php", result.endpointUrl)
            assertFalse(result.usedAutoDerivedIdentity)
            assertEquals(1, observedHandshakes.get())
            assertEquals(1, result.liveCount)
            assertEquals("Max4K Sports 1", result.items.first().title)
            assertEquals("Sports HD", result.items.first().groupTitle)
            assertEquals("http://cdn.max4k.test/live/501.m3u8", result.items.first().streamUrl)
            assertTrue("Unexpected server errors: $serverErrors", serverErrors.isEmpty())
        } finally {
            running.set(false)
            runCatching { serverSocket.close() }
        }
    }

    @Test
    fun `stalker portal client supports token-free reseller portals`() {
        val serverSocket = java.net.ServerSocket(0)
        val port = serverSocket.localPort
        val running = java.util.concurrent.atomic.AtomicBoolean(true)

        val serverThread = Thread {
            while (running.get()) {
                val client = try {
                    serverSocket.accept()
                } catch (_: Throwable) {
                    break
                }
                try {
                    client.use { socket ->
                        socket.soTimeout = 3000
                        val reader = socket.getInputStream().bufferedReader(Charsets.UTF_8)
                        val requestLine = reader.readLine() ?: return@use
                        while (true) {
                            val line = reader.readLine() ?: break
                            if (line.isEmpty()) break
                        }
                        val path = requestLine.split(' ').getOrNull(1).orEmpty()
                        val body = when {
                            path.contains("action=handshake") -> """{"js":{"token":""}}"""
                            path.contains("action=get_profile") -> """{"js":{"id":"42","mac":"00:1A:79:F5:8F:95"}}"""
                            path.contains("action=get_genres") && path.contains("type=itv") -> """{"js":[{"id":"1","title":"General"}]}"""
                            path.contains("action=get_all_channels") ->
                                """{"js":{"data":[{"id":"77","name":"Reseller News HD","number":"7","tv_genre_id":"1","cmd":"http://cdn.test/77.ts"}]}}"""
                            else -> """{"js":{"data":[]}}"""
                        }
                        val bytes = body.toByteArray(Charsets.UTF_8)
                        val out = socket.getOutputStream()
                        out.write(
                            ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n")
                                .toByteArray(Charsets.UTF_8)
                        )
                        out.write(bytes)
                        out.flush()
                    }
                } catch (_: Throwable) {
                }
            }
        }
        serverThread.isDaemon = true
        serverThread.start()

        try {
            val client = StalkerPortalClient()
            val creds = com.example.data.stalker.StalkerCredentials(
                portalUrl = "http://127.0.0.1:$port/stalker_portal/c/",
                macAddress = "00:1A:79:F5:8F:95"
            )
            val result = client.syncCatalog(creds, playlistId = 8L)
            assertEquals(1, result.liveCount)
            assertEquals("Reseller News HD", result.items.first().title)
        } finally {
            running.set(false)
            runCatching { serverSocket.close() }
        }
    }

    @Test
    fun `live tv mini player starts playing only after 2 seconds when user moves to a channel`() {
        val ch1 = MediaItemEntity(
            id = 101L,
            playlistId = 1L,
            title = "Channel One",
            groupTitle = "News",
            channelNumber = 1,
            streamUrl = "http://cdn.test/ch1.m3u8",
            contentType = ContentType.LIVE_TV
        )
        val ch2 = MediaItemEntity(
            id = 102L,
            playlistId = 1L,
            title = "Channel Two",
            groupTitle = "News",
            channelNumber = 2,
            streamUrl = "http://cdn.test/ch2.m3u8",
            contentType = ContentType.LIVE_TV
        )
        val ch3 = MediaItemEntity(
            id = 103L,
            playlistId = 1L,
            title = "Channel Three",
            groupTitle = "News",
            channelNumber = 3,
            streamUrl = "http://cdn.test/ch3.m3u8",
            contentType = ContentType.LIVE_TV
        )

        val resolvedChannelIds = mutableListOf<Long>()
        val uiState = StreamFlixUiState(
            currentDestination = AppDestination.LIVE_TV,
            isCatalogLoaded = true,
            showProfilePicker = false,
            liveItems = listOf(ch1, ch2, ch3)
        )

        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            StreamFlixTheme {
                LiveTvChannelsScreen(
                    uiState = uiState,
                    isWideScreen = true,
                    isItemLocked = { false },
                    onPlayClick = {},
                    onExternalPlayClick = {},
                    onToggleFavoriteChannel = {},
                    onOpenJioTvLogin = {},
                    onSyncJioTv = {},
                    onOpenCategoryManager = {},
                    onOpenPlaylists = {},
                    initialTab = VistaarLiveTab.ALL,
                    onResolvePreviewStream = { item, _ ->
                        resolvedChannelIds.add(item.id)
                        Result.failure(IllegalStateException("offline"))
                    }
                )
            }
        }

        // Before 2s passes, user moves rapidly to ch2 then settles on ch3
        composeRule.mainClock.advanceTimeBy(800L)
        assertTrue(resolvedChannelIds.isEmpty())

        composeRule.onNodeWithTag("vistaar_channel_row_102").performClick()
        composeRule.mainClock.advanceTimeBy(1_000L)
        assertTrue("Rapid move past ch2 should not trigger ch1 or ch2", resolvedChannelIds.isEmpty())

        composeRule.onNodeWithTag("vistaar_channel_row_103").performClick()
        composeRule.mainClock.advanceTimeBy(1_900L)
        assertTrue("Must still wait full 2 seconds on ch3", resolvedChannelIds.isEmpty())

        // Crossing 2,000ms on ch3 triggers mini-player stream resolution once for ch3
        composeRule.mainClock.advanceTimeBy(200L)
        composeRule.waitForIdle()
        assertEquals(listOf(103L), resolvedChannelIds)
    }

    @Test
    fun `who is watching screen shows only family and kids profiles`() {
        val defaults = com.example.data.model.defaultUserProfiles()
        assertEquals(listOf("family", "kids"), defaults.map { it.id })
        assertEquals(listOf("Family", "Kids"), defaults.map { it.name })
        assertEquals("family", AppSettings().activeProfileId)
        assertEquals("Family", AppSettings().profileName)

        composeRule.setContent {
            StreamFlixTheme {
                com.example.ui.screens.WhoIsWatchingScreen(
                    profiles = defaults,
                    activeProfileId = "family",
                    hasParentalPin = false,
                    onSelectProfile = {},
                    onAddProfile = { _, _, _ -> },
                    onUpdateProfile = {},
                    onDeleteProfile = {}
                )
            }
        }

        composeRule.onNodeWithTag("profile_tile_family").assertExists()
        composeRule.onNodeWithTag("profile_tile_kids").assertExists()
        composeRule.onNodeWithTag("profile_tile_main").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_tile_cinema").assertDoesNotExist()
        composeRule.onNodeWithTag("profile_add_tile").assertDoesNotExist()
    }

    @Test
    fun `git app updater selects release apk and checks latest release endpoint`() {
        val sampleJson = """
            {
              "tag_name": "v1.2.0",
              "name": "Vistaar 1.2.0",
              "body": "Bug fixes and faster live channel previews.",
              "draft": false,
              "published_at": "2026-12-18T12:00:00Z",
              "html_url": "https://github.com/acme/vistaar-tv/releases/tag/v1.2.0",
              "assets": [
                {
                  "name": "app-debug.apk",
                  "browser_download_url": "https://github.com/acme/vistaar-tv/releases/download/v1.2.0/app-debug.apk",
                  "size": 12000000
                },
                {
                  "name": "vistaar-universal-release.apk",
                  "browser_download_url": "https://github.com/acme/vistaar-tv/releases/download/v1.2.0/vistaar-universal-release.apk",
                  "size": 14500000
                }
              ]
            }
        """.trimIndent()

        val parsed = com.example.data.update.GitAppUpdater.parseLatestReleaseJson(sampleJson, "1.1.0")
        assertTrue(parsed.isSuccess)
        val release = parsed.getOrThrow()
        org.junit.Assert.assertNotNull(release)
        assertEquals("v1.2.0", release!!.tagName)
        assertEquals("1.2.0", release.versionName)
        assertEquals("vistaar-universal-release.apk", release.apkFileName)

        // Same version returns null (up to date)
        val upToDate = com.example.data.update.GitAppUpdater.parseLatestReleaseJson(sampleJson, "1.2.0")
        assertTrue(upToDate.isSuccess)
        org.junit.Assert.assertNull(upToDate.getOrThrow())

        // Verify real HTTP check against a local mock GitHub Releases server
        val server = java.net.ServerSocket(0, 1, java.net.InetAddress.getByName("127.0.0.1"))
        val port = server.localPort
        var requestedPath = ""
        val serverThread = Thread {
            server.use { ss ->
                ss.soTimeout = 5000
                ss.accept().use { socket ->
                    val reader = java.io.BufferedReader(java.io.InputStreamReader(socket.getInputStream()))
                    requestedPath = reader.readLine().orEmpty()
                    while (true) {
                        val line = reader.readLine() ?: break
                        if (line.isEmpty()) break
                    }
                    val bytes = sampleJson.toByteArray(Charsets.UTF_8)
                    val out = socket.getOutputStream()
                    out.write(
                        ("HTTP/1.1 200 OK\r\n" +
                            "Content-Type: application/json\r\n" +
                            "Content-Length: ${bytes.size}\r\n" +
                            "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8)
                    )
                    out.write(bytes)
                    out.flush()
                }
            }
        }
        serverThread.start()

        val checkResult = kotlinx.coroutines.runBlocking {
            com.example.data.update.GitAppUpdater.checkForUpdate(
                repoInput = "https://github.com/acme/vistaar-tv",
                currentVersionName = "1.1.0",
                apiBaseUrl = "http://127.0.0.1:$port"
            )
        }
        serverThread.join(5000)

        assertTrue("Expected /repos/acme/vistaar-tv/releases/latest, got: $requestedPath", requestedPath.contains("/repos/acme/vistaar-tv/releases/latest"))
        assertTrue(checkResult.isSuccess)
        assertEquals("v1.2.0", checkResult.getOrThrow()?.tagName)
    }

    @Test
    fun `settings screen shows app updates card and saves repo`() {
        var savedRepo: String? = null
        var checkedOverride: String? = null

        val uiState = StreamFlixUiState(
            currentDestination = AppDestination.SETTINGS,
            isCatalogLoaded = true,
            showProfilePicker = false,
            settings = AppSettings(updateRepoSlug = "acme/vistaar-tv", autoCheckUpdates = true)
        )

        composeRule.setContent {
            StreamFlixTheme {
                com.example.ui.screens.SettingsScreen(
                    uiState = uiState,
                    onSetProfileName = {},
                    onToggleParental = {},
                    onSetOrChangePin = {},
                    onToggleKidsMode = {},
                    onToggleSessionUnlock = {},
                    onSelectPlayerMode = {},
                    onSelectExternalPackage = {},
                    onSetAutoPlayNextEpisode = {},
                    onSetAutoRefreshIntervalHours = {},
                    onExportBackup = {},
                    onRestoreBackup = {},
                    onOpenCategoryManager = {},
                    onExportMacPortalToM3u = { _, _, _, _, _ -> },
                    onOpenQrPhoneSync = {},
                    onOpenPlaylistsScreen = {},
                    onSaveUpdateRepo = { savedRepo = it },
                    onCheckForUpdates = { checkedOverride = it }
                )
            }
        }

        composeRule.onNodeWithTag("settings_current_version_text").performScrollTo().assertExists()
        composeRule.onNodeWithTag("settings_save_update_repo_button").performScrollTo().performClick()
        composeRule.onNodeWithTag("settings_check_updates_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertEquals("acme/vistaar-tv", savedRepo)
        assertEquals("acme/vistaar-tv", checkedOverride)
    }

    @Test
    fun `cinema hero stage and category filter bar render sanitized metadata and far-right manage groups`() {
        val movie1 = MediaItemEntity(
            id = 501L,
            playlistId = 1L,
            title = "EN - Dune Part Two 4K HDR",
            groupTitle = "EN|4K|MOVIES",
            year = "2024",
            durationMs = 9_960_000L, // 2h 46m
            streamUrl = "http://cdn.test/dune.mkv",
            contentType = ContentType.MOVIE
        )
        val movie2 = MediaItemEntity(
            id = 502L,
            playlistId = 1L,
            title = "Arrival 1080P",
            groupTitle = "Sci-Fi",
            year = "2016",
            streamUrl = "http://cdn.test/arrival.mkv",
            contentType = ContentType.MOVIE
        )

        var manageClicked = false
        var selectedCat: String? = "Sci-Fi"

        composeRule.setContent {
            StreamFlixTheme {
                androidx.compose.foundation.layout.Column {
                    com.example.ui.components.CinemaHeroStage(
                        candidates = listOf(movie1, movie2),
                        activeItem = movie1,
                        isLocked = false,
                        isWideScreen = true,
                        heroHeight = 360.dp,
                        onSelectHeroItem = {},
                        onPlay = {},
                        onToggleWatchlist = {},
                        onOpenDetails = {}
                    )
                    com.example.ui.components.CinemaCategoryFilterBar(
                        categories = listOf("4K Movies", "Sci-Fi", "Hindi"),
                        selectedCategory = selectedCat,
                        pinnedCategories = emptyList(),
                        hiddenCount = 0,
                        onSelectCategory = { selectedCat = it },
                        onOpenCategoryManager = { manageClicked = true }
                    )
                }
            }
        }

        composeRule.onNodeWithTag("cinema_hero_stage").assertExists()
        composeRule.onNodeWithTag("cinema_hero_title").assertExists()
        composeRule.onNodeWithTag("cinema_hero_quality_badge").assertExists()
        composeRule.onNodeWithTag("hero_play_button").assertExists()
        composeRule.onNodeWithTag("hero_watchlist_button").assertExists()
        composeRule.onNodeWithTag("hero_info_button").assertExists()
        composeRule.onNodeWithTag("hero_switcher_thumb_502").assertExists()
        composeRule.onNodeWithTag("filter_cat_all").performClick()
        composeRule.onNodeWithTag("manage_groups_button").performClick()
        composeRule.waitForIdle()

        assertEquals(null, selectedCat)
        assertTrue(manageClicked)
    }

    @Test
    fun `home section uses cinema hero stage and keeps jio tv login banner intact`() {
        val movie = MediaItemEntity(
            id = 601L,
            playlistId = 1L,
            title = "EN - Interstellar 4K HDR",
            groupTitle = "4K Movies",
            year = "2014",
            streamUrl = "http://cdn.test/interstellar.mkv",
            contentType = ContentType.MOVIE
        )
        val liveCh = MediaItemEntity(
            id = 602L,
            playlistId = 1L,
            title = "Aaj Tak HD",
            groupTitle = "News",
            streamUrl = "http://cdn.test/aajtak.m3u8",
            contentType = ContentType.LIVE_TV,
            ratingLabel = "HD"
        )
        var jioLoginClicked = false

        val uiState = StreamFlixUiState(
            currentDestination = AppDestination.HOME,
            isCatalogLoaded = true,
            showProfilePicker = false,
            allItems = listOf(movie, liveCh),
            movieItems = listOf(movie),
            liveItems = listOf(liveCh)
        )

        composeRule.setContent {
            StreamFlixTheme {
                com.example.ui.screens.BrowseScreen(
                    uiState = uiState,
                    isWideScreen = true,
                    isItemLocked = { false },
                    isSeriesLocked = { false },
                    onCardFocused = {},
                    onSelectCategory = {},
                    onMediaClick = {},
                    onInfoClick = {},
                    onSeriesClick = {},
                    onPlayClick = {},
                    onExternalPlayClick = {},
                    onToggleWatchlist = {},
                    onToggleFavoriteChannel = {},
                    onOpenCategoryManager = {},
                    onOpenPlaylists = {},
                    onToggleUnlockSession = {},
                    onOpenJioTvLogin = { jioLoginClicked = true }
                )
            }
        }

        composeRule.onNodeWithTag("cinema_hero_stage").assertExists()
        composeRule.onNodeWithTag("cinema_hero_title").assertExists()
        composeRule.onNodeWithTag("dashboard_jiotv_banner").performScrollTo().assertExists()
        composeRule.onNodeWithTag("dashboard_jiotv_signin_button").performScrollTo().performClick()
        composeRule.waitForIdle()

        assertTrue(jioLoginClicked)
    }

    @Test
    fun `splash screen renders branding and auto dismisses`() {
        var dismissed = false
        composeRule.mainClock.autoAdvance = false
        composeRule.setContent {
            StreamFlixTheme {
                com.example.ui.screens.StreamFlixSplashScreen(
                    autoDismissDelayMs = 1800L,
                    onReadyToDismiss = { dismissed = true }
                )
            }
        }

        composeRule.mainClock.advanceTimeBy(600L)
        composeRule.onNodeWithTag("splash_screen").assertExists()
        composeRule.onNodeWithTag("splash_emblem").assertExists()
        composeRule.onNodeWithTag("splash_wordmark").assertExists()
        composeRule.onNodeWithTag("splash_loading_indicator").assertExists()
        assertFalse(dismissed)

        composeRule.mainClock.advanceTimeBy(1400L)
        assertTrue(dismissed)
    }
}
