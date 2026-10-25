@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BalanceVisibility
import com.andreas.smartmoney.core.ui.components.LocalBalanceVisibility
import com.andreas.smartmoney.core.ui.theme.navIndicatorColor
import com.andreas.smartmoney.core.ui.theme.onNavIndicatorColor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope

/**
 * Kerangka utama setelah kunci terbuka: bilah tab di bawah bergaya Google Play / Gemini dan [NavHost].
 * Rute tiap fitur didaftarkan di file `*Routes.kt` masing-masing, supaya file ini tetap kecil.
 */
@Composable
internal fun MainScaffold(scope: UnlockedScope, container: AppContainer) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showBottomBar = tabs.any { tab -> destination?.hasRoute(tab.route::class) == true }
    val goTab: (Any) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    val hidden by container.balanceHidden.collectAsStateWithLifecycle()
    val visibility = remember(hidden) { BalanceVisibility(hidden, container::toggleBalanceHidden) }
    CompositionLocalProvider(LocalBalanceVisibility provides visibility) {
        // Batas geser untuk pindah tab, dihitung sekali di sini supaya tidak dihitung ulang setiap frame.
        val swipeThresholdPx = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
        val currentTab = tabs.indexOfFirst { destination?.hasRoute(it.route::class) == true }

        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    val scheme = MaterialTheme.colorScheme
                    Column {
                        HorizontalDivider(thickness = 1.dp, color = scheme.outlineVariant.copy(alpha = 0.5f))
                        NavigationBar(containerColor = scheme.background, tonalElevation = 0.dp) {
                            tabs.forEach { tab ->
                                val selected = destination?.hasRoute(tab.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { goTab(tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                    label = { Text(stringResource(tab.labelRes)) },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = scheme.navIndicatorColor,
                                        selectedIconColor = scheme.onNavIndicatorColor,
                                        selectedTextColor = scheme.onSurface,
                                        unselectedIconColor = scheme.onSurfaceVariant,
                                        unselectedTextColor = scheme.onSurfaceVariant,
                                    ),
                                )
                            }
                        }
                    }
                }
            },
        ) { padding ->
            NavHost(
                navController = nav,
                startDestination = DashboardRoute,
                modifier = Modifier
                    .padding(padding)
                    .consumeWindowInsets(padding)
                    .then(
                        if (currentTab >= 0) {
                            Modifier.tabSwipe(currentTab, swipeThresholdPx) { goTab(tabs[it].route) }
                        } else {
                            Modifier
                        },
                    ),
                enterTransition = { tabEnter() },
                exitTransition = { tabExit() },
                popEnterTransition = { tabEnter() },
                popExitTransition = { tabExit() },
            ) {
                homeRoutes(nav, goTab, scope, container)
                walletRoutes(nav, scope)
                transactionRoutes(nav, scope, container)
                settingsRoutes(nav, scope, container)
                planRoutes(nav, scope, container)
                hutangRoutes(nav, scope, container)
                goalRoutes(nav, scope, container)
                spendLimitRoutes(nav, scope, container)
            }
        }
    }
}

/** Jarak geser minimal untuk berpindah tab. */
private val SWIPE_THRESHOLD = 80.dp
