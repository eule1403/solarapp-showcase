package io.github.solarappshowcase.app.widget

import android.content.Context
import android.os.SystemClock
import android.widget.Toast
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.state.PreferencesGlanceStateDefinition
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import io.github.solarappshowcase.app.util.ThemePreference
import io.github.solarappshowcase.app.util.TimeUtils
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout

/** Executes scheduled and user-requested widget refreshes through the shared cache updater. */
@androidx.annotation.Keep
public class SolarWidgetWorker(appContext: Context, params: WorkerParameters) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val isManual = inputData.getBoolean(KEY_IS_MANUAL, false)
        val isNight = !isManual && SolarWidgetLogic.isNight(ZonedDateTime.now(TimeUtils.LONDON_ZONE))
        if (shouldSkipPeriodicSync(isManual, isNight)) {
            return Result.success()
        }

        val appContext = applicationContext
        try {
            val savedRefreshStart = if (isManual) {
                val manager = androidx.glance.appwidget.GlanceAppWidgetManager(appContext)
                manager.getGlanceIds(SolarWidget::class.java).mapNotNull { glanceId ->
                    getAppWidgetState(appContext, PreferencesGlanceStateDefinition, glanceId)[KEY_REFRESH_STARTED_MS]
                }.maxOrNull() ?: 0L
            } else 0L
            val refreshStartMs = savedRefreshStart.takeIf { it > 0L } ?: SystemClock.elapsedRealtime()
            val includeExtended = ThemePreference(appContext).isExtendedDataEnabled()
            withTimeout(8_500L) {
                SolarWidgetUpdater.refresh(appContext, includeExtended, isManual = isManual)
            }
            if (isManual) {
                val remaining = 600L - (SystemClock.elapsedRealtime() - refreshStartMs)
                if (remaining > 0L) delay(remaining)
            }
        } catch (e: TimeoutCancellationException) {
            if (isManual) showErrorToast("Timeout during refresh")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (isManual) showErrorToast("Demo refresh error")
        } finally {
            withContext(NonCancellable) {
                syncWidgetStateAndUpdate(
                    appContext,
                    refreshStartedElapsedMs = if (shouldResetRefreshTimestampOnFinish(isManual)) 0L else null
                )
            }
        }
        return Result.success()
    }

    private suspend fun showErrorToast(message: String) {
        withContext(NonCancellable + Dispatchers.Main) {
            Toast.makeText(applicationContext, message, Toast.LENGTH_SHORT).show()
        }
    }

    public companion object {
        const val KEY_IS_MANUAL = "is_manual"
        const val PERIODIC_WORK_NAME = "solar_widget_periodic_sync"
        const val MANUAL_WORK_NAME = "solar_widget_manual_refresh"
        const val PREFERENCES_NAME = "solar_widget_preferences"
        const val LAST_REFRESH_KEY = "lastRefreshElapsedMs"
    }
}
