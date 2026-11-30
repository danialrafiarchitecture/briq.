package com.briq.cinema.data.preferences

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

private val Context.briqDataStore: DataStore<Preferences> by preferencesDataStore(name = "briq_prefs")

@Singleton
class UserPreferencesRepository @Inject constructor(
    @ApplicationContext private val context: Context,
) {
    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ASPECT_RATIO = stringPreferencesKey("aspect_ratio")
        val AUTO_ENTER_PIP = booleanPreferencesKey("auto_enter_pip")
        val BACKGROUND_AUDIO = booleanPreferencesKey("background_audio")
    }

    val preferences: Flow<UserPreferences> = context.briqDataStore.data.map { prefs ->
        UserPreferences(
            themeMode = prefs[Keys.THEME_MODE]?.let { name ->
                ThemeMode.entries.firstOrNull { it.name == name }
            } ?: ThemeMode.DARK,
            aspectRatioMode = prefs[Keys.ASPECT_RATIO]?.let { name ->
                AspectRatioMode.entries.firstOrNull { it.name == name }
            } ?: AspectRatioMode.FIT,
            autoEnterPip = prefs[Keys.AUTO_ENTER_PIP] ?: true,
            backgroundAudio = prefs[Keys.BACKGROUND_AUDIO] ?: true,
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.briqDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }

    suspend fun setAspectRatioMode(mode: AspectRatioMode) {
        context.briqDataStore.edit { it[Keys.ASPECT_RATIO] = mode.name }
    }

    suspend fun setAutoEnterPip(enabled: Boolean) {
        context.briqDataStore.edit { it[Keys.AUTO_ENTER_PIP] = enabled }
    }

    suspend fun setBackgroundAudio(enabled: Boolean) {
        context.briqDataStore.edit { it[Keys.BACKGROUND_AUDIO] = enabled }
    }
}
