package io.github.solarappshowcase.app.widget

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.os.SystemClock
import android.content.res.Configuration
import android.appwidget.AppWidgetManager
import android.widget.Toast
import androidx.compose.ui.graphics.Color
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.LocalContext
import androidx.glance.currentState
import androidx.glance.ColorFilter.Companion.tint
import androidx.glance.color.ColorProvider as DayNightColorProvider
import androidx.glance.LocalSize
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.action.ActionParameters
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetManager
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.ActionCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.provideContent
import androidx.glance.appwidget.state.getAppWidgetState
import androidx.glance.appwidget.state.updateAppWidgetState
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.appwidget.cornerRadius
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import androidx.glance.Image
import androidx.glance.ImageProvider
import androidx.glance.layout.ContentScale
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.OutOfQuotaPolicy
import androidx.work.WorkManager
import androidx.work.workDataOf
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.glance.state.GlanceStateDefinition
import androidx.glance.state.PreferencesGlanceStateDefinition
import io.github.solarappshowcase.app.R
import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.util.TimeUtils
import io.github.solarappshowcase.app.util.ThemePreference
import java.time.ZonedDateTime
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

private val cardDark = Color(0xFF1B2823)
private val cardLight = Color(0xFFF6FAF8)
private val tileDark = Color(0xFF253730)
private val tileLight = Color(0xFFE8F1EC)
private val textDark = Color(0xFFF1F5F3)
private val textLight = Color(0xFF141D1A)
private val secondaryDark = Color(0xFF9BB0A8)
private val secondaryLight = Color(0xFF5A6E66)
private val greenDark = Color(0xFF7AD9AA)
private val greenLight = Color(0xFF2D8A61)
private val sunDark = Color(0xFFF6C945)
private val sunLight = Color(0xFFE5A91A)
private fun adaptive(light: Color, dark: Color) = DayNightColorProvider(light, dark)
private val widgetAppIntent get() = Intent(android.content.Intent.ACTION_MAIN).setClassName("io.github.solarappshowcase.app", "io.github.solarappshowcase.app.MainActivity").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)

private val sparklineCache = SparklineBitmapCache()
private val progressCache = ProgressBitmapCache()
internal val KEY_REFRESH_STARTED_MS = longPreferencesKey("refresh_started_elapsed_ms")
internal val KEY_RENDER_NONCE = longPreferencesKey("render_nonce")

private data class WidgetRenderData(
    val dashboard: SolarDashboardData,
    val sparkline: Bitmap,
    val progressBitmaps: Map<Float, Bitmap>,
    val hasCache: Boolean,
    val extended: Boolean
)

class SolarWidget : GlanceAppWidget() {
    override val sizeMode = SizeMode.Exact
    override val stateDefinition: GlanceStateDefinition<*> = PreferencesGlanceStateDefinition
    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val isDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
        val initialState = loadWidgetRenderData(context, id, isDark)
        provideContent {
            val glancePrefs = currentState<Preferences>()
            val refreshStartedMs = glancePrefs[KEY_REFRESH_STARTED_MS] ?: 0L
            val renderNonce = glancePrefs[KEY_RENDER_NONCE] ?: 0L
            val currentDark = context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK == Configuration.UI_MODE_NIGHT_YES
            val renderData by produceState(initialState, renderNonce, currentDark, refreshStartedMs) {
                value = loadWidgetRenderData(context, id, currentDark)
            }
            provideSolarContent(
                renderData.dashboard,
                renderData.sparkline,
                renderData.progressBitmaps,
                renderData.hasCache,
                renderData.extended,
                isRefreshActive(refreshStartedMs, SystemClock.elapsedRealtime())
            )
        }
    }
}

