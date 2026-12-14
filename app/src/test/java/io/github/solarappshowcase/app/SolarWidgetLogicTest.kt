package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.util.TimeUtils
import io.github.solarappshowcase.app.widget.SparkPoint
import io.github.solarappshowcase.app.widget.SolarWidgetLogic
import io.github.solarappshowcase.app.widget.WidgetSizeClass
import io.github.solarappshowcase.app.widget.WidgetSingleFlight
import io.github.solarappshowcase.app.widget.bezierSegments
import io.github.solarappshowcase.app.widget.capSparklineDimensions
import io.github.solarappshowcase.app.widget.compactLayoutDecision
import io.github.solarappshowcase.app.widget.computeTileInnerWidthDp
import io.github.solarappshowcase.app.widget.headerTimeText
import io.github.solarappshowcase.app.widget.isManualRefreshBlocked
import io.github.solarappshowcase.app.widget.isRefreshActive
import io.github.solarappshowcase.app.widget.peakPowerW
import io.github.solarappshowcase.app.widget.progressBitmapKey
import io.github.solarappshowcase.app.widget.progressBitmapSize
import io.github.solarappshowcase.app.widget.progressFraction
import io.github.solarappshowcase.app.widget.resolveWidgetSize
import io.github.solarappshowcase.app.widget.shouldResetRefreshTimestampOnFinish
import io.github.solarappshowcase.app.widget.shouldSkipPeriodicSync
import io.github.solarappshowcase.app.widget.smoothSeries
import io.github.solarappshowcase.app.widget.solarWidgetLayoutForWidth
import io.github.solarappshowcase.app.widget.sparklineCoordinates
import io.github.solarappshowcase.app.widget.sparklineHash
import io.github.solarappshowcase.app.widget.sparklinePoints
import io.github.solarappshowcase.app.widget.sparklineSize
import io.github.solarappshowcase.app.widget.tileValueFontSp
import io.github.solarappshowcase.app.widget.visibleBentoTileCount
import io.github.solarappshowcase.app.widget.widgetEmptyHint
import io.github.solarappshowcase.app.widget.widgetHeaderDecision
import io.github.solarappshowcase.app.widget.widgetSizeClass
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Clock
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.ZonedDateTime

class SolarWidgetLogicTest {
    @Test
    fun widgetLayoutUsesCompactLabelsOnlyBelowCompactBreakpoint() {
        val compact = solarWidgetLayoutForWidth(169.9f)
        assertTrue(compact.isCompact)
        assertEquals("Heute", compact.yieldLabel)

        val regular = solarWidgetLayoutForWidth(170f)
        assertFalse(regular.isCompact)
        assertEquals("Tagesertrag", regular.yieldLabel)
    }

    @Test
    fun sizeFallbacksAndDynamicBreakpointsMatchProviderAndGridSizes() {
        assertEquals(110f to 40f, resolveWidgetSize(0f, -1f, 110f, 40f))
        assertEquals(180f to 110f, resolveWidgetSize(Float.NaN, 0f, 180f, 110f))
        assertEquals(WidgetSizeClass.Compact, widgetSizeClass(169.9f, 200f))
        assertEquals(WidgetSizeClass.Compact, widgetSizeClass(180f, 99.9f))
        assertEquals(WidgetSizeClass.Medium, widgetSizeClass(170f, 100f))
        assertEquals(WidgetSizeClass.Medium, widgetSizeClass(239.9f, 100f))
        assertEquals(WidgetSizeClass.Large, widgetSizeClass(240f, 100f))
    }

    @Test
    fun extendedTileVisibilityHeaderPriorityAndEmptyStateAreDeterministic() {
        assertEquals(2, visibleBentoTileCount(false))
        assertEquals(3, visibleBentoTileCount(true))
        assertEquals("Tippen zum Aktualisieren", widgetEmptyHint(false))
        assertEquals(null, widgetEmptyHint(true))
        assertTrue(widgetHeaderDecision(260f, 1f, true).showTitleText)
        assertTrue(widgetHeaderDecision(340f, 1.3f, true).showTitleText)
        val largeText = widgetHeaderDecision(240f, 2f, true)
        assertFalse(largeText.showStatusPill)
        assertFalse(largeText.showTitleText)
    }

