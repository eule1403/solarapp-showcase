package io.github.solarappshowcase.app.ui.components

import android.view.HapticFeedbackConstants
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.window.Dialog
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.StatusCatalog
import io.github.solarappshowcase.app.domain.model.StatusSeverity
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.ui.theme.DarkBackground
import io.github.solarappshowcase.app.ui.theme.DarkElevatedContainer
import io.github.solarappshowcase.app.ui.theme.SolarRed
import io.github.solarappshowcase.app.ui.theme.dashboardCardBorder
import io.github.solarappshowcase.app.util.TimeUtils
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.LocalDate
import java.util.Locale
import kotlin.math.abs

@Composable
fun ExtendedDataSection(
    gridVoltage: List<DataPoint>,
    gridFrequency: List<DataPoint>,
    systemVersion: String?,
    gridProfileVersion: String?,
    systemStatusCode: Int?,
    alarmTimestampMs: Long?,
    modifier: Modifier = Modifier,
    hapticFeedbackEnabled: Boolean = true
) {
    val statusKey = systemStatusCode?.let { SystemStatus.codeToStatusKey(it) }
    val alarmInfo = statusKey?.let { StatusCatalog.lookup(it) }
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(
            text = "Erweiterte Daten",
            modifier = Modifier.padding(horizontal = 16.dp),
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onBackground
        )
        alarmInfo?.let { info ->
            SystemStatusCard(
                code = systemStatusCode ?: 0,
                statusKey = statusKey ?: "S00",
                timestampMillis = alarmTimestampMs
            )
        }
        FourHourMetricChart(
            title = "Netzspannung",
            unit = "V",
            values = gridVoltage,
            minValue = 180.0,
            maxValue = 270.0,
            yPadding = 0.5,
            minimumSpan = 1.0,
            fallbackCenter = 230.0,
            decimals = 1,
            referenceValues = listOf(230.0),
            referenceLabel = "Referenz 230 V",
            hapticFeedbackEnabled = hapticFeedbackEnabled
        )
        FourHourMetricChart(
            title = "Netzfrequenz",
            unit = "Hz",
            values = gridFrequency,
            minValue = 45.0,
            maxValue = 55.0,
            yPadding = 0.02,
            minimumSpan = 0.04,
            fallbackCenter = 50.0,
            decimals = 2,
            referenceValues = listOf(49.9, 50.1),
            referenceLabel = "Sollbereich 49,9–50,1 Hz",
            hapticFeedbackEnabled = hapticFeedbackEnabled
        )
        SystemInfoCard(
            systemVersion = systemVersion,
            gridProfileVersion = gridProfileVersion
        )
    }
}

private data class AlarmCardColors(
    val container: Color,
    val border: Color,
    val accent: Color
)

@Composable
private fun alarmCardColors(severity: StatusSeverity): AlarmCardColors {
    val isDark = MaterialTheme.colorScheme.background == DarkBackground
    return when (severity) {
        StatusSeverity.INFO_GRAY -> AlarmCardColors(
            container = if (isDark) DarkElevatedContainer else Color(0xFFE2E8F0),
            border = if (isDark) Color.White.copy(alpha = 0.10f) else Color(0xFFCBD5E1),
            accent = if (isDark) Color(0xFFCBD5E1) else Color(0xFF64748B)
        )
        StatusSeverity.WARNING_YELLOW -> AlarmCardColors(
            container = Color(0xFFF59E0B).copy(alpha = 0.16f),
            border = Color(0xFFF59E0B).copy(alpha = 0.45f),
            accent = if (isDark) Color(0xFFF59E0B) else Color(0xFFB45309)
        )
        StatusSeverity.CRITICAL_RED -> AlarmCardColors(
            container = MaterialTheme.colorScheme.errorContainer,
            border = SolarRed.copy(alpha = 0.45f),
            accent = SolarRed
        )
    }
}

