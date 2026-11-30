package com.briq.cinema.player.model

import com.briq.cinema.domain.model.MediaType

sealed interface PlaybackSource {
    val title: String
    val posterUrl: String
    val backdropUrl: String
    val resumeSec: Long

    data class VidyEmbed(
        val mediaType: MediaType,
        val externalId: Int,
        override val title: String,
        override val posterUrl: String = "",
        override val backdropUrl: String = "",
        val season: Int? = null,
        val episode: Int? = null,
        override val resumeSec: Long = 0L,
    ) : PlaybackSource

    data class DirectStream(
        val streamUrl: String,
        val mimeType: String? = null,
        override val title: String,
        val mediaKey: String = "",
        override val posterUrl: String = "",
        override val backdropUrl: String = "",
        val subtitleUrls: List<String> = emptyList(),
        override val resumeSec: Long = 0L,
    ) : PlaybackSource
}

enum class FramingMode(val label: String) {
    FIT("Fit"),
    FILL("Fill"),
    IMAX_190("IMAX 1.90:1"),
    ZOOM("Zoom"),
}

data class VidyPlayerEvent(
    val eventType: String,
    val currentTimeSec: Long,
    val durationSec: Long,
    val season: Int? = null,
    val episode: Int? = null,
)

data class MediaTrackOption(
    val id: String,
    val groupIndex: Int,
    val trackIndex: Int,
    val label: String,
    val isSelected: Boolean,
)

data class PlaybackLaunchRequest(
    val mediaType: MediaType,
    val externalId: Int,
    val title: String,
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val season: Int? = null,
    val episode: Int? = null,
    val resumeSec: Long = 0L,
)
