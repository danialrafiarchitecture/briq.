package com.briq.cinema.data.remote.anilist

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonObject

@Serializable
data class AniListGraphQlRequest(
    val query: String,
    val variables: JsonObject = JsonObject(emptyMap()),
)

@Serializable
data class AniListPageResponse(
    val data: AniListPageData? = null,
)

@Serializable
data class AniListPageData(
    @SerialName("Page")
    val page: AniListPage? = null,
)

@Serializable
data class AniListPage(
    val media: List<AniListMediaDto> = emptyList(),
)

@Serializable
data class AniListDetailResponse(
    val data: AniListDetailData? = null,
)

@Serializable
data class AniListDetailData(
    @SerialName("Media")
    val media: AniListMediaDto? = null,
)

@Serializable
data class AniListMediaDto(
    val id: Int = 0,
    val title: AniListTitleDto? = null,
    val description: String? = null,
    val coverImage: AniListCoverImageDto? = null,
    val bannerImage: String? = null,
    val averageScore: Int? = null,
    val seasonYear: Int? = null,
    val startDate: AniListFuzzyDateDto? = null,
    val episodes: Int? = null,
    val nextAiringEpisode: AniListNextAiringEpisodeDto? = null,
    val duration: Int? = null,
    val status: String? = null,
    val genres: List<String> = emptyList(),
    val format: String? = null,
    val streamingEpisodes: List<AniListStreamingEpisodeDto> = emptyList(),
    val characters: AniListCharacterConnectionDto? = null,
    val recommendations: AniListRecommendationConnectionDto? = null,
)

@Serializable
data class AniListTitleDto(
    val english: String? = null,
    val romaji: String? = null,
    val native: String? = null,
)

@Serializable
data class AniListCoverImageDto(
    val extraLarge: String? = null,
    val large: String? = null,
)

@Serializable
data class AniListFuzzyDateDto(
    val year: Int? = null,
)

@Serializable
data class AniListNextAiringEpisodeDto(
    val episode: Int? = null,
)

@Serializable
data class AniListStreamingEpisodeDto(
    val title: String? = null,
    val thumbnail: String? = null,
    val url: String? = null,
)

@Serializable
data class AniListCharacterConnectionDto(
    val edges: List<AniListCharacterEdgeDto> = emptyList(),
)

@Serializable
data class AniListCharacterEdgeDto(
    val role: String? = null,
    val node: AniListCharacterNodeDto? = null,
    val voiceActors: List<AniListVoiceActorDto> = emptyList(),
)

@Serializable
data class AniListCharacterNodeDto(
    val id: Int = 0,
    val name: AniListNameDto? = null,
    val image: AniListImageDto? = null,
)

@Serializable
data class AniListVoiceActorDto(
    val id: Int = 0,
    val name: AniListNameDto? = null,
    val image: AniListImageDto? = null,
)

@Serializable
data class AniListNameDto(
    val full: String? = null,
)

@Serializable
data class AniListImageDto(
    val large: String? = null,
)

@Serializable
data class AniListRecommendationConnectionDto(
    val nodes: List<AniListRecommendationNodeDto> = emptyList(),
)

@Serializable
data class AniListRecommendationNodeDto(
    val mediaRecommendation: AniListMediaDto? = null,
)
