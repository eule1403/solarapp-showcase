package io.github.solarappshowcase.app.ui.screens

import io.github.solarappshowcase.app.util.TimeUtils
import java.time.Instant

/**
 * Builds the dashboard status label and refresh affordance using pure Kotlin for unit testing.
 */
internal data class TopBarStatus(
    val titleText: String,
    val subtitleText: String?,
    val isConnectionLost: Boolean,
    val showRefreshButton: Boolean,
    val refreshEnabled: Boolean
)

internal fun createTopBarStatus(
    isNightMode: Boolean,
    isOnline: Boolean,
    isRefreshing: Boolean,
    lastSuccessfulUpdate: Instant?,
    cachedLastUpdated: Instant?,
    lastPacTimestamp: Instant?,
    keepRefreshButtonVisible: Boolean = false
): TopBarStatus {
    val timestamp = lastSuccessfulUpdate ?: cachedLastUpdated ?: lastPacTimestamp
    val isConnectionLost = !isNightMode && !isOnline
    val titleText = when {
        isConnectionLost -> "Verbindungsabbruch"
        isNightMode -> "Schlafmodus"
        timestamp != null -> "Live • 30s · ${TimeUtils.formatTimeWithSeconds(timestamp)}"
        else -> "Live • 30s"
    }
    val subtitleText = if (isConnectionLost || isNightMode) {
        timestamp?.let { "Stand ${TimeUtils.formatTime(it)}" }
    } else {
        null
    }

    return TopBarStatus(
        titleText = titleText,
        subtitleText = subtitleText,
        isConnectionLost = isConnectionLost,
        showRefreshButton = isConnectionLost ||
            (isRefreshing && keepRefreshButtonVisible),
        refreshEnabled = !isRefreshing
    )
}
