package com.briq.cinema.ui.screens.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.repository.CatalogRepository
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import javax.inject.Inject

enum class SearchFilter(val label: String) {
    ALL("All"),
    MOVIES("Movies"),
    SHOWS("Shows"),
    ANIME("Anime"),
    ;

    fun matches(mediaType: MediaType): Boolean = when (this) {
        ALL -> true
        MOVIES -> mediaType == MediaType.MOVIE
        SHOWS -> mediaType == MediaType.TV
        ANIME -> mediaType == MediaType.ANIME
    }
}

data class SearchUiState(
    val query: String = "",
    val activeQuery: String = "",
    val selectedFilter: SearchFilter = SearchFilter.ALL,
    val allResults: List<MediaItem> = emptyList(),
    val filteredResults: List<MediaItem> = emptyList(),
    val isLoading: Boolean = false,
    val hasSearched: Boolean = false,
    val errorMessage: String? = null,
)

private sealed interface SearchExecutionState {
    data object Idle : SearchExecutionState
    data class Loading(val query: String) : SearchExecutionState
    data class Success(val query: String, val items: List<MediaItem>) : SearchExecutionState
    data class Error(val query: String, val message: String) : SearchExecutionState
}

@OptIn(FlowPreview::class, ExperimentalCoroutinesApi::class)
@HiltViewModel
class SearchViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val rawQuery = MutableStateFlow("")
    private val selectedFilter = MutableStateFlow(SearchFilter.ALL)
    private val retryTrigger = MutableStateFlow(0)

    private val debouncedQuery = rawQuery
        .map { it.trim() }
        .debounce { query -> if (query.isEmpty()) 0L else 350L }
        .distinctUntilChanged()

    private val executionState: StateFlow<SearchExecutionState> =
        combine(debouncedQuery, retryTrigger) { query, _ -> query }
            .flatMapLatest { query ->
                if (query.isEmpty()) {
                    flowOf<SearchExecutionState>(SearchExecutionState.Idle)
                } else {
                    flow<SearchExecutionState> {
                        emit(SearchExecutionState.Loading(query))
                        val result = catalogRepository.searchAll(query)
                        result.fold(
                            onSuccess = { items ->
                                emit(SearchExecutionState.Success(query, items))
                            },
                            onFailure = { error ->
                                emit(
                                    SearchExecutionState.Error(
                                        query = query,
                                        message = error.localizedMessage ?: "Search failed. Please try again.",
                                    )
                                )
                            },
                        )
                    }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5_000L),
                initialValue = SearchExecutionState.Idle,
            )

    val uiState: StateFlow<SearchUiState> = combine(
        rawQuery,
        selectedFilter,
        executionState,
    ) { query, filter, exec ->
        when (exec) {
            SearchExecutionState.Idle -> SearchUiState(
                query = query,
                activeQuery = "",
                selectedFilter = filter,
                allResults = emptyList(),
                filteredResults = emptyList(),
                isLoading = false,
                hasSearched = false,
                errorMessage = null,
            )

            is SearchExecutionState.Loading -> SearchUiState(
                query = query,
                activeQuery = exec.query,
                selectedFilter = filter,
                allResults = emptyList(),
                filteredResults = emptyList(),
                isLoading = true,
                hasSearched = false,
                errorMessage = null,
            )

            is SearchExecutionState.Success -> {
                val filtered = exec.items.filter { filter.matches(it.mediaType) }
                SearchUiState(
                    query = query,
                    activeQuery = exec.query,
                    selectedFilter = filter,
                    allResults = exec.items,
                    filteredResults = filtered,
                    isLoading = false,
                    hasSearched = true,
                    errorMessage = null,
                )
            }

            is SearchExecutionState.Error -> SearchUiState(
                query = query,
                activeQuery = exec.query,
                selectedFilter = filter,
                allResults = emptyList(),
                filteredResults = emptyList(),
                isLoading = false,
                hasSearched = true,
                errorMessage = exec.message,
            )
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000L),
        initialValue = SearchUiState(),
    )

    fun onQueryChange(newQuery: String) {
        rawQuery.value = newQuery
    }

    fun clearQuery() {
        rawQuery.value = ""
    }

    fun selectFilter(filter: SearchFilter) {
        selectedFilter.value = filter
    }

    fun retry() {
        if (rawQuery.value.trim().isNotEmpty()) {
            retryTrigger.update { it + 1 }
        }
    }
}
