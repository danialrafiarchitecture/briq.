package com.briq.cinema.ui.screens.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfo
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.window.core.layout.WindowWidthSizeClass
import com.briq.cinema.BuildConfig
import com.briq.cinema.data.preferences.AspectRatioMode
import com.briq.cinema.data.preferences.ThemeMode
import com.briq.cinema.ui.components.BriqPanel
import com.briq.cinema.ui.components.BriqSectionHeader
import com.briq.cinema.ui.components.BriqSegmentedTabs
import com.briq.cinema.ui.theme.BriqShapes

@Composable
fun SettingsScreen(
    contentPadding: PaddingValues,
    modifier: Modifier = Modifier,
    viewModel: SettingsViewModel = hiltViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    SettingsContent(
        uiState = uiState,
        contentPadding = contentPadding,
        onThemeModeChange = viewModel::setThemeMode,
        onAspectRatioChange = viewModel::setAspectRatioMode,
        onAutoPipChange = viewModel::setAutoEnterPip,
        onBackgroundAudioChange = viewModel::setBackgroundAudio,
        onClearWatchHistory = viewModel::clearWatchHistory,
        modifier = modifier,
    )
}

@Composable
fun SettingsContent(
    uiState: SettingsUiState,
    contentPadding: PaddingValues,
    onThemeModeChange: (ThemeMode) -> Unit,
    onAspectRatioChange: (AspectRatioMode) -> Unit,
    onAutoPipChange: (Boolean) -> Unit,
    onBackgroundAudioChange: (Boolean) -> Unit,
    onClearWatchHistory: () -> Unit,
    modifier: Modifier = Modifier,
) {
    var showClearHistoryDialog by rememberSaveable { mutableStateOf(false) }
    val preferences = uiState.preferences
    val isExpanded =
        currentWindowAdaptiveInfo().windowSizeClass.windowWidthSizeClass == WindowWidthSizeClass.EXPANDED

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.spacedBy(20.dp),
    ) {
        item(key = "settings_header") {
            BriqSectionHeader(
                eyebrow = "PREFERENCES",
                title = "Settings",
                isPageHeader = true,
            )
        }

        if (isExpanded) {
            item(key = "settings_expanded_columns") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.Top,
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        AppearancePanel(
                            themeMode = preferences.themeMode,
                            onThemeModeChange = onThemeModeChange,
                        )
                        WatchHistoryPanel(
                            watchHistoryCount = uiState.watchHistoryCount,
                            historyClearedNotice = uiState.historyClearedNotice,
                            onRequestClear = { showClearHistoryDialog = true },
                        )
                        AboutBriqPanel()
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(20.dp),
                    ) {
                        PlaybackFramingPanel(
                            aspectRatioMode = preferences.aspectRatioMode,
                            autoEnterPip = preferences.autoEnterPip,
                            backgroundAudio = preferences.backgroundAudio,
                            onAspectRatioChange = onAspectRatioChange,
                            onAutoPipChange = onAutoPipChange,
                            onBackgroundAudioChange = onBackgroundAudioChange,
                        )
                        PlayerShortcutsPanel()
                    }
                }
            }
        } else {
            item(key = "settings_appearance") {
                AppearancePanel(
                    themeMode = preferences.themeMode,
                    onThemeModeChange = onThemeModeChange,
                )
            }

            item(key = "settings_playback") {
                PlaybackFramingPanel(
                    aspectRatioMode = preferences.aspectRatioMode,
                    autoEnterPip = preferences.autoEnterPip,
                    backgroundAudio = preferences.backgroundAudio,
                    onAspectRatioChange = onAspectRatioChange,
                    onAutoPipChange = onAutoPipChange,
                    onBackgroundAudioChange = onBackgroundAudioChange,
                )
            }

            item(key = "settings_history") {
                WatchHistoryPanel(
                    watchHistoryCount = uiState.watchHistoryCount,
                    historyClearedNotice = uiState.historyClearedNotice,
                    onRequestClear = { showClearHistoryDialog = true },
                )
            }

            item(key = "settings_shortcuts") {
                PlayerShortcutsPanel()
            }

            item(key = "settings_about") {
                AboutBriqPanel()
            }
        }
    }

    if (showClearHistoryDialog) {
        AlertDialog(
            onDismissRequest = { showClearHistoryDialog = false },
            shape = BriqShapes.PanelCard,
            containerColor = MaterialTheme.colorScheme.surface,
            tonalElevation = 0.dp,
            title = {
                Text(
                    text = "Clear Watch History?",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
            },
            text = {
                Text(
                    text = "Removes all Continue Watching progress from this device. Your Watchlist stays intact.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showClearHistoryDialog = false
                        onClearWatchHistory()
                    },
                ) {
                    Text(
                        text = "Clear History",
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                    )
                }
            },
            dismissButton = {
                TextButton(onClick = { showClearHistoryDialog = false }) {
                    Text(
                        text = "Cancel",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            },
        )
    }
}

@Composable
private fun AppearancePanel(
    themeMode: ThemeMode,
    onThemeModeChange: (ThemeMode) -> Unit,
) {
    BriqPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Appearance",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "OLED dark, warm light, or system.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val themeOptions = listOf("Dark", "Light", "System")
        val themeIndex = when (themeMode) {
            ThemeMode.DARK -> 0
            ThemeMode.LIGHT -> 1
            ThemeMode.SYSTEM -> 2
        }
        BriqSegmentedTabs(
            options = themeOptions,
            selectedIndex = themeIndex,
            onSelect = { idx ->
                onThemeModeChange(
                    when (idx) {
                        1 -> ThemeMode.LIGHT
                        2 -> ThemeMode.SYSTEM
                        else -> ThemeMode.DARK
                    },
                )
            },
        )
    }
}

