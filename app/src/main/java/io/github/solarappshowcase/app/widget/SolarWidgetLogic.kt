package io.github.solarappshowcase.app.widget

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.LinearGradient
import android.graphics.Shader
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.util.TimeUtils
import java.time.Instant
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.withTimeout

enum class WidgetSizeClass { Compact, Medium, Large }

data class CompactLayoutDecision(
    val showOpenButton: Boolean,
    val showHeader: Boolean,
    val visibleLines: Int,
    val powerSp: Int,
    val availableWidthDp: Float,
    val yieldText: String?
) {
    val mainTapOpensApp: Boolean get() = !showOpenButton && !showHeader
}

data class SolarWidgetDisplayState(
    val power: String,
    val yieldDay: String,
    val lastUpdated: String
)

data class SolarWidgetRefreshResult(val dashboard: SolarDashboardData?, val fetched: Boolean)

private const val COMPACT_WIDTH_THRESHOLD_DP = 170f
internal const val WIDGET_REFRESH_COOLDOWN_MS = 15_000L
internal const val REFRESH_ACTIVE_MS = 30_000L
internal const val WIDGET_EMPTY_HINT = "Tippen zum Aktualisieren"

internal fun isRefreshActive(refreshStartedElapsedMs: Long, nowElapsedMs: Long): Boolean =
    refreshStartedElapsedMs > 0L && nowElapsedMs >= refreshStartedElapsedMs && nowElapsedMs - refreshStartedElapsedMs < REFRESH_ACTIVE_MS
internal fun isManualRefreshBlocked(nowElapsedMs: Long, lastRefreshElapsedMs: Long, refreshStartedElapsedMs: Long): Boolean {
    val elapsedSinceRefresh = nowElapsedMs - lastRefreshElapsedMs
    val cooldownActive = lastRefreshElapsedMs > 0L && elapsedSinceRefresh in 0L until WIDGET_REFRESH_COOLDOWN_MS
    return cooldownActive || isRefreshActive(refreshStartedElapsedMs, nowElapsedMs)
}
internal fun nextRenderNonce(currentNonce: Long?): Long = (currentNonce ?: 0L) + 1L

internal fun visibleBentoTileCount(isExtendedSettingsEnabled: Boolean): Int = if (isExtendedSettingsEnabled) 3 else 2
internal data class WidgetHeaderDecision(val showTitleText: Boolean, val showTimeText: Boolean, val compactTime: Boolean, val showStatusPill: Boolean)
internal fun widgetHeaderDecision(widthDp: Float, fontScale: Float, large: Boolean): WidgetHeaderDecision {
    val available = (widthDp - 24f - 48f - 18f - 8f - 14f - 8f).coerceAtLeast(0f)
    val titleWidth = estimateTextWidthDp("SolarApp Showcase", 12, fontScale)
    val timeWidth = estimateTextWidthDp("Aktualisiert 12:34", 10, fontScale)
    val shortWidth = estimateTextWidthDp("12:34", 10, fontScale)
    val titleFits = titleWidth + 8f + 14f <= available
    val timeFits = titleWidth + 8f + timeWidth <= available
    val shortFits = titleWidth + 8f + shortWidth <= available
    val pillWidth = estimateTextWidthDp("• Nachtmodus", 10, fontScale) + 12f
    return WidgetHeaderDecision(titleFits, timeFits || shortFits, !timeFits && shortFits,
        large && titleFits && shortFits && titleWidth + 8f + shortWidth + 8f + pillWidth <= available)
}
internal fun widgetEmptyHint(hasCache: Boolean): String? = if (hasCache) null else WIDGET_EMPTY_HINT
internal fun headerTimeText(widthDp: Float, fontScale: Float, refreshing: Boolean, time: String): String = when {
    refreshing -> "Aktualisiere…"
    widthDp < 340f || fontScale > 1.05f -> time
    else -> "Aktualisiert $time"
}
internal fun tileValueFontSp(text: String, availableTileWidthDp: Float, fontScale: Float): Int =
    listOf(16, 14, 12).firstOrNull { estimateTextWidthDp(text, it, fontScale) <= availableTileWidthDp } ?: 12
