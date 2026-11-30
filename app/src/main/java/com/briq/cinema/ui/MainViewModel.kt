package com.briq.cinema.ui

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.briq.cinema.data.preferences.AspectRatioMode
import com.briq.cinema.data.preferences.ThemeMode
import com.briq.cinema.data.preferences.UserPreferences
import com.briq.cinema.data.preferences.UserPreferencesRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltViewModel
class MainViewModel @Inject constructor(
    private val prefsRepo: UserPreferencesRepository,
) : ViewModel() {
    val preferences: StateFlow<UserPreferences> = prefsRepo.preferences.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = UserPreferences(),
    )

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { prefsRepo.setThemeMode(mode) }
    }

    fun setAspectRatioMode(mode: AspectRatioMode) {
        viewModelScope.launch { prefsRepo.setAspectRatioMode(mode) }
    }

    fun setAutoEnterPip(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setAutoEnterPip(enabled) }
    }

    fun setBackgroundAudio(enabled: Boolean) {
        viewModelScope.launch { prefsRepo.setBackgroundAudio(enabled) }
    }
}
