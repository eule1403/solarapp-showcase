package io.github.solarappshowcase.app.presentation.viewmodel

import androidx.compose.runtime.Immutable
import io.github.solarappshowcase.app.domain.model.HistoricalSolarDay
import io.github.solarappshowcase.app.domain.model.SolarDashboardData
import io.github.solarappshowcase.app.domain.model.SolarHistoryData
import java.time.Instant
import java.time.LocalDate
import java.time.ZonedDateTime

@Immutable
data class SolarUiState(
    val isLoadingInitial: Boolean = true,
    val isCheckingHealth: Boolean = false,
    val isOnline: Boolean = true,
    val networkError: String? = null,
    val isRefreshing: Boolean = false,
    val isNightMode: Boolean = false,
    val showDashboardDuringNight: Boolean = false,
    val isStale: Boolean = false,
    val failedRefreshCount: Int = 0,
    val dashboardData: SolarDashboardData = SolarDashboardData(),
    val historyData: SolarHistoryData = SolarHistoryData(),
    val nextSunrise: ZonedDateTime? = null,
    val lastSuccessfulUpdate: Instant? = null,
    val errorMessage: String? = null,
    val hapticFeedbackEnabled: Boolean = true,
    val showExtendedData: Boolean = false,
    val selectedDate: LocalDate? = null,
    val historicalDay: HistoricalSolarDay? = null,
    val isLoadingHistoricalDay: Boolean = false,
    val historicalDayError: String? = null
) {
    val hasCachedDashboardData: Boolean
        get() = dashboardData.power != null ||
            dashboardData.yieldDay != null ||
            dashboardData.curveActual.isNotEmpty()
}

internal fun SolarUiState.withFetchFailure(message: String? = null): SolarUiState {
    val newFailCount = failedRefreshCount + 1
    val errorMsg = when {
        message != null && newFailCount >= 3 ->
            "$message Verbindung instabil – letzter Stand bleibt sichtbar"
        message != null -> message
        newFailCount >= 3 -> "Verbindung instabil – letzter Stand bleibt sichtbar"
        else -> "Aktualisierung fehlgeschlagen – letzter Stand sichtbar"
    }
    return copy(
        failedRefreshCount = newFailCount,
        errorMessage = errorMsg
    )
}
