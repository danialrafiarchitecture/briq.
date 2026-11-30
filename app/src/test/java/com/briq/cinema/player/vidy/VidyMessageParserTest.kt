package com.briq.cinema.player.vidy

import com.briq.cinema.player.model.VidyPlayerEvent
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VidyMessageParserTest {

    @Test
    fun `parse handles PLAYER_EVENT with nested data for timeupdate play pause and ended`() {
        val events = listOf("timeupdate", "play", "pause", "ended")
        for (eventName in events) {
            val json = """
                {
                  "type": "PLAYER_EVENT",
                  "data": {
                    "event": "$eventName",
                    "currentTime": 120,
                    "duration": 5400,
                    "season": 2,
                    "episode": 5
                  }
                }
            """.trimIndent()

            val parsed = VidyMessageParser.parse(json)

            assertEquals(
                VidyPlayerEvent(
                    eventType = eventName,
                    currentTimeSec = 120L,
                    durationSec = 5400L,
                    season = 2,
                    episode = 5,
                ),
                parsed,
            )
        }
    }

    @Test
    fun `parse handles uppercase TIME_UPDATE TIMEUPDATE PAUSED and SEEKED event names`() {
        val uppercaseEvents = listOf(
            "TIME_UPDATE" to "time_update",
            "TIMEUPDATE" to "timeupdate",
            "PROGRESS" to "progress",
            "PAUSED" to "paused",
            "SEEKED" to "seeked",
        )
        for ((rawEvent, expectedNormalized) in uppercaseEvents) {
            val json = """
                {
                  "type": "PLAYER_EVENT",
                  "data": {
                    "event": "$rawEvent",
                    "currentTime": 455,
                    "duration": 7200
                  }
                }
            """.trimIndent()

            val parsed = VidyMessageParser.parse(json)

            assertEquals(
                VidyPlayerEvent(
                    eventType = expectedNormalized,
                    currentTimeSec = 455L,
                    durationSec = 7200L,
                    season = null,
                    episode = null,
                ),
                parsed,
            )
        }
    }

    @Test
    fun `parse handles direct top-level TIME_UPDATE event type`() {
        val json = """
            {
              "type": "TIME_UPDATE",
              "currentTime": 310,
              "duration": 5400
            }
        """.trimIndent()

        val parsed = VidyMessageParser.parse(json)

        assertEquals(
            VidyPlayerEvent(
                eventType = "time_update",
                currentTimeSec = 310L,
                durationSec = 5400L,
                season = null,
                episode = null,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles flat PLAYER_EVENT json without nested data`() {
        val json = """
            {
              "type": "PLAYER_EVENT",
              "event": "PLAY",
              "currentTime": 45,
              "duration": 1800,
              "season": 1,
              "episode": 3
            }
        """.trimIndent()

        val parsed = VidyMessageParser.parse(json)

        assertEquals(
            VidyPlayerEvent(
                eventType = "play",
                currentTimeSec = 45L,
                durationSec = 1800L,
                season = 1,
                episode = 3,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles decimal and string timestamps plus season and episode fields`() {
        val json = """
            {
              "type": "PLAYER_EVENT",
              "data": {
                "event": "timeupdate",
                "currentTime": "98.6",
                "duration": 1440.4,
                "season": "4",
                "episode": "12"
              }
            }
        """.trimIndent()

        val parsed = VidyMessageParser.parse(json)

        assertEquals(
            VidyPlayerEvent(
                eventType = "timeupdate",
                currentTimeSec = 99L,
                durationSec = 1440L,
                season = 4,
                episode = 12,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles MEDIA_DATA payload with nested progress object`() {
        val json = """
            {
              "type": "MEDIA_DATA",
              "data": {
                "last_season_watched": 3,
                "last_episode_watched": 8,
                "progress": {
                  "watched": 612.8,
                  "duration": 2700.2
                }
              }
            }
        """.trimIndent()

        val parsed = VidyMessageParser.parse(json)

        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 613L,
                durationSec = 2700L,
                season = 3,
                episode = 8,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles stringified MEDIA_DATA json data with nested movie media id map`() {
        val innerData = """
            {
              "999999": {
                "id": 999999,
                "progress": { "watched": 55, "duration": 6000 },
                "last_updated": 1710000900
              },
              "271110": {
                "id": 271110,
                "progress": { "watched": 420, "duration": 8820 },
                "last_updated": 1710000500
              }
            }
        """.trimIndent().replace("\"", "\\\"").replace("\n", "")

        val json = """{"type":"MEDIA_DATA","data":"$innerData"}"""

        val parsed = VidyMessageParser.parse(json, expectedExternalId = 271110)

        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 420L,
                durationSec = 8820L,
                season = null,
                episode = null,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles stringified MEDIA_DATA tv show_progress with last_season_watched and last_episode_watched`() {
        val innerData = """
            {
              "1396": {
                "id": 1396,
                "last_season_watched": 3,
                "last_episode_watched": 7,
                "last_updated": 1710000500,
                "show_progress": {
                  "s3e6": {
                    "season": 3,
                    "episode": 6,
                    "progress": { "watched": 2800, "duration": 2850 }
                  },
                  "s3e7": {
                    "season": 3,
                    "episode": 7,
                    "progress": { "watched": 1420.4, "duration": 2850.6 }
                  }
                }
              }
            }
        """.trimIndent().replace("\"", "\\\"").replace("\n", "")

        val json = """{"type":"MEDIA_DATA","data":"$innerData"}"""

        val parsed = VidyMessageParser.parse(json, expectedExternalId = 1396)

        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 1420L,
                durationSec = 2851L,
                season = 3,
                episode = 7,
            ),
            parsed,
        )
    }

    @Test
    fun `parse handles flat MEDIA_DATA payload and clamps negative times to zero`() {
        val json = """
            {
              "type": "MEDIA_DATA",
              "watched": -15,
              "duration": -5,
              "season": 1,
              "episode": 1
            }
        """.trimIndent()

        val parsed = VidyMessageParser.parse(json)

        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 0L,
                durationSec = 0L,
                season = 1,
                episode = 1,
            ),
            parsed,
        )
    }

    @Test
    fun `parse returns null for malformed json empty string and unrelated messages`() {
        assertNull(VidyMessageParser.parse(""))
        assertNull(VidyMessageParser.parse("   \n\t  "))
        assertNull(VidyMessageParser.parse("{not valid json"))
        assertNull(VidyMessageParser.parse("""{"type":"PING","ok":true}"""))
        assertNull(VidyMessageParser.parse("""{"hello":"world"}"""))
        assertNull(VidyMessageParser.parse("""["array", "payload"]"""))
        assertNull(VidyMessageParser.parse("""{"type":"PLAYER_EVENT","data":{"currentTime":10}}"""))
    }

    @Test
    fun `parse MEDIA_DATA multi-film map extracts exact per-film timestamp without cross-film contamination`() {
        val json = """
            {
              "type": "MEDIA_DATA",
              "data": {
                "271110": {
                  "id": 271110,
                  "progress": { "watched": 600, "duration": 8820 },
                  "last_updated": 1710000100
                },
                "299536": {
                  "id": 299536,
                  "progress": { "watched": 1400, "duration": 8940 },
                  "last_updated": 1710000900
                }
              }
            }
        """.trimIndent()

        val movieA = VidyMessageParser.parse(json, expectedExternalId = 271110)
        val movieB = VidyMessageParser.parse(json, expectedExternalId = 299536)
        val missingFilm = VidyMessageParser.parse(json, expectedExternalId = 999999)

        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 600L,
                durationSec = 8820L,
                season = null,
                episode = null,
            ),
            movieA,
        )
        assertEquals(
            VidyPlayerEvent(
                eventType = "media_data",
                currentTimeSec = 1400L,
                durationSec = 8940L,
                season = null,
                episode = null,
            ),
            movieB,
        )
        assertNull(missingFilm)
    }

    @Test
    fun `parse MEDIA_DATA handles prefixed keys and rejects mismatched single-entry explicit id`() {
        val prefixedMapJson = """
            {
              "type": "MEDIA_DATA",
              "data": {
                "movie-271110": { "progress": { "watched": 320, "duration": 7200 } },
                "m299536": { "progress": { "watched": 910, "duration": 8940 } },
                "anime_21": { "anilistId": 21, "season": 1, "episode": 100, "progress": { "watched": 510, "duration": 1440 } }
              }
            }
        """.trimIndent()

        assertEquals(320L, VidyMessageParser.parse(prefixedMapJson, expectedExternalId = 271110)?.currentTimeSec)
        assertEquals(910L, VidyMessageParser.parse(prefixedMapJson, expectedExternalId = 299536)?.currentTimeSec)
        assertEquals(510L, VidyMessageParser.parse(prefixedMapJson, expectedExternalId = 21)?.currentTimeSec)
        assertNull(VidyMessageParser.parse(prefixedMapJson, expectedExternalId = 550))

        val singleMismatchedEntry = """
            {
              "type": "MEDIA_DATA",
              "data": {
                "tmdbId": 299536,
                "progress": { "watched": 1400, "duration": 8940 }
              }
            }
        """.trimIndent()

        assertNull(VidyMessageParser.parse(singleMismatchedEntry, expectedExternalId = 271110))
        assertEquals(1400L, VidyMessageParser.parse(singleMismatchedEntry, expectedExternalId = 299536)?.currentTimeSec)
    }

    @Test
    fun `parse PLAYER_EVENT rejects mismatched explicit media ids and accepts matching or omitted ids`() {
        val mismatchedNested = """
            {
              "type": "PLAYER_EVENT",
              "data": {
                "event": "timeupdate",
                "tmdbId": 299536,
                "currentTime": 1400,
                "duration": 8940
              }
            }
        """.trimIndent()
        val mismatchedDirect = """
            {
              "type": "TIME_UPDATE",
              "mediaId": 299536,
              "currentTime": 1400,
              "duration": 8940
            }
        """.trimIndent()

        assertNull(VidyMessageParser.parse(mismatchedNested, expectedExternalId = 271110))
        assertNull(VidyMessageParser.parse(mismatchedDirect, expectedExternalId = 271110))
        assertEquals(1400L, VidyMessageParser.parse(mismatchedNested, expectedExternalId = 299536)?.currentTimeSec)
        assertEquals(1400L, VidyMessageParser.parse(mismatchedDirect, expectedExternalId = 299536)?.currentTimeSec)

        val omittedIdEvent = """
            {
              "type": "PLAYER_EVENT",
              "data": {
                "event": "timeupdate",
                "currentTime": 600,
                "duration": 8820
              }
            }
        """.trimIndent()
        assertEquals(600L, VidyMessageParser.parse(omittedIdEvent, expectedExternalId = 271110)?.currentTimeSec)
    }
}