private suspend fun loadWidgetRenderData(context: Context, id: GlanceId, isDark: Boolean): WidgetRenderData = withContext(Dispatchers.IO) {
    val cached = SolarCacheManager(context).loadDashboard()
    val dashboard = cached ?: SolarDashboardData()
    val extended = ThemePreference(context).isExtendedDataEnabled()
    val manager = GlanceAppWidgetManager(context)
    val appWidgetId = manager.getAppWidgetId(id)
    val options = AppWidgetManager.getInstance(context).getAppWidgetOptions(appWidgetId)
    val count = visibleBentoTileCount(extended)
    val widgetWidths = manager.getAppWidgetSizes(id).map { it.width.value }
        .ifEmpty { listOf(options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 180).toFloat().coerceAtLeast(180f)) }
    val density = context.resources.displayMetrics.density
    val progress = progressFraction(dashboard.yieldDay)
    val sparkline = sparklineCache.getOrCreate(dashboard.curveActual, 600, 200, isDark)
    val progressBitmaps = widgetWidths.associateWith { widgetWidth ->
        val tileWidth = computeTileInnerWidthDp(widgetWidth, count)
        val (progressWidthPx, progressHeightPx) = progressBitmapSize(tileWidth, density)
        progressCache.getOrCreate(progressWidthPx, progressHeightPx, isDark, progress)
    }
    WidgetRenderData(dashboard, sparkline, progressBitmaps, cached != null, extended)
}

internal suspend fun syncWidgetStateAndUpdate(context: Context, refreshStartedElapsedMs: Long? = null) {
    val appContext = context.applicationContext
    val glanceIds = GlanceAppWidgetManager(appContext).getGlanceIds(SolarWidget::class.java)
    for (glanceId in glanceIds) {
        updateAppWidgetState(appContext, glanceId) { prefs ->
            if (refreshStartedElapsedMs != null) prefs[KEY_REFRESH_STARTED_MS] = refreshStartedElapsedMs
            prefs[KEY_RENDER_NONCE] = nextRenderNonce(prefs[KEY_RENDER_NONCE])
        }
        SolarWidget().update(appContext, glanceId)
    }
}

