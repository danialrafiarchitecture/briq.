package com.briq.cinema.player.media3

import android.content.Context
import android.net.Uri
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.TrackSelectionOverride
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import com.briq.cinema.player.model.MediaTrackOption
import com.briq.cinema.player.model.PlaybackSource
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.Locale

data class Media3PlaybackState(
    val isPlaying: Boolean = false,
    val isBuffering: Boolean = true,
    val isMuted: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val errorMessage: String? = null,
    val videoTracks: List<MediaTrackOption> = emptyList(),
    val audioTracks: List<MediaTrackOption> = emptyList(),
    val subtitleTracks: List<MediaTrackOption> = emptyList(),
    val videoWidth: Int = 0,
    val videoHeight: Int = 0,
    val pixelWidthHeightRatio: Float = 1f,
)

@OptIn(UnstableApi::class)
class Media3PlayerEngine(context: Context) {

    private val appContext = context.applicationContext

    private val trackSelector = DefaultTrackSelector(appContext).apply {
        parameters = buildUponParameters()
            .setMaxVideoSize(3840, 2160)
            .setForceHighestSupportedBitrate(false)
            .build()
    }

    private val renderersFactory = DefaultRenderersFactory(appContext)
        .setExtensionRendererMode(DefaultRenderersFactory.EXTENSION_RENDERER_MODE_OFF)
        .setEnableDecoderFallback(true)

    val player: ExoPlayer = ExoPlayer.Builder(appContext, renderersFactory)
        .setTrackSelector(trackSelector)
        .build()

    private val _state = MutableStateFlow(Media3PlaybackState())
    val state: StateFlow<Media3PlaybackState> = _state.asStateFlow()

