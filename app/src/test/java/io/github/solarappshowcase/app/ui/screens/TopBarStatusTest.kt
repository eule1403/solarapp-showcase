package io.github.solarappshowcase.app.ui.screens

import java.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TopBarStatusTest {

    @Test
    fun connectionLossIncludesLastSuccessfulTimestamp() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = false,
            isRefreshing = false,
            lastSuccessfulUpdate = Instant.parse("2026-12-04T13:05:00Z"),
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertEquals("Verbindungsabbruch", status.titleText)
        assertEquals("Stand 13:05", status.subtitleText)
        assertTrue(status.isConnectionLost)
        assertTrue(status.showRefreshButton)
        assertTrue(status.refreshEnabled)
    }

    @Test
    fun connectionLossWithoutTimestampHasNoEmptySuffix() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = false,
            isRefreshing = false,
            lastSuccessfulUpdate = null,
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertEquals("Verbindungsabbruch", status.titleText)
        assertEquals(null, status.subtitleText)
    }

    @Test
    fun liveStatusDoesNotShowConnectionRefreshButton() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = true,
            isRefreshing = false,
            lastSuccessfulUpdate = null,
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertEquals("Live • 30s", status.titleText)
        assertEquals(null, status.subtitleText)
        assertFalse(status.isConnectionLost)
        assertFalse(status.showRefreshButton)
    }

    @Test
    fun liveTimestampStaysInTitleWithoutSubtitle() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = true,
            isRefreshing = false,
            lastSuccessfulUpdate = Instant.parse("2026-12-04T13:04:12Z"),
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertEquals("Live • 30s · 13:04:12", status.titleText)
        assertEquals(null, status.subtitleText)
    }

    @Test
    fun nightModeShowsStandAsSubtitle() {
        val status = createTopBarStatus(
            isNightMode = true,
            isOnline = true,
            isRefreshing = false,
            lastSuccessfulUpdate = Instant.parse("2026-12-04T13:05:00Z"),
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertEquals("Schlafmodus", status.titleText)
        assertEquals("Stand 13:05", status.subtitleText)
    }

    @Test
    fun refreshingDisablesTheConnectionRefreshButton() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = false,
            isRefreshing = true,
            lastSuccessfulUpdate = null,
            cachedLastUpdated = null,
            lastPacTimestamp = null
        )

        assertFalse(status.refreshEnabled)
    }

    @Test
    fun onlineRefreshDoesNotShowConnectionButtonByDefault() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = true,
            isRefreshing = true,
            lastSuccessfulUpdate = null,
            cachedLastUpdated = null,
            lastPacTimestamp = null,
            keepRefreshButtonVisible = false
        )

        assertFalse(status.showRefreshButton)
        assertFalse(status.refreshEnabled)
    }

    @Test
    fun disconnectTriggeredRefreshKeepsButtonVisibleUntilRefreshFinishes() {
        val status = createTopBarStatus(
            isNightMode = false,
            isOnline = true,
            isRefreshing = true,
            lastSuccessfulUpdate = null,
            cachedLastUpdated = null,
            lastPacTimestamp = null,
            keepRefreshButtonVisible = true
        )

        assertTrue(status.showRefreshButton)
        assertFalse(status.refreshEnabled)
    }
}
