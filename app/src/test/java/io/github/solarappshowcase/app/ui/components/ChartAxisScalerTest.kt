package io.github.solarappshowcase.app.ui.components

import io.github.solarappshowcase.app.util.FormatUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Verifies nice dynamic ranges and unit-aware labels for the chart axes. */
class ChartAxisScalerTest {
    @Test
    fun lowWinterMonthlyValuesUseWhScale() {
        val ticks = calculateDynamicYAxis(
            listOf(0.025f, 0.056f, 0.098f),
            minAxisMax = 0.05f
        )

        assertEquals(0.125f, ticks.last())
        assertEquals(listOf(0f, 0.025f, 0.05f, 0.075f, 0.1f, 0.125f), ticks)
        assertEquals("Wh", monthlyYAxisUnit(ticks.last()))
        assertEquals(
            listOf("0", "25", "50", "75", "100", "125"),
            ticks.map { formatMonthlyYAxisTick(it, ticks.last()) }
        )
    }

    @Test
    fun monthlyTargetLineDoesNotExpandAxisBeyondMeasuredValues() {
        val ticks = calculateMonthlyHistoryYAxisTicks(listOf(120.0, 210.0))

        assertEquals(0.25f, ticks.last())
        assertTrue(ticks.last() < 1f)
    }

    @Test
    fun highSummerValuesIncludeHeadroomAndNiceTicks() {
        val ticks = calculateDynamicYAxis(listOf(85f, 112f), minAxisMax = 0.5f)

        assertEquals(250f, ticks.last())
        assertTrue(ticks.last() >= 112f * 1.15f)
        assertEquals(listOf(0f, 50f, 100f, 150f, 200f, 250f), ticks)
    }

    @Test
    fun emptyZeroAndNightNoiseUseTenWattMinimum() {
        val expectedTicks = listOf(0f, 2f, 4f, 6f, 8f, 10f)
        val monthlyFallback = calculateDynamicYAxis(emptyList(), minAxisMax = 0.05f)

        assertEquals(
            listOf(0f, 0.01f, 0.02f, 0.03f, 0.04f, 0.05f),
            monthlyFallback
        )
        assertEquals(expectedTicks, calculateDynamicYAxis(emptyList(), minAxisMax = 10f))
        assertEquals(expectedTicks, calculateDynamicYAxis(listOf(0f, 0f), minAxisMax = 10f))
        assertEquals(
            expectedTicks,
            calculateDynamicYAxis(listOf(1.5f), minAxisMax = 10f)
        )
    }

    @Test
    fun yearlyChartUsesHalfKilowattHourFallback() {
        val ticks = calculateDynamicYAxis(emptyList(), minAxisMax = 0.5f)

        assertEquals(listOf(0f, 0.1f, 0.2f, 0.3f, 0.4f, 0.5f), ticks)
        assertEquals(0.5f, ticks.last())
    }

    @Test
    fun invalidAndNegativeValuesCannotCorruptScale() {
        val ticks = calculateDynamicYAxis(
            listOf(Float.NaN, Float.POSITIVE_INFINITY, -10f, -0.5f),
            minAxisMax = 0.05f
        )

        assertEquals(listOf(0f, 0.01f, 0.02f, 0.03f, 0.04f, 0.05f), ticks)
    }

    @Test
    fun liveSolarScaleUsesTheSharedActualAndForecastMaximum() {
        val ticks = calculateSolarPowerYAxisTicks(
            actualValues = listOf(22.2),
            forecastValues = listOf(80.0, 120.0, Double.NaN, Double.POSITIVE_INFINITY, -40.0),
            isHistoricalMode = false
        )

        assertEquals(125f, ticks.last())
    }

    @Test
    fun historicalSolarScaleIgnoresForecastValues() {
        val ticks = calculateSolarPowerYAxisTicks(
            actualValues = listOf(22.2),
            forecastValues = listOf(120.0),
            isHistoricalMode = true
        )

        assertEquals(25f, ticks.last())
    }

    @Test
    fun solarScaleHandlesMissingForecastAndFallsBackForZeroValues() {
        assertEquals(
            25f,
            calculateSolarPowerYAxisTicks(
                actualValues = listOf(22.2),
                forecastValues = null,
                isHistoricalMode = false
            ).last()
        )
        assertEquals(
            25f,
            calculateSolarPowerYAxisTicks(
                actualValues = listOf(22.2),
                forecastValues = emptyList(),
                isHistoricalMode = false
            ).last()
        )
        assertEquals(
            10f,
            calculateSolarPowerYAxisTicks(
                actualValues = listOf(0.0, 0.0),
                forecastValues = emptyList(),
                isHistoricalMode = false
            ).last()
        )
    }

    @Test
    fun ticksAreStrictlyIncreasingWithExactEndpointsAndGermanLabels() {
        val tickCount = 5
        val ticks = calculateDynamicYAxis(listOf(0.098f), minAxisMax = 0.05f, tickCount = tickCount)

        assertEquals(tickCount + 1, ticks.size)
        assertEquals(0f, ticks.first())
        assertEquals(ticks[1] * tickCount, ticks.last())
        assertTrue(ticks.zipWithNext().all { (lower, upper) -> lower < upper })
        assertTrue(ticks.last() >= 0.05f)
        assertEquals("10", formatYAxisTick(10f))
        assertEquals("2,5", formatYAxisTick(2.5f))
    }

    @Test(expected = IllegalArgumentException::class)
    fun tickCountMustBePositive() {
        calculateDynamicYAxis(emptyList(), minAxisMax = 0.05f, tickCount = 0)
    }

    @Test(expected = IllegalArgumentException::class)
    fun minimumAxisMaxMustBePositive() {
        calculateDynamicYAxis(emptyList(), minAxisMax = 0f)
    }

    @Test
    fun monthlyKwhTicksKeepUnitAtAndAboveOneKilowattHour() {
        assertEquals("kWh", monthlyYAxisUnit(1f))
        assertEquals("1,2", formatMonthlyYAxisTick(1.2f, 1.5f))
    }

    @Test
    fun yearlyBarValueIsCompactWithoutRepeatingItsAxisUnit() {
        assertEquals("123,45", FormatUtils.formatYearlyBarValue(123.45))
    }
}
