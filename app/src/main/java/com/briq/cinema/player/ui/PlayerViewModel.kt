package com.briq.cinema.player.ui

import android.os.SystemClock
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.BuildConfig
import com.briq.cinema.data.local.LibraryRepository
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.data.preferences.AspectRatioMode
import com.briq.cinema.data.preferences.UserPreferencesRepository
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.model.FramingMode
import com.briq.cinema.player.model.PlaybackSource
import com.briq.cinema.player.model.VidyPlayerEvent
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class PlayerUiState(
    val source: PlaybackSource = PlaybackSource.VidyEmbed(
        mediaType = MediaType.MOVIE,
        externalId = 0,
        title = "",
    ),
    val sessionId: Long = 1L,
    val framingMode: FramingMode = FramingMode.FIT,
    val zoomScale: Float = 1f,
    val currentTimeSec: Long = 0L,
    val durationSec: Long = 0L,
    val isPlaying: Boolean = false,
    val showDirectStreamDialog: Boolean = false,
    val showTrackPicker: Boolean = false,
)

@HiltViewModel
class PlayerViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
    private val userPreferencesRepository: UserPreferencesRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(PlayerUiState())
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    private var initialized = false
    private var userOverrodeFraming = false
    private var lastSavedElapsedMs = 0L
    private var initialResumeSec: Long = 0L
    private var sessionStartedElapsedMs: Long = 0L
    private var hasConfirmedProgressPastStartup: Boolean = true
    private var hydrateJob: Job? = null

    init {
        viewModelScope.launch {
            val prefs = userPreferencesRepository.preferences.first()
            if (!userOverrodeFraming) {
                val initialFraming = when (prefs.aspectRatioMode) {
                    AspectRatioMode.FIT -> FramingMode.FIT
                    AspectRatioMode.FILL -> FramingMode.FILL
                    AspectRatioMode.IMAX_190 -> FramingMode.IMAX_190
                }
                _uiState.update { it.copy(framingMode = initialFraming) }
            }
        }
    }

    fun initialize(source: PlaybackSource) {
        if (initialized) return
        initialized = true
        beginPlaybackSession(normalizeSource(source), incrementSession = false)
    }

    fun updateSource(source: PlaybackSource) {
        val normalized = normalizeSource(source)
        if (initialized) {
            flushProgressNow()
        }
        initialized = true
        beginPlaybackSession(normalized, incrementSession = true)
    }

    private fun normalizeSource(source: PlaybackSource): PlaybackSource {
        if (source !is PlaybackSource.VidyEmbed) return source
        return when (source.mediaType) {
            MediaType.MOVIE -> source.copy(season = null, episode = null)
            MediaType.TV -> source.copy(
                season = (source.season ?: 1).coerceAtLeast(1),
                episode = (source.episode ?: 1).coerceAtLeast(1),
            )
            MediaType.ANIME -> source.copy(
                episode = (source.episode ?: 1).coerceAtLeast(1),
            )
        }
    }

    private fun beginPlaybackSession(
        source: PlaybackSource,
        incrementSession: Boolean,
    ) {
        hydrateJob?.cancel()
        val resumeSec = source.resumeSec.coerceAtLeast(0L)
        initialResumeSec = resumeSec
        sessionStartedElapsedMs = SystemClock.elapsedRealtime()
        hasConfirmedProgressPastStartup = resumeSec <= MIN_SAVE_THRESHOLD_SEC
        lastSavedElapsedMs = 0L

        _uiState.update { state ->
            val nextSessionId = if (incrementSession) state.sessionId + 1L else state.sessionId
            state.copy(
                source = source,
                sessionId = nextSessionId,
                currentTimeSec = resumeSec,
                durationSec = 0L,
                isPlaying = false,
                showDirectStreamDialog = false,
                showTrackPicker = false,
            )
        }

        if (source is PlaybackSource.VidyEmbed && resumeSec <= 0L && source.externalId > 0) {
            hydrateResumeFromRoom(
                source = source,
                expectedSessionId = _uiState.value.sessionId,
            )
        }
    }

    private fun hydrateResumeFromRoom(
        source: PlaybackSource.VidyEmbed,
        expectedSessionId: Long,
    ) {
        val mediaKey = source.mediaType.mediaKey(source.externalId)
        hydrateJob = viewModelScope.launch {
            val saved = runCatching {
                libraryRepository.observeWatchHistory(mediaKey).first()
            }.getOrNull() ?: return@launch

            if (saved.currentTimeSec < MIN_SAVE_THRESHOLD_SEC) return@launch

            val matchesEpisode = when (source.mediaType) {
                MediaType.MOVIE -> true
                MediaType.TV -> (saved.season ?: 1) == (source.season ?: 1) &&
                    (saved.episode ?: 1) == (source.episode ?: 1)
                MediaType.ANIME -> (saved.episode ?: 1) == (source.episode ?: 1)
            }
            if (!matchesEpisode) return@launch

            val current = _uiState.value
            if (current.sessionId != expectedSessionId) return@launch
            val activeVidy = current.source as? PlaybackSource.VidyEmbed ?: return@launch
            if (activeVidy.mediaType != source.mediaType || activeVidy.externalId != source.externalId) {
                return@launch
            }
            if (current.currentTimeSec >= MIN_SAVE_THRESHOLD_SEC) return@launch

            val resumedSource = source.copy(resumeSec = saved.currentTimeSec)
            initialResumeSec = saved.currentTimeSec
            sessionStartedElapsedMs = SystemClock.elapsedRealtime()
            hasConfirmedProgressPastStartup = false
            lastSavedElapsedMs = 0L

            _uiState.update { state ->
                val stateVidy = state.source as? PlaybackSource.VidyEmbed
                if (state.sessionId != expectedSessionId ||
                    stateVidy == null ||
                    stateVidy.mediaType != source.mediaType ||
                    stateVidy.externalId != source.externalId
                ) {
                    state
                } else {
                    state.copy(
                        source = resumedSource,
                        sessionId = state.sessionId + 1L,
                        currentTimeSec = saved.currentTimeSec,
                        durationSec = saved.durationSec.coerceAtLeast(state.durationSec),
                    )
                }
            }
        }
    }

    fun switchToDirectStream(url: String, title: String) {
        val trimmedUrl = url.trim()
        if (trimmedUrl.isEmpty()) return
        hydrateJob?.cancel()
        flushProgressNow()

        val current = _uiState.value.source
        val resolvedTitle = title.trim().ifEmpty {
            current.title.ifBlank { "Direct Stream" }
        }
        val mediaKey = when (current) {
            is PlaybackSource.VidyEmbed -> current.mediaType.mediaKey(current.externalId)
            is PlaybackSource.DirectStream -> current.mediaKey
        }
        initialResumeSec = 0L
        sessionStartedElapsedMs = SystemClock.elapsedRealtime()
        hasConfirmedProgressPastStartup = true
        lastSavedElapsedMs = 0L

        _uiState.update { state ->
            state.copy(
                source = PlaybackSource.DirectStream(
                    streamUrl = trimmedUrl,
                    title = resolvedTitle,
                    mediaKey = mediaKey,
                    posterUrl = current.posterUrl,
                    backdropUrl = current.backdropUrl,
                    resumeSec = 0L,
                ),
                sessionId = state.sessionId + 1L,
                currentTimeSec = 0L,
                durationSec = 0L,
                isPlaying = false,
                showDirectStreamDialog = false,
                showTrackPicker = false,
            )
        }
    }

    fun setDirectStreamDialogVisible(visible: Boolean) {
        _uiState.update { it.copy(showDirectStreamDialog = visible) }
    }

    fun setTrackPickerVisible(visible: Boolean) {
        _uiState.update { it.copy(showTrackPicker = visible) }
    }

    fun setFramingMode(mode: FramingMode) {
        userOverrodeFraming = true
        _uiState.update {
            it.copy(
                framingMode = mode,
                zoomScale = if (mode == FramingMode.ZOOM) it.zoomScale else 1f,
            )
        }
    }

    fun setZoomScale(scale: Float) {
        userOverrodeFraming = true
        val clamped = scale.coerceIn(1f, 2f)
        _uiState.update { state ->
            if (clamped > 1.01f) {
                state.copy(framingMode = FramingMode.ZOOM, zoomScale = clamped)
            } else {
                state.copy(
                    framingMode = if (state.framingMode == FramingMode.ZOOM) FramingMode.FIT else state.framingMode,
                    zoomScale = 1f,
                )
            }
        }
    }

    fun resetZoom() {
        _uiState.update { state ->
            state.copy(
                framingMode = if (state.framingMode == FramingMode.ZOOM) FramingMode.FIT else state.framingMode,
                zoomScale = 1f,
            )
        }
    }

    fun onVidyEvent(event: VidyPlayerEvent) {
        val snapshotBefore = _uiState.value
        val activeVidy = snapshotBefore.source as? PlaybackSource.VidyEmbed ?: return
        val expectedSessionId = snapshotBefore.sessionId
        val expectedMediaKey = activeVidy.mediaType.mediaKey(activeVidy.externalId)

        val eventName = event.eventType.lowercase()
        if (eventName == "media_data" &&
            (activeVidy.mediaType == MediaType.TV || activeVidy.mediaType == MediaType.ANIME)
        ) {
            val seasonMismatch = event.season != null &&
                activeVidy.season != null &&
                event.season != activeVidy.season
            val episodeMismatch = event.episode != null &&
                activeVidy.episode != null &&
                event.episode != activeVidy.episode
            if (seasonMismatch || episodeMismatch) {
                return
            }
        }

        val isPlayEvent = eventName == "play" || eventName == "playing"
        val isPauseOrEnd = eventName == "pause" || eventName == "paused" || eventName == "ended"
        val isProgressEvent = eventName in PROGRESS_EVENT_TYPES

        val elapsedSinceStartMs = SystemClock.elapsedRealtime() - sessionStartedElapsedMs
        val acceptEventTime = when {
            event.currentTimeSec < MIN_SAVE_THRESHOLD_SEC -> false
            hasConfirmedProgressPastStartup -> true
            event.currentTimeSec >= (initialResumeSec - RESUME_CONFIRM_WINDOW_SEC)
                .coerceAtLeast(MIN_SAVE_THRESHOLD_SEC) -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            elapsedSinceStartMs >= STARTUP_SETTLE_DELAY_MS &&
                event.currentTimeSec >= MIN_SAVE_THRESHOLD_SEC -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            else -> false
        }

        _uiState.update { state ->
            val currentVidy = state.source as? PlaybackSource.VidyEmbed
            if (state.sessionId != expectedSessionId ||
                currentVidy == null ||
                currentVidy.mediaType.mediaKey(currentVidy.externalId) != expectedMediaKey
            ) {
                return@update state
            }

            val updatedSource = when (currentVidy.mediaType) {
                MediaType.MOVIE -> currentVidy.copy(season = null, episode = null)
                MediaType.TV -> if (eventName != "media_data" && (event.season != null || event.episode != null)) {
                    currentVidy.copy(
                        season = event.season ?: currentVidy.season,
                        episode = event.episode ?: currentVidy.episode,
                    )
                } else {
                    currentVidy
                }
                MediaType.ANIME -> if (eventName != "media_data" && event.episode != null) {
                    currentVidy.copy(
                        season = null,
                        episode = event.episode,
                    )
                } else {
                    currentVidy
                }
            }

            val nextPlaying = when {
                isPlayEvent -> true
                isPauseOrEnd -> false
                isProgressEvent && event.currentTimeSec > 0L -> true
                else -> state.isPlaying
            }

            val nextTime = if (acceptEventTime) {
                event.currentTimeSec
            } else {
                state.currentTimeSec
            }
            val nextDuration = if (event.durationSec > 0L) {
                event.durationSec
            } else {
                state.durationSec
            }

            state.copy(
                source = updatedSource,
                currentTimeSec = nextTime,
                durationSec = nextDuration,
                isPlaying = nextPlaying,
            )
        }

        val snapshotAfter = _uiState.value
        if (snapshotAfter.sessionId != expectedSessionId ||
            sourceMediaKey(snapshotAfter.source) != expectedMediaKey
        ) {
            return
        }

        if (isPauseOrEnd) {
            flushProgressForSession(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        } else if ((isProgressEvent && event.currentTimeSec >= MIN_SAVE_THRESHOLD_SEC && acceptEventTime) || snapshotAfter.isPlaying) {
            saveProgressThrottled(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        }
    }

    fun onDirectVideoState(
        eventType: String,
        currentTimeSec: Long,
        durationSec: Long,
        isPlaying: Boolean,
        season: Int?,
        episode: Int?,
    ) {
        val snapshotBefore = _uiState.value
        val activeVidy = snapshotBefore.source as? PlaybackSource.VidyEmbed ?: return
        val expectedSessionId = snapshotBefore.sessionId
        val expectedMediaKey = activeVidy.mediaType.mediaKey(activeVidy.externalId)
        val eventName = eventType.lowercase()

        val validSeason = season?.takeIf { it > 0 }
        val validEpisode = episode?.takeIf { it > 0 }
        val episodeChanged = when (activeVidy.mediaType) {
            MediaType.MOVIE -> false
            MediaType.TV -> (validSeason != null && validSeason != activeVidy.season) ||
                (validEpisode != null && validEpisode != activeVidy.episode)
            MediaType.ANIME -> validEpisode != null && validEpisode != activeVidy.episode
        }
        if (episodeChanged) {
            initialResumeSec = 0L
            hasConfirmedProgressPastStartup = true
            sessionStartedElapsedMs = SystemClock.elapsedRealtime()
        }

        val elapsedSinceStartMs = SystemClock.elapsedRealtime() - sessionStartedElapsedMs
        val acceptTime = when {
            currentTimeSec < MIN_SAVE_THRESHOLD_SEC -> false
            hasConfirmedProgressPastStartup -> true
            currentTimeSec >= (initialResumeSec - RESUME_CONFIRM_WINDOW_SEC)
                .coerceAtLeast(MIN_SAVE_THRESHOLD_SEC) -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            eventName == "seeked" && elapsedSinceStartMs >= 2_500L -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            elapsedSinceStartMs >= STARTUP_SETTLE_DELAY_MS -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            durationSec > 0L && durationSec <= initialResumeSec -> {
                hasConfirmedProgressPastStartup = true
                true
            }
            else -> false
        }

        _uiState.update { state ->
            val currentVidy = state.source as? PlaybackSource.VidyEmbed
            if (state.sessionId != expectedSessionId ||
                currentVidy == null ||
                currentVidy.mediaType.mediaKey(currentVidy.externalId) != expectedMediaKey
            ) {
                return@update state
            }

            val updatedSource = when (currentVidy.mediaType) {
                MediaType.MOVIE -> currentVidy
                MediaType.TV -> currentVidy.copy(
                    season = validSeason ?: currentVidy.season,
                    episode = validEpisode ?: currentVidy.episode,
                )
                MediaType.ANIME -> currentVidy.copy(
                    episode = validEpisode ?: currentVidy.episode,
                )
            }

            val nextTime = when {
                acceptTime -> currentTimeSec
                episodeChanged -> currentTimeSec.coerceAtLeast(0L)
                else -> state.currentTimeSec
            }
            val nextDuration = if (durationSec > 0L) durationSec else state.durationSec

            state.copy(
                source = updatedSource,
                currentTimeSec = nextTime,
                durationSec = nextDuration,
                isPlaying = isPlaying,
            )
        }

        val snapshotAfter = _uiState.value
        if (snapshotAfter.sessionId != expectedSessionId ||
            sourceMediaKey(snapshotAfter.source) != expectedMediaKey
        ) {
            return
        }

        val isImmediateFlushEvent = eventName == "pause" ||
            eventName == "paused" ||
            eventName == "ended" ||
            eventName == "seeked"
        if (isImmediateFlushEvent && acceptTime) {
            flushProgressForSession(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        } else if (isPlaying && acceptTime) {
            saveProgressThrottled(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        }
    }

    fun commitFinalSnapshot(
        currentTimeSec: Long,
        durationSec: Long,
        season: Int?,
        episode: Int?,
    ) {
        val snapshotBefore = _uiState.value
        val activeVidy = snapshotBefore.source as? PlaybackSource.VidyEmbed ?: return
        val expectedSessionId = snapshotBefore.sessionId
        val expectedMediaKey = activeVidy.mediaType.mediaKey(activeVidy.externalId)

        val validSeason = season?.takeIf { it > 0 }
        val validEpisode = episode?.takeIf { it > 0 }
        val episodeChanged = when (activeVidy.mediaType) {
            MediaType.MOVIE -> false
            MediaType.TV -> (validSeason != null && validSeason != activeVidy.season) ||
                (validEpisode != null && validEpisode != activeVidy.episode)
            MediaType.ANIME -> validEpisode != null && validEpisode != activeVidy.episode
        }
        if (episodeChanged) {
            initialResumeSec = 0L
            hasConfirmedProgressPastStartup = true
        }

        if (currentTimeSec < MIN_SAVE_THRESHOLD_SEC) {
            // Do not overwrite an existing valid bookmark with 0..2s startup/teardown values.
            flushProgressForSession(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
            return
        }

        val canAcceptSnapshotTime = hasConfirmedProgressPastStartup ||
            initialResumeSec <= MIN_SAVE_THRESHOLD_SEC ||
            currentTimeSec >= (initialResumeSec - RESUME_CONFIRM_WINDOW_SEC)
                .coerceAtLeast(MIN_SAVE_THRESHOLD_SEC) ||
            (durationSec > 0L && durationSec <= initialResumeSec)

        if (!canAcceptSnapshotTime) {
            return
        }

        hasConfirmedProgressPastStartup = true
        _uiState.update { state ->
            val currentVidy = state.source as? PlaybackSource.VidyEmbed
            if (state.sessionId != expectedSessionId ||
                currentVidy == null ||
                currentVidy.mediaType.mediaKey(currentVidy.externalId) != expectedMediaKey
            ) {
                return@update state
            }
            val updatedSource = when (currentVidy.mediaType) {
                MediaType.MOVIE -> currentVidy
                MediaType.TV -> currentVidy.copy(
                    season = validSeason ?: currentVidy.season,
                    episode = validEpisode ?: currentVidy.episode,
                )
                MediaType.ANIME -> currentVidy.copy(
                    episode = validEpisode ?: currentVidy.episode,
                )
            }
            state.copy(
                source = updatedSource,
                currentTimeSec = currentTimeSec,
                durationSec = durationSec.coerceAtLeast(state.durationSec),
            )
        }

        val updatedSnapshot = _uiState.value
        if (updatedSnapshot.sessionId != expectedSessionId ||
            sourceMediaKey(updatedSnapshot.source) != expectedMediaKey
        ) {
            return
        }
        lastSavedElapsedMs = SystemClock.elapsedRealtime()
        val entity = buildWatchHistoryEntity(updatedSnapshot) ?: return
        if (BuildConfig.DEBUG) {
            Log.d(
                "BriqVidy",
                "saveProgress(final) key=${entity.mediaKey} sec=${entity.currentTimeSec} dur=${entity.durationSec} s=${entity.season} e=${entity.episode}",
            )
        }
        libraryRepository.saveProgressAppScoped(entity)
    }

    fun onMedia3Progress(positionMs: Long, durationMs: Long, isPlaying: Boolean) {
        val snapshotBefore = _uiState.value
        val expectedSessionId = snapshotBefore.sessionId
        val expectedMediaKey = sourceMediaKey(snapshotBefore.source)
        val wasPlaying = snapshotBefore.isPlaying
        val positionSec = (positionMs / 1000L).coerceAtLeast(0L)
        val durationSec = (durationMs / 1000L).coerceAtLeast(0L)

        _uiState.update { state ->
            if (state.sessionId != expectedSessionId || sourceMediaKey(state.source) != expectedMediaKey) {
                return@update state
            }
            state.copy(
                currentTimeSec = positionSec,
                durationSec = durationSec,
                isPlaying = isPlaying,
            )
        }

        if (wasPlaying && !isPlaying) {
            flushProgressForSession(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        } else if (isPlaying) {
            saveProgressThrottled(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        }
    }

    fun flushProgressNow() {
        flushProgressForSession()
    }

    override fun onCleared() {
        flushProgressNow()
        super.onCleared()
    }

    private fun flushProgressForSession(
        expectedSessionId: Long? = null,
        expectedMediaKey: String? = null,
    ) {
        lastSavedElapsedMs = SystemClock.elapsedRealtime()
        persistCurrentProgress(
            expectedSessionId = expectedSessionId,
            expectedMediaKey = expectedMediaKey,
        )
    }

    private fun saveProgressThrottled(
        expectedSessionId: Long? = null,
        expectedMediaKey: String? = null,
    ) {
        val now = SystemClock.elapsedRealtime()
        if (now - lastSavedElapsedMs >= PROGRESS_SAVE_THROTTLE_MS) {
            lastSavedElapsedMs = now
            persistCurrentProgress(
                expectedSessionId = expectedSessionId,
                expectedMediaKey = expectedMediaKey,
            )
        }
    }

    private fun persistCurrentProgress(
        expectedSessionId: Long? = null,
        expectedMediaKey: String? = null,
    ) {
        val snapshot = _uiState.value
        if (expectedSessionId != null && snapshot.sessionId != expectedSessionId) return
        if (expectedMediaKey != null && sourceMediaKey(snapshot.source) != expectedMediaKey) return
        if (initialResumeSec > MIN_SAVE_THRESHOLD_SEC &&
            !hasConfirmedProgressPastStartup &&
            snapshot.currentTimeSec < MIN_SAVE_THRESHOLD_SEC
        ) {
            return
        }
        val entity = buildWatchHistoryEntity(snapshot) ?: return
        if (BuildConfig.DEBUG) {
            Log.d(
                "BriqVidy",
                "saveProgress key=${entity.mediaKey} sec=${entity.currentTimeSec} dur=${entity.durationSec} s=${entity.season} e=${entity.episode}",
            )
        }
        libraryRepository.saveProgressAppScoped(entity)
    }

    private fun sourceMediaKey(source: PlaybackSource): String = when (source) {
        is PlaybackSource.VidyEmbed -> source.mediaType.mediaKey(source.externalId)
        is PlaybackSource.DirectStream -> source.mediaKey
    }

    private fun buildWatchHistoryEntity(state: PlayerUiState): WatchHistoryEntity? {
        if (state.currentTimeSec < MIN_SAVE_THRESHOLD_SEC) return null
        return when (val src = state.source) {
            is PlaybackSource.VidyEmbed -> {
                if (src.externalId <= 0) return null
                WatchHistoryEntity(
                    mediaKey = src.mediaType.mediaKey(src.externalId),
                    mediaType = src.mediaType.name,
                    externalId = src.externalId,
                    title = src.title.ifBlank { "${src.mediaType.name} #${src.externalId}" },
                    posterUrl = src.posterUrl,
                    backdropUrl = src.backdropUrl,
                    season = if (src.mediaType == MediaType.TV) src.season else null,
                    episode = if (src.mediaType == MediaType.MOVIE) null else src.episode,
                    currentTimeSec = state.currentTimeSec,
                    durationSec = state.durationSec,
                    updatedAt = System.currentTimeMillis(),
                )
            }
            is PlaybackSource.DirectStream -> {
                if (src.mediaKey.isBlank()) return null
                val parsedType = when {
                    src.mediaKey.startsWith("tv_") -> MediaType.TV
                    src.mediaKey.startsWith("anime_") -> MediaType.ANIME
                    else -> MediaType.MOVIE
                }
                val parsedId = src.mediaKey.substringAfter('_').toIntOrNull() ?: return null
                WatchHistoryEntity(
                    mediaKey = src.mediaKey,
                    mediaType = parsedType.name,
                    externalId = parsedId,
                    title = src.title.ifBlank { "Direct Stream" },
                    posterUrl = src.posterUrl,
                    backdropUrl = src.backdropUrl,
                    season = null,
                    episode = null,
                    currentTimeSec = state.currentTimeSec,
                    durationSec = state.durationSec,
                    updatedAt = System.currentTimeMillis(),
                )
            }
        }
    }

    private companion object {
        const val PROGRESS_SAVE_THROTTLE_MS = 5_000L
        const val MIN_SAVE_THRESHOLD_SEC = 3L
        const val RESUME_CONFIRM_WINDOW_SEC = 15L
        const val STARTUP_SETTLE_DELAY_MS = 12_000L
        val PROGRESS_EVENT_TYPES = setOf(
            "timeupdate",
            "time_update",
            "progress",
            "seeked",
            "media_data",
        )
    }
}
