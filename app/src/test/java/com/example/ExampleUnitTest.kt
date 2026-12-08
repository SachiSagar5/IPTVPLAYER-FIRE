package com.example

import com.example.data.model.CatalogPriority
import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.model.PlaylistEntity
import com.example.data.model.PlaylistSourceType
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

        // Deep lag-free buffers: VOD buffers deeper than Live TV, both have generous target bytes & back-buffer
        assertTrue(liveCfg.minBufferMs >= 30_000)
        assertTrue(liveCfg.maxBufferMs >= 60_000)
        assertTrue(liveCfg.targetBufferBytes >= 48 * 1024 * 1024)
        assertTrue(movieCfg.minBufferMs >= 60_000)
        assertTrue(movieCfg.maxBufferMs >= 120_000)
        assertTrue(movieCfg.backBufferMs >= 30_000)
        assertEquals(movieCfg, seriesCfg)

        // Accurate MIME inference for HLS, query-param IPTV HLS, DASH, and extensionless/TS streams
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlayerEngine.inferMimeType("https://cdn.example.com/live/ch1.m3u8?token=abc"))
        assertEquals(MimeTypes.APPLICATION_M3U8, StreamPlayerEngine.inferMimeType("http://iptv.example.com/get.php?stream=101&output=m3u8"))
        assertEquals(MimeTypes.APPLICATION_MPD, StreamPlayerEngine.inferMimeType("https://cdn.example.com/movie/manifest.mpd"))
        assertEquals(null, StreamPlayerEngine.inferMimeType("http://iptv.example.com:8080/live/user/pass/7470.ts"))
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

        // 6. Incomplete MAC-only text returns helpful hint
        val incomplete = CredentialAutoDetector.detect("MAC: 00:1A:79:99:88:77") as DetectedCredentials.Incomplete
        assertEquals("00:1A:79:99:88:77", incomplete.detectedMac)
    }
}


