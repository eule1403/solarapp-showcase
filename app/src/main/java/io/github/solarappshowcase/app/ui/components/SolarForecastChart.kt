package io.github.solarappshowcase.app.ui.components
import androidx.compose.foundation.layout.fillMaxSize

import android.view.HapticFeedbackConstants
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SelectableDates
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import io.github.solarappshowcase.app.ui.theme.SolarAmber
import io.github.solarappshowcase.app.ui.theme.SolarGreen
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.FormatUtils
import io.github.solarappshowcase.app.util.TimeUtils
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToInt

/** Demo-Modus: erlaubt Auswahl der letzten 7 Tage. */
internal fun isDateWithinRetention(date: LocalDate, today: LocalDate): Boolean =
    !date.isBefore(today.minusDays(7)) && !date.isAfter(today)

internal fun historicalDateAfterOffset(
    selectedDate: LocalDate,
    dayOffset: Int,
    today: LocalDate
): LocalDate? =
    selectedDate.plusDays(dayOffset.toLong()).takeIf { isDateWithinRetention(it, today) }

// INVARIANT: Selecting today returns to the null-backed live mode and must not trigger a historical request.
internal fun normalizeHistoricalDate(date: LocalDate, today: LocalDate): LocalDate? =
    date.takeUnless { it == today }

internal fun calculateDailyPeak(curveActual: List<DataPoint>, date: LocalDate): DataPoint? {
    val todaysPositiveFinitePoints = curveActual.filter { point ->
        point.value.isFinite() &&
            point.value > 0.0 &&
            Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date
    }
    val maximumValue = todaysPositiveFinitePoints.maxOfOrNull { it.value } ?: return null
    return todaysPositiveFinitePoints
        .asSequence()
        .filter { it.value == maximumValue }
        .minByOrNull { it.timestamp }
}

@Immutable
private data class ScrubbingInfo(
    val timeFormatted: String,
    val actualWatt: Double?,
    val forecastWatt: Double?,
    val xPos: Float,
    val actualYPos: Float?,
    val forecastYPos: Float?
)

private data class ForecastCanvasPaths(
    val line: Path,
    val fill: Path
)

private fun calculateScrubbingInfo(
    x: Float,
    width: Float,
    chartHeight: Float,
    maxY: Float,
    actualMinutes: List<Pair<Float, Double>>,
    forecastMinutes: List<Pair<Float, Double>>
): ScrubbingInfo {
    val clampedX = x.coerceIn(0f, width)
    val minuteAtTouch = (clampedX / width) * 1440f
    val minuteOfDay = minuteAtTouch.toInt().coerceIn(0, 1440)
    val nearestActual = actualMinutes.minByOrNull { abs(it.first - minuteAtTouch) }
    val nearestForecast = forecastMinutes.minByOrNull { abs(it.first - minuteAtTouch) }
    val actualWatt = nearestActual
        ?.takeIf { abs(it.first - minuteAtTouch) <= 25f }
        ?.second
    val forecastWatt = nearestForecast
        ?.takeIf { abs(it.first - minuteAtTouch) <= 45f }
        ?.second
    val actualY = actualWatt?.let {
        chartHeight - (((it.toFloat().coerceIn(0f, maxY) / maxY) * chartHeight)
            .coerceIn(0f, chartHeight))
    }
    val forecastY = forecastWatt?.let {
        chartHeight - (((it.toFloat().coerceIn(0f, maxY) / maxY) * chartHeight)
            .coerceIn(0f, chartHeight))
    }

    return ScrubbingInfo(
        timeFormatted = TimeUtils.formatMinuteOfDay(minuteOfDay),
        actualWatt = actualWatt,
        forecastWatt = forecastWatt,
        xPos = clampedX,
        actualYPos = actualY,
        forecastYPos = forecastY
    )
}