    @Test
    fun refreshIndicatorExpiresAndYieldProgressHasMinimumVisibleFraction() {
        assertTrue(isRefreshActive(100L, 30_099L))
        assertFalse(isRefreshActive(100L, 30_100L))
        assertEquals(0f, progressFraction(0.0), 0f)
        assertEquals(0.08f, progressFraction(21.0), 0f)
        assertEquals(1f, progressFraction(1_000.0), 0f)
    }

    @Test
    fun sparklineSmoothingBoundsAndDarkModeCacheKeyArePureKotlin() {
        assertEquals(listOf(1.5, 2.0, 2.5), smoothSeries(listOf(1.0, 2.0, 3.0)))
        assertEquals(listOf(1.0, 3.0), smoothSeries(listOf(1.0, Double.NaN, 3.0)))
        assertEquals(600 to 200, capSparklineDimensions(800, 500))
        val series = listOf(DataPoint(1L, 1.0), DataPoint(2L, 2.0))
        assertTrue(sparklineHash(series, 100, 40, true) != sparklineHash(series, 100, 40, false))
    }

    @Test
    fun headerTileAndSparklineGeometryBoundaries() {
        assertEquals("12:34", headerTimeText(339f, 1f, false, "12:34"))
        assertEquals("Aktualisiert 12:34", headerTimeText(340f, 1f, false, "12:34"))
        assertEquals("HH:mm", headerTimeText(340f, 1.06f, false, "HH:mm"))
        assertEquals("Aktualisiere…", headerTimeText(400f, 1f, true, "12:34"))
        assertEquals(16, tileValueFontSp("1,42 kWh", 100f, 1f))
        assertEquals(12, tileValueFontSp("1,42 kWh", 40f, 1f))
        assertTrue(sparklinePoints(emptyList(), 100, 40, true).isEmpty())
        assertTrue(sparklinePoints(listOf(0.0, Double.NaN), 100, 40, true).isNotEmpty())
        assertEquals(1, bezierSegments(listOf(SparkPoint(1f, 5f), SparkPoint(8f, 6f))).size)
        assertEquals(20 to 8, progressBitmapSize(10f, 2f))
        assertEquals(progressBitmapKey(20, 8, true, 0.111f), progressBitmapKey(20, 8, true, 0.114f))
    }

    @Test
    fun tileInnerWidthAndProgressBitmapKeyIncludeNativeDimensionsAndRoundedFraction() {
        assertEquals(84f, computeTileInnerWidthDp(240f, 2), 0.001f)
        assertEquals(46.666668f, computeTileInnerWidthDp(240f, 3), 0.001f)
        assertEquals(0f, computeTileInnerWidthDp(20f, 2), 0f)
        val baseline = progressBitmapKey(80, 8, true, 0.111f)
        assertEquals(baseline, progressBitmapKey(80, 8, true, 0.114f))
        assertTrue(baseline != progressBitmapKey(81, 8, true, 0.111f))
        assertTrue(baseline != progressBitmapKey(80, 9, true, 0.111f))
        assertTrue(baseline != progressBitmapKey(80, 8, false, 0.111f))
        assertTrue(baseline != progressBitmapKey(80, 8, true, 0.121f))
    }

    @Test
    fun compactLayoutChoosesPowerSizeBeforeMaximumFittingLinesAndYield() {
        val threeLines = compactLayoutDecision(190f, 90f, 1f, "123 W", "1,42 kWh")
        assertEquals(28, threeLines.powerSp)
        assertEquals(3, threeLines.visibleLines)
        assertEquals("Heute 1,42 kWh", threeLines.yieldText)

        val twoLines = compactLayoutDecision(110f, 66f, 1f, "123 W", "1,42 kWh")
        assertFalse(twoLines.showOpenButton)
        assertEquals(2, twoLines.visibleLines)
        assertEquals("1,42 kWh", twoLines.yieldText)
        val oneLine = compactLayoutDecision(110f, 35f, 2f, "123 W", "1,42 kWh")
        assertEquals(1, oneLine.visibleLines)
        assertEquals(null, oneLine.yieldText)
        assertTrue(oneLine.mainTapOpensApp)
        assertEquals(20, oneLine.powerSp)
    }

