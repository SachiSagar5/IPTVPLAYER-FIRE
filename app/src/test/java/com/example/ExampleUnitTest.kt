package com.example

import com.example.data.backup.AutoRefreshPolicy
import com.example.data.backup.StreamFlixBackupManager
import com.example.data.jiotv.JioTvClient
import com.example.data.jiotv.JioTvMetadata
import com.example.data.jiotv.JioTvSession
import com.example.data.model.AppSettings
import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlayerMode
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
import com.example.data.model.UserProfile
import com.example.data.network.PhoneCredentialSyncServer
import com.example.data.network.PhoneSyncedMacCredentials
import com.example.data.parser.CredentialAutoDetector
import com.example.data.parser.DetectedCredentials
import com.example.data.parser.M3uExporter
import com.example.data.parser.M3uParser
import com.example.data.parser.StarterCatalogM3u
import androidx.media3.common.MimeTypes
import com.example.data.stalker.StalkerPortalClient
import com.example.player.StreamPlayerEngine
import com.example.player.VodSeekController
import com.example.player.VodSeekState
import okhttp3.FormBody
import okhttp3.OkHttpClient
import okhttp3.Request
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit

class ExampleUnitTest {

    @Test
    fun m3uParser_classifiesLiveMoviesSeriesAndAdult() {
        val items = M3uParser.parse(StarterCatalogM3u.SAMPLE_M3U_CONTENT, playlistId = 1L)
        assertTrue(items.any { it.contentType == ContentType.LIVE_TV })
        assertTrue(items.any { it.contentType == ContentType.MOVIE })
        assertTrue(items.any { it.contentType == ContentType.SERIES && it.seriesName == "Neon Horizon" && it.seasonNumber == 2 })
        assertTrue(items.any { it.isAdult })
    }

    @Test
    fun stalkerClient_validatesMacRefererAndCommands() {
        val normalized = StalkerPortalClient.normalizeMac("00-1a-79-ab-cd-ef")
        assertEquals("00:1A:79:AB:CD:EF", normalized)
        assertTrue(StalkerPortalClient.isValidMac(normalized))
        assertTrue(StalkerPortalClient.isValidMac(StalkerPortalClient.generateRandomMagMac()))
        assertEquals(
            "http://stream.example.com/live/101.m3u8",
            StalkerPortalClient.cleanCmdUrl("ffrt http://stream.example.com/live/101.m3u8")
        )
        assertEquals(
            "http://portal.example.com/stalker_portal/c/",
            StalkerPortalClient.deriveReferer("http://portal.example.com/stalker_portal/server/load.php")
        )
        assertEquals(
            "http://portal.example.com/c/",
            StalkerPortalClient.deriveReferer("http://portal.example.com/portal.php")
        )
        val sn = StalkerPortalClient.deriveSerialFromMac(normalized)
        assertEquals(13, sn.length)
        val devId = StalkerPortalClient.deriveDeviceId(normalized, sn)
        assertEquals(64, devId.length)
    }

    @Test
    fun mediaItem_resumePositionAndFormatting() {
        val movie = MediaItemEntity(
            playlistId = 1L,
            title = "Sample Film",
            streamUrl = "http://example.com/movie.mp4",
            contentType = ContentType.MOVIE,
            lastPositionMs = 15 * 60_000L + 30_000L, // 15:30
            durationMs = 90 * 60_000L // 1:30:00
        )
        assertTrue(movie.hasResumePosition)
        assertEquals("15:30", movie.formattedResumeTime())
        assertEquals("1h 14m left", movie.formattedRemainingTime())

        val liveChannel = movie.copy(contentType = ContentType.LIVE_TV)
        assertFalse(liveChannel.hasResumePosition)
    }

    @Test
    fun stalkerClient_serializesAndParsesHeaders() {
        val raw = StalkerPortalClient.serializeHeaders(
            linkedMapOf(
                "Cookie" to "mac=00%3A1A%3A79%3A00%3A00%3A01; PHPSESSID=abc123",
                "Referer" to "http://portal.example.com/stalker_portal/c/",
                "Authorization" to "Bearer tok_xyz",
                "X-User-Agent" to StalkerPortalClient.MAG_X_USER_AGENT
            )
        )
        val parsed = StalkerPortalClient.parseHeaders(raw)
        assertEquals("http://portal.example.com/stalker_portal/c/", parsed["Referer"])
        assertEquals("Bearer tok_xyz", parsed["Authorization"])
        assertEquals(StalkerPortalClient.MAG_X_USER_AGENT, parsed["X-User-Agent"])

        val legacyCookie = StalkerPortalClient.parseHeaders("mac=00%3A1A%3A79%3A00%3A00%3A01; stb_lang=en")
        assertEquals("mac=00%3A1A%3A79%3A00%3A00%3A01; stb_lang=en", legacyCookie["Cookie"])
    }

    @Test
    fun audioTrackHelper_resolvesLanguageDisplayNames() {
        assertEquals("English", com.example.ui.components.resolveLanguageDisplayName("en"))
        assertEquals("Hindi", com.example.ui.components.resolveLanguageDisplayName("hi"))
        assertEquals("Spanish", com.example.ui.components.resolveLanguageDisplayName("es"))
        assertEquals("", com.example.ui.components.resolveLanguageDisplayName("und"))
    }

    @Test
    fun m3uExporter_exportsLiveMoviesAndSeriesToValidM3u() {
        val portal = PlaylistEntity(
            id = 42L,
            name = "Fusion 4K",
            sourceUrl = "http://portal.example.com/stalker_portal/server/load.php",
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            macAddress = "00:1A:79:12:34:56"
        )
        val items = listOf(
            MediaItemEntity(
                playlistId = 42L,
                title = "Sports HD",
                streamUrl = "",
                stalkerCmd = "ffrt http://cdn.example.com/live/101.ts",
                groupTitle = "Sports",
                channelNumber = 101,
                contentType = ContentType.LIVE_TV,
                userAgent = StalkerPortalClient.MAG_USER_AGENT
            ),
            MediaItemEntity(
                playlistId = 42L,
                title = "Cyber Dawn",
                streamUrl = "http://cdn.example.com/vod/cyber_dawn.mp4",
                groupTitle = "Action",
                contentType = ContentType.MOVIE
            ),
            MediaItemEntity(
                playlistId = 42L,
                title = "Pilot",
                streamUrl = "http://cdn.example.com/series/ep1.mkv",
                groupTitle = "Sci-Fi",
                contentType = ContentType.SERIES,
                seriesName = "Starlight",
                seasonNumber = 1,
                episodeNumber = 1
            )
        )

        val result = M3uExporter.exportPlaylistToM3u(portal, items)
        assertEquals(3, result.totalCount)
        assertEquals(1, result.liveCount)
        assertEquals(1, result.movieCount)
        assertEquals(1, result.seriesCount)
        assertTrue(result.m3uText.startsWith("#EXTM3U"))
        assertTrue(result.m3uText.contains("http://cdn.example.com/live/101.ts"))
        assertTrue(result.m3uText.contains("Movies - Action"))
        assertTrue(result.m3uText.contains("Starlight S01E01 - Pilot"))
        assertTrue(result.suggestedFileName.endsWith(".m3u"))

        val reparsed = M3uParser.parse(result.m3uText, playlistId = 99L)
        assertEquals(3, reparsed.size)
        assertTrue(reparsed.any { it.contentType == ContentType.LIVE_TV })
        assertTrue(reparsed.any { it.contentType == ContentType.MOVIE })
        assertTrue(reparsed.any { it.contentType == ContentType.SERIES })
    }

    @Test
    fun phoneCredentialSyncServer_enforcesTokenAndSyncsSubmittedCredentials() {
        val server = PhoneCredentialSyncServer()
        val latch = CountDownLatch(1)
        var received: PhoneSyncedMacCredentials? = null

        try {
            server.start { creds ->
                received = creds
                latch.countDown()
            }

            // Wait briefly for server socket to bind
            val deadline = System.currentTimeMillis() + 3000L
            while (server.state.value.port == 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(30L)
            }
            val session = server.state.value
            assertTrue("QR sync server should bind a port", session.port > 0)
            val token = session.pairingUrl.substringAfter("?t=")
            assertTrue(token.length >= 16)

            val http = OkHttpClient()
            val baseUrl = "http://127.0.0.1:${session.port}"

            // 1. Missing/invalid token must be rejected with 403
            http.newCall(Request.Builder().url("$baseUrl/?t=wrongtoken").build()).execute().use { res ->
                assertEquals(403, res.code)
            }

            // 2. Valid token serves mobile HTML credential form
            http.newCall(Request.Builder().url("$baseUrl/?t=$token").build()).execute().use { res ->
                assertEquals(200, res.code)
                val body = res.body?.string().orEmpty()
                assertTrue(body.contains("Sync MAC Portal to TV"))
                assertTrue(body.contains("name=\"mac_address\""))
            }

            // 3. Submitting credentials syncs directly into callback
            val form = FormBody.Builder()
                .add("token", token)
                .add("name", "Living Room Portal")
                .add("portal_url", "http://portal.example.com/stalker_portal/server/load.php")
                .add("mac_address", "00-1a-79-aa-bb-cc")
                .add("serial_number", "SN1234567890A")
                .add("device_id1", "DEVID1HEX")
                .add("device_id2", "")
                .add("auto_connect", "1")
                .build()

            http.newCall(Request.Builder().url("$baseUrl/submit").post(form).build()).execute().use { res ->
                assertEquals(200, res.code)
                assertTrue(res.body?.string().orEmpty().contains("Synced to StreamFlix!"))
            }

            assertTrue(latch.await(3, TimeUnit.SECONDS))
            assertNotNull(received)
            assertEquals("Living Room Portal", received?.name)
            assertEquals("00:1A:79:AA:BB:CC", received?.macAddress)
            assertEquals("SN1234567890A", received?.serialNumber)
            assertEquals("DEVID1HEX", received?.deviceId1)
            assertEquals("DEVID1HEX", received?.deviceId2)
            assertTrue(received?.autoConnect == true)
        } finally {
            server.stop()
        }
    }

