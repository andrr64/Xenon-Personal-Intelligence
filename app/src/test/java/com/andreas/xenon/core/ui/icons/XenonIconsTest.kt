package com.andreas.xenon.core.ui.icons

import androidx.compose.ui.unit.dp
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test

class XenonIconsTest {

    private val shortcutIcons
        get() = listOf(
            "Xenon.Chat" to XenonIcons.Chat,
            "Xenon.Debt" to XenonIcons.Debt,
            "Xenon.Future" to XenonIcons.Future,
            "Xenon.Transactions" to XenonIcons.Transactions,
            "Xenon.SpendLimit" to XenonIcons.SpendLimit,
            "Xenon.Chart" to XenonIcons.Chart,
            "Xenon.Recurring" to XenonIcons.Recurring,
            "Xenon.Goal" to XenonIcons.Goal,
        )

    private val navIcons
        get() = listOf(
            "XenonNav.Home" to XenonNavIcons.Home,
            "XenonNav.HomeFilled" to XenonNavIcons.HomeFilled,
            "XenonNav.Tools" to XenonNavIcons.Tools,
            "XenonNav.ToolsFilled" to XenonNavIcons.ToolsFilled,
            "XenonNav.Chat" to XenonNavIcons.Chat,
            "XenonNav.ChatFilled" to XenonNavIcons.ChatFilled,
            "XenonNav.Wallet" to XenonNavIcons.Wallet,
            "XenonNav.WalletFilled" to XenonNavIcons.WalletFilled,
            "XenonNav.Appearance" to XenonNavIcons.Appearance,
            "XenonNav.Security" to XenonNavIcons.Security,
            "XenonNav.Categories" to XenonNavIcons.Categories,
            "XenonNav.Assistant" to XenonNavIcons.Assistant,
            "XenonNav.DataBackup" to XenonNavIcons.DataBackup,
            "XenonNav.Settings" to XenonNavIcons.Settings,
            "XenonNav.About" to XenonNavIcons.About,
            "XenonNav.Language" to XenonNavIcons.Language,
        )

    @Test
    fun allIconsUseExact24dpGridAndViewport() {
        (shortcutIcons + navIcons).forEach { (expectedName, icon) ->
            assertEquals("$expectedName name mismatch", expectedName, icon.name)
            assertEquals("$expectedName defaultWidth must be 24.dp", 24.dp, icon.defaultWidth)
            assertEquals("$expectedName defaultHeight must be 24.dp", 24.dp, icon.defaultHeight)
            assertEquals("$expectedName viewportWidth must be 24f", 24f, icon.viewportWidth, 0f)
            assertEquals("$expectedName viewportHeight must be 24f", 24f, icon.viewportHeight, 0f)
        }
    }

    @Test
    fun allIconsHaveDuotoneAndDetailPaths() {
        shortcutIcons.forEach { (name, icon) ->
            assertTrue("$name must have at least 2 vector nodes", icon.root.size >= 2)
        }
        navIcons.forEach { (name, icon) ->
            assertTrue("$name must have at least 1 vector node", icon.root.size >= 1)
        }
    }

    @Test
    fun iconNamesAreUnique() {
        val names = (shortcutIcons + navIcons).map { it.second.name }
        assertEquals(names.size, names.toSet().size)
    }

    @Test
    fun iconInstancesAreCached() {
        assertSame(XenonIcons.Chat, XenonIcons.Chat)
        assertSame(XenonIcons.Debt, XenonIcons.Debt)
        assertSame(XenonIcons.Future, XenonIcons.Future)
        assertSame(XenonIcons.Transactions, XenonIcons.Transactions)
        assertSame(XenonIcons.SpendLimit, XenonIcons.SpendLimit)
        assertSame(XenonIcons.Chart, XenonIcons.Chart)
        assertSame(XenonIcons.Recurring, XenonIcons.Recurring)
        assertSame(XenonIcons.Goal, XenonIcons.Goal)
        assertSame(XenonNavIcons.Home, XenonNavIcons.Home)
        assertSame(XenonNavIcons.HomeFilled, XenonNavIcons.HomeFilled)
        assertSame(XenonNavIcons.Tools, XenonNavIcons.Tools)
        assertSame(XenonNavIcons.ToolsFilled, XenonNavIcons.ToolsFilled)
        assertSame(XenonNavIcons.Chat, XenonNavIcons.Chat)
        assertSame(XenonNavIcons.ChatFilled, XenonNavIcons.ChatFilled)
        assertSame(XenonNavIcons.Wallet, XenonNavIcons.Wallet)
        assertSame(XenonNavIcons.WalletFilled, XenonNavIcons.WalletFilled)
        assertSame(XenonNavIcons.Appearance, XenonNavIcons.Appearance)
        assertSame(XenonNavIcons.Security, XenonNavIcons.Security)
        assertSame(XenonNavIcons.Categories, XenonNavIcons.Categories)
        assertSame(XenonNavIcons.Assistant, XenonNavIcons.Assistant)
        assertSame(XenonNavIcons.DataBackup, XenonNavIcons.DataBackup)
        assertSame(XenonNavIcons.Settings, XenonNavIcons.Settings)
        assertSame(XenonNavIcons.About, XenonNavIcons.About)
        assertSame(XenonNavIcons.Language, XenonNavIcons.Language)
    }
}
