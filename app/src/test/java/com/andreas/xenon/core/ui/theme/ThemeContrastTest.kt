package com.andreas.xenon.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemeContrastTest {

    private val lightPastels
        get() = listOf(
            "Lavender" to (LightScheme.primaryContainer to LightScheme.onPrimaryContainer),
            "Mint" to (LightScheme.secondaryContainer to LightScheme.onSecondaryContainer),
            "Sky" to (LightScheme.tertiaryContainer to LightScheme.onTertiaryContainer),
            "Rose" to (LightScheme.errorContainer to LightScheme.onErrorContainer),
            "Peach" to (LightPastelTones.peachContainer to LightPastelTones.onPeachContainer),
            "Butter" to (LightPastelTones.butterContainer to LightPastelTones.onButterContainer),
        )

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    @Test
    fun allSixLightPastelsAreDistinctAndClearlyTinted() {
        val containers = lightPastels.map { it.second.first }
        assertEquals("All 6 Light Mode pastel containers must be distinct", 6, containers.toSet().size)

        val cardSurface = LightScheme.surfaceContainerLowest
        lightPastels.forEach { (name, pair) ->
            val container = pair.first
            val card = lerp(cardSurface, container, 0.72f)
            assertTrue("$name container luminance ${container.luminance()} must be < 0.85", container.luminance() < 0.85f)
            assertTrue("$name card luminance ${card.luminance()} must be < 0.89", card.luminance() < 0.89f)
        }
    }

    @Test
    fun allLightPastelsMeetWcagContrast() {
        val cardSurface = LightScheme.surfaceContainerLowest
        lightPastels.forEach { (name, pair) ->
            val (container, onContainer) = pair
            val card = lerp(cardSurface, container, 0.72f)
            val containerRatio = contrastRatio(onContainer, container)
            val cardRatio = contrastRatio(onContainer, card)
            assertTrue("$name container contrast $containerRatio must be >= 4.5", containerRatio >= 4.5f)
            assertTrue("$name card contrast $cardRatio must be >= 4.5", cardRatio >= 4.5f)
        }
    }
}
