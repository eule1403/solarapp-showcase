package io.github.solarappshowcase.app.widget

import android.content.Context
import android.util.Log
import androidx.glance.appwidget.updateAll
import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.data.local.DemoSolarRepository
import io.github.solarappshowcase.app.util.AppSettingsManager
import io.github.solarappshowcase.app.util.SolarNotificationHelper
import io.github.solarappshowcase.app.util.TimeUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.time.ZonedDateTime

/** Shared single-flight fetch and cache merge for widget refresh work. */
object SolarWidgetUpdater {
    private const val TAG = "SolarWidgetUpdater"
    private val exceptionHandler = CoroutineExceptionHandler { _, throwable ->
        Log.w(TAG, "Widget update failed (${throwable.javaClass.simpleName})")
    }
    // INVARIANT: This updater-owned scope keeps a caller timeout from cancelling a shared network flight.
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO + exceptionHandler)
    private val singleFlight = WidgetSingleFlight<Unit>(scope)

    fun update(context: Context) {
        val appContext = context.applicationContext
        scope.launch { updateAll(appContext) }
    }

    suspend fun refresh(context: Context, includeExtendedData: Boolean, isManual: Boolean = false) {
        val appContext = context.applicationContext
        try {
            singleFlight.await(8_500L) {
                try {
                    performRefresh(appContext, includeExtendedData, allowNightRefresh = isManual)
                } finally {
                    updateAll(appContext)
                }
            }
        } finally {
            updateAll(appContext)
        }
    }

    suspend fun updateAll(context: Context) {
        val appContext = context.applicationContext
        try {
            SolarWidget().updateAll(appContext)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Widget render failed (${e.javaClass.simpleName})")
        }
    }

    private suspend fun performRefresh(context: Context, includeExtendedData: Boolean, allowNightRefresh: Boolean) {
        val repository = DemoSolarRepository
        val cache = SolarCacheManager(context)
        val settings = AppSettingsManager(context).settings.value
        val state = SolarWidgetLogic.refreshDashboard(
            isNight = !allowNightRefresh && SolarWidgetLogic.isNight(ZonedDateTime.now(TimeUtils.LONDON_ZONE)),
            loadCache = { cache.loadDashboard() },
            checkHealth = { true },
            fetchFastBatch = {
                repository.getDashboardData()
            },
        )
        if (state.fetched) {
            state.dashboard?.let { dashboard ->
                val history = cache.loadHistory()
                val notificationDashboard = SolarWidgetRefreshLogic.evaluateNotifications(
                    dashboard = dashboard,
                    notifyCriticalAlarm = settings.notifyCriticalAlarm,
                    fetchAlarmStatus = { dashboard },
                    onAlarmFetchFailure = { error ->
                        if (error is CancellationException) throw error
                        Log.w(TAG, "Alarm status refresh failed (${error.javaClass.simpleName})")
                    }
                ) { updatedDashboard, alarmFetched ->
                    SolarNotificationHelper.evaluate(
                        context, settings, updatedDashboard, history?.historyMonth.orEmpty(), alarmFetched
                    )
                }
                cache.saveDashboard(notificationDashboard)
            }
        }
    }

    class WidgetRefreshFailure(cause: Throwable?) : Exception(null, cause)
}