internal fun progressFraction(todayYieldWh: Double?): Float = when {
    todayYieldWh == null || !todayYieldWh.isFinite() || todayYieldWh <= 0.0 -> 0f
    else -> (todayYieldWh / 1000.0).toFloat().coerceIn(0.08f, 1f)
}
internal fun smoothSeries(values: List<Double>): List<Double> {
    val finite = values.filter(Double::isFinite)
    if (finite.size < 3) return finite
    return finite.mapIndexed { index, value ->
        val from = (index - 1).coerceAtLeast(0)
        val to = (index + 1).coerceAtMost(finite.lastIndex)
        finite.subList(from, to + 1).average()
    }
}
internal fun capSparklineDimensions(width: Int, height: Int): Pair<Int, Int> = width.coerceIn(1, 600) to height.coerceIn(1, 200)
internal fun sparklineHash(points: List<DataPoint>, width: Int, height: Int, isDark: Boolean): Int =
    31 * (31 * sparklinePoints(points).hashCode() + 31 * capSparklineDimensions(width, height).hashCode()) + isDark.hashCode()

internal data class SparkPoint(val x: Float, val y: Float)
internal data class BezierSegment(val cp1: SparkPoint, val cp2: SparkPoint, val end: SparkPoint)
internal fun sparklinePoints(values: List<Double>, width: Int, height: Int, isDark: Boolean): List<SparkPoint> {
    val finite = smoothSeries(values)
    if (finite.isEmpty()) return emptyList()
    val (w, h) = capSparklineDimensions(width, height)
    val inset = 6f
    val bottom = (h - inset).coerceAtLeast(inset)
    val top = inset
    val maxValue = max(10f, finite.maxOrNull()!!.toFloat())
    return finite.mapIndexed { index, value ->
        val x = inset + index * ((w - 2f * inset).coerceAtLeast(0f)) / (finite.lastIndex.coerceAtLeast(1))
        val y = (bottom - (value.toFloat().coerceAtLeast(0f) / maxValue) * (bottom - top)).coerceIn(top, bottom)
        SparkPoint(x, y)
    }
}
internal fun bezierSegments(points: List<SparkPoint>): List<BezierSegment> = points.zipWithNext().map { (a, b) ->
    val midX = (a.x + b.x) / 2f
    BezierSegment(SparkPoint(midX, a.y), SparkPoint(midX, b.y), b)
}
internal data class ProgressBitmapKey(val widthPx: Int, val heightPx: Int, val isDark: Boolean, val roundedPercent: Int)
internal fun progressBitmapKey(widthPx: Int, heightPx: Int, isDark: Boolean, fraction: Float): ProgressBitmapKey =
    ProgressBitmapKey(widthPx.coerceIn(1, 600), heightPx.coerceAtLeast(1), isDark, (fraction.coerceIn(0f, 1f) * 100f).roundToInt())
internal fun progressBitmapSize(tileInnerWidthDp: Float, density: Float): Pair<Int, Int> =
    (tileInnerWidthDp * density).roundToInt().coerceIn(1, 600) to (4f * density).roundToInt().coerceAtLeast(1)
internal fun computeTileInnerWidthDp(widgetWidthDp: Float, tileCount: Int): Float =
    ((widgetWidthDp - 24f - 8f * (tileCount - 1).coerceAtLeast(0)) / tileCount.coerceAtLeast(1) - 20f).coerceAtLeast(0f)

internal data class SolarWidgetLayout(val isCompact: Boolean, val yieldLabel: String)

internal fun solarWidgetLayoutForWidth(widthDp: Float): SolarWidgetLayout {
    val isCompact = widthDp < COMPACT_WIDTH_THRESHOLD_DP
    return SolarWidgetLayout(isCompact, if (isCompact) "Heute" else "Tagesertrag")
}

internal fun resolveWidgetSize(widthDp: Float, heightDp: Float, minWidth: Float, minHeight: Float): Pair<Float, Float> =
    (if (widthDp.isFinite() && widthDp > 0f) widthDp else minWidth) to
        (if (heightDp.isFinite() && heightDp > 0f) heightDp else minHeight)

