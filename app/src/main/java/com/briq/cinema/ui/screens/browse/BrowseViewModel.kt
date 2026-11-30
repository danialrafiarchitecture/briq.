package com.briq.cinema.ui.screens.browse

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.repository.CatalogRepository
import com.briq.cinema.domain.model.CatalogSort
import com.briq.cinema.domain.model.GenreOption
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import javax.inject.Inject

data class BrowseUiState(
    val mediaType: MediaType = MediaType.MOVIE,
    val genres: List<GenreOption> = emptyList(),
    val selectedGenreId: String? = null,
    val selectedSort: CatalogSort = CatalogSort.TRENDING,
    val items: List<MediaItem> = emptyList(),
    val page: Int = 1,
    val canLoadMore: Boolean = true,
    val isLoading: Boolean = true,
    val isLoadingMore: Boolean = false,
    val errorMessage: String? = null,
    val loadMoreError: String? = null,
)

@HiltViewModel
class BrowseViewModel @Inject constructor(
    private val catalogRepository: CatalogRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(BrowseUiState())
    val uiState: StateFlow<BrowseUiState> = _uiState.asStateFlow()

    private var configuredMediaType: MediaType? = null
    private var lastAppliedInitialGenreId: String? = null
    private var genresJob: Job? = null
    private var loadJob: Job? = null
    private var loadMoreJob: Job? = null

    fun configure(mediaType: MediaType, initialGenreId: String? = null) {
        val cleanInitialGenre = initialGenreId?.trim()?.takeIf { it.isNotEmpty() }
        if (configuredMediaType != mediaType) {
            configuredMediaType = mediaType
            lastAppliedInitialGenreId = cleanInitialGenre
            _uiState.value = BrowseUiState(
                mediaType = mediaType,
                selectedGenreId = cleanInitialGenre,
                isLoading = true,
            )
            loadGenres(mediaType)
            loadFirstPage()
        } else if (cleanInitialGenre != null && cleanInitialGenre != lastAppliedInitialGenreId) {
            lastAppliedInitialGenreId = cleanInitialGenre
            selectGenre(cleanInitialGenre)
        }
    }

    fun selectGenre(genreId: String?) {
        val cleanGenre = genreId?.trim()?.takeIf { it.isNotEmpty() }
        val current = _uiState.value
        if (current.selectedGenreId == cleanGenre && current.errorMessage == null && current.items.isNotEmpty()) {
            return
        }
        _uiState.update { it.copy(selectedGenreId = cleanGenre) }
        loadFirstPage()
    }

    fun selectSort(sort: CatalogSort) {
        val current = _uiState.value
        if (current.selectedSort == sort && current.errorMessage == null && current.items.isNotEmpty()) {
            return
        }
        _uiState.update { it.copy(selectedSort = sort) }
        loadFirstPage()
    }

    fun retry() {
        val current = _uiState.value
        if (current.genres.isEmpty()) {
            loadGenres(current.mediaType)
        }
        loadFirstPage()
    }

    fun loadNextPage() {
        val current = _uiState.value
        if (current.isLoading || current.isLoadingMore || !current.canLoadMore || current.items.isEmpty()) {
            return
        }

        val targetMediaType = current.mediaType
        val targetGenreId = current.selectedGenreId
        val targetSort = current.selectedSort
        val nextPage = current.page + 1

        loadMoreJob?.cancel()
        _uiState.update { it.copy(isLoadingMore = true, loadMoreError = null) }

        loadMoreJob = viewModelScope.launch {
            val result = catalogRepository.getCatalog(
                mediaType = targetMediaType,
                genreId = targetGenreId,
                sort = targetSort,
                page = nextPage,
            )
            result.fold(
                onSuccess = { newItems ->
                    _uiState.update { state ->
                        if (
                            state.mediaType != targetMediaType ||
                            state.selectedGenreId != targetGenreId ||
                            state.selectedSort != targetSort
                        ) {
                            return@update state
                        }
                        val merged = (state.items + newItems).distinctBy { it.mediaKey }
                        val addedAny = merged.size > state.items.size
                        state.copy(
                            items = merged,
                            page = if (addedAny) nextPage else state.page,
                            canLoadMore = addedAny,
                            isLoadingMore = false,
                            loadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { state ->
                        state.copy(
                            isLoadingMore = false,
                            loadMoreError = error.localizedMessage ?: "Couldn't load more titles.",
                        )
                    }
                },
            )
        }
    }

    private fun loadGenres(mediaType: MediaType) {
        genresJob?.cancel()
        genresJob = viewModelScope.launch {
            val genres = runCatching { catalogRepository.getGenres(mediaType) }.getOrDefault(emptyList())
            _uiState.update { state ->
                if (state.mediaType == mediaType) {
                    state.copy(genres = genres)
                } else {
                    state
                }
            }
        }
    }

    private fun loadFirstPage() {
        loadJob?.cancel()
        loadMoreJob?.cancel()

        val snapshot = _uiState.value
        val targetMediaType = snapshot.mediaType
        val targetGenreId = snapshot.selectedGenreId
        val targetSort = snapshot.selectedSort

        _uiState.update {
            it.copy(
                isLoading = true,
                isLoadingMore = false,
                errorMessage = null,
                loadMoreError = null,
                page = 1,
                canLoadMore = true,
            )
        }

        loadJob = viewModelScope.launch {
            val result = catalogRepository.getCatalog(
                mediaType = targetMediaType,
                genreId = targetGenreId,
                sort = targetSort,
                page = 1,
            )
            result.fold(
                onSuccess = { items ->
                    val uniqueItems = items.distinctBy { it.mediaKey }
                    _uiState.update { state ->
                        if (
                            state.mediaType != targetMediaType ||
                            state.selectedGenreId != targetGenreId ||
                            state.selectedSort != targetSort
                        ) {
                            return@update state
                        }
                        state.copy(
                            items = uniqueItems,
                            page = 1,
                            canLoadMore = uniqueItems.isNotEmpty(),
                            isLoading = false,
                            isLoadingMore = false,
                            errorMessage = null,
                            loadMoreError = null,
                        )
                    }
                },
                onFailure = { error ->
                    _uiState.update { state ->
                        if (
                            state.mediaType != targetMediaType ||
                            state.selectedGenreId != targetGenreId ||
                            state.selectedSort != targetSort
                        ) {
                            return@update state
                        }
                        state.copy(
                            items = emptyList(),
                            isLoading = false,
                            isLoadingMore = false,
                            canLoadMore = false,
                            errorMessage = error.localizedMessage ?: "Unable to load catalog.",
                        )
                    }
                },
            )
        }
    }
}
