package dev.javaijafoi.linha.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class WeatherRainTest {
    @Test
    fun zeroPercentNeverRains_evenWithDrizzleCode() {
        assertFalse(isRainLikely(0, 61))
        assertFalse(isRainLikely(0, 80))
        assertFalse(isRainLikely(10, 53))
    }

    @Test
    fun highProbabilityRains() {
        assertTrue(isRainLikely(40, 3))
        assertTrue(isRainLikely(85, 61))
    }

    @Test
    fun belowThresholdDoesNot() {
        assertFalse(isRainLikely(39, 95))
        assertFalse(isRainLikely(45, 61, threshold = 50))
    }

    @Test
    fun withoutProbabilityUsesWeatherCode() {
        assertTrue(isRainLikely(null, 63))
        assertFalse(isRainLikely(null, 2))
    }
}
