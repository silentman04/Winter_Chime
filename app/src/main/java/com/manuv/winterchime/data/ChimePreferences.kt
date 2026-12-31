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

enum class OutputMode(val label: String) {
    SOUND("Sound"),
    SOUND_AND_HAPTIC("Sound + Vibrate"),
    HAPTIC_ONLY("Vibrate Only")
}

data class ChimeSettings(
    val intervalMinutes: Int = 60,
    val isCustomInterval: Boolean = false,
    val isActive: Boolean = false,
    val nextChimeEpochMs: Long = 0L,
    val chimeSound: ChimeSound = ChimeSound.WARM_BELL,
    val themeMode: ThemeMode = ThemeMode.DARK,
    val useDynamicColor: Boolean = true,
    val alignToClock: Boolean = false,
    val outputMode: OutputMode = OutputMode.SOUND,
    val quietHoursEnabled: Boolean = false,
    val quietStartMinuteOfDay: Int = 22 * 60,
    val quietEndMinuteOfDay: Int = 8 * 60,
    val isQuietSleeping: Boolean = false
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
        val ALIGN_TO_CLOCK = booleanPreferencesKey("align_to_clock")
        val OUTPUT_MODE = stringPreferencesKey("output_mode")
        val QUIET_HOURS_ENABLED = booleanPreferencesKey("quiet_hours_enabled")
        val QUIET_START_MIN = intPreferencesKey("quiet_start_minute_of_day")
        val QUIET_END_MIN = intPreferencesKey("quiet_end_minute_of_day")
        val IS_QUIET_SLEEPING = booleanPreferencesKey("is_quiet_sleeping")
    }

    val settingsFlow: Flow<ChimeSettings> = context.dataStore.data.map { prefs ->
        ChimeSettings(
            intervalMinutes = (prefs[Keys.INTERVAL_MINUTES] ?: 60).coerceIn(1, 23 * 60 + 59),
            isCustomInterval = prefs[Keys.IS_CUSTOM] ?: false,
            isActive = prefs[Keys.IS_ACTIVE] ?: false,
            nextChimeEpochMs = prefs[Keys.NEXT_CHIME_MS] ?: 0L,
            chimeSound = prefs[Keys.CHIME_SOUND]?.let {
                runCatching { ChimeSound.valueOf(it) }.getOrNull()
            } ?: ChimeSound.WARM_BELL,
            themeMode = prefs[Keys.THEME_MODE]?.let {
                runCatching { ThemeMode.valueOf(it) }.getOrNull()
            } ?: ThemeMode.DARK,
            useDynamicColor = prefs[Keys.USE_DYNAMIC_COLOR] ?: true,
            alignToClock = prefs[Keys.ALIGN_TO_CLOCK] ?: false,
            outputMode = prefs[Keys.OUTPUT_MODE]?.let {
                runCatching { OutputMode.valueOf(it) }.getOrNull()
            } ?: OutputMode.SOUND,
            quietHoursEnabled = prefs[Keys.QUIET_HOURS_ENABLED] ?: false,
            quietStartMinuteOfDay = (prefs[Keys.QUIET_START_MIN] ?: (22 * 60)).coerceIn(0, 24 * 60 - 1),
            quietEndMinuteOfDay = (prefs[Keys.QUIET_END_MIN] ?: (8 * 60)).coerceIn(0, 24 * 60 - 1),
            isQuietSleeping = prefs[Keys.IS_QUIET_SLEEPING] ?: false
        )
    }

    suspend fun getCurrent(): ChimeSettings = settingsFlow.first()

    suspend fun setInterval(minutes: Int, isCustom: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.INTERVAL_MINUTES] = minutes.coerceIn(1, 23 * 60 + 59)
            prefs[Keys.IS_CUSTOM] = isCustom
        }
    }

    suspend fun setActiveState(
        isActive: Boolean,
        nextChimeEpochMs: Long,
        isQuietSleeping: Boolean = false
    ) {
        context.dataStore.edit { prefs ->
            prefs[Keys.IS_ACTIVE] = isActive
            prefs[Keys.NEXT_CHIME_MS] = nextChimeEpochMs
            prefs[Keys.IS_QUIET_SLEEPING] = isQuietSleeping
        }
    }

    suspend fun setAlignToClock(align: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.ALIGN_TO_CLOCK] = align
        }
    }

    suspend fun setOutputMode(mode: OutputMode) {
        context.dataStore.edit { prefs ->
            prefs[Keys.OUTPUT_MODE] = mode.name
        }
    }

    suspend fun setQuietHoursEnabled(enabled: Boolean) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUIET_HOURS_ENABLED] = enabled
        }
    }

    suspend fun setQuietStartMinuteOfDay(minuteOfDay: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUIET_START_MIN] = minuteOfDay.coerceIn(0, 24 * 60 - 1)
        }
    }

    suspend fun setQuietEndMinuteOfDay(minuteOfDay: Int) {
        context.dataStore.edit { prefs ->
            prefs[Keys.QUIET_END_MIN] = minuteOfDay.coerceIn(0, 24 * 60 - 1)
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
