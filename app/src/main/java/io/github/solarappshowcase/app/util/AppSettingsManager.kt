package io.github.solarappshowcase.app.util

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppThemeMode {
    SYSTEM,
    LIGHT,
    DARK
}

@Immutable
data class AppSettings(
    val electricityPriceEurPerKwh: Double = DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH,
    val systemCostEur: Double = DEFAULT_SYSTEM_COST_EUR,
    val selfConsumptionPercent: Int = DEFAULT_SELF_CONSUMPTION_PERCENT,
    val themeMode: AppThemeMode = AppThemeMode.SYSTEM,
    val notifyCriticalAlarm: Boolean = true,
    val notifyDailyRecord: Boolean = true
) {
    companion object {
        const val DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH = 0.38
        const val DEFAULT_SYSTEM_COST_EUR = 300.0
        const val DEFAULT_SELF_CONSUMPTION_PERCENT = 70

        val DEFAULT = AppSettings()
    }
}

class AppSettingsManager internal constructor(
    private val preferences: SharedPreferences
) {
    constructor(context: Context) : this(
        context.getSharedPreferences(PREFERENCES_NAME, Context.MODE_PRIVATE)
    )

    private val _settings = MutableStateFlow(readSettings())
    val settings: StateFlow<AppSettings> = _settings.asStateFlow()

    fun save(settings: AppSettings) {
        val sanitized = settings.sanitized()
        preferences.edit()
            .putString(KEY_ELECTRICITY_PRICE, sanitized.electricityPriceEurPerKwh.toString())
            .putString(KEY_SYSTEM_COST, sanitized.systemCostEur.toString())
            .putInt(KEY_SELF_CONSUMPTION, sanitized.selfConsumptionPercent)
            .putString(KEY_THEME_MODE, sanitized.themeMode.name)
            .putBoolean(KEY_NOTIFY_CRITICAL_ALARM, sanitized.notifyCriticalAlarm)
            .putBoolean(KEY_NOTIFY_DAILY_RECORD, sanitized.notifyDailyRecord)
            .apply()
        _settings.value = sanitized
    }

    fun resetToDefaults() = save(AppSettings.DEFAULT)

    private fun readSettings(): AppSettings = AppSettings(
        electricityPriceEurPerKwh = parseStoredDouble(
            preferences.getString(KEY_ELECTRICITY_PRICE, null),
            AppSettings.DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH,
            MAX_ELECTRICITY_PRICE
        ),
        systemCostEur = parseStoredDouble(
            preferences.getString(KEY_SYSTEM_COST, null),
            AppSettings.DEFAULT_SYSTEM_COST_EUR,
            MAX_SYSTEM_COST
        ),
        selfConsumptionPercent = preferences.getInt(
            KEY_SELF_CONSUMPTION,
            AppSettings.DEFAULT_SELF_CONSUMPTION_PERCENT
        ).coerceIn(0, 100),
        themeMode = preferences.getString(KEY_THEME_MODE, null)
            ?.let { runCatching { AppThemeMode.valueOf(it) }.getOrNull() }
            ?: AppThemeMode.SYSTEM,
        notifyCriticalAlarm = preferences.getBoolean(KEY_NOTIFY_CRITICAL_ALARM, true),
        notifyDailyRecord = preferences.getBoolean(KEY_NOTIFY_DAILY_RECORD, true)
    )

    private fun AppSettings.sanitized(): AppSettings = copy(
        electricityPriceEurPerKwh = electricityPriceEurPerKwh
            .takeIf(Double::isFinite)
            ?.coerceIn(0.0, MAX_ELECTRICITY_PRICE)
            ?: AppSettings.DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH,
        systemCostEur = systemCostEur
            .takeIf(Double::isFinite)
            ?.coerceIn(0.0, MAX_SYSTEM_COST)
            ?: AppSettings.DEFAULT_SYSTEM_COST_EUR,
        selfConsumptionPercent = selfConsumptionPercent.coerceIn(0, 100)
    )

    companion object {
        private const val PREFERENCES_NAME = "solarapp_showcase_settings"
        private const val KEY_ELECTRICITY_PRICE = "electricity_price_eur_per_kwh"
        private const val KEY_SYSTEM_COST = "system_cost_eur"
        private const val KEY_SELF_CONSUMPTION = "self_consumption_percent"
        private const val KEY_THEME_MODE = "theme_mode"
        private const val KEY_NOTIFY_CRITICAL_ALARM = "notify_critical_alarm"
        private const val KEY_NOTIFY_DAILY_RECORD = "notify_daily_record"
        private const val MAX_ELECTRICITY_PRICE = Double.MAX_VALUE
        private const val MAX_SYSTEM_COST = 100_000.0

        fun parseDecimal(
            input: String,
            fallback: Double,
            minimum: Double = 0.0,
            maximum: Double = MAX_SYSTEM_COST
        ): Double {
            val safeFallback = fallback.takeIf(Double::isFinite)?.coerceIn(minimum, maximum) ?: minimum
            val normalizedInput = input.trim()
            if (normalizedInput.count { it == ',' } > 1 ||
                (normalizedInput.contains(',') && normalizedInput.contains('.'))
            ) {
                return safeFallback
            }
            val parsed = normalizedInput.replace(',', '.').toDoubleOrNull()
                ?.takeIf(Double::isFinite)
                ?: return safeFallback
            return parsed.coerceIn(minimum, maximum)
        }

        private fun parseStoredDouble(
            value: String?,
            fallback: Double,
            maximum: Double
        ): Double = value?.toDoubleOrNull()
            ?.takeIf(Double::isFinite)
            ?.coerceIn(0.0, maximum)
            ?: fallback
    }
}