@androidx.compose.runtime.Composable
private fun provideSolarContent(dashboard: SolarDashboardData, sparkline: Bitmap?, progressBitmaps: Map<Float, Bitmap>, hasCache: Boolean, extended: Boolean, refreshing: Boolean) {
    val context = LocalContext.current
    val localSize = LocalSize.current
    val (widthDp, heightDp) = resolveWidgetSize(localSize.width.value, localSize.height.value, 180f, 110f)
    val fontScale = context.resources.configuration.fontScale.coerceAtLeast(1f)
    val state = SolarWidgetLogic.displayState(dashboard, ZonedDateTime.now(TimeUtils.LONDON_ZONE))
    val compactDecision = compactLayoutDecision(widthDp, heightDp, fontScale, state.power, state.yieldDay)
    val sizeClass = widgetSizeClass(widthDp, heightDp)
    val tileInnerWidthDp = computeTileInnerWidthDp(widthDp, visibleBentoTileCount(extended))
    val progressBitmap = progressBitmaps.minByOrNull { (candidateWidth, _) -> kotlin.math.abs(candidateWidth - widthDp) }?.value
        ?: progressBitmaps.values.first()
    val backgroundColor = adaptive(cardLight, cardDark)
    val tileColor = adaptive(tileLight, tileDark)
    val primary = adaptive(textLight, textDark)
    val secondary = adaptive(secondaryLight, secondaryDark)
    val green = adaptive(greenLight, greenDark)
    val cardTap = if (sizeClass == WidgetSizeClass.Compact && compactDecision.mainTapOpensApp) {
        GlanceModifier.clickable(actionStartActivity(widgetAppIntent))
    } else GlanceModifier.clickable(actionRunCallback<SolarWidgetRefreshAction>())
    Column(
        modifier = GlanceModifier.fillMaxSize().background(backgroundColor).cornerRadius(28.dp)
            .then(cardTap)
            .padding(horizontal = 12.dp, vertical = 7.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically
    ) {
        if (!hasCache) {
            Text(widgetEmptyHint(false)!!, GlanceModifier.fillMaxWidth(), style = TextStyle(color = primary, fontSize = 16.sp, fontWeight = FontWeight.Medium))
        } else if (sizeClass == WidgetSizeClass.Compact) {
            CompactLayout(state.power, state.lastUpdated, compactDecision, primary, secondary, green, compactDecision.mainTapOpensApp)
        } else {
            DynamicLayout(dashboard, state, sizeClass, sparkline, progressBitmap, tileInnerWidthDp, primary, secondary, green, tileColor, widthDp, extended, refreshing)
        }
    }
}

@androidx.compose.runtime.Composable
private fun CompactLayout(power: String, updated: String, decision: CompactLayoutDecision, primary: ColorProvider,
    secondary: ColorProvider, green: ColorProvider, headerOpensApp: Boolean) {
    val headAction = if (headerOpensApp) GlanceModifier.clickable(actionStartActivity(widgetAppIntent)) else GlanceModifier
    if (decision.showHeader) {
        Row(GlanceModifier.fillMaxWidth().then(headAction), verticalAlignment = Alignment.Vertical.CenterVertically) {
            Image(ImageProvider(R.drawable.ic_widget_sun), "", GlanceModifier.width(16.dp).height(16.dp), colorFilter = tint(adaptive(sunLight, sunDark)))
            Spacer(GlanceModifier.width(5.dp))
            Text("SolarApp Showcase", style = TextStyle(color = primary, fontSize = 12.sp, fontWeight = FontWeight.Medium))
            Spacer(GlanceModifier.defaultWeight())
            Text(updated, style = TextStyle(color = secondary, fontSize = 12.sp))
        }
    }
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Column(GlanceModifier.defaultWeight(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            Text(power, GlanceModifier.then(if (decision.mainTapOpensApp) GlanceModifier.clickable(actionStartActivity(widgetAppIntent)) else GlanceModifier),
                style = TextStyle(color = primary, fontSize = decision.powerSp.sp, fontWeight = FontWeight.Bold))
            if (decision.visibleLines >= 2 && decision.yieldText != null) {
                Text(decision.yieldText, style = TextStyle(color = green, fontSize = 13.sp, fontWeight = FontWeight.Medium))
            }
        }
        if (decision.showOpenButton) {
            Box(GlanceModifier.width(48.dp).height(48.dp).background(adaptive(Color(0xFFCBEAD9), Color(0xFF9FE2BF)))
                .cornerRadius(24.dp).clickable(actionStartActivity(widgetAppIntent)), contentAlignment = Alignment.Center) {
                Image(ImageProvider(R.drawable.ic_widget_open), "SolarApp Showcase öffnen", GlanceModifier.width(22.dp).height(22.dp), colorFilter = tint(adaptive(Color(0xFF123828), Color(0xFF0D261B))))
            }
        }
    }
}

@androidx.compose.runtime.Composable
private fun DynamicLayout(dashboard: SolarDashboardData, state: SolarWidgetDisplayState, sizeClass: WidgetSizeClass,
    sparkline: Bitmap?, progressBitmap: Bitmap, tileInnerWidthDp: Float, primary: ColorProvider, secondary: ColorProvider, green: ColorProvider, tile: ColorProvider, widgetWidthDp: Float,
    extended: Boolean, refreshing: Boolean) {
    val fontScale = LocalContext.current.resources.configuration.fontScale
    val header = widgetHeaderDecision(widgetWidthDp, fontScale, sizeClass == WidgetSizeClass.Large)
    val night = SolarWidgetLogic.isNight(ZonedDateTime.now(TimeUtils.LONDON_ZONE))
    val cm = LocalContext.current.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
    val connected = cm.activeNetwork?.let { cm.getNetworkCapabilities(it)?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) } == true
    val status = when { refreshing -> "Aktualisiere…"; night -> "Nachtmodus"; !connected -> "Offline"; else -> "Aktiv" }
    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Image(ImageProvider(R.drawable.ic_widget_sun), "", GlanceModifier.width(16.dp).height(16.dp), colorFilter = tint(adaptive(sunLight, sunDark)))
        if (header.showTitleText) Text("SolarApp Showcase", style = TextStyle(color = primary, fontSize = 12.sp, fontWeight = FontWeight.Medium), maxLines = 1)
        if (header.showStatusPill) Text("• $status", GlanceModifier.background(tile).cornerRadius(12.dp).padding(horizontal = 6.dp, vertical = 3.dp), style = TextStyle(color = green, fontSize = 10.sp), maxLines = 1)
        Spacer(GlanceModifier.defaultWeight())
        Image(ImageProvider(R.drawable.ic_widget_refresh), "Aktualisieren", GlanceModifier.width(14.dp).height(14.dp), colorFilter = tint(green))
        if (header.showTimeText) Text(headerTimeText(widgetWidthDp, fontScale, refreshing, state.lastUpdated), style = TextStyle(color = if (refreshing) green else secondary, fontSize = 10.sp), maxLines = 1)
        Spacer(GlanceModifier.width(8.dp))
        Box(GlanceModifier.width(48.dp).height(48.dp).background(adaptive(Color(0xFFCBEAD9), Color(0xFF9FE2BF))).cornerRadius(24.dp)
            .clickable(actionStartActivity(widgetAppIntent)), contentAlignment = Alignment.Center) {
            Image(ImageProvider(R.drawable.ic_widget_open), "SolarApp Showcase öffnen", GlanceModifier.width(22.dp).height(22.dp), colorFilter = tint(adaptive(Color(0xFF123828), Color(0xFF0D261B))))
        }
    }
    Spacer(GlanceModifier.height(4.dp))
    Row(GlanceModifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.Vertical.CenterVertically) {
        Column(GlanceModifier.defaultWeight()) {
            Text(state.power, style = TextStyle(color = primary, fontSize = if (sizeClass == WidgetSizeClass.Large) 34.sp else 32.sp, fontWeight = FontWeight.Bold))
            if (sizeClass == WidgetSizeClass.Large) Text("Aktuelle Leistung", style = TextStyle(color = secondary, fontSize = 12.sp))
        }
        if (sparkline != null) Image(androidx.glance.ImageProvider(sparkline), "Tagesverlauf", GlanceModifier.defaultWeight().height(46.dp))
    }
    Spacer(GlanceModifier.height(5.dp))
    if (sizeClass == WidgetSizeClass.Large) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            val progress = progressFraction(dashboard.yieldDay)
            BentoTile(GlanceModifier.defaultWeight(), "Heute", SolarWidgetLogic.formatYield(dashboard.yieldDay), primary, secondary, tile, green,
                progress, progressBitmap, tileInnerWidthDp)
            Spacer(GlanceModifier.width(8.dp))
            BentoTile(GlanceModifier.defaultWeight(), "Peak", peakPowerW(dashboard.curveActual, dashboard.power)?.let { "${String.format(Locale.GERMANY, "%.0f", it)} W" } ?: "—", primary, secondary, tile, green)
            if (extended) {
                Spacer(GlanceModifier.width(8.dp))
                val voltage = dashboard.gridVoltage.lastOrNull()?.value
                val frequency = dashboard.gridFrequency.lastOrNull()?.value
                val grid = if (voltage?.isFinite() == true && frequency?.isFinite() == true) "${String.format(Locale.GERMANY, "%.0f", voltage)} V · ${String.format(Locale.GERMANY, "%.1f", frequency)} Hz" else "—"
                BentoTile(GlanceModifier.defaultWeight(), "Netz", grid, primary, secondary, tile, green)
            }
        }
    } else {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.Vertical.CenterVertically) {
            BentoTile(GlanceModifier.defaultWeight(), "Heute", SolarWidgetLogic.formatYield(dashboard.yieldDay), primary, secondary, tile, green)
            Spacer(GlanceModifier.width(8.dp))
            BentoTile(GlanceModifier.defaultWeight(), "Peak", peakPowerW(dashboard.curveActual, dashboard.power)?.let { "${String.format(Locale.GERMANY, "%.0f", it)} W" } ?: "—", primary, secondary, tile, green)
        }
    }
}

