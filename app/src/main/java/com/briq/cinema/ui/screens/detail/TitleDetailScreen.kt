package com.briq.cinema.ui.screens.detail

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.ExperimentalMaterial3AdaptiveApi
import androidx.compose.material3.adaptive.layout.AnimatedPane
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffold
import androidx.compose.material3.adaptive.layout.ListDetailPaneScaffoldRole
import androidx.compose.material3.adaptive.layout.PaneAdaptedValue
import androidx.compose.material3.adaptive.navigation.rememberListDetailPaneScaffoldNavigator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.domain.model.CastMember
import com.briq.cinema.domain.model.EpisodeItem
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.domain.model.SeasonSummary
import com.briq.cinema.domain.model.TitleDetail
import com.briq.cinema.player.model.PlaybackLaunchRequest
import com.briq.cinema.ui.components.BriqBadge
import com.briq.cinema.ui.components.BriqBadgeTone
import com.briq.cinema.ui.components.BriqCircleIconButton
import com.briq.cinema.ui.components.BriqErrorState
import com.briq.cinema.ui.components.BriqFilterChip
import com.briq.cinema.ui.components.BriqLoadingState
import com.briq.cinema.ui.components.BriqPanel
import com.briq.cinema.ui.components.BriqPosterCard
import com.briq.cinema.ui.components.briqArtworkOutlineColor
import com.briq.cinema.ui.components.briqPressScale
import com.briq.cinema.ui.theme.BriqDetailHeadingStyle
import com.briq.cinema.ui.theme.BriqEyebrowStyle
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqShapes
import com.briq.cinema.ui.theme.LocalBriqCinemaColors
import java.util.Locale

