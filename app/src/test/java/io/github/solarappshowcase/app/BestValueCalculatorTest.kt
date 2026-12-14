package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.usecase.BestValueCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant

class BestValueCalculatorTest {

    @Test
    fun bestDayIndexIgnoresNullNonFiniteAndNonPositiveValues() {
        assertEquals(
            4,
            BestValueCalculator.bestDayIndex(
                listOf(null, Double.NaN, Double.POSITIVE_INFINITY, 0.0, 12.0, -4.0)
            )
        )
    }

    @Test
    fun bestMonthIndexIgnoresNullNonFiniteAndNonPositiveValues() {
        assertEquals(
            4,
            BestValueCalculator.bestMonthIndex(
                listOf(null, Double.NaN, Double.NEGATIVE_INFINITY, 0.0, 12.0, -4.0)
            )
        )
    }

    @Test
    fun bestIndexesReturnNullWhenNoPositiveFiniteValueExists() {
        val values = listOf(null, Double.NaN, Double.POSITIVE_INFINITY, 0.0, -1.0)

        assertNull(BestValueCalculator.bestDayIndex(values))
        assertNull(BestValueCalculator.bestMonthIndex(values))
    }

    @Test
    fun bestIndexesSelectTheMaximumAndKeepTheEarliestTie() {
        val values = listOf(10.0, 42.0, 24.0, 8.0)

        assertEquals(1, BestValueCalculator.bestDayIndex(values))
        assertEquals(1, BestValueCalculator.bestMonthIndex(values))

        val tiedValues = listOf(10.0, 42.0, 42.0, 8.0)
        assertEquals(1, BestValueCalculator.bestDayIndex(tiedValues))
        assertEquals(1, BestValueCalculator.bestMonthIndex(tiedValues))
    }

    @Test
    fun bestDayFormattingUsesKwhAtExactlyOneThousandWh() {
        val timestamp = Instant.parse("2026-07-14T23:30:00Z").toEpochMilli()

        assertEquals(
            "Bester Tag: 1,00 kWh (15.07.)",
            BestValueCalculator.formatBestDay(1000.0, timestamp)
        )
    }

    @Test
    fun bestDayFormattingRoundsWhAndUsesGermanDate() {
        val timestamp = Instant.parse("2026-05-14T10:00:00Z").toEpochMilli()

        assertEquals(
            "Bester Tag: 891 Wh (14.05.)",
            BestValueCalculator.formatBestDay(890.6, timestamp)
        )
    }

    @Test
    fun bestMonthFormattingMatchesChartUnitsAndUsesDynamicLondonMonth() {
        val timestamp = Instant.parse("2026-06-30T23:30:00Z").toEpochMilli()

        assertEquals(
            "Bester Monat: 34,20 kWh (07.2026)",
            BestValueCalculator.formatBestMonth(34.2, timestamp)
        )
        assertEquals(
            "Bester Monat: 123,45 kWh (07.2026)",
            BestValueCalculator.formatBestMonth(123450.0, timestamp)
        )
    }
}
