package com.briq.cinema.ui.screens.home

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.VolumeOff
import androidx.compose.material.icons.automirrored.rounded.VolumeUp
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.domain.model.GenreOption
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.player.model.PlaybackLaunchRequest
import com.briq.cinema.ui.components.BriqContinueWatchingCard
import com.briq.cinema.ui.components.BriqErrorState
import com.briq.cinema.ui.components.BriqGenreTile
import com.briq.cinema.ui.components.BriqLoadingState
import com.briq.cinema.ui.components.BriqPosterCard
import com.briq.cinema.ui.components.BriqSectionHeader
import com.briq.cinema.ui.components.briqArtworkOutlineColor
import com.briq.cinema.ui.components.briqPressScale
import com.briq.cinema.ui.components.formatRating
import com.briq.cinema.ui.theme.BriqEase
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqMint
import com.briq.cinema.ui.theme.BriqShapes
import com.briq.cinema.ui.theme.BriqWordmarkStyle
import com.briq.cinema.ui.theme.InterFontFamily
import com.briq.cinema.ui.theme.LocalBriqCinemaColors
import com.briq.cinema.ui.theme.LocalBriqReduceMotion
import kotlinx.coroutines.delay

private val HeroInk = Color(0xFFF4F4EF)
private val HeroMutedInk = Color(0xFFD0D2CA)
private val HeroScrimDark = Color(0xFF111111)

@Composable
fun HomeScreen(
    contentPadding: PaddingValues,
    onOpenDetail: (MediaType, Int) -> Unit,
    onPlayItem: (PlaybackLaunchRequest) -> Unit,
    onSelectGenre: (GenreOption) -> Unit,
    modifier: Modifier = Modifier,
    viewModel: HomeViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    HomeContent(
        uiState = uiState,
        contentPadding = contentPadding,
        onOpenDetail = onOpenDetail,
        onPlayItem = onPlayItem,
        onSelectGenre = onSelectGenre,
        onRemoveContinueWatching = viewModel::removeFromContinueWatching,
        onRequestTrailer = viewModel::loadTrailerFor,
        onRetry = viewModel::refresh,
        modifier = modifier,
    )
}

