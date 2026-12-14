package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZonedDateTime

class SolarCalculatorTest {

    @Test
    fun testSunriseSunsetCalculation() {
        // Date: 2026-06-21 (Summer solstice) in London / Europe/London (lat 51.5074, lon -0.1278)
        val date = LocalDate.of(2026, 6, 21)
        val solarTimes = SolarCalculator.calculateSunriseSunset(date = date)

        // Sunrise should be around 04:43 BST (4 AM hour)
        assertEquals(4, solarTimes.sunrise.hour)
        // Sunset should be around 21:21 BST (21 / 9 PM hour)
        assertEquals(21, solarTimes.sunset.hour)
    }

    @Test
    fun testNightModeLogic() {
        val date = LocalDate.of(2026, 11, 24)
        val solarTimes = SolarCalculator.calculateSunriseSunset(date = date)

        // At 02:00 AM: should be night
        val nightTime = ZonedDateTime.of(date, LocalTime.of(2, 0), TimeUtils.LONDON_ZONE)
        assertTrue(SolarCalculator.isNight(nightTime, solarTimes.sunrise, solarTimes.sunset))

        // At 12:00 PM (noon): should NOT be night
        val noonTime = ZonedDateTime.of(date, LocalTime.of(12, 0), TimeUtils.LONDON_ZONE)
        assertFalse(SolarCalculator.isNight(noonTime, solarTimes.sunrise, solarTimes.sunset))

        // At sunset + 30 min: should NOT yet be night per SPEC (now > sunset.plusHours(1))
        val sunsetPlus30 = solarTimes.sunset.plusMinutes(30)
        assertFalse(SolarCalculator.isNight(sunsetPlus30, solarTimes.sunrise, solarTimes.sunset))

        // At sunset + 70 min: should be night
        val sunsetPlus70 = solarTimes.sunset.plusMinutes(70)
        assertTrue(SolarCalculator.isNight(sunsetPlus70, solarTimes.sunrise, solarTimes.sunset))
    }

    @Test
    fun testStaleDataLogic() {
        val date = LocalDate.of(2026, 11, 24)
        val solarTimes = SolarCalculator.calculateSunriseSunset(date = date)
        val noonTime = ZonedDateTime.of(date, LocalTime.of(12, 0), TimeUtils.LONDON_ZONE)

        // Signal 10 minutes ago during daytime -> not stale
        val recentSignal = noonTime.minusMinutes(10).toInstant()
        assertFalse(SolarCalculator.isStale(recentSignal, noonTime, solarTimes.sunrise, solarTimes.sunset))

        // Signal 45 minutes ago during daytime -> IS STALE
        val oldSignal = noonTime.minusMinutes(45).toInstant()
        assertTrue(SolarCalculator.isStale(oldSignal, noonTime, solarTimes.sunrise, solarTimes.sunset))

        // null signal during daytime -> IS STALE
        assertTrue(SolarCalculator.isStale(null, noonTime, solarTimes.sunrise, solarTimes.sunset))

        // Signal 45 minutes ago at night (02:00 AM) -> not stale (because night mode takes over)
        val nightTime = ZonedDateTime.of(date, LocalTime.of(2, 0), TimeUtils.LONDON_ZONE)
        assertFalse(SolarCalculator.isStale(oldSignal, nightTime, solarTimes.sunrise, solarTimes.sunset))
    }
}
