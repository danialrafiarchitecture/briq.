package com.briq.cinema.ui.navigation

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.window.core.layout.WindowWidthSizeClass
import com.briq.cinema.ui.components.BriqCircleIconButton
import com.briq.cinema.ui.components.BriqEdgeFade
import com.briq.cinema.ui.components.BriqWordmark
import com.briq.cinema.ui.components.briqPressScale
import com.briq.cinema.ui.theme.BriqEase
import com.briq.cinema.ui.theme.LocalBriqCinemaColors
import com.briq.cinema.ui.theme.LocalBriqReduceMotion

@Composable
fun BriqAdaptiveShell(
    selectedTab: BriqPrimaryTab?,
    isSearchActive: Boolean,
    isSettingsActive: Boolean,
    onSelectTab: (BriqPrimaryTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    content: @Composable (PaddingValues) -> Unit,
) {
    val adaptiveInfo = currentWindowAdaptiveInfo()
    val isExpanded = adaptiveInfo.windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED

    val statusTop = WindowInsets.statusBars.asPaddingValues().calculateTopPadding()
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    val contentPadding = if (isExpanded) {
        PaddingValues(
            start = 104.dp,
            end = 24.dp,
            top = statusTop + 28.dp,
            bottom = navBottom + 28.dp,
        )
    } else {
        PaddingValues(
            start = 20.dp,
            end = 20.dp,
            top = statusTop + 80.dp,
            bottom = navBottom + 104.dp,
        )
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        content(contentPadding)

        // Top & bottom edge fades so scrolling content passes cleanly behind floating capsules
        BriqEdgeFade(
            top = true,
            transitionOnly = isExpanded,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .height(if (isExpanded) statusTop + 14.dp else statusTop + 66.dp),
        )
        BriqEdgeFade(
            top = false,
            transitionOnly = isExpanded,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .height(if (isExpanded) navBottom + 16.dp else navBottom + 92.dp),
        )

        if (isExpanded) {
            BriqExpandedCapsuleRail(
                selectedTab = selectedTab,
                isSearchActive = isSearchActive,
                isSettingsActive = isSettingsActive,
                onSelectTab = onSelectTab,
                onOpenSearch = onOpenSearch,
                onOpenSettings = onOpenSettings,
                modifier = Modifier
                    .align(Alignment.CenterStart)
                    .padding(start = 16.dp),
            )
        } else {
            // Compact / Portrait top bar (Wordmark + Search + Settings)
            Row(
                modifier = Modifier
                    .align(Alignment.TopCenter)
                    .fillMaxWidth()
                    .padding(top = statusTop + 12.dp, start = 20.dp, end = 20.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                BriqWordmark(modifier = Modifier.weight(1f))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    BriqCircleIconButton(
                        icon = Icons.Rounded.Search,
                        contentDescription = "Search",
                        onClick = onOpenSearch,
                        active = isSearchActive,
                    )
                    BriqCircleIconButton(
                        icon = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        onClick = onOpenSettings,
                        active = isSettingsActive,
                    )
                }
            }

            // Compact / Portrait centered bottom floating capsule dock
            if (selectedTab != null) {
                BriqCompactBottomDock(
                    selectedTab = selectedTab,
                    onSelectTab = onSelectTab,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(horizontal = 16.dp)
                        .padding(bottom = navBottom + 14.dp),
                )
            }
        }
    }
}

@Composable
private fun BriqExpandedCapsuleRail(
    selectedTab: BriqPrimaryTab?,
    isSearchActive: Boolean,
    isSettingsActive: Boolean,
    onSelectTab: (BriqPrimaryTab) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenSettings: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cinema = LocalBriqCinemaColors.current

    Column(
        modifier = modifier
            .width(72.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .padding(vertical = 12.dp, horizontal = 10.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        BriqPrimaryTab.entries.forEach { tab ->
            val isSelected = tab == selectedTab
            val interactionSource = remember { MutableInteractionSource() }
            Box(
                modifier = Modifier
                    .size(50.dp)
                    .briqPressScale(interactionSource)
                    .clip(CircleShape)
                    .background(if (isSelected) cinema.activeDockPill else Color.Transparent)
                    .semantics {
                        role = Role.Tab
                        selected = isSelected
                        contentDescription = tab.label
                    }
                    .clickable(
                        interactionSource = interactionSource,
                        indication = LocalIndication.current,
                    ) { onSelectTab(tab) },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = tab.icon,
                    contentDescription = tab.label,
                    modifier = Modifier.size(22.dp),
                    tint = if (isSelected) cinema.activeDockInk else MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }

        HorizontalDivider(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp),
            color = MaterialTheme.colorScheme.outline,
        )

        BriqCircleIconButton(
            icon = Icons.Rounded.Search,
            contentDescription = "Search",
            onClick = onOpenSearch,
            active = isSearchActive,
        )
        BriqCircleIconButton(
            icon = Icons.Rounded.Settings,
            contentDescription = "Settings",
            onClick = onOpenSettings,
            active = isSettingsActive,
        )
    }
}

@Composable
private fun BriqCompactBottomDock(
    selectedTab: BriqPrimaryTab,
    onSelectTab: (BriqPrimaryTab) -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = BriqPrimaryTab.entries
    val selectedIndex = tabs.indexOf(selectedTab).coerceAtLeast(0)
    val cinema = LocalBriqCinemaColors.current
    val reduceMotion = LocalBriqReduceMotion.current

    BoxWithConstraints(
        modifier = modifier
            .widthIn(max = 520.dp)
            .fillMaxWidth()
            .height(64.dp)
            .clip(CircleShape)
            .background(MaterialTheme.colorScheme.surface)
            .border(1.dp, MaterialTheme.colorScheme.outline, CircleShape)
            .padding(7.dp),
    ) {
        val activeWeight = 1.65f
        val totalWeight = (tabs.size - 1) + activeWeight
        val unitWidth = maxWidth / totalWeight
        val pillOffset by animateDpAsState(
            targetValue = unitWidth * selectedIndex,
            animationSpec = tween(
                durationMillis = if (reduceMotion) 0 else 260,
                easing = BriqEase,
            ),
            label = "compact dock pill",
        )

        Row(Modifier.fillMaxSize()) {
            tabs.forEachIndexed { index, tab ->
                val isSelected = index == selectedIndex
                Box(
                    modifier = Modifier
                        .weight(if (isSelected) activeWeight else 1f)
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .semantics {
                            role = Role.Tab
                            selected = isSelected
                            contentDescription = tab.label
                        }
                        .clickable { onSelectTab(tab) },
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = null,
                        modifier = Modifier.size(22.dp),
                        tint = if (isSelected) Color.Transparent else MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .offset(x = pillOffset)
                .width(unitWidth * activeWeight)
                .fillMaxHeight()
                .clip(CircleShape)
                .background(cinema.activeDockPill),
            contentAlignment = Alignment.Center,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.Center,
                modifier = Modifier.padding(horizontal = 8.dp),
            ) {
                Icon(
                    imageVector = selectedTab.icon,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp),
                    tint = cinema.activeDockInk,
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = selectedTab.label,
                    color = cinema.activeDockInk,
                    fontWeight = FontWeight.SemiBold,
                    fontSize = 12.sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
