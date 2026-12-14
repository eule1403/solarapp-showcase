package io.github.solarappshowcase.app.ui.screens

internal sealed interface ElectricityPriceValidation {
    data class Valid(val price: Double) : ElectricityPriceValidation
    data class Warning(val price: Double) : ElectricityPriceValidation
    data object Invalid : ElectricityPriceValidation
}

internal fun validateElectricityPrice(input: String): ElectricityPriceValidation {
    val price = input.trim()
        .replace(',', '.')
        .toDoubleOrNull()
        ?.takeIf { it.isFinite() && it > 0.0 }
        ?: return ElectricityPriceValidation.Invalid

    return if (price > 100.0) {
        ElectricityPriceValidation.Warning(price)
    } else {
        ElectricityPriceValidation.Valid(price)
    }
}
