package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.ui.screens.NotificationSetting
import io.github.solarappshowcase.app.ui.screens.NotificationSettingsState
import org.junit.Assert.assertEquals
import org.junit.Test

/** Covers independent notification toggles and permission-result state transitions. */
class SettingsNotificationStateTest {

    @Test
    fun changingOneNotificationKeepsTheOtherSettingUnchanged() {
        val initial = NotificationSettingsState(
            notifyCriticalAlarm = false,
            notifyDailyRecord = true
        )

        assertEquals(
            NotificationSettingsState(notifyCriticalAlarm = true, notifyDailyRecord = true),
            initial.withSetting(NotificationSetting.CRITICAL_ALARM, enabled = true)
        )
        assertEquals(
            NotificationSettingsState(notifyCriticalAlarm = false, notifyDailyRecord = false),
            initial.withSetting(NotificationSetting.DAILY_RECORD, enabled = false)
        )
    }

    @Test
    fun permissionResultOnlyEnablesThePendingSettingWhenGranted() {
        val initial = NotificationSettingsState(
            notifyCriticalAlarm = false,
            notifyDailyRecord = false
        )

        assertEquals(
            initial,
            initial.afterPermissionResult(NotificationSetting.CRITICAL_ALARM, granted = false)
        )
        assertEquals(
            NotificationSettingsState(notifyCriticalAlarm = false, notifyDailyRecord = true),
            initial.afterPermissionResult(NotificationSetting.DAILY_RECORD, granted = true)
        )
        assertEquals(initial, initial.afterPermissionResult(setting = null, granted = true))
    }
}
