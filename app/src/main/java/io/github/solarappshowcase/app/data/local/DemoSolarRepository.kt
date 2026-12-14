package io.github.solarappshowcase.app.data.local

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.SolarHistoryData
import io.github.solarappshowcase.app.util.TimeUtils
import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.PI
import kotlin.math.max
import kotlin.math.sin

/**
 * Provides fully local, offline demo data for an 800 Wp balcony solar system in London.
 * No network calls are made anywhere in this class.
 */
object DemoSolarRepository {

    /** Nominal peak power of the demo system. */
    const val PEAK_POWER_WP = 800.0

    /** Day-energy goal used as reference line in charts. */
    const val DAILY_TARGET_WH = 2000.0

    /** Fixed demo grid voltage / frequency for the extended data panel. */
    const val DEMO_GRID_VOLTAGE_V = 230.2
    const val DEMO_GRID_FREQUENCY_HZ = 50.00

    // Demo alarm code for "Normal operation" (maps to S01 in StatusCatalog)
    const val DEMO_STATUS_CODE_NORMAL = 1
    const val DEMO_STATUS_CODE_LIMITED = 21 // I02 – power limitation active

    fun getDashboardData(now: ZonedDateTime = ZonedDateTime.now(TimeUtils.LONDON_ZONE)): SolarDashboardData {
        val curveActual = buildTodayCurve(now)
        val curveForecast = buildForecastCurve(now)
        val yieldDay = curveActual.sumOf { it.value } * 5.0 / 60.0  // 5-min samples → Wh

        val currentPower = currentPowerFromCurve(curveActual, now)
        val peakSoFar = curveActual.maxOfOrNull { it.value }

        val lastPac = now.minusMinutes(2).toInstant()
        val lastUpdated = now.toInstant()

        val gridVoltage = buildGridVoltageSeries(now)
        val gridFrequency = buildGridFrequencySeries(now)

        return SolarDashboardData(
            power = currentPower,
            lastPacTimestamp = lastPac,
            yieldDay = yieldDay,
            yieldTotal = 847_200.0, // demo total: ~847 kWh lifetime
            temp = 32.4,
            tempMin = 24.1,
            tempMinTimestampMillis = now.toLocalDate().atTime(6, 0).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli(),
            tempMax = 41.7,
            tempMaxTimestampMillis = now.toLocalDate().atTime(13, 30).atZone(TimeUtils.LONDON_ZONE).toInstant().toEpochMilli(),
            efficiency = if (currentPower != null && currentPower > 0) 96.2 else null,
            curveActual = curveActual,
            curveForecast = curveForecast,
            gridVoltage = gridVoltage,
            gridFrequency = gridFrequency,
            systemStatusCode = DEMO_STATUS_CODE_NORMAL,
            systemStatusTimestampMillis = now.minusHours(1).toInstant().toEpochMilli(),
            alarmTimestampMs = now.minusHours(1).toInstant().toEpochMilli(),
            lastUpdated = lastUpdated
        )
    }

    fun getHistoryData(): SolarHistoryData = SolarHistoryData(
        historyMonth = buildMonthlyHistory(),
        historyYear = buildYearlyHistory(),
        systemVersion = null,
        gridProfileVersion = null
    )

    fun getHistoricalDay(date: LocalDate): HistoricalSolarDay {
        val zone = TimeUtils.LONDON_ZONE
        val dayStart = date.atStartOfDay(zone)
        val points = buildDayCurveForDate(date)
        val yieldWh = points.sumOf { it.value } * 5.0 / 60.0
        val peak = points.maxByOrNull { it.value }
        return HistoricalSolarDay(
            date = date,
            powerPoints = points,
            yieldKwh = yieldWh / 1000.0,
            peakWatt = peak?.value,
            peakTimestampMillis = peak?.timestamp
        )
    }

    // ── Internal helpers ─────────────────────────────────────────────────────

    /**
     * Builds a 5-minute resolution actual-power curve from midnight to [now].
     * Models a solar bell curve for an 800 Wp system in London (sunrise ~06:00, sunset ~20:00 summer).
     */
    private fun buildTodayCurve(now: ZonedDateTime): List<DataPoint> {
        val zone = TimeUtils.LONDON_ZONE
        val dayStart = now.toLocalDate().atStartOfDay(zone)
        val list = mutableListOf<DataPoint>()
        var slot = dayStart
        while (!slot.isAfter(now)) {
            val ts = slot.toInstant().toEpochMilli()
            val power = solarBellWatts(slot, PEAK_POWER_WP)
            list.add(DataPoint(ts, power))
            slot = slot.plusMinutes(5)
        }
        return list
    }

    private fun buildDayCurveForDate(date: LocalDate): List<DataPoint> {
        val zone = TimeUtils.LONDON_ZONE
        val dayStart = date.atStartOfDay(zone)
        val dayEnd = date.atTime(23, 59).atZone(zone)
        val list = mutableListOf<DataPoint>()
        var slot = dayStart
        while (!slot.isAfter(dayEnd)) {
            val ts = slot.toInstant().toEpochMilli()
            val power = solarBellWatts(slot, PEAK_POWER_WP) * historicalVariation(date)
            list.add(DataPoint(ts, power))
            slot = slot.plusMinutes(5)
        }
        return list
    }

