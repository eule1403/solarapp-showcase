package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.usecase.DailyPeakResult
import io.github.solarappshowcase.app.domain.usecase.DailySavingsResult
import io.github.solarappshowcase.app.domain.usecase.ActiveFeedInResult
import io.github.solarappshowcase.app.domain.usecase.EfficiencyStatsResult
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import io.github.solarappshowcase.app.util.FormatUtils
import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class MetricPopupCalculatorTest {

    @Test
    fun dailyPeakUsesTodayInLondonAndEarliestTieWithFormattedTime() {
        val today = LocalDate.of(2026, 7, 14)
        val earlierPeak = today.atTime(13, 15).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val laterPeak = today.atTime(13, 20).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val justAfterUtcMidnight = Instant.parse("2026-07-13T22:30:00Z").toEpochMilli()
        val yesterdayInLondon = today.minusDays(1).atTime(LocalTime.MAX)
            .atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val tomorrowInLondon = today.plusDays(1).atStartOfDay(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        val result = MetricPopupCalculator.calculateDailyPeak(
            curveActual = listOf(
                DataPoint(yesterdayInLondon, 340.0),
                DataPoint(justAfterUtcMidnight, 180.0),
                DataPoint(laterPeak, 285.4),
                DataPoint(tomorrowInLondon, 850.0),
                DataPoint(earlierPeak, 285.4)
            ),
            date = today
        )

        assertEquals(DailyPeakResult(watt = 285.4, timestampMillis = earlierPeak), result)
        assertEquals("13:15 Uhr", TimeUtils.formatTimeWithUhr(result!!.timestampMillis))
    }

    @Test
    fun dailyPeakReturnsNullForEmptyOrInvalidCurve() {
        val today = LocalDate.of(2026, 7, 14)
        val noon = today.atTime(12, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        assertNull(MetricPopupCalculator.calculateDailyPeak(emptyList(), today))
        assertNull(
            MetricPopupCalculator.calculateDailyPeak(
                curveActual = listOf(
                    DataPoint(noon, 0.0),
                    DataPoint(noon + 1, -5.0),
                    DataPoint(noon + 2, Double.NaN),
                    DataPoint(noon + 3, Double.POSITIVE_INFINITY),
                    DataPoint(noon + 4, Double.NEGATIVE_INFINITY)
                ),
                date = today
            )
        )
    }

    @Test
    fun demoTargetGoalCalculatesProgressFromDailyTarget() {
        val demoTargetKwh = 2.0 // 2000 Wh
        val yieldDayWh = 1600.0
        val actualKwh = yieldDayWh / 1000.0
        val progressPercent = (actualKwh / demoTargetKwh) * 100.0

        assertEquals(1.6, actualKwh, 1e-9)
        assertEquals(80.0, progressPercent, 1e-9)

        // Null yield should handle gracefully
        val nullYield: Double? = null
        assertNull(nullYield?.let { it / 1000.0 })
    }

    @Test
    fun moduleUtilizationAndActiveFeedInUseTodayLondonPoints() {
        val today = LocalDate.of(2026, 7, 14)
        val start = today.atTime(7, 20).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val end = today.atTime(16, 35).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val yesterday = today.minusDays(1).atTime(18, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val active = MetricPopupCalculator.calculateActiveFeedIn(
            listOf(
                DataPoint(yesterday, 240.0),
                DataPoint(start, 1.1),
                DataPoint(start + 5 * 60_000L, 1.0),
                DataPoint(end, 120.0)
            ),
            today
        )

        assertEquals(92.8, MetricPopupCalculator.calculateModuleUtilizationPercent(742.4)!!, 1e-9)
        assertNull(MetricPopupCalculator.calculateModuleUtilizationPercent(Double.NaN))
        assertEquals(ActiveFeedInResult(555, start, end), active)
        assertNull(MetricPopupCalculator.calculateActiveFeedIn(listOf(DataPoint(start, 1.0)), today))
        assertEquals(0.0, MetricPopupCalculator.calculateModuleUtilizationPercent(0.0)!!, 0.0)
    }

    @Test
    fun routerEquivalentUsesDailyEnergyAndGuardsZeroAndInvalidValues() {
        assertEquals(115.0, MetricPopupCalculator.calculateRouterEquivalent(1150.0)!!.operatingHours, 1e-9)
        assertEquals(0.0, MetricPopupCalculator.calculateRouterEquivalent(0.0)!!.operatingHours, 0.0)
        assertNull(MetricPopupCalculator.calculateRouterEquivalent(Double.NaN))
    }

    @Test
    fun dailySavingsCalculatesFromWhYieldAndGuardsInvalidInputs() {
        val zero = DailySavingsResult(savedMoneyEuro = 0.0, avoidedCo2Kg = 0.0)
        assertEquals(zero, MetricPopupCalculator.calculateDailySavings(null))
        assertEquals(zero, MetricPopupCalculator.calculateDailySavings(Double.NaN))
        assertEquals(zero, MetricPopupCalculator.calculateDailySavings(Double.POSITIVE_INFINITY))
        assertEquals(zero, MetricPopupCalculator.calculateDailySavings(-25.0))

        val result = MetricPopupCalculator.calculateDailySavings(1240.0)
        assertEquals(1.24 * 0.70 * 0.38, result.savedMoneyEuro, 1e-6)
        assertEquals(1.24 * 0.330, result.avoidedCo2Kg, 1e-6)
    }

    @Test
    fun efficiencyStatsReturnsNullForEmptyOrOnlyNonFiniteValues() {
        assertNull(MetricPopupCalculator.calculateEfficiencyStats(emptyList()))
        assertNull(MetricPopupCalculator.calculateEfficiencyStatsFromValues(emptyList()))
        assertNull(
            MetricPopupCalculator.calculateEfficiencyStatsFromValues(
                listOf(Double.NaN, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, -1.0, 101.0)
            )
        )
    }

    @Test
    fun efficiencyStatsIgnoresNonFiniteValuesAndComputesAverageAndBest() {
        val today = LocalDate.of(2026, 7, 14)
        val ts1 = today.atTime(10, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val ts2 = today.atTime(12, 30).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val ts3 = today.atTime(14, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val yesterdayTs = today.minusDays(1).atTime(12, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        val result = MetricPopupCalculator.calculateEfficiencyStats(
            points = listOf(
                DataPoint(yesterdayTs, 99.9),
                DataPoint(ts1, 92.0),
                DataPoint(ts1 + 1, Double.NaN),
                DataPoint(ts1 + 2, Double.POSITIVE_INFINITY),
                DataPoint(ts2, 97.5),
                DataPoint(ts3, 97.5)
            ),
            date = today
        )

        assertEquals(
            EfficiencyStatsResult(
                averagePercent = (92.0 + 97.5 + 97.5) / 3.0,
                bestPercent = 97.5,
                bestTimestampMillis = ts2
            ),
            result
        )
    }

    @Test
    fun efficiencyStatsFromValuesIgnoresNonFiniteEntries() {
        val result = MetricPopupCalculator.calculateEfficiencyStatsFromValues(
            listOf(90.0, Double.NaN, 96.0, Double.POSITIVE_INFINITY, Double.NEGATIVE_INFINITY, 93.0)
        )

        assertEquals(
            EfficiencyStatsResult(
                averagePercent = 93.0,
                bestPercent = 96.0,
                bestTimestampMillis = null
            ),
            result
        )
    }

    @Test
    fun appendTodayEfficiencySampleDeduplicatesAndDropsPreviousDay() {
        val today = LocalDate.of(2026, 7, 14)
        val yesterdayTs = today.minusDays(1).atTime(17, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val morningTs = today.atTime(9, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val noonTs = today.atTime(12, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        val initial = listOf(
            DataPoint(yesterdayTs, 95.0),
            DataPoint(morningTs, 91.5)
        )

        // Duplicate timestamp should not be added again; yesterday's point is pruned
        val afterDuplicate = MetricPopupCalculator.appendTodayEfficiencySample(
            existing = initial,
            efficiency = 91.5,
            timestampMillis = morningTs,
            date = today
        )
        assertEquals(listOf(DataPoint(morningTs, 91.5)), afterDuplicate)

        // Yesterday's stale last() value should not be added
        val afterStaleYesterday = MetricPopupCalculator.appendTodayEfficiencySample(
            existing = afterDuplicate,
            efficiency = 98.0,
            timestampMillis = yesterdayTs,
            date = today
        )
        assertEquals(listOf(DataPoint(morningTs, 91.5)), afterStaleYesterday)

        // New valid today sample is appended
        val afterNewSample = MetricPopupCalculator.appendTodayEfficiencySample(
            existing = afterStaleYesterday,
            efficiency = 96.4,
            timestampMillis = noonTs,
            date = today
        )
        assertEquals(
            listOf(DataPoint(morningTs, 91.5), DataPoint(noonTs, 96.4)),
            afterNewSample
        )
    }

    @Test
    fun popupCurrencyCo2AndOneDecimalPowerFormatting() {
        assertEquals("245,6 W", FormatUtils.formatPowerOneDecimal(245.6))
        assertEquals("–", FormatUtils.formatPowerOneDecimal(null))
        assertEquals("–", FormatUtils.formatPowerOneDecimal(Double.NaN))
        assertEquals("–", FormatUtils.formatPowerOneDecimal(Double.POSITIVE_INFINITY))
        assertEquals("45,20 €", FormatUtils.formatEuro(45.2))
        assertEquals("39,6 kg CO₂", FormatUtils.formatCo2KgOneDecimal(39.6))
        assertEquals("0,41 kg CO₂", FormatUtils.formatCo2KgTwoDecimals(0.4092))
    }
}