@OptIn(ExperimentalMaterial3AdaptiveApi::class)
@Composable
fun TitleDetailScreen(
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onOpenRelated: (MediaType, Int) -> Unit,
    onPlay: (PlaybackLaunchRequest) -> Unit,
    viewModel: TitleDetailViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val layoutDirection = LocalLayoutDirection.current
    val startPad = contentPadding.calculateStartPadding(layoutDirection)
    val endPad = contentPadding.calculateEndPadding(layoutDirection)
    val topPad = contentPadding.calculateTopPadding()
    val bottomPad = contentPadding.calculateBottomPadding()

    when {
        uiState.isLoading && uiState.detail == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                BriqCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                BriqLoadingState(modifier = Modifier.align(Alignment.Center))
            }
        }

        uiState.errorMessage != null && uiState.detail == null -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(contentPadding),
            ) {
                BriqCircleIconButton(
                    icon = Icons.AutoMirrored.Rounded.ArrowBack,
                    contentDescription = "Back",
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.TopStart),
                )
                BriqErrorState(
                    message = uiState.errorMessage.orEmpty(),
                    onRetry = viewModel::retry,
                    modifier = Modifier.align(Alignment.Center),
                )
            }
        }

        uiState.detail != null -> {
            val detail = uiState.detail!!
            val navigator = rememberListDetailPaneScaffoldNavigator<Unit>()
            val isDualPane =
                navigator.scaffoldValue[ListDetailPaneScaffoldRole.List] == PaneAdaptedValue.Expanded &&
                    navigator.scaffoldValue[ListDetailPaneScaffoldRole.Detail] == PaneAdaptedValue.Expanded

            val primaryVerticalPadding = PaddingValues(top = topPad, bottom = bottomPad)
            val secondaryVerticalPadding = PaddingValues(top = topPad, bottom = bottomPad)

            ListDetailPaneScaffold(
                directive = navigator.scaffoldDirective,
                value = navigator.scaffoldValue,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(start = startPad, end = endPad),
                listPane = {
                    AnimatedPane {
                        DetailPrimaryPane(
                            detail = detail,
                            uiState = uiState,
                            isDualPane = isDualPane,
                            verticalPadding = primaryVerticalPadding,
                            onBack = onBack,
                            onToggleWatchlist = viewModel::toggleWatchlist,
                            onSelectSeason = viewModel::selectSeason,
                            onRetrySeason = viewModel::retrySelectedSeason,
                            onOpenRelated = onOpenRelated,
                            onPlay = onPlay,
                        )
                    }
                },
                detailPane = {
                    AnimatedPane {
                        DetailSecondaryPane(
                            detail = detail,
                            uiState = uiState,
                            verticalPadding = secondaryVerticalPadding,
                            onSelectSeason = viewModel::selectSeason,
                            onRetrySeason = viewModel::retrySelectedSeason,
                            onOpenRelated = onOpenRelated,
                            onPlay = onPlay,
                        )
                    }
                },
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DetailPrimaryPane(
    detail: TitleDetail,
    uiState: TitleDetailUiState,
    isDualPane: Boolean,
    verticalPadding: PaddingValues,
    onBack: () -> Unit,
    onToggleWatchlist: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onRetrySeason: () -> Unit,
    onOpenRelated: (MediaType, Int) -> Unit,
    onPlay: (PlaybackLaunchRequest) -> Unit,
) {
    val item = detail.item
    val cinema = LocalBriqCinemaColors.current
    val history = uiState.watchHistory
    val isEpisodic = item.mediaType == MediaType.TV || item.mediaType == MediaType.ANIME

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(end = if (isDualPane) 14.dp else 0.dp),
        contentPadding = verticalPadding,
        verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        // 1. Rounded 28.dp Hero Backdrop/Poster with Back button & quality badges
        item(key = "hero") {
            DetailHeroBanner(
                detail = detail,
                onBack = onBack,
            )
        }

        // 2. Title & optional tagline
        item(key = "heading") {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text(
                    text = item.title,
                    style = BriqDetailHeadingStyle,
                    color = MaterialTheme.colorScheme.onBackground,
                )
                if (detail.tagline.isNotBlank()) {
                    Text(
                        text = detail.tagline,
                        style = MaterialTheme.typography.bodyMedium.copy(fontStyle = FontStyle.Italic),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 3. Clean typographic metadata row + optional 4K mint pill + max 3 genre chips
        item(key = "meta_pills") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val metaText = buildList {
                    if (item.releaseYear.isNotBlank()) add(item.releaseYear)
                    formatRuntimeOrCount(detail)?.let { add(it) }
                    if (item.rating > 0.0) add("★ ${String.format(Locale.US, "%.1f", item.rating)}")
                }.joinToString("  ·  ")

                if (metaText.isNotEmpty() || item.is4k) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                    ) {
                        if (metaText.isNotEmpty()) {
                            Text(
                                text = metaText,
                                style = MaterialTheme.typography.bodyMedium.copy(
                                    fontWeight = FontWeight.Medium,
                                    fontFeatureSettings = "tnum",
                                ),
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false),
                            )
                        }
                        if (item.is4k) {
                            BriqBadge(text = "4K", tone = BriqBadgeTone.QUALITY)
                        }
                    }
                }

                if (detail.genres.isNotEmpty()) {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        detail.genres.take(3).forEach { genre ->
                            Box(
                                modifier = Modifier
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.surfaceVariant)
                                    .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 5.dp),
                            ) {
                                Text(
                                    text = genre,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    fontSize = 12.sp,
                                    lineHeight = 16.sp,
                                    fontWeight = FontWeight.Medium,
                                    maxLines = 1,
                                )
                            }
                        }
                    }
                }
            }
        }

        // 4. Primary Play / Resume CTA + Watchlist Toggle Pill
        item(key = "actions") {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                val playLabel = buildPrimaryPlayLabel(
                    mediaType = item.mediaType,
                    history = history,
                    firstSeasonNumber = detail.seasons.firstOrNull()?.seasonNumber ?: 1,
                )

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    val playInteraction = remember { MutableInteractionSource() }
                    val watchlistInteraction = remember { MutableInteractionSource() }

                    // Primary Play / Resume CTA (HeroGradient)
                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .briqPressScale(playInteraction)
                            .clip(CircleShape)
                            .background(cinema.heroGradient)
                            .semantics {
                                role = Role.Button
                                contentDescription = playLabel
                            }
                            .clickable(
                                interactionSource = playInteraction,
                                indication = LocalIndication.current,
                            ) {
                                val firstSeason = detail.seasons.firstOrNull()?.seasonNumber ?: 1
                                val targetSeason = when (item.mediaType) {
                                    MediaType.TV -> history?.season ?: firstSeason
                                    MediaType.MOVIE, MediaType.ANIME -> null
                                }
                                val targetEpisode = when (item.mediaType) {
                                    MediaType.TV, MediaType.ANIME -> history?.episode ?: 1
                                    MediaType.MOVIE -> null
                                }
                                onPlay(
                                    buildPlaybackLaunchRequest(
                                        item = item,
                                        season = targetSeason,
                                        episode = targetEpisode,
                                        resumeSec = history?.currentTimeSec ?: 0L,
                                    ),
                                )
                            }
                            .padding(horizontal = 22.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = null,
                            tint = Color.Black,
                            modifier = Modifier.size(22.dp),
                        )
                        Text(
                            text = playLabel,
                            color = Color.Black,
                            fontSize = 14.sp,
                            fontWeight = FontWeight.SemiBold,
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            maxLines = 1,
                        )
                    }

                    // Watchlist Toggle Pill Button
                    val inWatchlist = uiState.isInWatchlist
                    val watchlistBg = if (inWatchlist) cinema.activeDockPill else MaterialTheme.colorScheme.surface
                    val watchlistFg = if (inWatchlist) cinema.activeDockInk else MaterialTheme.colorScheme.onSurface
                    val watchlistBorder = if (inWatchlist) cinema.activeDockPill else MaterialTheme.colorScheme.outline
                    val watchlistLabel = if (inWatchlist) "In Watchlist" else "Add to Watchlist"

                    Row(
                        modifier = Modifier
                            .height(48.dp)
                            .briqPressScale(watchlistInteraction)
                            .clip(CircleShape)
                            .background(watchlistBg)
                            .border(1.dp, watchlistBorder, CircleShape)
                            .semantics {
                                role = Role.Button
                                contentDescription = watchlistLabel
                            }
                            .clickable(
                                interactionSource = watchlistInteraction,
                                indication = LocalIndication.current,
                                onClick = onToggleWatchlist,
                            )
                            .padding(horizontal = 18.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        Icon(
                            imageVector = if (inWatchlist) Icons.Rounded.Check else Icons.Rounded.Add,
                            contentDescription = null,
                            tint = watchlistFg,
                            modifier = Modifier.size(18.dp),
                        )
                        Text(
                            text = watchlistLabel,
                            color = watchlistFg,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                        )
                    }
                }

                // Subtle watch progress bar if resume state exists
                if (history != null && history.durationSec > 0L && history.currentTimeSec > 0L) {
                    val progress = (history.currentTimeSec.toFloat() / history.durationSec.toFloat())
                        .coerceIn(0.03f, 1f)
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(4.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.surfaceVariant),
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(progress)
                                    .fillMaxHeight()
                                    .clip(CircleShape)
                                    .background(BriqGold),
                            )
                        }
                        Text(
                            text = formatProgressStatus(history),
                            style = MaterialTheme.typography.labelLarge.copy(
                                fontFeatureSettings = "tnum",
                            ),
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        // 5. Synopsis
        if (item.overview.isNotBlank()) {
            item(key = "synopsis") {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "SYNOPSIS",
                        style = BriqEyebrowStyle,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Text(
                        text = item.overview,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        // 6. Cast Row
        if (detail.cast.isNotEmpty()) {
            item(key = "cast") {
                CastSection(cast = detail.cast)
            }
        }

        // 7. Compact / Single-Pane Fallback: show Episodes or Related Titles inline below Cast
        if (!isDualPane) {
            if (isEpisodic) {
                item(key = "compact_episodes_header") {
                    Spacer(Modifier.height(4.dp))
                    SeasonSelectorHeader(
                        seasons = detail.seasons,
                        selectedSeason = uiState.selectedSeason,
                        episodeCount = uiState.episodes.size,
                        onSelectSeason = onSelectSeason,
                    )
                }
                when {
                    uiState.isLoadingEpisodes -> {
                        item(key = "compact_episodes_loading") {
                            BriqLoadingState()
                        }
                    }

                    uiState.episodesError != null -> {
                        item(key = "compact_episodes_error") {
                            BriqErrorState(
                                message = uiState.episodesError,
                                onRetry = onRetrySeason,
                            )
                        }
                    }

                    uiState.episodes.isEmpty() -> {
                        item(key = "compact_episodes_empty") {
                            BriqPanel {
                                Text(
                                    text = "No episodes listed for this season yet.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }

                    else -> {
                        items(
                            items = uiState.episodes,
                            key = { "compact_ep_${it.seasonNumber}_${it.episodeNumber}" },
                        ) { episode ->
                            val isResumed = isMatchingHistoryEpisode(item.mediaType, history, episode)
                            val resumeProgress = if (isResumed && history != null) {
                                computeEpisodeProgress(history, episode)
                            } else {
                                null
                            }
                            EpisodeTile(
                                episode = episode,
                                fallbackBackdrop = item.backdropUrl.ifBlank { item.posterUrl },
                                isResumed = isResumed,
                                resumeProgress = resumeProgress,
                                onClick = {
                                    onPlay(
                                        buildPlaybackLaunchRequest(
                                            item = item,
                                            season = if (item.mediaType == MediaType.TV) episode.seasonNumber else null,
                                            episode = episode.episodeNumber,
                                            resumeSec = if (isResumed) history?.currentTimeSec ?: 0L else 0L,
                                        ),
                                    )
                                },
                            )
                        }
                    }
                }
            } else {
                item(key = "compact_related_header") {
                    Spacer(Modifier.height(4.dp))
                    RelatedTitlesHeader(count = detail.related.size)
                }
                if (detail.related.isEmpty()) {
                    item(key = "compact_related_empty") {
                        BriqPanel {
                            Text(
                                text = "No related titles available right now.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else {
                    val rows = detail.related.chunked(3)
                    items(
                        items = rows,
                        key = { row -> "compact_rel_${row.first().mediaKey}" },
                    ) { rowItems ->
                        RelatedPosterRow(
                            items = rowItems,
                            columns = 3,
                            onOpenRelated = onOpenRelated,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailSecondaryPane(
    detail: TitleDetail,
    uiState: TitleDetailUiState,
    verticalPadding: PaddingValues,
    onSelectSeason: (Int) -> Unit,
    onRetrySeason: () -> Unit,
    onOpenRelated: (MediaType, Int) -> Unit,
    onPlay: (PlaybackLaunchRequest) -> Unit,
) {
    val item = detail.item
    val history = uiState.watchHistory
    val isEpisodic = item.mediaType == MediaType.TV || item.mediaType == MediaType.ANIME

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .padding(start = 14.dp),
        contentPadding = verticalPadding,
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        if (isEpisodic) {
            item(key = "season_header") {
                SeasonSelectorHeader(
                    seasons = detail.seasons,
                    selectedSeason = uiState.selectedSeason,
                    episodeCount = uiState.episodes.size,
                    onSelectSeason = onSelectSeason,
                )
            }

            when {
                uiState.isLoadingEpisodes -> {
                    item(key = "episodes_loading") {
                        BriqLoadingState(modifier = Modifier.padding(vertical = 24.dp))
                    }
                }

                uiState.episodesError != null -> {
                    item(key = "episodes_error") {
                        BriqErrorState(
                            message = uiState.episodesError,
                            onRetry = onRetrySeason,
                        )
                    }
                }

                uiState.episodes.isEmpty() -> {
                    item(key = "episodes_empty") {
                        BriqPanel {
                            Text(
                                text = "No episodes listed for this season yet.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }

                else -> {
                    items(
                        items = uiState.episodes,
                        key = { "ep_${it.seasonNumber}_${it.episodeNumber}" },
                    ) { episode ->
                        val isResumed = isMatchingHistoryEpisode(item.mediaType, history, episode)
                        val resumeProgress = if (isResumed && history != null) {
                            computeEpisodeProgress(history, episode)
                        } else {
                            null
                        }
                        EpisodeTile(
                            episode = episode,
                            fallbackBackdrop = item.backdropUrl.ifBlank { item.posterUrl },
                            isResumed = isResumed,
                            resumeProgress = resumeProgress,
                            onClick = {
                                onPlay(
                                    buildPlaybackLaunchRequest(
                                        item = item,
                                        season = if (item.mediaType == MediaType.TV) episode.seasonNumber else null,
                                        episode = episode.episodeNumber,
                                        resumeSec = if (isResumed) history?.currentTimeSec ?: 0L else 0L,
                                    ),
                                )
                            },
                        )
                    }
                }
            }

            if (detail.related.isNotEmpty()) {
                item(key = "episodic_related_spacer") {
                    Spacer(Modifier.height(10.dp))
                    RelatedTitlesHeader(count = detail.related.size)
                }
                item(key = "episodic_related_row") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                        items(
                            items = detail.related,
                            key = { it.mediaKey },
                        ) { related ->
                            BriqPosterCard(
                                item = related,
                                onClick = { onOpenRelated(related.mediaType, related.externalId) },
                                modifier = Modifier.width(132.dp),
                            )
                        }
                    }
                }
            }
        } else {
            item(key = "related_header") {
                RelatedTitlesHeader(count = detail.related.size)
            }

            if (detail.related.isEmpty()) {
                item(key = "related_empty") {
                    BriqPanel {
                        Text(
                            text = "No related titles available right now.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                val rows = detail.related.chunked(3)
                items(
                    items = rows,
                    key = { row -> "rel_${row.first().mediaKey}" },
                ) { rowItems ->
                    RelatedPosterRow(
                        items = rowItems,
                        columns = 3,
                        onOpenRelated = onOpenRelated,
                    )
                }
            }
        }
    }
}

@Composable
private fun DetailHeroBanner(
    detail: TitleDetail,
    onBack: () -> Unit,
) {
    val context = LocalContext.current
    val item = detail.item
    val heroImageUrl = item.backdropUrl.ifBlank { item.posterUrl }

    val artworkOutline = briqArtworkOutlineColor()

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(16f / 10f)
            .clip(BriqShapes.HeroCard)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, artworkOutline, BriqShapes.HeroCard),
    ) {
        if (heroImageUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(heroImageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.Movie,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(44.dp),
                )
            }
        }

        // Top & bottom cinema scrims
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.48f),
                        0.32f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.28f),
                        1f to Color.Black.copy(alpha = 0.72f),
                    ),
                ),
        )

        // Top-left back button
        BriqCircleIconButton(
            icon = Icons.AutoMirrored.Rounded.ArrowBack,
            contentDescription = "Back",
            onClick = onBack,
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(14.dp),
        )

        // Top-right type badge
        val typeLabel = when (item.mediaType) {
            MediaType.MOVIE -> "MOVIE"
            MediaType.TV -> "SERIES"
            MediaType.ANIME -> "ANIME"
        }
        BriqBadge(
            text = typeLabel,
            tone = BriqBadgeTone.CHARCOAL,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(14.dp),
        )
    }
}

@Composable
private fun CastSection(cast: List<CastMember>) {
    val context = LocalContext.current

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "CAST",
            style = BriqEyebrowStyle,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = cast,
                key = { "${it.id}_${it.name}" },
            ) { member ->
                val artworkOutline = briqArtworkOutlineColor()
                Column(
                    modifier = Modifier.width(84.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Box(
                        modifier = Modifier
                            .size(64.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.surfaceVariant)
                            .border(1.dp, artworkOutline, CircleShape),
                        contentAlignment = Alignment.Center,
                    ) {
                        if (member.profileUrl.isNotBlank()) {
                            AsyncImage(
                                model = ImageRequest.Builder(context)
                                    .data(member.profileUrl)
                                    .crossfade(true)
                                    .build(),
                                contentDescription = member.name,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize(),
                            )
                        } else {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(26.dp),
                            )
                        }
                    }

                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.Center,
                    )
                    if (member.character.isNotBlank()) {
                        Text(
                            text = member.character,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SeasonSelectorHeader(
    seasons: List<SeasonSummary>,
    selectedSeason: Int,
    episodeCount: Int,
    onSelectSeason: (Int) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.Bottom,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    text = "EPISODES",
                    style = BriqEyebrowStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                val activeName = seasons.firstOrNull { it.seasonNumber == selectedSeason }?.name ?: "Episodes"
                Text(
                    text = activeName,
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
            if (episodeCount > 0) {
                Text(
                    text = "$episodeCount ${if (episodeCount == 1) "Episode" else "Episodes"}",
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        if (seasons.size > 1) {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(
                    items = seasons,
                    key = { it.seasonNumber },
                ) { season ->
                    BriqFilterChip(
                        label = season.name,
                        selected = season.seasonNumber == selectedSeason,
                        onClick = { onSelectSeason(season.seasonNumber) },
                    )
                }
            }
        }
    }
}

@Composable
private fun EpisodeTile(
    episode: EpisodeItem,
    fallbackBackdrop: String,
    isResumed: Boolean,
    resumeProgress: Float?,
    onClick: () -> Unit,
) {
    val context = LocalContext.current
    val cinema = LocalBriqCinemaColors.current
    val artworkOutline = briqArtworkOutlineColor()
    val thumbUrl = episode.stillUrl.ifBlank { fallbackBackdrop }
    val borderColor = if (isResumed) BriqGold.copy(alpha = 0.7f) else MaterialTheme.colorScheme.outline
    val interactionSource = remember { MutableInteractionSource() }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .briqPressScale(interactionSource)
            .clip(RoundedCornerShape(20.dp))
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, borderColor, RoundedCornerShape(20.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(10.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // 16:9 Episode thumbnail (10.dp radius concentric with 20.dp outer + 10.dp padding)
        Box(
            modifier = Modifier
                .width(148.dp)
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, artworkOutline, RoundedCornerShape(10.dp)),
        ) {
            if (thumbUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(thumbUrl)
                        .crossfade(true)
                        .build(),
                    contentDescription = episode.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize(),
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.20f)),
            )

            // Play pill indicator optically centered on thumbnail
            Box(
                modifier = Modifier
                    .align(Alignment.Center)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(cinema.heroGradient),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play episode ${episode.episodeNumber}",
                    tint = Color.Black,
                    modifier = Modifier
                        .size(20.dp)
                        .offset(x = 1.dp),
                )
            }

            if (resumeProgress != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 6.dp)
                        .height(3.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.28f)),
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(resumeProgress)
                            .fillMaxHeight()
                            .clip(CircleShape)
                            .background(BriqGold),
                    )
                }
            } else {
                BriqBadge(
                    text = "E${episode.episodeNumber}",
                    tone = BriqBadgeTone.CHARCOAL,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(6.dp),
                )
            }
        }

        // Episode title, runtime, and overview
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = "${episode.episodeNumber}. ${episode.title}",
                style = MaterialTheme.typography.titleMedium.copy(
                    fontWeight = FontWeight.SemiBold,
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            val metaParts = buildList {
                episode.runtimeMinutes?.let { add("${it}m") }
                if (episode.airDate.isNotBlank()) add(episode.airDate)
                if (isResumed) add("Resume")
            }
            if (metaParts.isNotEmpty()) {
                Text(
                    text = metaParts.joinToString(" · "),
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = if (isResumed) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            if (episode.overview.isNotBlank()) {
                Text(
                    text = episode.overview,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
private fun RelatedTitlesHeader(count: Int) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
            Text(
                text = "MORE LIKE THIS",
                style = BriqEyebrowStyle,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Text(
                text = "Related Titles",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
            )
        }
        if (count > 0) {
            Text(
                text = if (count == 1) "1 Title" else "$count Titles",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun RelatedPosterRow(
    items: List<MediaItem>,
    columns: Int,
    onOpenRelated: (MediaType, Int) -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        for (col in 0 until columns) {
            val item = items.getOrNull(col)
            if (item != null) {
                BriqPosterCard(
                    item = item,
                    onClick = { onOpenRelated(item.mediaType, item.externalId) },
                    modifier = Modifier.weight(1f),
                )
            } else {
                Spacer(modifier = Modifier.weight(1f))
            }
        }
    }
}

private fun formatRuntimeOrCount(detail: TitleDetail): String? = when (detail.item.mediaType) {
    MediaType.MOVIE -> detail.runtimeMinutes?.let { mins ->
        val h = mins / 60
        val m = mins % 60
        when {
            h > 0 && m > 0 -> "${h}h ${m}m"
            h > 0 -> "${h}h"
            else -> "${m}m"
        }
    }

    MediaType.TV -> {
        val seasonCount = detail.seasons.size
        when {
            seasonCount > 1 -> "$seasonCount Seasons"
            detail.episodes.isNotEmpty() -> "${detail.episodes.size} Episodes"
            detail.runtimeMinutes != null -> "${detail.runtimeMinutes}m / ep"
            else -> null
        }
    }

    MediaType.ANIME -> {
        val count = detail.episodes.size
        when {
            count > 0 -> "$count Episodes"
            detail.runtimeMinutes != null -> "${detail.runtimeMinutes}m / ep"
            else -> null
        }
    }
}

private fun buildPrimaryPlayLabel(
    mediaType: MediaType,
    history: WatchHistoryEntity?,
    firstSeasonNumber: Int,
): String {
    val hasResume = history != null && (history.currentTimeSec > 0L || history.episode != null)
    if (!hasResume) {
        return when (mediaType) {
            MediaType.MOVIE -> "Play"
            MediaType.TV -> "Play S$firstSeasonNumber E1"
            MediaType.ANIME -> "Play Ep 1"
        }
    }

    val safeHistory = history!!
    return when (mediaType) {
        MediaType.MOVIE -> {
            val mins = (safeHistory.currentTimeSec / 60L).toInt()
            if (mins > 0) "Resume ${formatMinutesCompact(mins)}" else "Resume"
        }

        MediaType.TV -> {
            val s = safeHistory.season ?: firstSeasonNumber
            val e = safeHistory.episode ?: 1
            "Resume S$s E$e"
        }

        MediaType.ANIME -> {
            val e = safeHistory.episode ?: 1
            "Resume Ep $e"
        }
    }
}

private fun formatMinutesCompact(totalMinutes: Int): String {
    val hours = totalMinutes / 60
    val mins = totalMinutes % 60
    return when {
        hours > 0 && mins > 0 -> "${hours}h ${mins}m"
        hours > 0 -> "${hours}h"
        else -> "${mins}m"
    }
}

private fun formatProgressStatus(history: WatchHistoryEntity): String {
    val watchedMin = (history.currentTimeSec / 60L).toInt().coerceAtLeast(1)
    val remainingMin = ((history.durationSec - history.currentTimeSec).coerceAtLeast(0L) / 60L).toInt()
    return if (remainingMin > 0) {
        "${formatMinutesCompact(watchedMin)} watched · ${formatMinutesCompact(remainingMin)} left"
    } else {
        "${formatMinutesCompact(watchedMin)} watched"
    }
}

private fun isMatchingHistoryEpisode(
    mediaType: MediaType,
    history: WatchHistoryEntity?,
    episode: EpisodeItem,
): Boolean {
    if (history == null || history.episode == null || history.currentTimeSec <= 0L) return false
    return when (mediaType) {
        MediaType.TV -> history.season == episode.seasonNumber && history.episode == episode.episodeNumber
        MediaType.ANIME -> (history.season == null || history.season == episode.seasonNumber) &&
            history.episode == episode.episodeNumber
        MediaType.MOVIE -> false
    }
}

private fun computeEpisodeProgress(
    history: WatchHistoryEntity,
    episode: EpisodeItem,
): Float {
    val totalSec = when {
        history.durationSec > 0L -> history.durationSec
        episode.runtimeMinutes != null && episode.runtimeMinutes > 0 -> episode.runtimeMinutes * 60L
        else -> 0L
    }
    if (totalSec <= 0L) return 0.15f
    return (history.currentTimeSec.toFloat() / totalSec.toFloat()).coerceIn(0.04f, 1f)
}

private fun buildPlaybackLaunchRequest(
    item: MediaItem,
    season: Int?,
    episode: Int?,
    resumeSec: Long,
): PlaybackLaunchRequest = PlaybackLaunchRequest(
    mediaType = item.mediaType,
    externalId = item.externalId,
    title = item.title,
    posterUrl = item.posterUrl,
    backdropUrl = item.backdropUrl,
    season = season,
    episode = episode,
    resumeSec = resumeSec,
)
