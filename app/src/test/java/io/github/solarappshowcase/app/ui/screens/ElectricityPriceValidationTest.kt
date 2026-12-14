package io.github.solarappshowcase.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class ElectricityPriceValidationTest {
    @Test
    fun acceptsPositivePricesWithPointOrGermanComma() {
        assertEquals(ElectricityPriceValidation.Valid(0.38), validateElectricityPrice(" 0.38 "))
        assertEquals(ElectricityPriceValidation.Valid(0.38), validateElectricityPrice("0,38"))
        assertEquals(ElectricityPriceValidation.Valid(100.0), validateElectricityPrice("100"))
    }

    @Test
    fun rejectsEmptyNonNumericZeroAndNegativePrices() {
        assertEquals(ElectricityPriceValidation.Invalid, validateElectricityPrice(" "))
        assertEquals(ElectricityPriceValidation.Invalid, validateElectricityPrice("ungültig"))
        assertEquals(ElectricityPriceValidation.Invalid, validateElectricityPrice("0"))
        assertEquals(ElectricityPriceValidation.Invalid, validateElectricityPrice("-0,1"))
    }

    @Test
    fun warnsForPricesAboveOneHundredButKeepsThemValidForSaving() {
        assertEquals(
            ElectricityPriceValidation.Warning(100.01),
            validateElectricityPrice("100,01")
        )
    }
}
