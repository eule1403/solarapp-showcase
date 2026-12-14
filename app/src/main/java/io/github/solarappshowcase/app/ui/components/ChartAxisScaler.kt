package io.github.solarappshowcase.app.ui.components

import io.github.solarappshowcase.app.util.FormatUtils
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.pow

fun xAxisTickStepHours(chartWidthDp: Float): Int =
    if (chartWidthDp >= 560f) 2 else 4

/**
 * Pure Kotlin axis scaling for chart data, kept independent of Compose so its edge cases stay unit-testable.
 */
internal fun calculateDynamicYAxis(
    values: List<Float>,
    minAxisMax: Float,
    tickCount: Int = 5,
    headroomFactor: Float = 1.15f
): List<Float> {
    require(tickCount >= 1) { "tickCount must be at least 1" }
    require(minAxisMax > 0f && minAxisMax.isFinite()) { "minAxisMax must be finite and positive" }
    require(headroomFactor > 0f && headroomFactor.isFinite()) {
        "headroomFactor must be finite and positive"
    }

    val rawMax = values.asSequence()
        .filter { it.isFinite() }
        .maxOfOrNull { it.coerceAtLeast(0f) }
        ?: 0f
    val targetMax = maxOf(rawMax.toDouble() * headroomFactor, minAxisMax.toDouble())
    // INVARIANT: Round upward so neither the requested headroom nor the minimum axis range is clipped.
    var step = niceCeiling(targetMax / tickCount)
    var yMax = (step * tickCount).toFloat()
    if (yMax < targetMax.toFloat()) {
        step = niceCeiling(step * (1.0 + FLOAT_ROUNDING_TOLERANCE * 10.0))
        yMax = (step * tickCount).toFloat()
    }

    return (0..tickCount).map { index ->
        when (index) {
            0 -> 0f
            tickCount -> yMax
            else -> (step * index).toFloat()
        }
    }
}

internal fun calculateSolarPowerYAxisTicks(
    actualValues: List<Double>,
    forecastValues: List<Double>?,
    isHistoricalMode: Boolean
): List<Float> {
    val actualMaximum = actualValues.asSequence()
        .filter { it.isFinite() && it >= 0.0 }
        .maxOrNull() ?: 0.0
    val forecastMaximum = if (isHistoricalMode) {
        0.0
    } else {
        forecastValues.orEmpty().asSequence()
            .filter { it.isFinite() && it >= 0.0 }
            .maxOrNull() ?: 0.0
    }

    return calculateDynamicYAxis(
        values = listOf(maxOf(actualMaximum, forecastMaximum).toFloat()),
        minAxisMax = 10f,
        headroomFactor = 1f
    )
}

internal fun formatYAxisTick(value: Float): String =
    FormatUtils.formatOneDecimal(value.toDouble()).removeSuffix(",0")

internal fun monthlyYAxisUnit(yMaxKwh: Float): String =
    if (yMaxKwh < 1f) "Wh" else "kWh"

// INVARIANT: Monthly scaling uses measured yields only; the 1 kWh target line must not expand the axis.
internal fun calculateMonthlyHistoryYAxisTicks(historyValuesWh: List<Double>): List<Float> =
    calculateDynamicYAxis(
        values = historyValuesWh.map { (it / 1000.0).toFloat() },
        minAxisMax = 0.05f
    )

internal fun formatMonthlyYAxisTick(valueKwh: Float, yMaxKwh: Float): String =
    formatYAxisTick(if (yMaxKwh < 1f) valueKwh * 1000f else valueKwh)

private fun niceCeiling(value: Double): Double {
    val magnitude = 10.0.pow(floor(log10(value)))
    val fraction = value / magnitude
    val niceFraction = when {
        fraction <= 1.0 + FLOAT_ROUNDING_TOLERANCE -> 1.0
        fraction <= 2.0 + FLOAT_ROUNDING_TOLERANCE -> 2.0
        fraction <= 2.5 + FLOAT_ROUNDING_TOLERANCE -> 2.5
        fraction <= 5.0 + FLOAT_ROUNDING_TOLERANCE -> 5.0
        else -> 10.0
    }
    return niceFraction * magnitude
}

// INVARIANT: Decimal Float inputs can widen just above nice boundaries; the final yMax is checked against the target.
private const val FLOAT_ROUNDING_TOLERANCE = 1e-6