@Composable
private fun SystemStatusCard(code: Int, statusKey: String, timestampMillis: Long?) {
    val info = StatusCatalog.lookup(statusKey)
    val colors = alarmCardColors(info.severity)
    var isExpanded by remember { mutableStateOf(false) }
    val icon = when (info.severity) {
        StatusSeverity.INFO_GRAY -> Icons.Filled.Info
        StatusSeverity.WARNING_YELLOW, StatusSeverity.CRITICAL_RED -> Icons.Filled.WarningAmber
    }
    val title = if (code == 0) {
        "Systemstatus · Normalbetrieb"
    } else {
        "Systemmeldung · Code $code"
    }
    val arrivalTime = TimeUtils.formatStatusTimestamp(timestampMillis)

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = colors.container),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = BorderStroke(1.dp, colors.border)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .clickable(
                    role = Role.Button,
                    onClick = { isExpanded = true }
                )
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                AlarmIconBadge(icon = icon, tint = colors.accent)
                Spacer(modifier = Modifier.width(10.dp))
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    softWrap = true
                )
                Spacer(modifier = Modifier.width(4.dp))
                Icon(
                    imageVector = Icons.Filled.ChevronRight,
                    contentDescription = "Details anzeigen",
                    tint = colors.accent.copy(alpha = 0.75f),
                    modifier = Modifier.size(20.dp)
                )
            }
            Text(
                text = arrivalTime,
                modifier = Modifier.padding(start = 42.dp),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (isExpanded) {
        SystemStatusDetailDialog(
            code = code,
            statusKey = statusKey,
            timestampMillis = timestampMillis,
            colors = colors,
            icon = icon,
            onClose = { isExpanded = false }
        )
    }
}

