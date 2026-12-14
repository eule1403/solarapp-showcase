package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.model.StatusSeverity
import io.github.solarappshowcase.app.domain.model.StatusCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class StatusCatalogTest {

    @Test
    fun looksUpInfoWarningAndCriticalAlarms() {
        assertEquals(StatusSeverity.INFO_GRAY, StatusCatalog.lookup("S00").severity)
        assertEquals("Kein aktiver Status", StatusCatalog.lookup("S00").title)
        assertEquals(StatusSeverity.WARNING_YELLOW, StatusCatalog.lookup("W01").severity)
        assertEquals("Netzspannungsabweichung", StatusCatalog.lookup("W01").title)
        assertEquals(StatusSeverity.CRITICAL_RED, StatusCatalog.lookup("E01").severity)
        assertEquals(StatusSeverity.CRITICAL_RED, StatusCatalog.lookup("E02").severity)
    }

    @Test
    fun unknownCodeUsesWarningFallback() {
        val alarm = StatusCatalog.lookup("X99")

        assertEquals("X99", alarm.code)
        assertEquals("Unbekannter Status X99", alarm.title)
        assertEquals(StatusSeverity.WARNING_YELLOW, alarm.severity)
        assertTrue(alarm.description.contains("Nicht dokumentierter Statuscode"))
    }
}
