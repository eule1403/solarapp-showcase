package io.github.solarappshowcase.app.ui.components

import androidx.compose.ui.geometry.Offset
import io.github.solarappshowcase.app.domain.model.DataPoint
import io.github.solarappshowcase.app.util.TimeUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalTime

class ExtendedDataChartTest {

    @Test
    fun voltageRangeScalesTightlyToActualPointsWithHalfVoltPadding() {
        val range = calculateDynamicYAxisRange(
            values = listOf(231.0, 233.0),
            padding = 0.5,
            minimumSpan = 1.0,
            fallbackCenter = 230.0
        )

        assertEquals(230.5, range.minValue, 0.0001)
        assertEquals(233.5, range.maxValue, 0.0001)
    }

    @Test
    fun constantVoltageUsesMinimumSpanAroundValue() {
        val range = calculateDynamicYAxisRange(
            values = listOf(233.2),
            padding = 0.5,
            minimumSpan = 1.0,
            fallbackCenter = 230.0
        )

        assertEquals(232.7, range.minValue, 0.0001)
        assertEquals(233.7, range.maxValue, 0.0001)
    }

    @Test
    fun frequencyRangeScalesTightlyToActualPointsWithTwoHundredthsPadding() {
        val range = calculateDynamicYAxisRange(
            values = listOf(49.97, 50.03),
            padding = 0.02,
            minimumSpan = 0.04,
            fallbackCenter = 50.0
        )

        assertEquals(49.95, range.minValue, 0.0001)
        assertEquals(50.05, range.maxValue, 0.0001)
    }

    @Test
    fun constantFrequencyUsesMinimumSpanAroundValue() {
        val range = calculateDynamicYAxisRange(
            values = listOf(50.00),
            padding = 0.02,
            minimumSpan = 0.04,
            fallbackCenter = 50.0
        )

        assertEquals(49.98, range.minValue, 0.0001)
        assertEquals(50.02, range.maxValue, 0.0001)
    }

    @Test
    fun filterFourHourWindowKeepsOnlyLastFourHoursSorted() {
        val now = 1_763_985_600_000L
        val fourHoursAgo = now - 4 * 60 * 60 * 1000L
        val tooOld = fourHoursAgo - 60_000L
        val validEarly = fourHoursAgo + 300_000L
        val validLate = now - 300_000L

        val result = filterFourHourWindow(
            points = listOf(
                DataPoint(validLate, 232.0),
                DataPoint(tooOld, 230.0),
                DataPoint(validEarly, 229.5),
                DataPoint(validLate, 300.0)
            ),
            nowMillis = now,
            minValue = 180.0,
            maxValue = 270.0
        )

        assertEquals(2, result.size)
        assertEquals(validEarly, result[0].timestamp)
        assertEquals(229.5, result[0].value, 0.001)
        assertEquals(validLate, result[1].timestamp)
        assertEquals(232.0, result[1].value, 0.001)
    }

    @Test
    fun calculateFourHourScrubbingInfoFindsNearestPointWithinTolerance() {
        val now = LocalDate.of(2026, 6, 15)
            .atTime(LocalTime.of(14, 0))
            .atZone(TimeUtils.LONDON_ZONE)
            .toInstant()
            .toEpochMilli()
        val twoHoursAgo = now - 2 * 60 * 60 * 1000L
        val range = YAxisRange(minValue = 228.0, maxValue = 232.0)

        val info = calculateFourHourScrubbingInfo(
            x = 500f,
            width = 1000f,
            chartHeight = 100f,
            nowMillis = now,
            yAxisRange = range,
            points = listOf(
                DataPoint(twoHoursAgo - 5 * 60 * 1000L, 230.0),
                DataPoint(twoHoursAgo + 45 * 60 * 1000L, 231.0)
            )
        )

        assertEquals("12:00", info.timeFormatted)
        assertEquals(230.0, info.value!!, 0.001)
        assertEquals(500f, info.xPos, 0.01f)
        assertNotNull(info.yPos)
        assertEquals(50f, info.yPos!!, 0.01f)
    }

    @Test
    fun calculateFourHourScrubbingInfoReturnsNullValueOutsideTolerance() {
        val now = LocalDate.of(2026, 6, 15)
            .atTime(LocalTime.of(14, 0))
            .atZone(TimeUtils.LONDON_ZONE)
            .toInstant()
            .toEpochMilli()
        val threeHoursAgo = now - 3 * 60 * 60 * 1000L
        val range = YAxisRange(minValue = 49.98, maxValue = 50.02)

        val info = calculateFourHourScrubbingInfo(
            x = 500f,
            width = 1000f,
            chartHeight = 100f,
            nowMillis = now,
            yAxisRange = range,
            points = listOf(DataPoint(threeHoursAgo, 50.0))
        )

        assertEquals("12:00", info.timeFormatted)
        assertTrue(info.xPos > 0f)
        assertNull(info.value)
        assertNull(info.yPos)
    }

    @Test
    fun formatMetricScrubbingDetailFormatsIdleAndScrubbingStates() {
        assertEquals(
            "Tippen oder wischen für Details",
            formatMetricScrubbingDetail(info = null, unit = "V", decimals = 1)
        )
        assertEquals(
            "14:25 Uhr • 231,4 V",
            formatMetricScrubbingDetail(
                info = MetricScrubbingInfo(timeFormatted = "14:25", value = 231.4, xPos = 10f, yPos = 20f),
                unit = "V",
                decimals = 1
            )
        )
        assertEquals(
            "14:25 Uhr • 50,02 Hz",
            formatMetricScrubbingDetail(
                info = MetricScrubbingInfo(timeFormatted = "14:25", value = 50.02, xPos = 10f, yPos = 20f),
                unit = "Hz",
                decimals = 2
            )
        )
    }

    @Test
    fun buildStepBeforeVerticesInsertsVerticalJumpBeforeHorizontalSegment() {
        val vertices = buildStepBeforeVertices(
            listOf(
                Offset(0f, 100f),
                Offset(50f, 60f),
                Offset(100f, 80f)
            )
        )

        assertEquals(
            listOf(
                Offset(0f, 100f),
                Offset(0f, 60f),
                Offset(50f, 60f),
                Offset(50f, 80f),
                Offset(100f, 80f)
            ),
            vertices
        )
    }
}