@Composable
private fun AlarmIconBadge(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    tint: Color
) {
    Box(
        modifier = Modifier
            .size(32.dp),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun SystemStatusDetailDialog(
    code: Int,
    statusKey: String,
    timestampMillis: Long?,
    colors: AlarmCardColors,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val info = StatusCatalog.lookup(statusKey)
    val visibleState = remember {
        MutableTransitionState(false).apply { targetState = true }
    }
    val severityLabel = when (info.severity) {
        StatusSeverity.INFO_GRAY -> "Info"
        StatusSeverity.WARNING_YELLOW -> "Warnung"
        StatusSeverity.CRITICAL_RED -> "Kritisch"
    }

    Dialog(onDismissRequest = onClose) {
        AnimatedVisibility(
            visibleState = visibleState,
            enter = fadeIn() + scaleIn(
                initialScale = 0.88f,
                animationSpec = spring(
                    dampingRatio = Spring.DampingRatioMediumBouncy,
                    stiffness = Spring.StiffnessMediumLow
                )
            )
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surfaceContainerHigh
                ),
                elevation = CardDefaults.cardElevation(defaultElevation = 6.dp),
                border = dashboardCardBorder()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 600.dp)
                        .padding(20.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            AlarmIconBadge(icon = icon, tint = colors.accent)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = "Systemmeldung",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                softWrap = true
                            )
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = "Schließen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = severityLabel,
                                modifier = Modifier
                                    .background(colors.accent.copy(alpha = 0.15f), CircleShape)
                                    .padding(horizontal = 12.dp, vertical = 6.dp),
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent
                            )
                            Text(
                                text = "Code $code",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Text(
                            text = info.title,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = true
                        )
                        Text(
                            text = info.description,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            softWrap = true
                        )
                        Text(
                            text = TimeUtils.formatStatusTimestamp(timestampMillis),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.Medium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun FourHourMetricChart(
    title: String,
    unit: String,
    values: List<DataPoint>,
    minValue: Double,
    maxValue: Double,
    yPadding: Double,
    minimumSpan: Double,
    fallbackCenter: Double,
    decimals: Int,
    referenceValues: List<Double>,
    referenceLabel: String,
    hapticFeedbackEnabled: Boolean
) {
    val now = remember(values) { System.currentTimeMillis() }
    val rangeStart = now - FOUR_HOURS_MILLIS
    val validValues = remember(values, now, minValue, maxValue) {
        filterFourHourWindow(
            points = values,
            nowMillis = now,
            minValue = minValue,
            maxValue = maxValue
        )
    }
    val yAxisRange = remember(validValues, yPadding, minimumSpan, fallbackCenter) {
        calculateDynamicYAxisRange(
            values = validValues.map { it.value },
            padding = yPadding,
            minimumSpan = minimumSpan,
            fallbackCenter = fallbackCenter
        )
    }
    val yAxisSpan = (yAxisRange.maxValue - yAxisRange.minValue).coerceAtLeast(1e-6)
    val format = remember(decimals) {
        DecimalFormat(
            if (decimals == 1) "0.0" else "0.00",
            DecimalFormatSymbols(Locale.GERMANY)
        )
    }

    var scrubbingInfo by remember { mutableStateOf<MetricScrubbingInfo?>(null) }
    var lastHapticIndex by remember { mutableStateOf<Int?>(null) }
    val hapticFeedback = LocalHapticFeedback.current
    val view = LocalView.current
    val density = LocalDensity.current
    val latestHapticFeedbackEnabled = rememberUpdatedState(hapticFeedbackEnabled)
    val latestValidValues = rememberUpdatedState(validValues)
    val latestYAxisRange = rememberUpdatedState(yAxisRange)
    val latestNow = rememberUpdatedState(now)

    fun updateHapticIndex(x: Float, width: Int) {
        if (width <= 0) return
        val hapticIndex = ((x.coerceIn(0f, width.toFloat()) / width) * 48f).toInt().coerceIn(0, 48)
        if (hapticIndex != lastHapticIndex) {
            lastHapticIndex = hapticIndex
            if (latestHapticFeedbackEnabled.value) {
                if (!view.performHapticFeedback(HapticFeedbackConstants.CLOCK_TICK)) {
                    hapticFeedback.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                }
            }
        }
    }

    val latestValue = validValues.lastOrNull()?.let { "${format.format(it.value)} $unit" } ?: "–"
    val detailText = formatMetricScrubbingDetail(
        info = scrubbingInfo,
        unit = unit,
        decimals = decimals,
        format = format
    )

    val lineColor = MaterialTheme.colorScheme.primary
    val referenceColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.65f)
    val gridColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)
    val cursorColor = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.75f)
    val cursorBorderColor = MaterialTheme.colorScheme.surface
    val visibleReferenceValues = remember(referenceValues, yAxisRange) {
        referenceValues.filter { it in yAxisRange.minValue..yAxisRange.maxValue }
    }
    val fillBrush = remember(density, lineColor) {
        with(density) {
            Brush.verticalGradient(
                colors = listOf(
                    lineColor.copy(alpha = 0.24f),
                    lineColor.copy(alpha = 0.02f)
                ),
                startY = 0f,
                endY = 112.dp.toPx()
            )
        }
    }
    val cursorPathEffect = remember(density) {
        with(density) {
            PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx()))
        }
    }

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = dashboardCardBorder()
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = latestValue,
                    style = MaterialTheme.typography.titleMedium.copy(fontFeatureSettings = "tnum"),
                    fontWeight = FontWeight.SemiBold,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = referenceLabel,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = detailText,
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 20.dp),
                textAlign = TextAlign.Start,
                style = MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum"),
                color = if (scrubbingInfo == null) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    MaterialTheme.colorScheme.onSurface
                },
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(10.dp))
            if (validValues.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(112.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Keine Daten in den letzten 4 Std.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Column(
                        modifier = Modifier.height(112.dp),
                        verticalArrangement = Arrangement.SpaceBetween
                    ) {
                        for (step in 4 downTo 0) {
                            val value = yAxisRange.minValue + yAxisSpan * step / 4.0
                            Text(
                                text = "${format.format(value)} $unit",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1
                            )
                        }
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Canvas(
                        modifier = Modifier
                            .weight(1f)
                            .height(112.dp)
                            .pointerInput(Unit) {
                                fun updateScrubbingInfo(x: Float) {
                                    val width = size.width.toFloat()
                                    val height = size.height.toFloat()
                                    if (width <= 0f || height <= 0f) return
                                    scrubbingInfo = calculateFourHourScrubbingInfo(
                                        x = x,
                                        width = width,
                                        chartHeight = height,
                                        nowMillis = latestNow.value,
                                        yAxisRange = latestYAxisRange.value,
                                        points = latestValidValues.value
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
                                val rawPoints = validValues.map { point ->
                                    val xFraction = (
                                        (point.timestamp.coerceAtMost(now) - rangeStart).toDouble() /
                                            FOUR_HOURS_MILLIS
                                        ).toFloat().coerceIn(0f, 1f)
                                    val yFraction = ((point.value - yAxisRange.minValue) / yAxisSpan).toFloat()
                                    Offset(
                                        x = xFraction * size.width,
                                        y = ((1f - yFraction) * size.height).coerceIn(0f, size.height)
                                    )
                                }
                                val stepPoints = buildStepBeforeVertices(rawPoints)
                                val linePath = Path()
                                val fillPath = Path()
                                if (stepPoints.isNotEmpty()) {
                                    val first = stepPoints.first()
                                    val last = stepPoints.last()
                                    linePath.moveTo(first.x, first.y)
                                    fillPath.moveTo(first.x, size.height)
                                    fillPath.lineTo(first.x, first.y)
                                    for (index in 1 until stepPoints.size) {
                                        val vertex = stepPoints[index]
                                        linePath.lineTo(vertex.x, vertex.y)
                                        fillPath.lineTo(vertex.x, vertex.y)
                                    }
                                    fillPath.lineTo(last.x, size.height)
                                    fillPath.close()
                                }
                                val referenceYPositions = visibleReferenceValues.map { reference ->
                                    size.height *
                                        (1f - ((reference - yAxisRange.minValue) / yAxisSpan).toFloat())
                                }
                                val lineStroke = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round)
                                val cursorStrokeWidth = 1.5.dp.toPx()

                                onDrawBehind {
                                    if (size.width <= 0f || size.height <= 0f) return@onDrawBehind
                                    for (step in 0..4) {
                                        val y = size.height * step / 4f
                                        drawLine(
                                            color = gridColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    }
                                    referenceYPositions.forEach { y ->
                                        drawLine(
                                            color = referenceColor,
                                            start = Offset(0f, y),
                                            end = Offset(size.width, y),
                                            strokeWidth = 1.dp.toPx()
                                        )
                                    }
                                    if (stepPoints.isNotEmpty()) {
                                        drawPath(path = fillPath, brush = fillBrush)
                                        drawPath(path = linePath, color = lineColor, style = lineStroke)
                                    }
                                    scrubbingInfo?.let { info ->
                                        drawLine(
                                            color = cursorColor,
                                            start = Offset(info.xPos, 0f),
                                            end = Offset(info.xPos, size.height),
                                            strokeWidth = cursorStrokeWidth,
                                            pathEffect = cursorPathEffect
                                        )
                                        info.yPos?.let { yPos ->
                                            drawCircle(
                                                color = cursorBorderColor,
                                                radius = 5.dp.toPx(),
                                                center = Offset(info.xPos, yPos)
                                            )
                                            drawCircle(
                                                color = lineColor,
                                                radius = 3.5.dp.toPx(),
                                                center = Offset(info.xPos, yPos)
                                            )
                                        }
                                    }
                                }
                            }
                    ) {}
                }
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text("vor 4 Std.", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("Jetzt", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
        }
    }
}

@Composable
private fun SystemInfoCard(systemVersion: String?, gridProfileVersion: String?) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = dashboardCardBorder()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = "Anlage & System",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            InfoRow("System", "800 Wp Solar-Anlage (Demo)")
            InfoRow("Solarmodul", "1× 300 Wp, polykristallin / blau")
            InfoRow("Modulaufbau", "Single-Zone, nicht bifazial")
            InfoRow("Montage & Neigung", "Solaranlage-Geländer, 45°")
            InfoRow("Firmware-Version", systemVersion.nonEmptyOrDash())
            InfoRow("Netzprofil", gridProfileVersion.nonEmptyOrDash())
        }
    }
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            modifier = Modifier.weight(1f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = value,
            modifier = Modifier.weight(1.2f),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = androidx.compose.ui.text.style.TextAlign.End
        )
    }
}

