package io.github.solarappshowcase.app.widget

import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import java.util.concurrent.CancellationException

object SolarWidgetRefreshLogic {
    suspend fun evaluateNotifications(
        dashboard: SolarDashboardData,
        notifyCriticalAlarm: Boolean,
        fetchAlarmStatus: suspend () -> SolarDashboardData,
        onAlarmFetchFailure: (Exception) -> Unit = {},
        evaluate: (SolarDashboardData, Boolean) -> Unit
    ): SolarDashboardData {
        val alarmStatus = if (notifyCriticalAlarm) {
            try {
                fetchAlarmStatus()
            } catch (exception: Exception) {
                if (exception is CancellationException) throw exception
                onAlarmFetchFailure(exception)
                null
            }
        } else {
            null
        }
        val notificationDashboard = alarmStatus?.let {
            dashboard.copy(
                systemStatusCode = it.systemStatusCode,
                systemStatusTimestampMillis = it.systemStatusTimestampMillis,
                alarmTimestampMs = it.alarmTimestampMs
            )
        } ?: dashboard

        evaluate(notificationDashboard, alarmStatus != null)
        return notificationDashboard
    }
}
