package io.github.solarappshowcase.app.domain.usecase

import kotlin.math.ceil

object SavingsCalculator {

    const val DEFAULT_SYSTEM_COST_EUR = 300.0
    private const val DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH = 0.38
    private const val DEFAULT_SELF_CONSUMPTION_PERCENT = 70
    private const val ANNUAL_YIELD_KWH = 720.0 // 800 Wp demo system in London

    data class Savings(
        val savedMoneyEuro: Double,
        val avoidedCo2Kg: Double,
        val daysUntilAmortized: Int
    )

    fun calculate(
        yieldTotal: Double?,
        electricityPriceEurPerKwh: Double = DEFAULT_ELECTRICITY_PRICE_EUR_PER_KWH,
        systemCostEur: Double = DEFAULT_SYSTEM_COST_EUR,
        selfConsumptionPercent: Int = DEFAULT_SELF_CONSUMPTION_PERCENT
    ): Savings {
        val safeYield = yieldTotal?.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val safePrice = electricityPriceEurPerKwh.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val safeSystemCost = systemCostEur.takeIf { it.isFinite() && it >= 0.0 } ?: 0.0
        val selfConsumptionRatio = selfConsumptionPercent.coerceIn(0, 100) / 100.0
        val savedMoney = safeYield * selfConsumptionRatio * safePrice
        val avoidedCo2 = safeYield * 0.330
        val remainingCost = safeSystemCost - savedMoney
        val annualSavings = ANNUAL_YIELD_KWH * selfConsumptionRatio * safePrice
        val daysUntilAmortized = when {
            remainingCost <= 0.0 -> 0
            annualSavings <= 0.0 -> Int.MAX_VALUE
            else -> ceil(remainingCost / annualSavings * 365.0)
                .toLong()
                .coerceIn(0L, Int.MAX_VALUE.toLong())
                .toInt()
        }

        return Savings(
            savedMoneyEuro = savedMoney,
            avoidedCo2Kg = avoidedCo2,
            daysUntilAmortized = daysUntilAmortized
        )
    }
}