private fun String?.nonEmptyOrDash(): String = this?.takeIf { it.isNotBlank() } ?: "–"

internal data class YAxisRange(val minValue: Double, val maxValue: Double)

internal fun calculateYAxisRange(
    values: List<Double>,
    referenceValues: List<Double>,
    minimumSpan: Double
): YAxisRange {
    val rangeValues = (values + referenceValues).filter { it.isFinite() }
    val min = rangeValues.minOrNull() ?: 0.0
    val max = rangeValues.maxOrNull() ?: min
    val center = (min + max) / 2.0
    val span = maxOf(max - min, minimumSpan)
    val padding = span * 0.1
    return YAxisRange(
        minValue = center - span / 2.0 - padding,
        maxValue = center + span / 2.0 + padding
    )
}

internal fun calculateDynamicYAxisRange(
    values: List<Double>,
    padding: Double,
    minimumSpan: Double,
    fallbackCenter: Double
): YAxisRange {
    val finiteValues = values.filter { it.isFinite() }
    if (finiteValues.isEmpty()) {
        val half = maxOf(minimumSpan / 2.0, padding)
        return YAxisRange(minValue = fallbackCenter - half, maxValue = fallbackCenter + half)
    }
    val dataMin = finiteValues.min()
    val dataMax = finiteValues.max()
    val dataSpan = dataMax - dataMin
    return if (dataSpan < minimumSpan) {
        val center = (dataMin + dataMax) / 2.0
        val half = maxOf(minimumSpan / 2.0, padding)
        YAxisRange(minValue = center - half, maxValue = center + half)
    } else {
        YAxisRange(minValue = dataMin - padding, maxValue = dataMax + padding)
    }
}

