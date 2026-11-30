package com.briq.cinema.ui.screens.search

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SearchOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.ui.components.BriqErrorState
import com.briq.cinema.ui.components.BriqFilterChip
import com.briq.cinema.ui.components.BriqLoadingState
import com.briq.cinema.ui.components.BriqPanel
import com.briq.cinema.ui.components.BriqPosterCard
import com.briq.cinema.ui.components.BriqSectionHeader
import com.briq.cinema.ui.components.BriqSegmentedTabs
import com.briq.cinema.ui.theme.BriqShapes
import com.briq.cinema.ui.theme.LocalBriqCinemaColors

private val QuickSearchSuggestions = listOf(
    "Dune",
    "Severance",
    "Frieren",
    "Interstellar",
    "Attack on Titan",
)

@Composable
fun SearchScreen(
    onOpenDetail: (MediaType, Int) -> Unit,
    contentPadding: PaddingValues = PaddingValues(),
    viewModel: SearchViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val widthSizeClass = currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass
    val isExpanded = widthSizeClass == WindowWidthSizeClass.EXPANDED
    val columns = when (widthSizeClass) {
        WindowWidthSizeClass.EXPANDED -> 5
        WindowWidthSizeClass.MEDIUM -> 4
        else -> 3
    }

    val layoutDirection = LocalLayoutDirection.current
    val startPad = contentPadding.calculateStartPadding(layoutDirection)
    val endPad = contentPadding.calculateEndPadding(layoutDirection)
    val topPad = contentPadding.calculateTopPadding()
    val bottomPad = contentPadding.calculateBottomPadding()

    val focusManager = LocalFocusManager.current

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = startPad, end = endPad, top = topPad, bottom = 14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            BriqSectionHeader(
                eyebrow = "UNIFIED DISCOVERY",
                title = "Search",
                isPageHeader = true,
            )

            if (isExpanded) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    BriqSearchInputBar(
                        query = uiState.query,
                        onQueryChange = viewModel::onQueryChange,
                        onClear = viewModel::clearQuery,
                        onSearchAction = { focusManager.clearFocus() },
                        modifier = Modifier.weight(1f),
                    )

                    BriqSegmentedTabs(
                        options = SearchFilter.entries.map { it.label },
                        selectedIndex = SearchFilter.entries.indexOf(uiState.selectedFilter).coerceAtLeast(0),
                        onSelect = { index ->
                            viewModel.selectFilter(SearchFilter.entries[index])
                        },
                        modifier = Modifier.width(360.dp),
                    )
                }
            } else {
                BriqSearchInputBar(
                    query = uiState.query,
                    onQueryChange = viewModel::onQueryChange,
                    onClear = viewModel::clearQuery,
                    onSearchAction = { focusManager.clearFocus() },
                    modifier = Modifier.fillMaxWidth(),
                )

                BriqSegmentedTabs(
                    options = SearchFilter.entries.map { it.label },
                    selectedIndex = SearchFilter.entries.indexOf(uiState.selectedFilter).coerceAtLeast(0),
                    onSelect = { index ->
                        viewModel.selectFilter(SearchFilter.entries[index])
                    },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }

        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(
                start = startPad,
                end = endPad,
                top = 4.dp,
                bottom = bottomPad,
            ),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
        ) {
            when {
                uiState.query.isBlank() && !uiState.isLoading -> {
                    item(key = "search_idle", span = { GridItemSpan(maxLineSpan) }) {
                        SearchIdlePrompt(
                            onSelectSuggestion = { suggestion ->
                                viewModel.onQueryChange(suggestion)
                                focusManager.clearFocus()
                            },
                        )
                    }
                }

                uiState.isLoading -> {
                    item(key = "search_loading", span = { GridItemSpan(maxLineSpan) }) {
                        BriqLoadingState(
                            modifier = Modifier.padding(vertical = 48.dp),
                        )
                    }
                }

                uiState.errorMessage != null -> {
                    item(key = "search_error", span = { GridItemSpan(maxLineSpan) }) {
                        BriqErrorState(
                            message = uiState.errorMessage.orEmpty(),
                            onRetry = viewModel::retry,
                            modifier = Modifier.padding(vertical = 32.dp),
                        )
                    }
                }

                uiState.hasSearched && uiState.filteredResults.isEmpty() -> {
                    item(key = "search_empty", span = { GridItemSpan(maxLineSpan) }) {
                        SearchNoResultsState(
                            query = uiState.activeQuery,
                            selectedFilter = uiState.selectedFilter,
                            totalUnfilteredCount = uiState.allResults.size,
                            onShowAll = { viewModel.selectFilter(SearchFilter.ALL) },
                        )
                    }
                }

                uiState.filteredResults.isNotEmpty() -> {
                    item(key = "search_count", span = { GridItemSpan(maxLineSpan) }) {
                        val count = uiState.filteredResults.size
                        val label = if (count == 1) "1 result" else "$count results"
                        Text(
                            text = "$label for \"${uiState.activeQuery}\"",
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }

                    items(
                        items = uiState.filteredResults,
                        key = { it.mediaKey },
                    ) { item ->
                        BriqPosterCard(
                            item = item,
                            onClick = {
                                focusManager.clearFocus()
                                onOpenDetail(item.mediaType, item.externalId)
                            },
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun BriqSearchInputBar(
    query: String,
    onQueryChange: (String) -> Unit,
    onClear: () -> Unit,
    onSearchAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var isFocused by remember { mutableStateOf(false) }
    val borderColor = if (isFocused) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.outline
    }

    Row(
        modifier = modifier
            .height(56.dp)
            .clip(BriqShapes.SearchBar)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, borderColor, BriqShapes.SearchBar)
            .padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.Search,
            contentDescription = "Search",
            tint = if (isFocused) {
                MaterialTheme.colorScheme.primary
            } else {
                MaterialTheme.colorScheme.onSurfaceVariant
            },
            modifier = Modifier.size(22.dp),
        )

        Box(
            modifier = Modifier.weight(1f),
            contentAlignment = Alignment.CenterStart,
        ) {
            if (query.isEmpty()) {
                Text(
                    text = "Search movies, shows, and anime…",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
            }
            BasicTextField(
                value = query,
                onValueChange = onQueryChange,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyMedium.copy(
                    color = MaterialTheme.colorScheme.onSurface,
                ),
                cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                keyboardActions = KeyboardActions(onSearch = { onSearchAction() }),
                modifier = Modifier
                    .fillMaxWidth()
                    .onFocusChanged { isFocused = it.isFocused },
            )
        }

        if (query.isNotEmpty()) {
            Box(
                modifier = Modifier
                    .size(30.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surface)
                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Clear search"
                    }
                    .clickable(onClick = onClear),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun SearchIdlePrompt(
    onSelectSuggestion: (String) -> Unit,
) {
    BriqPanel(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 8.dp),
    ) {
        Text(
            text = "QUICK SEARCH",
            style = MaterialTheme.typography.labelMedium.copy(
                fontSize = 10.sp,
                letterSpacing = 1.2.sp,
                fontWeight = FontWeight.SemiBold,
            ),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Text(
            text = "Jump straight into popular movies, series, and anime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            QuickSearchSuggestions.forEach { suggestion ->
                BriqFilterChip(
                    label = suggestion,
                    selected = false,
                    onClick = { onSelectSuggestion(suggestion) },
                )
            }
        }
    }
}

@Composable
private fun SearchNoResultsState(
    query: String,
    selectedFilter: SearchFilter,
    totalUnfilteredCount: Int,
    onShowAll: () -> Unit,
) {
    val cinema = LocalBriqCinemaColors.current
    val hasOtherTabMatches = selectedFilter != SearchFilter.ALL && totalUnfilteredCount > 0

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 32.dp),
        contentAlignment = Alignment.Center,
    ) {
        BriqPanel(modifier = Modifier.widthIn(max = 520.dp)) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.SearchOff,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(30.dp),
                )
                Text(
                    text = if (hasOtherTabMatches) {
                        "No ${selectedFilter.label.lowercase()} matched \"$query\""
                    } else {
                        "No results for \"$query\""
                    },
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
                Text(
                    text = if (hasOtherTabMatches) {
                        "Found $totalUnfilteredCount matching titles in other categories."
                    } else {
                        "Try a different title, franchise name, or English/Romaji spelling."
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )
                if (hasOtherTabMatches) {
                    Spacer(Modifier.height(4.dp))
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(cinema.activeDockPill)
                            .clickable(onClick = onShowAll)
                            .padding(horizontal = 18.dp, vertical = 10.dp),
                    ) {
                        Text(
                            text = "Show All ($totalUnfilteredCount)",
                            color = cinema.activeDockInk,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                        )
                    }
                }
            }
        }
    }
}
