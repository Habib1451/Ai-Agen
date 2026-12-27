package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.ui.theme.ThemeMode
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.sathiDataStore: DataStore<Preferences> by preferencesDataStore(name = "sathi_prefs")

data class UserPreferences(
    val autoSpeak: Boolean = false,
    val voiceLanguage: String = "bn-BD",
    val themeMode: ThemeMode = ThemeMode.DARK
)

class UserPreferencesRepository(private val context: Context) {
    private object Keys {
        val AUTO_SPEAK = booleanPreferencesKey("auto_speak")
        val VOICE_LANGUAGE = stringPreferencesKey("voice_language")
        val THEME_MODE = stringPreferencesKey("theme_mode")
    }

    val preferences: Flow<UserPreferences> = context.sathiDataStore.data.map { prefs ->
        val modeName = prefs[Keys.THEME_MODE] ?: ThemeMode.DARK.name
        val mode = ThemeMode.entries.firstOrNull { it.name == modeName } ?: ThemeMode.DARK
        UserPreferences(
            autoSpeak = prefs[Keys.AUTO_SPEAK] ?: false,
            voiceLanguage = prefs[Keys.VOICE_LANGUAGE] ?: "bn-BD",
            themeMode = mode
        )
    }

    suspend fun setAutoSpeak(enabled: Boolean) {
        context.sathiDataStore.edit { it[Keys.AUTO_SPEAK] = enabled }
    }

    suspend fun setVoiceLanguage(languageTag: String) {
        context.sathiDataStore.edit { it[Keys.VOICE_LANGUAGE] = languageTag }
    }

    suspend fun setThemeMode(mode: ThemeMode) {
        context.sathiDataStore.edit { it[Keys.THEME_MODE] = mode.name }
    }
}
