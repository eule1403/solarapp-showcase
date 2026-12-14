package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.domain.usecase.SavingsCalculator
import io.github.solarappshowcase.app.domain.usecase.MetricPopupCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SavingsCalculatorTest {

    @Test
    fun nullYieldReturnsZeroSavingsAndFullCountdown() {
        assertEquals(
            SavingsCalculator.Savings(
                savedMoneyEuro = 0.0,
                avoidedCo2Kg = 0.0,
                daysUntilAmortized = 572
            ),
            SavingsCalculator.calculate(null)
        )
    }

    @Test
    fun nanYieldReturnsZeroSavingsAndFullCountdown() {
        assertEquals(
            SavingsCalculator.calculate(null),
            SavingsCalculator.calculate(Double.NaN)
        )
    }

    @Test
    fun negativeYieldReturnsZeroSavingsAndFullCountdown() {
        assertEquals(
            SavingsCalculator.calculate(null),
            SavingsCalculator.calculate(-1.0)
        )
    }

    @Test
    fun typicalYieldCalculatesSavingsCo2AndCountdown() {
        assertEquals(
            SavingsCalculator.Savings(
                savedMoneyEuro = 26.6,
                avoidedCo2Kg = 33.0,
                daysUntilAmortized = 522
            ),
            SavingsCalculator.calculate(100.0)
        )
    }

    @Test
    fun amortizedYieldHasZeroDays() {
        val yieldAtAmortization = 300.0 / (0.70 * 0.38)

        assertEquals(0, SavingsCalculator.calculate(yieldAtAmortization).daysUntilAmortized)
    }

    @Test
    fun changedPriceSelfConsumptionAndSystemCostRecalculateSavingsAndPayback() {
        val baseline = SavingsCalculator.calculate(100.0)
        val higherPrice = SavingsCalculator.calculate(
            yieldTotal = 100.0,
            electricityPriceEurPerKwh = 0.76
        )
        val lowerSelfConsumption = SavingsCalculator.calculate(
            yieldTotal = 100.0,
            selfConsumptionPercent = 35
        )
        val higherSystemCost = SavingsCalculator.calculate(
            yieldTotal = 100.0,
            systemCostEur = 600.0
        )

        assertEquals(53.2, higherPrice.savedMoneyEuro, 1e-9)
        assertEquals(13.3, lowerSelfConsumption.savedMoneyEuro, 1e-9)
        assertTrue(higherPrice.daysUntilAmortized < baseline.daysUntilAmortized)
        assertTrue(lowerSelfConsumption.daysUntilAmortized > baseline.daysUntilAmortized)
        assertTrue(higherSystemCost.daysUntilAmortized > baseline.daysUntilAmortized)

        val dailySavings = MetricPopupCalculator.calculateDailySavings(
            yieldDayWh = 1_000.0,
            electricityPriceEurPerKwh = 0.50,
            selfConsumptionPercent = 80
        )
        assertEquals(0.40, dailySavings.savedMoneyEuro, 1e-9)
    }
}
