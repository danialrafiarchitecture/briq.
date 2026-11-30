package com.briq.cinema.ui.screens.browse

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.briq.cinema.domain.model.CatalogSort
import com.briq.cinema.domain.model.GenreOption
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.ui.components.BriqErrorState
import com.briq.cinema.ui.components.BriqFilterChip
import com.briq.cinema.ui.components.BriqLoadingState
import com.briq.cinema.ui.components.BriqPanel
import com.briq.cinema.ui.components.BriqPosterCard
import com.briq.cinema.ui.components.BriqSectionHeader
import com.briq.cinema.ui.components.BriqSegmentedTabs
import com.briq.cinema.ui.theme.LocalBriqCinemaColors

@Composable
fun BrowseScreen(
    mediaType: MediaType,
    onOpenDetail: (MediaType, Int) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    initialGenreId: String? = null,
    viewModel: BrowseViewModel = hiltViewModel(),
) {
    LaunchedEffect(mediaType, initialGenreId) {
        viewModel.configure(mediaType = mediaType, initialGenreId = initialGenreId)
    }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val widthSizeClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
    val isExpanded = widthSizeClass == WindowWidthSizeClass.EXPANDED
    val columns = when (widthSizeClass) {
        WindowWidthSizeClass.EXPANDED -> 5
        WindowWidthSizeClass.MEDIUM -> 4
        else -> 3
    }

    val gridState = rememberLazyGridState()

    // Reset scroll position when switching genre or sort order
    LaunchedEffect(uiState.selectedGenreId, uiState.selectedSort) {
        if (gridState.firstVisibleItemIndex > 0) {
            gridState.scrollToItem(0)
        }
    }

    // Trigger next page automatically when scrolling near the bottom of the grid
    val shouldLoadMore by remember(
        columns,
        uiState.items.size,
        uiState.canLoadMore,
        uiState.isLoading,
        uiState.isLoadingMore,
        uiState.loadMoreError,
    ) {
        derivedStateOf {
            val totalItems = gridState.layoutInfo.totalItemsCount
            val lastVisible = gridState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: -1
            uiState.items.isNotEmpty() &&
                uiState.canLoadMore &&
                !uiState.isLoading &&
                !uiState.isLoadingMore &&
                uiState.loadMoreError == null &&
                totalItems > 0 &&
                lastVisible >= totalItems - (columns * 2)
        }
    }

    LaunchedEffect(shouldLoadMore) {
        if (shouldLoadMore) {
            viewModel.loadNextPage()
        }
    }

    val (eyebrow, title) = when (mediaType) {
        MediaType.MOVIE -> "MOVIES CATALOG" to "Movies"
        MediaType.TV -> "TELEVISION CATALOG" to "Shows"
        MediaType.ANIME -> "ANILIST CATALOG" to "Anime"
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        state = gridState,
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = contentPadding,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        item(key = "browse_header", span = { GridItemSpan(maxLineSpan) }) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                if (isExpanded) {
                    BriqSectionHeader(
                        eyebrow = eyebrow,
                        title = title,
                        isPageHeader = true,
                        trailing = {
                            BriqSegmentedTabs(
                                options = CatalogSort.entries.map { it.label },
                                selectedIndex = CatalogSort.entries.indexOf(uiState.selectedSort).coerceAtLeast(0),
                                onSelect = { index -> viewModel.selectSort(CatalogSort.entries[index]) },
                                modifier = Modifier.width(368.dp),
                            )
                        },
                    )

                    GenreFilterRow(
                        genres = uiState.genres,
                        selectedGenreId = uiState.selectedGenreId,
                        onSelectGenre = viewModel::selectGenre,
                    )
                } else {
                    BriqSectionHeader(
                        eyebrow = eyebrow,
                        title = title,
                        isPageHeader = true,
                    )

                    CompactBrowseFilterStrip(
                        selectedSort = uiState.selectedSort,
                        genres = uiState.genres,
                        selectedGenreId = uiState.selectedGenreId,
                        onSelectSort = viewModel::selectSort,
                        onSelectGenre = viewModel::selectGenre,
                    )
                }
            }
        }

        when {
            uiState.isLoading && uiState.items.isEmpty() -> {
                item(key = "browse_loading", span = { GridItemSpan(maxLineSpan) }) {
                    BriqLoadingState(
                        modifier = Modifier.padding(vertical = 56.dp),
                    )
                }
            }

            uiState.errorMessage != null && uiState.items.isEmpty() -> {
                item(key = "browse_error", span = { GridItemSpan(maxLineSpan) }) {
                    BriqErrorState(
                        message = uiState.errorMessage.orEmpty(),
                        onRetry = viewModel::retry,
                        modifier = Modifier.padding(vertical = 36.dp),
                    )
                }
            }

            uiState.items.isEmpty() -> {
                item(key = "browse_empty", span = { GridItemSpan(maxLineSpan) }) {
                    BrowseEmptyState(
                        hasActiveGenre = uiState.selectedGenreId != null,
                        onResetOrRetry = {
                            if (uiState.selectedGenreId != null) {
                                viewModel.selectGenre(null)
                            } else {
                                viewModel.retry()
                            }
                        },
                    )
                }
            }

            else -> {
                items(
                    items = uiState.items,
                    key = { it.mediaKey },
                ) { item ->
                    BriqPosterCard(
                        item = item,
                        onClick = { onOpenDetail(item.mediaType, item.externalId) },
                    )
                }

                item(key = "browse_footer", span = { GridItemSpan(maxLineSpan) }) {
                    PaginationFooter(
                        isLoadingMore = uiState.isLoadingMore,
                        canLoadMore = uiState.canLoadMore,
                        errorMessage = uiState.loadMoreError,
                        onLoadMore = viewModel::loadNextPage,
                    )
                }
            }
        }
    }
}

