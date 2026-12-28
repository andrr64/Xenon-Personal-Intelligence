package com.andreas.xenon.core.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.abs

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

    private val darkTones
        get() = listOf(
            "Lavender" to (DarkScheme.primaryContainer to DarkScheme.onPrimaryContainer),
            "Mint" to (DarkScheme.secondaryContainer to DarkScheme.onSecondaryContainer),
            "Sky" to (DarkScheme.tertiaryContainer to DarkScheme.onTertiaryContainer),
            "Rose" to (DarkScheme.errorContainer to DarkScheme.onErrorContainer),
            "Peach" to (DarkPastelTones.peachContainer to DarkPastelTones.onPeachContainer),
            "Butter" to (DarkPastelTones.butterContainer to DarkPastelTones.onButterContainer),
        )

    private fun contrastRatio(a: Color, b: Color): Float {
        val la = a.luminance()
        val lb = b.luminance()
        return (maxOf(la, lb) + 0.05f) / (minOf(la, lb) + 0.05f)
    }

    private fun assertContrast(label: String, foreground: Color, background: Color, minRatio: Float = 4.5f) {
        val ratio = contrastRatio(foreground, background)
        assertTrue("$label contrast $ratio must be >= $minRatio", ratio >= minRatio)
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
            assertContrast("$name container", onContainer, container)
            assertContrast("$name card", onContainer, card)
        }
    }

    @Test
    fun coreLightPaletteMeetsWcagContrast() {
        assertContrast("Light onBackground/background", LightScheme.onBackground, LightScheme.background)
        assertContrast("Light onSurface/cardSurface", LightScheme.onSurface, LightScheme.surfaceContainerLowest)
        assertContrast("Light onSurfaceVariant/cardSurface", LightScheme.onSurfaceVariant, LightScheme.surfaceContainerLowest)
        assertContrast("Light onSurfaceVariant/surfaceContainerLow", LightScheme.onSurfaceVariant, LightScheme.surfaceContainerLow)
        assertContrast("Light onSurfaceVariant/surfaceContainer", LightScheme.onSurfaceVariant, LightScheme.surfaceContainer)
        assertContrast("Light onPrimary/primary", LightScheme.onPrimary, LightScheme.primary)
        assertContrast("Light primary/background", LightScheme.primary, LightScheme.background)
        assertContrast("Light primary/cardSurface", LightScheme.primary, LightScheme.surfaceContainerLowest)
        assertContrast("Light onLedgerHead/ledgerHead", LightScheme.onLedgerHead, LightScheme.ledgerHead)
        assertContrast("Light onNavIndicator/navIndicator", LightScheme.onNavIndicatorColor, LightScheme.navIndicatorColor)
    }

    @Test
    fun coreDarkPaletteAndTonesMeetWcagContrast() {
        assertContrast("Dark onBackground/background", DarkScheme.onBackground, DarkScheme.background)
        assertContrast("Dark onSurface/cardSurface", DarkScheme.onSurface, DarkScheme.surfaceContainerLow)
        assertContrast("Dark onSurfaceVariant/cardSurface", DarkScheme.onSurfaceVariant, DarkScheme.surfaceContainerLow)
        assertContrast("Dark onSurfaceVariant/surfaceContainerLow", DarkScheme.onSurfaceVariant, DarkScheme.surfaceContainerLow)
        assertContrast("Dark onSurfaceVariant/surfaceContainer", DarkScheme.onSurfaceVariant, DarkScheme.surfaceContainer)
        assertContrast("Dark onPrimary/primary", DarkScheme.onPrimary, DarkScheme.primary)
        assertContrast("Dark primary/background", DarkScheme.primary, DarkScheme.background)
        assertContrast("Dark primary/cardSurface", DarkScheme.primary, DarkScheme.surfaceContainerLow)
        assertContrast("Dark onLedgerHead/ledgerHead", DarkScheme.onLedgerHead, DarkScheme.ledgerHead)
        assertContrast("Dark onNavIndicator/navIndicator", DarkScheme.onNavIndicatorColor, DarkScheme.navIndicatorColor)

        val cardSurface = DarkScheme.surfaceContainerLow
        darkTones.forEach { (name, pair) ->
            val (container, onContainer) = pair
            val card = lerp(cardSurface, container, 0.58f)
            assertContrast("Dark $name container", onContainer, container)
            assertContrast("Dark $name card", onContainer, card)
        }
    }

    @Test
    fun borderlessCardsStayVisiblySeparatedFromBackground() {
        val lightGap = abs(LightScheme.cardSurface.luminance() - LightScheme.background.luminance())
        val darkGap = abs(DarkScheme.cardSurface.luminance() - DarkScheme.background.luminance())
        assertTrue("Light card/background luminance gap $lightGap must be > 0.05", lightGap > 0.05f)
        assertTrue("Dark card/background luminance gap $darkGap must be > 0.004", darkGap > 0.004f)
    }
}
