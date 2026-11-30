package com.briq.cinema.ui.components

import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Movie
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.crossfade
import com.briq.cinema.data.local.WatchHistoryEntity
import com.briq.cinema.domain.model.GenreOption
import com.briq.cinema.domain.model.MediaItem
import com.briq.cinema.domain.model.MediaType
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqShapes
import com.briq.cinema.ui.theme.LocalBriqCinemaColors
import java.util.Locale

private val CardScrimDark = Color(0xFF111111)
private val CardOverlayInk = Color(0xFFF4F4EF)
private val CardOverlayMuted = Color(0xFFD0D2CA)

@Composable
fun BriqPosterCard(
    item: MediaItem,
    onClick: () -> Unit,
    rankNumber: Int? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageUrl = item.posterUrl.ifBlank { item.backdropUrl }
    val artworkOutline = briqArtworkOutlineColor()
    val interactionSource = remember { MutableInteractionSource() }

    Column(
        modifier = modifier
            .briqPressScale(interactionSource)
            .clip(BriqShapes.PosterCard)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(2f / 3f)
                .clip(BriqShapes.PosterCard)
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, artworkOutline, BriqShapes.PosterCard),
        ) {
            if (imageUrl.isNotBlank()) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(imageUrl)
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
                        modifier = Modifier.size(32.dp),
                    )
                }
            }

            if (rankNumber != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(8.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error)
                        .padding(horizontal = 8.dp, vertical = 3.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = "#$rankNumber",
                        color = MaterialTheme.colorScheme.onError,
                        fontSize = 11.sp,
                        lineHeight = 14.sp,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontFeatureSettings = "tnum",
                        ),
                        maxLines = 1,
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(
                text = item.title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            val subtitle = buildPosterSubtitle(item)
            if (subtitle.isNotEmpty()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

@Composable
fun BriqContinueWatchingCard(
    entry: WatchHistoryEntity,
    onClick: () -> Unit,
    onRemove: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
) {
    val context = LocalContext.current
    val imageUrl = entry.backdropUrl.ifBlank { entry.posterUrl }
    val progress = computeWatchProgress(entry.currentTimeSec, entry.durationSec)
    val caption = formatContinueWatchingCaption(entry)
    val artworkOutline = briqArtworkOutlineColor()
    val interactionSource = remember { MutableInteractionSource() }

    Box(
        modifier = modifier
            .briqPressScale(interactionSource)
            .aspectRatio(16f / 9f)
            .clip(BriqShapes.PanelCard)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .border(1.dp, artworkOutline, BriqShapes.PanelCard)
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick,
            ),
    ) {
        if (imageUrl.isNotBlank()) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(imageUrl)
                    .crossfade(true)
                    .build(),
                contentDescription = entry.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
            )
        } else {
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f),
                    modifier = Modifier.size(36.dp),
                )
            }
        }

        // Smooth bottom vignette only — keep the upper frame bright and uncluttered
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.42f to Color.Transparent,
                        0.72f to Color.Black.copy(alpha = 0.68f),
                        1f to Color.Black.copy(alpha = 0.90f),
                    ),
                ),
        )

        // Subtle top-right remove action (32.dp translucent circle inside 44.dp touch target)
        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(6.dp)
                    .size(44.dp)
                    .clip(CircleShape)
                    .semantics {
                        role = Role.Button
                        contentDescription = "Remove ${entry.title} from continue watching"
                    }
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center,
            ) {
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(CardScrimDark.copy(alpha = 0.68f))
                        .border(1.dp, Color.White.copy(alpha = 0.16f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = null,
                        tint = CardOverlayInk,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }

        // Bottom title, caption, and slim 3.dp #FBD102 progress bar
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = entry.title,
                style = MaterialTheme.typography.titleMedium.copy(
                    fontSize = 15.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = CardOverlayInk,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (caption.isNotEmpty()) {
                Text(
                    text = caption,
                    style = MaterialTheme.typography.labelLarge.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = CardOverlayMuted,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.height(4.dp))
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.24f)),
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(BriqGold),
                )
            }
        }
    }
}