    @Test
    fun compactYieldDropsWholeLabelThenValueAndNeverShowsEllipsis() {
        val valueOnly = compactLayoutDecision(140f, 80f, 1f, "123 W", "1,42 kWh")
        assertEquals("1,42 kWh", valueOnly.yieldText)
        val omitted = compactLayoutDecision(110f, 80f, 1f, "123 W", "999 Wh sehr lang")
        assertEquals(null, omitted.yieldText)
    }

    @Test
    fun peakIgnoresEmptyZeroAndNanPointsAndIncludesCurrentPower() {
        assertEquals(312.0, peakPowerW(listOf(DataPoint(1, 0.0), DataPoint(2, Double.NaN)), 312.0)!!, 0.0)
        assertEquals(null, peakPowerW(emptyList(), null))
        assertEquals(0.0, peakPowerW(listOf(DataPoint(1, 0.0)), null)!!, 0.0)
    }

    @Test
    fun sparklineBoundsHashAndNanSanitizationAreDeterministic() {
        assertEquals(600 to 200, sparklineSize(900, 400))
        val finite = listOf(DataPoint(1, 2.0))
        assertEquals(1, sparklinePoints(finite + DataPoint(2, Double.NaN)).size)
        assertEquals(sparklineHash(finite, 20, 10), sparklineHash(finite + DataPoint(2, Double.NaN), 20, 10))
        assertTrue(sparklineHash(finite, 20, 10) != sparklineHash(finite, 21, 10))
        assertTrue(sparklinePoints(listOf(DataPoint(1, Double.NaN))).isEmpty())
        assertTrue(sparklineCoordinates(emptyList(), 40, 20).isEmpty())
        assertTrue(sparklineCoordinates(listOf(DataPoint(1, Double.NaN), DataPoint(2, 1.0)), 40, 20).isEmpty())
        assertEquals(2, sparklineCoordinates(listOf(DataPoint(1, 0.0), DataPoint(2, 1.0)), 40, 20).size)
    }

    @Test
    fun periodicAndManualRefreshPoliciesAreDeterministic() {
        assertTrue(isManualRefreshBlocked(14_999L, 1L, 0L))
        assertFalse(isManualRefreshBlocked(15_001L, 1L, 0L))
        assertFalse(isManualRefreshBlocked(5_000L, 0L, 0L))
        assertFalse(isManualRefreshBlocked(10L, 20L, 0L))
        assertTrue(isManualRefreshBlocked(5_000L, 0L, 4_000L))
        assertTrue(shouldSkipPeriodicSync(isManual = false, isNight = true))
        assertFalse(shouldSkipPeriodicSync(isManual = true, isNight = true))
        assertFalse(shouldSkipPeriodicSync(isManual = false, isNight = false))
        assertTrue(shouldResetRefreshTimestampOnFinish(isManual = true))
        assertFalse(shouldResetRefreshTimestampOnFinish(isManual = false))
    }

    @Test
    fun cancellingOneSingleFlightWaiterDoesNotCancelFlightOrOtherWaiter() = runBlocking {
        val scope = kotlinx.coroutines.CoroutineScope(SupervisorJob() + Dispatchers.Unconfined)
        val shared = WidgetSingleFlight<Int>(scope)
        val gate = CompletableDeferred<Int>()
        var fetches = 0
        val waiter = async(start = CoroutineStart.UNDISPATCHED) { shared.await { fetches++; gate.await() } }
        val cancelled = launch(start = CoroutineStart.UNDISPATCHED) { shared.await { fetches++; gate.await() } }
        cancelled.cancel()
        gate.complete(7)
        assertEquals(7, waiter.await())
        assertEquals(1, fetches)
        scope.coroutineContext[Job]?.cancel()
        Unit
    }

    @Test
    fun nightDetectionUsesSunriseAndSunsetPlusOneHour() {
        val date = LocalDate.of(2026, 11, 24)
        val times = SolarCalculator.calculateSunriseSunset(date = date)

        assertTrue(SolarWidgetLogic.isNight(times.sunrise.minusMinutes(1)))
        assertTrue(SolarWidgetLogic.isNight(times.sunset.plusHours(1).plusMinutes(1)))
        assertFalse(SolarWidgetLogic.isNight(times.sunrise.plusHours(2)))
    }

