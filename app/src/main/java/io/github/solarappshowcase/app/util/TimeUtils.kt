package io.github.solarappshowcase.app.util

import java.time.Instant
import java.time.LocalDate
import java.time.LocalTime
import java.time.ZoneId
import java.time.ZoneOffset
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter
import java.util.Locale

object TimeUtils {
    val LONDON_ZONE: ZoneId = ZoneId.of("Europe/London")
    val UTC_ZONE: ZoneId = ZoneOffset.UTC

    private val RFC3339_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd'T'HH:mm:ss'Z'", Locale.ROOT).withZone(UTC_ZONE)

    private val TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.UK).withZone(LONDON_ZONE)

    private val TIME_SECONDS_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm:ss", Locale.UK).withZone(LONDON_ZONE)

    private val DATE_MONTH_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("dd.MM", Locale.UK).withZone(LONDON_ZONE)

    private val STATUS_TIME_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.UK).withZone(LONDON_ZONE)

    private val MONTH_YEAR_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("MMM yy", Locale.UK).withZone(LONDON_ZONE)

    private val MINUTE_OF_DAY_FORMATTER: DateTimeFormatter =
        DateTimeFormatter.ofPattern("HH:mm", Locale.UK)

    fun getDayStartUtc(date: LocalDate): String =
        RFC3339_FORMATTER.format(date.atStartOfDay(LONDON_ZONE).withZoneSameInstant(UTC_ZONE))

    fun getDayEndUtc(date: LocalDate): String =
        RFC3339_FORMATTER.format(
            date.atTime(23, 59, 59).atZone(LONDON_ZONE).withZoneSameInstant(UTC_ZONE)
        )

    fun formatTime(instant: Instant): String = TIME_FORMATTER.format(instant)

    fun formatTimeWithUhr(timestampMillis: Long): String =
        "${TIME_FORMATTER.format(Instant.ofEpochMilli(timestampMillis))} Uhr"

    fun formatStatusTimestamp(timestampMillis: Long?, nowMillis: Long = System.currentTimeMillis()): String {
        if (timestampMillis == null) return "Eingetroffen: –"
        val statusTime = Instant.ofEpochMilli(timestampMillis).atZone(LONDON_ZONE)
        val today = Instant.ofEpochMilli(nowMillis).atZone(LONDON_ZONE).toLocalDate()
        return if (statusTime.toLocalDate() == today) {
            "Eingetroffen: ${STATUS_TIME_FORMATTER.format(statusTime)} Uhr"
        } else {
            "Eingetroffen: ${DATE_MONTH_FORMATTER.format(statusTime)}. · ${STATUS_TIME_FORMATTER.format(statusTime)} Uhr"
        }
    }

    fun formatTimeWithSeconds(instant: Instant): String = TIME_SECONDS_FORMATTER.format(instant)

    fun formatMinuteOfDay(minuteOfDay: Int): String {
        val boundedMinute = minuteOfDay.coerceIn(0, 1440)
        if (boundedMinute == 1440) return "24:00"
        return LocalTime.of(boundedMinute / 60, boundedMinute % 60)
            .format(MINUTE_OF_DAY_FORMATTER)
    }

    fun formatDateMonth(instant: Instant): String = DATE_MONTH_FORMATTER.format(instant)

    fun formatMonthYear(instant: Instant): String = MONTH_YEAR_FORMATTER.format(instant)
}
