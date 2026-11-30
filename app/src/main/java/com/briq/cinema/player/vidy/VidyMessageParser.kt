package com.briq.cinema.player.vidy

import com.briq.cinema.player.model.VidyPlayerEvent
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.doubleOrNull
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import java.util.Locale
import kotlin.math.roundToLong

object VidyMessageParser {

    private val json = Json {
        ignoreUnknownKeys = true
        isLenient = true
    }

    private val directPlayerEventTypes = setOf(
        "TIME_UPDATE",
        "TIMEUPDATE",
        "PROGRESS",
        "PLAY",
        "PLAYING",
        "PAUSE",
        "PAUSED",
        "ENDED",
        "SEEKED",
    )

    private val MEDIA_ID_KEYS = arrayOf(
        "id",
        "tmdbId",
        "tmdb_id",
        "anilistId",
        "anilist_id",
        "mediaId",
        "media_id",
        "externalId",
        "external_id",
    )

    private val MEDIA_KEY_ID_REGEX = Regex(
        "^(?:(?:movie|tv|anime|tmdb|anilist|media)[_:-]?|[mta][_-]?)?(\\d+)$",
        RegexOption.IGNORE_CASE,
    )

    fun parse(
        rawJson: String,
        expectedExternalId: Int? = null,
    ): VidyPlayerEvent? {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return null

        val root = parseJsonObject(trimmed) ?: return null
        val topType = root.stringOrNull("type")?.uppercase(Locale.US)
        val dataObj = resolveDataObject(root["data"])

        return when {
            topType == "MEDIA_DATA" -> parseMediaData(root, dataObj, expectedExternalId)
            topType == "PLAYER_EVENT" -> parsePlayerEvent(root, dataObj, expectedExternalId)
            topType != null && topType in directPlayerEventTypes ->
                parsePlayerEvent(root, dataObj, expectedExternalId, fallbackEventType = topType)
            root.stringOrNull("event") != null || dataObj?.stringOrNull("event") != null ->
                parsePlayerEvent(root, dataObj, expectedExternalId)
            else -> null
        }
    }

    private fun parseJsonObject(raw: String): JsonObject? {
        val element = runCatching { json.parseToJsonElement(raw) }.getOrNull() ?: return null
        if (element is JsonObject) return element
        if (element is JsonPrimitive && element.isString) {
            val nested = runCatching { json.parseToJsonElement(element.content) }.getOrNull()
            if (nested is JsonObject) return nested
        }
        return null
    }

    private fun resolveDataObject(element: JsonElement?): JsonObject? {
        if (element is JsonObject) return element
        if (element is JsonPrimitive && element.isString) {
            return parseJsonObject(element.content)
        }
        return null
    }

    private fun parsePlayerEvent(
        root: JsonObject,
        dataObj: JsonObject?,
        expectedExternalId: Int? = null,
        fallbackEventType: String? = null,
    ): VidyPlayerEvent? {
        val payload = dataObj ?: root
        if (expectedExternalId != null) {
            val explicitId = payload.explicitMediaIdOrNull() ?: root.explicitMediaIdOrNull()
            if (explicitId != null && explicitId != expectedExternalId) {
                return null
            }
        }
        val eventType = payload.stringOrNull("event")
            ?: root.stringOrNull("event")
            ?: payload.stringOrNull("action")
            ?: fallbackEventType
            ?: return null

        val currentTime = payload.secondsOrNull("currentTime", "current_time", "watched", "progress", "position", "time")
            ?: root.secondsOrNull("currentTime", "current_time", "watched", "progress", "position", "time")
            ?: 0L
        val duration = payload.secondsOrNull("duration", "totalDuration", "length")
            ?: root.secondsOrNull("duration", "totalDuration", "length")
            ?: 0L
        val season = payload.intOrNull("season") ?: root.intOrNull("season")
        val episode = payload.intOrNull("episode") ?: root.intOrNull("episode")

        return VidyPlayerEvent(
            eventType = eventType.lowercase(Locale.US),
            currentTimeSec = currentTime.coerceAtLeast(0L),
            durationSec = duration.coerceAtLeast(0L),
            season = season,
            episode = episode,
        )
    }

