package io.github.solarappshowcase.app.domain.usecase

import io.github.solarappshowcase.app.util.TimeUtils
import java.time.Duration
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import kotlin.math.acos
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.tan

/**
 * Local NOAA Solar calculations for sunrise and sunset.
 * Default location: London (51.5074 N, -0.1278 W), timezone Europe/London.
 * No external internet API is used.
 */
object SolarCalculator {

    data class SolarTimes(
        val sunrise: ZonedDateTime,
        val sunset: ZonedDateTime
    )

    fun calculateSunriseSunset(
        latitude: Double = 51.5074,
        longitude: Double = -0.1278,
        date: LocalDate = LocalDate.now(TimeUtils.LONDON_ZONE),
        zoneId: ZoneId = TimeUtils.LONDON_ZONE
    ): SolarTimes {
        val year = date.year
        val month = date.monthValue
        val day = date.dayOfMonth

        val a = (14 - month) / 12
        val y = year + 4800 - a
        val m = month + 12 * a - 3
        val julianDay = day + (153 * m + 2) / 5 + 365 * y + y / 4 - y / 100 + y / 400 - 32045.0

        val t = (julianDay - 2451545.0) / 36525.0

        var geomMeanLongSun = (280.46646 + t * (36000.76983 + 0.0003032 * t)) % 360.0
        if (geomMeanLongSun < 0) geomMeanLongSun += 360.0

        val geomMeanAnomSun = 357.52911 + t * (35999.05029 - 0.0001537 * t)
        val eccentEarthOrbit = 0.016708634 - t * (0.000042037 + 0.0000001267 * t)

        val mRad = Math.toRadians(geomMeanAnomSun)
        val sunEqOfCtr = sin(mRad) * (1.914602 - t * (0.004817 + 0.000014 * t)) +
                sin(2 * mRad) * (0.019993 - 0.000101 * t) +
                sin(3 * mRad) * 0.000289

        val sunTrueLong = geomMeanLongSun + sunEqOfCtr
        val sunAppLong = sunTrueLong - 0.00569 - 0.00478 * sin(Math.toRadians(125.04 - 1934.136 * t))

        val meanObliqEcliptic = 23.0 + (26.0 + (21.448 - t * (46.815 + t * (0.00059 - t * 0.001813))) / 60.0) / 60.0
        val obliqCorr = meanObliqEcliptic + 0.00256 * cos(Math.toRadians(125.04 - 1934.136 * t))

        val sunDeclin = Math.toDegrees(
            kotlin.math.asin(
                sin(Math.toRadians(obliqCorr)) * sin(Math.toRadians(sunAppLong))
            )
        )

        val varY = tan(Math.toRadians(obliqCorr / 2.0)) * tan(Math.toRadians(obliqCorr / 2.0))
        val l0Rad = Math.toRadians(geomMeanLongSun)
        val eqOfTime = 4.0 * Math.toDegrees(
            varY * sin(2.0 * l0Rad) -
                    2.0 * eccentEarthOrbit * sin(mRad) +
                    4.0 * eccentEarthOrbit * varY * sin(mRad) * cos(2.0 * l0Rad) -
                    0.5 * varY * varY * sin(4.0 * l0Rad) -
                    1.25 * eccentEarthOrbit * eccentEarthOrbit * sin(2.0 * mRad)
        )

        val zenith = 90.833
        val latRad = Math.toRadians(latitude)
        val declRad = Math.toRadians(sunDeclin)
        val cosZenith = cos(Math.toRadians(zenith))

        val cosHa = (cosZenith / (cos(latRad) * cos(declRad))) - (tan(latRad) * tan(declRad))
        val clampedCosHa = cosHa.coerceIn(-1.0, 1.0)
        val haSunrise = Math.toDegrees(acos(clampedCosHa))

        val solarNoonUtc = 720.0 - 4.0 * longitude - eqOfTime
        val sunriseMinutesUtc = solarNoonUtc - haSunrise * 4.0
        val sunsetMinutesUtc = solarNoonUtc + haSunrise * 4.0

        val sunriseUtcInstant = date.atStartOfDay(ZoneOffset.UTC)
            .plusSeconds((sunriseMinutesUtc * 60).toLong())
            .toInstant()

        val sunsetUtcInstant = date.atStartOfDay(ZoneOffset.UTC)
            .plusSeconds((sunsetMinutesUtc * 60).toLong())
            .toInstant()

        return SolarTimes(
            sunrise = sunriseUtcInstant.atZone(zoneId),
            sunset = sunsetUtcInstant.atZone(zoneId)
        )
    }

    /** Night mode: now > sunset + 1h || now < sunrise */
    fun isNight(
        now: ZonedDateTime,
        sunrise: ZonedDateTime,
        sunset: ZonedDateTime
    ): Boolean = now.isAfter(sunset.plusHours(1)) || now.isBefore(sunrise)

    fun isOlderThan30Min(lastPacTimestamp: Instant?, now: Instant): Boolean {
        if (lastPacTimestamp == null) return true
        return Duration.between(lastPacTimestamp, now).toMinutes() > 30
    }

    fun isStale(
        lastPacTimestamp: Instant?,
        now: ZonedDateTime,
        sunrise: ZonedDateTime,
        sunset: ZonedDateTime
    ): Boolean {
        val olderThan30 = isOlderThan30Min(lastPacTimestamp, now.toInstant())
        val night = isNight(now, sunrise, sunset)
        return olderThan30 && !night
    }
}
