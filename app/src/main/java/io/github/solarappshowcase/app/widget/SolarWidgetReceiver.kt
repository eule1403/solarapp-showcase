package io.github.solarappshowcase.app.widget

import android.appwidget.AppWidgetManager
import android.content.Context
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.updateAll
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.TimeUnit

class SolarWidgetReceiver : GlanceAppWidgetReceiver() {
    override val glanceAppWidget = SolarWidget()
    override fun onEnabled(context: Context) {
        super.onEnabled(context)
        enqueuePeriodicSync(context)
    }

    override fun onUpdate(context: Context, appWidgetManager: AppWidgetManager, appWidgetIds: IntArray) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        enqueuePeriodicSync(context)
        val appContext = context.applicationContext
        refreshScope.launch { SolarWidget().updateAll(appContext) }
    }

    override fun onDisabled(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(SolarWidgetWorker.PERIODIC_WORK_NAME)
        super.onDisabled(context)
    }

    private fun enqueuePeriodicSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<SolarWidgetWorker>(15, TimeUnit.MINUTES)
            .setInputData(workDataOf(SolarWidgetWorker.KEY_IS_MANUAL to false))
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            SolarWidgetWorker.PERIODIC_WORK_NAME,
            ExistingPeriodicWorkPolicy.UPDATE,
            request
        )
    }

    private companion object {
        val refreshScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    }
}
