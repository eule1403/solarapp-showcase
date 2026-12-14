package io.github.solarappshowcase.app.domain.model

import java.time.Clock
import java.time.Duration
import java.time.Instant

object SystemStatus {
    private val CLOCK_SKEW_TOLERANCE = Duration.ofMinutes(5)

    /**
     * In demo mode the alarm code field holds a numeric index into the demo status table.
     * Returns true for non-null codes that are still within the 24-hour display window.
     */
    fun isVisible(
        code: Int?,
        alarmTimestamp: Instant?,
        clock: Clock = Clock.systemUTC()
    ): Boolean {
        if (code == null) return false
        val statusKey = codeToStatusKey(code)
        val severity = StatusCatalog.lookup(statusKey).severity
        if (severity != StatusSeverity.INFO_GRAY) return true

        val now = clock.instant()
        if (alarmTimestamp == null || alarmTimestamp.isAfter(now.plus(CLOCK_SKEW_TOLERANCE))) return false
        return Duration.between(alarmTimestamp, now) < Duration.ofHours(24)
    }

    fun normalizeDashboard(
        dashboard: SolarDashboardData,
        clock: Clock = Clock.systemUTC()
    ): SolarDashboardData {
        val alarmTimestamp = dashboard.alarmTimestampMs?.let(Instant::ofEpochMilli)
        if (isVisible(dashboard.systemStatusCode, alarmTimestamp, clock)) return dashboard
        return dashboard.copy(
            systemStatusCode = null,
            systemStatusTimestampMillis = null,
            alarmTimestampMs = null
        )
    }

    /** Maps numeric alarm codes to demo status keys. */
    fun codeToStatusKey(code: Int): String = when (code) {
        0 -> "S00"
        1 -> "S01"
        2 -> "S02"
        3 -> "S03"
        10 -> "W01"
        11 -> "W02"
        20 -> "I01"
        21 -> "I02"
        30 -> "E01"
        31 -> "E02"
        else -> "S01"
    }
}