internal fun widgetSizeClass(widthDp: Float, heightDp: Float): WidgetSizeClass = when {
    widthDp < 170f || heightDp < 100f -> WidgetSizeClass.Compact
    widthDp < 240f -> WidgetSizeClass.Medium
    else -> WidgetSizeClass.Large
}

internal fun estimateTextWidthDp(text: String, textSizeSp: Int, fontScale: Float): Float =
    text.length * 0.55f * textSizeSp * fontScale

internal fun compactLayoutDecision(
    widthDp: Float,
    heightDp: Float,
    fontScale: Float,
    powerText: String,
    formattedYield: String
): CompactLayoutDecision {
    val showButton = widthDp >= 140f
    val availableWidth = (widthDp - if (showButton) 24f + 48f + 8f else 24f).coerceAtLeast(0f)
    val scales = listOf(28, 24, 20)
    var scale = scales.firstOrNull { estimateTextWidthDp(powerText, it, fontScale) <= availableWidth } ?: 20
    fun linesAt(size: Int): Int = when {
        16f + 1.2f * fontScale * (12f + size + 13f) <= heightDp -> 3
        16f + 1.2f * fontScale * (size + 13f) <= heightDp -> 2
        8f + 1.2f * fontScale * size <= heightDp -> 1
        else -> 0
    }
    var lines = linesAt(scale)
    while (lines == 0 && scale > 20) {
        scale = scales[scales.indexOf(scale) + 1]
        lines = linesAt(scale)
    }
    if (lines == 0) lines = 1 // INVARIANT: Live-Leistung bleibt selbst im kleinsten Micro-State sichtbar.
    val yieldText = if (lines >= 2) when {
        estimateTextWidthDp("Heute $formattedYield", 13, fontScale) <= availableWidth -> "Heute $formattedYield"
        estimateTextWidthDp(formattedYield, 13, fontScale) <= availableWidth -> formattedYield
        else -> null
    } else null
    val headerFits = lines == 3
    return CompactLayoutDecision(showButton, headerFits, lines, scale, availableWidth, yieldText)
}

internal fun peakPowerW(points: List<DataPoint>, currentPowerW: Double?): Double? =
    (points.asSequence().map { it.value }.filter { it.isFinite() && it >= 0.0 } +
        (currentPowerW?.takeIf { it.isFinite() && it >= 0.0 }?.let(::sequenceOf) ?: emptySequence())).maxOrNull()

internal fun shouldSkipPeriodicSync(isManual: Boolean, isNight: Boolean): Boolean = !isManual && isNight
internal fun shouldResetRefreshTimestampOnFinish(isManual: Boolean): Boolean = isManual

internal class WidgetSingleFlight<T>(private val scope: CoroutineScope) {
    private val lock = Any()
    private var active: Deferred<T>? = null
    suspend fun await(timeoutMs: Long = 8_500L, block: suspend () -> T): T {
        val flight = synchronized(lock) {
            active?.takeIf { it.isActive } ?: scope.async { block() }.also { created ->
                active = created
                created.invokeOnCompletion { synchronized(lock) { if (active === created) active = null } }
            }
        }
        return withTimeout(timeoutMs) { flight.await() }
    }
}

internal fun sparklineSize(width: Int, height: Int): Pair<Int, Int> = width.coerceIn(1, 600) to height.coerceIn(1, 200)
internal fun sparklinePoints(points: List<DataPoint>): List<DataPoint> = points.filter { it.value.isFinite() }
internal fun sparklineCoordinates(points: List<DataPoint>, width: Int, height: Int): List<Pair<Float, Float>> {
    val valid = sparklinePoints(points)
    if (valid.size < 2) return emptyList()
    val (safeWidth, safeHeight) = sparklineSize(width, height)
    val minValue = valid.minOf { it.value }
    val range = (valid.maxOf { it.value } - minValue).takeIf { it > 0.0 } ?: 1.0
    return valid.mapIndexed { index, point ->
        val x = index * (safeWidth - 1f) / (valid.size - 1)
        val y = safeHeight - 2f - ((point.value - minValue) / range * (safeHeight - 4f)).toFloat()
        x to y
    }
}
internal fun sparklineHash(points: List<DataPoint>, width: Int, height: Int): Int {
    val (safeWidth, safeHeight) = sparklineSize(width, height)
    return 31 * sparklinePoints(points).hashCode() + 31 * safeWidth + safeHeight
}

