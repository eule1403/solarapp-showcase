package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.presentation.viewmodel.RefreshGate
import io.github.solarappshowcase.app.presentation.viewmodel.SlowBatchPolicy
import io.github.solarappshowcase.app.presentation.viewmodel.ForegroundPollingGuard
import io.github.solarappshowcase.app.presentation.viewmodel.resolveResumeNightMode
import io.github.solarappshowcase.app.util.TimeUtils
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.async
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

class RefreshPolicyTest {

    @Test
    fun refreshFinishingAfterPauseCannotRestartPolling() {
        val guard = ForegroundPollingGuard()

        guard.onResume()
        assertTrue(guard.canStartPolling(isNightMode = false))

        guard.onPause()
        assertFalse(guard.canStartPolling(isNightMode = false))
    }

    @Test
    fun slowBatchLoadsWhenNoSuccessfulFetchExists() {
        assertTrue(SlowBatchPolicy.shouldFetch(0L, 10_000L, force = false))
    }

    @Test
    fun slowBatchSkipsBeforeCooldownAndLoadsAtCooldown() {
        val lastSuccess = 1_000_000L
        assertFalse(
            SlowBatchPolicy.shouldFetch(
                lastSuccess,
                lastSuccess + SlowBatchPolicy.COOLDOWN_MILLIS - 1,
                force = false
            )
        )
        assertTrue(
            SlowBatchPolicy.shouldFetch(
                lastSuccess,
                lastSuccess + SlowBatchPolicy.COOLDOWN_MILLIS,
                force = false
            )
        )
    }

    @Test
    fun failedSlowBatchDoesNotAdvanceCooldownAndForcedRefreshBypassesIt() {
        val lastSuccess = 1_000_000L
        val now = lastSuccess + 1_000L
        assertEquals(
            lastSuccess,
            SlowBatchPolicy.lastSuccessfulFetchMillis(lastSuccess, succeeded = false, nowMillis = now)
        )
        assertTrue(SlowBatchPolicy.shouldFetch(lastSuccess, now, force = true))
    }

    @Test
    fun overlappingRefreshIsSkipped() = runBlocking {
        val gate = RefreshGate()
        val entered = CompletableDeferred<Unit>()
        val release = CompletableDeferred<Unit>()
        val first = async {
            gate.runIfIdle {
                entered.complete(Unit)
                release.await()
            }
        }

        entered.await()
        val secondRan = gate.runIfIdle { error("overlapping refresh should not run") }
        release.complete(Unit)

        assertFalse(secondRan)
        assertTrue(first.await())
    }

    @Test
    fun resumeAfterSunriseClearsNightModeAndAllowsPolling() {
        val date = LocalDate.of(2026, 11, 24)
        val solar = SolarCalculator.calculateSunriseSunset(date = date, zoneId = TimeUtils.LONDON_ZONE)
        val guard = ForegroundPollingGuard().apply { onResume() }

        val stillNight = resolveResumeNightMode(
            wasNightMode = true,
            now = solar.sunrise.minusMinutes(10),
            sunrise = solar.sunrise,
            sunset = solar.sunset
        )
        assertTrue(stillNight)
        assertFalse(guard.canStartPolling(stillNight))

        val morning = resolveResumeNightMode(
            wasNightMode = true,
            now = solar.sunrise.plusMinutes(10),
            sunrise = solar.sunrise,
            sunset = solar.sunset
        )
        assertFalse(morning)
        assertTrue(guard.canStartPolling(morning))
    }
}
