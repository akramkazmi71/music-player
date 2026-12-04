package com.sonicflow.music.ui.theme

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK,
    AMOLED,
    NEON,
    MIDNIGHT,
    OBSIDIAN,
    AURORA,
    MINIMAL_LIGHT,
    DYNAMIC,
}

enum class AccentColor(val key: String) {
    MINT("mint"),
    BLUE("blue"),
    PURPLE("purple"),
    ORANGE("orange");

    val color: androidx.compose.ui.graphics.Color
        get() = when (this) {
            MINT -> androidx.compose.ui.graphics.Color(0xFFC8F36A)
            BLUE -> androidx.compose.ui.graphics.Color(0xFF81D4FA)
            PURPLE -> androidx.compose.ui.graphics.Color(0xFFD0B1FF)
            ORANGE -> androidx.compose.ui.graphics.Color(0xFFFFB77A)
        }
}

data class ThemeOptions(
    val mode: AppThemeMode = AppThemeMode.SYSTEM,
    val accent: AccentColor = AccentColor.MINT,
)

private val Context.themeDataStore by preferencesDataStore(name = "theme_preferences")

class ThemePreferences(context: Context) {
    private val store = context.applicationContext.themeDataStore

    val options: Flow<ThemeOptions> = store.data.map { preferences ->
        ThemeOptions(
            mode = preferences[THEME_MODE]?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
                ?: AppThemeMode.SYSTEM,
            accent = AccentColor.entries.firstOrNull { it.key == preferences[ACCENT_COLOR] }
                ?: AccentColor.MINT,
        )
    }

    suspend fun setMode(mode: AppThemeMode) {
        store.edit { it[THEME_MODE] = mode.name }
    }

    suspend fun setAccent(accent: AccentColor) {
        store.edit { it[ACCENT_COLOR] = accent.key }
    }

    private companion object {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val ACCENT_COLOR = stringPreferencesKey("accent_color")
    }
}