@Composable
private fun PlaybackFramingPanel(
    aspectRatioMode: AspectRatioMode,
    autoEnterPip: Boolean,
    backgroundAudio: Boolean,
    onAspectRatioChange: (AspectRatioMode) -> Unit,
    onAutoPipChange: (Boolean) -> Unit,
    onBackgroundAudioChange: (Boolean) -> Unit,
) {
    BriqPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Playback & Framing",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Default tablet aspect ratio.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        val ratioOptions = AspectRatioMode.entries
        BriqSegmentedTabs(
            options = ratioOptions.map { it.label },
            selectedIndex = ratioOptions.indexOf(aspectRatioMode).coerceAtLeast(0),
            onSelect = { idx -> onAspectRatioChange(ratioOptions[idx]) },
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        SettingsToggleRow(
            title = "Auto-Enter Picture-in-Picture",
            description = "Enter PiP when leaving active playback.",
            checked = autoEnterPip,
            onCheckedChange = onAutoPipChange,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        SettingsToggleRow(
            title = "Background Audio",
            description = "Keep playback controls active when minimized.",
            checked = backgroundAudio,
            onCheckedChange = onBackgroundAudioChange,
        )
    }
}

@Composable
private fun WatchHistoryPanel(
    watchHistoryCount: Int,
    historyClearedNotice: Boolean,
    onRequestClear: () -> Unit,
) {
    BriqPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Watch History",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    text = "Clear Continue Watching",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                val subtitle = when {
                    historyClearedNotice && watchHistoryCount == 0 ->
                        "History cleared."
                    watchHistoryCount == 0 ->
                        "No saved watch history."
                    watchHistoryCount == 1 ->
                        "1 saved title."
                    else ->
                        "$watchHistoryCount saved titles."
                }
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall.copy(
                        fontFeatureSettings = "tnum",
                    ),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }

            Row(
                modifier = Modifier
                    .heightIn(min = 44.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.error.copy(alpha = 0.14f))
                    .border(
                        1.dp,
                        MaterialTheme.colorScheme.error.copy(alpha = 0.5f),
                        CircleShape,
                    )
                    .clickable(onClick = onRequestClear)
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                Icon(
                    imageVector = Icons.Rounded.DeleteOutline,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.error,
                    modifier = Modifier.size(18.dp),
                )
                Text(
                    text = "Clear",
                    color = MaterialTheme.colorScheme.error,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                )
            }
        }
    }
}

@Composable
private fun AboutBriqPanel() {
    BriqPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "About briq.",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Tablet-first cinema theater for movies, shows, and anime.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = "App Version",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                style = MaterialTheme.typography.labelLarge.copy(
                    fontFeatureSettings = "tnum",
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
private fun PlayerShortcutsPanel() {
    BriqPanel(modifier = Modifier.fillMaxWidth()) {
        Text(
            text = "Player Gestures & Shortcuts",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurface,
        )
        Text(
            text = "Touch edge controls and keyboard bindings during playback.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        HorizontalDivider(color = MaterialTheme.colorScheme.outline)

        val controls = listOf(
            "Brightness" to "Left edge swipe",
            "Volume" to "Right edge swipe",
            "Play / Pause" to "Space",
            "Seek 10s" to "← / →",
            "Picture-in-Picture" to "P",
            "Aspect Framing" to "Z",
            "Fullscreen" to "F",
        )

        controls.forEachIndexed { index, (action, binding) ->
            ShortcutInfoRow(action = action, binding = binding)
            if (index < controls.lastIndex) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outline.copy(alpha = 0.5f))
            }
        }
    }
}

@Composable
private fun ShortcutInfoRow(
    action: String,
    binding: String,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text = action,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f),
        )
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(10.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant)
                .border(1.dp, MaterialTheme.colorScheme.outline, RoundedCornerShape(10.dp))
                .padding(horizontal = 10.dp, vertical = 5.dp),
            contentAlignment = Alignment.Center,
        ) {
            Text(
                text = binding,
                style = MaterialTheme.typography.labelMedium.copy(
                    fontFamily = FontFamily.Monospace,
                    fontWeight = FontWeight.SemiBold,
                ),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
            )
        }
    }
}

@Composable
private fun SettingsToggleRow(
    title: String,
    description: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable { onCheckedChange(!checked) },
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = MaterialTheme.colorScheme.primary,
                uncheckedThumbColor = MaterialTheme.colorScheme.onSurfaceVariant,
                uncheckedTrackColor = MaterialTheme.colorScheme.surfaceVariant,
                uncheckedBorderColor = MaterialTheme.colorScheme.outline,
            ),
        )
    }
}
