package io.github.solarappshowcase.app.util

import android.content.Context
import android.content.SharedPreferences

class ThemePreference(context: Context) {
    private val prefs: SharedPreferences =
        context.getSharedPreferences("solarapp_showcase_theme_prefs", Context.MODE_PRIVATE)

    fun darkModeOverride(): Boolean? {
        return if (prefs.contains(KEY_IS_DARK_MODE)) prefs.getBoolean(KEY_IS_DARK_MODE, true) else null
    }

    fun setDarkMode(isDark: Boolean?) {
        prefs.edit().apply {
            if (isDark == null) remove(KEY_IS_DARK_MODE) else putBoolean(KEY_IS_DARK_MODE, isDark)
        }.apply()
    }

    fun isHapticFeedbackEnabled(): Boolean = prefs.getBoolean(KEY_HAPTIC_FEEDBACK_ENABLED, true)

    fun setHapticFeedbackEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_HAPTIC_FEEDBACK_ENABLED, enabled).apply()
    }

    fun isExtendedDataEnabled(): Boolean = prefs.getBoolean(KEY_SHOW_EXTENDED_DATA, false)

    fun setExtendedDataEnabled(enabled: Boolean) {
        prefs.edit().putBoolean(KEY_SHOW_EXTENDED_DATA, enabled).apply()
    }

    private companion object {
        const val KEY_IS_DARK_MODE = "is_dark_mode"
        const val KEY_HAPTIC_FEEDBACK_ENABLED = "haptic_feedback_enabled"
        const val KEY_SHOW_EXTENDED_DATA = "show_extended_data"
    }
}
