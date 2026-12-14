package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.util.FormatUtils
import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Test

class FormatUtilsTest {

    @Test
    fun testPowerFormatting() {
        assertEquals("245 W", FormatUtils.formatPower(245.0))
        assertEquals("0 W", FormatUtils.formatPower(0.0))
        assertEquals("300 W", FormatUtils.formatPower(300.0))
        assertEquals("-- W", FormatUtils.formatPower(null))
    }

    @Test
    fun testYieldDayFormatting() {
        // Under 1000 Wh -> in Wh
        assertEquals("7 Wh", FormatUtils.formatYieldDay(7.0))
        assertEquals("750 Wh", FormatUtils.formatYieldDay(750.0))
        assertEquals("999 Wh", FormatUtils.formatYieldDay(999.0))

        // From 1000 Wh -> in kWh with 2 decimal places and German comma
        assertEquals("1,00 kWh", FormatUtils.formatYieldDay(1000.0))
        assertEquals("1,24 kWh", FormatUtils.formatYieldDay(1240.0))
        assertEquals("2,50 kWh", FormatUtils.formatYieldDay(2500.0))
        assertEquals("-- Wh", FormatUtils.formatYieldDay(null))
    }

    @Test
    fun testYieldTotalFormatting() {
        assertEquals("123,45 kWh", FormatUtils.formatYieldTotal(123.45))
        // Auto convert if in Wh (> 50,000 Wh)
        assertEquals("123,45 kWh", FormatUtils.formatYieldTotal(123450.0))
        assertEquals("-- kWh", FormatUtils.formatYieldTotal(null))
    }

    @Test
    fun testTemperatureFormatting() {
        assertEquals("23,4 °C", FormatUtils.formatTemperature(23.4))
        assertEquals("-2,5 °C", FormatUtils.formatTemperature(-2.5))
        assertEquals("-- °C", FormatUtils.formatTemperature(null))
    }

    @Test
    fun testEfficiencyFormatting() {
        assertEquals("96,5 %", FormatUtils.formatEfficiency(96.5))
        assertEquals("100,0 %", FormatUtils.formatEfficiency(100.0))
        assertEquals("-- %", FormatUtils.formatEfficiency(null))
    }

    @Test
    fun cachedGermanNumberAndMinuteFormatting() {
        assertEquals("1.234,5 °C", FormatUtils.formatTemperature(1234.5))
        assertEquals("00:00", TimeUtils.formatMinuteOfDay(0))
        assertEquals("13:07", TimeUtils.formatMinuteOfDay(787))
        assertEquals("24:00", TimeUtils.formatMinuteOfDay(1440))
    }
}