    private fun parseMediaData(
        root: JsonObject,
        dataObj: JsonObject?,
        expectedExternalId: Int?,
    ): VidyPlayerEvent? {
        val container = dataObj ?: root
        val entry = selectMediaEntry(container, root, expectedExternalId) ?: return null
        val progressObj = resolveDataObject(entry["progress"])
        val showProgressObj = resolveDataObject(entry["show_progress"])

        var season = entry.intOrNull("season", "last_season_watched")
            ?: root.intOrNull("season", "last_season_watched")
        var episode = entry.intOrNull("episode", "last_episode_watched")
            ?: root.intOrNull("episode", "last_episode_watched")

        val showEntry = selectShowEpisodeEntry(showProgressObj, season, episode)
        val showEntryProgress = resolveDataObject(showEntry?.get("progress"))
        if (season == null) {
            season = showEntry?.intOrNull("season")
        }
        if (episode == null) {
            episode = showEntry?.intOrNull("episode")
        }

        val showTime = showEntryProgress?.secondsOrNull("watched", "currentTime", "current_time", "time")
            ?: showEntry?.secondsOrNull("watched", "currentTime", "current_time", "progress", "time")
        val showDuration = showEntryProgress?.secondsOrNull("duration", "totalDuration", "length")
            ?: showEntry?.secondsOrNull("duration", "totalDuration", "length")

        val directTime = progressObj?.secondsOrNull("watched", "currentTime", "current_time", "time")
            ?: entry.secondsOrNull("watched", "currentTime", "current_time", "progress")
            ?: root.secondsOrNull("watched", "currentTime", "current_time")
        val directDuration = progressObj?.secondsOrNull("duration", "totalDuration", "length")
            ?: entry.secondsOrNull("duration", "totalDuration", "length")
            ?: root.secondsOrNull("duration", "totalDuration", "length")

        val currentTime = when {
            showTime != null && showTime > 0L -> showTime
            directTime != null -> directTime
            showTime != null -> showTime
            else -> 0L
        }
        val duration = when {
            showDuration != null && showDuration > 0L -> showDuration
            directDuration != null -> directDuration
            showDuration != null -> showDuration
            else -> 0L
        }

        return VidyPlayerEvent(
            eventType = "media_data",
            currentTimeSec = currentTime.coerceAtLeast(0L),
            durationSec = duration.coerceAtLeast(0L),
            season = season,
            episode = episode,
        )
    }

    private fun selectMediaEntry(
        container: JsonObject,
        root: JsonObject,
        expectedExternalId: Int?,
    ): JsonObject? {
        val hasDirectFields = container["progress"] != null ||
            container["show_progress"] != null ||
            container.secondsOrNull("watched", "currentTime", "current_time", "progress") != null ||
            container.intOrNull("season", "last_season_watched", "episode", "last_episode_watched") != null
        if (hasDirectFields) {
            if (expectedExternalId != null) {
                val explicitId = container.explicitMediaIdOrNull() ?: root.explicitMediaIdOrNull()
                if (explicitId != null && explicitId != expectedExternalId) {
                    return null
                }
            }
            return container
        }

        val nestedEntries = container.entries.mapNotNull { (key, value) ->
            val obj = value as? JsonObject ?: return@mapNotNull null
            key to obj
        }
        if (nestedEntries.isEmpty()) {
            return if (expectedExternalId != null) null else container
        }

        if (expectedExternalId != null) {
            nestedEntries.firstOrNull { (key, obj) ->
                val keyMatches = extractIdFromKey(key) == expectedExternalId
                val entryId = obj.explicitMediaIdOrNull()
                keyMatches && (entryId == null || entryId == expectedExternalId)
            }?.let { return it.second }

            nestedEntries.firstOrNull { (_, obj) ->
                obj.explicitMediaIdOrNull() == expectedExternalId
            }?.let { return it.second }

            return null
        }

        return nestedEntries
            .map { it.second }
            .maxWithOrNull(
                compareBy<JsonObject>(
                    { (extractEntryWatchedSeconds(it) ?: 0L) > 0L },
                    { it.secondsOrNull("last_updated", "updatedAt", "updated_at") ?: 0L },
                    { extractEntryWatchedSeconds(it) ?: 0L },
                ),
            )
    }

