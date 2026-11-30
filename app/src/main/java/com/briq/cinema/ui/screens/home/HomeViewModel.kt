package com.briq.cinema.ui.screens.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.local.LibraryRepository
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.data.repository.CatalogRepository
import com.briq.cinema.domain.model.HomeFeedData
import com.briq.cinema.domain.model.MediaItem
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class HomeUiState(
    val isLoading: Boolean = true,
    val feed: HomeFeedData? = null,
    val continueWatching: List<WatchHistoryEntity> = emptyList(),
    val trailerKeys: Map<String, List<String>> = emptyMap(),
    val errorMessage: String? = null,
)

private data class HomeFeedState(
    val isLoading: Boolean = true,
    val feed: HomeFeedData? = null,
    val errorMessage: String? = null,
)

@HiltViewModel
class HomeViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val feedState = MutableStateFlow(HomeFeedState())
    private val trailerKeysState = MutableStateFlow<Map<String, List<String>>>(emptyMap())
    private val requestedTrailerKeys = mutableSetOf<String>()
    private var loadJob: Job? = null

    val uiState: StateFlow<HomeUiState> = combine(
        feedState,
        libraryRepository.continueWatching,
        trailerKeysState,
    ) { feed, continueWatching, trailerKeys ->
        HomeUiState(
            isLoading = feed.isLoading,
            feed = feed.feed,
            continueWatching = continueWatching,
            trailerKeys = trailerKeys,
            errorMessage = feed.errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    init {
        refresh()
    }

    fun refresh() {
        loadJob?.cancel()
        loadJob = viewModelScope.launch {
            feedState.value = feedState.value.copy(
                isLoading = true,
                errorMessage = null,
            )
            catalogRepository.getHomeFeed()
                .onSuccess { data ->
                    feedState.value = HomeFeedState(
                        isLoading = false,
                        feed = data,
                        errorMessage = null,
                    )
                    data.heroItems.firstOrNull()?.let(::loadTrailerFor)
                }
                .onFailure { error ->
                    feedState.value = feedState.value.copy(
                        isLoading = false,
                        errorMessage = error.message ?: "Unable to reach TMDB or AniList.",
                    )
                }
        }
    }

    fun loadTrailerFor(item: MediaItem) {
        val mediaKey = item.mediaKey
        if (!requestedTrailerKeys.add(mediaKey)) return
        viewModelScope.launch {
            val keys = catalogRepository.getTrailerKeys(item.mediaType, item.externalId)
            if (keys.isNotEmpty()) {
                trailerKeysState.update { current ->
                    current + (mediaKey to keys)
                }
            }
        }
    }

    fun removeFromContinueWatching(mediaKey: String) {
        viewModelScope.launch {
            libraryRepository.removeFromHistory(mediaKey)
        }
    }
}