@Composable
@OptIn(ExperimentalMaterial3ExpressiveApi::class, ExperimentalLayoutApi::class)
fun SolarForecastChart(
    curveActual: List<DataPoint>,
    curveForecast: List<DataPoint>,
    selectedDate: LocalDate? = null,
    historicalDay: HistoricalSolarDay? = null,
    isLoadingHistoricalDay: Boolean = false,
    historicalDayError: String? = null,
    appSettings: AppSettings = AppSettings.DEFAULT,
    onSelectHistoricalDate: (LocalDate) -> Unit = {},
    onShowToday: () -> Unit = {},
    modifier: Modifier = Modifier,
    hapticFeedbackEnabled: Boolean = true,
    yieldDayWh: Double? = null,
    isFullscreen: Boolean = false,
    onExpandClick: () -> Unit = {}
) {
    // Touch scrubbing state: null when finger not touching (Health App Style)
    var scrubbingInfo by remember { mutableStateOf<ScrubbingInfo?>(null) }
    var lastHapticIndex by remember { mutableStateOf<Int?>(null) }
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    val latestHapticFeedbackEnabled = rememberUpdatedState(hapticFeedbackEnabled)
    val density = LocalDensity.current
    val actualCurveColor = SolarGreen
    val forecastCurveColor = SolarAmber
    val gridLineColor = remember { Color.Gray.copy(alpha = 0.12f) }
    val cursorColor = remember { Color.White.copy(alpha = 0.75f) }
    val forecastPathEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf(6.dp.toPx(), 4.dp.toPx()))
        }
    }
    val forecastStroke = remember(density, forecastPathEffect) {
        with(density) {
            Stroke(
                width = 2.dp.toPx(),
                cap = StrokeCap.Round,
                join = StrokeJoin.Round,
                pathEffect = forecastPathEffect
            )
        }
    }
    val scrubbingPathEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        }
    }
    val scrubbingPowerFormat = remember {
        DecimalFormat("#,##0.0", DecimalFormatSymbols(Locale.GERMANY))
    }
    val today = LocalDate.now(TimeUtils.LONDON_ZONE)
    // INVARIANT: This single nullable-date check defines live versus historical presentation.
    val isHistoricalMode = selectedDate != null
    val displayedDate = selectedDate ?: today
    val previousDate = historicalDateAfterOffset(displayedDate, -1, today)
    val nextDate = historicalDateAfterOffset(displayedDate, 1, today)
    val canGoPreviousDay = previousDate != null
    var showDatePicker by remember { mutableStateOf(false) }
    val selectedDateMillis = remember(selectedDate, today) {
        (selectedDate ?: today).atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()
    }
    val retentionStart = today.minusDays(7)
    val selectableDates = remember(today) {
        object : SelectableDates {
            override fun isSelectableDate(utcTimeMillis: Long): Boolean =
                isDateWithinRetention(
                    Instant.ofEpochMilli(utcTimeMillis).atZone(ZoneOffset.UTC).toLocalDate(),
                    today
                )

            override fun isSelectableYear(year: Int): Boolean =
                year in retentionStart.year..today.year
        }
    }
    val datePickerState = rememberDatePickerState(
        initialSelectedDateMillis = selectedDateMillis,
        selectableDates = selectableDates
    )
    val displayedActual = remember(selectedDate, historicalDay, curveActual) {
        if (!isHistoricalMode) {
            curveActual
        } else {
            selectedDate?.let { historicalDate ->
                historicalDay?.powerPoints.orEmpty().filter { point ->
                    Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == historicalDate
                }
            }.orEmpty()
        }
    }
    val displayedForecast = if (isHistoricalMode) emptyList() else curveForecast
    val dailyPeak = remember(curveActual, today) {
        calculateDailyPeak(curveActual, today)
    }
    val dateFormatter = remember {
        DateTimeFormatter.ofPattern("EE, dd.MM.", Locale.GERMAN)
    }

    fun updateHapticIndex(x: Float, width: Int) {
        if (width <= 0) return
        val minuteOfDay = (
            (x.coerceIn(0f, width.toFloat()) / width) * 1440f
        ).toInt().coerceIn(0, 1440)
        val hapticIndex = minuteOfDay / 5
        if (hapticIndex != lastHapticIndex) {
            lastHapticIndex = hapticIndex
            if (latestHapticFeedbackEnabled.value) {
                // CLOCK_TICK is more perceptible than TextHandleMove; fall back to Compose if unavailable.
                if (!view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }
    Card(
        modifier = if (isFullscreen) {
            modifier.fillMaxSize()
        } else {
            modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp)
        },
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            // INVARIANT: Cards use surfaceContainer (#1E2024 in dark mode), never the background surface.
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Column(
            modifier = Modifier
                .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                .then(
                    if (isFullscreen) Modifier.padding(8.dp)
                    else Modifier.animateContentSize().padding(16.dp)
                )
        ) {
            if (!isFullscreen) {
                Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
                ) {
                // INVARIANT: Two title lines let the live label wrap at 360.dp and 1.3x font scale.
                Text(
                    text = if (isHistoricalMode) {
                        "Solarleistung & Forecast"
                    } else {
                        "Solarleistung & Forecast (Heute)"
                    },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (!isHistoricalMode) {
                    IconButton(
                        onClick = {
                            datePickerState.selectedDateMillis = selectedDateMillis
                            showDatePicker = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Datum wählen"
                        )
                    }
                }
                }

                Spacer(modifier = Modifier.height(8.dp))

            // INVARIANT: Wrapping legend items prevent overlap at 360.dp and increased font scale.
                FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(text = "●", color = actualCurveColor)
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = "Reale Leistung",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                if (!isHistoricalMode) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(text = "--", color = forecastCurveColor)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = "Prognose",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                }

                if (isHistoricalMode) {
                // INVARIANT: Zero spacing and a weighted date keep all five 48.dp controls safe at 360.dp without a minimum-width constraint.
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(0.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = { previousDate?.let(onSelectHistoricalDate) },
                        modifier = Modifier.size(48.dp),
                        enabled = canGoPreviousDay
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                            contentDescription = "Vortag"
                        )
                    }
                    Text(
                        text = selectedDate?.format(dateFormatter).orEmpty(),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        softWrap = false,
                        textAlign = TextAlign.Center,
                        overflow = TextOverflow.Ellipsis
                    )
                    IconButton(
                        onClick = {
                            nextDate?.let { date ->
                                val normalizedDate = normalizeHistoricalDate(date, today)
                                if (normalizedDate == null) onShowToday()
                                else onSelectHistoricalDate(normalizedDate)
                            }
                        },
                        modifier = Modifier.size(48.dp),
                        enabled = nextDate != null
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                            contentDescription = "Folgetag"
                        )
                    }
                    IconButton(
                        onClick = {
                            datePickerState.selectedDateMillis = selectedDateMillis
                            showDatePicker = true
                        },
                        modifier = Modifier.size(48.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CalendarMonth,
                            contentDescription = "Datum wählen"
                        )
                    }
                    FilledTonalButton(
                        onClick = onShowToday,
                        modifier = Modifier.defaultMinSize(minWidth = 48.dp, minHeight = 48.dp),
                        enabled = isHistoricalMode,
                        shape = CircleShape,
                        contentPadding = PaddingValues(horizontal = 10.dp)
                    ) {
                        Text("Heute", maxLines = 1, softWrap = false)
                    }
                }
                }

                if (!isHistoricalMode) {
                dailyPeak?.let { peak ->
                    BestValueBadge(
                        "Peak heute: ${FormatUtils.formatPowerOneDecimal(peak.value)} (${TimeUtils.formatTimeWithUhr(peak.timestamp)})"
                    )
                }
                }

                Spacer(modifier = Modifier.height(8.dp))
            }

            val info = scrubbingInfo
            val detailText = info?.let {
                val actualText = it.actualWatt
                    ?.takeIf { watt -> watt.isFinite() }
                    ?.let { watt -> "${scrubbingPowerFormat.format(watt)} W" }
                    ?: "–"
                val forecastText = it.forecastWatt
                    ?.takeIf { watt -> watt.isFinite() }
                    ?.let { watt -> "${scrubbingPowerFormat.format(watt)} W" }
                    ?: "–"
                if (isHistoricalMode) {
                    "${it.timeFormatted} Uhr • $actualText"
                } else {
                    "${it.timeFormatted} · Real: $actualText · Prognose: $forecastText"
                }
            } ?: if (isLoadingHistoricalDay && isHistoricalMode) {
                "Tagesdaten werden geladen …"
            } else {
                "Tippen oder wischen für Details"
            }

            if (!isFullscreen) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = detailText,
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        textAlign = TextAlign.Start,
                        style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                        color = if (info == null) {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        } else {
                            MaterialTheme.colorScheme.onSurface
                        },
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    DiagonalArrowButton(
                        onClick = onExpandClick,
                        contentDescription = "Diagramm im Querformat vergrößern",
                        pointsInward = false
                    )
                }
                Spacer(modifier = Modifier.height(14.dp))
            }

            // Pre-convert data points to minute-of-day [0..1440]
            val actualMinutes = remember(displayedActual) {
                displayedActual.mapNotNull { dp ->
                    val zdt = Instant.ofEpochMilli(dp.timestamp).atZone(TimeUtils.LONDON_ZONE)
                    val minuteOfDay = zdt.hour * 60f + zdt.minute + (zdt.second / 60f)
                    if (minuteOfDay in 0f..1440f && dp.value.isFinite()) {
                        minuteOfDay to dp.value
                    } else {
                        null
                    }
                }.sortedBy { it.first }
            }

            val forecastMinutes = remember(displayedForecast) {
                displayedForecast.mapNotNull { dp ->
                    val zdt = Instant.ofEpochMilli(dp.timestamp).atZone(TimeUtils.LONDON_ZONE)
                    val minuteOfDay = zdt.hour * 60f + zdt.minute + (zdt.second / 60f)
                    if (minuteOfDay in 0f..1440f && dp.value.isFinite()) {
                        minuteOfDay to dp.value
                    } else {
                        null
                    }
                }.sortedBy { it.first }
            }
            val forecastCurvePoints = remember(displayedForecast) {
                displayedForecast.map { point ->
                    ForecastCurvePoint(
                        timestampMillis = point.timestamp,
                        y = point.value
                    )
                }
            }
            // INVARIANT: Cache invalid-point/gap segmentation and data-space tangents independently of Canvas resize.
            val forecastSegments = remember(forecastCurvePoints) {
                segmentForecastPoints(forecastCurvePoints)
            }
            val yTicks = remember(actualMinutes, forecastMinutes, isHistoricalMode) {
                // INVARIANT: Live yMax uses the shared nonnegative finite maximum; historical mode excludes Forecast.
                calculateSolarPowerYAxisTicks(
                    actualValues = actualMinutes.map { it.second },
                    forecastValues = if (isHistoricalMode) {
                        null
                    } else {
                        forecastMinutes.map { it.second }
                    },
                    isHistoricalMode = isHistoricalMode
                )
            }
            val maxY = yTicks.last()
            val latestActualMinutes = rememberUpdatedState(actualMinutes)
            val latestForecastMinutes = rememberUpdatedState(forecastMinutes)
            val latestMaxY = rememberUpdatedState(maxY)
            val yAxisTextStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
            val textMeasurer = rememberTextMeasurer()
            val yAxisLabelWidthPx = remember(yTicks, yAxisTextStyle, textMeasurer) {
                yTicks.maxOf { tick ->
                    textMeasurer.measure(
                        text = AnnotatedString(formatYAxisTick(tick)),
                        style = yAxisTextStyle
                    ).size.width
                }
            }
            val yAxisLabelWidthDp = with(density) { yAxisLabelWidthPx.toDp() }
            // INVARIANT: The plot origin is the widest rendered tick plus exactly 4 dp.
            val plotStartOffsetDp = yAxisLabelWidthDp + 4.dp

            // Statischer Graph (00:00 bis 24:00 fest fixiert auf 1440 Minuten)
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .then(if (isFullscreen) Modifier.weight(1f) else Modifier)
            ) {
                val tickStepHours = xAxisTickStepHours(
                    (maxWidth - yAxisLabelWidthDp - 4.dp).value
                )
                Column(
                    modifier = Modifier
                        .then(if (isFullscreen) Modifier.fillMaxSize() else Modifier.fillMaxWidth())
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .then(
                                if (isFullscreen) Modifier.weight(1f)
                                else Modifier.height(200.dp)
                            ),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        ChartYAxisLabels(
                            ticks = yTicks,
                            modifier = Modifier
                                .width(yAxisLabelWidthDp)
                                .fillMaxHeight()
                                .wrapContentWidth(Alignment.End),
                            bottomInset = 24.dp
                        )
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            Canvas(
                                modifier = Modifier
                                    .matchParentSize()
                                    // Track taps and drags in one gesture so the initial index is always processed.
                                    // INVARIANT: pointerInput(Unit) + rememberUpdatedState verhindert den Abbruch aktiver Scrubbing-Gesten bei 30s-Live-Updates – nicht ohne Rücksprache ändern.
                                    .pointerInput(Unit) {
                            val chartBottomPadding = 24.dp.toPx()
                            fun updateScrubbingInfo(x: Float) {
                                val width = size.width.toFloat()
                                if (width <= 0f) return
                                scrubbingInfo = calculateScrubbingInfo(
                                    x = x,
                                    width = width,
                                    chartHeight = (size.height - chartBottomPadding).coerceAtLeast(0f),
                                    maxY = latestMaxY.value,
                                    actualMinutes = latestActualMinutes.value,
                                    forecastMinutes = latestForecastMinutes.value
                                )
                            }
                            awaitEachGesture {
                                val down = awaitFirstDown(requireUnconsumed = false)
                                updateHapticIndex(down.position.x, size.width)
                                updateScrubbingInfo(down.position.x)
                                try {
                                    while (true) {
                                        val event = awaitPointerEvent()
                                        val change = event.changes.firstOrNull { it.id == down.id } ?: break
                                        if (!change.pressed) break
                                        change.consume()
                                        updateHapticIndex(change.position.x, size.width)
                                        updateScrubbingInfo(change.position.x)
                                    }
                                } finally {
                                    scrubbingInfo = null
                                    lastHapticIndex = null
                                }
                            }
                                    }
                                    .drawWithCache {
                            val chartWidth = size.width
                            val chartHeight = size.height - 24.dp.toPx()
                            val actualFillBrush = Brush.verticalGradient(
                                colors = listOf(
                                    actualCurveColor.copy(alpha = 0.28f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = chartHeight
                            )
                            val forecastFillBrush = Brush.verticalGradient(
                                colors = listOf(
                                    forecastCurveColor.copy(alpha = 0.16f),
                                    Color.Transparent
                                ),
                                startY = 0f,
                                endY = chartHeight
                            )
                            val actualPath = Path()
                            val actualFillPath = Path()
                            if (actualMinutes.isNotEmpty()) {
                                var first = true
                                for ((minute, value) in actualMinutes) {
                                val x = (minute / 1440f) * chartWidth
                                val clampedValue = value.toFloat().coerceIn(0f, maxY)
                                val y = chartHeight -
                                    ((clampedValue / maxY) * chartHeight).coerceIn(0f, chartHeight)
                                if (first) {
                                    actualPath.moveTo(x, y)
                                    actualFillPath.moveTo(x, chartHeight)
                                    actualFillPath.lineTo(x, y)
                                    first = false
                                } else {
                                    actualPath.lineTo(x, y)
                                    actualFillPath.lineTo(x, y)
                                }
                                }
                                if (!first) {
                                val lastX = (actualMinutes.last().first / 1440f) * chartWidth
                                actualFillPath.lineTo(lastX, chartHeight)
                                actualFillPath.close()
                                }
                            }

                            fun mapTimestampToCanvasX(timestampMillis: Long): Float {
                                val localTime = Instant.ofEpochMilli(timestampMillis)
                                    .atZone(TimeUtils.LONDON_ZONE)
                                val minuteOfDay = localTime.hour * 60.0 +
                                    localTime.minute +
                                    localTime.second / 60.0
                                return (minuteOfDay / 1440.0 * chartWidth).toFloat()
                            }
                            fun mapPowerToCanvasY(power: Double): Float =
                                chartHeight - (power / maxY.toDouble() * chartHeight).toFloat()

                            // INVARIANT: Resize-dependent paths are cached; each area contour closes before the next segment.
                            val forecastCanvasPaths = ForecastCanvasPaths(
                                line = Path(),
                                fill = Path()
                            )
                            for (segment in forecastSegments) {
                                // INVARIANT: A lone point has no visible curve or non-degenerate fill to draw.
                                if (segment.points.size < 2) continue

                                val firstPoint = segment.points.first()
                                val firstX = mapTimestampToCanvasX(firstPoint.timestampMillis)
                                val firstY = mapPowerToCanvasY(firstPoint.y)
                                forecastCanvasPaths.line.moveTo(firstX, firstY)
                                forecastCanvasPaths.fill.moveTo(firstX, chartHeight)
                                forecastCanvasPaths.fill.lineTo(firstX, firstY)

                                for (index in 0 until segment.points.lastIndex) {
                                    val start = segment.points[index]
                                    val end = segment.points[index + 1]
                                    val x0 = start.timestampMillis.toDouble()
                                    val x1 = end.timestampMillis.toDouble()
                                    val controlPoints = forecastControlPoints(
                                        x0 = x0,
                                        y0 = start.y,
                                        x1 = x1,
                                        y1 = end.y,
                                        tangent0 = segment.tangents[index],
                                        tangent1 = segment.tangents[index + 1]
                                    )
                                    val startX = mapTimestampToCanvasX(start.timestampMillis)
                                    val endX = mapTimestampToCanvasX(end.timestampMillis)
                                    val dx = x1 - x0
                                    fun mapIntervalX(dataX: Double): Float =
                                        startX + ((dataX - x0) / dx * (endX - startX)).toFloat()

                                    val control1X = mapIntervalX(controlPoints.firstX)
                                    val control1Y = mapPowerToCanvasY(controlPoints.firstY)
                                    val control2X = mapIntervalX(controlPoints.secondX)
                                    val control2Y = mapPowerToCanvasY(controlPoints.secondY)
                                    val endY = mapPowerToCanvasY(end.y)
                                    forecastCanvasPaths.line.cubicTo(
                                        control1X,
                                        control1Y,
                                        control2X,
                                        control2Y,
                                        endX,
                                        endY
                                    )
                                    forecastCanvasPaths.fill.cubicTo(
                                        control1X,
                                        control1Y,
                                        control2X,
                                        control2Y,
                                        endX,
                                        endY
                                    )
                                }
                                forecastCanvasPaths.fill.lineTo(
                                    mapTimestampToCanvasX(segment.points.last().timestampMillis),
                                    chartHeight
                                )
                                forecastCanvasPaths.fill.close()
                            }

                            val actualStroke = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round)
                            onDrawBehind {
                                val width = size.width

                                for (yTick in yTicks) {
                                val yPos = chartHeight - (yTick / maxY) * chartHeight
                                drawLine(
                                    color = gridLineColor,
                                    start = Offset(0f, yPos),
                                    end = Offset(width, yPos),
                                    strokeWidth = 1.dp.toPx()
                                )
                                }

                                if (actualMinutes.isNotEmpty()) {
                                drawPath(path = actualFillPath, brush = actualFillBrush)
                                }
                                drawPath(path = forecastCanvasPaths.fill, brush = forecastFillBrush)
                                if (actualMinutes.isNotEmpty()) {
                                drawPath(path = actualPath, color = actualCurveColor, style = actualStroke)
                                }
                                drawPath(
                                    path = forecastCanvasPaths.line,
                                    color = forecastCurveColor,
                                    style = forecastStroke
                                )

                                scrubbingInfo?.let { info ->
                                val clampedX = info.xPos
                                drawLine(
                                    color = cursorColor,
                                    start = Offset(clampedX, 0f),
                                    end = Offset(clampedX, chartHeight),
                                    strokeWidth = 1.5.dp.toPx(),
                                    pathEffect = scrubbingPathEffect
                                )
                                info.actualYPos?.let { yPos ->
                                    drawCircle(
                                        color = Color.White,
                                        radius = 5.dp.toPx(),
                                        center = Offset(clampedX, yPos)
                                    )
                                    drawCircle(
                                        color = actualCurveColor,
                                        radius = 3.5.dp.toPx(),
                                        center = Offset(clampedX, yPos)
                                    )
                                }
                                info.forecastYPos?.let { yPos ->
                                    drawCircle(
                                        color = Color.White,
                                        radius = 4.dp.toPx(),
                                        center = Offset(clampedX, yPos)
                                    )
                                    drawCircle(
                                        color = forecastCurveColor,
                                        radius = 2.5.dp.toPx(),
                                        center = Offset(clampedX, yPos)
                                    )
                                }
                                }
                            }
                                    }
                            ) {}
                        }
                    }

                    // INVARIANT: Tick-Labels richten sich nach der gemessenen Plotbreite, nicht der Displaybreite.
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = plotStartOffsetDp)
                            .padding(top = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (hour in 0..24 step tickStepHours) {
                            Text(
                                text = "${hour.toString().padStart(2, '0')}:00",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }

            if (isFullscreen) {
                Text(
                    text = if (info == null) "Tippen oder wischen für Details" else detailText,
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 24.dp),
                    style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            } else if (isHistoricalMode) {
                if (isLoadingHistoricalDay) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Vergangene Tagesdaten werden geladen",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else if (historicalDayError != null) {
                    Text(
                        text = historicalDayError,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(top = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                } else if (historicalDay != null) {
                    HistoricalDaySummary(day = historicalDay, appSettings = appSettings)
                }
            } else {
                CurrentDaySummary(
                    yieldDayWh = yieldDayWh,
                    dailyPeak = dailyPeak,
                    appSettings = appSettings
                )
            }
        }
    }

    if (showDatePicker) {
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            val date = Instant.ofEpochMilli(millis)
                                .atZone(ZoneOffset.UTC)
                                .toLocalDate()
                            // INVARIANT: Today is represented by null so DatePicker selection stays on the live path.
                            val normalizedDate = normalizeHistoricalDate(date, today)
                            if (normalizedDate == null) onShowToday()
                            else onSelectHistoricalDate(normalizedDate)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Auswählen")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Abbrechen")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@Composable
internal fun DiagonalArrowButton(
    onClick: () -> Unit,
    contentDescription: String,
    pointsInward: Boolean,
    modifier: Modifier = Modifier
) {
    val iconColor = MaterialTheme.colorScheme.onSurfaceVariant
    Box(
        modifier = modifier
            .size(48.dp)
            .clip(CircleShape)
            .clickable(
                role = Role.Button,
                onClickLabel = contentDescription,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier.size(36.dp),
            shape = CircleShape,
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Canvas(
                    modifier = Modifier
                        .size(22.dp)
                        .semantics { this.contentDescription = contentDescription }
                ) {
                    val xScale = size.width / 24f
                    val yScale = size.height / 24f
                    val strokeWidth = 2.dp.toPx()
                    if (pointsInward) {
                        drawLine(
                            iconColor,
                            Offset(6f * xScale, 6f * yScale),
                            Offset(14f * xScale, 14f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(14f * xScale, 14f * yScale),
                            Offset(8f * xScale, 14f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(14f * xScale, 14f * yScale),
                            Offset(14f * xScale, 8f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(18f * xScale, 18f * yScale),
                            Offset(10f * xScale, 10f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(10f * xScale, 10f * yScale),
                            Offset(16f * xScale, 10f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(10f * xScale, 10f * yScale),
                            Offset(10f * xScale, 16f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                    } else {
                        drawLine(
                            iconColor,
                            Offset(8f * xScale, 16f * yScale),
                            Offset(18f * xScale, 6f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(18f * xScale, 6f * yScale),
                            Offset(18f * xScale, 12f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(18f * xScale, 6f * yScale),
                            Offset(12f * xScale, 6f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(16f * xScale, 8f * yScale),
                            Offset(6f * xScale, 18f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(6f * xScale, 18f * yScale),
                            Offset(12f * xScale, 18f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                        drawLine(
                            iconColor,
                            Offset(6f * xScale, 18f * yScale),
                            Offset(6f * xScale, 12f * yScale),
                            strokeWidth,
                            cap = StrokeCap.Round
                        )
                    }
                }
            }
        }
    }
}

@Composable
internal fun SolarForecastFullscreenMetrics(
    selectedDate: LocalDate?,
    historicalDay: HistoricalSolarDay?,
    curveActual: List<DataPoint>,
    curveForecast: List<DataPoint>,
    yieldDayWh: Double?,
    modifier: Modifier = Modifier
) {
    val today = LocalDate.now(TimeUtils.LONDON_ZONE)
    val dailyPeak = remember(curveActual, today) {
        calculateDailyPeak(curveActual, today)
    }
    val forecastPeak = remember(curveForecast) {
        curveForecast.asSequence()
            .map { it.value }
            .filter { it.isFinite() && it >= 0.0 }
            .maxOrNull()
    }
    Row(modifier = modifier, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
        if (selectedDate != null) {
            FullscreenMetric(
                label = "Ertrag",
                value = FormatUtils.formatYieldKwhOrWh(historicalDay?.yieldKwh),
                modifier = Modifier.weight(1f, fill = false)
            )
            FullscreenMetric(
                label = "Peak",
                value = FormatUtils.formatPowerOneDecimal(historicalDay?.peakWatt),
                modifier = Modifier.weight(1f, fill = false)
            )
        } else {
            FullscreenMetric(
                label = "Heute",
                value = FormatUtils.formatYieldDay(yieldDayWh),
                modifier = Modifier.weight(1f, fill = false)
            )
            FullscreenMetric(
                label = "Peak",
                value = FormatUtils.formatPowerOneDecimal(dailyPeak?.value),
                modifier = Modifier.weight(1f, fill = false)
            )
            forecastPeak?.let { peak ->
                FullscreenMetric(
                    label = "Prognose",
                    value = FormatUtils.formatPowerOneDecimal(peak),
                    modifier = Modifier.weight(1f, fill = false)
                )
            }
        }
    }
}

@Composable
private fun FullscreenMetric(label: String, value: String, modifier: Modifier = Modifier) {
    Column(modifier = modifier.widthIn(min = 0.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun HistoricalDaySummary(day: HistoricalSolarDay, appSettings: AppSettings) {
    val savings = remember(day.yieldKwh, appSettings) {
        MetricPopupCalculator.calculateDailySavings(
            yieldDayWh = day.yieldKwh?.times(1000.0),
            electricityPriceEurPerKwh = appSettings.electricityPriceEurPerKwh,
            selfConsumptionPercent = appSettings.selfConsumptionPercent
        ).savedMoneyEuro
    }

    DailySummaryFooter(
        yieldValue = FormatUtils.formatYieldKwhOrWh(day.yieldKwh),
        peakValue = FormatUtils.formatPowerOneDecimal(day.peakWatt),
        peakDetail = day.peakTimestampMillis?.let(TimeUtils::formatTimeWithUhr),
        savingsValue = FormatUtils.formatEuro(savings)
    )
}

@Composable
private fun CurrentDaySummary(
    yieldDayWh: Double?,
    dailyPeak: DataPoint?,
    appSettings: AppSettings
) {
    val savings = remember(yieldDayWh, appSettings) {
        MetricPopupCalculator.calculateDailySavings(
            yieldDayWh = yieldDayWh,
            electricityPriceEurPerKwh = appSettings.electricityPriceEurPerKwh,
            selfConsumptionPercent = appSettings.selfConsumptionPercent
        ).savedMoneyEuro
    }

    DailySummaryFooter(
        yieldValue = FormatUtils.formatYieldDay(yieldDayWh),
        peakValue = FormatUtils.formatPowerOneDecimal(dailyPeak?.value),
        peakDetail = dailyPeak?.timestamp?.let(TimeUtils::formatTimeWithUhr),
        savingsValue = FormatUtils.formatEuro(savings)
    )
}

@Composable
private fun DailySummaryFooter(
    yieldValue: String,
    peakValue: String,
    peakDetail: String?,
    savingsValue: String
) {
    Spacer(modifier = Modifier.height(12.dp))
    androidx.compose.material3.HorizontalDivider(color = MaterialTheme.colorScheme.outline)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        HistoricalSummaryValue(
            label = "Tagesertrag",
            value = yieldValue,
            modifier = Modifier.weight(1f)
        )
        HistoricalSummaryValue(
            label = "Tages-Peak",
            value = peakValue,
            detail = peakDetail,
            modifier = Modifier.weight(1f)
        )
        HistoricalSummaryValue(
            label = "Ersparnis",
            value = savingsValue,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HistoricalSummaryValue(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
    detail: String? = null
) {
    Column(modifier = modifier.widthIn(min = 0.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        detail?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
