package io.github.solarappshowcase.app.util

import android.Manifest
import android.annotation.SuppressLint
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.StatusCatalog
import java.time.Instant
import java.time.LocalDate
import java.util.Locale

object SolarNotificationHelper {
    private const val TAG = "SolarNotification"
    private const val STATE_PREFERENCES = "solar_notification_state"
    private const val KEY_LAST_ALARM_CODE = "last_critical_alarm_code"
    private const val KEY_LAST_ALARM_TIMESTAMP = "last_critical_alarm_timestamp"
    private const val KEY_LAST_RECORD_DATE = "last_daily_record_date"
    private const val CRITICAL_CHANNEL_ID = "critical_system_alarm"
    private const val RECORD_CHANNEL_ID = "daily_yield_record"
    private const val CRITICAL_NOTIFICATION_ID = 19019
    private const val RECORD_NOTIFICATION_ID = 19020

    private val stateLock = Any()

    fun evaluate(
        context: Context,
        settings: AppSettings,
        dashboard: SolarDashboardData,
        historyMonth: List<DataPoint>,
        evaluateAlarm: Boolean
    ) {
        val appContext = context.applicationContext
        val preferences = appContext.getSharedPreferences(
            STATE_PREFERENCES,
            Context.MODE_PRIVATE
        )
        val now = Instant.now()

        synchronized(stateLock) {
            createNotificationChannels(appContext)
            if (evaluateAlarm) {
                val previousAlarm = if (preferences.contains(KEY_LAST_ALARM_CODE)) {
                    CriticalAlarmEvent(
                        code = preferences.getInt(KEY_LAST_ALARM_CODE, 0),
                        timestampMillis = if (preferences.contains(KEY_LAST_ALARM_TIMESTAMP)) {
                            preferences.getLong(KEY_LAST_ALARM_TIMESTAMP, 0L)
                        } else {
                            null
                        }
                    )
                } else {
                    null
                }
                val alarmEvaluation = SolarNotificationLogic.evaluateCriticalAlarm(
                    code = dashboard.systemStatusCode,
                    timestampMillis = dashboard.alarmTimestampMs,
                    previousState = previousAlarm,
                    enabled = settings.notifyCriticalAlarm
                )
                when {
                    alarmEvaluation.nextState == null && alarmEvaluation.stateChanged -> {
                        preferences.edit()
                            .remove(KEY_LAST_ALARM_CODE)
                            .remove(KEY_LAST_ALARM_TIMESTAMP)
                            .apply()
                    }
                    alarmEvaluation.stateChanged && !settings.notifyCriticalAlarm -> {
                        saveAlarmState(preferences, alarmEvaluation.nextState)
                    }
                    alarmEvaluation.shouldNotify &&
                        canPostNotifications(appContext) &&
                        postCriticalAlarm(appContext, dashboard.systemStatusCode) -> {
                        saveAlarmState(preferences, alarmEvaluation.nextState)
                    }
                }
            }

            if (!settings.notifyDailyRecord || !canPostNotifications(appContext)) return

            val today = now.atZone(TimeUtils.LONDON_ZONE).toLocalDate()
            val lastNotifiedDate = preferences.getString(KEY_LAST_RECORD_DATE, null)
                ?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            val todayYieldKwh = dashboard.yieldDay?.div(1000.0) ?: return
            val previousBestDayKwh = SolarNotificationLogic.previousBestDayKwh(historyMonth, now)
            if (SolarNotificationLogic.shouldNotifyDailyRecord(
                    todayYieldKwh = todayYieldKwh,
                    previousBestDayKwh = previousBestDayKwh,
                    lastNotifiedDate = lastNotifiedDate,
                    now = now
                ) && postDailyRecord(appContext, todayYieldKwh)
            ) {
                preferences.edit().putString(KEY_LAST_RECORD_DATE, today.toString()).apply()
            }
        }
    }

    private fun saveAlarmState(
        preferences: android.content.SharedPreferences,
        state: CriticalAlarmEvent?
    ) {
        if (state == null) return
        val editor = preferences.edit().putInt(KEY_LAST_ALARM_CODE, state.code)
        if (state.timestampMillis == null) {
            editor.remove(KEY_LAST_ALARM_TIMESTAMP)
        } else {
            editor.putLong(KEY_LAST_ALARM_TIMESTAMP, state.timestampMillis)
        }
        editor.apply()
    }

    private fun createNotificationChannels(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(NotificationManager::class.java)
        manager.createNotificationChannels(
            listOf(
                NotificationChannel(
                    CRITICAL_CHANNEL_ID,
                    "Kritische System-Alarme",
                    NotificationManager.IMPORTANCE_HIGH
                ).apply {
                    description = "Meldet kritische Störungen der Solar-Anlage."
                },
                NotificationChannel(
                    RECORD_CHANNEL_ID,
                    "Tagesrekorde",
                    NotificationManager.IMPORTANCE_DEFAULT
                ).apply {
                    description = "Meldet neue persönliche Ertragsrekorde."
                }
            )
        )
    }

    private fun canPostNotifications(context: Context): Boolean {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            return false
        }
        return NotificationManagerCompat.from(context).areNotificationsEnabled()
    }

    @SuppressLint("MissingPermission")
    private fun postCriticalAlarm(context: Context, code: Int?): Boolean {
        if (code == null) return false
        val statusKey = SystemStatus.codeToStatusKey(code)
        val status = StatusCatalog.lookup(statusKey)
        return post(context, CRITICAL_CHANNEL_ID, CRITICAL_NOTIFICATION_ID) {
            setContentTitle("Kritischer System-Alarm")
            setContentText(status.title)
            setStyle(NotificationCompat.BigTextStyle().bigText(status.description))
            priority = NotificationCompat.PRIORITY_HIGH
        }
    }

    @SuppressLint("MissingPermission")
    private fun postDailyRecord(context: Context, todayYieldKwh: Double): Boolean {
        val formattedYield = String.format(Locale.GERMANY, "%.2f kWh", todayYieldKwh)
        return post(context, RECORD_CHANNEL_ID, RECORD_NOTIFICATION_ID) {
            setContentTitle("Neuer Tagesrekord")
            setContentText("Heute bereits $formattedYield erzeugt.")
            priority = NotificationCompat.PRIORITY_DEFAULT
        }
    }

    @SuppressLint("MissingPermission")
    private fun post(
        context: Context,
        channelId: String,
        notificationId: Int,
        configure: NotificationCompat.Builder.() -> Unit
    ): Boolean = try {
        val builder = NotificationCompat.Builder(context, channelId)
            .setSmallIcon(android.R.drawable.ic_dialog_info)
            .setAutoCancel(true)
            .apply(configure)
        NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        true
    } catch (_: SecurityException) {
        Log.w(TAG, "Notification permission is unavailable.")
        false
    }
}
