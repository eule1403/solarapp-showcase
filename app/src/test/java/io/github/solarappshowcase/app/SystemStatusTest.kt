package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.StatusCatalog
import io.github.solarappshowcase.app.domain.model.StatusSeverity
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.util.CriticalAlarmEvent
import io.github.solarappshowcase.app.util.SolarNotificationLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class SystemStatusTest {

    @Test
    fun resolvesInfoAndWarningCodesFromCatalog() {
        assertEquals("Kein aktiver Status", StatusCatalog.lookup(SystemStatus.codeToStatusKey(0)).title)
        assertEquals("Netzspannungsabweichung", StatusCatalog.lookup(SystemStatus.codeToStatusKey(10)).title)
        assertEquals("Unbekannter Status X99", StatusCatalog.lookup("X99").title)
    }

    @Test
    fun infoCodesStayVisibleAndNeutralUntil24Hours() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        listOf(1, 2).forEach { code ->
            assertEquals(StatusSeverity.INFO_GRAY, StatusCatalog.lookup(SystemStatus.codeToStatusKey(code)).severity)
            assertTrue(SystemStatus.isVisible(code, now.minus(Duration.ofHours(24)).plusMillis(1), clock))
        }
    }

    @Test
    fun infoCodesExpireAt24Hours() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        listOf(1, 2).forEach { code ->
            assertFalse(SystemStatus.isVisible(code, now.minus(Duration.ofHours(24)), clock))
            assertFalse(SystemStatus.isVisible(code, now.minus(Duration.ofHours(25)), clock))
        }
    }

    @Test
    fun knownWarningRemainsVisibleAfter24Hours() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        assertTrue(SystemStatus.isVisible(10, now.minus(Duration.ofDays(30)), clock))
    }

    @Test
    fun dashboardNormalizationRemovesExpiredInfoFromUiState() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val expiredTimestamp = now.minus(Duration.ofHours(24)).toEpochMilli()

        listOf(1, 2).forEach { code ->
            val normalized = SystemStatus.normalizeDashboard(
                SolarDashboardData(
                    systemStatusCode = code,
                    systemStatusTimestampMillis = expiredTimestamp,
                    alarmTimestampMs = expiredTimestamp
                ),
                clock
            )

            assertEquals(null, normalized.systemStatusCode)
            assertEquals(null, normalized.systemStatusTimestampMillis)
            assertEquals(null, normalized.alarmTimestampMs)
        }
    }

    @Test
    fun missingOrFutureTimestampHidesInfoCodes() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        listOf(1, 2).forEach { code ->
            assertFalse(SystemStatus.isVisible(code, null, clock))
            assertFalse(SystemStatus.isVisible(code, now.plus(Duration.ofMinutes(5)).plusSeconds(1), clock))
        }
    }

    @Test
    fun infoCodeWithTwoMinuteClockSkewRemainsVisible() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        assertTrue(SystemStatus.isVisible(1, now.plus(Duration.ofMinutes(2)), clock))
    }

    @Test
    fun infoCodeAtExactFiveMinuteClockSkewLimitRemainsVisible() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        assertTrue(SystemStatus.isVisible(1, now.plus(Duration.ofMinutes(5)), clock))
    }

    @Test
    fun infoCodeBeyondFiveMinuteClockSkewLimitIsHidden() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        assertFalse(SystemStatus.isVisible(1, now.plus(Duration.ofMinutes(5)).plusSeconds(1), clock))
    }

    @Test
    fun futureInfoTimestampStillExpiresAfter24ElapsedHours() {
        val t0 = Instant.parse("2026-12-06T12:00:00Z")
        val timestamp = t0.plus(Duration.ofMinutes(2))

        assertTrue(SystemStatus.isVisible(1, timestamp, Clock.fixed(t0, ZoneOffset.UTC)))
        val now = t0.plus(Duration.ofHours(24)).plus(Duration.ofMinutes(2))
        assertFalse(SystemStatus.isVisible(1, timestamp, Clock.fixed(now, ZoneOffset.UTC)))
    }

    @Test
    fun unknownStatusKeyIsFailSafeWarningAndCriticalRemainsVisible() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val status = StatusCatalog.lookup("X99")

        assertEquals(StatusSeverity.WARNING_YELLOW, status.severity)
        assertTrue(SystemStatus.isVisible(30, now.minus(Duration.ofHours(1)), clock))
        assertTrue(SystemStatus.isVisible(30, now.minus(Duration.ofDays(60)), clock))
    }

    @Test
    fun expiredInfoStatusDoesNotNotifyOrRemainInNotificationState() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)

        listOf(1, 2).forEach { code ->
            val result = SolarNotificationLogic.evaluateCriticalAlarmAt(
                code = code,
                timestampMillis = now.minus(Duration.ofHours(24)).toEpochMilli(),
                previousState = CriticalAlarmEvent(30, now.minusSeconds(1).toEpochMilli()),
                enabled = true,
                clock = clock
            )

            assertFalse(result.shouldNotify)
            assertEquals(null, result.nextState)
        }
    }
}