    /**
     * Builds a 1-hour resolution forecast curve for today.
     * No third-party provider referenced.
     */
    private fun buildForecastCurve(now: ZonedDateTime): List<DataPoint> {
        val zone = TimeUtils.LONDON_ZONE
        val dayStart = now.toLocalDate().atStartOfDay(zone)
        val list = mutableListOf<DataPoint>()
        var slot = dayStart
        val dayEnd = now.toLocalDate().atTime(23, 0).atZone(zone)
        while (!slot.isAfter(dayEnd)) {
            val ts = slot.toInstant().toEpochMilli()
            val power = solarBellWatts(slot, PEAK_POWER_WP) * 0.95 // slight forecast underestimate
            list.add(DataPoint(ts, power))
            slot = slot.plusHours(1)
        }
        return list
    }

    private fun buildGridVoltageSeries(now: ZonedDateTime): List<DataPoint> {
        val list = mutableListOf<DataPoint>()
        var slot = now.minusHours(4)
        while (!slot.isAfter(now)) {
            val jitter = (slot.toInstant().toEpochMilli() % 17L - 8L) * 0.03
            list.add(DataPoint(slot.toInstant().toEpochMilli(), DEMO_GRID_VOLTAGE_V + jitter))
            slot = slot.plusMinutes(5)
        }
        return list
    }

    private fun buildGridFrequencySeries(now: ZonedDateTime): List<DataPoint> {
        val list = mutableListOf<DataPoint>()
        var slot = now.minusHours(4)
        while (!slot.isAfter(now)) {
            val jitter = (slot.toInstant().toEpochMilli() % 13L - 6L) * 0.001
            list.add(DataPoint(slot.toInstant().toEpochMilli(), DEMO_GRID_FREQUENCY_HZ + jitter))
            slot = slot.plusMinutes(5)
        }
        return list
    }

    /** 31-day monthly yield history with realistic variation around 2–4 kWh/day. */
    private fun buildMonthlyHistory(): List<DataPoint> {
        val zone = TimeUtils.LONDON_ZONE
        val today = LocalDate.now(zone)
        return (30 downTo 1).map { daysAgo ->
            val date = today.minusDays(daysAgo.toLong())
            val base = 2800.0 // Wh
            val variation = sin(daysAgo * 0.4) * 600.0 + (daysAgo % 7) * 80.0
            val yield = (base + variation).coerceIn(400.0, 4200.0)
            val ts = date.atTime(23, 0).atZone(zone).toInstant().toEpochMilli()
            DataPoint(ts, yield)
        }
    }

    /** 12-month yearly history with seasonal variation (kWh). */
    private fun buildYearlyHistory(): List<DataPoint> {
        val zone = TimeUtils.LONDON_ZONE
        val today = LocalDate.now(zone)
        return (11 downTo 0).map { monthsAgo ->
            val date = today.minusMonths(monthsAgo.toLong()).withDayOfMonth(1)
            // London seasonal curve: peak June/July, low Dec/Jan
            val monthIndex = date.monthValue - 1
            val seasonal = sin((monthIndex - 1) * PI / 11.0).coerceAtLeast(0.0)
            val kWh = 8.0 + seasonal * 42.0 // 8–50 kWh/month
            val ts = date.atStartOfDay(zone).toInstant().toEpochMilli()
            DataPoint(ts, kWh)
        }
    }

    /**
     * Returns instantaneous watt output for a given time, modelled as a bell curve.
     * Sunrise ~06:00, solar noon ~13:00, sunset ~21:00 (summer London).
     */
    private fun solarBellWatts(time: ZonedDateTime, peakWp: Double): Double {
        val minuteOfDay = time.hour * 60 + time.minute
        val sunriseMin = 6 * 60    // 06:00
        val sunsetMin = 21 * 60    // 21:00
        if (minuteOfDay < sunriseMin || minuteOfDay > sunsetMin) return 0.0
        val fraction = (minuteOfDay - sunriseMin).toDouble() / (sunsetMin - sunriseMin)
        // Bell peak at ~09:30 (fraction 0.47)
        val bell = sin(fraction * PI)
        return max(0.0, bell * peakWp * 0.78) // 78% of Wp = realistic DC→AC efficiency
    }

    private fun currentPowerFromCurve(curve: List<DataPoint>, now: ZonedDateTime): Double? {
        if (curve.isEmpty()) return null
        return curve.lastOrNull { it.value > 0.0 }?.value ?: 0.0
    }

    /** Deterministic variation factor based on the date, for historical chart diversity. */
    private fun historicalVariation(date: LocalDate): Double {
        val seed = date.dayOfYear.toLong() + date.year * 365L
        val base = 0.75 + (seed % 29L) * 0.009 // 0.75 … 1.00
        return base.coerceIn(0.4, 1.0)
    }
}
