package io.github.solarappshowcase.app.presentation.viewmodel

import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.usecase.SolarCalculator
import io.github.solarappshowcase.app.util.TimeUtils
import kotlinx.coroutines.sync.Mutex
import java.time.Clock
import java.time.LocalDate
import java.time.ZonedDateTime

internal fun resolveResumeNightMode(
    wasNightMode: Boolean,
    now: ZonedDateTime,
    sunrise: ZonedDateTime,
    sunset: ZonedDateTime
): Boolean = if (!SolarCalculator.isNight(now, sunrise, sunset)) false else wasNightMode

internal object SlowBatchPolicy {
    const val COOLDOWN_MILLIS = 15 * 60 * 1000L

    fun shouldFetch(lastSuccessfulFetchMillis: Long, nowMillis: Long, force: Boolean): Boolean =
        force ||
            lastSuccessfulFetchMillis == 0L ||
            nowMillis - lastSuccessfulFetchMillis >= COOLDOWN_MILLIS

    fun lastSuccessfulFetchMillis(
        previousMillis: Long,
        succeeded: Boolean,
        nowMillis: Long
    ): Long = if (succeeded) nowMillis else previousMillis
}

internal class ForegroundPollingGuard {
    var isInForeground: Boolean = false
        private set

    fun onResume() {
        isInForeground = true
    }

    fun onPause() {
        isInForeground = false
    }

    fun canStartPolling(isNightMode: Boolean): Boolean =
        isInForeground && !isNightMode
}

internal class RefreshGate {
    private val mutex = Mutex()

    suspend fun runWhenAvailable(action: suspend () -> Unit): Boolean {
        mutex.lock()
        return try {
            action()
            true
        } finally {
            mutex.unlock()
        }
    }

    suspend fun runIfIdle(action: suspend () -> Unit): Boolean {
        if (!mutex.tryLock()) return false
        return try {
            action()
            true
        } finally {
            mutex.unlock()
        }
    }
}

internal enum class MidnightRolloverAction {
    APPLY,
    DISCARD_AND_RELOAD,
    DISCARD_ONLY
}

internal class MidnightRolloverGuard {
    private var lastReloadTargetDate: LocalDate? = null

    fun evaluate(requestDate: LocalDate, responseDate: LocalDate): MidnightRolloverAction {
        if (responseDate == requestDate) return MidnightRolloverAction.APPLY
        // INVARIANT: Pro Datumswechsel maximal einen Reload auslösen, um bei verspäteten Antworten über 00:00 Uhr Endlosschleifen zu verhindern – nicht ohne Rücksprache ändern.
        return if (lastReloadTargetDate != responseDate) {
            lastReloadTargetDate = responseDate
            MidnightRolloverAction.DISCARD_AND_RELOAD
        } else {
            MidnightRolloverAction.DISCARD_ONLY
        }
    }
}

internal class LiveBatchCoordinator(
    clock: Clock = Clock.system(TimeUtils.LONDON_ZONE),
    private val triggerReload: () -> Unit
) {
    private val londonClock: Clock = clock.withZone(TimeUtils.LONDON_ZONE)
    private val rolloverGuard = MidnightRolloverGuard()

    suspend fun execute(
        fetchFastBatch: suspend (LocalDate) -> Result<SolarDashboardData>,
        onApply: suspend (SolarDashboardData, LocalDate) -> Unit,
        onFailure: (Throwable) -> Unit
    ): Boolean {
        // INVARIANT: requestDate genau einmal vor dem Query-Bau bestimmen und bis zum Cache durchreichen, damit Mitternachts-Races sicher erkannt werden.
        val requestDate = LocalDate.now(londonClock)
        val result = fetchFastBatch(requestDate)
        return result.fold(
            onSuccess = { fastData ->
                val responseDate = LocalDate.now(londonClock)
                when (rolloverGuard.evaluate(requestDate, responseDate)) {
                    MidnightRolloverAction.APPLY -> {
                        onApply(fastData, requestDate)
                        true
                    }
                    MidnightRolloverAction.DISCARD_AND_RELOAD -> {
                        // INVARIANT: Der abgebrochene Polling-Job darf hier nicht suspendieren; Rollover-Sequenz läuft als viewModelScope-Geschwisterjob.
                        triggerReload()
                        false
                    }
                    MidnightRolloverAction.DISCARD_ONLY -> false
                }
            },
            onFailure = { error ->
                onFailure(error)
                false
            }
        )
    }
}