@Immutable
internal data class MetricScrubbingInfo(
    val timeFormatted: String,
    val value: Double?,
    val xPos: Float,
    val yPos: Float?
)

internal fun filterFourHourWindow(
    points: List<DataPoint>,
    nowMillis: Long,
    minValue: Double,
    maxValue: Double
): List<DataPoint> {
    val rangeStart = nowMillis - FOUR_HOURS_MILLIS
    return points
        .filter {
            it.timestamp in rangeStart..(nowMillis + FIVE_MINUTES_MILLIS) &&
                it.value.isFinite() &&
                it.value in minValue..maxValue
        }
        .sortedBy { it.timestamp }
}

internal fun calculateFourHourScrubbingInfo(
    x: Float,
    width: Float,
    chartHeight: Float,
    nowMillis: Long,
    yAxisRange: YAxisRange,
    points: List<DataPoint>
): MetricScrubbingInfo {
    val clampedX = x.coerceIn(0f, width)
    val rangeStart = nowMillis - FOUR_HOURS_MILLIS
    val touchTimestamp = rangeStart + ((clampedX / width) * FOUR_HOURS_MILLIS).toLong()
    val nearest = points.minByOrNull { abs(it.timestamp - touchTimestamp) }
    val value = nearest
        ?.takeIf { abs(it.timestamp - touchTimestamp) <= SCRUBBING_TOLERANCE_MILLIS }
        ?.value
    val yAxisSpan = (yAxisRange.maxValue - yAxisRange.minValue).coerceAtLeast(1e-6)
    val yPos = value?.let {
        val yFraction = ((it - yAxisRange.minValue) / yAxisSpan).toFloat()
        ((1f - yFraction) * chartHeight).coerceIn(0f, chartHeight)
    }
    return MetricScrubbingInfo(
        timeFormatted = TimeUtils.formatTime(Instant.ofEpochMilli(touchTimestamp)),
        value = value,
        xPos = clampedX,
        yPos = yPos
    )
}

internal fun buildStepBeforeVertices(points: List<Offset>): List<Offset> {
    if (points.isEmpty()) return emptyList()
    val vertices = ArrayList<Offset>(points.size * 2 - 1)
    vertices.add(points.first())
    for (index in 1 until points.size) {
        val prev = points[index - 1]
        val curr = points[index]
        vertices.add(Offset(prev.x, curr.y))
        vertices.add(curr)
    }
    return vertices
}

internal fun formatMetricScrubbingDetail(
    info: MetricScrubbingInfo?,
    unit: String,
    decimals: Int,
    format: DecimalFormat? = null
): String {
    if (info == null) return "Tippen oder wischen für Details"
    val numberFormat = format ?: DecimalFormat(
        if (decimals == 1) "0.0" else "0.00",
        DecimalFormatSymbols(Locale.GERMANY)
    )
    val valueText = info.value
        ?.takeIf { it.isFinite() }
        ?.let { "${numberFormat.format(it)} $unit" }
        ?: "–"
    return "${info.timeFormatted} Uhr • $valueText"
}

private const val FOUR_HOURS_MILLIS = 4 * 60 * 60 * 1000L
private const val FIVE_MINUTES_MILLIS = 5 * 60 * 1000L
private const val SCRUBBING_TOLERANCE_MILLIS = 25 * 60 * 1000L
