package com.briq.cinema.player.vidy

import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.model.PlaybackSource
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VidyUrlBuilderTest {

    @Test
    fun `buildEmbedUrl builds movie url with accent color autoplay and progress when positive`() {
        val source = PlaybackSource.VidyEmbed(
            mediaType = MediaType.MOVIE,
            externalId = 315162,
            title = "Puss in Boots: The Last Wish",
            resumeSec = 145L,
        )

        val url = VidyUrlBuilder.buildEmbedUrl(source)

        assertEquals(
            "https://www.vidy.st/movie/315162?color=FBD102&autoplay=true&progress=145",
            url,
        )
    }

    @Test
    fun `buildEmbedUrl builds tv url with explicit season and episode`() {
        val source = PlaybackSource.VidyEmbed(
            mediaType = MediaType.TV,
            externalId = 1396,
            title = "Breaking Bad",
            season = 3,
            episode = 7,
            resumeSec = 320L,
        )

        val url = VidyUrlBuilder.buildEmbedUrl(source)

        assertEquals(
            "https://www.vidy.st/tv/1396/3/7?color=FBD102&autoplay=true&progress=320" +
                "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true",
            url,
        )
    }

    @Test
    fun `buildEmbedUrl defaults tv season and episode to 1 and omits progress when zero`() {
        val nullSeasonEpisode = PlaybackSource.VidyEmbed(
            mediaType = MediaType.TV,
            externalId = 1396,
            title = "Breaking Bad",
            season = null,
            episode = null,
            resumeSec = 0L,
        )
        val zeroSeasonEpisode = nullSeasonEpisode.copy(season = 0, episode = -2)

        val expected =
            "https://www.vidy.st/tv/1396/1/1?color=FBD102&autoplay=true" +
                "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true"

        assertEquals(expected, VidyUrlBuilder.buildEmbedUrl(nullSeasonEpisode))
        assertEquals(expected, VidyUrlBuilder.buildEmbedUrl(zeroSeasonEpisode))
        assertFalse(expected.contains("progress="))
    }

    @Test
    fun `buildEmbedUrl builds anime url with integer anilistId episode and omits progress when zero`() {
        val explicit = PlaybackSource.VidyEmbed(
            mediaType = MediaType.ANIME,
            externalId = 21,
            title = "One Piece",
            episode = 1071,
            resumeSec = 89L,
        )
        val defaulted = explicit.copy(episode = null, resumeSec = 0L)

        assertEquals(
            "https://www.vidy.st/anime/21/1071?color=FBD102&autoplay=true&progress=89" +
                "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true",
            VidyUrlBuilder.buildEmbedUrl(explicit),
        )
        assertEquals(
            "https://www.vidy.st/anime/21/1?color=FBD102&autoplay=true" +
                "&nextEpisode=true&episodeSelector=true&autoplayNextEpisode=true",
            VidyUrlBuilder.buildEmbedUrl(defaulted),
        )
    }

    @Test
    fun `buildEmbedUrl omits progress param when resumeSec is zero or negative`() {
        val movie = PlaybackSource.VidyEmbed(
            mediaType = MediaType.MOVIE,
            externalId = 550,
            title = "Fight Club",
            resumeSec = -42L,
        )
        val tv = PlaybackSource.VidyEmbed(
            mediaType = MediaType.TV,
            externalId = 1399,
            title = "Game of Thrones",
            season = 2,
            episode = 9,
            resumeSec = -10L,
        )
        val anime = PlaybackSource.VidyEmbed(
            mediaType = MediaType.ANIME,
            externalId = 16498,
            title = "Attack on Titan",
            episode = 5,
            resumeSec = 0L,
        )

        assertFalse(VidyUrlBuilder.buildEmbedUrl(movie).contains("progress="))
        assertFalse(VidyUrlBuilder.buildEmbedUrl(tv).contains("progress="))
        assertFalse(VidyUrlBuilder.buildEmbedUrl(anime).contains("progress="))
    }

    @Test
    fun `buildWrapperHtml includes required iframe permissions frame source check origin fallback and bridge`() {
        val embedUrl = "https://www.vidy.st/movie/315162?color=FBD102&autoplay=true&progress=12"
        val html = VidyUrlBuilder.buildWrapperHtml(embedUrl)

        assertTrue(html.contains("""allow="encrypted-media; autoplay *; fullscreen *""""))
        assertTrue(html.contains("allowfullscreen"))
        assertTrue(html.contains("vidy.st"))
        assertTrue(html.contains("event.source === frame.contentWindow"))
        assertTrue(html.contains("origin.indexOf(\"vidy.st\") === -1"))
        assertTrue(html.contains("BriqPlayerBridge"))
        assertTrue(html.contains("""frame.style.transform = "none""""))
        assertTrue(html.contains("""frame.style.objectFit = "contain""""))
        assertTrue(html.contains("numericScale <= 1.001"))
        assertTrue(
            html.contains(
                "src=\"https://www.vidy.st/movie/315162?color=FBD102&amp;autoplay=true&amp;progress=12\"",
            ),
        )
    }

    @Test
    fun `buildRuntimeBridgeScript includes direct video observer HUD toggle 5s auto-hide snapshot and framing`() {
        val script = VidyUrlBuilder.buildRuntimeBridgeScript(initialResumeSec = 245L)

        assertTrue(script.contains("window.__briqTargetResumeSec = 245;"))
        assertTrue(script.contains("briq-hud-hidden"))
        assertTrue(script.contains("data-briq-hud"))
        assertTrue(script.contains("5000"))
        assertTrue(script.contains("video.currentTime"))
        assertTrue(script.contains("window.__briqGetSnapshot"))
        assertTrue(script.contains("onVideoState"))
        assertTrue(script.contains("onHudVisibilityChanged"))
        assertTrue(script.contains("video.style.objectFit"))
        assertTrue(script.contains("window.briqSetFraming"))
        assertTrue(script.contains("window.briqPostCommand"))
        assertTrue(script.contains("window.__briqRuntimeInitialized"))
        assertTrue(script.contains("window.__briqCleanup"))
        assertTrue(script.contains("lastNotifiedHudVisible"))
        assertTrue(script.contains("isActualControl"))
        assertTrue(script.contains("briq-hud-shown"))
        assertTrue(script.contains("pointerEvents === \"none\""))
        assertTrue(script.contains("__briqVideoFirstShown"))
        assertTrue(script.contains("detectActiveVideoAspect"))
        assertTrue(script.contains("IMAX_190"))
        assertTrue(script.contains("video.videoWidth"))
        assertTrue(script.contains("overflow"))
        assertTrue(script.contains("1.90"))
        assertFalse(script.contains("MENU_TEXT_REGEX"))
    }

    @Test
    fun `buildRuntimeBridgeScript clamps negative resume seconds to zero`() {
        val script = VidyUrlBuilder.buildRuntimeBridgeScript(initialResumeSec = -99L)

        assertTrue(script.contains("window.__briqTargetResumeSec = 0;"))
    }
}
