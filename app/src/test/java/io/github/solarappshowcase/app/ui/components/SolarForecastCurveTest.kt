package io.github.solarappshowcase.app.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.pow

/** Covers pure Forecast segmentation and monotone tangent calculation. */
class SolarForecastCurveTest {
    @Test
    fun invalidTangentsInputsReturnSizedZeroArraysWithoutThrowing() {
        val cases = listOf(
            monotoneTangents(
                xs = doubleArrayOf(0.0, 1.0, 2.0),
                ys = doubleArrayOf(4.0, 5.0)
            ) to 2,
            monotoneTangents(doubleArrayOf(0.0), doubleArrayOf(4.0)) to 1,
            monotoneTangents(doubleArrayOf(), doubleArrayOf()) to 0,
            monotoneTangents(doubleArrayOf(), doubleArrayOf(4.0, 5.0)) to 0,
            monotoneTangents(doubleArrayOf(0.0, Double.NaN), doubleArrayOf(1.0, 2.0)) to 2,
            monotoneTangents(doubleArrayOf(0.0, Double.NEGATIVE_INFINITY), doubleArrayOf(1.0, 2.0)) to 2,
            monotoneTangents(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, Double.NaN)) to 2,
            monotoneTangents(doubleArrayOf(0.0, 1.0), doubleArrayOf(1.0, Double.POSITIVE_INFINITY)) to 2,
            monotoneTangents(doubleArrayOf(1.0, 1.0), doubleArrayOf(1.0, 2.0)) to 2,
            monotoneTangents(doubleArrayOf(1.0, 0.0), doubleArrayOf(1.0, 2.0)) to 2
        )

        cases.forEach { (tangents, expectedSize) ->
            assertEquals(expectedSize, tangents.size)
            assertTrue(tangents.all { it == 0.0 })
        }
    }

    @Test
    fun twoPointTangentsEqualTheSecantAndFlatPairsStayZero() {
        assertTrue(
            monotoneTangents(
                xs = doubleArrayOf(10.0, 20.0),
                ys = doubleArrayOf(5.0, 25.0)
            ).contentEquals(doubleArrayOf(2.0, 2.0))
        )
        assertTrue(
            monotoneTangents(
                xs = doubleArrayOf(10.0, 20.0),
                ys = doubleArrayOf(5.0, 5.0)
            ).contentEquals(doubleArrayOf(0.0, 0.0))
        )
    }

    @Test
    fun plateauTangentsAreExactlyZero() {
        val tangents = monotoneTangents(
            xs = doubleArrayOf(0.0, 1.0, 2.0, 3.0, 5.0),
            ys = doubleArrayOf(1.0, 3.0, 3.0, 2.0, 4.0)
        )

        assertEquals(0.0, tangents[1], 0.0)
        assertEquals(0.0, tangents[2], 0.0)
        assertEquals(0.0, tangents[3], 0.0)
    }

    @Test
    fun cubicSegmentsStayWithinPositiveInputRangeWithUnequalXSpacing() {
        val xs = doubleArrayOf(0.0, 0.5, 2.0, 5.0, 8.0)
        val ys = doubleArrayOf(5.0, 20.0, 20.0, 80.0, 40.0)
        val tangents = monotoneTangents(xs, ys)
        val maximum = ys.maxOrNull()!!

        for (index in 0 until xs.lastIndex) {
            val dx = xs[index + 1] - xs[index]
            val controls = forecastControlPoints(
                x0 = xs[index],
                y0 = ys[index],
                x1 = xs[index + 1],
                y1 = ys[index + 1],
                tangent0 = tangents[index],
                tangent1 = tangents[index + 1]
            )
            assertEquals(dx / 3.0, controls.firstX - xs[index], 1e-12)
            assertEquals(xs[index + 1] - dx / 3.0, controls.secondX, 1e-12)
            for (sample in 0..1_000) {
                val t = sample / 1_000.0
                val inverse = 1.0 - t
                val value = inverse.pow(3) * ys[index] +
                    3.0 * inverse.pow(2) * t * controls.firstY +
                    3.0 * inverse * t.pow(2) * controls.secondY +
                    t.pow(3) * ys[index + 1]

                assertTrue("curve dipped below zero: $value", value >= -1e-9)
                assertTrue("curve exceeded input maximum: $value", value <= maximum + 1e-9)
            }
        }
    }

    @Test
    fun controlPointsUseTimestampDataCoordinatesAndEndpointTangents() {
        val controls = forecastControlPoints(
            x0 = 10.0,
            y0 = 4.0,
            x1 = 40.0,
            y1 = 16.0,
            tangent0 = 0.5,
            tangent1 = -0.25
        )

        assertEquals(20.0, controls.firstX, 0.0)
        assertEquals(9.0, controls.firstY, 0.0)
        assertEquals(30.0, controls.secondX, 0.0)
        assertEquals(18.5, controls.secondY, 0.0)
    }

    @Test
    fun invalidPointsAndLongGapsBreakForecastSegments() {
        val halfHour = 30L * 60L * 1000L
        val points = listOf(
            ForecastCurvePoint(0L, 10.0),
            ForecastCurvePoint(halfHour, 20.0),
            ForecastCurvePoint(2L * halfHour, Double.NaN),
            ForecastCurvePoint(3L * halfHour, 30.0),
            ForecastCurvePoint(4L * halfHour, Double.POSITIVE_INFINITY),
            ForecastCurvePoint(5L * halfHour, 40.0),
            ForecastCurvePoint(8L * halfHour, 50.0),
            ForecastCurvePoint(9L * halfHour, 60.0)
        )

        val segments = segmentForecastPoints(points)

        assertEquals(
            listOf(
                listOf(0L, halfHour),
                listOf(3L * halfHour),
                listOf(5L * halfHour),
                listOf(8L * halfHour, 9L * halfHour)
            ),
            segments.map { segment -> segment.points.map { it.timestampMillis } }
        )
        assertTrue(segments.all { it.points.size == it.tangents.size })
    }

    @Test
    fun stableTimestampSortAndDedupKeepLastValueWithoutSingletonSegments() {
        val halfHour = 30L * 60L * 1000L
        val segments = segmentForecastPoints(
            listOf(
                ForecastCurvePoint(halfHour, 20.0),
                ForecastCurvePoint(0L, 10.0),
                ForecastCurvePoint(halfHour, 25.0),
                ForecastCurvePoint(2L * halfHour, 30.0)
            )
        )

        assertEquals(1, segments.size)
        assertEquals(3, segments.single().points.size)
        assertEquals(25.0, segments.single().points[1].y, 0.0)
        assertTrue(segments.all { it.points.size >= 2 })
    }
}
