package io.github.solarappshowcase.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Test

/** Verifies the width threshold used for 24-hour chart axis labels. */
class ChartXAxisTickStepTest {
    @Test
    fun tickStepUsesMeasuredChartWidth() {
        assertEquals(4, xAxisTickStepHours(559.9f))
        assertEquals(2, xAxisTickStepHours(560f))
        assertEquals(2, xAxisTickStepHours(560.1f))
    }
}
