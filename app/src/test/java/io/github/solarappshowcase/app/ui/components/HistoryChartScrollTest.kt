package io.github.solarappshowcase.app.ui.components

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HistoryChartScrollTest {
    @Test
    fun initialScrollRunsOnlyOnceAfterItemsBecomeAvailable() {
        assertFalse(shouldScrollToInitialEnd(hasItems = false, hasInitialScrolled = false))
        assertTrue(shouldScrollToInitialEnd(hasItems = true, hasInitialScrolled = false))
        assertFalse(shouldScrollToInitialEnd(hasItems = true, hasInitialScrolled = true))
    }
}