    @Test
    fun kannadaPriority_sortsChannelsGroupsAndMoviesFirst() {
        val groups = CatalogPriority.sortCategoriesKannadaFirst(
            listOf("Action Movies", "Hindi Live", "IN | KANNADA", "Sandalwood Movies", "English News")
        )
        assertEquals("IN | KANNADA", groups[0])
        assertEquals("Sandalwood Movies", groups[1])

        val movies = CatalogPriority.sortItemsKannadaFirst(
            listOf(
                MediaItemEntity(playlistId = 1L, title = "Alpha", streamUrl = "http://a", groupTitle = "Action", contentType = ContentType.MOVIE),
                MediaItemEntity(playlistId = 1L, title = "Kantara (Kannada)", streamUrl = "http://b", groupTitle = "Indian Movies", contentType = ContentType.MOVIE),
                MediaItemEntity(playlistId = 1L, title = "KGF Chapter 2", streamUrl = "http://c", groupTitle = "Kannada Movies", contentType = ContentType.MOVIE),
                MediaItemEntity(playlistId = 1L, title = "Udaya TV HD", streamUrl = "http://d", groupTitle = "India General", contentType = ContentType.LIVE_TV)
            )
        )
        assertEquals("KGF Chapter 2", movies[0].title)
        assertEquals("Kantara (Kannada)", movies[1].title)
        assertEquals("Udaya TV HD", movies[2].title)
        assertEquals("Alpha", movies[3].title)

        // Ensure non-Kannada words containing 'kan' substring are not false positives
        assertFalse(CatalogPriority.isKannadaText("Kansas News"))
        assertFalse(CatalogPriority.isKannadaText("Balkan Cinema"))
        assertTrue(CatalogPriority.isKannadaText("IN | KAN HD"))
    }

    @Test
    fun stalkerExport_rewritesLocalhostAndDetectsDeterministicTemplates() {
        assertTrue(StalkerPortalClient.isLocalhostUrl("http://localhost/ch/7470"))
        assertTrue(StalkerPortalClient.isLocalhostUrl("http://127.0.0.1:8080/ch/7470"))
        assertFalse(StalkerPortalClient.isLocalhostUrl("http://tv.fusion4k.cc:8080/live/u/p/7470.ts"))

        assertEquals(
            "http://tv.fusion4k.cc:8080/ch/7470",
            StalkerPortalClient.rewriteLocalhostToOrigin(
                "http://localhost/ch/7470",
                "http://tv.fusion4k.cc:8080/stalker_portal/server/load.php"
            )
        )
        assertEquals(
            "7470",
            StalkerPortalClient.extractStreamIdFromCmd("ffrt http://localhost/ch/7470")
        )
        assertEquals(
            "12345",
            StalkerPortalClient.extractStreamIdFromCmd("/media/file_12345.mpg")
        )

        // Deterministic template detected cleanly
        val template = StalkerPortalClient.detectDeterministicTemplate(
            id1 = "7470",
            resolvedUrl1 = "http://cdn.fusion4k.cc:8080/live/user1/pass1/7470.ts",
            id2 = "8123",
            resolvedUrl2 = "http://cdn.fusion4k.cc:8080/live/user1/pass1/8123.ts"
        )
        assertEquals("http://cdn.fusion4k.cc:8080/live/user1/pass1/{STREAM_ID}.ts", template)

        // Per-stream play_token must NOT collapse to a static template
        val tokenTemplate = StalkerPortalClient.detectDeterministicTemplate(
            id1 = "7470",
            resolvedUrl1 = "http://cdn.fusion4k.cc/play/live.php?mac=00:1A:79:00:00:01&stream=7470&play_token=abc111",
            id2 = "8123",
            resolvedUrl2 = "http://cdn.fusion4k.cc/play/live.php?mac=00:1A:79:00:00:01&stream=8123&play_token=xyz222"
        )
        assertEquals(null, tokenTemplate)

        // Exporter must never write http://localhost/... even as a fallback and must include referrer header
        val portal = PlaylistEntity(
            id = 55L,
            name = "Fusion MAC",
            sourceUrl = "http://tv.fusion4k.cc:8080/stalker_portal/server/load.php",
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            macAddress = "00:1A:79:12:34:56"
        )
        val exported = M3uExporter.exportPlaylistToM3u(
            playlist = portal,
            items = listOf(
                MediaItemEntity(
                    playlistId = 55L,
                    title = "Udaya TV HD",
                    streamUrl = "http://localhost/ch/7470",
                    stalkerCmd = "ffrt http://localhost/ch/7470",
                    groupTitle = "IN | KANNADA",
                    contentType = ContentType.LIVE_TV,
                    userAgent = StalkerPortalClient.MAG_USER_AGENT
                )
            )
        )
        assertFalse(exported.m3uText.contains("http://localhost"))
        assertTrue(exported.m3uText.contains("http://tv.fusion4k.cc:8080/ch/7470"))
        assertTrue(
            exported.m3uText.contains(
                "#EXTVLCOPT:http-referrer=http://tv.fusion4k.cc:8080/stalker_portal/c/"
            )
        )
    }

