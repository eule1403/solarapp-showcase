package io.github.solarappshowcase.app.ui.components

import androidx.compose.ui.graphics.Color
import org.junit.Assert.assertEquals
import org.junit.Test

class HeroScenePaletteTest {
    @Test
    fun lightPaletteUsesDarkContrastColorsOnLightScene() {
        val palette = HeroScenePalette.light()

        assertEquals(Color(0xFFF4F6F9), palette.cardContainer)
        assertEquals(Color(0xFF0F172A), palette.wattText)
        assertEquals(Color(0xFF475569), palette.solarText)
        assertEquals(Color(0xFF334155), palette.cableOuter)
        assertEquals(Color(0xFF0F172A), palette.cableInner)
        assertEquals(Color(0xFF065F46).copy(alpha = 0.45f), palette.energyParticleRing)
    }

    @Test
    fun darkPalettePreservesDarkSceneAndLightCalloutContrast() {
        val palette = HeroScenePalette.dark()

        assertEquals(Color(0xFF151618), palette.cardContainer)
        assertEquals(Color(0xFFFFE8B2).copy(alpha = 0.95f), palette.windowStart)
        assertEquals(Color.White, palette.wattText)
        assertEquals(Color(0xFF525B6B), palette.cableOuter)
        assertEquals(Color(0xFF15171C), palette.cableInner)
    }
}