@Composable
fun BriqGenreTile(
    genre: GenreOption,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = LocalBriqCinemaColors.current
    val backgroundColor = if (selected) cinema.activeDockPill else MaterialTheme.colorScheme.surfaceVariant
    val contentColor = if (selected) cinema.activeDockInk else MaterialTheme.colorScheme.onSurface
    val borderColor = if (selected) cinema.activeDockPill else MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .height(48.dp)
            .clip(BriqShapes.PosterCard)
            .background(backgroundColor)
            .border(1.dp, borderColor, BriqShapes.PosterCard)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = genre.name,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BriqFilterChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = LocalBriqCinemaColors.current
    val backgroundColor = if (selected) cinema.activeDockPill else MaterialTheme.colorScheme.surface
    val contentColor = if (selected) cinema.activeDockInk else MaterialTheme.colorScheme.onSurfaceVariant
    val borderColor = if (selected) cinema.activeDockPill else MaterialTheme.colorScheme.outline

    Box(
        modifier = modifier
            .height(40.dp)
            .clip(CircleShape)
            .background(backgroundColor)
            .border(1.dp, borderColor, CircleShape)
            .semantics {
                role = Role.Tab
                this.selected = selected
            }
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            color = contentColor,
            fontSize = 13.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
fun BriqLoadingState(
    modifier: Modifier = Modifier,
) {
    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(14.dp),
            modifier = Modifier.padding(24.dp),
        ) {
            CircularProgressIndicator(
                modifier = Modifier.size(34.dp),
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outline,
                strokeWidth = 3.dp,
            )
            Text(
                text = "Loading cinema catalog…",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun BriqErrorState(
    message: String,
    onRetry: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = LocalBriqCinemaColors.current

    Box(
        modifier = modifier.fillMaxWidth(),
        contentAlignment = Alignment.Center,
    ) {
        BriqPanel(
            modifier = Modifier.widthIn(max = 440.dp),
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error.copy(alpha = 0.16f))
                        .border(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.4f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ErrorOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(22.dp),
                    )
                }

                Text(
                    text = "Unable to load",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )

                Text(
                    text = message.ifBlank { "Please check your connection and try again." },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                )

                Spacer(Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(cinema.heroGradient)
                        .clickable(onClick = onRetry)
                        .padding(horizontal = 20.dp, vertical = 11.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = null,
                        tint = Color.Black,
                        modifier = Modifier.size(18.dp),
                    )
                    Text(
                        text = "Retry",
                        color = Color.Black,
                        fontSize = 13.sp,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            }
        }
    }
}

internal fun formatRating(rating: Double): String =
    String.format(Locale.US, "%.1f", rating)

private fun buildPosterSubtitle(item: MediaItem): String {
    val parts = buildList {
        if (item.releaseYear.isNotBlank()) add(item.releaseYear)
        if (item.rating > 0.0) add("★ ${formatRating(item.rating)}")
    }
    if (parts.isNotEmpty()) return parts.joinToString(" · ")
    return when (item.mediaType) {
        MediaType.MOVIE -> "Movie"
        MediaType.TV -> "Series"
        MediaType.ANIME -> "Anime"
    }
}

private fun computeWatchProgress(currentTimeSec: Long, durationSec: Long): Float {
    if (durationSec <= 0L) return if (currentTimeSec > 0L) 0.15f else 0.04f
    return (currentTimeSec.toFloat() / durationSec.toFloat()).coerceIn(0.04f, 1f)
}

private fun formatContinueWatchingCaption(entry: WatchHistoryEntity): String {
    val isMovie = entry.mediaType.equals(MediaType.MOVIE.name, ignoreCase = true)
    val episodePart = if (isMovie) {
        null
    } else {
        when {
            entry.season != null && entry.episode != null -> "S${entry.season} E${entry.episode}"
            entry.episode != null -> "Ep ${entry.episode}"
            else -> null
        }
    }
    val timePart = when {
        entry.durationSec > 0L && entry.currentTimeSec >= 0L -> {
            val remainingMin = ((entry.durationSec - entry.currentTimeSec).coerceAtLeast(0L) + 59L) / 60L
            if (remainingMin <= 0L) "Almost done" else "${remainingMin}m left"
        }
        entry.currentTimeSec > 0L -> {
            val watchedMin = (entry.currentTimeSec / 60L).coerceAtLeast(1L)
            if (episodePart == null) "Resume · ${watchedMin}m" else "${watchedMin}m"
        }
        else -> "Resume"
    }
    return listOfNotNull(episodePart, timePart).joinToString(" · ")
}
