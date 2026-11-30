package com.briq.cinema.data.remote.anilist

import retrofit2.http.Body
import retrofit2.http.Headers
import retrofit2.http.POST

interface AniListApiService {

    @Headers("Accept: application/json")
    @POST("/")
    suspend fun queryPage(
        @Body request: AniListGraphQlRequest,
    ): AniListPageResponse

    @Headers("Accept: application/json")
    @POST("/")
    suspend fun queryDetail(
        @Body request: AniListGraphQlRequest,
    ): AniListDetailResponse

    companion object {
        const val BASE_URL = "https://graphql.anilist.co/"
    }
}

object AniListQueries {
    const val CATALOG_PAGE: String = """
        query (
          ${'$'}page: Int,
          ${'$'}perPage: Int,
          ${'$'}sort: [MediaSort],
          ${'$'}genre: String,
          ${'$'}status: MediaStatus
        ) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(
              type: ANIME,
              sort: ${'$'}sort,
              genre: ${'$'}genre,
              status: ${'$'}status,
              isAdult: false
            ) {
              id
              title { english romaji native }
              description(asHtml: false)
              coverImage { extraLarge large }
              bannerImage
              averageScore
              seasonYear
              startDate { year }
              episodes
              nextAiringEpisode { episode }
              duration
              status
              genres
              format
            }
          }
        }
    """

    const val SEARCH_ANIME: String = """
        query (${'$'}search: String, ${'$'}page: Int, ${'$'}perPage: Int) {
          Page(page: ${'$'}page, perPage: ${'$'}perPage) {
            media(
              type: ANIME,
              search: ${'$'}search,
              sort: [POPULARITY_DESC],
              isAdult: false
            ) {
              id
              title { english romaji native }
              description(asHtml: false)
              coverImage { extraLarge large }
              bannerImage
              averageScore
              seasonYear
              startDate { year }
              episodes
              nextAiringEpisode { episode }
              duration
              status
              genres
              format
            }
          }
        }
    """

    const val ANIME_DETAIL: String = """
        query (${'$'}id: Int) {
          Media(id: ${'$'}id, type: ANIME) {
            id
            title { english romaji native }
            description(asHtml: false)
            coverImage { extraLarge large }
            bannerImage
            averageScore
            seasonYear
            startDate { year }
            episodes
            nextAiringEpisode { episode }
            duration
            status
            genres
            format
            streamingEpisodes {
              title
              thumbnail
              url
            }
            characters(sort: [ROLE, RELEVANCE], page: 1, perPage: 16) {
              edges {
                role
                node {
                  id
                  name { full }
                  image { large }
                }
                voiceActors(language: JAPANESE, sort: [RELEVANCE]) {
                  id
                  name { full }
                  image { large }
                }
              }
            }
            recommendations(sort: [RATING_DESC], page: 1, perPage: 12) {
              nodes {
                mediaRecommendation {
                  id
                  title { english romaji native }
                  description(asHtml: false)
                  coverImage { extraLarge large }
                  bannerImage
                  averageScore
                  seasonYear
                  startDate { year }
                  episodes
                  genres
                  format
                }
              }
            }
          }
        }
    """
}
