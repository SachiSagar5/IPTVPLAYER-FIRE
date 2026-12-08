package com.example

import com.example.data.model.ContentType
import com.example.data.model.MediaItemEntity
import com.example.data.parser.M3uParser
import com.example.data.parser.StarterCatalogM3u
import com.example.data.stalker.StalkerPortalClient
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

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
}

