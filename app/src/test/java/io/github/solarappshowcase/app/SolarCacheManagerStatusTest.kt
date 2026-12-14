/** Verifies alarm expiry at the JSON cache boundary with deterministic, pure time inputs. */
package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import java.nio.file.Files
import java.time.Clock
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

class SolarCacheManagerAlarmTest {

    @Test
    fun expiredInfoAlarmIsNotSavedOrLoaded() = runBlocking {
        val tempDir = Files.createTempDirectory("solar_alarm_cache_test").toFile()
        try {
            val now = Instant.parse("2026-12-06T12:00:00Z")
            val manager = SolarCacheManager(tempDir, Clock.fixed(now, ZoneOffset.UTC))
            val expiredTimestamp = now.minus(Duration.ofHours(24)).toEpochMilli()

            listOf(1, 2).forEach { code ->
                manager.saveDashboard(
                    SolarDashboardData(
                        systemStatusCode = code,
                        systemStatusTimestampMillis = expiredTimestamp,
                        alarmTimestampMs = expiredTimestamp
                    )
                )

                val loaded = manager.loadDashboard()
                assertEquals(null, loaded?.systemStatusCode)
                assertEquals(null, loaded?.systemStatusTimestampMillis)
                assertEquals(null, loaded?.alarmTimestampMs)
            }
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun warningAlarmRemainsInCacheAfter24Hours() = runBlocking {
        val tempDir = Files.createTempDirectory("solar_warning_cache_test").toFile()
        try {
            val now = Instant.parse("2026-12-06T12:00:00Z")
            val manager = SolarCacheManager(tempDir, Clock.fixed(now, ZoneOffset.UTC))
            val alarmTimestamp = now.minus(Duration.ofHours(24)).toEpochMilli()
            manager.saveDashboard(
                SolarDashboardData(
                    systemStatusCode = 10,
                    systemStatusTimestampMillis = alarmTimestamp,
                    alarmTimestampMs = alarmTimestamp
                )
            )

            val loaded = manager.loadDashboard()
            assertEquals(10, loaded?.systemStatusCode)
            assertEquals(alarmTimestamp, loaded?.alarmTimestampMs)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