    @Test
    fun healthFailureFallsBackToCacheWithoutFetchingFastBatch() = runBlocking {
        val cached = SolarDashboardData(power = 42.0)
        var healthChecks = 0
        var fastBatchCalls = 0

        val result = SolarWidgetLogic.refreshDashboard(
            isNight = false,
            loadCache = { cached },
            checkHealth = {
                healthChecks++
                false
            },
            fetchFastBatch = {
                fastBatchCalls++
                SolarDashboardData(power = 100.0)
            }
        )

        assertEquals(cached, result.dashboard)
        assertFalse(result.fetched)
        assertEquals(1, healthChecks)
        assertEquals(0, fastBatchCalls)
    }

    @Test
    fun fastBatchFailureKeepsCachedDashboard() = runBlocking {
        val cached = SolarDashboardData(power = 42.0)
        val result = SolarWidgetLogic.refreshDashboard(
            isNight = false,
            loadCache = { cached },
            checkHealth = { true },
            fetchFastBatch = { null }
        )

        assertEquals(cached, result.dashboard)
        assertFalse(result.fetched)
    }

    @Test
    fun successfulHealthCheckFetchesFastBatchAndNightSkipsNetwork() = runBlocking {
        val cached = SolarDashboardData(power = 42.0)
        val fetched = SolarDashboardData(power = 100.0)
        var healthChecks = 0
        var fastBatchCalls = 0

        val onlineResult = SolarWidgetLogic.refreshDashboard(
            isNight = false,
            loadCache = { cached },
            checkHealth = {
                healthChecks++
                true
            },
            fetchFastBatch = {
                fastBatchCalls++
                fetched
            }
        )
        assertEquals(fetched, onlineResult.dashboard)
        assertTrue(onlineResult.fetched)
        assertEquals(1, healthChecks)
        assertEquals(1, fastBatchCalls)

        val nightResult = SolarWidgetLogic.refreshDashboard(
            isNight = true,
            loadCache = { cached },
            checkHealth = {
                healthChecks++
                true
            },
            fetchFastBatch = {
                fastBatchCalls++
                fetched
            }
        )
        assertEquals(cached, nightResult.dashboard)
        assertFalse(nightResult.fetched)
        assertEquals(1, healthChecks)
        assertEquals(1, fastBatchCalls)
    }

    @Test
    fun yieldFormattingUsesWhBelowThresholdAndKwhFromThreshold() {
        assertEquals("890 Wh", SolarWidgetLogic.formatYield(890.0))
        assertEquals("999 Wh", SolarWidgetLogic.formatYield(999.0))
        assertEquals("1.00 kWh", SolarWidgetLogic.formatYield(1000.0))
        assertEquals("1.48 kWh", SolarWidgetLogic.formatYield(1480.0))
    }

    @Test
    fun lastUpdateUsesLondonLocalTime() {
        val instant = ZonedDateTime.of(
            2026,
            11,
            24,
            13,
            5,
            0,
            0,
            TimeUtils.UTC_ZONE
        ).toInstant()

        assertEquals("13:05", SolarWidgetLogic.formatLastUpdated(instant))
        assertEquals("--:--", SolarWidgetLogic.formatLastUpdated(null))
    }

