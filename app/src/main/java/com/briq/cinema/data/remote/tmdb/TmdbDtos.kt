package com.briq.cinema.data.remote.tmdb

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

object TmdbImageUrl {
    private const val POSTER_BASE = "https://image.tmdb.org/t/p/w500"
    private const val BACKDROP_BASE = "https://image.tmdb.org/t/p/w780"
    private const val HERO_BACKDROP_BASE = "https://image.tmdb.org/t/p/original"
    private const val PROFILE_BASE = "https://image.tmdb.org/t/p/w185"
    private const val STILL_BASE = "https://image.tmdb.org/t/p/w500"

    fun poster(path: String?): String =
        path?.takeIf { it.isNotBlank() }?.let { "$POSTER_BASE$it" }.orEmpty()

    fun backdrop(path: String?, original: Boolean = false): String =
        path?.takeIf { it.isNotBlank() }?.let {
            val base = if (original) HERO_BACKDROP_BASE else BACKDROP_BASE
            "$base$it"
        }.orEmpty()

    fun profile(path: String?): String =
        path?.takeIf { it.isNotBlank() }?.let { "$PROFILE_BASE$it" }.orEmpty()

    fun still(path: String?): String =
        path?.takeIf { it.isNotBlank() }?.let { "$STILL_BASE$it" }.orEmpty()
}

@Serializable
data class TmdbPagedResponse<T>(
    val page: Int = 1,
    val results: List<T> = emptyList(),
    @SerialName("total_pages")
    val totalPages: Int = 1,
    @SerialName("total_results")
    val totalResults: Int = 0,
)

@Serializable
data class TmdbMediaDto(
    val id: Int = 0,
    @SerialName("media_type")
    val mediaType: String? = null,
    val title: String? = null,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("backdrop_path")
    val backdropPath: String? = null,
    @SerialName("vote_average")
    val voteAverage: Double? = null,
    @SerialName("vote_count")
    val voteCount: Int? = null,
    val popularity: Double? = null,
    @SerialName("release_date")
    val releaseDate: String? = null,
    @SerialName("first_air_date")
    val firstAirDate: String? = null,
    @SerialName("genre_ids")
    val genreIds: List<Int> = emptyList(),
)

@Serializable
data class TmdbGenreListResponse(
    val genres: List<TmdbGenreDto> = emptyList(),
)

@Serializable
data class TmdbGenreDto(
    val id: Int = 0,
    val name: String = "",
)

@Serializable
data class TmdbMovieDetailDto(
    val id: Int = 0,
    val title: String? = null,
    val overview: String? = null,
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("backdrop_path")
    val backdropPath: String? = null,
    @SerialName("vote_average")
    val voteAverage: Double? = null,
    @SerialName("release_date")
    val releaseDate: String? = null,
    val runtime: Int? = null,
    val tagline: String? = null,
    val status: String? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val credits: TmdbCreditsDto? = null,
    val recommendations: TmdbPagedResponse<TmdbMediaDto>? = null,
)

@Serializable
data class TmdbTvDetailDto(
    val id: Int = 0,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("backdrop_path")
    val backdropPath: String? = null,
    @SerialName("vote_average")
    val voteAverage: Double? = null,
    @SerialName("first_air_date")
    val firstAirDate: String? = null,
    @SerialName("episode_run_time")
    val episodeRunTime: List<Int> = emptyList(),
    val tagline: String? = null,
    val status: String? = null,
    val genres: List<TmdbGenreDto> = emptyList(),
    val seasons: List<TmdbSeasonSummaryDto> = emptyList(),
    val credits: TmdbCreditsDto? = null,
    val recommendations: TmdbPagedResponse<TmdbMediaDto>? = null,
)

@Serializable
data class TmdbSeasonSummaryDto(
    val id: Int = 0,
    @SerialName("season_number")
    val seasonNumber: Int = 0,
    val name: String? = null,
    @SerialName("episode_count")
    val episodeCount: Int = 0,
    @SerialName("poster_path")
    val posterPath: String? = null,
    @SerialName("air_date")
    val airDate: String? = null,
)

@Serializable
data class TmdbSeasonDetailDto(
    val id: Int = 0,
    @SerialName("season_number")
    val seasonNumber: Int = 1,
    val name: String? = null,
    val episodes: List<TmdbEpisodeDto> = emptyList(),
)

@Serializable
data class TmdbEpisodeDto(
    @SerialName("episode_number")
    val episodeNumber: Int = 0,
    @SerialName("season_number")
    val seasonNumber: Int = 1,
    val name: String? = null,
    val overview: String? = null,
    @SerialName("still_path")
    val stillPath: String? = null,
    val runtime: Int? = null,
    @SerialName("air_date")
    val airDate: String? = null,
)

@Serializable
data class TmdbCreditsDto(
    val cast: List<TmdbCastDto> = emptyList(),
)

@Serializable
data class TmdbCastDto(
    val id: Int = 0,
    val name: String? = null,
    val character: String? = null,
    @SerialName("profile_path")
    val profilePath: String? = null,
    val order: Int? = null,
)

@Serializable
data class TmdbVideoDto(
    val key: String = "",
    val site: String = "",
    val type: String = "",
    val official: Boolean = false,
)

@Serializable
data class TmdbVideosResponse(
    val results: List<TmdbVideoDto> = emptyList(),
)
