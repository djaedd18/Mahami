package com.example.util

import android.content.Context
import com.example.model.AppThemeMode

class ThemePreferences(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(
        PREFS_NAME,
        Context.MODE_PRIVATE
    )

    fun loadThemeMode(): AppThemeMode {
        val raw = prefs.getString(KEY_THEME_MODE, AppThemeMode.SYSTEM.name)
        return AppThemeMode.entries.firstOrNull { it.name == raw } ?: AppThemeMode.SYSTEM
    }

    fun saveThemeMode(mode: AppThemeMode) {
        prefs.edit().putString(KEY_THEME_MODE, mode.name).apply()
    }

    fun saveDigestCache(
        morningEnabled: Boolean,
        morningHour: Int,
        morningMinute: Int,
        eveningEnabled: Boolean,
        eveningHour: Int,
        eveningMinute: Int,
        autoSnoozeMinutes: Int,
        soundEnabled: Boolean,
        vibrationEnabled: Boolean
    ) {
        prefs.edit()
            .putBoolean(KEY_MORNING_ENABLED, morningEnabled)
            .putInt(KEY_MORNING_HOUR, morningHour)
            .putInt(KEY_MORNING_MINUTE, morningMinute)
            .putBoolean(KEY_EVENING_ENABLED, eveningEnabled)
            .putInt(KEY_EVENING_HOUR, eveningHour)
            .putInt(KEY_EVENING_MINUTE, eveningMinute)
            .putInt(KEY_AUTO_SNOOZE, autoSnoozeMinutes)
            .putBoolean(KEY_SOUND_ENABLED, soundEnabled)
            .putBoolean(KEY_VIBRATION_ENABLED, vibrationEnabled)
            .apply()
    }

    fun getMorningDigestConfig(): Triple<Boolean, Int, Int> = Triple(
        prefs.getBoolean(KEY_MORNING_ENABLED, true),
        prefs.getInt(KEY_MORNING_HOUR, 8),
        prefs.getInt(KEY_MORNING_MINUTE, 0)
    )

    fun getEveningReviewConfig(): Triple<Boolean, Int, Int> = Triple(
        prefs.getBoolean(KEY_EVENING_ENABLED, true),
        prefs.getInt(KEY_EVENING_HOUR, 21),
        prefs.getInt(KEY_EVENING_MINUTE, 0)
    )

    fun getAutoSnoozeMinutes(): Int = prefs.getInt(KEY_AUTO_SNOOZE, 30)
    fun isSoundEnabled(): Boolean = prefs.getBoolean(KEY_SOUND_ENABLED, true)
    fun isVibrationEnabled(): Boolean = prefs.getBoolean(KEY_VIBRATION_ENABLED, true)

    companion object {
        private const val PREFS_NAME = "injaz_preferences"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_MORNING_ENABLED = "morning_enabled"
        private const val KEY_MORNING_HOUR = "morning_hour"
        private const val KEY_MORNING_MINUTE = "morning_minute"
        private const val KEY_EVENING_ENABLED = "evening_enabled"
        private const val KEY_EVENING_HOUR = "evening_hour"
        private const val KEY_EVENING_MINUTE = "evening_minute"
        private const val KEY_AUTO_SNOOZE = "auto_snooze"
        private const val KEY_SOUND_ENABLED = "sound_enabled"
        private const val KEY_VIBRATION_ENABLED = "vibration_enabled"
    }
}
