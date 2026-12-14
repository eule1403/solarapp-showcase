package io.github.solarappshowcase.app.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object FormatUtils {

    private val germanSymbols = DecimalFormatSymbols(Locale.GERMANY)

    private val intFormat = DecimalFormat("#,##0", germanSymbols)
    private val oneDecimalFormat = DecimalFormat("#,##0.0", germanSymbols)
    private val twoDecimalsFormat = DecimalFormat("#,##0.00", germanSymbols)

    fun formatPower(power: Double?): String {
        if (power == null) return "-- W"
        return "${intFormat.format(power)} W"
    }

    fun formatPowerOneDecimal(power: Double?): String {
        if (power == null || !power.isFinite()) return "–"
        return "${oneDecimalFormat.format(power)} W"
    }

    fun formatEuro(amount: Double): String {
        val safeAmount = if (amount.isFinite()) amount else 0.0
        return "${twoDecimalsFormat.format(safeAmount)} €"
    }

    fun formatCo2KgOneDecimal(kg: Double): String {
        val safeKg = if (kg.isFinite()) kg else 0.0
        return "${oneDecimalFormat.format(safeKg)} kg CO₂"
    }

    fun formatCo2KgTwoDecimals(kg: Double): String {
        val safeKg = if (kg.isFinite()) kg else 0.0
        return "${twoDecimalsFormat.format(safeKg)} kg CO₂"
    }

    fun formatYieldDay(yieldWh: Double?): String {
        if (yieldWh == null) return "-- Wh"
        return if (yieldWh >= 1000.0) {
            "${twoDecimalsFormat.format(yieldWh / 1000.0)} kWh"
        } else {
            "${intFormat.format(yieldWh)} Wh"
        }
    }

    fun formatYieldTotal(yieldKwh: Double?): String {
        if (yieldKwh == null) return "-- kWh"
        val actualKwh = if (yieldKwh > 50000.0) yieldKwh / 1000.0 else yieldKwh
        return "${twoDecimalsFormat.format(actualKwh)} kWh"
    }

    fun formatTemperature(temp: Double?): String {
        if (temp == null) return "-- °C"
        return "${oneDecimalFormat.format(temp)} °C"
    }

    fun formatEfficiency(efficiency: Double?): String {
        if (efficiency == null) return "-- %"
        return "${oneDecimalFormat.format(efficiency)} %"
    }

    fun formatPercentOneDecimal(percent: Double?): String {
        if (percent == null || !percent.isFinite()) return "–"
        return "${oneDecimalFormat.format(percent)} %"
    }

    fun formatOneDecimal(value: Double): String =
        oneDecimalFormat.format(if (value.isFinite()) value else 0.0)

    fun formatKwhTwoDecimals(kwh: Double): String =
        "${twoDecimalsFormat.format(if (kwh.isFinite()) kwh else 0.0)} kWh"

    fun formatYieldKwhOrWh(kwh: Double?): String {
        if (kwh == null || !kwh.isFinite() || kwh < 0.0) return "–"
        return if (kwh >= 1.0) formatKwhTwoDecimals(kwh) else "${intFormat.format(kwh * 1000.0)} Wh"
    }

    fun formatMonthlyBarValue(wh: Double): String =
        if (wh >= 1000.0) twoDecimalsFormat.format(wh / 1000.0) else intFormat.format(wh)

    fun formatYearlyBarValue(kwh: Double): String = twoDecimalsFormat.format(kwh)
}