@Composable
fun HomeContent(
    uiState: HomeUiState,
    contentPadding: PaddingValues,
    onOpenDetail: (MediaType, Int) -> Unit,
    onPlayItem: (PlaybackLaunchRequest) -> Unit,
    onSelectGenre: (GenreOption) -> Unit,
    onRemoveContinueWatching: (String) -> Unit,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
    onRequestTrailer: (MediaItem) -> Unit = {},
) {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val isExpanded = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED
    val posterWidth = if (isExpanded) 160.dp else 138.dp
    val continueCardWidth = if (isExpanded) 316.dp else 276.dp
    val heroHeight = if (isExpanded) 460.dp else 340.dp
    val continueWatchingByKey = remember(uiState.continueWatching) {
        uiState.continueWatching.associateBy { it.mediaKey }
    }

    val feed = uiState.feed
    if (uiState.isLoading && feed == null) {
        BriqLoadingState(
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
        return
    }

    if (uiState.errorMessage != null && feed == null && uiState.continueWatching.isEmpty()) {
        BriqErrorState(
            message = uiState.errorMessage,
            onRetry = onRetry,
            modifier = modifier
                .fillMaxSize()
                .padding(contentPadding),
        )
        return
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(28.dp),
    ) {
        if (feed != null && feed.heroItems.isNotEmpty()) {
            item(key = "hero_carousel") {
                HomeHeroCarousel(
                    items = feed.heroItems,
                    heroHeight = heroHeight,
                    isExpanded = isExpanded,
                    continueWatchingByKey = continueWatchingByKey,
                    trailerKeys = uiState.trailerKeys,
                    onRequestTrailer = onRequestTrailer,
                    onPlayItem = { item, history ->
                        val (defaultSeason, defaultEpisode) = defaultStartEpisode(item.mediaType)
                        val season = when (item.mediaType) {
                            MediaType.TV -> history?.season ?: defaultSeason
                            MediaType.MOVIE, MediaType.ANIME -> null
                        }
                        val episode = when (item.mediaType) {
                            MediaType.TV, MediaType.ANIME -> history?.episode ?: defaultEpisode
                            MediaType.MOVIE -> null
                        }
                        onPlayItem(
                            PlaybackLaunchRequest(
                                mediaType = item.mediaType,
                                externalId = item.externalId,
                                title = item.title,
                                posterUrl = item.posterUrl,
                                backdropUrl = item.backdropUrl,
                                season = season,
                                episode = episode,
                                resumeSec = history?.currentTimeSec ?: 0L,
                            ),
                        )
                    },
                    onOpenDetail = onOpenDetail,
                )
            }
        }

        if (uiState.continueWatching.isNotEmpty()) {
            item(key = "continue_watching_rail") {
                ContinueWatchingRail(
                    entries = uiState.continueWatching,
                    cardWidth = continueCardWidth,
                    onResume = { entry ->
                        onPlayItem(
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
                    onRemove = onRemoveContinueWatching,
                )
            }
        }

        if (feed == null && uiState.errorMessage != null) {
            item(key = "feed_error_banner") {
                BriqErrorState(
                    message = uiState.errorMessage,
                    onRetry = onRetry,
                )
            }
        }

        if (feed != null) {
            if (feed.topTen.isNotEmpty()) {
                item(key = "top_ten_rail") {
                    MediaPosterRail(
                        eyebrow = "TOP 10 ON BRIQ.",
                        title = "Top 10 Today",
                        items = feed.topTen,
                        posterWidth = posterWidth,
                        ranked = true,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }

            if (feed.trendingWeek.isNotEmpty()) {
                item(key = "trending_week_rail") {
                    MediaPosterRail(
                        eyebrow = "TRENDING THIS WEEK",
                        title = "Trending Now",
                        items = feed.trendingWeek,
                        posterWidth = posterWidth,
                        ranked = false,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }

            if (feed.recentlyAdded4k.isNotEmpty()) {
                item(key = "recently_added_4k_rail") {
                    MediaPosterRail(
                        eyebrow = "RECENTLY ADDED IN 4K",
                        title = "4K Cinema",
                        items = feed.recentlyAdded4k,
                        posterWidth = posterWidth,
                        ranked = false,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }

            if (feed.popularShows.isNotEmpty()) {
                item(key = "popular_shows_rail") {
                    MediaPosterRail(
                        eyebrow = "POPULAR TV SHOWS",
                        title = "Popular Series",
                        items = feed.popularShows,
                        posterWidth = posterWidth,
                        ranked = false,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }

            if (feed.trendingAnime.isNotEmpty()) {
                item(key = "trending_anime_rail") {
                    MediaPosterRail(
                        eyebrow = "TRENDING ANIME",
                        title = "Anime Highlights",
                        items = feed.trendingAnime,
                        posterWidth = posterWidth,
                        ranked = false,
                        onOpenDetail = onOpenDetail,
                    )
                }
            }

            if (feed.genres.isNotEmpty()) {
                item(key = "popular_genres_rail") {
                    GenreRail(
                        genres = feed.genres,
                        onSelectGenre = onSelectGenre,
                    )
                }
            }
        }
    }
}

@Composable
private fun HomeHeroCarousel(
    items: List<MediaItem>,
    heroHeight: Dp,
    isExpanded: Boolean,
    continueWatchingByKey: Map<String, WatchHistoryEntity>,
    trailerKeys: Map<String, List<String>>,
    onRequestTrailer: (MediaItem) -> Unit,
    onPlayItem: (MediaItem, WatchHistoryEntity?) -> Unit,
    onOpenDetail: (MediaType, Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val pagerState = rememberPagerState(pageCount = { items.size })
    val reduceMotion = LocalBriqReduceMotion.current
    val settledPage = pagerState.settledPage.coerceIn(0, items.lastIndex)
    val activeItem = items[settledPage]
    val activeMediaKey = activeItem.mediaKey
    val activeCandidateKeys = trailerKeys[activeMediaKey].orEmpty()

    var isTrailerPlaying by remember { mutableStateOf(false) }
    var isTrailerVideoVisible by remember { mutableStateOf(false) }
    var activeCandidateIndex by remember { mutableIntStateOf(0) }
    var isTrailerMuted by remember { mutableStateOf(true) }
    var isLifecycleResumed by remember { mutableStateOf(true) }
    var dismissedMediaKeys by remember { mutableStateOf(emptySet<String>()) }
    var failedInlineMediaKeys by remember { mutableStateOf(emptySet<String>()) }

    val isActiveDismissed = activeMediaKey in dismissedMediaKeys
    val allInlineCandidatesFailed = activeMediaKey in failedInlineMediaKeys

    LifecycleEventEffect(Lifecycle.Event.ON_PAUSE) {
        isLifecycleResumed = false
        isTrailerPlaying = false
        isTrailerVideoVisible = false
        activeCandidateIndex = 0
    }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        isLifecycleResumed = true
    }

    LaunchedEffect(settledPage, activeMediaKey) {
        isTrailerPlaying = false
        isTrailerVideoVisible = false
        activeCandidateIndex = 0
        onRequestTrailer(activeItem)
    }

    LaunchedEffect(pagerState.isScrollInProgress) {
        if (pagerState.isScrollInProgress) {
            isTrailerPlaying = false
            isTrailerVideoVisible = false
            activeCandidateIndex = 0
        }
    }

    LaunchedEffect(
        activeMediaKey,
        activeCandidateKeys,
        isActiveDismissed,
        allInlineCandidatesFailed,
        reduceMotion,
        pagerState.isScrollInProgress,
        isLifecycleResumed,
    ) {
        if (
            isLifecycleResumed &&
            !reduceMotion &&
            !pagerState.isScrollInProgress &&
            activeCandidateKeys.isNotEmpty() &&
            !isActiveDismissed &&
            !allInlineCandidatesFailed &&
            !isTrailerPlaying
        ) {
            delay(2_500L)
            activeCandidateIndex = 0
            isTrailerVideoVisible = false
            isTrailerPlaying = true
        }
    }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            HorizontalPager(
                state = pagerState,
                pageSpacing = 14.dp,
                modifier = Modifier.fillMaxWidth(),
            ) { page ->
                val item = items[page]
                val history = continueWatchingByKey[item.mediaType.mediaKey(item.externalId)]
                val isActiveSlide = page == settledPage
                val slideCandidateKeys = if (isActiveSlide) trailerKeys[item.mediaKey].orEmpty() else emptyList()
                val slideAllInlineFailed = isActiveSlide && (item.mediaKey in failedInlineMediaKeys)
                val slideTrailerKey = if (isActiveSlide && !slideAllInlineFailed) {
                    slideCandidateKeys.getOrNull(activeCandidateIndex)
                } else {
                    null
                }
                val slideTrailerPlaying = isActiveSlide &&
                    isLifecycleResumed &&
                    !pagerState.isScrollInProgress &&
                    isTrailerPlaying &&
                    !slideAllInlineFailed &&
                    !slideTrailerKey.isNullOrBlank()
                val slideTrailerVideoVisible = slideTrailerPlaying && isTrailerVideoVisible

                HeroSlideCard(
                    item = item,
                    history = history,
                    heroHeight = heroHeight,
                    isExpanded = isExpanded,
                    isActiveSlide = isActiveSlide && isLifecycleResumed,
                    hasTrailer = slideCandidateKeys.isNotEmpty(),
                    trailerKey = slideTrailerKey,
                    isTrailerPlaying = slideTrailerPlaying,
                    isTrailerVideoVisible = slideTrailerVideoVisible,
                    isTrailerMuted = isTrailerMuted,
                    onToggleTrailerMute = { isTrailerMuted = !isTrailerMuted },
                    onTrailerPlaybackStarted = {
                        if (isActiveSlide) {
                            isTrailerVideoVisible = true
                        }
                    },
                    onTrailerEmbedFailed = {
                        if (isActiveSlide) {
                            isTrailerVideoVisible = false
                            if (activeCandidateIndex + 1 < slideCandidateKeys.size) {
                                activeCandidateIndex += 1
                            } else {
                                isTrailerPlaying = false
                                failedInlineMediaKeys = failedInlineMediaKeys + item.mediaKey
                            }
                        }
                    },
                    onStartTrailer = {
                        if (slideAllInlineFailed) {
                            slideCandidateKeys.firstOrNull()?.let { fallbackKey ->
                                runCatching {
                                    context.startActivity(
                                        Intent(
                                            Intent.ACTION_VIEW,
                                            Uri.parse("https://www.youtube.com/watch?v=$fallbackKey"),
                                        ),
                                    )
                                }
                            }
                        } else {
                            dismissedMediaKeys = dismissedMediaKeys - item.mediaKey
                            activeCandidateIndex = 0
                            isTrailerVideoVisible = false
                            isTrailerPlaying = true
                        }
                    },
                    onDismissTrailer = {
                        isTrailerPlaying = false
                        isTrailerVideoVisible = false
                        activeCandidateIndex = 0
                        dismissedMediaKeys = dismissedMediaKeys + item.mediaKey
                    },
                    onPlay = { onPlayItem(item, history) },
                    onMoreInfo = { onOpenDetail(item.mediaType, item.externalId) },
                )
            }

            if (isExpanded && items.size > 1) {
                HeroPagerIndicators(
                    count = items.size,
                    currentPage = pagerState.currentPage,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(end = 24.dp, bottom = 28.dp),
                )
            }
        }

        if (!isExpanded && items.size > 1) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.Center,
            ) {
                HeroPagerIndicators(
                    count = items.size,
                    currentPage = pagerState.currentPage,
                )
            }
        }
    }
}

@Composable
private fun HeroPagerIndicators(
    count: Int,
    currentPage: Int,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = LocalBriqReduceMotion.current
    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        repeat(count) { index ->
            val isSelected = currentPage == index
            val width by animateDpAsState(
                targetValue = if (isSelected) 22.dp else 6.dp,
                animationSpec = tween(
                    durationMillis = if (reduceMotion) 0 else 220,
                    easing = BriqEase,
                ),
                label = "hero indicator width",
            )
            Box(
                modifier = Modifier
                    .padding(horizontal = 3.dp)
                    .height(6.dp)
                    .width(width)
                    .clip(CircleShape)
                    .background(
                        if (isSelected) BriqGold else Color.White.copy(alpha = 0.36f),
                    ),
            )
        }
    }
}

@Composable
private fun HeroSlideCard(
    item: MediaItem,
    history: WatchHistoryEntity?,
    heroHeight: Dp,
    isExpanded: Boolean,
    isActiveSlide: Boolean,
    hasTrailer: Boolean,
    trailerKey: String?,
    isTrailerPlaying: Boolean,
    isTrailerVideoVisible: Boolean,
    isTrailerMuted: Boolean,
    onToggleTrailerMute: () -> Unit,
    onTrailerPlaybackStarted: () -> Unit,
    onTrailerEmbedFailed: (Int) -> Unit,
    onStartTrailer: () -> Unit,
    onDismissTrailer: () -> Unit,
    onPlay: () -> Unit,
    onMoreInfo: () -> Unit,
) {
    val context = LocalContext.current
    val cinema = LocalBriqCinemaColors.current
    val reduceMotion = LocalBriqReduceMotion.current
    val artworkUrl = item.backdropUrl.ifBlank { item.posterUrl }
    val artworkOutline = briqArtworkOutlineColor()
    val playInteraction = remember { MutableInteractionSource() }
    val infoInteraction = remember { MutableInteractionSource() }
    val backdropAlpha by animateFloatAsState(
        targetValue = if (isTrailerVideoVisible) 0f else 1f,
        animationSpec = tween(
            durationMillis = if (reduceMotion) 0 else 360,
            easing = BriqEase,
        ),
        label = "hero backdrop alpha",
    )

    val primaryCtaLabel = remember(item.mediaType, history) {
        buildHeroPlayLabel(item.mediaType, history)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
            .clip(BriqShapes.HeroCard)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, artworkOutline, BriqShapes.HeroCard)
            .clickable(onClick = onMoreInfo),
    ) {
        if (isActiveSlide && isTrailerPlaying && !trailerKey.isNullOrBlank()) {
            HeroTrailerPlayer(
                youtubeKey = trailerKey,
                isMuted = isTrailerMuted,
                onPlaybackStarted = onTrailerPlaybackStarted,
                onEmbedFailed = onTrailerEmbedFailed,
                modifier = Modifier
                    .fillMaxSize()
                    .alpha(if (isTrailerVideoVisible) 1f else 0f),
            )
        }

        if (artworkUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(artworkUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = item.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .fillMaxSize()
                    .graphicsLayer { alpha = backdropAlpha },
            )
        }

        // Light top-left scrim ONLY in landscape where the floating briq. wordmark sits
        if (isExpanded) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(84.dp)
                    .align(Alignment.TopCenter)
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.44f),
                            1f to Color.Transparent,
                        ),
                    ),
            )
        }

        // Rich bottom-left scrim leaving the upper two-thirds clean and bright
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.46f to Color.Transparent,
                        0.74f to Color.Black.copy(alpha = 0.72f),
                        1f to Color.Black.copy(alpha = 0.92f),
                    ),
                ),
        )

        // Show briq. wordmark inside Hero ONLY in landscape (portrait already has it in top bar)
        if (isExpanded) {
            HeroWordmarkOverlay(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(horizontal = 24.dp, vertical = 20.dp),
            )
        }

        if (hasTrailer) {
            val topPadding = if (isExpanded) 18.dp else 16.dp
            val endPadding = if (isExpanded) 20.dp else 16.dp
            if (isTrailerPlaying && isTrailerVideoVisible) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topPadding, end = endPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    HeroGlassIconButton(
                        icon = if (isTrailerMuted) {
                            Icons.AutoMirrored.Rounded.VolumeOff
                        } else {
                            Icons.AutoMirrored.Rounded.VolumeUp
                        },
                        contentDescription = if (isTrailerMuted) "Unmute trailer" else "Mute trailer",
                        onClick = onToggleTrailerMute,
                    )
                    HeroGlassIconButton(
                        icon = Icons.Rounded.Close,
                        contentDescription = "Close trailer",
                        onClick = onDismissTrailer,
                    )
                }
            } else {
                HeroTrailerPill(
                    onClick = onStartTrailer,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(top = topPadding, end = endPadding),
                )
            }
        }

        // Bottom-left metadata, title, synopsis & Play / More Info controls
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(
                    start = 24.dp,
                    top = 24.dp,
                    bottom = 24.dp,
                    end = if (isExpanded) 136.dp else 24.dp,
                )
                .widthIn(max = 560.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            HeroMetadataLine(item = item)

            Text(
                text = item.title,
                style = MaterialTheme.typography.headlineMedium.copy(
                    fontFamily = InterFontFamily,
                    fontSize = if (isExpanded) 32.sp else 26.sp,
                    lineHeight = if (isExpanded) 38.sp else 32.sp,
                    fontWeight = FontWeight.SemiBold,
                    letterSpacing = (-0.8).sp,
                ),
                color = HeroInk,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )

            if (item.overview.isNotBlank()) {
                Text(
                    text = item.overview,
                    style = MaterialTheme.typography.bodyMedium,
                    color = HeroMutedInk,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            Spacer(Modifier.height(4.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Row(
                    modifier = Modifier
                        .heightIn(min = 46.dp)
                        .briqPressScale(playInteraction)
                        .clip(CircleShape)
                        .background(cinema.heroGradient)
                        .clickable(
                            interactionSource = playInteraction,
                            indication = LocalIndication.current,
                            onClick = onPlay,
                        )
                        .padding(horizontal = 22.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(20.dp),
                    )
                    Text(
                        text = primaryCtaLabel,
                        color = Color.Black,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.labelLarge.copy(
                            fontFeatureSettings = "tnum",
                        ),
                    )
                }

                Row(
                    modifier = Modifier
                        .heightIn(min = 46.dp)
                        .briqPressScale(infoInteraction)
                        .clip(CircleShape)
                        .background(HeroScrimDark.copy(alpha = 0.72f))
                        .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
                        .clickable(
                            interactionSource = infoInteraction,
                            indication = LocalIndication.current,
                            onClick = onMoreInfo,
                        )
                        .padding(horizontal = 20.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = HeroInk,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "More Info",
                        color = HeroInk,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium,
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroGlassIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Box(
        modifier = modifier
            .size(40.dp)
            .briqPressScale(interaction)
            .clip(CircleShape)
            .background(HeroScrimDark.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = HeroInk,
            modifier = Modifier.size(19.dp),
        )
    }
}

@Composable
private fun HeroTrailerPill(
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val interaction = remember { MutableInteractionSource() }
    Row(
        modifier = modifier
            .heightIn(min = 38.dp)
            .briqPressScale(interaction)
            .clip(CircleShape)
            .background(HeroScrimDark.copy(alpha = 0.72f))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(
                interactionSource = interaction,
                indication = LocalIndication.current,
                onClick = onClick,
            )
            .padding(horizontal = 14.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp),
    ) {
        Icon(
            imageVector = Icons.Rounded.PlayCircleOutline,
            contentDescription = null,
            tint = HeroInk,
            modifier = Modifier.size(18.dp),
        )
        Text(
            text = "Trailer",
            color = HeroInk,
            fontSize = 13.sp,
            fontWeight = FontWeight.Medium,
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun HeroMetadataLine(item: MediaItem) {
    val baseParts = buildList {
        add(mediaTypeLabel(item.mediaType))
        if (item.releaseYear.isNotBlank()) add(item.releaseYear)
        if (item.rating > 0.0) add("★ ${formatRating(item.rating)}")
    }
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = HeroMutedInk, fontWeight = FontWeight.Medium)) {
            append(baseParts.joinToString("  ·  "))
        }
        if (item.is4k) {
            withStyle(SpanStyle(color = HeroMutedInk)) {
                append("  ·  ")
            }
            withStyle(SpanStyle(color = BriqMint, fontWeight = FontWeight.SemiBold)) {
                append("4K")
            }
        }
    }
    Text(
        text = text,
        style = MaterialTheme.typography.labelLarge.copy(
            fontSize = 12.sp,
            letterSpacing = 0.5.sp,
            fontFeatureSettings = "tnum",
        ),
        maxLines = 1,
        overflow = TextOverflow.Ellipsis,
    )
}

private fun buildHeroPlayLabel(
    mediaType: MediaType,
    history: WatchHistoryEntity?,
): String {
    if (history == null || (history.currentTimeSec <= 0L && history.episode == null)) {
        return "Play"
    }
    return when (mediaType) {
        MediaType.MOVIE -> {
            val mins = (history.currentTimeSec / 60L).toInt()
            if (mins > 0) "Resume · ${mins}m" else "Resume"
        }
        MediaType.TV -> {
            val s = history.season ?: 1
            val e = history.episode ?: 1
            "Resume S$s E$e"
        }
        MediaType.ANIME -> {
            val e = history.episode ?: 1
            "Resume Ep $e"
        }
    }
}

@Composable
private fun HeroWordmarkOverlay(modifier: Modifier = Modifier) {
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = HeroInk)) {
            append("briq")
        }
        withStyle(SpanStyle(color = BriqGold)) {
            append(".")
        }
    }
    Text(
        text = text,
        style = BriqWordmarkStyle,
        modifier = modifier,
    )
}

@Composable
private fun ContinueWatchingRail(
    entries: List<WatchHistoryEntity>,
    cardWidth: Dp,
    onResume: (WatchHistoryEntity) -> Unit,
    onRemove: (String) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BriqSectionHeader(
            eyebrow = "CONTINUE WATCHING",
            title = "Continue Watching",
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(
                items = entries,
                key = { it.mediaKey },
            ) { entry ->
                BriqContinueWatchingCard(
                    entry = entry,
                    onClick = { onResume(entry) },
                    onRemove = { onRemove(entry.mediaKey) },
                    modifier = Modifier.width(cardWidth),
                )
            }
        }
    }
}

@Composable
private fun MediaPosterRail(
    eyebrow: String,
    title: String,
    items: List<MediaItem>,
    posterWidth: Dp,
    ranked: Boolean,
    onOpenDetail: (MediaType, Int) -> Unit,
) {
    val uniqueItems = items.distinctBy { it.mediaKey }
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BriqSectionHeader(
            eyebrow = eyebrow,
            title = title,
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            itemsIndexed(
                items = uniqueItems,
                key = { _, item -> "${eyebrow}_${item.mediaKey}" },
            ) { index, item ->
                BriqPosterCard(
                    item = item,
                    rankNumber = if (ranked) index + 1 else null,
                    onClick = { onOpenDetail(item.mediaType, item.externalId) },
                    modifier = Modifier.width(posterWidth),
                )
            }
        }
    }
}

@Composable
private fun GenreRail(
    genres: List<GenreOption>,
    onSelectGenre: (GenreOption) -> Unit,
) {
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        BriqSectionHeader(
            eyebrow = "POPULAR GENRES",
            title = "Explore by Genre",
        )
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            items(
                items = genres,
                key = { it.id },
            ) { genre ->
                BriqGenreTile(
                    genre = genre,
                    selected = false,
                    onClick = { onSelectGenre(genre) },
                )
            }
        }
    }
}

private fun mediaTypeLabel(type: MediaType): String = when (type) {
    MediaType.MOVIE -> "MOVIE"
    MediaType.TV -> "SERIES"
    MediaType.ANIME -> "ANIME"
}

private fun defaultStartEpisode(type: MediaType): Pair<Int?, Int?> = when (type) {
    MediaType.MOVIE -> null to null
    MediaType.TV -> 1 to 1
    MediaType.ANIME -> null to 1
}