    @Test
    fun streamPlayerEngine_providesDeepBufferProfilesAndInfersMimeTypes() {
        val liveCfg = StreamPlayerEngine.bufferConfigFor(ContentType.LIVE_TV)
        val movieCfg = StreamPlayerEngine.bufferConfigFor(ContentType.MOVIE)
        val seriesCfg = StreamPlayerEngine.bufferConfigFor(ContentType.SERIES)

        // Fast-zap Live TV buffer (500ms first-frame + 10-25s cushion) and memory-safe bounded VOD seek buffer
        assertTrue(liveCfg.minBufferMs >= 10_000)
        assertTrue(liveCfg.maxBufferMs >= 25_000)
        assertTrue(liveCfg.bufferForPlaybackMs <= 600)
        assertTrue(liveCfg.targetBufferBytes in (8 * 1024 * 1024)..(16 * 1024 * 1024))
        assertTrue(liveCfg.stallWatchdogTimeoutMs <= 10_000L)
        assertTrue(movieCfg.minBufferMs in 6_000..15_000)
        assertTrue(movieCfg.maxBufferMs in 15_000..25_000)
        assertTrue(movieCfg.bufferForPlaybackMs <= 1_200)
        assertTrue(movieCfg.bufferForPlaybackAfterRebufferMs <= 2_000)
        assertTrue(movieCfg.backBufferMs in 3_000..8_000)
        assertTrue(movieCfg.targetBufferBytes in (8 * 1024 * 1024)..(16 * 1024 * 1024))
        assertEquals(movieCfg, seriesCfg)

        // Safe VOD seek clamping prevents EOF stalls/hangs
        assertEquals(0L, StreamPlayerEngine.clampVodSeekTarget(-15_000L, 120_000L))
        assertEquals(45_000L, StreamPlayerEngine.clampVodSeekTarget(45_000L, 120_000L))
        assertEquals(118_500L, StreamPlayerEngine.clampVodSeekTarget(120_000L, 120_000L))
        assertEquals(118_500L, StreamPlayerEngine.clampVodSeekTarget(150_000L, 120_000L))
        assertEquals(30_000L, StreamPlayerEngine.clampVodSeekTarget(30_000L, 0L))

        // Accurate MIME inference for HLS, query-param IPTV HLS, DASH, and extensionless/TS streams
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlayerEngine.inferMimeType("https://cdn.example.com/live/ch1.m3u8?token=abc"))
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlayerEngine.inferMimeType("http://iptv.example.com/get.php?stream=101&output=m3u8"))
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlayerEngine.inferMimeType("http://iptv.example.com/play/live.php?stream=101&extension=m3u8"))
        assertEquals(MimeTypes.APPLICATION_MPD, StreamPlayerEngine.inferMimeType("https://cdn.example.com/movie/manifest.mpd"))
        assertEquals(null, StreamPlayerEngine.inferMimeType("http://iptv.example.com:8080/live/user/pass/7470.ts"))
        assertEquals(null, StreamPlayerEngine.inferMimeType("http://iptv.example.com/play/live.php?stream=101&extension=ts"))
        assertEquals(null, StreamPlayerEngine.inferMimeType("http://iptv.example.com:8080/live/user/pass/7470"))
    }

    @Test
    fun credentialAutoDetector_detectsStalkerM3uXtreamAndRawFormats() {
        // 1. Multi-line Stalker MAG message with SN & Device IDs
        val stalkerMsg = """
            🌐 Portal: http://tv.fusion4k.cc:8080/stalker_portal/c/
            📡 MAC: 00-1a-79-ab-cd-ef
            SN: 3CD783AD56872
            Device ID 1: 4F8A1234567890ABCDEF
        """.trimIndent()
        val stalker = CredentialAutoDetector.detect(stalkerMsg) as DetectedCredentials.StalkerPortal
        assertEquals("http://tv.fusion4k.cc:8080/stalker_portal/c/", stalker.portalUrl)
        assertEquals("00:1A:79:AB:CD:EF", stalker.macAddress)
        assertEquals("3CD783AD56872", stalker.serialNumber)
        assertEquals("4F8A1234567890ABCDEF", stalker.deviceId1)
        assertEquals("4F8A1234567890ABCDEF", stalker.deviceId2)
        assertEquals("Fusion4k", stalker.name)

        // 2. Scheme-less portal + compact 12-hex MAC
        val compactStalker = CredentialAutoDetector.detect(
            "Portal: box.myiptv.net:25461/c/\nMAC: 001A79112233"
        ) as DetectedCredentials.StalkerPortal
        assertEquals("http://box.myiptv.net:25461/c/", compactStalker.portalUrl)
        assertEquals("00:1A:79:11:22:33", compactStalker.macAddress)

        // 3. Direct M3U link inside labeled text
        val m3u = CredentialAutoDetector.detect(
            "Playlist Name: Kannada 4K\nM3U Link: https://iptv.example.org/get.php?username=demo&password=pass&type=m3u_plus"
        ) as DetectedCredentials.M3uLink
        assertFalse(m3u.derivedFromXtream)
        assertEquals("Kannada 4K", m3u.name)
        assertEquals("https://iptv.example.org/get.php?username=demo&password=pass&type=m3u_plus", m3u.m3uUrl)

        // 4. Xtream Codes credentials -> converted into M3U Plus link
        val xtream = CredentialAutoDetector.detect(
            "Host: http://stream.provider.net:8080\nUsername: ravi99\nPassword: secret123"
        ) as DetectedCredentials.M3uLink
        assertTrue(xtream.derivedFromXtream)
        assertEquals(
            "http://stream.provider.net:8080/get.php?username=ravi99&password=secret123&type=m3u_plus&output=m3u8",
            xtream.m3uUrl
        )

        // 5. Raw #EXTM3U content
        val raw = CredentialAutoDetector.detect(StarterCatalogM3u.SAMPLE_M3U_CONTENT) as DetectedCredentials.RawM3u
        assertTrue(raw.estimatedEntries > 1)

        // 6. Incomplete MAC-only text returns helpful hint and preserves advanced fields
        val incomplete = CredentialAutoDetector.detect(
            "MAC: 00:1A:79:99:88:77\nSerial Number: 3CD783AD56872\nDevice ID: AABBCCDD11223344"
        ) as DetectedCredentials.Incomplete
        assertEquals("00:1A:79:99:88:77", incomplete.detectedMac)
        assertEquals("3CD783AD56872", incomplete.detectedSerial)
        assertEquals("AABBCCDD11223344", incomplete.detectedDeviceId1)
        assertEquals("AABBCCDD11223344", incomplete.detectedDeviceId2)
    }

    @Test
    fun credentialAutoDetector_detectsAllSerialAndDeviceIdVariations() {
        val dev1 = "A1B2C3D4E5F60718293A4B5C6D7E8F90A1B2C3D4E5F60718293A4B5C6D7E8F90"
        val dev2 = "09F8E7D6C5B4A39281706F5E4D3C2B1A09F8E7D6C5B4A39281706F5E4D3C2B1A"

        // 1. JSON / quoted keys with serial_number, device_id, device_id2
        val jsonStyle = """
            {
              "portal_url": "http://tv.fusion4k.cc:8080/c/",
              "mac": "00:1A:79:AA:BB:CC",
              "serial_number": "3CD783AD56872",
              "device_id": "$dev1",
              "device_id2": "$dev2"
            }
        """.trimIndent()
        val jsonRes = CredentialAutoDetector.detect(jsonStyle) as DetectedCredentials.StalkerPortal
        assertEquals("3CD783AD56872", jsonRes.serialNumber)
        assertEquals(dev1, jsonRes.deviceId1)
        assertEquals(dev2, jsonRes.deviceId2)

        // 2. Telegram/WhatsApp emoji arrows, Serial No., S.N., and plain Device ID
        val arrowStyle = """
            ➤ Portal URL ➤ http://mag.example.tv:8080/stalker_portal/c/
            ➤ MAC ➤ 00:1A:79:12:34:56
            ➤ Serial No. ➤ 7B904C12EF34A
            ➤ Device ID ➤ $dev1
        """.trimIndent()
        val arrowRes = CredentialAutoDetector.detect(arrowStyle) as DetectedCredentials.StalkerPortal
        assertEquals("7B904C12EF34A", arrowRes.serialNumber)
        assertEquals(dev1, arrowRes.deviceId1)
        assertEquals(dev1, arrowRes.deviceId2)

        // 3. Multi-line label on one line, value on the next line
        val multiLine = """
            Portal
            http://box.provider.cc:25461/c/
            MAC
            00:1A:79:55:66:77
            Serial Number
            9F12A34B56C78
            Device ID 1
            $dev1
            Device ID 2
            $dev2
        """.trimIndent()
        val multiRes = CredentialAutoDetector.detect(multiLine) as DetectedCredentials.StalkerPortal
        assertEquals("9F12A34B56C78", multiRes.serialNumber)
        assertEquals(dev1, multiRes.deviceId1)
        assertEquals(dev2, multiRes.deviceId2)

        // 4. S.N. / Dev ID / DID2 abbreviations
        val abbrevStyle = """
            URL: http://stb.host.net:8080/c/
            MAC: 00:1A:79:DE:AD:01
            S.N.: 4E5F6A7B8C9D0
            Dev ID: $dev1
            DID2: $dev2
        """.trimIndent()
        val abbrevRes = CredentialAutoDetector.detect(abbrevStyle) as DetectedCredentials.StalkerPortal
        assertEquals("4E5F6A7B8C9D0", abbrevRes.serialNumber)
        assertEquals(dev1, abbrevRes.deviceId1)
        assertEquals(dev2, abbrevRes.deviceId2)

        // 5. Unlabeled raw lines (Portal + MAC + 13-char MAG serial + 64-char SHA-256 Device IDs)
        val unlabeled = """
            http://raw.portal.tv:8080/c/
            00:1A:79:FE:DC:BA
            3CD783AD56872
            $dev1
            $dev2
        """.trimIndent()
        val unlabeledRes = CredentialAutoDetector.detect(unlabeled) as DetectedCredentials.StalkerPortal
        assertEquals("00:1A:79:FE:DC:BA", unlabeledRes.macAddress)
        assertEquals("3CD783AD56872", unlabeledRes.serialNumber)
        assertEquals(dev1, unlabeledRes.deviceId1)
        assertEquals(dev2, unlabeledRes.deviceId2)
    }

    @Test
    fun phoneCredentialSyncServer_backfillsSerialAndDeviceIdsFromSmartPaste() {
        val server = PhoneCredentialSyncServer()
        val latch = CountDownLatch(1)
        var received: PhoneSyncedMacCredentials? = null
        val dev1 = "A1B2C3D4E5F60718293A4B5C6D7E8F90A1B2C3D4E5F60718293A4B5C6D7E8F90"

        try {
            server.start { creds ->
                received = creds
                latch.countDown()
            }

            val deadline = System.currentTimeMillis() + 3000L
            while (server.state.value.port == 0 && System.currentTimeMillis() < deadline) {
                Thread.sleep(30L)
            }
            val session = server.state.value
            val token = session.pairingUrl.substringAfter("?t=")
            val http = OkHttpClient()
            val baseUrl = "http://127.0.0.1:${session.port}"

            // Even if client already filled portal_url & mac_address, server must still backfill SN & Device IDs from smart_paste
            val form = FormBody.Builder()
                .add("token", token)
                .add("portal_url", "http://tv.fusion4k.cc:8080/c/")
                .add("mac_address", "00:1A:79:AA:BB:CC")
                .add(
                    "smart_paste",
                    "Portal: http://tv.fusion4k.cc:8080/c/\nMAC: 00:1A:79:AA:BB:CC\nSerial No.: 3CD783AD56872\nDevice ID: $dev1"
                )
                .build()

            http.newCall(Request.Builder().url("$baseUrl/submit").post(form).build()).execute().use { res ->
                assertEquals(200, res.code)
            }

            assertTrue(latch.await(3, TimeUnit.SECONDS))
            assertNotNull(received)
            assertEquals("3CD783AD56872", received?.serialNumber)
            assertEquals(dev1, received?.deviceId1)
            assertEquals(dev1, received?.deviceId2)
        } finally {
            server.stop()
        }
    }

    @Test
    fun stalkerClient_sanitizesBomNoticeJsonAndEvaluatesTruthyFlagsAndSyncSummary() {
        // 1. UTF-8 BOM + PHP notice before JSON body
        val noisyPayload = "\uFEFF<br /><b>Notice</b>: Undefined index<br />{\"js\":{\"data\":[{\"id\":\"10\",\"name\":\"KGF Chapter 2\",\"is_series\":\"0\"}]}}"
        val cleaned = StalkerPortalClient.extractJsonObjectSubstring(noisyPayload)
        assertTrue(cleaned.startsWith("{\"js\":"))
        assertTrue(cleaned.contains("KGF Chapter 2"))

        // 2. Truthy flag parsing across int, string, and boolean forms emitted by Stalker/Ministra PHP portals
        assertTrue(StalkerPortalClient.isTruthyRawValue(1))
        assertTrue(StalkerPortalClient.isTruthyRawValue("1"))
        assertTrue(StalkerPortalClient.isTruthyRawValue(true))
        assertTrue(StalkerPortalClient.isTruthyRawValue("true"))
        assertFalse(StalkerPortalClient.isTruthyRawValue(0))
        assertFalse(StalkerPortalClient.isTruthyRawValue("0"))
        assertFalse(StalkerPortalClient.isTruthyRawValue(false))
        assertFalse(StalkerPortalClient.isTruthyRawValue(null))

        // 3. CatalogSyncSummary counts Live, Movies, and Series accurately
        val summary = com.example.data.repository.CatalogSyncSummary.fromItems(
            listOf(
                MediaItemEntity(playlistId = 1L, title = "Ch 1", streamUrl = "http://a", contentType = ContentType.LIVE_TV),
                MediaItemEntity(playlistId = 1L, title = "Movie 1", streamUrl = "http://b", contentType = ContentType.MOVIE),
                MediaItemEntity(playlistId = 1L, title = "Movie 2", streamUrl = "http://c", contentType = ContentType.MOVIE),
                MediaItemEntity(playlistId = 1L, title = "Show 1", streamUrl = "http://d", contentType = ContentType.SERIES, seriesName = "Show 1")
            )
        )
        assertEquals(4, summary.totalCount)
        assertEquals(1, summary.liveCount)
        assertEquals(2, summary.movieCount)
        assertEquals(1, summary.seriesCount)
        assertEquals("1 Live · 2 Movies · 1 Series", summary.formatBreakdown())
    }

    @Test
    fun vodSeekController_handlesForwardProgressBarDragCancelsStaleDragsAndLocksInFlightSeek() {
        val durationMs = 7_200_000L // 2-hour movie
        var state = VodSeekState()

        // 1. Rapid 100-frame forward drag across progress bar never queues intermediate seeks
        for (i in 1..100) {
            val fraction = (i * 0.006f).coerceIn(0f, 1f) // scrubs forward to 60% (72 min)
            state = VodSeekController.onSliderDrag(state, fraction, durationMs, nowMs = 1_000L + i * 16L)
            assertTrue(state.isDragging)
            assertEquals(null, state.pendingTargetMs)
        }
        assertEquals(4_320_000L, state.dragPreviewMs)
        assertEquals(4_320_000L, state.displayedPositionMs(exoPositionMs = 60_000L))

        // 2. Releasing slider queues ONE debounced seek
        state = VodSeekController.onSliderDragFinished(state, durationMs)
        assertFalse(state.isDragging)
        assertEquals(4_320_000L, state.pendingTargetMs)
        val v1 = state.pendingVersion

        // 3. Re-grabbing slider before debounce expires cancels the first queued seek cleanly
        state = VodSeekController.onSliderDrag(state, 0.75f, durationMs, nowMs = 3_000L)
        assertTrue(state.isDragging)
        assertEquals(null, state.pendingTargetMs)
        assertTrue("Re-grabbing slider must bump pendingVersion to cancel prior debounce", state.pendingVersion > v1)
        assertEquals(5_400_000L, state.dragPreviewMs)

        // 4. Release & dispatch seek -> locks displayed position against stale ExoPlayer polls
        state = VodSeekController.onSliderDragFinished(state, durationMs)
        val target = state.pendingTargetMs!!
        state = VodSeekController.onSeekDispatched(state, target, nowMs = 3_150L)
        assertEquals(null, state.pendingTargetMs)
        assertEquals(5_400_000L, state.inFlightSeekTargetMs)

        // Poll 300ms later while ExoPlayer still reports old position (60s): UI must NOT snap backwards!
        state = VodSeekController.onPlayerPositionPolled(
            state = state,
            exoPositionMs = 60_000L,
            isExoReady = false,
            durationMs = durationMs,
            nowMs = 3_450L
        )
        assertEquals(5_400_000L, state.displayedPositionMs(exoPositionMs = 60_000L))

        // Poll once ExoPlayer arrives at keyframe near target & is ready: lock releases cleanly
        state = VodSeekController.onPlayerPositionPolled(
            state = state,
            exoPositionMs = 5_399_200L,
            isExoReady = true,
            durationMs = durationMs,
            nowMs = 3_900L
        )
        assertEquals(null, state.inFlightSeekTargetMs)
        assertEquals(5_399_200L, state.displayedPositionMs(exoPositionMs = 5_399_200L))

        // 5. Interrupted drag (touch canceled, onValueChangeFinished never fired) auto-recovers so bar never freezes
        var stuck = VodSeekController.onSliderDrag(VodSeekState(), 0.50f, durationMs, nowMs = 10_000L)
        assertTrue(stuck.isDragging)
        stuck = VodSeekController.onPlayerPositionPolled(
            state = stuck,
            exoPositionMs = 60_000L,
            isExoReady = true,
            durationMs = durationMs,
            nowMs = 10_000L + VodSeekController.STALE_DRAG_RECOVERY_MS + 100L
        )
        assertFalse("Stale drag must auto-recover", stuck.isDragging)
        assertEquals(3_600_000L, stuck.pendingTargetMs)

        // 6. HUD hiding mid-drag commits cleanly instead of freezing isDragging=true
        var hudDrag = VodSeekController.onSliderDrag(VodSeekState(), 0.9999f, durationMs, nowMs = 20_000L)
        hudDrag = VodSeekController.onHudHidden(hudDrag, durationMs)
        assertFalse(hudDrag.isDragging)
        assertEquals(durationMs - 1_500L, hudDrag.pendingTargetMs) // clamped safely away from EOF

        // 7. Rapid D-pad forward burst (25 consecutive +10s presses) accumulates cleanly & clamps away from EOF
        var dpad = VodSeekState()
        repeat(25) {
            dpad = VodSeekController.onRelativeSeekStep(
                state = dpad,
                deltaMs = +10_000L,
                currentExoPositionMs = durationMs - 60_000L,
                durationMs = durationMs
            )
        }
        assertEquals(durationMs - 1_500L, dpad.pendingTargetMs)
        assertEquals(25, dpad.pendingVersion)
    }

    @Test
    fun iptvnatorFastLivePath_detectsStaticLiveUrlsAndSelectsLavfProfileFirst() {
        val staticLive = MediaItemEntity(
            playlistId = 1L,
            title = "Udaya TV HD",
            streamUrl = "http://cdn.example.com:8080/live/user/pass/7470.ts",
            stalkerCmd = "ffrt http://cdn.example.com:8080/live/user/pass/7470.ts",
            stalkerType = "itv",
            stalkerSeriesParam = StalkerPortalClient.LIVE_STATIC_LINK_MARKER,
            contentType = ContentType.LIVE_TV,
            extraHeaders = StalkerPortalClient.serializeHeaders(
                linkedMapOf(
                    "Cookie" to "mac=00%3A1A%3A79%3A12%3A34%3A56; PHPSESSID=abc",
                    "Referer" to "http://portal.example.com/stalker_portal/c/",
                    "Authorization" to "Bearer secret_token"
                )
            )
        )
        assertTrue(StalkerPortalClient.canUseDirectStaticLiveUrl(staticLive, forceRefresh = false))
        assertFalse(StalkerPortalClient.canUseDirectStaticLiveUrl(staticLive, forceRefresh = true))

        val localhostLive = staticLive.copy(
            streamUrl = "http://localhost/ch/7470",
            stalkerCmd = "ffrt http://localhost/ch/7470"
        )
        assertFalse(StalkerPortalClient.canUseDirectStaticLiveUrl(localhostLive))

        val tmpLinkLive = staticLive.copy(stalkerSeriesParam = StalkerPortalClient.LIVE_TMP_LINK_MARKER)
        assertFalse(StalkerPortalClient.canUseDirectStaticLiveUrl(tmpLinkLive))

        val playPhpLive = staticLive.copy(
            streamUrl = "http://portal.example.com/play/live.php?mac=00:1A:79:12:34:56&stream=7470&extension=ts"
        )
        assertFalse(StalkerPortalClient.canUseDirectStaticLiveUrl(playPhpLive))

        val vodMovie = staticLive.copy(contentType = ContentType.MOVIE)
        assertFalse(StalkerPortalClient.canUseDirectStaticLiveUrl(vodMovie))

        // Stalker Profile 0 (IPTVnator / native MAG ffmpeg): Lavf UA + Referer ONLY (no portal Cookie/Authorization leaked to CDN)
        val p0 = StreamPlayerEngine.resolveRequestProfile(staticLive, retryAttempt = 0)
        assertEquals(StalkerPortalClient.MAG_PLAYER_USER_AGENT, p0.userAgent)
        assertEquals("http://portal.example.com/stalker_portal/c/", p0.headers["Referer"])
        assertEquals(null, p0.headers["Cookie"])
        assertEquals(null, p0.headers["Authorization"])

        // Stalker Profile 1 fallback: Full MAG QtEmbedded UA + Cookie & Authorization
        val p1 = StreamPlayerEngine.resolveRequestProfile(staticLive, retryAttempt = 1)
        assertEquals(StalkerPortalClient.MAG_USER_AGENT, p1.userAgent)
        assertEquals("Bearer secret_token", p1.headers["Authorization"])
        assertTrue(p1.headers["Cookie"].orEmpty().contains("PHPSESSID=abc"))

        // Stalker Profile 2 fallback: Clean VLC UA without custom portal headers
        val p2 = StreamPlayerEngine.resolveRequestProfile(staticLive, retryAttempt = 2)
        assertTrue(p2.userAgent.startsWith("VLC/"))
        assertEquals(null, p2.headers["Referer"])
        assertEquals(null, p2.headers["Authorization"])

        // Non-Stalker M3U stream preserves its declared User-Agent and headers on Profile 0
        val m3uItem = MediaItemEntity(
            playlistId = 2L,
            title = "Open News",
            streamUrl = "https://cdn.example.org/news.m3u8",
            contentType = ContentType.LIVE_TV,
            userAgent = "CustomM3uAgent/2.0",
            extraHeaders = "Referer: https://cdn.example.org/"
        )
        val m3uP0 = StreamPlayerEngine.resolveRequestProfile(m3uItem, retryAttempt = 0)
        assertEquals("CustomM3uAgent/2.0", m3uP0.userAgent)
        assertEquals("https://cdn.example.org/", m3uP0.headers["Referer"])
    }

    @Test
    fun stalkerClient_normalizesPlayLivePhpCommandsRepairsEmptyStreamAndRecognizesBase64VodCmd() {
        // 1. XUI.one play/live.php cmd must normalize to ffrt http://localhost/ch/<id> so create_link never wipes stream=
        val xuiRawCmd =
            "ffmpeg http://portal.example.one:80/play/live.php?mac=00:1A:79:00:00:01&stream=458499&extension=ts&play_token=ABC123"
        assertEquals(
            "ffrt http://localhost/ch/458499",
            StalkerPortalClient.normalizeItvCreateLinkCmd(xuiRawCmd)
        )
        assertEquals(
            "ffrt http://localhost/ch/483974",
            StalkerPortalClient.normalizeItvCreateLinkCmd(xuiRawCmd, channelId = "483974")
        )

        // Already-normalized localhost/ch cmd or direct non-token URL remains untouched
        assertEquals(
            "ffrt http://localhost/ch/7470",
            StalkerPortalClient.normalizeItvCreateLinkCmd("ffrt http://localhost/ch/7470")
        )
        assertEquals(
            "http://cdn.example.com:8080/live/user/pass/7470.ts",
            StalkerPortalClient.normalizeItvCreateLinkCmd("http://cdn.example.com:8080/live/user/pass/7470.ts")
        )

        // 2. Detect & repair empty `stream=` parameter if a portal ever drops it
        val brokenUrl =
            "http://portal.example.one:80/play/live.php?mac=00:1A:79:00:00:01&stream=&extension=ts&play_token=XYZ789&sn2="
        val validUrl =
            "http://portal.example.one:80/play/live.php?mac=00:1A:79:00:00:01&stream=458499&extension=ts&play_token=XYZ789&sn2="
        assertTrue(StalkerPortalClient.hasEmptyStreamParam(brokenUrl))
        assertFalse(StalkerPortalClient.hasEmptyStreamParam(validUrl))
        assertEquals(validUrl, StalkerPortalClient.repairEmptyStreamParam(brokenUrl, "458499"))

        // 3. Base64 JSON VOD cmd detection prevents XUI.one get_ordered_list?movie_id=... from clobbering the chosen movie
        val base64VodCmd = "eyJ0eXBlIjoibW92aWUiLCJzdHJlYW1faWQiOiIyMjYwMTM0In0="
        assertTrue(StalkerPortalClient.isBase64JsonCmd(base64VodCmd))
        assertFalse(StalkerPortalClient.isBase64JsonCmd("/media/file_12345.mpg"))
        assertFalse(StalkerPortalClient.isBase64JsonCmd("ffmpeg http://localhost/ch/123"))
    }

    @Test
    fun categoryGroupsAndFavoriteChannelKeys_preservePinOrderHideGroupsAndSurviveRefresh() {
        val rawGroups = listOf("Hindi Movies", "Sports HD", "IN | KANNADA", "Kids", "News 24x7")
        val hidden = setOf("News 24x7", "Hindi Movies")
        val pinned = listOf("Kids", "Sports HD")

        val visibleOrdered = CatalogPriority.sortAndFilterCategories(
            categories = rawGroups,
            hiddenCategories = hidden,
            pinnedCategories = pinned
        )
        // Pinned groups come first in exact user order, then Kannada groups, hidden excluded
        assertEquals(listOf("Kids", "Sports HD", "IN | KANNADA"), visibleOrdered)

        // Favorite channel key stays identical even when Room assigns a new auto-increment ID after portal refresh
        val beforeRefresh = MediaItemEntity(
            id = 101L,
            playlistId = 7L,
            title = "  Udaya TV HD ",
            streamUrl = "http://cdn.example.com/101.ts",
            contentType = ContentType.LIVE_TV
        )
        val afterRefresh = beforeRefresh.copy(id = 9876L, title = "udaya tv hd")
        assertEquals(beforeRefresh.favoriteChannelKey(), afterRefresh.favoriteChannelKey())
        assertEquals("7:udaya tv hd", beforeRefresh.favoriteChannelKey())
    }

    @Test
    fun upNextAutoPlayLogic_triggersInFinal20SecondsOrOnEndAndRespectsGuards() {
        val logic = com.example.ui.components.UpNextAutoPlayLogic

        // Series episode with 15s left -> should show Up Next
        assertTrue(
            logic.shouldShowUpNext(
                isLive = false,
                isSeries = true,
                hasNextEpisode = true,
                autoPlayEnabled = true,
                isDismissed = false,
                positionMs = 1_785_000L,
                durationMs = 1_800_000L,
                playbackEnded = false
            )
        )
        assertEquals(
            15,
            logic.computeInitialCountdownSec(
                positionMs = 1_785_000L,
                durationMs = 1_800_000L,
                playbackEnded = false
            )
        )

        // More than 20s left -> should NOT show yet
        assertFalse(
            logic.shouldShowUpNext(
                isLive = false,
                isSeries = true,
                hasNextEpisode = true,
                autoPlayEnabled = true,
                isDismissed = false,
                positionMs = 1_700_000L,
                durationMs = 1_800_000L,
                playbackEnded = false
            )
        )

        // Playback ended -> should show with default 10s countdown
        assertTrue(
            logic.shouldShowUpNext(
                isLive = false,
                isSeries = true,
                hasNextEpisode = true,
                autoPlayEnabled = true,
                isDismissed = false,
                positionMs = 1_800_000L,
                durationMs = 1_800_000L,
                playbackEnded = true
            )
        )
        assertEquals(
            logic.DEFAULT_COUNTDOWN_SECONDS,
            logic.computeInitialCountdownSec(1_800_000L, 1_800_000L, playbackEnded = true)
        )

        // Disabled setting, dismissed state, movies, live TV, or short clips (<30s) -> must NOT show
        assertFalse(
            logic.shouldShowUpNext(false, true, true, autoPlayEnabled = false, false, 1_790_000L, 1_800_000L, false)
        )
        assertFalse(
            logic.shouldShowUpNext(false, true, true, true, isDismissed = true, 1_790_000L, 1_800_000L, true)
        )
        assertFalse(
            logic.shouldShowUpNext(false, isSeries = false, true, true, false, 1_790_000L, 1_800_000L, true)
        )
        assertFalse(
            logic.shouldShowUpNext(isLive = true, true, true, true, false, 1_790_000L, 1_800_000L, true)
        )
        assertFalse(
            logic.shouldShowUpNext(false, true, true, true, false, 10_000L, 20_000L, false)
        )
    }

    @Test
    fun autoRefreshPolicy_selectsOnlyDueActiveRemoteSources() {
        val nowMs = 1_750_000_000_000L
        val hourMs = 3_600_000L

        val staleStalker = PlaylistEntity(
            id = 1L,
            name = "Stale MAC",
            sourceUrl = "http://portal.example.com/c/",
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            macAddress = "00:1A:79:11:22:33",
            isActive = true,
            lastUpdated = nowMs - 30 * hourMs
        )
        val freshM3u = PlaylistEntity(
            id = 2L,
            name = "Fresh M3U",
            sourceUrl = "https://cdn.example.com/list.m3u",
            sourceType = PlaylistSourceType.M3U,
            isActive = true,
            lastUpdated = nowMs - 6 * hourMs
        )
        val staleM3u = PlaylistEntity(
            id = 3L,
            name = "Stale M3U",
            sourceUrl = "https://cdn.example.com/old.m3u",
            sourceType = PlaylistSourceType.M3U,
            isActive = true,
            lastUpdated = nowMs - 25 * hourMs
        )
        val inactivePortal = staleStalker.copy(id = 4L, isActive = false)
        val builtInSource = staleM3u.copy(id = 5L, isBuiltIn = true)
        val pastedLocalM3u = staleM3u.copy(id = 6L, sourceUrl = "local://pasted")

        val all = listOf(staleStalker, freshM3u, staleM3u, inactivePortal, builtInSource, pastedLocalM3u)

        // Disabled (0h) returns empty
        assertTrue(AutoRefreshPolicy.findDuePlaylists(all, intervalHours = 0, nowMs = nowMs).isEmpty())

        // Daily (24h) selects only active non-built-in remote sources older than 24h
        val dueDaily = AutoRefreshPolicy.findDuePlaylists(all, intervalHours = 24, nowMs = nowMs)
        assertEquals(listOf(1L, 3L), dueDaily.map { it.id })

        // Every 3 days (72h) selects none yet
        assertTrue(AutoRefreshPolicy.findDuePlaylists(all, intervalHours = 72, nowMs = nowMs).isEmpty())

        assertEquals("Off", AutoRefreshPolicy.labelForHours(0))
        assertEquals("Daily (24h)", AutoRefreshPolicy.labelForHours(24))
        assertEquals("Weekly", AutoRefreshPolicy.labelForHours(168))
    }

    @Test
    fun backupManager_normalizesMatchKeyAndRemapsFavoriteChannelIds() {
        val k1 = StreamFlixBackupManager.playlistMatchKey(
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            sourceUrl = "  HTTP://Portal.Example.com/c/  ",
            macAddress = "00:1a:79:ab:cd:ef"
        )
        val k2 = StreamFlixBackupManager.playlistMatchKey(
            sourceType = PlaylistSourceType.STALKER_PORTAL,
            sourceUrl = "http://portal.example.com/c",
            macAddress = "00:1A:79:AB:CD:EF"
        )
        assertEquals(k1, k2)
        assertTrue(StreamFlixBackupManager.buildSuggestedFileName().endsWith(".json"))

        val portable = listOf(
            com.example.data.backup.BackupFavoriteEntry(
                sourceType = PlaylistSourceType.STALKER_PORTAL,
                sourceUrl = "http://portal.example.com/c/",
                macAddress = "00:1A:79:AB:CD:EF",
                titleLower = "udaya tv hd"
            )
        )
        val remapped = StreamFlixBackupManager.remapFavoriteKeys(
            portableEntries = portable,
            fallbackRawKeys = setOf("7:udaya tv hd"),
            playlistIdByMatchKey = mapOf(k2 to 42L)
        )
        assertEquals(setOf("42:udaya tv hd"), remapped)
    }

    @Test
    fun sourceSyncProgress_advancesMonotonicallyAndClampsBounds() {
        val initial = com.example.data.model.SourceSyncProgress.starting(
            sourceName = "  Test Portal  ",
            isMacPortal = true
        )
        assertEquals("Test Portal", initial.sourceName)
        assertEquals(4, initial.percent)
        assertEquals(5, initial.stepLabels.size)
        assertEquals(0, initial.stepIndex)

        val liveStage = initial.advanceTo(0.44f, "Loaded 420 Live TV channels", nextStepIndex = 1)
        assertEquals(44, liveStage.percent)
        assertEquals(1, liveStage.stepIndex)
        assertEquals("Loaded 420 Live TV channels", liveStage.stageText)

        // Attempting to regress fraction or step index must remain monotonic
        val nonRegressing = liveStage.advanceTo(0.20f, "", nextStepIndex = 0)
        assertEquals(44, nonRegressing.percent)
        assertEquals(1, nonRegressing.stepIndex)
        assertEquals("Loaded 420 Live TV channels", nonRegressing.stageText)

        // Values above 1.0 or out-of-range step indices clamp cleanly
        val done = nonRegressing.advanceTo(1.45f, "MAC portal synced!", nextStepIndex = 99)
        assertEquals(100, done.percent)
        assertEquals(4, done.stepIndex)

        val m3u = com.example.data.model.SourceSyncProgress.starting("", isMacPortal = false)
        assertEquals("M3U Playlist", m3u.sourceName)
        assertEquals(3, m3u.stepLabels.size)
    }

    @Test
    fun credentialAutoDetector_handlesDirtyClipboardEmptyLabelsPromoLinksAndGluedMac() {
        // 1. Invisible BiDi/zero-width chars, markdown wrappers, empty SN/Device ID followed by expiry date
        val dirtyMessage = "\uFEFF\u200E*http://pro.testbestrest.one:80/c/*}\n" +
            "MAC\uFF1A 00 : 1A : 79 : 80 : e5 : 14\u200B\n" +
            "SN:\n" +
            "Expire: 2027-01-15\n" +
            "Device ID 1:\n" +
            "Status: ACTIVE"
        val res1 = CredentialAutoDetector.detect(dirtyMessage)
        assertTrue(res1 is DetectedCredentials.StalkerPortal)
        val portal1 = res1 as DetectedCredentials.StalkerPortal
        assertEquals("http://pro.testbestrest.one:80/c/", portal1.portalUrl)
        assertEquals("00:1A:79:80:E5:14", portal1.macAddress)
        assertEquals("", portal1.serialNumber)
        assertEquals("", portal1.deviceId1)
        assertEquals("", portal1.deviceId2)

        // 2. Promo Telegram link must NOT mask a scheme-less labeled Stalker portal URL
        val promoMessage = "Join us: https://t.me/freeiptvchannel\n" +
            "Portal: pro.testbestrest.one:80/c/\n" +
            "MAC: 00.1A.79.80.e5.14"
        val res2 = CredentialAutoDetector.detect(promoMessage)
        assertTrue(res2 is DetectedCredentials.StalkerPortal)
        val portal2 = res2 as DetectedCredentials.StalkerPortal
        assertEquals("http://pro.testbestrest.one:80/c/", portal2.portalUrl)
        assertEquals("00:1A:79:80:E5:14", portal2.macAddress)

        // 3. Glued MAC tail on URL is stripped while domains containing "mac" remain intact
        val gluedMessage = "http://pro.testbestrest.one:80/c/MAC:00:1A:79:80:e5:14"
        val res3 = CredentialAutoDetector.detect(gluedMessage)
        assertTrue(res3 is DetectedCredentials.StalkerPortal)
        val portal3 = res3 as DetectedCredentials.StalkerPortal
        assertEquals("http://pro.testbestrest.one:80/c/", portal3.portalUrl)
        assertEquals("00:1A:79:80:E5:14", portal3.macAddress)

        val macDomainMessage = "Portal: http://tv.macserver.com:8080/c/\nMAC: 00:1A:79:AA:BB:CC"
        val res4 = CredentialAutoDetector.detect(macDomainMessage)
        assertTrue(res4 is DetectedCredentials.StalkerPortal)
        assertEquals("http://tv.macserver.com:8080/c/", (res4 as DetectedCredentials.StalkerPortal).portalUrl)

        // 4. Explicit colon-newline SN still works when a real SN is on the next line
        val multilineSnMessage = "http://pro.testbestrest.one:80/c/\nMAC: 00:1A:79:80:e5:14\nSN:\n3CD783AD56872"
        val res5 = CredentialAutoDetector.detect(multilineSnMessage)
        assertTrue(res5 is DetectedCredentials.StalkerPortal)
        assertEquals("3CD783AD56872", (res5 as DetectedCredentials.StalkerPortal).serialNumber)
    }

    @Test
    fun stalkerPortalClient_sanitizesDirtyUrlsAndBuildsCaseInsensitiveEndpoints() {
        val cleaned1 = StalkerPortalClient.sanitizePortalUrl("\u200E*HTTP://pro.testbestrest.one:80/c/index.html?mac=00:1A:79:80:e5:14#home*")
        assertEquals("http://pro.testbestrest.one:80/c", cleaned1)

        val endpoints = StalkerPortalClient.buildCandidateEndpointsList("http://pro.testbestrest.one:80/C/")
        assertTrue(endpoints.contains("http://pro.testbestrest.one:80/portal.php"))
        assertTrue(endpoints.contains("http://pro.testbestrest.one:80/server/load.php"))
        assertTrue(endpoints.contains("http://pro.testbestrest.one:80/stalker_portal/server/load.php"))
        assertTrue(endpoints.contains("http://pro.testbestrest.one:80/c/portal.php"))

        val creds = com.example.data.stalker.StalkerCredentials(
            portalUrl = "http://pro.testbestrest.one:80/c/",
            macAddress = "00:1A:79:80:E5:14",
            serialNumber = "BADSERIAL1234",
            deviceId1 = "ABCDEF0123456789"
        )
        assertTrue(creds.hasCustomDeviceIdentity)
        val fallbackCreds = creds.withoutCustomDeviceIdentity()
        assertFalse(fallbackCreds.hasCustomDeviceIdentity)
        assertEquals("", fallbackCreds.serialNumber)
        assertEquals("", fallbackCreds.deviceId1)
        assertEquals("", fallbackCreds.deviceId2)
    }

    @Test
    fun jioTvMetadata_validatesIndianMobileOtpMasksNumberAndInfersLanguage() {
        assertEquals("9876543210", JioTvMetadata.normalizeIndianMobile("+91 98765-43210"))
        assertEquals("9876543210", JioTvMetadata.normalizeIndianMobile("09876543210"))
        assertTrue(JioTvMetadata.isValidIndianMobile("9876543210"))
        assertTrue(JioTvMetadata.isValidIndianMobile("+91 7000123456"))
        assertFalse(JioTvMetadata.isValidIndianMobile("1234567890"))
        assertFalse(JioTvMetadata.isValidIndianMobile("98765"))

        assertTrue(JioTvMetadata.isValidOtp("123456"))
        assertFalse(JioTvMetadata.isValidOtp("12345"))
        assertFalse(JioTvMetadata.isValidOtp("abcdef"))

        val session = JioTvSession(
            mobileNumber = "9876543210",
            ssoToken = "sso-token",
            authToken = "auth-token"
        )
        assertTrue(session.isLoggedIn)
        assertEquals("+91 98XXXX3210", session.maskedMobileNumber)

        assertEquals("Kannada", JioTvMetadata.languageNameFor(13))
        assertEquals("Sports", JioTvMetadata.categoryNameFor(8))
        assertEquals("Kannada", JioTvMetadata.inferLanguage("", "Regional", "Colors Kannada HD"))
        assertEquals("Telugu", JioTvMetadata.inferLanguage("Telugu", "Movies", "Any Title"))
    }

    @Test
    fun jioTvClient_encodesPhoneParsesChannelsExtractsCookieAndEnforcesCdnAllowlist() {
        // 1. Base64 encoding of "+91<10-digit>"
        val encoded = JioTvClient.encodeIndianNumberBase64("+91 9876543210")
        assertEquals("KzkxOTg3NjU0MzIxMA==", encoded)

        // 2. Logo URL construction
        assertEquals(
            "https://jiotvimages.cdn.jio.com/dare_images/images/Colors_Kannada_HD.png",
            JioTvClient.buildChannelLogoUrl("Colors_Kannada_HD.png")
        )
        assertEquals(
            "https://cdn.example.com/logo.png",
            JioTvClient.buildChannelLogoUrl("https://cdn.example.com/logo.png")
        )

        // 3. __hdnea__ cookie extraction from query string, JSON, and Set-Cookie headers
        assertEquals(
            "__hdnea__=st=100~exp=200~hmac=abc",
            JioTvClient.extractHdneaCookie(
                streamUrl = "https://jiotvmblive.cdn.jio.com/live/ch.m3u8?__hdnea__=st=100~exp=200~hmac=abc&foo=1",
                setCookieHeaders = emptyList(),
                jsonCookie = ""
            )
        )
        assertEquals(
            "__hdnea__=token123",
            JioTvClient.extractHdneaCookie(
                streamUrl = "https://jiotvmblive.cdn.jio.com/live/ch.m3u8",
                setCookieHeaders = listOf("__hdnea__=token123; Path=/; HttpOnly"),
                jsonCookie = ""
            )
        )

        // 4. Jio CDN host allowlist prevents credential/cookie leakage to unrelated domains
        assertTrue(JioTvClient.isAllowedJioCdnHost("jiotvmblive.cdn.jio.com"))
        assertTrue(JioTvClient.isAllowedJioCdnHost("stream.akamaized.net"))
        assertTrue(JioTvClient.isAllowedJioCdnHost("edge.ril.com"))
        assertFalse(JioTvClient.isAllowedJioCdnHost("evil.example.com"))
        assertFalse(JioTvClient.isAllowedJioCdnHost("jio.com.attacker.net"))

        // 5. Channel entity builder maps JioTV category, language, HD badge, and logo URL accurately
        val kannada = JioTvClient.buildChannelEntity(
            playlistId = 42L,
            channelId = "144",
            title = "Colors Kannada HD",
            categoryId = 5,
            languageId = 13,
            rawLogoUrl = "Colors_Kannada_HD.png",
            isHdFlag = true,
            isCatchup = true,
            channelOrder = 1
        )
        assertTrue(kannada.isJioTvChannel)
        assertEquals("Colors Kannada HD", kannada.title)
        assertEquals("144", kannada.stalkerMovieId)
        assertEquals("Kannada", kannada.channelLanguage)
        assertEquals("Entertainment", kannada.groupTitle)
        assertEquals("HD", kannada.ratingLabel)
        assertEquals("https://jiotvimages.cdn.jio.com/dare_images/images/Colors_Kannada_HD.png", kannada.logoUrl)

        // 6. StreamPlayerEngine resolves JioTV request profile with JioTV UA, accesstoken, and strips internal DRM marker
        val jioResult = com.example.data.jiotv.JioTvPlaybackResult(
            streamUrl = "https://jiotvpllive.cdn.jio.com/bpk-tv/Colors_Kannada_HD/index.mpd?__hdnea__=st=1~exp=2~hmac=xyz",
            cookieHeader = "__hdnea__=st=1~exp=2~hmac=xyz",
            userAgent = JioTvClient.JIOTV_PLAYBACK_USER_AGENT,
            headers = linkedMapOf(
                "Cookie" to "__hdnea__=st=1~exp=2~hmac=xyz",
                "accesstoken" to "test-access-token",
                "channelid" to "144"
            ),
            isDash = true,
            drmLicenseUrl = "https://tv.media.jio.com/proxy?provider=widevine&channel=144"
        )
        val playbackItem = kannada.copy(
            streamUrl = jioResult.streamUrl,
            userAgent = jioResult.userAgent,
            extraHeaders = jioResult.serializedHeaders()
        )
        val profile = StreamPlayerEngine.resolveRequestProfile(playbackItem, retryAttempt = 0)
        assertEquals(JioTvClient.JIOTV_PLAYBACK_USER_AGENT, profile.userAgent)
        assertEquals("__hdnea__=st=1~exp=2~hmac=xyz", profile.headers["Cookie"])
        assertEquals("test-access-token", profile.headers["accesstoken"])
        assertEquals("144", profile.headers["channelid"])
        assertFalse(profile.headers.containsKey(com.example.data.jiotv.JioTvPlaybackResult.DRM_LICENSE_HEADER_KEY))
        assertEquals(
            "https://tv.media.jio.com/proxy?provider=widevine&channel=144",
            StreamPlayerEngine.extractDrmLicenseUrl(playbackItem)
        )
        assertEquals(MimeTypes.APPLICATION_MPD, StreamPlayerEngine.inferMimeType(playbackItem.streamUrl))

        // 7. Fail-fast HTTP error policy covers 404 and 451 (geo-block) + hdntl cookie extraction works
        assertTrue(StreamPlayerEngine.isFailFastHttpStatus(451, isLive = true))
        assertTrue(StreamPlayerEngine.isFailFastHttpStatus(451, isLive = false))
        assertTrue(StreamPlayerEngine.isFailFastHttpStatus(404, isLive = true))
        assertFalse(StreamPlayerEngine.isFailFastHttpStatus(200, isLive = true))
        assertTrue(JioTvClient.isAllowedJioCdnHost("edge.akamaihd.net"))
        assertEquals(
            "hdntl=exp=1700000000~acl=*~hmac=abc",
            JioTvClient.extractHdneaCookie(
                streamUrl = "https://jiotvmblive.cdn.jio.com/live/ch.m3u8?hdntl=exp=1700000000~acl=*~hmac=abc",
                setCookieHeaders = emptyList(),
                jsonCookie = ""
            )
        )

        // 8. Candidate ordering prioritizes DASH+Widevine for DRM channels and deduplicates HLS fallbacks
        val drmCandidates = JioTvClient.orderPlaybackCandidates(
            resultUrl = "https://jiotvmblive.cdn.jio.com/ch/Fallback/index.m3u8",
            bitrateAuto = "https://jiotvmblive.cdn.jio.com/ch/Fallback/index.m3u8",
            bitrateHigh = "https://jiotvmblive.cdn.jio.com/ch/high.m3u8",
            bitrateMedium = "https://jiotvmblive.cdn.jio.com/ch/med.m3u8",
            mpdUrl = "https://jiotvpllive.cdn.jio.com/ch/index.mpd",
            drmLicenseUrl = "https://tv.media.jio.com/proxy?provider=widevine",
            isDrm = true
        )
        assertEquals(4, drmCandidates.size)
        assertEquals("https://jiotvpllive.cdn.jio.com/ch/index.mpd", drmCandidates[0].url)
        assertTrue(drmCandidates[0].isDash)
        assertEquals("https://tv.media.jio.com/proxy?provider=widevine", drmCandidates[0].drmLicenseUrl)
        assertEquals("https://jiotvmblive.cdn.jio.com/ch/Fallback/index.m3u8", drmCandidates[1].url)
        assertFalse(drmCandidates[1].isDash)
        assertEquals("https://jiotvmblive.cdn.jio.com/ch/high.m3u8", drmCandidates[2].url)
        assertEquals("https://jiotvmblive.cdn.jio.com/ch/med.m3u8", drmCandidates[3].url)

        // Non-DRM channels prefer HLS result -> bitrates -> MPD fallback
        val hlsCandidates = JioTvClient.orderPlaybackCandidates(
            resultUrl = "https://jiotvmblive.cdn.jio.com/ch/index.m3u8",
            bitrateAuto = "",
            bitrateHigh = "https://jiotvmblive.cdn.jio.com/ch/high.m3u8",
            bitrateMedium = "",
            mpdUrl = "https://jiotvpllive.cdn.jio.com/ch/index.mpd",
            drmLicenseUrl = "",
            isDrm = false
        )
        assertEquals(3, hlsCandidates.size)
        assertEquals("https://jiotvmblive.cdn.jio.com/ch/index.m3u8", hlsCandidates[0].url)
        assertEquals("https://jiotvmblive.cdn.jio.com/ch/high.m3u8", hlsCandidates[1].url)
        assertEquals("https://jiotvpllive.cdn.jio.com/ch/index.mpd", hlsCandidates[2].url)
        assertTrue(hlsCandidates[2].isDash)

        // 9. HLS master playlist first-variant extraction & Set-Cookie merging
        val sampleMaster = """
            #EXTM3U
            #EXT-X-VERSION:3
            #EXT-X-STREAM-INF:BANDWIDTH=1200000,RESOLUTION=1280x720
            variants/720p/index.m3u8?token=abc
        """.trimIndent()
        assertEquals(
            "https://jiotvmblive.cdn.jio.com/bpk-tv/Channel_MOB/variants/720p/index.m3u8?token=abc",
            JioTvClient.extractFirstHlsVariantUrl(
                sampleMaster,
                "https://jiotvmblive.cdn.jio.com/bpk-tv/Channel_MOB/index.m3u8?__hdnea__=st=1"
            )
        )
        assertEquals(
            null,
            JioTvClient.extractFirstHlsVariantUrl(
                "#EXTM3U\n#EXTINF:4.0,\nseg01.ts\n",
                "https://jiotvmblive.cdn.jio.com/bpk-tv/Channel_MOB/index.m3u8"
            )
        )
        val mergedCookie = JioTvClient.mergeCookieHeaders(
            existingCookie = "__hdnea__=oldToken",
            setCookieHeaders = listOf("__hdnea__=freshToken; Path=/; HttpOnly", "hdntl=xyz; Path=/")
        )
        assertEquals("__hdnea__=freshToken; hdntl=xyz", mergedCookie)

        // 10. Signed query param propagation preserves raw jct/pxe/st/__hdnea__ signatures on child variants & segments
        val signedMaster = "https://jiotvmblive.cdn.jio.com/bpk-tv/Colors_MOB/Fallback/index.m3u8?jct=ABC-123&pxe=1734163600&st=XYZ_99&__hdnea__=st=100~exp=200~acl=/bpk-tv/*~hmac=deadbeef"
        val signedParams = JioTvClient.extractSignedQueryParams(signedMaster)
        assertEquals("ABC-123", signedParams["jct"])
        assertEquals("1734163600", signedParams["pxe"])
        assertEquals("XYZ_99", signedParams["st"])
        assertEquals("st=100~exp=200~acl=/bpk-tv/*~hmac=deadbeef", signedParams["__hdnea__"])

        val childVariant = "https://jiotvmblive.cdn.jio.com/bpk-tv/Colors_MOB/Fallback/Colors_MOB-video=1200000.m3u8"
        assertEquals(
            "$childVariant?jct=ABC-123&pxe=1734163600&st=XYZ_99&__hdnea__=st=100~exp=200~acl=/bpk-tv/*~hmac=deadbeef",
            JioTvClient.appendSignedQueryParams(childVariant, signedParams, includeAkamaiTokens = true)
        )
        // When CDN issued a newer Set-Cookie __hdnea__, only propagate jct/pxe/st (not stale __hdnea__)
        assertEquals(
            "$childVariant?jct=ABC-123&pxe=1734163600&st=XYZ_99",
            JioTvClient.appendSignedQueryParams(childVariant, signedParams, includeAkamaiTokens = false)
        )
        // Never duplicate existing query keys
        val alreadySigned = "$childVariant?jct=NEW&pxe=999&st=ZZZ"
        assertEquals(
            alreadySigned,
            JioTvClient.appendSignedQueryParams(alreadySigned, signedParams, includeAkamaiTokens = false)
        )

        // 11. Minimal CDN header marker and fallback HLS URL are parsed cleanly and never leaked as HTTP headers
        assertTrue(JioTvClient.isJioKeyOrApiHost("tv.media.jio.com"))
        assertFalse(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com"))
        assertTrue(JioTvClient.isAllowedJioCdnHost("live.jiocinema.com"))
        val minimalResult = jioResult.copy(
            useMinimalCdnHeaders = true,
            fallbackHlsUrl = "https://jiotvmblive.cdn.jio.com/bpk-tv/Colors_Kannada_HD/index.m3u8"
        )
        val minimalItem = kannada.copy(
            streamUrl = minimalResult.streamUrl,
            userAgent = minimalResult.userAgent,
            extraHeaders = minimalResult.serializedHeaders()
        )
        assertTrue(StreamPlayerEngine.usesMinimalCdnHeaders(minimalItem))
        assertEquals(
            "https://jiotvmblive.cdn.jio.com/bpk-tv/Colors_Kannada_HD/index.m3u8",
            StreamPlayerEngine.extractFallbackHlsUrl(minimalItem)
        )
        val minimalProfile = StreamPlayerEngine.resolveRequestProfile(minimalItem, retryAttempt = 0)
        assertFalse(minimalProfile.headers.containsKey(com.example.data.jiotv.JioTvPlaybackResult.MINIMAL_CDN_HEADERS_KEY))
        assertFalse(minimalProfile.headers.containsKey(com.example.data.jiotv.JioTvPlaybackResult.FALLBACK_HLS_HEADER_KEY))
        assertEquals("test-access-token", minimalProfile.headers["accesstoken"])

        // 12. Expanded key/DRM host & path detection + JWT session claim backfill + low bitrate fallback
        assertTrue(JioTvClient.isJioKeyOrApiHost("drm.media.jio.com"))
        assertTrue(JioTvClient.isJioKeyOrApiHost("tv.media.jio.com", "/fallback/bpk-tv/ch/key.pkey"))
        assertTrue(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com", "/fallback/bpk-tv/ch/key.pkey"))
        assertTrue(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com", "/proxy?provider=widevine"))
        assertFalse(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com", "/bpk-tv/ch/index.m3u8"))
        // Crucial: JioTV Broadpeak /Fallback/ HLS playlists & .ts segments are MEDIA CDN, never key/API hosts
        assertFalse(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com", "/bpk-tv/Colors_MOB/Fallback/index.m3u8"))
        assertFalse(JioTvClient.isJioKeyOrApiHost("jiotvmblive.cdn.jio.com", "/bpk-tv/Colors_MOB/Fallback/seg-123.ts"))

        // Surface selection: TextureView for all HLS, L3, and emulators; SurfaceView only for real Widevine L1 DASH
        val hlsJioItem = minimalItem.copy(
            streamUrl = "https://jiotvmblive.cdn.jio.com/bpk-tv/Colors_Kannada_HD/Fallback/index.m3u8"
        )
        assertTrue(StreamPlayerEngine.shouldUseTextureView(hlsJioItem, isEmulator = false, hasWidevineL1 = true))
        val drmDashItem = minimalItem.copy(
            streamUrl = "https://jiotvpllive.cdn.jio.com/bpk-tv/Star_HD/index.mpd",
            extraHeaders = "${com.example.data.jiotv.JioTvPlaybackResult.DRM_LICENSE_HEADER_KEY}: https://tv.media.jio.com/proxy?provider=widevine"
        )
        assertTrue(StreamPlayerEngine.shouldUseTextureView(drmDashItem, isEmulator = true, hasWidevineL1 = true))
        assertTrue(StreamPlayerEngine.shouldUseTextureView(drmDashItem, isEmulator = false, hasWidevineL1 = false))
        assertFalse(StreamPlayerEngine.shouldUseTextureView(drmDashItem, isEmulator = false, hasWidevineL1 = true))

        val jwtPayload = java.util.Base64.getUrlEncoder().withoutPadding().encodeToString(
            """{"data":{"subscriberId":"100200300","uniqueId":"uniq-xyz-99","deviceId":"dev-abc-123"}}""".toByteArray()
        )
        val incompleteSession = JioTvSession(
            mobileNumber = "9876543210",
            ssoToken = "sso-tok",
            authToken = "eyJhbGciOiJIUzI1NiJ9.$jwtPayload.sig"
        )
        val healed = JioTvClient.backfillSessionFromJwt(incompleteSession)
        assertEquals("100200300", healed.crmid)
        assertEquals("100200300", healed.subscriberId)
        assertEquals("uniq-xyz-99", healed.uniqueId)
        assertEquals("dev-abc-123", healed.deviceId)

        val lowOnly = JioTvClient.orderPlaybackCandidates(
            resultUrl = "",
            bitrateAuto = "",
            bitrateHigh = "",
            bitrateMedium = "",
            mpdUrl = "",
            drmLicenseUrl = "",
            isDrm = false,
            bitrateLow = "https://jiotvmblive.cdn.jio.com/bpk-tv/ch/low.m3u8"
        )
        assertEquals(listOf("https://jiotvmblive.cdn.jio.com/bpk-tv/ch/low.m3u8"), lowOnly.map { it.url })
    }

    @Test
    fun jioTvAvailability_filtersDead404ChannelsAndPrioritizesVerifiedLive() {
        val deadChintu = MediaItemEntity(
            id = 1L,
            playlistId = 99L,
            title = "Chintu TV",
            streamUrl = "jiotv://555",
            stalkerType = "jiotv",
            stalkerMovieId = "555",
            groupTitle = "Kids",
            contentType = ContentType.LIVE_TV
        )
        val uncheckedMovie = MediaItemEntity(
            id = 2L,
            playlistId = 99L,
            title = "Udaya Movies",
            streamUrl = "jiotv://601",
            stalkerType = "jiotv",
            stalkerMovieId = "601",
            groupTitle = "Movies",
            contentType = ContentType.LIVE_TV
        )
        val workingAajTak = MediaItemEntity(
            id = 3L,
            playlistId = 99L,
            title = "Aaj Tak",
            streamUrl = "jiotv://173",
            stalkerType = "jiotv",
            stalkerMovieId = "173",
            groupTitle = "News",
            contentType = ContentType.LIVE_TV
        )
        val freeIptv = MediaItemEntity(
            id = 4L,
            playlistId = 2L,
            title = "Free News",
            streamUrl = "https://example.com/free.m3u8",
            groupTitle = "News",
            contentType = ContentType.LIVE_TV
        )

        val state = com.example.data.jiotv.JioTvAvailabilityState(
            isChecking = true,
            checkedCount = 2,
            totalCount = 3,
            playableChannelIds = setOf("173"),
            unavailableChannelIds = setOf("555"),
            hideUnavailable = true
        )

        val all = listOf(deadChintu, uncheckedMovie, workingAajTak, freeIptv)

        // When hideUnavailable = true: dead #555 is hidden, verified #173 floats above unchecked & IPTV
        val filtered = com.example.data.jiotv.JioTvAvailabilityHelper.filterAndPrioritizeChannels(all, state)
        assertEquals(listOf("Aaj Tak", "Udaya Movies", "Free News"), filtered.map { it.title })

        // When hideUnavailable = false: dead #555 stays visible, verified #173 still floats first
        val showingAll = com.example.data.jiotv.JioTvAvailabilityHelper.filterAndPrioritizeChannels(
            all,
            state.copy(hideUnavailable = false)
        )
        assertEquals(listOf("Aaj Tak", "Chintu TV", "Udaya Movies", "Free News"), showingAll.map { it.title })

        // Queue skips already checked IDs and prioritizes remaining unchecked
        val queue = com.example.data.jiotv.JioTvAvailabilityHelper.buildCheckQueue(
            channels = all,
            alreadyCheckedIds = setOf("555", "173")
        )
        assertEquals(listOf("601"), queue)

        // Permanent CDN offline (404) vs India geo-block (451) separation
        assertTrue(
            com.example.data.jiotv.JioTvAvailabilityHelper.isPermanentOfflineError(
                "This JioTV channel stream is currently offline or unavailable (HTTP 404 [CDN manifest])."
            )
        )
        assertFalse(
            com.example.data.jiotv.JioTvAvailabilityHelper.isPermanentOfflineError("CDN 451 geo-restricted")
        )
        assertTrue(
            com.example.data.jiotv.JioTvAvailabilityHelper.isGeoBlockedError("CDN 451 geo-restricted")
        )
        assertFalse(
            com.example.data.jiotv.JioTvAvailabilityHelper.isPermanentOfflineError("JioTV session expired (HTTP 401)")
        )

        // Next working channel picks verified Aaj Tak over unchecked when Chintu TV fails
        val nextWorking = com.example.data.jiotv.JioTvAvailabilityHelper.findNextWorkingJioChannel(
            channels = all,
            excludeChannelId = "555",
            availability = state
        )
        assertEquals("173", nextWorking?.stalkerMovieId)
    }

    @Test
    fun credentialAutoDetector_parsesHyphenLabeledMax4kStalkerBlock() {
        val rawBlock = """
            http://tv.max4k.us/stalker_portal/c/
            mac- 00:1A:79:F5:8F:95
            sn- 99EB2A8128098
            device id 1- 01F71B517FE629CE5FB7158273354EDF361793DC5BB6C481C4957C3356040ABA
            device id 2- 01F71B517FE629CE5FB7158273354EDF361793DC5BB6C481C4957C3356040ABA
        """.trimIndent()

        val detected = CredentialAutoDetector.detect(rawBlock)
        assertTrue(detected is DetectedCredentials.StalkerPortal)
        val portal = detected as DetectedCredentials.StalkerPortal
        assertEquals("http://tv.max4k.us/stalker_portal/c/", portal.portalUrl)
        assertEquals("00:1A:79:F5:8F:95", portal.macAddress)
        assertEquals("99EB2A8128098", portal.serialNumber)
        assertEquals("01F71B517FE629CE5FB7158273354EDF361793DC5BB6C481C4957C3356040ABA", portal.deviceId1)
        assertEquals("01F71B517FE629CE5FB7158273354EDF361793DC5BB6C481C4957C3356040ABA", portal.deviceId2)
    }

    @Test
    fun liveMiniPreview_enforces2SecondDwellAndEligibilityGuards() {
        assertEquals(2_000L, com.example.ui.components.LIVE_PREVIEW_DWELL_MS)

        val iptvChannel = MediaItemEntity(
            id = 10L,
            playlistId = 1L,
            title = "News 24",
            streamUrl = "http://cdn.test/news24.m3u8",
            contentType = ContentType.LIVE_TV
        )
        val jioChannel = MediaItemEntity(
            id = 20L,
            playlistId = -200L,
            title = "Aaj Tak",
            streamUrl = "jiotv://173",
            contentType = ContentType.LIVE_TV,
            stalkerType = "jiotv",
            stalkerMovieId = "173"
        )

        assertTrue(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = iptvChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = true,
                isChannelLocked = false,
                hasActiveModalOrPlayer = false,
                jioTvLoggedIn = false
            )
        )
        assertFalse(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = iptvChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = true,
                isChannelLocked = true,
                hasActiveModalOrPlayer = false,
                jioTvLoggedIn = true
            )
        )
        assertFalse(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = iptvChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = false,
                isChannelLocked = false,
                hasActiveModalOrPlayer = false,
                jioTvLoggedIn = true
            )
        )
        assertFalse(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = iptvChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = true,
                isChannelLocked = false,
                hasActiveModalOrPlayer = true,
                jioTvLoggedIn = true
            )
        )
        assertFalse(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = jioChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = true,
                isChannelLocked = false,
                hasActiveModalOrPlayer = false,
                jioTvLoggedIn = false
            )
        )
        assertTrue(
            com.example.ui.components.canAutoPlayLivePreview(
                channel = jioChannel,
                isCatalogLoaded = true,
                isLifecycleResumed = true,
                isChannelLocked = false,
                hasActiveModalOrPlayer = false,
                jioTvLoggedIn = true
            )
        )

        assertEquals(
            "Preview blocked (India IP needed)",
            com.example.ui.components.formatMiniPreviewError("HTTP 451 geo-restricted")
        )
        assertEquals(
            "Channel offline",
            com.example.ui.components.formatMiniPreviewError("HTTP 404 not found")
        )
    }

    @Test
    fun gitAppUpdater_parsesRepoSlugsAndComparesVersions() {
        val updater = com.example.data.update.GitAppUpdater

        assertEquals("acme/vistaar-tv", updater.parseGitHubRepoSlug("acme/vistaar-tv"))
        assertEquals("acme/vistaar-tv", updater.parseGitHubRepoSlug("https://github.com/acme/vistaar-tv"))
        assertEquals("acme/vistaar-tv", updater.parseGitHubRepoSlug("https://github.com/acme/vistaar-tv.git"))
        assertEquals("acme/vistaar-tv", updater.parseGitHubRepoSlug("https://github.com/acme/vistaar-tv/releases/latest"))
        assertEquals("acme/vistaar-tv", updater.parseGitHubRepoSlug("git@github.com:acme/vistaar-tv.git"))
        org.junit.Assert.assertNull(updater.parseGitHubRepoSlug(""))
        org.junit.Assert.assertNull(updater.parseGitHubRepoSlug("https://example.com/acme/vistaar-tv"))
        org.junit.Assert.assertNull(updater.parseGitHubRepoSlug("../etc/passwd"))
        org.junit.Assert.assertNull(updater.parseGitHubRepoSlug("onlyowner"))

        assertTrue(updater.isNewerVersion("v1.2.0", "1.1.0"))
        assertTrue(updater.isNewerVersion("1.1.1", "1.1.0"))
        assertTrue(updater.isNewerVersion("v2.0", "1.9.9"))
        assertTrue(updater.isNewerVersion("v1.2.0", "1.2.0-beta1"))
        assertFalse(updater.isNewerVersion("v1.1.0", "1.1.0"))
        assertFalse(updater.isNewerVersion("v1.0.9", "1.1.0"))
        assertFalse(updater.isNewerVersion("v1.2.0-rc1", "1.2.0"))
        assertFalse(updater.isNewerVersion("nightly", "1.1.0"))

        assertEquals("app-release.apk", updater.sanitizeApkFileName("../../app-release.apk", "v1.2.0"))
        assertEquals("update_1.2.0.apk", updater.sanitizeApkFileName("badname.zip", "v1.2.0"))
        assertEquals("1.5 MB", updater.formatBytes((1.5 * 1024 * 1024).toLong()))

        assertEquals(
            "SachiSagar5/IPTVPLAYER-FIRE",
            updater.parseGitHubRepoSlug(updater.DEFAULT_UPDATE_REPO_URL)
        )
        assertEquals(
            updater.DEFAULT_UPDATE_REPO_SLUG,
            com.example.data.model.AppSettings().updateRepoSlug
        )
    }

    @Test
    fun cinemaDisplayHelper_sanitizesTitlesFiltersHeroAndBuildsNonRedundantSubtitles() {
        val helper = com.example.ui.components.CinemaDisplayHelper

        // Prefix stripping
        val eng247 = helper.sanitizeMediaDisplayTitle("ENG - 24/7 Die Hard")
        assertEquals("Die Hard", eng247.displayTitle)
        assertEquals("EN", eng247.prefixBadge)

        val enPrefix = helper.sanitizeMediaDisplayTitle("EN - Dune Part Two")
        assertEquals("Dune Part Two", enPrefix.displayTitle)
        assertEquals("EN", enPrefix.prefixBadge)

        val bracket4k = helper.sanitizeMediaDisplayTitle("[4K] Blade Runner 2049")
        assertEquals("Blade Runner 2049", bracket4k.displayTitle)
        assertEquals("4K", bracket4k.prefixBadge)

        // Category slug cleanup
        assertEquals("EN · 4K · MOVIES", helper.cleanCategoryLabel("EN|4K|MOVIES"))

        // Quality badges never claim HD on 504p/480p/SD streams
        val lowRes = MediaItemEntity(
            id = 1L,
            playlistId = 1L,
            title = "ENG - 24/7 Arnold Movies 504P",
            groupTitle = "24/7 ENGLISH MOVIES",
            streamUrl = "http://cdn.test/504p.m3u8",
            contentType = ContentType.MOVIE,
            ratingLabel = "HD"
        )
        assertEquals("504P", helper.extractQualityBadge(lowRes))
        assertTrue(helper.is24x7Channel(lowRes))
        assertTrue(helper.isLowResStream(lowRes))

        val uhdMovie = MediaItemEntity(
            id = 2L,
            playlistId = 1L,
            title = "Interstellar 4K HDR",
            groupTitle = "4K Movies",
            year = "2014",
            streamUrl = "http://cdn.test/interstellar.mkv",
            logoUrl = "https://cdn.test/interstellar.jpg",
            contentType = ContentType.MOVIE,
            description = "Explorers travel through a wormhole in space."
        )
        assertEquals("4K HDR", helper.extractQualityBadge(uhdMovie))
        assertFalse(helper.is24x7Channel(uhdMovie))
        assertFalse(helper.isLowResStream(uhdMovie))

        val liveChannel = MediaItemEntity(
            id = 3L,
            playlistId = 1L,
            title = "News Live",
            groupTitle = "Live News",
            streamUrl = "http://cdn.test/live.m3u8",
            contentType = ContentType.LIVE_TV
        )

        // Hero candidates in MOVIES strictly exclude Live TV, 24/7 channels, and 504p streams
        val candidates = helper.selectFeaturedHeroCandidates(
            items = listOf(liveChannel, lowRes, uhdMovie),
            destination = com.example.ui.viewmodel.AppDestination.MOVIES,
            isItemLocked = { false }
        )
        assertEquals(listOf(uhdMovie.id), candidates.map { it.id })

        // Card subtitle omits redundant row group title and shows Year · Quality
        val sub = helper.buildCinemaCardSubtitle(uhdMovie, rowGroupTitle = "4K Movies")
        assertEquals("2014 · 4K HDR", sub)
        assertFalse(sub.contains("4K Movies", ignoreCase = true))

        // Deterministic fallback style is stable per seed and varies across distinct titles
        val s1a = helper.deterministicCardStyle("10_Heat")
        val s1b = helper.deterministicCardStyle("10_Heat")
        val s2 = helper.deterministicCardStyle("11_Casino")
        assertEquals(s1a, s1b)
        assertTrue(s1a != s2)
    }
}
