package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate

class TimeUtilsTest {

    @Test
    fun testRfc3339FormattingForGivenDate() {
        // Test date: 24. November 2026 (London winter time: GMT / UTC+0)
        val testDate = LocalDate.of(2026, 11, 24)

        val dayStart = TimeUtils.getDayStartUtc(testDate)
        val dayEnd = TimeUtils.getDayEndUtc(testDate)

        assertEquals("2026-11-24T00:00:00Z", dayStart)
        assertEquals("2026-11-24T23:59:59Z", dayEnd)
    }

    @Test
    fun testSummerTimeFormatting() {
        // Test date: 15. July 2026 (London summer time: BST / UTC+1)
        val testDate = LocalDate.of(2026, 7, 15)

        val dayStart = TimeUtils.getDayStartUtc(testDate)
        val dayEnd = TimeUtils.getDayEndUtc(testDate)

        assertEquals("2026-07-14T23:00:00Z", dayStart)
        assertEquals("2026-07-15T22:59:59Z", dayEnd)
    }
}
