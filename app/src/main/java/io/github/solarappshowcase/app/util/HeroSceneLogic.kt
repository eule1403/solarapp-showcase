package io.github.solarappshowcase.app.util

import io.github.solarappshowcase.app.data.local.DemoSolarRepository
import java.util.Locale

object HeroSceneLogic {
    fun safePower(power: Double?): Double =
        power?.takeIf { it.isFinite() && it > 0.0 } ?: 0.0

    fun formatPower(power: Double?): String =
        String.format(Locale.GERMANY, "%.1f W", safePower(power))

    /** Normalises power to [0, 1] using the 800 Wp demo peak. */
    fun normalizedAnimationPower(power: Double?): Float =
        (safePower(power).coerceIn(0.0, DemoSolarRepository.PEAK_POWER_WP) /
            DemoSolarRepository.PEAK_POWER_WP).toFloat()
}
