package io.github.solarappshowcase.app.domain.usecase

import androidx.compose.runtime.Immutable
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.util.TimeUtils
import io.github.solarappshowcase.app.data.local.DemoSolarRepository
import java.time.Duration
import java.time.Instant
import java.time.LocalDate

@Immutable
data class DailyPeakResult(
    val watt: Double,
    val timestampMillis: Long
)

@Immutable
data class DailySavingsResult(
    val savedMoneyEuro: Double,
    val avoidedCo2Kg: Double
)

@Immutable
data class EfficiencyStatsResult(
    val averagePercent: Double,
    val bestPercent: Double,
    val bestTimestampMillis: Long?
)

@Immutable
data class ForecastDailyGoalResult(
    val actualKwh: Double,
    val targetKwh: Double,
    val progressPercent: Double
)

@Immutable
data class ActiveFeedInResult(
    val durationMinutes: Long,
    val startTimestampMillis: Long,
    val endTimestampMillis: Long
)

@Immutable
data class RouterEquivalentResult(val operatingHours: Double)

object MetricPopupCalculator {

    private const val DEFAULT_SELF_CONSUMPTION_PERCENT = 70
    private const val DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH = 0.38
    private const val CO2_KG_PER_KWH = 0.330
    private const val MAX_DAILY_EFFICIENCY_SAMPLES = 1440
    private const val FORECAST_SAMPLE_HOURS = 1 // 1-hour forecast resolution
    private const val TYPICAL_ROUTER_WATT = 10.0

    fun calculateForecastDailyGoal(
        forecastPoints: List<DataPoint>,
        yieldDayWh: Double?,
        date: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)
    ): ForecastDailyGoalResult? {
        val todayForecast = forecastPoints.filter { point ->
            point.value.isFinite() &&
                point.value >= 0.0 &&
                Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date
        }
        if (todayForecast.isEmpty()) return null

        val targetKwh = todayForecast.sumOf { it.value } * FORECAST_SAMPLE_HOURS / 1000.0
        val actualKwh = yieldDayWh?.takeIf { it.isFinite() && it >= 0.0 }?.div(1000.0) ?: 0.0
        val progress = if (targetKwh > 0.0) actualKwh / targetKwh * 100.0 else 0.0
        return ForecastDailyGoalResult(actualKwh, targetKwh, progress)
    }

    fun calculateModuleUtilizationPercent(peakWatt: Double?): Double? =
        peakWatt?.takeIf { it.isFinite() && it >= 0.0 }
            ?.div(DemoSolarRepository.PEAK_POWER_WP)?.times(100.0)

    fun calculateActiveFeedIn(
        todayPowerPoints: List<DataPoint>,
        date: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)
    ): ActiveFeedInResult? {
        val activePoints = todayPowerPoints
            .asSequence()
            .filter { point ->
                point.value.isFinite() &&
                    point.value > 1.0 &&
                    Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date
            }
            .sortedBy { it.timestamp }
            .toList()
        val first = activePoints.firstOrNull() ?: return null
        val last = activePoints.last()
        return ActiveFeedInResult(
            durationMinutes = Duration.ofMillis(last.timestamp - first.timestamp).toMinutes(),
            startTimestampMillis = first.timestamp,
            endTimestampMillis = last.timestamp
        )
    }

    fun calculateRouterEquivalent(yieldDayWh: Double?): RouterEquivalentResult? {
        val safeYieldWh = yieldDayWh?.takeIf { it.isFinite() && it >= 0.0 } ?: return null
        val yieldKwh = safeYieldWh / 1000.0
        return RouterEquivalentResult(operatingHours = yieldKwh * 1000.0 / TYPICAL_ROUTER_WATT)
    }

    fun calculateDailyPeak(
        curveActual: List<DataPoint>,
        date: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)
    ): DailyPeakResult? {
        val todaysPositivePoints = curveActual.filter { point ->
            point.value.isFinite() &&
                point.value > 0.0 &&
                Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date
        }
        val maximumValue = todaysPositivePoints.maxOfOrNull { it.value } ?: return null
        val peak = todaysPositivePoints
            .asSequence()
            .filter { it.value == maximumValue }
            .minByOrNull { it.timestamp }
            ?: return null
        return DailyPeakResult(watt = peak.value, timestampMillis = peak.timestamp)
    }

    fun calculateDailySavings(
        yieldDayWh: Double?,
        electricityPriceEurPerKwh: Double = DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH,
        selfConsumptionPercent: Int = DEFAULT_SELF_CONSUMPTION_PERCENT
    ): DailySavingsResult {
        val safeYieldWh = yieldDayWh?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val safePrice = electricityPriceEurPerKwh.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val selfConsumptionRatio = selfConsumptionPercent.coerceIn(0, 100) / 100.0
        val yieldKwh = safeYieldWh / 1000.0
        return DailySavingsResult(
            savedMoneyEuro = yieldKwh * selfConsumptionRatio * safePrice,
            avoidedCo2Kg = yieldKwh * CO2_KG_PER_KWH
        )
    }

    fun calculateEfficiencyStats(
        points: List<DataPoint>,
        date: LocalDate? = null
    ): EfficiencyStatsResult? {
        val validPoints = points.filter { point ->
            point.value.isFinite() &&
                point.value in 0.0..100.0 &&
                (date == null || Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date)
        }
        if (validPoints.isEmpty()) return null

        val average = validPoints.sumOf { it.value } / validPoints.size
        val bestPoint = validPoints.maxWithOrNull(
            compareBy<DataPoint> { it.value }.thenByDescending { it.timestamp }
        ) ?: return null

        return EfficiencyStatsResult(
            averagePercent = average,
            bestPercent = bestPoint.value,
            bestTimestampMillis = bestPoint.timestamp
        )
    }

    fun calculateEfficiencyStatsFromValues(values: List<Double>): EfficiencyStatsResult? {
        val validValues = values.filter { it.isFinite() && it in 0.0..100.0 }
        if (validValues.isEmpty()) return null

        return EfficiencyStatsResult(
            averagePercent = validValues.sum() / validValues.size,
            bestPercent = validValues.max(),
            bestTimestampMillis = null
        )
    }

    fun appendTodayEfficiencySample(
        existing: List<DataPoint>,
        efficiency: Double?,
        timestampMillis: Long?,
        date: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE)
    ): List<DataPoint> {
        val todayPoints = existing.filter { point ->
            point.value.isFinite() &&
                point.value in 0.0..100.0 &&
                Instant.ofEpochMilli(point.timestamp).atZone(TimeUtils.LONDON_ZONE).toLocalDate() == date
        }
        val validEff = efficiency?.takeIf { it.isFinite() && it in 0.0..100.0 } ?: return todayPoints
        val sampleTs = timestampMillis ?: return todayPoints
        val sampleDate = Instant.ofEpochMilli(sampleTs).atZone(TimeUtils.LONDON_ZONE).toLocalDate()
        if (sampleDate != date) return todayPoints
        if (todayPoints.any { it.timestamp == sampleTs }) return todayPoints

        return (todayPoints + DataPoint(timestamp = sampleTs, value = validEff))
            .sortedBy { it.timestamp }
            .takeLast(MAX_DAILY_EFFICIENCY_SAMPLES)
    }
}
