@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Widgets
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.getValue
import com.andreas.xenon.R

internal data class Tab(
    val route: Any,
    @param:StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)

internal val tabs = listOf(
    Tab(DashboardRoute, R.string.common_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(ToolsRoute, R.string.common_tools, Icons.Outlined.Widgets, Icons.Rounded.Widgets),
    Tab(ChatRoute, R.string.common_chat, Icons.Outlined.ChatBubbleOutline, Icons.Rounded.ChatBubble),
    Tab(WalletsRoute, R.string.common_wallet, Icons.Outlined.AccountBalanceWallet, Icons.Rounded.AccountBalanceWallet),
)