@androidx.compose.runtime.Composable
private fun BentoTile(modifier: GlanceModifier, label: String, value: String, primary: ColorProvider, secondary: ColorProvider, tile: ColorProvider, green: ColorProvider, progress: Float? = null, progressBitmap: Bitmap? = null, tileInnerWidthDp: Float = 0f) {
    Column(modifier.height(56.dp).background(tile).cornerRadius(16.dp).padding(horizontal = 10.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Vertical.CenterVertically) {
        Row(verticalAlignment = Alignment.Vertical.CenterVertically) {
            Text(label, style = TextStyle(color = secondary, fontSize = 10.sp))
            Spacer(GlanceModifier.defaultWeight())
            if (label == "Heute") Image(ImageProvider(R.drawable.ic_widget_solar_leaf), "", GlanceModifier.width(16.dp).height(16.dp), colorFilter = tint(green))
            if (label == "Netz") Image(ImageProvider(R.drawable.ic_widget_wave), "", GlanceModifier.width(16.dp).height(16.dp), colorFilter = tint(secondary))
        }
        val fontScale = LocalContext.current.resources.configuration.fontScale
        Text(value, style = TextStyle(color = primary, fontSize = tileValueFontSp(value, tileInnerWidthDp, fontScale).sp, fontWeight = FontWeight.Bold), maxLines = 1)
        if (progress != null && progressBitmap != null) Image(ImageProvider(progressBitmap), null,
            GlanceModifier.fillMaxWidth().height(4.dp), contentScale = ContentScale.FillBounds)
    }
}

@androidx.annotation.Keep
public class SolarWidgetRefreshAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        val app = context.applicationContext
        val connectivityManager = app.getSystemService(Context.CONNECTIVITY_SERVICE) as ConnectivityManager
        if (connectivityManager.restrictBackgroundStatus == ConnectivityManager.RESTRICT_BACKGROUND_STATUS_ENABLED) {
            showToast(app, "Datensparmodus aktiv")
            return
        }
        val prefs = app.getSharedPreferences(SolarWidgetWorker.PREFERENCES_NAME, Context.MODE_PRIVATE)
        val nowElapsedMs = SystemClock.elapsedRealtime()
        val glancePrefs = getAppWidgetState(app, PreferencesGlanceStateDefinition, glanceId)
        val refreshStartedElapsedMs = glancePrefs[KEY_REFRESH_STARTED_MS] ?: 0L
        val shouldEnqueue = synchronized(prefs) {
            val lastRefreshElapsedMs = prefs.getLong(SolarWidgetWorker.LAST_REFRESH_KEY, 0L)
            if (isManualRefreshBlocked(nowElapsedMs, lastRefreshElapsedMs, refreshStartedElapsedMs)) false else {
                prefs.edit()
                    .putLong(SolarWidgetWorker.LAST_REFRESH_KEY, nowElapsedMs)
                    .commit()
            }
        }
        if (!shouldEnqueue) return

        try {
            syncWidgetStateAndUpdate(app, refreshStartedElapsedMs = nowElapsedMs)
        } catch (e: Exception) {
            if (e is CancellationException) throw e
        }
        val request = OneTimeWorkRequestBuilder<SolarWidgetWorker>()
            .setExpedited(OutOfQuotaPolicy.RUN_AS_NON_EXPEDITED_WORK_REQUEST)
            .setInputData(workDataOf(SolarWidgetWorker.KEY_IS_MANUAL to true))
            .build()
        WorkManager.getInstance(app).enqueueUniqueWork(
            SolarWidgetWorker.MANUAL_WORK_NAME,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    private suspend fun showToast(context: Context, message: String) = withContext(Dispatchers.Main) {
        Toast.makeText(context.applicationContext, message, Toast.LENGTH_SHORT).show()
    }
}
