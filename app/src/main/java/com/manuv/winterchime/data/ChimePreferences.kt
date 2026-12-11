package com.manuv.winterchime.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.dataStore: DataStore<Preferences> by preferencesDataStore(name = "winter_chime_prefs")

enum class ChimeSound(val displayName: String, val subtitle: String) {
    WARM_BELL("Warm Bell", "Soft C5 → E5"),
    SOFT_MARIMBA("Soft Marimba", "Cozy G4 → D5"),
    WINTER_FROST("Winter Frost", "Airy E5 → B5")
}

enum class ThemeMode(val label: String) {
    DARK("Dark"),
    LIGHT("Light"),
    SYSTEM("Auto")
}

data class ChimeSettings(
    val intervalMinutes: Int = 60,
    val isCustomInterval: Boolean = false,
    val isActive: Boolean = false,
    val nextChimeEpochMs: Long = 0L,
    val chimeSound: ChimeSound = ChimeSound.WARM_BELL,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = true
)

class ChimePreferences(private val context: Context) {

    private object Keys {
        val INTERVAL_MINUTES = intPreferencesKey("interval_minutes")
        val IS_CUSTOM = booleanPreferencesKey("is_custom_interval")
        val IS_ACTIVE = booleanPreferencesKey("is_active")
        val NEXT_CHIME_MS = longPreferencesKey("next_chime_epoch_ms")
        val CHIME_SOUND = stringPreferencesKey("chime_sound")
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val USE_DYNAMIC_COLOR = booleanPreferencesKey("use_dynamic_color")
    }

    val settingsFlow: Flow<ChimeSettings> = context.dataStore.data.map { prefs ->
        ChimeSettings(
            intervalMinutes = (prefs[Keys.INTERVAL_MINUTES] ?: 60).coerceIn(1, 24 * 60),
            isCustomInterval = prefs[Keys.IS_CUSTOM] ?: false,
            isActive = prefs[Keys.IS_ACTIVE] ?: false,
            nextChimeEpochMs = prefs[Keys.NEXT_CHIME_MS] ?: 0L,
            chimeSound = prefs[Keys.CHIME_SOUND]?.let {
                runCatching { ChimeSound.valueOf(it) }.getOrNull()
            } ?: ChimeSound.WARM_BELL,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true
        )
    }

    suspend fun getCurrent(): ChimeSettings = settingsFlow.first()

    suspend fun setInterval(minutes: Int, isCustom: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INTERVAL_MINUTES] = minutes.coerceIn(1, 24 * 60)
            prefs[Keys.IS_CUSTOM] = isCustom
        }
    }

    suspend fun setActiveState(isActive: Boolean, nextChimeEpochMs: Long) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_ACTIVE] = isActive
            prefs[Keys.NEXT_CHIME_MS] = nextChimeEpochMs
        }
    }

    suspend fun setChimeSound(sound: ChimeSound) {
        context.dataStore.edit { prefs ->
            prefs[Keys.CHIME_SOUND] = sound.name
        }
    }

    suspend fun cycleThemeMode(current: ThemeMode) {
        val next = when (current) {
            ThemeMode.DARK -> ThemeMode.LIGHT
            ThemeMode.LIGHT -> ThemeMode.SYSTEM
            ThemeMode.SYSTEM -> ThemeMode.DARK
        }
        context.dataStore.edit { prefs ->
            prefs[Keys.THEME_MODE] = next.name
        }
    }

    suspend fun toggleDynamicColor(current: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.USE_DYNAMIC_COLOR] = !current
        }
    }
}
