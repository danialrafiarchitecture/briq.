package com.briq.cinema.ui.screens.detail

import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.toRoute
import com.briq.cinema.data.local.LibraryRepository
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.data.repository.CatalogRepository
import com.briq.cinema.domain.model.EpisodeItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.domain.model.TitleDetail
import com.briq.cinema.ui.navigation.BriqRoute
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.firstOrNull
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class TitleDetailUiState(
    val mediaType: MediaType,
    val externalId: Int,
    val isLoading: Boolean = true,
    val detail: TitleDetail? = null,
    val errorMessage: String? = null,
    val isInWatchlist: Boolean = false,
    val watchHistory: WatchHistoryEntity? = null,
    val selectedSeason: Int = 1,
    val episodes: List<EpisodeItem> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodesError: String? = null,
)

private data class DetailContentState(
    val isLoading: Boolean = true,
    val detail: TitleDetail? = null,
    val errorMessage: String? = null,
    val selectedSeason: Int = 1,
    val episodes: List<EpisodeItem> = emptyList(),
    val isLoadingEpisodes: Boolean = false,
    val episodesError: String? = null,
)

@HiltViewModel
class TitleDetailViewModel @Inject constructor(
    savedStateHandle: SavedStateHandle,
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val route: BriqRoute.TitleDetail = savedStateHandle.toRoute()
    private val mediaType: MediaType = MediaType.fromString(route.mediaType)
    private val externalId: Int = route.externalId
    private val mediaKey: String = mediaType.mediaKey(externalId)

    private val contentState = MutableStateFlow(DetailContentState())
    private val seasonEpisodesCache = mutableMapOf<Int, List<EpisodeItem>>()
    private var loadJob: Job? = null
    private var seasonJob: Job? = null

    val uiState: StateFlow<TitleDetailUiState> = combine(
        contentState,
        libraryRepository.isInWatchlist(mediaKey),
        libraryRepository.observeWatchHistory(mediaKey),
    ) { content, inWatchlist, history ->
        TitleDetailUiState(
            mediaType = mediaType,
            externalId = externalId,
            isLoading = content.isLoading,
            detail = content.detail,
            errorMessage = content.errorMessage,
            isInWatchlist = inWatchlist,
            watchHistory = history,
            selectedSeason = content.selectedSeason,
            episodes = content.episodes,
            isLoadingEpisodes = content.isLoadingEpisodes,
            episodesError = content.episodesError,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = TitleDetailUiState(
            mediaType = mediaType,
            externalId = externalId,
        ),
    )

    init {
        loadDetail()
    }

    fun retry() {
        loadDetail()
    }

    fun toggleWatchlist() {
        val item = contentState.value.detail?.item ?: return
        viewModelScope.launch {
            libraryRepository.toggleWatchlist(item)
        }
    }

    fun selectSeason(seasonNumber: Int, forceRefresh: Boolean = false) {
        if (mediaType != MediaType.TV) {
            contentState.update { it.copy(selectedSeason = seasonNumber) }
            return
        }

        if (!forceRefresh) {
            seasonEpisodesCache[seasonNumber]?.let { cached ->
                seasonJob?.cancel()
                contentState.update {
                    it.copy(
                        selectedSeason = seasonNumber,
                        episodes = cached,
                        isLoadingEpisodes = false,
                        episodesError = null,
                    )
                }
                return
            }
        }

        seasonJob?.cancel()
        contentState.update {
            it.copy(
                selectedSeason = seasonNumber,
                isLoadingEpisodes = true,
                episodesError = null,
            )
        }
        seasonJob = viewModelScope.launch {
            catalogRepository.getTvSeasonEpisodes(
                tmdbId = externalId,
                seasonNumber = seasonNumber,
            ).fold(
                onSuccess = { fetched ->
                    seasonEpisodesCache[seasonNumber] = fetched
                    contentState.update {
                        it.copy(
                            selectedSeason = seasonNumber,
                            episodes = fetched,
                            isLoadingEpisodes = false,
                            episodesError = null,
                        )
                    }
                },
                onFailure = { error ->
                    contentState.update {
                        it.copy(
                            isLoadingEpisodes = false,
                            episodesError = error.message ?: "Unable to load Season $seasonNumber episodes.",
                        )
                    }
                },
            )
        }
    }

    fun retrySelectedSeason() {
        selectSeason(contentState.value.selectedSeason, forceRefresh = true)
    }

    private fun loadDetail() {
        loadJob?.cancel()
        seasonJob?.cancel()
        contentState.update {
            it.copy(
                isLoading = true,
                errorMessage = null,
            )
        }
        loadJob = viewModelScope.launch {
            catalogRepository.getTitleDetail(
                mediaType = mediaType,
                externalId = externalId,
            ).fold(
                onSuccess = { detail ->
                    val initialSeason = detail.seasons.firstOrNull()?.seasonNumber ?: 1
                    if (mediaType == MediaType.TV && detail.episodes.isNotEmpty()) {
                        seasonEpisodesCache[initialSeason] = detail.episodes
                    }

                    val savedHistory = libraryRepository.observeWatchHistory(mediaKey).firstOrNull()
                    val resumeSeason = savedHistory?.season?.takeIf { s ->
                        mediaType == MediaType.TV && detail.seasons.any { it.seasonNumber == s }
                    }

                    contentState.update {
                        it.copy(
                            isLoading = false,
                            detail = detail,
                            errorMessage = null,
                            selectedSeason = resumeSeason ?: initialSeason,
                            episodes = if (resumeSeason == null || resumeSeason == initialSeason) {
                                detail.episodes
                            } else {
                                emptyList()
                            },
                            isLoadingEpisodes = false,
                            episodesError = null,
                        )
                    }

                    if (resumeSeason != null && resumeSeason != initialSeason) {
                        selectSeason(resumeSeason)
                    }
                },
                onFailure = { error ->
                    contentState.update {
                        it.copy(
                            isLoading = false,
                            errorMessage = error.message ?: "Unable to load title details.",
                        )
                    }
                },
            )
        }
    }
}