    @Test
    fun refreshDashboardMergesCachedExtendedDataAndAppendsTodayEfficiencySample() = runBlocking {
        val today = LocalDate.of(2026, 11, 24)
        val firstTs = today.atTime(10, 0).atZone(TimeUtils.LONDON_ZONE).toInstant()
        val secondTs = today.atTime(10, 30).atZone(TimeUtils.LONDON_ZONE).toInstant()
        val cachedVoltage = listOf(DataPoint(firstTs.toEpochMilli(), 231.2))
        val cachedFrequency = listOf(DataPoint(firstTs.toEpochMilli(), 50.01))
        val cachedEfficiency = listOf(DataPoint(firstTs.toEpochMilli(), 95.4))
        val cachedCurve = listOf(DataPoint(firstTs.toEpochMilli(), 210.0), DataPoint(secondTs.toEpochMilli(), 312.0))
        val cached = SolarDashboardData(
            power = 120.0,
            curveActual = cachedCurve,
            efficiency = 95.4,
            efficiencyHistory = cachedEfficiency,
            gridVoltage = cachedVoltage,
            gridFrequency = cachedFrequency,
            systemStatusCode = 10,
            systemStatusTimestampMillis = firstTs.toEpochMilli(),
            alarmTimestampMs = firstTs.toEpochMilli()
        )
        val fetched = SolarDashboardData(
            power = 185.0,
            lastPacTimestamp = secondTs,
            yieldDay = 640.0,
            efficiency = 96.8
        )

        val result = SolarWidgetLogic.refreshDashboard(
            isNight = false,
            loadCache = { cached },
            checkHealth = { true },
            fetchFastBatch = { fetched },
            today = today
        )

        assertTrue(result.fetched)
        val merged = requireNotNull(result.dashboard)
        assertEquals(185.0, merged.power!!, 0.001)
        assertEquals(640.0, merged.yieldDay!!, 0.001)
        assertEquals(cachedVoltage, merged.gridVoltage)
        assertEquals(cachedFrequency, merged.gridFrequency)
        assertEquals(cachedCurve, merged.curveActual)
        assertEquals(10, merged.systemStatusCode)
        assertEquals(firstTs.toEpochMilli(), merged.alarmTimestampMs)
        assertEquals(
            cachedEfficiency + DataPoint(secondTs.toEpochMilli(), 96.8),
            merged.efficiencyHistory
        )
    }

    @Test
    fun mergeWithCachedDropsPreviousDayEfficiencyHistoryOnDayRollover() {
        val yesterday = LocalDate.of(2026, 11, 23)
        val today = LocalDate.of(2026, 11, 24)
        val yesterdayTs = yesterday.atTime(15, 0).atZone(TimeUtils.LONDON_ZONE).toInstant()
        val todayTs = today.atTime(9, 0).atZone(TimeUtils.LONDON_ZONE).toInstant()
        val cached = SolarDashboardData(
            efficiencyHistory = listOf(DataPoint(yesterdayTs.toEpochMilli(), 94.0))
        )
        val fetched = SolarDashboardData(
            lastPacTimestamp = todayTs,
            efficiency = 97.1
        )

        val merged = SolarWidgetLogic.mergeWithCached(fetched, cached, today = today)

        assertEquals(listOf(DataPoint(todayTs.toEpochMilli(), 97.1)), merged.efficiencyHistory)
    }

    @Test
    fun mergeWithCachedDoesNotCarryExpiredInfoAlarmForward() {
        val now = Instant.parse("2026-12-06T12:00:00Z")
        val clock = Clock.fixed(now, ZoneOffset.UTC)
        val expiredTimestamp = now.minusSeconds(24 * 60 * 60).toEpochMilli()
        val fetched = SolarDashboardData(power = 120.0)

        listOf(1, 2).forEach { code ->
            val cached = SolarDashboardData(
                systemStatusCode = code,
                systemStatusTimestampMillis = expiredTimestamp,
                alarmTimestampMs = expiredTimestamp
            )
            val merged = SolarWidgetLogic.mergeWithCachedAt(
                fetched,
                cached,
                today = LocalDate.of(2026, 12, 6),
                clock = clock
            )

            assertEquals(null, merged.systemStatusCode)
            assertEquals(null, merged.systemStatusTimestampMillis)
            assertEquals(null, merged.alarmTimestampMs)
        }
    }

    @Test
    fun refreshTimeoutCancelsHealthCheckAndDoesNotStartFastBatch() = runBlocking {
        var fastBatchCalls = 0
        val result = runCatching {
            withTimeout(1L) {
                SolarWidgetLogic.refreshDashboard(
                    isNight = false,
                    loadCache = { SolarDashboardData(power = 42.0) },
                    checkHealth = {
                        delay(100L)
                        true
                    },
                    fetchFastBatch = {
                        fastBatchCalls++
                        SolarDashboardData(power = 100.0)
                    }
                )
            }
        }

        assertTrue(result.exceptionOrNull() is TimeoutCancellationException)
        assertEquals(0, fastBatchCalls)
    }
}
