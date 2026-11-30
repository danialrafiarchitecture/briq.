package com.briq.cinema.ui.screens.library

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.local.LibraryRepository
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.data.local.WatchlistEntity
import com.briq.cinema.domain.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

enum class LibraryTab(val label: String) {
    CONTINUE_WATCHING("Continue Watching"),
    WATCHLIST("Watchlist"),
}

enum class WatchlistFilter(val label: String, val mediaType: MediaType?) {
    ALL("All", null),
    MOVIES("Movies", MediaType.MOVIE),
    SHOWS("Shows", MediaType.TV),
    ANIME("Anime", MediaType.ANIME),
}

@Immutable
data class LibraryUiState(
    val selectedTab: LibraryTab = LibraryTab.CONTINUE_WATCHING,
    val watchlistFilter: WatchlistFilter = WatchlistFilter.ALL,
    val continueWatching: List<WatchHistoryEntity> = emptyList(),
    val watchlist: List<WatchlistEntity> = emptyList(),
    val filteredWatchlist: List<WatchlistEntity> = emptyList(),
)

@HiltViewModel
class LibraryViewModel @Inject constructor(
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val selectedTab = MutableStateFlow(LibraryTab.CONTINUE_WATCHING)
    private val watchlistFilter = MutableStateFlow(WatchlistFilter.ALL)

    val uiState: StateFlow<LibraryUiState> = combine(
        selectedTab,
        watchlistFilter,
        libraryRepository.continueWatching,
        libraryRepository.watchlist,
    ) { tab, filter, continueWatching, watchlist ->
        val filtered = if (filter.mediaType == null) {
            watchlist
        } else {
            watchlist.filter { MediaType.fromString(it.mediaType) == filter.mediaType }
        }
        LibraryUiState(
            selectedTab = tab,
            watchlistFilter = filter,
            continueWatching = continueWatching,
            watchlist = watchlist,
            filteredWatchlist = filtered,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = LibraryUiState(),
    )

    fun selectTab(tab: LibraryTab) {
        selectedTab.value = tab
    }

    fun selectWatchlistFilter(filter: WatchlistFilter) {
        watchlistFilter.value = filter
    }

    fun removeFromContinueWatching(mediaKey: String) {
        viewModelScope.launch {
            libraryRepository.removeFromHistory(mediaKey)
        }
    }
}
