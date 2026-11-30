package com.briq.cinema.data.repository

import com.briq.cinema.data.remote.anilist.AniListApiService
import com.briq.cinema.data.remote.anilist.AniListGraphQlRequest
import com.briq.cinema.data.remote.anilist.AniListMediaDto
import com.briq.cinema.data.remote.anilist.AniListQueries
import com.briq.cinema.data.remote.tmdb.TmdbApiService
import com.briq.cinema.data.remote.tmdb.TmdbImageUrl
import com.briq.cinema.data.remote.tmdb.TmdbMediaDto
import com.briq.cinema.data.remote.tmdb.TmdbMovieDetailDto
import com.briq.cinema.data.remote.tmdb.TmdbSeasonDetailDto
import com.briq.cinema.data.remote.tmdb.TmdbTvDetailDto
import com.briq.cinema.domain.model.CastMember
import com.briq.cinema.domain.model.CatalogSort
import com.briq.cinema.domain.model.EpisodeItem
import com.briq.cinema.domain.model.GenreOption
import com.briq.cinema.domain.model.HomeFeedData
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.domain.model.SeasonSummary
import com.briq.cinema.domain.model.TitleDetail
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import java.util.concurrent.ConcurrentHashMap
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.roundToInt

@Singleton
class CatalogRepository @Inject constructor(
    private val tmdbApi: TmdbApiService,
    private val aniListApi: AniListApiService,
) {
    private val genreCache = ConcurrentHashMap<MediaType, List<GenreOption>>()
    private val trailerKeysCache = ConcurrentHashMap<String, List<String>>()

    suspend fun getHomeFeed(): Result<HomeFeedData> = coroutineScope {
        val trendingAllDeferred = async { safeCall { tmdbApi.getTrendingAllWeek(page = 1) } }
        val trendingMoviesDeferred = async { safeCall { tmdbApi.getTrendingMoviesWeek(page = 1) } }
        val nowPlayingMoviesDeferred = async { safeCall { tmdbApi.getNowPlayingMovies(page = 1) } }
        val popularTvDeferred = async { safeCall { tmdbApi.getPopularTv(page = 1) } }
        val trendingAnimeDeferred = async { safeCall { fetchAniListPage(sort = "TRENDING_DESC", page = 1, perPage = 20) } }
        val genresDeferred = async { safeCall { getGenres(MediaType.MOVIE) } }

        val trendingAllResult = trendingAllDeferred.await()
        val trendingMoviesResult = trendingMoviesDeferred.await()
        val nowPlayingResult = nowPlayingMoviesDeferred.await()
        val popularTvResult = popularTvDeferred.await()
        val trendingAnimeResult = trendingAnimeDeferred.await()
        val genresResult = genresDeferred.await()

        val trendingWeekDtos = trendingAllResult.getOrNull()?.results
            .orEmpty()
            .filter { it.mediaType == "movie" || it.mediaType == "tv" }

        val trendingWeek = trendingWeekDtos.mapNotNull { dto ->
            val type = if (dto.mediaType == "tv") MediaType.TV else MediaType.MOVIE
            dto.toMediaItem(mediaType = type)
        }

        val heroFromTmdb = trendingWeekDtos
            .filter { !it.backdropPath.isNullOrBlank() }
            .take(6)
            .mapNotNull { dto ->
                val type = if (dto.mediaType == "tv") MediaType.TV else MediaType.MOVIE
                dto.toMediaItem(mediaType = type, originalHeroBackdrop = true)
            }

        val topTen = trendingMoviesResult.getOrNull()?.results
            .orEmpty()
            .mapNotNull { it.toMediaItem(mediaType = MediaType.MOVIE) }
            .ifEmpty { trendingWeek }
            .take(10)

        val recentlyAdded4k = nowPlayingResult.getOrNull()?.results
            .orEmpty()
            .mapNotNull { it.toMediaItem(mediaType = MediaType.MOVIE, force4k = true) }

        val popularShows = popularTvResult.getOrNull()?.results
            .orEmpty()
            .mapNotNull { it.toMediaItem(mediaType = MediaType.TV) }

        val trendingAnime = trendingAnimeResult.getOrNull().orEmpty()

        val heroItems = heroFromTmdb.ifEmpty {
            trendingAnime.filter { it.backdropUrl.isNotBlank() }.take(6)
        }

        val genres = genresResult.getOrNull().orEmpty().ifEmpty { DEFAULT_MOVIE_GENRES }

        val hasAnyContent = heroItems.isNotEmpty() ||
            topTen.isNotEmpty() ||
            trendingWeek.isNotEmpty() ||
            recentlyAdded4k.isNotEmpty() ||
            popularShows.isNotEmpty() ||
            trendingAnime.isNotEmpty()

        if (!hasAnyContent) {
            val firstFailure = listOf(
                trendingAllResult,
                trendingMoviesResult,
                nowPlayingResult,
                popularTvResult,
                trendingAnimeResult,
            ).firstNotNullOfOrNull { it.exceptionOrNull() }
                ?: IllegalStateException("Unable to load catalog feed")
            return@coroutineScope Result.failure(firstFailure)
        }

        Result.success(
            HomeFeedData(
                heroItems = heroItems,
                topTen = topTen,
                trendingWeek = trendingWeek,
                recentlyAdded4k = recentlyAdded4k,
                popularShows = popularShows,
                trendingAnime = trendingAnime,
                genres = genres,
            )
        )
    }

    suspend fun getCatalog(
        mediaType: MediaType,
        genreId: String?,
        sort: CatalogSort,
        page: Int = 1,
    ): Result<List<MediaItem>> = safeCall {
        val cleanGenre = genreId?.trim()?.takeIf { it.isNotEmpty() }
        when (mediaType) {
            MediaType.MOVIE -> fetchMovieCatalog(cleanGenre, sort, page)
            MediaType.TV -> fetchTvCatalog(cleanGenre, sort, page)
            MediaType.ANIME -> fetchAnimeCatalog(cleanGenre, sort, page)
        }
    }

    suspend fun getGenres(mediaType: MediaType): List<GenreOption> {
        genreCache[mediaType]?.let { return it }

        if (mediaType == MediaType.ANIME) {
            genreCache[MediaType.ANIME] = DEFAULT_ANIME_GENRES
            return DEFAULT_ANIME_GENRES
        }

        val fetched = safeCall {
            val response = when (mediaType) {
                MediaType.MOVIE -> tmdbApi.getMovieGenres()
                MediaType.TV -> tmdbApi.getTvGenres()
                MediaType.ANIME -> error("Handled above")
            }
            response.genres
                .filter { it.id > 0 && it.name.isNotBlank() }
                .map { GenreOption(id = it.id.toString(), name = it.name) }
        }.getOrNull().orEmpty()

        val resolved = fetched.ifEmpty {
            if (mediaType == MediaType.TV) DEFAULT_TV_GENRES else DEFAULT_MOVIE_GENRES
        }
        if (fetched.isNotEmpty()) {
            genreCache[mediaType] = resolved
        }
        return resolved
    }

    suspend fun searchAll(query: String): Result<List<MediaItem>> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return Result.success(emptyList())

        return coroutineScope {
            val tmdbDeferred = async {
                safeCall {
                    tmdbApi.searchMulti(query = trimmed, page = 1).results
                        .filter { it.mediaType == "movie" || it.mediaType == "tv" }
                        .mapNotNull { dto ->
                            val type = if (dto.mediaType == "tv") MediaType.TV else MediaType.MOVIE
                            dto.toMediaItem(mediaType = type)
                        }
                }
            }
            val aniListDeferred = async {
                safeCall { searchAniList(query = trimmed, page = 1, perPage = 16) }
            }

            val tmdbResult = tmdbDeferred.await()
            val aniListResult = aniListDeferred.await()

            val tmdbItems = tmdbResult.getOrNull().orEmpty()
            val animeItems = aniListResult.getOrNull().orEmpty()

            if (tmdbItems.isEmpty() && animeItems.isEmpty() && tmdbResult.isFailure && aniListResult.isFailure) {
                return@coroutineScope Result.failure(
                    tmdbResult.exceptionOrNull()
                        ?: aniListResult.exceptionOrNull()
                        ?: IllegalStateException("Search failed")
                )
            }

            val combined = buildList {
                val maxSize = maxOf(tmdbItems.size, animeItems.size)
                for (index in 0 until maxSize) {
                    if (index < tmdbItems.size) add(tmdbItems[index])
                    if (index < animeItems.size) add(animeItems[index])
                }
            }.distinctBy { it.mediaKey }

            Result.success(combined)
        }
    }

    suspend fun getTitleDetail(
        mediaType: MediaType,
        externalId: Int,
    ): Result<TitleDetail> = safeCall {
        when (mediaType) {
            MediaType.MOVIE -> {
                val dto = tmdbApi.getMovieDetail(movieId = externalId)
                dto.toTitleDetail()
            }

            MediaType.TV -> {
                val dto = tmdbApi.getTvDetail(tvId = externalId)
                val seasons = dto.toSeasonSummaries()
                val initialSeasonNumber = seasons.firstOrNull()?.seasonNumber
                val initialEpisodes = if (initialSeasonNumber != null) {
                    safeCall { tmdbApi.getTvSeasonDetail(externalId, initialSeasonNumber) }
                        .getOrNull()
                        ?.toEpisodeItems()
                        .orEmpty()
                } else {
                    emptyList()
                }
                dto.toTitleDetail(seasons = seasons, initialEpisodes = initialEpisodes)
            }

            MediaType.ANIME -> {
                val request = AniListGraphQlRequest(
                    query = AniListQueries.ANIME_DETAIL,
                    variables = buildJsonObject {
                        put("id", JsonPrimitive(externalId))
                    },
                )
                val media = aniListApi.queryDetail(request).data?.media
                    ?: throw NoSuchElementException("Anime #$externalId not found")
                media.toTitleDetail()
            }
        }
    }

    suspend fun getTvSeasonEpisodes(
        tmdbId: Int,
        seasonNumber: Int,
    ): Result<List<EpisodeItem>> = safeCall {
        tmdbApi.getTvSeasonDetail(tvId = tmdbId, seasonNumber = seasonNumber).toEpisodeItems()
    }

    suspend fun getTrailerKeys(
        mediaType: MediaType,
        externalId: Int,
    ): List<String> {
        if (externalId <= 0) return emptyList()
        val cacheKey = mediaType.mediaKey(externalId)
        trailerKeysCache[cacheKey]?.let { return it }

        if (mediaType == MediaType.ANIME) {
            trailerKeysCache[cacheKey] = emptyList()
            return emptyList()
        }

        val response = safeCall {
            when (mediaType) {
                MediaType.MOVIE -> tmdbApi.getMovieVideos(externalId)
                MediaType.TV -> tmdbApi.getTvVideos(externalId)
                MediaType.ANIME -> error("Handled above")
            }
        }.getOrNull() ?: return emptyList()

        val selectedKeys = response.results
            .asSequence()
            .filter { video ->
                video.site.equals("YouTube", ignoreCase = true) && video.key.isNotBlank()
            }
            .mapNotNull { video ->
                val cleanKey = video.key.trim()
                if (cleanKey.isEmpty()) return@mapNotNull null
                val priority = when {
                    video.type.equals("Trailer", ignoreCase = true) && video.official -> 0
                    video.type.equals("Trailer", ignoreCase = true) -> 1
                    video.type.equals("Teaser", ignoreCase = true) && video.official -> 2
                    video.type.equals("Teaser", ignoreCase = true) -> 3
                    video.type.equals("Clip", ignoreCase = true) -> 4
                    else -> return@mapNotNull null
                }
                cleanKey to priority
            }
            .sortedBy { it.second }
            .map { it.first }
            .distinct()
            .take(5)
            .toList()

        trailerKeysCache[cacheKey] = selectedKeys
        return selectedKeys
    }

    suspend fun getTrailerKey(
        mediaType: MediaType,
        externalId: Int,
    ): String? = getTrailerKeys(mediaType, externalId).firstOrNull()

    private suspend fun fetchMovieCatalog(
        genreId: String?,
        sort: CatalogSort,
        page: Int,
    ): List<MediaItem> {
        val force4k = sort == CatalogSort.UHD_4K
        val response = if (genreId == null) {
            when (sort) {
                CatalogSort.TRENDING -> tmdbApi.getTrendingMoviesWeek(page = page)
                CatalogSort.TOP_RATED -> tmdbApi.getTopRatedMovies(page = page)
                CatalogSort.UHD_4K -> tmdbApi.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    minVoteCount = 250,
                )
                CatalogSort.NEW -> tmdbApi.getNowPlayingMovies(page = page)
            }
        } else {
            when (sort) {
                CatalogSort.TRENDING -> tmdbApi.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = genreId,
                )
                CatalogSort.TOP_RATED -> tmdbApi.discoverMovies(
                    page = page,
                    sortBy = "vote_average.desc",
                    withGenres = genreId,
                    minVoteCount = 150,
                )
                CatalogSort.UHD_4K -> tmdbApi.discoverMovies(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = genreId,
                    minVoteCount = 200,
                )
                CatalogSort.NEW -> tmdbApi.discoverMovies(
                    page = page,
                    sortBy = "primary_release_date.desc",
                    withGenres = genreId,
                    minVoteCount = 10,
                )
            }
        }

        return response.results.mapNotNull { it.toMediaItem(mediaType = MediaType.MOVIE, force4k = force4k) }
    }

    private suspend fun fetchTvCatalog(
        genreId: String?,
        sort: CatalogSort,
        page: Int,
    ): List<MediaItem> {
        val force4k = sort == CatalogSort.UHD_4K
        val response = if (genreId == null) {
            when (sort) {
                CatalogSort.TRENDING -> tmdbApi.getTrendingTvWeek(page = page)
                CatalogSort.TOP_RATED -> tmdbApi.getTopRatedTv(page = page)
                CatalogSort.UHD_4K -> tmdbApi.discoverTv(
                    page = page,
                    sortBy = "popularity.desc",
                    minVoteCount = 200,
                )
                CatalogSort.NEW -> tmdbApi.getOnTheAirTv(page = page)
            }
        } else {
            when (sort) {
                CatalogSort.TRENDING -> tmdbApi.discoverTv(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = genreId,
                )
                CatalogSort.TOP_RATED -> tmdbApi.discoverTv(
                    page = page,
                    sortBy = "vote_average.desc",
                    withGenres = genreId,
                    minVoteCount = 100,
                )
                CatalogSort.UHD_4K -> tmdbApi.discoverTv(
                    page = page,
                    sortBy = "popularity.desc",
                    withGenres = genreId,
                    minVoteCount = 150,
                )
                CatalogSort.NEW -> tmdbApi.discoverTv(
                    page = page,
                    sortBy = "first_air_date.desc",
                    withGenres = genreId,
                    minVoteCount = 10,
                )
            }
        }

        return response.results.mapNotNull { it.toMediaItem(mediaType = MediaType.TV, force4k = force4k) }
    }

    private suspend fun fetchAnimeCatalog(
        genre: String?,
        sort: CatalogSort,
        page: Int,
    ): List<MediaItem> {
        val aniListSort = when (sort) {
            CatalogSort.TRENDING -> "TRENDING_DESC"
            CatalogSort.TOP_RATED -> "SCORE_DESC"
            CatalogSort.UHD_4K -> "POPULARITY_DESC"
            CatalogSort.NEW -> "START_DATE_DESC"
        }
        val status = if (sort == CatalogSort.NEW) "RELEASING" else null
        return fetchAniListPage(
            sort = aniListSort,
            genre = genre,
            status = status,
            page = page,
            perPage = 24,
            force4k = sort == CatalogSort.UHD_4K,
        )
    }

    private suspend fun fetchAniListPage(
        sort: String,
        genre: String? = null,
        status: String? = null,
        page: Int = 1,
        perPage: Int = 20,
        force4k: Boolean = false,
    ): List<MediaItem> {
        val variables = buildJsonObject {
            put("page", JsonPrimitive(page))
            put("perPage", JsonPrimitive(perPage))
            put("sort", JsonArray(listOf(JsonPrimitive(sort))))
            if (!genre.isNullOrBlank()) {
                put("genre", JsonPrimitive(genre))
            }
            if (!status.isNullOrBlank()) {
                put("status", JsonPrimitive(status))
            }
        }
        val response = aniListApi.queryPage(
            AniListGraphQlRequest(
                query = AniListQueries.CATALOG_PAGE,
                variables = variables,
            )
        )
        return response.data?.page?.media
            .orEmpty()
            .mapNotNull { it.toMediaItem(force4k = force4k) }
    }

    private suspend fun searchAniList(
        query: String,
        page: Int = 1,
        perPage: Int = 16,
    ): List<MediaItem> {
        val variables = buildJsonObject {
            put("search", JsonPrimitive(query))
            put("page", JsonPrimitive(page))
            put("perPage", JsonPrimitive(perPage))
        }
        val response = aniListApi.queryPage(
            AniListGraphQlRequest(
                query = AniListQueries.SEARCH_ANIME,
                variables = variables,
            )
        )
        return response.data?.page?.media
            .orEmpty()
            .mapNotNull { it.toMediaItem() }
    }

    private suspend inline fun <T> safeCall(crossinline block: suspend () -> T): Result<T> =
        try {
            Result.success(block())
        } catch (ce: CancellationException) {
            throw ce
        } catch (t: Throwable) {
            Result.failure(t)
        }

    private fun TmdbMediaDto.toMediaItem(
        mediaType: MediaType,
        originalHeroBackdrop: Boolean = false,
        force4k: Boolean = false,
    ): MediaItem? {
        if (id <= 0) return null
        val resolvedTitle = when (mediaType) {
            MediaType.TV -> name ?: title
            else -> title ?: name
        }?.trim().orEmpty()
        if (resolvedTitle.isEmpty()) return null

        val rawDate = when (mediaType) {
            MediaType.TV -> firstAirDate ?: releaseDate
            else -> releaseDate ?: firstAirDate
        }
        val year = rawDate?.take(4).orEmpty()
        val yearInt = year.toIntOrNull() ?: 0
        val cleanRating = roundRating(voteAverage ?: 0.0)
        val computed4k = force4k || (yearInt >= 2021 && (cleanRating >= 7.0 || (popularity ?: 0.0) >= 80.0))

        return MediaItem(
            mediaKey = mediaType.mediaKey(id),
            mediaType = mediaType,
            externalId = id,
            title = resolvedTitle,
            overview = overview?.trim().orEmpty(),
            posterUrl = TmdbImageUrl.poster(posterPath),
            backdropUrl = TmdbImageUrl.backdrop(backdropPath, original = originalHeroBackdrop),
            rating = cleanRating,
            releaseYear = year,
            is4k = computed4k,
            genreIds = genreIds,
        )
    }

    private fun TmdbMovieDetailDto.toTitleDetail(): TitleDetail {
        val year = releaseDate?.take(4).orEmpty()
        val rating = roundRating(voteAverage ?: 0.0)
        val mediaItem = MediaItem(
            mediaKey = MediaType.MOVIE.mediaKey(id),
            mediaType = MediaType.MOVIE,
            externalId = id,
            title = title?.trim().orEmpty(),
            overview = overview?.trim().orEmpty(),
            posterUrl = TmdbImageUrl.poster(posterPath),
            backdropUrl = TmdbImageUrl.backdrop(backdropPath, original = true),
            rating = rating,
            releaseYear = year,
            is4k = (year.toIntOrNull() ?: 0) >= 2021 && rating >= 6.8,
            genreIds = genres.map { it.id },
        )

        val castMembers = credits?.cast
            .orEmpty()
            .sortedBy { it.order ?: Int.MAX_VALUE }
            .take(16)
            .mapNotNull { cast ->
                val actorName = cast.name?.trim().orEmpty()
                if (actorName.isEmpty()) return@mapNotNull null
                CastMember(
                    id = cast.id,
                    name = actorName,
                    character = cast.character?.trim().orEmpty(),
                    profileUrl = TmdbImageUrl.profile(cast.profilePath),
                )
            }

        val relatedItems = recommendations?.results
            .orEmpty()
            .mapNotNull { it.toMediaItem(mediaType = MediaType.MOVIE) }
            .take(12)

        return TitleDetail(
            item = mediaItem,
            runtimeMinutes = runtime?.takeIf { it > 0 },
            genres = genres.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) },
            tagline = tagline?.trim().orEmpty(),
            status = status?.trim().orEmpty(),
            cast = castMembers,
            seasons = emptyList(),
            episodes = emptyList(),
            related = relatedItems,
        )
    }

    private fun TmdbTvDetailDto.toSeasonSummaries(): List<SeasonSummary> {
        val allSeasons = seasons
            .filter { it.episodeCount > 0 || it.seasonNumber > 0 }
            .sortedBy { it.seasonNumber }
        val nonSpecials = allSeasons.filter { it.seasonNumber > 0 }
        val chosen = nonSpecials.ifEmpty { allSeasons }
        return chosen.map { season ->
            SeasonSummary(
                seasonNumber = season.seasonNumber,
                name = season.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Season ${season.seasonNumber}",
                episodeCount = season.episodeCount,
            )
        }
    }

    private fun TmdbTvDetailDto.toTitleDetail(
        seasons: List<SeasonSummary>,
        initialEpisodes: List<EpisodeItem>,
    ): TitleDetail {
        val year = firstAirDate?.take(4).orEmpty()
        val rating = roundRating(voteAverage ?: 0.0)
        val mediaItem = MediaItem(
            mediaKey = MediaType.TV.mediaKey(id),
            mediaType = MediaType.TV,
            externalId = id,
            title = name?.trim().orEmpty(),
            overview = overview?.trim().orEmpty(),
            posterUrl = TmdbImageUrl.poster(posterPath),
            backdropUrl = TmdbImageUrl.backdrop(backdropPath, original = true),
            rating = rating,
            releaseYear = year,
            is4k = (year.toIntOrNull() ?: 0) >= 2021 && rating >= 6.8,
            genreIds = genres.map { it.id },
        )

        val castMembers = credits?.cast
            .orEmpty()
            .sortedBy { it.order ?: Int.MAX_VALUE }
            .take(16)
            .mapNotNull { cast ->
                val actorName = cast.name?.trim().orEmpty()
                if (actorName.isEmpty()) return@mapNotNull null
                CastMember(
                    id = cast.id,
                    name = actorName,
                    character = cast.character?.trim().orEmpty(),
                    profileUrl = TmdbImageUrl.profile(cast.profilePath),
                )
            }

        val relatedItems = recommendations?.results
            .orEmpty()
            .mapNotNull { it.toMediaItem(mediaType = MediaType.TV) }
            .take(12)

        return TitleDetail(
            item = mediaItem,
            runtimeMinutes = episodeRunTime.firstOrNull { it > 0 },
            genres = genres.mapNotNull { it.name.trim().takeIf(String::isNotEmpty) },
            tagline = tagline?.trim().orEmpty(),
            status = status?.trim().orEmpty(),
            cast = castMembers,
            seasons = seasons,
            episodes = initialEpisodes,
            related = relatedItems,
        )
    }

    private fun TmdbSeasonDetailDto.toEpisodeItems(): List<EpisodeItem> =
        episodes
            .sortedBy { it.episodeNumber }
            .map { ep ->
                EpisodeItem(
                    episodeNumber = ep.episodeNumber,
                    seasonNumber = ep.seasonNumber,
                    title = ep.name?.trim()?.takeIf { it.isNotEmpty() } ?: "Episode ${ep.episodeNumber}",
                    overview = ep.overview?.trim().orEmpty(),
                    stillUrl = TmdbImageUrl.still(ep.stillPath),
                    runtimeMinutes = ep.runtime?.takeIf { it > 0 },
                    airDate = ep.airDate?.trim().orEmpty(),
                )
            }

    private fun AniListMediaDto.toMediaItem(force4k: Boolean = false): MediaItem? {
        if (id <= 0) return null
        val resolvedTitle = listOfNotNull(
            title?.english?.trim()?.takeIf { it.isNotEmpty() },
            title?.romaji?.trim()?.takeIf { it.isNotEmpty() },
            title?.native?.trim()?.takeIf { it.isNotEmpty() },
        ).firstOrNull() ?: return null

        val poster = coverImage?.extraLarge?.takeIf { it.isNotBlank() }
            ?: coverImage?.large?.takeIf { it.isNotBlank() }
            ?: ""
        val backdrop = bannerImage?.takeIf { it.isNotBlank() } ?: poster
        val year = (seasonYear ?: startDate?.year)?.toString().orEmpty()
        val rating = roundRating((averageScore ?: 0) / 10.0)

        return MediaItem(
            mediaKey = MediaType.ANIME.mediaKey(id),
            mediaType = MediaType.ANIME,
            externalId = id,
            title = resolvedTitle,
            overview = stripHtml(description),
            posterUrl = poster,
            backdropUrl = backdrop,
            rating = rating,
            releaseYear = year,
            is4k = force4k || ((seasonYear ?: 0) >= 2023 && rating >= 8.0),
            genreIds = emptyList(),
        )
    }

    private fun AniListMediaDto.toTitleDetail(): TitleDetail {
        val baseItem = toMediaItem() ?: MediaItem(
            mediaKey = MediaType.ANIME.mediaKey(id),
            mediaType = MediaType.ANIME,
            externalId = id,
            title = "Anime #$id",
        )

        val totalEpisodes = when {
            episodes != null && episodes > 0 -> episodes
            nextAiringEpisode?.episode != null && nextAiringEpisode.episode > 1 -> nextAiringEpisode.episode - 1
            streamingEpisodes.isNotEmpty() -> streamingEpisodes.size
            else -> 12
        }.coerceAtMost(200)

        val episodeStillFallback = baseItem.backdropUrl.ifBlank { baseItem.posterUrl }
        val episodeList = (1..totalEpisodes).map { epNumber ->
            val streamed = streamingEpisodes.getOrNull(epNumber - 1)
            val epTitle = streamed?.title?.trim()?.takeIf { it.isNotEmpty() } ?: "Episode $epNumber"
            EpisodeItem(
                episodeNumber = epNumber,
                seasonNumber = 1,
                title = epTitle,
                overview = "",
                stillUrl = streamed?.thumbnail?.takeIf { it.isNotBlank() } ?: episodeStillFallback,
                runtimeMinutes = duration?.takeIf { it > 0 },
                airDate = "",
            )
        }

        val seasons = listOf(
            SeasonSummary(
                seasonNumber = 1,
                name = "Episodes",
                episodeCount = episodeList.size,
            )
        )

        val castMembers = characters?.edges
            .orEmpty()
            .take(16)
            .mapNotNull { edge ->
                val charNode = edge.node ?: return@mapNotNull null
                val charName = charNode.name?.full?.trim().orEmpty()
                val va = edge.voiceActors.firstOrNull()
                val displayName = va?.name?.full?.trim()?.takeIf { it.isNotEmpty() } ?: charName
                if (displayName.isEmpty()) return@mapNotNull null
                val roleLabel = if (va != null && charName.isNotEmpty()) {
                    charName
                } else {
                    edge.role?.lowercase()?.replaceFirstChar { it.uppercase() }.orEmpty()
                }
                CastMember(
                    id = va?.id ?: charNode.id,
                    name = displayName,
                    character = roleLabel,
                    profileUrl = charNode.image?.large?.takeIf { it.isNotBlank() }
                        ?: va?.image?.large.orEmpty(),
                )
            }

        val relatedItems = recommendations?.nodes
            .orEmpty()
            .mapNotNull { it.mediaRecommendation?.toMediaItem() }
            .take(12)

        val prettyStatus = status
            ?.replace('_', ' ')
            ?.lowercase()
            ?.split(' ')
            ?.joinToString(" ") { word -> word.replaceFirstChar { it.uppercase() } }
            .orEmpty()

        return TitleDetail(
            item = baseItem,
            runtimeMinutes = duration?.takeIf { it > 0 },
            genres = genres,
            tagline = format?.replace('_', ' ').orEmpty(),
            status = prettyStatus,
            cast = castMembers,
            seasons = seasons,
            episodes = episodeList,
            related = relatedItems,
        )
    }

    private fun roundRating(raw: Double): Double =
        (raw * 10.0).roundToInt() / 10.0

    private fun stripHtml(raw: String?): String {
        if (raw.isNullOrBlank()) return ""
        return raw
            .replace(HTML_BREAK_REGEX, "\n")
            .replace(HTML_TAG_REGEX, "")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(MULTI_NEWLINE_REGEX, "\n\n")
            .trim()
    }

    companion object {
        private val HTML_BREAK_REGEX = Regex("<br\\s*/?>", RegexOption.IGNORE_CASE)
        private val HTML_TAG_REGEX = Regex("<[^>]+>")
        private val MULTI_NEWLINE_REGEX = Regex("\\n{3,}")

        private val DEFAULT_MOVIE_GENRES = listOf(
            GenreOption("28", "Action"),
            GenreOption("12", "Adventure"),
            GenreOption("16", "Animation"),
            GenreOption("35", "Comedy"),
            GenreOption("80", "Crime"),
            GenreOption("18", "Drama"),
            GenreOption("14", "Fantasy"),
            GenreOption("27", "Horror"),
            GenreOption("9648", "Mystery"),
            GenreOption("878", "Sci-Fi"),
            GenreOption("53", "Thriller"),
        )

        private val DEFAULT_TV_GENRES = listOf(
            GenreOption("10759", "Action & Adventure"),
            GenreOption("16", "Animation"),
            GenreOption("35", "Comedy"),
            GenreOption("80", "Crime"),
            GenreOption("99", "Documentary"),
            GenreOption("18", "Drama"),
            GenreOption("9648", "Mystery"),
            GenreOption("10765", "Sci-Fi & Fantasy"),
        )

        private val DEFAULT_ANIME_GENRES = listOf(
            GenreOption("Action", "Action"),
            GenreOption("Adventure", "Adventure"),
            GenreOption("Comedy", "Comedy"),
            GenreOption("Drama", "Drama"),
            GenreOption("Fantasy", "Fantasy"),
            GenreOption("Horror", "Horror"),
            GenreOption("Mecha", "Mecha"),
            GenreOption("Mystery", "Mystery"),
            GenreOption("Psychological", "Psychological"),
            GenreOption("Romance", "Romance"),
            GenreOption("Sci-Fi", "Sci-Fi"),
            GenreOption("Slice of Life", "Slice of Life"),
            GenreOption("Sports", "Sports"),
            GenreOption("Supernatural", "Supernatural"),
            GenreOption("Thriller", "Thriller"),
        )
    }
}
