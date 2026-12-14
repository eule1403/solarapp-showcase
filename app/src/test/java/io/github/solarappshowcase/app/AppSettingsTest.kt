package io.github.solarappshowcase.app

import android.content.SharedPreferences
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.AppSettingsManager
import io.github.solarappshowcase.app.util.AppThemeMode
import org.junit.Assert.assertEquals
import org.junit.Test

class AppSettingsTest {

    @Test
    fun firstLaunchUsesDefaultsAndSavedSettingsReload() {
        val preferences = MemorySharedPreferences()
        val firstManager = AppSettingsManager(preferences)

        assertEquals(AppSettings.DEFAULT, firstManager.settings.value)

        val saved = AppSettings(
            electricityPriceEurPerKwh = 0.42,
            systemCostEur = 475.50,
            selfConsumptionPercent = 65,
            themeMode = AppThemeMode.DARK,
            notifyCriticalAlarm = false,
            notifyDailyRecord = false
        )
        firstManager.save(saved)

        assertEquals(saved, firstManager.settings.value)
        assertEquals(saved, AppSettingsManager(preferences).settings.value)
    }

    @Test
    fun unusuallyHighElectricityPriceCanBeSavedWithoutClamping() {
        val preferences = MemorySharedPreferences()
        val manager = AppSettingsManager(preferences)
        val highPrice = 100.01

        manager.save(manager.settings.value.copy(electricityPriceEurPerKwh = highPrice))

        assertEquals(highPrice, manager.settings.value.electricityPriceEurPerKwh, 0.0)
        assertEquals(
            highPrice,
            AppSettingsManager(preferences).settings.value.electricityPriceEurPerKwh,
            0.0
        )
    }

    @Test
    fun notificationSettingsAreEnabledByDefaultAndPersist() {
        val preferences = MemorySharedPreferences()
        val manager = AppSettingsManager(preferences)

        assertEquals(true, manager.settings.value.notifyCriticalAlarm)
        assertEquals(true, manager.settings.value.notifyDailyRecord)

        manager.save(
            manager.settings.value.copy(
                notifyCriticalAlarm = false,
                notifyDailyRecord = true
            )
        )

        val reloaded = AppSettingsManager(preferences).settings.value
        assertEquals(false, reloaded.notifyCriticalAlarm)
        assertEquals(true, reloaded.notifyDailyRecord)
    }

    @Test
    fun decimalParsingAcceptsCommaAndPointAndGuardsBadValues() {
        assertEquals(0.42, AppSettingsManager.parseDecimal("0,42", 0.38), 0.0)
        assertEquals(0.42, AppSettingsManager.parseDecimal("0.42", 0.38), 0.0)
        assertEquals(0.0, AppSettingsManager.parseDecimal("-2,5", 0.38), 0.0)
        assertEquals(0.38, AppSettingsManager.parseDecimal("ungültig", 0.38), 0.0)
        assertEquals(0.38, AppSettingsManager.parseDecimal("NaN", 0.38), 0.0)
        assertEquals(10.0, AppSettingsManager.parseDecimal("99", 0.38, maximum = 10.0), 0.0)
    }

    @Test
    fun savingClampsSettingsToSupportedRanges() {
        val manager = AppSettingsManager(MemorySharedPreferences())
        manager.save(
            AppSettings(
                electricityPriceEurPerKwh = -1.0,
                systemCostEur = 150_000.0,
                selfConsumptionPercent = 150,
                themeMode = AppThemeMode.LIGHT
            )
        )

        assertEquals(
            AppSettings(
                electricityPriceEurPerKwh = 0.0,
                systemCostEur = 100_000.0,
                selfConsumptionPercent = 100,
                themeMode = AppThemeMode.LIGHT
            ),
            manager.settings.value
        )
    }
}

private class MemorySharedPreferences : SharedPreferences {
    private val values = mutableMapOf<String, Any>()

    override fun getAll(): MutableMap<String, *> = values.toMutableMap()

    override fun getString(key: String?, defValue: String?): String? =
        values[key] as? String ?: defValue

    override fun getStringSet(key: String?, defValues: MutableSet<String>?): MutableSet<String>? =
        (values[key] as? Set<*>)?.filterIsInstance<String>()?.toMutableSet()
            ?: defValues?.toMutableSet()

    override fun getInt(key: String?, defValue: Int): Int = values[key] as? Int ?: defValue

    override fun getLong(key: String?, defValue: Long): Long = values[key] as? Long ?: defValue

    override fun getFloat(key: String?, defValue: Float): Float = values[key] as? Float ?: defValue

    override fun getBoolean(key: String?, defValue: Boolean): Boolean =
        values[key] as? Boolean ?: defValue

    override fun contains(key: String?): Boolean = values.containsKey(key)

    override fun edit(): SharedPreferences.Editor = MemoryEditor()

    override fun registerOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    override fun unregisterOnSharedPreferenceChangeListener(
        listener: SharedPreferences.OnSharedPreferenceChangeListener?
    ) = Unit

    private inner class MemoryEditor : SharedPreferences.Editor {
        private val pending = mutableMapOf<String, Any?>()
        private var clearRequested = false

        override fun putString(key: String?, value: String?): SharedPreferences.Editor =
            applyChange(key, value)

        override fun putStringSet(
            key: String?,
            values: MutableSet<String>?
        ): SharedPreferences.Editor = applyChange(key, values?.toMutableSet())

        override fun putInt(key: String?, value: Int): SharedPreferences.Editor =
            applyChange(key, value)

        override fun putLong(key: String?, value: Long): SharedPreferences.Editor =
            applyChange(key, value)

        override fun putFloat(key: String?, value: Float): SharedPreferences.Editor =
            applyChange(key, value)

        override fun putBoolean(key: String?, value: Boolean): SharedPreferences.Editor =
            applyChange(key, value)

        override fun remove(key: String?): SharedPreferences.Editor = applyChange(key, null)

        override fun clear(): SharedPreferences.Editor {
            clearRequested = true
            return this
        }

        override fun commit(): Boolean {
            synchronized(values) {
                if (clearRequested) values.clear()
                pending.forEach { (key, value) ->
                    if (value == null) values.remove(key) else values[key] = value
                }
            }
            return true
        }

        override fun apply() {
            commit()
        }

        private fun applyChange(key: String?, value: Any?): SharedPreferences.Editor {
            if (key != null) pending[key] = value
            return this
        }
    }
}
