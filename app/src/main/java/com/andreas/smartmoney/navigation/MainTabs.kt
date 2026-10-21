@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.navigation

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.runtime.getValue
import com.andreas.smartmoney.R

internal data class Tab(
    val route: Any,
    @StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)

internal val tabs = listOf(
    Tab(DashboardRoute, R.string.common_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(WalletsRoute, R.string.common_wallet, Icons.Outlined.AccountBalanceWallet, Icons.Rounded.AccountBalanceWallet),
    Tab(ChatRoute, R.string.common_chat, Icons.Outlined.ChatBubbleOutline, Icons.Rounded.ChatBubble),
    Tab(TransactionsRoute, R.string.common_transactions, Icons.Outlined.Receipt, Icons.Rounded.Receipt),
    Tab(SettingsRoute, R.string.common_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
)
