package io.github.solarappshowcase.app.ui.components

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import io.github.solarappshowcase.app.ui.theme.dashboardCardBorder
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.usecase.BestValueCalculator
import io.github.solarappshowcase.app.util.FormatUtils
import io.github.solarappshowcase.app.util.TimeUtils
import java.time.Instant

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun YearlyHistoryChart(
    historyYear: List<DataPoint>,
    modifier: Modifier = Modifier
) {
    var selectedPoint by remember { mutableStateOf<DataPoint?>(null) }
    val scrollState = rememberScrollState()
    var hasInitialScrolled by remember { mutableStateOf(false) }
    val bestMonth = remember(historyYear) {
        BestValueCalculator.bestMonthIndex(historyYear.map { it.value })?.let(historyYear::get)
    }
    val yTicks = remember(historyYear) {
        calculateDynamicYAxis(
            values = historyYear.map { it.value.toFloat() },
            minAxisMax = 0.5f
        )
    }

    // Automatisch nach rechts zu den neuesten Monaten scrollen
    LaunchedEffect(historyYear.isNotEmpty()) {
        if (shouldScrollToInitialEnd(historyYear.isNotEmpty(), hasInitialScrolled)) {
            scrollState.scrollTo(scrollState.maxValue)
            hasInitialScrolled = true
        }
    }

    Card(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceContainer
        ),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp),
        border = dashboardCardBorder()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Jahresübersicht (12 Monate)",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                bestMonth?.let { point ->
                    BestValueBadge(
                        BestValueCalculator.formatBestMonth(point.value, point.timestamp)
                    )
                }
                Text(
                    text = "Einheit: kWh",
                    style = MaterialTheme.typography.labelMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                )
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (historyYear.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(190.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Keine Daten vorhanden",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                val yMax = yTicks.last()
                // Mindestbreite für Jahresbalken: 56 dp
                val barWidthDp = 56.dp
                val barSpacingDp = 16.dp
                val totalSlotWidthDp = barWidthDp + barSpacingDp
                val chartHeightDp = 190.dp
                val chartHeightPx = with(LocalDensity.current) { chartHeightDp.toPx() }
                val yearlyBarGradient = remember(chartHeightPx) {
                    Brush.verticalGradient(
                        colors = listOf(Color(0xFF0284C7), Color(0xFF60A5FA)),
                        startY = chartHeightPx,
                        endY = 0f
                    )
                }

                // INVARIANT: The fixed axis stays outside the clipped scroll viewport.
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(chartHeightDp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    val totalBars = historyYear.size
                    val totalWidthDp = totalSlotWidthDp * totalBars + 24.dp
                    ChartYAxisLabels(
                        ticks = yTicks,
                        modifier = Modifier
                            .fillMaxHeight()
                            .wrapContentWidth(Alignment.End),
                        topInset = 24.dp,
                        bottomInset = 24.dp,
                        unitLabel = "kWh"
                    )
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clipToBounds()
                            .horizontalScroll(scrollState)
                    ) {
                        Canvas(
                            modifier = Modifier
                                .width(totalWidthDp)
                                .height(chartHeightDp)
                                .pointerInput(historyYear) {
                                    detectTapGestures { offset ->
                                        val barTotalPx = totalSlotWidthDp.toPx()
                                        val index = (offset.x / barTotalPx)
                                            .toInt()
                                            .coerceIn(0, totalBars - 1)
                                        selectedPoint = historyYear.getOrNull(index)
                                    }
                                }
                        ) {
                            val barWidthPx = barWidthDp.toPx()
                            val barSpacingPx = barSpacingDp.toPx()
                            val topLabelSpace = 24.dp.toPx()
                            val bottomLabelSpace = 24.dp.toPx()
                            val usableHeight = size.height - topLabelSpace - bottomLabelSpace

                            historyYear.forEachIndexed { index, dp ->
                                val x = index * (barWidthPx + barSpacingPx) + 8.dp.toPx()
                                val rawValueKwh = dp.value.toFloat()
                                val valueKwh = if (rawValueKwh.isFinite()) {
                                    rawValueKwh.coerceIn(0f, yMax)
                                } else {
                                    0f
                                }
                                val barHeight = ((valueKwh / yMax) * usableHeight).coerceIn(4f, usableHeight)
                                val y = topLabelSpace + usableHeight - barHeight

                                val isSelected = selectedPoint == dp

                                drawRoundRect(
                                    brush = yearlyBarGradient,
                                    topLeft = Offset(x, y),
                                    size = Size(barWidthPx, barHeight),
                                    cornerRadius = CornerRadius(5.dp.toPx(), 5.dp.toPx()),
                                    alpha = if (isSelected) 1f else 0.88f
                                )

                                if (isSelected) {
                                    drawRoundRect(
                                        color = Color.White,
                                        topLeft = Offset(x - 1.dp.toPx(), y - 1.dp.toPx()),
                                        size = Size(barWidthPx + 2.dp.toPx(), barHeight + 2.dp.toPx()),
                                        cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                                        style = androidx.compose.ui.graphics.drawscope.Stroke(width = 1.5.dp.toPx())
                                    )
                                }
                            }
                        }

                        // Wert in kWh mit zwei Nachkommastellen direkt über jedem Balken
                        Row(
                            modifier = Modifier
                                .width(totalWidthDp)
                                .align(Alignment.TopStart)
                                .padding(top = 4.dp)
                        ) {
                            historyYear.forEach { dp ->
                                val valueText = FormatUtils.formatYearlyBarValue(dp.value)
                                Box(
                                    modifier = Modifier
                                        .width(totalSlotWidthDp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    // INVARIANT: Selection changes only label color; fixed typography preserves each bar slot width.
                                    // INVARIANT: Unit is shown by the header and axis; keep labels compact and on one line.
                                    Text(
                                        text = valueText,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.sp,
                                            fontWeight = FontWeight.SemiBold,
                                            color = if (selectedPoint == dp) {
                                                MaterialTheme.colorScheme.primary
                                            } else {
                                                MaterialTheme.colorScheme.onSurface
                                            }
                                        ),
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        // Monatskürzel unter jedem Balken
                        Row(
                            modifier = Modifier
                                .width(totalWidthDp)
                                .align(Alignment.BottomStart)
                                .padding(bottom = 2.dp)
                        ) {
                            historyYear.forEach { dp ->
                                val monthLabel = TimeUtils.formatMonthYear(Instant.ofEpochMilli(dp.timestamp))
                                Box(
                                    modifier = Modifier
                                        .width(totalSlotWidthDp),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Text(
                                        text = monthLabel,
                                        style = MaterialTheme.typography.labelMedium.copy(
                                            fontSize = 11.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
