package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.util.CriticalAlarmEvent
import io.github.solarappshowcase.app.util.SolarNotificationLogic
import io.github.solarappshowcase.app.widget.SolarWidgetRefreshLogic
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class SolarWidgetRefreshTest {
    @Test
    fun newCriticalAlarmInBackgroundTriggersOneNotification() = runBlocking {
        var notificationCount = 0
        var previousState: CriticalAlarmEvent? = null

        SolarWidgetRefreshLogic.evaluateNotifications(
            dashboard = SolarDashboardData(),
            notifyCriticalAlarm = true,
            fetchAlarmStatus = { SolarDashboardData(systemStatusCode = 30, alarmTimestampMs = 1_000L) },
            evaluate = { dashboard, evaluateAlarm ->
                assertTrue(evaluateAlarm)
                val result = SolarNotificationLogic.evaluateCriticalAlarm(
                    dashboard.systemStatusCode,
                    dashboard.alarmTimestampMs,
                    previousState,
                    enabled = true
                )
                if (result.shouldNotify) notificationCount++
                previousState = result.nextState
            }
        )

        assertEquals(1, notificationCount)
    }

    @Test
    fun unchangedCriticalAlarmDoesNotNotifyAgainOnNextWidgetRefresh() = runBlocking {
        var notificationCount = 0
        var previousState: CriticalAlarmEvent? = null
        val dashboard = SolarDashboardData()
        var alarmTimestamp = 1_000L
        val evaluate: (SolarDashboardData, Boolean) -> Unit = { updatedDashboard, evaluateAlarm ->
            assertTrue(evaluateAlarm)
            val result = SolarNotificationLogic.evaluateCriticalAlarm(
                updatedDashboard.systemStatusCode,
                updatedDashboard.alarmTimestampMs,
                previousState,
                enabled = true
            )
            if (result.shouldNotify) notificationCount++
            previousState = result.nextState
        }

        repeat(2) {
            SolarWidgetRefreshLogic.evaluateNotifications(
                dashboard = dashboard,
                notifyCriticalAlarm = true,
                fetchAlarmStatus = {
                    SolarDashboardData(
                        systemStatusCode = 30,
                        alarmTimestampMs = alarmTimestamp.also { alarmTimestamp += 1_000L }
                    )
                },
                evaluate = evaluate
            )
        }

        assertEquals(1, notificationCount)
    }

    @Test
    fun alarmQueryFailureStillEvaluatesDailyRecordAndAllowsWidgetUpdate() = runBlocking {
        val dashboard = SolarDashboardData(yieldDay = 1_200.0)
        var dailyRecordChecks = 0
        var widgetUpdates = 0
        var alarmErrors = 0

        val result = SolarWidgetRefreshLogic.evaluateNotifications(
            dashboard = dashboard,
            notifyCriticalAlarm = true,
            fetchAlarmStatus = { throw IllegalStateException("network failure") },
            onAlarmFetchFailure = { alarmErrors++ },
            evaluate = { evaluatedDashboard, evaluateAlarm ->
                assertSame(dashboard, evaluatedDashboard)
                assertFalse(evaluateAlarm)
                dailyRecordChecks++
            }
        )
        widgetUpdates++

        assertSame(dashboard, result)
        assertEquals(1, alarmErrors)
        assertEquals(1, dailyRecordChecks)
        assertEquals(1, widgetUpdates)
    }

    @Test
    fun disabledCriticalAlarmSkipsQueryAndAlarmNotification() = runBlocking {
        var alarmQueries = 0
        var alarmNotifications = 0
        var dailyRecordChecks = 0

        SolarWidgetRefreshLogic.evaluateNotifications(
            dashboard = SolarDashboardData(yieldDay = 1_200.0),
            notifyCriticalAlarm = false,
            fetchAlarmStatus = {
                alarmQueries++
                SolarDashboardData(systemStatusCode = 30)
            },
            evaluate = { _, evaluateAlarm ->
                if (evaluateAlarm) alarmNotifications++
                dailyRecordChecks++
            }
        )

        assertEquals(0, alarmQueries)
        assertEquals(0, alarmNotifications)
        assertEquals(1, dailyRecordChecks)
    }

    @Test
    fun alarmFetchFailureKeepsCachedAlarmFieldsAndStillEvaluatesDailyRecord() = runBlocking {
        val dashboard = SolarDashboardData(systemStatusCode = 23, alarmTimestampMs = 800L)
        var evaluatedDashboard: SolarDashboardData? = null
        var evaluateAlarm = true

        val result = SolarWidgetRefreshLogic.evaluateNotifications(
            dashboard = dashboard,
            notifyCriticalAlarm = true,
            fetchAlarmStatus = { throw IllegalStateException("offline") },
            evaluate = { updatedDashboard, shouldEvaluateAlarm ->
                evaluatedDashboard = updatedDashboard
                evaluateAlarm = shouldEvaluateAlarm
            }
        )

        assertSame(dashboard, result)
        assertSame(dashboard, evaluatedDashboard)
        assertFalse(evaluateAlarm)
    }

    @Test
    fun alarmFetchCancellationIsRethrown() = runBlocking {
        val result = runCatching {
            SolarWidgetRefreshLogic.evaluateNotifications(
                dashboard = SolarDashboardData(),
                notifyCriticalAlarm = true,
                fetchAlarmStatus = {
                    withTimeout(1L) { delay(100L) }
                    SolarDashboardData()
                },
                evaluate = { _, _ -> }
            )
        }

        assertTrue(result.exceptionOrNull() is TimeoutCancellationException)
    }
}
