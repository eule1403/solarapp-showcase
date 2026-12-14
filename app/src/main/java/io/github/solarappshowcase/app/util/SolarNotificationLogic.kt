package io.github.solarappshowcase.app.util

import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.domain.model.SystemStatus
import io.github.solarappshowcase.app.domain.model.StatusCatalog
import io.github.solarappshowcase.app.domain.model.StatusSeverity
import java.time.Clock
import java.time.Instant
import java.time.LocalDate

data class CriticalAlarmEvent(
    val code: Int,
    val timestampMillis: Long?
)

data class CriticalAlarmEvaluation(
    val shouldNotify: Boolean,
    val stateChanged: Boolean,
    val nextState: CriticalAlarmEvent?
)

object SolarNotificationLogic {
    const val MIN_DAILY_RECORD_KWH = 0.1

    fun evaluateCriticalAlarm(
        code: Int?,
        timestampMillis: Long?,
        previousState: CriticalAlarmEvent?,
        enabled: Boolean
    ): CriticalAlarmEvaluation = evaluateCriticalAlarmAt(
        code = code,
        timestampMillis = timestampMillis,
        previousState = previousState,
        enabled = enabled,
        clock = Clock.systemUTC()
    )

    internal fun evaluateCriticalAlarmAt(
        code: Int?,
        timestampMillis: Long?,
        previousState: CriticalAlarmEvent?,
        enabled: Boolean,
        clock: Clock
    ): CriticalAlarmEvaluation {
        if (code == null) {
            return CriticalAlarmEvaluation(
                shouldNotify = false,
                stateChanged = false,
                nextState = previousState
            )
        }

        if (!SystemStatus.isVisible(
                code = code,
                alarmTimestamp = timestampMillis?.let(Instant::ofEpochMilli),
                clock = clock
            )
        ) {
            return CriticalAlarmEvaluation(
                shouldNotify = false,
                stateChanged = previousState != null,
                nextState = null
            )
        }

        val statusKey = SystemStatus.codeToStatusKey(code)
        return when (StatusCatalog.lookup(statusKey).severity) {
            StatusSeverity.INFO_GRAY -> CriticalAlarmEvaluation(
                shouldNotify = false,
                stateChanged = previousState != null,
                nextState = null
            )
            StatusSeverity.WARNING_YELLOW -> CriticalAlarmEvaluation(
                shouldNotify = false,
                stateChanged = false,
                nextState = previousState
            )
            StatusSeverity.CRITICAL_RED -> {
                val event = CriticalAlarmEvent(code, timestampMillis)
                val isNewEvent = previousState?.code != code
                CriticalAlarmEvaluation(
                    shouldNotify = enabled && isNewEvent,
                    stateChanged = isNewEvent,
                    nextState = if (isNewEvent) event else previousState
                )
            }
        }
    }

    fun previousBestDayKwh(
        historyMonth: List<DataPoint>,
        now: Instant
    ): Double? {
        val today = now.atZone(TimeUtils.LONDON_ZONE).toLocalDate()
        return historyMonth.asSequence()
            .filter { point ->
                point.value.isFinite() &&
                    point.value in 0.0..12000.0 &&
                    Instant.ofEpochMilli(point.timestamp)
                        .atZone(TimeUtils.LONDON_ZONE)
                        .toLocalDate()
                        .isBefore(today)
            }
            .map { it.value / 1000.0 }
            .maxOrNull()
    }

    fun shouldNotifyDailyRecord(
        todayYieldKwh: Double?,
        previousBestDayKwh: Double?,
        lastNotifiedDate: LocalDate?,
        now: Instant
    ): Boolean {
        val today = now.atZone(TimeUtils.LONDON_ZONE).toLocalDate()
        val todayYield = todayYieldKwh?.takeIf {
            it.isFinite() && it > MIN_DAILY_RECORD_KWH
        } ?: return false
        val previousBest = previousBestDayKwh?.takeIf(Double::isFinite) ?: return false
        return today != lastNotifiedDate && todayYield > previousBest
    }
}