internal class SparklineBitmapCache {
    private val bitmaps = LinkedHashMap<Int, Bitmap>(4, 0.75f, true)
    @Synchronized
    fun getOrCreate(points: List<DataPoint>, width: Int, height: Int, isDark: Boolean): Bitmap {
        val (safeWidth, safeHeight) = capSparklineDimensions(width, height)
        val valid = sparklinePoints(points)
        val hash = sparklineHash(points, width, height, isDark)
        bitmaps[hash]?.let { return it }
        val bitmap = Bitmap.createBitmap(safeWidth, safeHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        drawSparkline(canvas, valid.map { it.value }, safeWidth, safeHeight, isDark)
        bitmaps[hash] = bitmap
        while (bitmaps.size > 4) {
            val oldest = bitmaps.entries.iterator().next()
            bitmaps.remove(oldest.key)
        }
        return bitmap
    }
}

internal class ProgressBitmapCache {
    private val bitmaps = LinkedHashMap<ProgressBitmapKey, Bitmap>(4, 0.75f, true)
    @Synchronized fun getOrCreate(widthPx: Int, heightPx: Int, isDark: Boolean, fraction: Float): Bitmap {
        val key = progressBitmapKey(widthPx, heightPx, isDark, fraction)
        bitmaps[key]?.let { return it }
        val bitmap = Bitmap.createBitmap(key.widthPx, key.heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        val radius = key.heightPx / 2f
        val track = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) 0xFF15201C.toInt() else 0xFFCFE0D7.toInt() }
        canvas.drawRoundRect(0f, 0f, key.widthPx.toFloat(), key.heightPx.toFloat(), radius, radius, track)
        val fractionForKey = key.roundedPercent / 100f
        if (fractionForKey > 0f) {
            val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = if (isDark) 0xFF7AD9AA.toInt() else 0xFF2D8A61.toInt() }
            canvas.drawRoundRect(0f, 0f, key.widthPx * fractionForKey, key.heightPx.toFloat(), radius, radius, fill)
        }
        bitmaps[key] = bitmap
        while (bitmaps.size > 4) bitmaps.remove(bitmaps.entries.iterator().next().key)
        return bitmap
    }
}

private fun drawSparkline(canvas: Canvas, values: List<Double>, width: Int, height: Int, isDark: Boolean) {
    val points = sparklinePoints(values, width, height, isDark)
    val bottomY = (height - 6f).coerceAtLeast(6f)
    val lineColor = if (isDark) 0xFF7AD9AA.toInt() else 0xFF2D8A61.toInt()
    val cardColor = if (isDark) 0xFF1B2823.toInt() else 0xFFF6FAF8.toInt()
    val markerRadius = 6f
    val linePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineColor; strokeWidth = max(2f, height / 30f); style = Paint.Style.STROKE; strokeCap = Paint.Cap.ROUND; strokeJoin = Paint.Join.ROUND }
    if (points.isEmpty()) { canvas.drawLine(6f, bottomY, width - 6f, bottomY, linePaint); return }
    val last = points.last()
    if (points.size == 1) { canvas.drawCircle(last.x, last.y, markerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor }); canvas.drawCircle(last.x, last.y, markerRadius / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineColor }); return }
    val curve = Path().apply { moveTo(points.first().x, points.first().y); bezierSegments(points).forEach { cubicTo(it.cp1.x, it.cp1.y, it.cp2.x, it.cp2.y, it.end.x, it.end.y) } }
    val minY = points.minOf { it.y }
    val area = Path(curve).apply { lineTo(last.x, bottomY); lineTo(points.first().x, bottomY); close() }
    val start = if (isDark) 0x557AD9AA else 0x442D8A61
    val end = if (isDark) 0x007AD9AA else 0x002D8A61
    val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { style = Paint.Style.FILL; shader = LinearGradient(0f, minY, 0f, bottomY, start, end, Shader.TileMode.CLAMP) }
    canvas.drawPath(area, fill)
    canvas.drawPath(curve, linePaint)
    canvas.drawCircle(last.x, last.y, markerRadius, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = cardColor })
    canvas.drawCircle(last.x, last.y, markerRadius / 2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = lineColor })
}

