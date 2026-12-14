package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.ui.components.calculateDailyPeak
import io.github.solarappshowcase.app.ui.components.historicalDateAfterOffset
import io.github.solarappshowcase.app.ui.components.isDateWithinRetention
import io.github.solarappshowcase.app.ui.components.normalizeHistoricalDate
import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime

class SolarForecastChartTest {

    @Test
    fun retentionAllowsTodayAndExact7DayBoundaryOnlyWithinRange() {
        val today = LocalDate.of(2026, 7, 14)

        assertTrue(isDateWithinRetention(today, today))
        assertTrue(isDateWithinRetention(today.minusDays(7), today))
        assertFalse(isDateWithinRetention(today.minusDays(8), today))
        assertFalse(isDateWithinRetention(today.plusDays(1), today))
    }

    @Test
    fun historicalNavigationChangesDayWithoutCrossingRetentionOrToday() {
        val today = LocalDate.of(2026, 7, 14)
        val selected = today.minusDays(1)
        val retentionStart = today.minusDays(7)

        assertEquals(selected.minusDays(1), historicalDateAfterOffset(selected, -1, today))
        assertEquals(today, historicalDateAfterOffset(selected, 1, today))
        assertEquals(retentionStart, historicalDateAfterOffset(retentionStart.plusDays(1), -1, today))
        assertEquals(null, historicalDateAfterOffset(retentionStart, -1, today))
        assertEquals(null, historicalDateAfterOffset(today, 1, today))
    }

    @Test
    fun selectingPastDateEntersHistoricalMode() {
        val today = LocalDate.of(2026, 7, 14)
        val selectedDate = normalizeHistoricalDate(today.minusDays(1), today)

        assertEquals(today.minusDays(1), selectedDate)
        assertTrue(selectedDate != null)
    }

    @Test
    fun selectingTodayInDatePickerReturnsToLiveMode() {
        val today = LocalDate.of(2026, 7, 14)
        val selectedDate = normalizeHistoricalDate(today, today)

        assertNull(selectedDate)
        assertFalse(selectedDate != null)
    }

    @Test
    fun navigatingForwardToTodayReturnsToLiveMode() {
        val today = LocalDate.of(2026, 7, 14)
        val nextDate = historicalDateAfterOffset(today.minusDays(1), 1, today)
        val selectedDate = nextDate?.let { normalizeHistoricalDate(it, today) }

        assertEquals(today, nextDate)
        assertNull(selectedDate)
        assertFalse(selectedDate != null)
    }

    @Test
    fun dailyPeakUsesTodayInLondonAndKeepsEarliestMatchingPeak() {
        val today = LocalDate.of(2026, 7, 14)
        val earlierPeak = today.atTime(13, 15).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val laterPeak = today.atTime(13, 20).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val justAfterUtcMidnight = Instant.parse("2026-07-13T22:30:00Z").toEpochMilli()
        val tomorrowInLondon = today.plusDays(1).atStartOfDay(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()
        val yesterdayInLondon = today.minusDays(1).atTime(LocalTime.MAX)
            .atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        val peak = calculateDailyPeak(
            curveActual = listOf(
                DataPoint(yesterdayInLondon, 400.0),
                DataPoint(justAfterUtcMidnight, 200.0),
                DataPoint(laterPeak, 325.6),
                DataPoint(tomorrowInLondon, 400.0),
                DataPoint(earlierPeak, 325.6)
            ),
            date = today
        )

        assertEquals(DataPoint(earlierPeak, 325.6), peak)
    }

    @Test
    fun dailyPeakIsAbsentWhenNoPositiveFiniteValueExistsToday() {
        val today = LocalDate.of(2026, 7, 14)
        val timestamp = today.atTime(12, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli()

        val peak = calculateDailyPeak(
            curveActual = listOf(
                DataPoint(timestamp, 0.0),
                DataPoint(timestamp + 1, -1.0),
                DataPoint(timestamp + 2, Double.NaN),
                DataPoint(timestamp + 3, Double.POSITIVE_INFINITY),
                DataPoint(timestamp + 4, Double.NEGATIVE_INFINITY)
            ),
            date = today
        )

        assertNull(peak)
    }
}