    private var volumeBeforeMute: Float = 1f

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _state.update { current ->
                current.copy(
                    isPlaying = isPlaying,
                    positionMs = safePositionMs(),
                    durationMs = safeDurationMs(),
                )
            }
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            _state.update { current ->
                current.copy(
                    isBuffering = playbackState == Player.STATE_BUFFERING,
                    positionMs = safePositionMs(),
                    durationMs = safeDurationMs(),
                )
            }
        }

        override fun onTracksChanged(tracks: Tracks) {
            val video = mutableListOf<MediaTrackOption>()
            val audio = mutableListOf<MediaTrackOption>()
            val subtitle = mutableListOf<MediaTrackOption>()

            tracks.groups.forEachIndexed { groupIndex, group ->
                when (group.type) {
                    C.TRACK_TYPE_VIDEO -> {
                        for (trackIndex in 0 until group.length) {
                            if (!group.isTrackSupported(trackIndex)) continue
                            val format = group.getTrackFormat(trackIndex)
                            val height = format.height
                            val label = buildString {
                                if (height > 0) {
                                    append("${height}p")
                                    if (height >= 2160) append(" (4K)")
                                } else {
                                    append("Video ${trackIndex + 1}")
                                }
                                if (format.bitrate > 0) {
                                    val mbps = format.bitrate / 1_000_000f
                                    if (mbps >= 1f) {
                                        append(String.format(Locale.US, " • %.1f Mbps", mbps))
                                    }
                                }
                            }
                            video += MediaTrackOption(
                                id = "video_${groupIndex}_$trackIndex",
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = label,
                                isSelected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }

                    C.TRACK_TYPE_AUDIO -> {
                        for (trackIndex in 0 until group.length) {
                            if (!group.isTrackSupported(trackIndex)) continue
                            val format = group.getTrackFormat(trackIndex)
                            val baseLabel = format.label?.takeIf { it.isNotBlank() }
                                ?: format.language?.takeIf { it.isNotBlank() }?.let { lang ->
                                    Locale.forLanguageTag(lang).displayLanguage.ifBlank { lang }
                                }
                                ?: "Audio ${audio.size + 1}"
                            val channels = when (format.channelCount) {
                                6 -> " (5.1)"
                                8 -> " (7.1)"
                                else -> ""
                            }
                            audio += MediaTrackOption(
                                id = "audio_${groupIndex}_$trackIndex",
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = "$baseLabel$channels",
                                isSelected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }

                    C.TRACK_TYPE_TEXT -> {
                        for (trackIndex in 0 until group.length) {
                            if (!group.isTrackSupported(trackIndex)) continue
                            val format = group.getTrackFormat(trackIndex)
                            val label = format.label?.takeIf { it.isNotBlank() }
                                ?: format.language?.takeIf { it.isNotBlank() }?.let { lang ->
                                    Locale.forLanguageTag(lang).displayLanguage.ifBlank { lang }
                                }
                                ?: "Subtitle ${subtitle.size + 1}"
                            subtitle += MediaTrackOption(
                                id = "text_${groupIndex}_$trackIndex",
                                groupIndex = groupIndex,
                                trackIndex = trackIndex,
                                label = label,
                                isSelected = group.isTrackSelected(trackIndex),
                            )
                        }
                    }
                }
            }

            _state.update { current ->
                current.copy(
                    videoTracks = video,
                    audioTracks = audio,
                    subtitleTracks = subtitle,
                )
            }
        }

        override fun onVideoSizeChanged(videoSize: VideoSize) {
            _state.update { current ->
                current.copy(
                    videoWidth = videoSize.width.coerceAtLeast(0),
                    videoHeight = videoSize.height.coerceAtLeast(0),
                    pixelWidthHeightRatio = if (videoSize.pixelWidthHeightRatio > 0f) {
                        videoSize.pixelWidthHeightRatio
                    } else {
                        1f
                    },
                )
            }
        }

        override fun onPlayerError(error: PlaybackException) {
            _state.update { current ->
                current.copy(
                    isPlaying = false,
                    isBuffering = false,
                    errorMessage = error.localizedMessage ?: "Playback error (${error.errorCodeName})",
                )
            }
        }
    }

    init {
        player.addListener(playerListener)
    }

    fun load(source: PlaybackSource.DirectStream) {
        val subtitleConfigs = source.subtitleUrls.mapIndexedNotNull { index, rawUrl ->
            val trimmed = rawUrl.trim()
            if (trimmed.isEmpty()) return@mapIndexedNotNull null
            MediaItem.SubtitleConfiguration.Builder(Uri.parse(trimmed))
                .setMimeType(guessSubtitleMimeType(trimmed))
                .setLabel("Subtitle ${index + 1}")
                .build()
        }

        val mediaItemBuilder = MediaItem.Builder()
            .setUri(source.streamUrl.trim())
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(source.title)
                    .build()
            )

        if (!source.mimeType.isNullOrBlank()) {
            mediaItemBuilder.setMimeType(source.mimeType)
        }
        if (subtitleConfigs.isNotEmpty()) {
            mediaItemBuilder.setSubtitleConfigurations(subtitleConfigs)
        }

        val resumeMs = (source.resumeSec.coerceAtLeast(0L)) * 1000L
        _state.update {
            it.copy(
                isBuffering = true,
                errorMessage = null,
                positionMs = resumeMs,
                durationMs = 0L,
                videoWidth = 0,
                videoHeight = 0,
                pixelWidthHeightRatio = 1f,
            )
        }

        player.setMediaItem(mediaItemBuilder.build())
        if (resumeMs > 0L) {
            player.seekTo(resumeMs)
        }
        player.prepare()
        player.playWhenReady = true
    }

    fun togglePlayPause() {
        if (player.isPlaying) {
            pause()
        } else {
            play()
        }
    }

    fun play() {
        if (player.playbackState == Player.STATE_ENDED) {
            player.seekTo(0L)
        }
        player.play()
    }

    fun pause() {
        player.pause()
    }

    fun seekTo(positionMs: Long) {
        val duration = safeDurationMs()
        val clamped = if (duration > 0L) {
            positionMs.coerceIn(0L, duration)
        } else {
            positionMs.coerceAtLeast(0L)
        }
        player.seekTo(clamped)
        refreshPosition()
    }

    fun seekBy(deltaMs: Long) {
        seekTo(safePositionMs() + deltaMs)
    }

    fun toggleMute() {
        val currentlyMuted = _state.value.isMuted
        if (currentlyMuted) {
            player.volume = if (volumeBeforeMute > 0f) volumeBeforeMute else 1f
            _state.update { it.copy(isMuted = false) }
        } else {
            if (player.volume > 0f) {
                volumeBeforeMute = player.volume
            }
            player.volume = 0f
            _state.update { it.copy(isMuted = true) }
        }
    }

    fun refreshPosition() {
        _state.update { current ->
            current.copy(
                positionMs = safePositionMs(),
                durationMs = safeDurationMs(),
            )
        }
    }

    fun selectVideoTrack(option: MediaTrackOption?) {
        val builder = trackSelector.parameters.buildUpon()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_VIDEO)
                .setMaxVideoSize(3840, 2160)
                .setForceHighestSupportedBitrate(false)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex)
            )
        }
        trackSelector.parameters = builder.build()
    }

    fun selectAudioTrack(option: MediaTrackOption) {
        val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
        trackSelector.parameters = trackSelector.parameters.buildUpon()
            .setOverrideForType(
                TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex)
            )
            .build()
    }

    fun selectSubtitleTrack(option: MediaTrackOption?) {
        val builder = trackSelector.parameters.buildUpon()
        if (option == null) {
            builder.clearOverridesOfType(C.TRACK_TYPE_TEXT)
                .setTrackTypeDisabled(C.TRACK_TYPE_TEXT, true)
        } else {
            val group = player.currentTracks.groups.getOrNull(option.groupIndex) ?: return
            builder.setTrackTypeDisabled(C.TRACK_TYPE_TEXT, false)
                .setOverrideForType(
                    TrackSelectionOverride(group.mediaTrackGroup, option.trackIndex)
                )
        }
        trackSelector.parameters = builder.build()
    }

    fun release() {
        player.removeListener(playerListener)
        player.release()
    }

    private fun safePositionMs(): Long = player.currentPosition.coerceAtLeast(0L)

    private fun safeDurationMs(): Long {
        val raw = player.duration
        return if (raw == C.TIME_UNSET || raw < 0L) 0L else raw
    }

    private fun guessSubtitleMimeType(url: String): String {
        val clean = url.substringBefore('?').lowercase(Locale.US)
        return when {
            clean.endsWith(".vtt") -> MimeTypes.TEXT_VTT
            clean.endsWith(".srt") -> MimeTypes.APPLICATION_SUBRIP
            clean.endsWith(".ass") || clean.endsWith(".ssa") -> MimeTypes.TEXT_SSA
            clean.endsWith(".ttml") || clean.endsWith(".dfxp") -> MimeTypes.APPLICATION_TTML
            else -> MimeTypes.TEXT_VTT
        }
    }
}
