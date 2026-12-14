package io.github.solarappshowcase.app.domain.usecase

import io.github.solarappshowcase.app.util.FormatUtils
import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToInt

object BestValueCalculator {
    private val londonZone = ZoneId.of("Europe/London")
    private val dayFormatter = DateTimeFormatter.ofPattern("dd.MM.", Locale.UK).withZone(londonZone)
    private val monthFormatter = DateTimeFormatter.ofPattern("MM.yyyy", Locale.UK).withZone(londonZone)
    private val twoDecimalFormat = DecimalFormat(
        "#,##0.00",
        DecimalFormatSymbols.getInstance(Locale.GERMANY)
    )

    fun bestDayIndex(values: List<Double?>): Int? = bestPositiveFiniteIndex(values)

    fun bestMonthIndex(values: List<Double?>): Int? = bestPositiveFiniteIndex(values)

    fun formatBestDay(valueWh: Double, timestampMillis: Long): String {
        val formattedValue = if (valueWh < 1000.0) {
            "${valueWh.roundToInt()} Wh"
        } else {
            "${twoDecimalFormat.format(valueWh / 1000.0)} kWh"
        }
        val date = dayFormatter.format(Instant.ofEpochMilli(timestampMillis))
        return "Bester Tag: $formattedValue ($date)"
    }

    fun formatBestMonth(value: Double, timestampMillis: Long): String {
        val formattedValue = FormatUtils.formatYieldTotal(value)
        val month = monthFormatter.format(Instant.ofEpochMilli(timestampMillis))
        return "Bester Monat: $formattedValue ($month)"
    }

    private fun bestPositiveFiniteIndex(values: List<Double?>): Int? {
        var bestIndex: Int? = null
        var bestValue = 0.0
        values.forEachIndexed { index, value ->
            if (value != null && value.isFinite() && value > bestValue) {
                bestValue = value
                bestIndex = index
            }
        }
        return bestIndex
    }
}
