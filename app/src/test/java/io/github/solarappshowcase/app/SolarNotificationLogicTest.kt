package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.util.CriticalAlarmEvent
import io.github.solarappshowcase.app.util.SolarNotificationLogic
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant
import java.time.LocalDate

class SolarNotificationLogicTest {


    @Test
    fun criticalAlarmNotifiesOncePerEventAndResetsOnNormalStatus() {
        val initial = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 30,
            timestampMillis = 1_000L,
            previousState = null,
            enabled = true
        )
        assertTrue(initial.shouldNotify)
        assertEquals(CriticalAlarmEvent(30, 1_000L), initial.nextState)

        val repeated = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 30,
            timestampMillis = 1_000L,
            previousState = initial.nextState,
            enabled = true
        )
        assertFalse(repeated.shouldNotify)

        val repeatedCode = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 30,
            timestampMillis = 2_000L,
            previousState = initial.nextState,
            enabled = true
        )
        assertFalse(repeatedCode.shouldNotify)
        assertEquals(initial.nextState, repeatedCode.nextState)

        val warning = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 10,
            timestampMillis = 3_000L,
            previousState = repeatedCode.nextState,
            enabled = true
        )
        assertFalse(warning.shouldNotify)
        assertEquals(repeatedCode.nextState, warning.nextState)

        val normal = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 0,
            timestampMillis = 4_000L,
            previousState = repeatedCode.nextState,
            enabled = true
        )
        assertEquals(null, normal.nextState)

        val afterReset = SolarNotificationLogic.evaluateCriticalAlarm(
            code = 30,
            timestampMillis = 1_000L,
            previousState = normal.nextState,
            enabled = true
        )
        assertTrue(afterReset.shouldNotify)
    }

    @Test
    fun dailyRecordRequiresHistoricalDataAndStrictlyExceedsMinimumAndBest() {
        val now = Instant.parse("2026-07-14T23:30:00Z")

        assertFalse(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 2.0,
                previousBestDayKwh = null,
                lastNotifiedDate = null,
                now = now
            )
        )
        assertFalse(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 0.1,
                previousBestDayKwh = 0.05,
                lastNotifiedDate = null,
                now = now
            )
        )
        assertFalse(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 1.5,
                previousBestDayKwh = 1.5,
                lastNotifiedDate = null,
                now = now
            )
        )
        assertTrue(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 1.51,
                previousBestDayKwh = 1.5,
                lastNotifiedDate = null,
                now = now
            )
        )
    }

    @Test
    fun dailyRecordIsLimitedToOnePerLondonCalendarDate() {
        val shortlyAfterLondonMidnight = Instant.parse("2026-07-14T23:30:00Z")
        val londonDate = LocalDate.parse("2026-07-15")

        assertTrue(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 1.1,
                previousBestDayKwh = 1.0,
                lastNotifiedDate = londonDate.minusDays(1),
                now = shortlyAfterLondonMidnight
            )
        )
        assertFalse(
            SolarNotificationLogic.shouldNotifyDailyRecord(
                todayYieldKwh = 1.1,
                previousBestDayKwh = 1.0,
                lastNotifiedDate = londonDate,
                now = shortlyAfterLondonMidnight
            )
        )
    }

    @Test
    fun previousBestUsesOnlyEarlierValidLondonDaysAndConvertsWhToKwh() {
        val today = Instant.parse("2026-07-14T23:30:00Z")
        val history = listOf(
            DataPoint(Instant.parse("2026-07-13T23:30:00Z").toEpochMilli(), 1_200.0),
            DataPoint(Instant.parse("2026-07-14T23:15:00Z").toEpochMilli(), 4_000.0),
            DataPoint(Instant.parse("2026-07-12T23:30:00Z").toEpochMilli(), Double.NaN)
        )

        assertEquals(1.2, SolarNotificationLogic.previousBestDayKwh(history, today)!!, 0.0)
    }
}
