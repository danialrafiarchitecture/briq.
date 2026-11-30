package com.briq.cinema.ui.screens.library

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmarks
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.data.local.WatchlistEntity
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.model.PlaybackLaunchRequest
import com.briq.cinema.ui.components.BriqContinueWatchingCard
import com.briq.cinema.ui.components.BriqFilterChip
import com.briq.cinema.ui.components.BriqPanel
import com.briq.cinema.ui.components.BriqPosterCard
import com.briq.cinema.ui.components.BriqSectionHeader
import com.briq.cinema.ui.components.BriqSegmentedTabs

@Composable
fun LibraryScreen(
    contentPadding: PaddingValues,
    onOpenDetail: (MediaType, Int) -> Unit,
    onResumeItem: (PlaybackLaunchRequest) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: LibraryViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    LibraryContent(
        uiState = uiState,
        contentPadding = contentPadding,
        onSelectTab = viewModel::selectTab,
        onSelectWatchlistFilter = viewModel::selectWatchlistFilter,
        onRemoveFromHistory = viewModel::removeFromContinueWatching,
        onOpenDetail = onOpenDetail,
        onResumeItem = onResumeItem,
        modifier = modifier,
    )
}

@Composable
fun LibraryContent(
    uiState: LibraryUiState,
    contentPadding: PaddingValues,
    onSelectTab: (LibraryTab) -> Unit,
    onSelectWatchlistFilter: (WatchlistFilter) -> Unit,
    onRemoveFromHistory: (String) -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
    onResumeItem: (PlaybackLaunchRequest) -> Unit,
    modifier: Modifier = Modifier,
) {
    val widthClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
    val isExpanded = widthClass == WindowWidthSizeClass.EXPANDED
    val continueColumns = when (widthClass) {
        WindowWidthSizeClass.EXPANDED -> 3
        WindowWidthSizeClass.MEDIUM -> 2
        else -> 1
    }
    val watchlistColumns = when (widthClass) {
        WindowWidthSizeClass.EXPANDED -> 5
        WindowWidthSizeClass.MEDIUM -> 4
        else -> 3
    }

    val columns = when (uiState.selectedTab) {
        LibraryTab.CONTINUE_WATCHING -> continueColumns
        LibraryTab.WATCHLIST -> watchlistColumns
    }

    val activeCount = when (uiState.selectedTab) {
        LibraryTab.CONTINUE_WATCHING -> uiState.continueWatching.size
        LibraryTab.WATCHLIST -> uiState.filteredWatchlist.size
    }

    LazyVerticalGrid(
        columns = GridCells.Fixed(columns),
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item(
            key = "library_header",
            span = { GridItemSpan(maxLineSpan) },
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
                if (isExpanded) {
                    BriqSectionHeader(
                        eyebrow = "PERSONAL",
                        title = "Library",
                        isPageHeader = true,
                        trailing = {
                            BriqSegmentedTabs(
                                options = LibraryTab.entries.map { it.label },
                                selectedIndex = LibraryTab.entries.indexOf(uiState.selectedTab).coerceAtLeast(0),
                                onSelect = { idx -> onSelectTab(LibraryTab.entries[idx]) },
                                modifier = Modifier.width(340.dp),
                            )
                        },
                    )
                } else {
                    BriqSectionHeader(
                        eyebrow = "PERSONAL",
                        title = "Library",
                        isPageHeader = true,
                        trailing = if (activeCount > 0) {
                            {
                                Text(
                                    text = if (activeCount == 1) "1 title" else "$activeCount titles",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontFeatureSettings = "tnum",
                                    ),
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        } else {
                            null
                        },
                    )
                    BriqSegmentedTabs(
                        options = LibraryTab.entries.map { it.label },
                        selectedIndex = LibraryTab.entries.indexOf(uiState.selectedTab).coerceAtLeast(0),
                        onSelect = { idx -> onSelectTab(LibraryTab.entries[idx]) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }

        when (uiState.selectedTab) {
            LibraryTab.CONTINUE_WATCHING -> {
                if (uiState.continueWatching.isEmpty()) {
                    item(
                        key = "continue_empty",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        LibraryEmptyPanel(
                            icon = Icons.Rounded.History,
                            title = "Nothing in progress",
                            description = "Titles you start watching appear here.",
                        )
                    }
                } else {
                    items(
                        items = uiState.continueWatching,
                        key = { "cw_${it.mediaKey}" },
                    ) { entry ->
                        BriqContinueWatchingCard(
                            entry = entry,
                            onClick = {
                                onResumeItem(
                                    PlaybackLaunchRequest(
                                        mediaType = MediaType.fromString(entry.mediaType),
                                        externalId = entry.externalId,
                                        title = entry.title,
                                        posterUrl = entry.posterUrl,
                                        backdropUrl = entry.backdropUrl,
                                        season = entry.season,
                                        episode = entry.episode,
                                        resumeSec = entry.currentTimeSec,
                                    ),
                                )
                            },
                            onRemove = { onRemoveFromHistory(entry.mediaKey) },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }

            LibraryTab.WATCHLIST -> {
                item(
                    key = "watchlist_filters",
                    span = { GridItemSpan(maxLineSpan) },
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                    ) {
                        LazyRow(
                            modifier = Modifier.weight(1f),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            items(
                                items = WatchlistFilter.entries,
                                key = { it.name },
                            ) { filter ->
                                BriqFilterChip(
                                    label = filter.label,
                                    selected = uiState.watchlistFilter == filter,
                                    onClick = { onSelectWatchlistFilter(filter) },
                                )
                            }
                        }

                        if (isExpanded && activeCount > 0) {
                            Text(
                                text = if (activeCount == 1) "1 title" else "$activeCount titles",
                                style = MaterialTheme.typography.labelLarge.copy(
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                if (uiState.filteredWatchlist.isEmpty()) {
                    item(
                        key = "watchlist_empty",
                        span = { GridItemSpan(maxLineSpan) },
                    ) {
                        val isFiltered = uiState.watchlist.isNotEmpty() && uiState.watchlistFilter != WatchlistFilter.ALL
                        LibraryEmptyPanel(
                            icon = Icons.Rounded.Bookmarks,
                            title = if (isFiltered) {
                                "No ${uiState.watchlistFilter.label.lowercase()} saved"
                            } else {
                                "Your watchlist is empty"
                            },
                            description = if (isFiltered) {
                                "Switch filters or bookmark titles from a detail page."
                            } else {
                                "Save movies, series, or anime from any title page."
                            },
                        )
                    }
                } else {
                    items(
                        items = uiState.filteredWatchlist,
                        key = { "wl_${it.mediaKey}" },
                    ) { entity ->
                        BriqPosterCard(
                            item = entity.toMediaItem(),
                            onClick = {
                                onOpenDetail(
                                    MediaType.fromString(entity.mediaType),
                                    entity.externalId,
                                )
                            },
                            modifier = Modifier.fillMaxWidth(),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryEmptyPanel(
    icon: ImageVector,
    title: String,
    description: String,
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        BriqPanel(
            modifier = Modifier.widthIn(max = 520.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}

private fun WatchlistEntity.toMediaItem(): MediaItem = MediaItem(
    mediaKey = mediaKey,
    mediaType = MediaType.fromString(mediaType),
    externalId = externalId,
    title = title,
    posterUrl = posterUrl,
    rating = rating,
    releaseYear = releaseYear,
)
