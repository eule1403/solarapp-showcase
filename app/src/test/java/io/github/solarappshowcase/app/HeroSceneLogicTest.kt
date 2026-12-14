package io.github.solarappshowcase.app

import io.github.solarappshowcase.app.util.HeroSceneLogic
import org.junit.Assert.assertEquals
import org.junit.Test

class HeroSceneLogicTest {
    @Test
    fun formatsSafePowerWithGermanDecimalAndKeepsValuesAboveScale() {
        assertEquals("0,0 W", HeroSceneLogic.formatPower(null))
        assertEquals("0,0 W", HeroSceneLogic.formatPower(Double.NaN))
        assertEquals("0,0 W", HeroSceneLogic.formatPower(Double.POSITIVE_INFINITY))
        assertEquals("0,0 W", HeroSceneLogic.formatPower(-1.5))
        assertEquals("245,5 W", HeroSceneLogic.formatPower(245.5))
        assertEquals("312,4 W", HeroSceneLogic.formatPower(312.4))
    }

    @Test
    fun normalizesAnimationPowerToTheUiScale() {
        assertEquals(0f, HeroSceneLogic.normalizedAnimationPower(0.0), 0f)
        assertEquals(0f, HeroSceneLogic.normalizedAnimationPower(null), 0f)
        assertEquals(39f / 800f, HeroSceneLogic.normalizedAnimationPower(39.0), 0f)
        assertEquals(40f / 800f, HeroSceneLogic.normalizedAnimationPower(40.0), 0f)
        assertEquals(220f / 800f, HeroSceneLogic.normalizedAnimationPower(220.0), 0f)
        assertEquals(0.5f, HeroSceneLogic.normalizedAnimationPower(400.0), 0f)
        assertEquals(1f, HeroSceneLogic.normalizedAnimationPower(850.0), 0f)
    }
}
