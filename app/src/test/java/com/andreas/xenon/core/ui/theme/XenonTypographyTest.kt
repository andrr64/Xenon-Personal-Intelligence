package com.andreas.xenon.core.ui.theme

import androidx.compose.ui.text.font.FontFamily
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class XenonTypographyTest {

    private val editorialDisplayStyles
        get() = listOf(
            "displayLarge" to XenonTypography.displayLarge,
            "displayMedium" to XenonTypography.displayMedium,
            "headlineLarge" to XenonTypography.headlineLarge,
            "headlineMedium" to XenonTypography.headlineMedium,
            "headlineSmall" to XenonTypography.headlineSmall,
        )

    private val editorialTextStyles
        get() = listOf(
            "titleLarge" to XenonTypography.titleLarge,
            "ChatAssistantTextStyle" to ChatAssistantTextStyle,
            "ChatAssistantNoteStyle" to ChatAssistantNoteStyle,
        )

    private val uiSansStyles
        get() = listOf(
            "displaySmall" to XenonTypography.displaySmall,
            "titleMedium" to XenonTypography.titleMedium,
            "titleSmall" to XenonTypography.titleSmall,
            "bodyLarge" to XenonTypography.bodyLarge,
            "bodyMedium" to XenonTypography.bodyMedium,
            "bodySmall" to XenonTypography.bodySmall,
            "labelLarge" to XenonTypography.labelLarge,
            "labelMedium" to XenonTypography.labelMedium,
            "labelSmall" to XenonTypography.labelSmall,
            "BalanceAmountStyle" to BalanceAmountStyle,
            "AmountHeadlineStyle" to AmountHeadlineStyle,
            "AmountTitleStyle" to AmountTitleStyle,
        )

    private val numericUiStyles
        get() = listOf(
            "displaySmall" to XenonTypography.displaySmall,
            "titleMedium" to XenonTypography.titleMedium,
            "titleSmall" to XenonTypography.titleSmall,
            "labelMedium" to XenonTypography.labelMedium,
            "labelSmall" to XenonTypography.labelSmall,
            "BalanceAmountStyle" to BalanceAmountStyle,
            "AmountHeadlineStyle" to AmountHeadlineStyle,
            "AmountTitleStyle" to AmountTitleStyle,
        )

    @Test
    fun editorialStylesUseNewsreaderAndLiningTabular() {
        editorialDisplayStyles.forEach { (name, style) ->
            assertSame("$name must use EditorialDisplaySerif", EditorialDisplaySerif, style.fontFamily)
            assertEquals("$name must use lnum, tnum", "lnum, tnum", style.fontFeatureSettings)
        }
        editorialTextStyles.forEach { (name, style) ->
            assertSame("$name must use EditorialSerif", EditorialSerif, style.fontFamily)
            assertEquals("$name must use lnum, tnum", "lnum, tnum", style.fontFeatureSettings)
        }
    }

    @Test
    fun uiAndNumericStylesUseInterAndTabularWhereNeeded() {
        uiSansStyles.forEach { (name, style) ->
            assertSame("$name must use UiSans", UiSans, style.fontFamily)
        }
        numericUiStyles.forEach { (name, style) ->
            assertEquals("$name must use tnum", "tnum", style.fontFeatureSettings)
        }
    }

    @Test
    fun allSizesArePositiveIntegersWithLargerLineHeight() {
        val allStyles = editorialDisplayStyles + editorialTextStyles + uiSansStyles + listOf(
            "CodeTextStyle" to CodeTextStyle,
            "CodeDisplayStyle" to CodeDisplayStyle,
        )
        allStyles.forEach { (name, style) ->
            val size = style.fontSize.value
            val lineHeight = style.lineHeight.value
            assertTrue("$name fontSize must be positive", size > 0f)
            assertEquals("$name fontSize must be integer sp", size.toInt().toFloat(), size, 0f)
            assertEquals("$name lineHeight must be integer sp", lineHeight.toInt().toFloat(), lineHeight, 0f)
            assertTrue("$name lineHeight must exceed fontSize", lineHeight > size)
        }
    }

    @Test
    fun scaleProgressesMonotonically() {
        val headingOrder = listOf(
            XenonTypography.displayLarge,
            XenonTypography.displayMedium,
            XenonTypography.displaySmall,
            XenonTypography.headlineLarge,
            XenonTypography.headlineMedium,
            XenonTypography.headlineSmall,
            XenonTypography.titleLarge,
            XenonTypography.titleMedium,
            XenonTypography.titleSmall,
        )
        for (i in 0 until headingOrder.lastIndex) {
            assertTrue(headingOrder[i].fontSize.value > headingOrder[i + 1].fontSize.value)
        }

        assertTrue(XenonTypography.bodyLarge.fontSize.value > XenonTypography.bodyMedium.fontSize.value)
        assertTrue(XenonTypography.bodyMedium.fontSize.value > XenonTypography.bodySmall.fontSize.value)

        assertTrue(XenonTypography.labelLarge.fontSize.value > XenonTypography.labelMedium.fontSize.value)
        assertTrue(XenonTypography.labelMedium.fontSize.value > XenonTypography.labelSmall.fontSize.value)
    }

    @Test
    fun balanceAmountStyleForAlwaysUsesInterTabular() {
        val short = balanceAmountStyleFor(12)
        val exact16 = balanceAmountStyleFor(16)
        val medium = balanceAmountStyleFor(17)
        val exact20 = balanceAmountStyleFor(20)
        val compact = balanceAmountStyleFor(21)

        assertSame(BalanceAmountStyle, short)
        assertSame(BalanceAmountStyle, exact16)
        assertTrue(short.fontSize.value > medium.fontSize.value)
        assertSame(medium, exact20)
        assertTrue(medium.fontSize.value > compact.fontSize.value)

        listOf(short, medium, compact).forEach {
            assertSame(UiSans, it.fontFamily)
            assertEquals("tnum", it.fontFeatureSettings)
        }
    }

    @Test
    fun codeStylesUseMonospace() {
        assertEquals(FontFamily.Monospace, CodeTextStyle.fontFamily)
        assertEquals(FontFamily.Monospace, CodeDisplayStyle.fontFamily)
    }
}
