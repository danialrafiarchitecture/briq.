package com.briq.cinema.domain.model

enum class MediaType {
    MOVIE,
    TV,
    ANIME,
    ;

    fun mediaKey(externalId: Int): String = when (this) {
        MOVIE -> "movie_$externalId"
        TV -> "tv_$externalId"
        ANIME -> "anime_$externalId"
    }

    companion object {
        fun fromString(raw: String): MediaType = when (raw.trim().uppercase()) {
            "TV", "SHOW", "SHOWS", "SERIES" -> TV
            "ANIME" -> ANIME
            else -> MOVIE
        }
    }
}

enum class CatalogSort(val label: String) {
    TRENDING("Trending"),
    TOP_RATED("Top Rated"),
    UHD_4K("4K"),
    NEW("New"),
}

data class MediaItem(
    val mediaKey: String,
    val mediaType: MediaType,
    val externalId: Int,
    val title: String,
    val overview: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val rating: Double = 0.0,
    val releaseYear: String = "",
    val is4k: Boolean = false,
    val genreIds: List<Int> = emptyList(),
)

data class GenreOption(
    val id: String,
    val name: String,
)

data class CastMember(
    val id: Int,
    val name: String,
    val character: String,
    val profileUrl: String,
)

data class SeasonSummary(
    val seasonNumber: Int,
    val name: String,
    val episodeCount: Int,
)

data class EpisodeItem(
    val episodeNumber: Int,
    val seasonNumber: Int,
    val title: String,
    val overview: String,
    val stillUrl: String,
    val runtimeMinutes: Int?,
    val airDate: String,
)

data class TitleDetail(
    val item: MediaItem,
    val runtimeMinutes: Int?,
    val genres: List<String>,
    val tagline: String,
    val status: String,
    val cast: List<CastMember>,
    val seasons: List<SeasonSummary>,
    val episodes: List<EpisodeItem>,
    val related: List<MediaItem>,
)

data class HomeFeedData(
    val heroItems: List<MediaItem>,
    val topTen: List<MediaItem>,
    val trendingWeek: List<MediaItem>,
    val recentlyAdded4k: List<MediaItem>,
    val popularShows: List<MediaItem>,
    val trendingAnime: List<MediaItem>,
    val genres: List<GenreOption>,
)
