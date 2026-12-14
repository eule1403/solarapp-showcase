package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.data.local.SolarCacheManager
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.presentation.viewmodel.LiveBatchCoordinator
import io.github.solarappshowcase.app.presentation.viewmodel.MidnightRolloverAction
import io.github.solarappshowcase.app.presentation.viewmodel.MidnightRolloverGuard
import io.github.solarappshowcase.app.util.TimeUtils
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestDispatcher
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withContext
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.nio.file.Files
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.ZonedDateTime

/**
 * Unit tests for midnight rollover race protection across query date binding,
 * live-batch response validation, reload loop prevention, and dashboard cache validation.
 * Uses pure Kotlin/JVM test doubles with an injectable [Clock] to avoid Android framework dependencies.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MidnightRolloverTest {

    private lateinit var testDispatcher: TestDispatcher

    @Before
    fun setMainDispatcher() {
        testDispatcher = StandardTestDispatcher()
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun resetMainDispatcher() {
        Dispatchers.resetMain()
    }

    /** Test-only orchestration of the rollover contract used by SolarViewModel. */
    private class RolloverRig(
        private val scope: CoroutineScope,
        clock: Clock,
        private val events: MutableList<String>,
        var isNightMode: Boolean = false
    ) {
        var pollingJob: kotlinx.coroutines.Job? = null
            private set
        val requestStarted = CompletableDeferred<LocalDate>()
        val responseGate = CompletableDeferred<SolarDashboardData>()
        val reloadStarted = CompletableDeferred<Unit>()
        val reloadGate = CompletableDeferred<Unit>()
        var reloadJob: kotlinx.coroutines.Job? = null
            private set

        private val coordinator = LiveBatchCoordinator(clock) {
            // INVARIANT: Der Reload ist Geschwister des Poll-Jobs, damit dessen Stopp ihn nicht mit abbricht.
            reloadJob = scope.launch {
                stopPolling()
                events += "reload-start"
                reloadStarted.complete(Unit)
                try {
                    delay(100)
                    reloadGate.await()
                    events += "reload-end"
                } catch (cancelled: CancellationException) {
                    throw cancelled
                }
                if (!isNightMode) startIdlePolling()
            }
        }

        fun startStalePollingJob() {
            lateinit var thisJob: kotlinx.coroutines.Job
            thisJob = scope.launch {
                events += "poll-start"
                try {
                    coordinator.execute(
                        fetchFastBatch = { date ->
                            requestStarted.complete(date)
                            Result.success(responseGate.await())
                        },
                        onApply = { _, _ -> error("Ein Vortagswert darf nicht angewendet werden") },
                        onFailure = { error("Unerwarteter Fehler: $it") }
                    )
                    awaitCancellation()
                } finally {
                    // Verlängert absichtlich die alte Job-Bereinigung über den Reload hinaus.
                    withContext(NonCancellable) { delay(150) }
                    if (pollingJob === thisJob) pollingJob = null
                }
            }
            pollingJob = thisJob
        }

        private fun startIdlePolling() {
            lateinit var thisJob: kotlinx.coroutines.Job
            thisJob = scope.launch {
                events += "poll-start"
                try {
                    awaitCancellation()
                } finally {
                    if (pollingJob === thisJob) pollingJob = null
                }
            }
            pollingJob = thisJob
        }

        private fun stopPolling() {
            events += "stop"
            pollingJob?.cancel()
            pollingJob = null
        }
    }

    @Test
    fun rolloverOutsideNightModeWaitsForReloadBeforeStartingExactlyOnePoll() = runTest(testDispatcher) {
        val events = mutableListOf<String>()
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 0, TimeUtils.LONDON_ZONE).toInstant())
        val testScope = CoroutineScope(SupervisorJob() + testDispatcher)
        val rig = RolloverRig(testScope, clock, events)
        rig.startStalePollingJob()
        runCurrent()
        val oldJob = requireNotNull(rig.pollingJob)
        val requestedDate = rig.requestStarted.await()
        events.clear()

        clock.setInstant(ZonedDateTime.of(2026, 12, 7, 0, 0, 1, 0, TimeUtils.LONDON_ZONE).toInstant())
        rig.responseGate.complete(SolarDashboardData(power = 0.0, yieldDay = 7.0))
        runCurrent()
        assertTrue(oldJob.isCancelled)
        assertEquals(listOf("stop", "reload-start"), events)

        advanceTimeBy(99)
        runCurrent()
        assertFalse("Polling darf nicht starten, solange Reload-Delay aktiv ist", "poll-start" in events)
        assertFalse("Alte Poll-Bereinigung hält noch an", oldJob.isCompleted)

        advanceTimeBy(1)
        runCurrent()
        assertEquals(listOf("stop", "reload-start"), events)
        rig.reloadGate.complete(Unit)
        runCurrent()
        assertEquals(listOf("stop", "reload-start", "reload-end", "poll-start"), events)
        val newJob = requireNotNull(rig.pollingJob)
        assertFalse(newJob === oldJob)

        advanceTimeBy(50)
        runCurrent()
        assertTrue("Der alte Job darf die neue pollingJob-Referenz nicht löschen", rig.pollingJob === newJob)
        assertEquals(requestedDate, LocalDate.of(2026, 12, 6))
        testScope.cancel()
    }

    @Test
    fun rolloverInNightModeReloadsOnceWithoutRestartingPolling() = runTest(testDispatcher) {
        val events = mutableListOf<String>()
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 0, TimeUtils.LONDON_ZONE).toInstant())
        val testScope = CoroutineScope(SupervisorJob() + testDispatcher)
        val rig = RolloverRig(testScope, clock, events, isNightMode = true)
        rig.startStalePollingJob()
        runCurrent()
        rig.requestStarted.await()
        events.clear()

        clock.setInstant(ZonedDateTime.of(2026, 12, 7, 0, 0, 1, 0, TimeUtils.LONDON_ZONE).toInstant())
        rig.responseGate.complete(SolarDashboardData(power = 0.0, yieldDay = 7.0))
        runCurrent()
        rig.reloadStarted.await()
        advanceTimeBy(100)
        runCurrent()
        rig.reloadGate.complete(Unit)
        runCurrent()

        assertEquals(listOf("stop", "reload-start", "reload-end"), events)
        assertFalse("poll-start" in events)
        assertNull(rig.pollingJob)
        testScope.cancel()
    }

    @Test
    fun secondLateResponseForSameNewDayIsDiscardOnly() = runTest(testDispatcher) {
        val events = mutableListOf<String>()
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 0, TimeUtils.LONDON_ZONE).toInstant())
        var reloadCount = 0
        val coordinator = LiveBatchCoordinator(clock) { events += "reload-start"; reloadCount++ }
        val yesterday = SolarDashboardData(power = 1.0, yieldDay = 1.0)
        val firstGate = CompletableDeferred<SolarDashboardData>()
        val secondGate = CompletableDeferred<SolarDashboardData>()
        val firstResponse = async {
            coordinator.execute(
                fetchFastBatch = { firstGate.await().let { Result.success(it) } },
                onApply = { _, _ -> error("Vortagsantwort wurde angewendet") },
                onFailure = { error("Unerwarteter Fehler: $it") }
            )
        }
        val secondResponse = async {
            coordinator.execute(
                fetchFastBatch = { secondGate.await().let { Result.success(it) } },
                onApply = { _, _ -> error("Vortagsantwort wurde angewendet") },
                onFailure = { error("Unerwarteter Fehler: $it") }
            )
        }
        runCurrent()
        clock.setInstant(ZonedDateTime.of(2026, 12, 7, 0, 0, 1, 0, TimeUtils.LONDON_ZONE).toInstant())
        firstGate.complete(yesterday)
        secondGate.complete(yesterday)
        assertFalse(firstResponse.await())
        assertFalse(secondResponse.await())

        assertEquals(1, reloadCount)
        assertEquals(listOf("reload-start"), events)
    }

    @Test
    fun scopeCancellationCancelsActiveReloadAndPreventsFurtherPolling() = runTest(testDispatcher) {
        val events = mutableListOf<String>()
        val clock = MutableClock(ZonedDateTime.of(2026, 12, 6, 23, 59, 59, 0, TimeUtils.LONDON_ZONE).toInstant())
        val testScope = CoroutineScope(SupervisorJob() + testDispatcher)
        val rig = RolloverRig(testScope, clock, events)
        rig.startStalePollingJob()
        runCurrent()
        rig.requestStarted.await()
        events.clear()

        clock.setInstant(ZonedDateTime.of(2026, 12, 7, 0, 0, 1, 0, TimeUtils.LONDON_ZONE).toInstant())
        rig.responseGate.complete(SolarDashboardData(power = 0.0, yieldDay = 7.0))
        runCurrent()
        rig.reloadStarted.await()
        val activeReload = requireNotNull(rig.reloadJob)
        assertTrue(activeReload.isActive)
        testScope.cancel(CancellationException("Test-Scope-End"))
        runCurrent()

        assertTrue(activeReload.isCancelled)
        advanceUntilIdle()
        assertFalse("poll-start" in events)
    }

    private class MutableClock(
        private var currentInstant: Instant,
        private val zoneId: ZoneId = TimeUtils.LONDON_ZONE
    ) : Clock() {
        override fun getZone(): ZoneId = zoneId
        override fun withZone(zone: ZoneId): Clock =
            if (zone == zoneId) this else object : Clock() {
                override fun getZone(): ZoneId = zone
                override fun withZone(z: ZoneId): Clock = this@MutableClock.withZone(z)
                override fun instant(): Instant = this@MutableClock.instant()
            }
        override fun instant(): Instant = currentInstant
        fun setInstant(instant: Instant) {
            currentInstant = instant
        }
    }

    @Test
    fun sameDayResponseIsAppliedAndCached() = runBlocking {
        val tempDir = Files.createTempDirectory("midnight_same_day_test").toFile()
        try {
            val clock = MutableClock(
                ZonedDateTime.of(2026, 12, 6, 14, 0, 0, 0, TimeUtils.LONDON_ZONE).toInstant()
            )
            val cacheManager = SolarCacheManager(tempDir, clock)
            var appliedData: SolarDashboardData? = null
            var stopPollingCount = 0
            var reloadCount = 0

            val coordinator = LiveBatchCoordinator(
                clock = clock,
                triggerReload = { stopPollingCount++; reloadCount++ }
            )

            val expected = SolarDashboardData(
                power = 180.0,
                yieldDay = 950.0,
                lastUpdated = clock.instant()
            )
            var capturedRequestDate: LocalDate? = null

            val applied = coordinator.execute(
                fetchFastBatch = { requestDate ->
                    capturedRequestDate = requestDate
                    Result.success(expected)
                },
                onApply = { data, requestDate ->
                    appliedData = data
                    cacheManager.saveDashboard(data, requestDate)
                },
                onFailure = { error("Unexpected failure: $it") }
            )

            assertTrue(applied)
            assertEquals(LocalDate.of(2026, 12, 6), capturedRequestDate)
            assertEquals(expected, appliedData)
            assertEquals(0, stopPollingCount)
            assertEquals(0, reloadCount)

            val cached = cacheManager.loadDashboard()
            assertNotNull(cached)
            assertEquals(180.0, requireNotNull(cached?.power), 0.001)
            assertEquals(950.0, requireNotNull(cached?.yieldDay), 0.001)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun midnightRolloverDiscardsPreviousDayResultSkipsTodayCacheAndReloadsOnce() = runBlocking {
        val tempDir = Files.createTempDirectory("midnight_rollover_test").toFile()
        try {
            val beforeMidnight = ZonedDateTime.of(2026, 12, 6, 23, 59, 55, 0, TimeUtils.LONDON_ZONE).toInstant()
            val afterMidnight = ZonedDateTime.of(2026, 12, 7, 0, 0, 5, 0, TimeUtils.LONDON_ZONE).toInstant()
            val clock = MutableClock(beforeMidnight)
            val cacheManager = SolarCacheManager(tempDir, clock)

            var uiStateData: SolarDashboardData? = null
            var stopPollingCount = 0
            var reloadCount = 0

            val coordinator = LiveBatchCoordinator(
                clock = clock,
                triggerReload = { stopPollingCount++; reloadCount++ }
            )

            val yesterdayData = SolarDashboardData(
                power = 0.0,
                yieldDay = 1234.0,
                lastUpdated = beforeMidnight
            )
            var firstRequestDate: LocalDate? = null

            val firstApplied = coordinator.execute(
                fetchFastBatch = { requestDate ->
                    firstRequestDate = requestDate
                    // Simulate midnight passing while the network request is in flight.
                    clock.setInstant(afterMidnight)
                    Result.success(yesterdayData)
                },
                onApply = { data, requestDate ->
                    uiStateData = data
                    cacheManager.saveDashboard(data, requestDate)
                },
                onFailure = { error("Unexpected failure: $it") }
            )

            assertFalse(firstApplied)
            assertEquals(LocalDate.of(2026, 12, 6), firstRequestDate)
            assertNull(uiStateData)
            assertNull(cacheManager.loadDashboard())
            assertEquals(1, stopPollingCount)
            assertEquals(1, reloadCount)

            // Guard must not trigger a second reload for the same target date (loop protection).
            val guard = MidnightRolloverGuard()
            assertEquals(
                MidnightRolloverAction.DISCARD_AND_RELOAD,
                guard.evaluate(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 7))
            )
            assertEquals(
                MidnightRolloverAction.DISCARD_ONLY,
                guard.evaluate(LocalDate.of(2026, 12, 6), LocalDate.of(2026, 12, 7))
            )

            // Triggered reload for the new day applies and caches normally.
            val newDayData = SolarDashboardData(
                power = 0.0,
                yieldDay = 0.0,
                lastUpdated = afterMidnight
            )
            var reloadRequestDate: LocalDate? = null
            val reloadApplied = coordinator.execute(
                fetchFastBatch = { requestDate ->
                    reloadRequestDate = requestDate
                    Result.success(newDayData)
                },
                onApply = { data, requestDate ->
                    uiStateData = data
                    cacheManager.saveDashboard(data, requestDate)
                },
                onFailure = { error("Unexpected failure: $it") }
            )

            assertTrue(reloadApplied)
            assertEquals(LocalDate.of(2026, 12, 7), reloadRequestDate)
            assertEquals(newDayData, uiStateData)
            assertEquals(1, reloadCount)
            assertEquals(0.0, requireNotNull(cacheManager.loadDashboard()?.yieldDay), 0.001)
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun cacheRejectsYesterdayEntryAfterMidnight() = runBlocking {
        val tempDir = Files.createTempDirectory("midnight_cache_test").toFile()
        try {
            val beforeMidnight = ZonedDateTime.of(2026, 12, 6, 23, 59, 55, 0, TimeUtils.LONDON_ZONE).toInstant()
            val afterMidnight = ZonedDateTime.of(2026, 12, 7, 0, 0, 5, 0, TimeUtils.LONDON_ZONE).toInstant()
            val clock = MutableClock(beforeMidnight)
            val cacheManager = SolarCacheManager(tempDir, clock)

            val yesterdayData = SolarDashboardData(
                power = 0.0,
                yieldDay = 1500.0,
                lastUpdated = beforeMidnight
            )
            cacheManager.saveDashboard(yesterdayData, LocalDate.of(2026, 12, 6))
            assertNotNull(cacheManager.loadDashboard())

            // After midnight, yesterday's cache entry must not be accepted as today's state.
            clock.setInstant(afterMidnight)
            assertNull(cacheManager.loadDashboard())

            // Even a delayed write after midnight with yesterday's requestDate must be ignored on load today.
            cacheManager.saveDashboard(yesterdayData, LocalDate.of(2026, 12, 6))
            assertNull(cacheManager.loadDashboard())
        } finally {
            tempDir.deleteRecursively()
        }
    }

    @Test
    fun historicalDayQueryForPastDateIsNotDiscardedByTodayCheck() = runBlocking {
        val tempDir = Files.createTempDirectory("midnight_historical_test").toFile()
        try {
            val afterMidnight = ZonedDateTime.of(2026, 12, 7, 0, 0, 5, 0, TimeUtils.LONDON_ZONE).toInstant()
            val clock = MutableClock(afterMidnight)
            val cacheManager = SolarCacheManager(tempDir, clock)
            val pastDate = LocalDate.of(2026, 12, 5)

            assertEquals("2026-12-05T00:00:00Z", TimeUtils.getDayStartUtc(pastDate))
            assertEquals("2026-12-05T23:59:59Z", TimeUtils.getDayEndUtc(pastDate))

            val historicalDay = HistoricalSolarDay(
                date = pastDate,
                powerPoints = listOf(DataPoint(1_764_936_000_000L, 120.0)),
                yieldKwh = 1.45,
                peakWatt = 120.0,
                peakTimestampMillis = 1_764_936_000_000L
            )
            cacheManager.saveHistoricalDay(historicalDay)
            val loaded = cacheManager.loadHistoricalDay(pastDate)
            assertEquals(historicalDay, loaded)
        } finally {
            tempDir.deleteRecursively()
        }
    }
}
