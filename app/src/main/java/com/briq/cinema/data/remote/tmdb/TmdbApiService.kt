package com.briq.cinema.data.remote.tmdb

import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query

interface TmdbApiService {

    @GET("trending/all/week")
    suspend fun getTrendingAllWeek(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("trending/movie/week")
    suspend fun getTrendingMoviesWeek(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("trending/tv/week")
    suspend fun getTrendingTvWeek(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("movie/popular")
    suspend fun getPopularMovies(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("movie/top_rated")
    suspend fun getTopRatedMovies(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("movie/now_playing")
    suspend fun getNowPlayingMovies(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("movie/upcoming")
    suspend fun getUpcomingMovies(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("tv/popular")
    suspend fun getPopularTv(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("tv/top_rated")
    suspend fun getTopRatedTv(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("tv/on_the_air")
    suspend fun getOnTheAirTv(
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("discover/movie")
    suspend fun discoverMovies(
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("vote_count.gte") minVoteCount: Int? = null,
        @Query("primary_release_date.gte") releaseDateGte: String? = null,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("discover/tv")
    suspend fun discoverTv(
        @Query("page") page: Int = 1,
        @Query("sort_by") sortBy: String = "popularity.desc",
        @Query("with_genres") withGenres: String? = null,
        @Query("vote_count.gte") minVoteCount: Int? = null,
        @Query("first_air_date.gte") firstAirDateGte: String? = null,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("movie/{movieId}")
    suspend fun getMovieDetail(
        @Path("movieId") movieId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,recommendations",
    ): TmdbMovieDetailDto

    @GET("tv/{tvId}")
    suspend fun getTvDetail(
        @Path("tvId") tvId: Int,
        @Query("append_to_response") appendToResponse: String = "credits,recommendations",
    ): TmdbTvDetailDto

    @GET("tv/{tvId}/season/{seasonNumber}")
    suspend fun getTvSeasonDetail(
        @Path("tvId") tvId: Int,
        @Path("seasonNumber") seasonNumber: Int,
    ): TmdbSeasonDetailDto

    @GET("movie/{id}/videos")
    suspend fun getMovieVideos(
        @Path("id") movieId: Int,
    ): TmdbVideosResponse

    @GET("tv/{id}/videos")
    suspend fun getTvVideos(
        @Path("id") tvId: Int,
    ): TmdbVideosResponse

    @GET("search/multi")
    suspend fun searchMulti(
        @Query("query") query: String,
        @Query("include_adult") includeAdult: Boolean = false,
        @Query("page") page: Int = 1,
    ): TmdbPagedResponse<TmdbMediaDto>

    @GET("genre/movie/list")
    suspend fun getMovieGenres(): TmdbGenreListResponse

    @GET("genre/tv/list")
    suspend fun getTvGenres(): TmdbGenreListResponse

    companion object {
        const val BASE_URL = "https://api.themoviedb.org/3/"
        const val HOST = "api.themoviedb.org"
    }
}