    private fun extractIdFromKey(key: String): Int? {
        val match = MEDIA_KEY_ID_REGEX.matchEntire(key.trim()) ?: return null
        return match.groupValues[1].toIntOrNull()
    }

    private fun JsonObject.explicitMediaIdOrNull(): Int? {
        intOrNull(*MEDIA_ID_KEYS)?.let { return it }
        for (key in MEDIA_ID_KEYS) {
            val raw = stringOrNull(key) ?: continue
            extractIdFromKey(raw)?.let { return it }
        }
        return null
    }

    private fun selectShowEpisodeEntry(
        showProgressObj: JsonObject?,
        season: Int?,
        episode: Int?,
    ): JsonObject? {
        if (showProgressObj == null || showProgressObj.isEmpty()) return null

        if (season != null && episode != null) {
            val keys = listOf(
                "s${season}e${episode}",
                String.format(Locale.US, "s%02de%02d", season, episode),
                "${season}x${episode}",
                "${season}_${episode}",
            )
            for (candidate in keys) {
                showProgressObj.entries.firstOrNull {
                    it.key.equals(candidate, ignoreCase = true)
                }?.value?.let { element ->
                    (element as? JsonObject)?.let { return it }
                }
            }
        } else if (episode != null) {
            val epKeys = listOf("$episode", "e$episode", "ep$episode")
            for (candidate in epKeys) {
                showProgressObj.entries.firstOrNull {
                    it.key.equals(candidate, ignoreCase = true)
                }?.value?.let { element ->
                    (element as? JsonObject)?.let { return it }
                }
            }
        }

        val episodeObjects = showProgressObj.values.mapNotNull { it as? JsonObject }
        if (episodeObjects.isEmpty()) return null

        if (season != null && episode != null) {
            episodeObjects.firstOrNull {
                it.intOrNull("season") == season && it.intOrNull("episode") == episode
            }?.let { return it }
        } else if (episode != null) {
            episodeObjects.firstOrNull {
                it.intOrNull("episode") == episode
            }?.let { return it }
        }

        return episodeObjects.maxWithOrNull(
            compareBy<JsonObject>(
                { (extractEpisodeWatchedSeconds(it) ?: 0L) > 0L },
                { it.secondsOrNull("last_updated", "updatedAt", "updated_at") ?: 0L },
                { extractEpisodeWatchedSeconds(it) ?: 0L },
            ),
        )
    }

    private fun extractEntryWatchedSeconds(entry: JsonObject): Long? {
        val progressObj = resolveDataObject(entry["progress"])
        return progressObj?.secondsOrNull("watched", "currentTime", "current_time", "time")
            ?: entry.secondsOrNull("watched", "currentTime", "current_time", "progress")
    }

    private fun extractEpisodeWatchedSeconds(epObj: JsonObject): Long? {
        val progressObj = resolveDataObject(epObj["progress"])
        return progressObj?.secondsOrNull("watched", "currentTime", "current_time", "time")
            ?: epObj.secondsOrNull("watched", "currentTime", "current_time", "progress", "time")
    }

    private fun JsonObject.stringOrNull(vararg keys: String): String? {
        for (key in keys) {
            val primitive = this[key] as? JsonPrimitive ?: continue
            if (primitive.isString && primitive.content.isNotBlank()) {
                return primitive.content
            }
        }
        return null
    }

    private fun JsonObject.intOrNull(vararg keys: String): Int? {
        for (key in keys) {
            val primitive = this[key] as? JsonPrimitive ?: continue
            primitive.intOrNull?.let { return it }
            primitive.content.toIntOrNull()?.let { return it }
        }
        return null
    }

    private fun JsonObject.secondsOrNull(vararg keys: String): Long? {
        for (key in keys) {
            val element: JsonElement = this[key] ?: continue
            val primitive = element as? JsonPrimitive ?: continue
            primitive.longOrNull?.let { return it }
            primitive.doubleOrNull?.let { if (it.isFinite()) return it.roundToLong() }
            primitive.content.toDoubleOrNull()?.let { if (it.isFinite()) return it.roundToLong() }
        }
        return null
    }
}
