package com.briq.cinema.ui.screens.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.local.LibraryRepository
import com.briq.cinema.data.preferences.AspectRatioMode
import com.briq.cinema.data.preferences.ThemeMode
import com.briq.cinema.data.preferences.UserPreferences
import com.briq.cinema.data.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@Immutable
data class SettingsUiState(
    val preferences: UserPreferences = UserPreferences(),
    val watchHistoryCount: Int = 0,
    val historyClearedNotice: Boolean = false,
)

@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val userPreferencesRepository: UserPreferencesRepository,
    private val libraryRepository: LibraryRepository,
) : ViewModel() {

    private val historyClearedNotice = MutableStateFlow(false)

    val uiState: StateFlow<SettingsUiState> = combine(
        userPreferencesRepository.preferences,
        libraryRepository.continueWatching.map { it.size },
        historyClearedNotice,
    ) { prefs, historyCount, cleared ->
        SettingsUiState(
            preferences = prefs,
            watchHistoryCount = historyCount,
            historyClearedNotice = cleared,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch {
            userPreferencesRepository.setThemeMode(mode)
        }
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        viewModelScope.launch {
            userPreferencesRepository.setAspectRatioMode(mode)
        }
    }

    fun setAutoEnterPip(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setAutoEnterPip(enabled)
        }
    }

    fun setBackgroundAudio(enabled: Boolean) {
        viewModelScope.launch {
            userPreferencesRepository.setBackgroundAudio(enabled)
        }
    }

    fun clearWatchHistory() {
        viewModelScope.launch {
            libraryRepository.clearWatchHistory()
            historyClearedNotice.value = true
        }
    }

    fun dismissHistoryClearedNotice() {
        historyClearedNotice.value = false
    }
}