@Composable
private fun GenreFilterRow(
    genres: List<GenreOption>,
    selectedGenreId: String?,
    onSelectGenre: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        item(key = "genre_all") {
            BriqFilterChip(
                label = "All",
                selected = selectedGenreId == null,
                onClick = { onSelectGenre(null) },
            )
        }
        items(
            items = genres,
            key = { it.id },
        ) { genre ->
            BriqFilterChip(
                label = genre.name,
                selected = selectedGenreId == genre.id,
                onClick = { onSelectGenre(genre.id) },
            )
        }
    }
}

@Composable
private fun CompactBrowseFilterStrip(
    selectedSort: CatalogSort,
    genres: List<GenreOption>,
    selectedGenreId: String?,
    onSelectSort: (CatalogSort) -> Unit,
    onSelectGenre: (String?) -> Unit,
) {
    LazyRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        items(
            items = CatalogSort.entries,
            key = { "sort_${it.name}" },
        ) { sort ->
            val isSelected = sort == selectedSort
            val bgColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
            }
            val contentColor = if (isSelected) {
                MaterialTheme.colorScheme.onPrimaryContainer
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            }
            val borderColor = if (isSelected) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.outline
            }

            Box(
                modifier = Modifier
                    .height(40.dp)
                    .clip(CircleShape)
                    .background(bgColor)
                    .border(1.dp, borderColor, CircleShape)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                    }
                    .clickable { onSelectSort(sort) }
                    .padding(horizontal = 14.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = sort.label,
                    color = contentColor,
                    fontSize = 12.sp,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }

        item(key = "filter_divider") {
            Box(
                modifier = Modifier
                    .padding(horizontal = 2.dp)
                    .width(1.dp)
                    .height(22.dp)
                    .background(MaterialTheme.colorScheme.outline),
            )
        }

        item(key = "genre_all") {
            BriqFilterChip(
                label = "All",
                selected = selectedGenreId == null,
                onClick = { onSelectGenre(null) },
            )
        }

        items(
            items = genres,
            key = { "genre_${it.id}" },
        ) { genre ->
            BriqFilterChip(
                label = genre.name,
                selected = selectedGenreId == genre.id,
                onClick = { onSelectGenre(genre.id) },
            )
        }
    }
}

@Composable
private fun BrowseEmptyState(
    hasActiveGenre: Boolean,
    onResetOrRetry: () -> Unit,
) {
    val cinema = LocalBriqCinemaColors.current
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 36.dp),
        contentAlignment = Alignment.Center,
    ) {
        BriqPanel(modifier = Modifier.widthIn(max = 440.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text(
                    text = "No titles found",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (hasActiveGenre) {
                        "Try switching genres or clearing the current filter."
                    } else {
                        "Nothing is available for this selection right now."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                Spacer(Modifier.height(2.dp))
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cinema.activeDockPill)
                        .clickable(onClick = onResetOrRetry)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = if (hasActiveGenre) "Show All Genres" else "Retry",
                        color = cinema.activeDockInk,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

@Composable
private fun PaginationFooter(
    isLoadingMore: Boolean,
    canLoadMore: Boolean,
    errorMessage: String?,
    onLoadMore: () -> Unit,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 12.dp),
        contentAlignment = Alignment.Center,
    ) {
        when {
            isLoadingMore -> {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.padding(vertical = 8.dp),
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        color = MaterialTheme.colorScheme.primary,
                        trackColor = MaterialTheme.colorScheme.outline,
                        strokeWidth = 2.5.dp,
                    )
                    Text(
                        text = "Loading more…",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            errorMessage != null -> {
                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(onClick = onLoadMore)
                        .padding(horizontal = 16.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Couldn't load more · Retry",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }

            canLoadMore -> {
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.surface)
                        .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                        .clickable(onClick = onLoadMore)
                        .padding(horizontal = 18.dp, vertical = 10.dp),
                ) {
                    Text(
                        text = "Load More",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}
