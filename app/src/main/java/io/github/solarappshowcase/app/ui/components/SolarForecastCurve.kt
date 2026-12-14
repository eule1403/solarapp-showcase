package io.github.solarappshowcase.app.ui.components

import kotlin.math.abs
import kotlin.math.sign

/**
 * Pure Kotlin segmentation and monotone interpolation for Forecast chart data, independent of Compose drawing.
 */
internal data class ForecastCurvePoint(
    val timestampMillis: Long,
    val y: Double
)

internal data class ForecastCurveSegment(
    val points: List<ForecastCurvePoint>,
    val tangents: DoubleArray
)

internal data class ForecastCurveControlPoints(
    val firstX: Double,
    val firstY: Double,
    val secondX: Double,
    val secondY: Double
)

// INVARIANT: Forecast samples farther apart than this are separate curves, never an interpolated bridge.
internal const val FORECAST_MAX_GAP_MILLIS = 45L * 60L * 1000L

internal fun segmentForecastPoints(points: List<ForecastCurvePoint>): List<ForecastCurveSegment> {
    val segments = mutableListOf<ForecastCurveSegment>()
    val current = mutableListOf<ForecastCurvePoint>()

    fun finishSegment() {
        if (current.isEmpty()) return

        val segmentPoints = current.toList()
        val xs = DoubleArray(segmentPoints.size) { segmentPoints[it].timestampMillis.toDouble() }
        val ys = DoubleArray(segmentPoints.size) { segmentPoints[it].y }
        segments += ForecastCurveSegment(
            points = segmentPoints,
            tangents = monotoneTangents(xs, ys)
        )
        current.clear()
    }

    // INVARIANT: Stable timestamp sorting followed by associateBy makes the final duplicate sample win.
    val sortedUniquePoints = points
        .sortedBy { it.timestampMillis }
        .associateBy { it.timestampMillis }
        .values
        .toList()

    // INVARIANT: Invalid samples and gaps split the source sequence before tangents are calculated.
    for (point in sortedUniquePoints) {
        if (!point.y.isFinite()) {
            finishSegment()
            continue
        }

        val nonNegativePoint = point.copy(y = point.y.coerceAtLeast(0.0))
        val previous = current.lastOrNull()
        if (
            previous != null &&
            point.timestampMillis - previous.timestampMillis > FORECAST_MAX_GAP_MILLIS
        ) {
            finishSegment()
        }
        current += nonNegativePoint
    }
    finishSegment()

    return segments
}

/**
 * Computes Fritsch-Carlson tangents for strictly increasing x coordinates and finite y values.
 */
internal fun monotoneTangents(xs: DoubleArray, ys: DoubleArray): DoubleArray {
    val size = minOf(xs.size, ys.size)
    // INVARIANT: Render-time invalid input returns a correctly sized zero fallback instead of throwing.
    if (xs.size != ys.size || size < 2) return DoubleArray(size)
    if (xs.any { !it.isFinite() } || ys.any { !it.isFinite() }) return DoubleArray(size)

    val widths = DoubleArray(size - 1)
    val slopes = DoubleArray(size - 1)
    for (index in widths.indices) {
        val dx = xs[index + 1] - xs[index]
        if (!dx.isFinite() || dx <= 0.0) return DoubleArray(size)
        val dy = ys[index + 1] - ys[index]
        val slope = dy / dx
        if (!dy.isFinite() || !slope.isFinite()) return DoubleArray(size)
        widths[index] = dx
        slopes[index] = slope
    }

    if (size == 2) {
        val slope = slopes[0]
        return if (slope == 0.0) doubleArrayOf(0.0, 0.0) else doubleArrayOf(slope, slope)
    }

    val tangents = DoubleArray(size)
    tangents[0] = endpointTangent(widths[0], widths[1], slopes[0], slopes[1])
    for (index in 1 until size - 1) {
        val previousSlope = slopes[index - 1]
        val nextSlope = slopes[index]
        tangents[index] = if (
            previousSlope == 0.0 ||
            nextSlope == 0.0 ||
            previousSlope.sign != nextSlope.sign
        ) {
            0.0
        } else {
            val previousWidth = widths[index - 1]
            val nextWidth = widths[index]
            val firstWeight = 2.0 * nextWidth + previousWidth
            val secondWeight = nextWidth + 2.0 * previousWidth
            (firstWeight + secondWeight) /
                (firstWeight / previousSlope + secondWeight / nextSlope)
        }
    }
    tangents[tangents.lastIndex] = endpointTangent(
        firstWidth = widths[widths.lastIndex],
        adjacentWidth = widths[widths.lastIndex - 1],
        firstSlope = slopes[slopes.lastIndex],
        adjacentSlope = slopes[slopes.lastIndex - 1]
    )

    if (tangents.any { !it.isFinite() }) return DoubleArray(size)
    return DoubleArray(size) { if (tangents[it] == 0.0) 0.0 else tangents[it] }
}

internal fun forecastControlPoints(
    x0: Double,
    y0: Double,
    x1: Double,
    y1: Double,
    tangent0: Double,
    tangent1: Double
): ForecastCurveControlPoints {
    // INVARIANT: Tangents stay in timestamp/value space until each complete control point is mapped to pixels.
    val dx = x1 - x0
    return ForecastCurveControlPoints(
        firstX = x0 + dx / 3.0,
        firstY = y0 + tangent0 * dx / 3.0,
        secondX = x1 - dx / 3.0,
        secondY = y1 - tangent1 * dx / 3.0
    )
}

private fun endpointTangent(
    firstWidth: Double,
    adjacentWidth: Double,
    firstSlope: Double,
    adjacentSlope: Double
): Double {
    var tangent = (
        (2.0 * firstWidth + adjacentWidth) * firstSlope -
            firstWidth * adjacentSlope
        ) / (firstWidth + adjacentWidth)

    if (tangent == 0.0 || firstSlope == 0.0 || tangent.sign != firstSlope.sign) {
        return 0.0
    }
    if (
        firstSlope.sign != adjacentSlope.sign &&
        abs(tangent) > abs(3.0 * firstSlope)
    ) {
        tangent = 3.0 * firstSlope
    }
    return tangent
}
