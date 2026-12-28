@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.navigation

import androidx.annotation.StringRes
import androidx.compose.material3.ExperimentalMaterial3Api
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.icons.XenonNavIcons

internal data class Tab(
    val route: Any,
    @param:StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)

internal val tabs = listOf(
    Tab(DashboardRoute, R.string.common_home, XenonNavIcons.Home, XenonNavIcons.HomeFilled),
    Tab(ToolsRoute, R.string.common_tools, XenonNavIcons.Tools, XenonNavIcons.ToolsFilled),
    Tab(ChatRoute, R.string.common_chat, XenonNavIcons.Chat, XenonNavIcons.ChatFilled),
    Tab(WalletsRoute, R.string.common_wallet, XenonNavIcons.Wallet, XenonNavIcons.WalletFilled),
)
