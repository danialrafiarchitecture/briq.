package com.briq.cinema.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.InteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.briq.cinema.ui.theme.BriqEase
import com.briq.cinema.ui.theme.BriqGold
import com.briq.cinema.ui.theme.BriqPageTitleStyle
import com.briq.cinema.ui.theme.BriqShapes
import com.briq.cinema.ui.theme.BriqWordmarkStyle
import com.briq.cinema.ui.theme.InterFontFamily
import com.briq.cinema.ui.theme.LocalBriqCinemaColors
import com.briq.cinema.ui.theme.LocalBriqReduceMotion

private val BriqSectionEyebrowStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 10.sp,
    lineHeight = 13.sp,
    letterSpacing = 1.2.sp,
)

private val BriqRailTitleStyle = TextStyle(
    fontFamily = InterFontFamily,
    fontWeight = FontWeight.SemiBold,
    fontSize = 22.sp,
    lineHeight = 27.sp,
    letterSpacing = (-0.5).sp,
)

@Composable
fun briqArtworkOutlineColor(): Color =
    if (MaterialTheme.colorScheme.background.luminance() < 0.5f) {
        Color.White.copy(alpha = 0.10f)
    } else {
        Color.Black.copy(alpha = 0.10f)
    }

fun Modifier.briqPressScale(
    interactionSource: InteractionSource,
    enabled: Boolean = true,
): Modifier = composed {
    val reduceMotion = LocalBriqReduceMotion.current
    val isPressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (enabled && isPressed && !reduceMotion) 0.96f else 1f,
        animationSpec = tween(durationMillis = if (reduceMotion) 0 else 120, easing = BriqEase),
        label = "briq press scale",
    )
    graphicsLayer {
        scaleX = scale
        scaleY = scale
    }
}

/** Non-interactive edge scrims ported 1:1 from V6EdgeFade so scrollable feeds pass behind floating controls. */
@Composable
fun BriqEdgeFade(
    top: Boolean,
    modifier: Modifier = Modifier,
    transitionOnly: Boolean = false,
) {
    val background = MaterialTheme.colorScheme.background
    val colors = when {
        transitionOnly && top -> arrayOf(0f to background, 1f to Color.Transparent)
        transitionOnly -> arrayOf(0f to Color.Transparent, 1f to background)
        top -> arrayOf(0f to background, 0.84f to background, 1f to Color.Transparent)
        else -> arrayOf(0f to Color.Transparent, 1f to background)
    }
    Box(modifier.background(Brush.verticalGradient(*colors)))
}

@Composable
fun BriqWordmark(modifier: Modifier = Modifier) {
    val text = buildAnnotatedString {
        withStyle(SpanStyle(color = MaterialTheme.colorScheme.onBackground)) {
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
fun BriqSectionHeader(
    eyebrow: String,
    title: String,
    modifier: Modifier = Modifier,
    isPageHeader: Boolean = false,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Bottom,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            if (eyebrow.isNotBlank()) {
                Text(
                    text = eyebrow.uppercase(),
                    style = BriqSectionEyebrowStyle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Text(
                text = title,
                style = if (isPageHeader) BriqPageTitleStyle else BriqRailTitleStyle,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (trailing != null) {
            trailing()
        } else if (actionLabel != null && onAction != null) {
            TextButton(onClick = onAction) {
                Text(
                    text = actionLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}

enum class BriqBadgeTone {
    GOLD,
    QUALITY,
    TOP_TEN,
    CHARCOAL,
    STRAW,
}

@Composable
fun BriqBadge(
    text: String,
    tone: BriqBadgeTone,
    modifier: Modifier = Modifier,
) {
    val cinema = LocalBriqCinemaColors.current
    val (bg, fg) = when (tone) {
        BriqBadgeTone.GOLD -> MaterialTheme.colorScheme.primaryContainer to MaterialTheme.colorScheme.onPrimaryContainer
        BriqBadgeTone.QUALITY -> MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f) to MaterialTheme.colorScheme.secondary
        BriqBadgeTone.TOP_TEN -> MaterialTheme.colorScheme.error to MaterialTheme.colorScheme.onError
        BriqBadgeTone.CHARCOAL -> cinema.summaryCharcoalFill to cinema.summaryCharcoalInk
        BriqBadgeTone.STRAW -> cinema.summaryStrawFill to cinema.summaryStrawInk
    }

    Box(
        modifier = modifier
            .clip(CircleShape)
            .background(bg)
            .padding(horizontal = 10.dp, vertical = 4.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = text,
            color = fg,
            fontSize = 11.sp,
            lineHeight = 14.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
        )
    }
}

@Composable
fun BriqSegmentedTabs(
    options: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (options.isEmpty()) return
    val safeIndex = selectedIndex.coerceIn(0, options.lastIndex)
    val cinema = LocalBriqCinemaColors.current
    val reduceMotion = LocalBriqReduceMotion.current

    BoxWithConstraints(
        modifier = modifier
            .fillMaxWidth()
            .height(48.dp)
            .clip(BriqShapes.Capsule)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, BriqShapes.Capsule)
            .padding(4.dp),
    ) {
        val segmentWidth = maxWidth / options.size
        val pillOffset by animateDpAsState(
            targetValue = segmentWidth * safeIndex,
            animationSpec = tween(
                durationMillis = if (reduceMotion) 0 else 240,
                easing = BriqEase,
            ),
            label = "segmented tab pill",
        )

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(segmentWidth)
                .fillMaxHeight()
                .clip(BriqShapes.Capsule)
                .background(cinema.activeDockPill),
        )

        Row(Modifier.fillMaxSize()) {
            options.forEachIndexed { index, label ->
                val isSelected = index == safeIndex
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .clip(BriqShapes.Capsule)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                        }
                        .clickable { onSelect(index) },
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = label,
                        color = if (isSelected) cinema.activeDockInk else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
            }
        }
    }
}

@Composable
fun BriqPanel(
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(BriqShapes.PanelCard)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, BriqShapes.PanelCard)
            .padding(18.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        content = content,
    )
}

@Composable
fun BriqCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    active: Boolean = false,
) {
    val cinema = LocalBriqCinemaColors.current
    val containerColor = if (active) cinema.activeDockPill else MaterialTheme.colorScheme.surface
    val contentColor = if (active) cinema.activeDockInk else MaterialTheme.colorScheme.onSurface

    Surface(
        onClick = onClick,
        modifier = modifier.size(44.dp),
        shape = CircleShape,
        color = containerColor,
        contentColor = contentColor,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline),
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = icon,
                contentDescription = contentDescription,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
