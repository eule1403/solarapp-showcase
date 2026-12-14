package io.github.solarappshowcase.app.ui.components

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.ChevronRight
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeviceThermostat
import androidx.compose.material.icons.filled.ElectricMeter
import androidx.compose.material.icons.filled.Speed
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import io.github.solarappshowcase.app.domain.usecase.SavingsCalculator
import io.github.solarappshowcase.app.ui.theme.SolarAmber
import io.github.solarappshowcase.app.ui.theme.SolarCoolBlue
import io.github.solarappshowcase.app.ui.theme.SolarGold
import io.github.solarappshowcase.app.ui.theme.SolarGreen
import io.github.solarappshowcase.app.ui.theme.SolarOrange
import io.github.solarappshowcase.app.ui.theme.SolarRed
import io.github.solarappshowcase.app.ui.theme.dashboardCardBorder
import io.github.solarappshowcase.app.util.FormatUtils
import io.github.solarappshowcase.app.util.AppSettings
import io.github.solarappshowcase.app.util.TimeUtils
import io.github.solarappshowcase.app.data.local.DemoSolarRepository
import java.time.LocalDate

@Composable
fun MetricCardsSection(
    data: SolarDashboardData,
    settings: AppSettings = AppSettings.DEFAULT,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        // 1. 2-column Grid: Tagesertrag & Gesamtertrag
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            YieldDayCard(
                yieldDay = data.yieldDay,
                curveActual = data.curveActual,
                hourlyForecastPoints = data.curveForecast,
                settings = settings,
                modifier = Modifier.weight(1f)
            )
            YieldTotalCard(
                yieldTotal = data.yieldTotal,
                settings = settings,
                modifier = Modifier.weight(1f)
            )
        }

        // 2. 2-column Grid: Temperatur & Effizienz
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            TemperatureCard(
                temp = data.temp,
                tempMin = data.tempMin,
                tempMinTimestampMillis = data.tempMinTimestampMillis,
                tempMax = data.tempMax,
                tempMaxTimestampMillis = data.tempMaxTimestampMillis,
                modifier = Modifier.weight(1f)
            )
            EfficiencyCard(
                efficiency = data.efficiency,
                efficiencyHistory = data.efficiencyHistory,
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
fun YieldDayCard(
    yieldDay: Double?,
    curveActual: List<DataPoint> = emptyList(),
    hourlyForecastPoints: List<DataPoint> = emptyList(),
    settings: AppSettings = AppSettings.DEFAULT,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    // Threshold colors: 0-700 Wh -> Green, 700-800 Wh -> Orange, >= 800 Wh -> Gold
    val rawYield = yieldDay ?: 0.0
    val color = when {
        rawYield >= 800.0 -> SolarGold
        rawYield >= 700.0 -> SolarOrange
        else -> SolarGreen
    }

    SmallMetricCard(
        title = "Tagesertrag",
        value = FormatUtils.formatYieldDay(yieldDay),
        icon = Icons.Default.CalendarToday,
        tint = color,
        modifier = modifier,
        onClick = { isExpanded = true }
    )

    if (isExpanded) {
        val today = LocalDate.now(TimeUtils.LONDON_ZONE)
        val dailyPeak = remember(curveActual, today) {
            MetricPopupCalculator.calculateDailyPeak(curveActual, today)
        }
        val demoTargetKwh = DemoSolarRepository.DAILY_TARGET_WH / 1000.0
        val demoGoal = yieldDay?.let { actualWh ->
            val actualKwh = actualWh / 1000.0
            val progressPercent = if (demoTargetKwh > 0) (actualKwh / demoTargetKwh) * 100.0 else 0.0
            Triple(actualKwh, demoTargetKwh, progressPercent)
        }
        val activeFeedIn = remember(curveActual, today) {
            MetricPopupCalculator.calculateActiveFeedIn(curveActual, today)
        }
        val routerEquivalent = remember(yieldDay) {
            MetricPopupCalculator.calculateRouterEquivalent(yieldDay)
        }
        val dailySavings = remember(yieldDay, settings) {
            MetricPopupCalculator.calculateDailySavings(
                yieldDayWh = yieldDay,
                electricityPriceEurPerKwh = settings.electricityPriceEurPerKwh,
                selfConsumptionPercent = settings.selfConsumptionPercent
            )
        }

        MetricDetailDialog(
            title = "Tagesertrag",
            icon = Icons.Default.CalendarToday,
            tint = color,
            primaryLabel = "Aktuell",
            primaryValue = FormatUtils.formatYieldDay(yieldDay),
            onClose = { isExpanded = false }
        ) {
            DetailMetricRow(
                label = dailyPeak?.let {
                    "Heutiger Spitzenwert (${TimeUtils.formatTimeWithUhr(it.timestampMillis)})"
                } ?: "Heutiger Spitzenwert",
                value = dailyPeak?.let { peak ->
                    "${FormatUtils.formatPowerOneDecimal(peak.watt)} " +
                        "(${FormatUtils.formatPercentOneDecimal(
                            MetricPopupCalculator.calculateModuleUtilizationPercent(peak.watt)
                        )} von 300 Wp)"
                } ?: "–"
            )
            demoGoal?.let { (actualKwh, targetKwh, progressPercent) ->
                DetailMetricRow(
                    label = "Tagesziel",
                    value = "${FormatUtils.formatKwhTwoDecimals(actualKwh)} von " +
                        "${FormatUtils.formatKwhTwoDecimals(targetKwh)} " +
                        "(${FormatUtils.formatPercentOneDecimal(progressPercent)})"
                )
            }
            DetailMetricRow(
                label = "Aktive Einspeisezeit heute",
                value = activeFeedIn?.let { active ->
                    val hours = active.durationMinutes / 60
                    val minutes = active.durationMinutes % 60
                    "$hours Std. $minutes Min. " +
                        "(${TimeUtils.formatTimeWithUhr(active.startTimestampMillis)} – " +
                        "${TimeUtils.formatTimeWithUhr(active.endTimestampMillis)})"
                } ?: "Heute noch keine Einspeisung"
            )
            DetailMetricRow(
                label = "Ersparnis heute",
                value = FormatUtils.formatEuro(dailySavings.savedMoneyEuro)
            )
            DetailMetricRow(
                label = "CO₂ vermieden heute",
                value = FormatUtils.formatCo2KgTwoDecimals(dailySavings.avoidedCo2Kg)
            )
            routerEquivalent?.let { equivalent ->
                HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                Text(
                    text = "Das entspricht etwa ${FormatUtils.formatOneDecimal(equivalent.operatingHours)} " +
                        "Stunden Betrieb eines typischen 10-W-Routers.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

@Composable
fun YieldTotalCard(
    yieldTotal: Double?,
    settings: AppSettings = AppSettings.DEFAULT,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    val tint = MaterialTheme.colorScheme.primary

    SmallMetricCard(
        title = "Gesamtertrag",
        value = FormatUtils.formatYieldTotal(yieldTotal),
        icon = Icons.Default.ElectricMeter,
        tint = tint,
        modifier = modifier,
        onClick = { isExpanded = true }
    )

    if (isExpanded) {
        val savings = remember(yieldTotal, settings) {
            SavingsCalculator.calculate(
                yieldTotal = yieldTotal,
                electricityPriceEurPerKwh = settings.electricityPriceEurPerKwh,
                systemCostEur = settings.systemCostEur,
                selfConsumptionPercent = settings.selfConsumptionPercent
            )
        }

        MetricDetailDialog(
            title = "Gesamtertrag",
            icon = Icons.Default.ElectricMeter,
            tint = tint,
            primaryLabel = "Aktuell",
            primaryValue = FormatUtils.formatYieldTotal(yieldTotal),
            onClose = { isExpanded = false }
        ) {
            DetailMetricRow(
                label = "Kosten gespart",
                value = FormatUtils.formatEuro(savings.savedMoneyEuro)
            )
            DetailMetricRow(
                label = "CO₂ vermieden",
                value = FormatUtils.formatCo2KgOneDecimal(savings.avoidedCo2Kg)
            )
            DetailMetricRow(
                label = "Gratis-Strom in",
                value = if (savings.daysUntilAmortized == 0) {
                    "Amortisiert!"
                } else {
                    "${savings.daysUntilAmortized} Tage"
                }
            )
        }
    }
}

@Composable
fun TemperatureCard(
    temp: Double?,
    tempMin: Double? = null,
    tempMinTimestampMillis: Long? = null,
    tempMax: Double? = null,
    tempMaxTimestampMillis: Long? = null,
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    // Threshold: < 10 -> CoolBlue, 10-44 -> Green, 44-52 -> Yellow/Amber, >= 52 -> Red
    val currentTemp = temp ?: 20.0
    val color = when {
        temp == null -> MaterialTheme.colorScheme.onSurfaceVariant
        currentTemp < 10.0 -> SolarCoolBlue
        currentTemp <= 44.0 -> SolarGreen
        currentTemp <= 52.0 -> SolarAmber
        else -> SolarRed
    }

    SmallMetricCard(
        title = "Temperatur",
        value = FormatUtils.formatTemperature(temp),
        icon = Icons.Default.DeviceThermostat,
        tint = color,
        modifier = modifier,
        onClick = { isExpanded = true }
    )

    if (isExpanded) {
        MetricDetailDialog(
            title = "Temperatur",
            icon = Icons.Default.DeviceThermostat,
            tint = color,
            primaryLabel = "Aktuell",
            primaryValue = FormatUtils.formatTemperature(temp),
            onClose = { isExpanded = false }
        ) {
            DetailMetricRow(
                label = "Tageshöchstwert" + (tempMaxTimestampMillis
                    ?.let { " (${TimeUtils.formatTimeWithUhr(it)})" } ?: ""),
                value = FormatUtils.formatTemperature(tempMax)
            )
            DetailMetricRow(
                label = "Tagestiefstwert" + (tempMinTimestampMillis
                    ?.let { " (${TimeUtils.formatTimeWithUhr(it)})" } ?: ""),
                value = FormatUtils.formatTemperature(tempMin)
            )
        }
    }
}

@Composable
fun EfficiencyCard(
    efficiency: Double?,
    efficiencyHistory: List<DataPoint> = emptyList(),
    modifier: Modifier = Modifier
) {
    var isExpanded by remember { mutableStateOf(false) }
    // Threshold: < 90 -> Red, 90-94 -> Amber, >= 94 -> Green
    val currentEff = efficiency ?: 95.0
    val color = when {
        efficiency == null -> MaterialTheme.colorScheme.onSurfaceVariant
        currentEff < 90.0 -> SolarRed
        currentEff < 94.0 -> SolarAmber
        else -> SolarGreen
    }

    SmallMetricCard(
        title = "Effizienz",
        value = FormatUtils.formatEfficiency(efficiency),
        icon = Icons.Default.Speed,
        tint = color,
        modifier = modifier,
        onClick = { isExpanded = true }
    )

    if (isExpanded) {
        val today = LocalDate.now(TimeUtils.LONDON_ZONE)
        val stats = remember(efficiencyHistory, today) {
            MetricPopupCalculator.calculateEfficiencyStats(efficiencyHistory, today)
        }

        MetricDetailDialog(
            title = "Effizienz",
            icon = Icons.Default.Speed,
            tint = color,
            primaryLabel = "Aktuell",
            primaryValue = FormatUtils.formatEfficiency(efficiency),
            onClose = { isExpanded = false }
        ) {
            DetailMetricRow(
                label = "Tages-Durchschnitt",
                value = stats?.averagePercent?.let(FormatUtils::formatEfficiency) ?: "–"
            )
            DetailMetricRow(
                label = "Tages-Bestwert" + (stats?.bestTimestampMillis
                    ?.let { " (${TimeUtils.formatTimeWithUhr(it)})" } ?: ""),
                value = stats?.bestPercent?.let(FormatUtils::formatEfficiency) ?: "–"
            )
        }
    }
}

@Composable
fun SmallMetricCard(
    title: String,
    value: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    Card(
        modifier = modifier
            .heightIn(min = 48.dp)
            .then(
                if (onClick != null) {
                    Modifier.clickable(role = Role.Button, onClick = onClick)
                } else {
                    Modifier
                }
            ),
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
                .padding(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium.copy(
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 13.sp
                    ),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.width(6.dp))
                MetricIconBadge(icon = icon, tint = tint)
            }

            Spacer(modifier = Modifier.height(10.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                val valueParts = remember(value) {
                    val unit = listOf("kWh", "Wh", "W", "°C", "%")
                        .firstOrNull { value.endsWith(" $it") }
                    value.removeSuffix(unit?.let { " $it" } ?: "") to unit
                }
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = valueParts.first,
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .alignByBaseline(),
                        style = MaterialTheme.typography.titleLarge.copy(
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.onSurface,
                            fontSize = 20.sp
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    valueParts.second?.let { unit ->
                        Text(
                            text = unit,
                            modifier = Modifier.alignByBaseline(),
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                fontSize = 20.sp
                            ),
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
                if (onClick != null) {
                    Spacer(modifier = Modifier.width(4.dp))
                    Icon(
                        imageVector = Icons.Default.ChevronRight,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.65f),
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MetricDetailDialog(
    title: String,
    icon: ImageVector,
    tint: Color,
    primaryLabel: String,
    primaryValue: String,
    onClose: () -> Unit,
    content: @Composable ColumnScope.() -> Unit
) {
    BackHandler(onBack = onClose)
    val maxDialogHeight = LocalConfiguration.current.screenHeightDp.dp * 0.85f

    val visibleState = remember {
        MutableTransitionState(false).apply { targetState = true }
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
                        .heightIn(max = maxDialogHeight)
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
                            MetricIconBadge(icon = icon, tint = tint)
                            Spacer(modifier = Modifier.width(10.dp))
                            Text(
                                text = title,
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        IconButton(onClick = onClose, modifier = Modifier.size(48.dp)) {
                            Icon(
                                imageVector = Icons.Default.Close,
                                contentDescription = "Schließen",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = primaryLabel,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = primaryValue,
                        style = MaterialTheme.typography.headlineMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                    HorizontalDivider(color = MaterialTheme.colorScheme.outline)
                    Spacer(modifier = Modifier.height(12.dp))
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f, fill = false)
                            .verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        content()
                    }
                }
            }
        }
    }
}

@Composable
private fun DetailMetricRow(
    label: String,
    value: String,
    subtitle: String? = null
) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Text(
            text = if (subtitle == null) label else "$label ($subtitle)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = value,
            modifier = Modifier.fillMaxWidth(),
            style = MaterialTheme.typography.titleMedium.copy(
                fontWeight = FontWeight.SemiBold,
                fontSize = when {
                    value.length <= 24 -> 16.sp
                    value.length <= 32 -> 14.sp
                    else -> 12.5.sp
                }
            ),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            softWrap = true,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun MetricIconBadge(
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .size(32.dp)
            .clip(CircleShape)
            .background(tint.copy(alpha = 0.15f)),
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