object SolarWidgetLogic {
    private val updateFormatter = DateTimeFormatter.ofPattern("HH:mm", Locale.UK).withZone(TimeUtils.LONDON_ZONE)
    fun isNight(now: ZonedDateTime): Boolean {
        val solarTimes = SolarCalculator.calculateSunriseSunset(51.5074, -0.1278, now.toLocalDate(), TimeUtils.LONDON_ZONE)
        return SolarCalculator.isNight(now, solarTimes.sunrise, solarTimes.sunset)
    }
    fun mergeWithCached(refreshed: SolarDashboardData, cached: SolarDashboardData?, today: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)): SolarDashboardData =
        mergeWithCachedAt(refreshed, cached, today, Clock.system(TimeUtils.LONDON_ZONE))
    internal fun mergeWithCachedAt(refreshed: SolarDashboardData, cached: SolarDashboardData?, today: LocalDate, clock: Clock): SolarDashboardData {
        val updatedEfficiencyHistory = MetricPopupCalculator.appendTodayEfficiencySample(cached?.efficiencyHistory.orEmpty(), refreshed.efficiency, refreshed.lastPacTimestamp?.toEpochMilli(), today)
        if (cached == null) return SystemStatus.normalizeDashboard(refreshed.copy(efficiencyHistory = updatedEfficiencyHistory), clock)
        // INVARIANT: Der Fast-Batch darf gecachte Tageskurve, Extended-Werte und Alarmfelder nicht überschreiben.
        return SystemStatus.normalizeDashboard(refreshed.copy(
            curveActual = cached.curveActual.ifEmpty { refreshed.curveActual },
            efficiencyHistory = updatedEfficiencyHistory,
            gridVoltage = refreshed.gridVoltage.ifEmpty { cached.gridVoltage },
            gridFrequency = refreshed.gridFrequency.ifEmpty { cached.gridFrequency },
            systemStatusCode = refreshed.systemStatusCode ?: cached.systemStatusCode,
            systemStatusTimestampMillis = refreshed.systemStatusTimestampMillis ?: cached.systemStatusTimestampMillis,
            alarmTimestampMs = refreshed.alarmTimestampMs ?: cached.alarmTimestampMs
        ), clock)
    }
    suspend fun refreshDashboard(isNight: Boolean, loadCache: suspend () -> SolarDashboardData?, checkHealth: suspend () -> Boolean, fetchFastBatch: suspend () -> SolarDashboardData?, today: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)): SolarWidgetRefreshResult {
        val cached = loadCache()?.let { SystemStatus.normalizeDashboard(it) }
        if (isNight || !checkHealth()) return SolarWidgetRefreshResult(cached, false)
        val refreshed = fetchFastBatch() ?: return SolarWidgetRefreshResult(cached, false)
        return SolarWidgetRefreshResult(mergeWithCached(refreshed, cached, today), true)
    }
    fun formatYield(yieldWh: Double?): String = when {
        yieldWh == null || !yieldWh.isFinite() -> "—"
        yieldWh < 1000.0 -> "${String.format(Locale.UK, "%.0f", yieldWh)} Wh"
        else -> "${String.format(Locale.UK, "%.2f", yieldWh / 1000.0)} kWh"
    }
    fun formatLastUpdated(instant: Instant?): String = instant?.let(updateFormatter::format) ?: "--:--"
    fun displayState(data: SolarDashboardData?, now: ZonedDateTime): SolarWidgetDisplayState {
        val dashboard = data ?: SolarDashboardData()
        val power = if (isNight(now)) "Standby / Nacht" else dashboard.power?.takeIf { it.isFinite() }?.let { "${String.format(Locale.GERMANY, "%.0f", it)} W" } ?: "— W"
        return SolarWidgetDisplayState(power, formatYield(dashboard.yieldDay), formatLastUpdated(dashboard.lastUpdated))
    }
}
