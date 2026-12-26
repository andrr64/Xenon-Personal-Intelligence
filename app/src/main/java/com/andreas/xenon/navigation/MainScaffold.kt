@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.navigation

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.navIndicatorColor
import com.andreas.xenon.core.ui.theme.onNavIndicatorColor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import kotlinx.coroutines.launch
import com.andreas.xenon.navigation.routes.goalRoutes
import com.andreas.xenon.navigation.routes.homeRoutes
import com.andreas.xenon.navigation.routes.hutangRoutes
import com.andreas.xenon.navigation.routes.planRoutes
import com.andreas.xenon.navigation.routes.settingsRoutes
import com.andreas.xenon.navigation.routes.spendLimitRoutes
import com.andreas.xenon.navigation.routes.toolsRoutes
import com.andreas.xenon.navigation.routes.transactionRoutes
import com.andreas.xenon.navigation.routes.walletRoutes

/**
 * Kerangka utama setelah kunci terbuka: drawer sidebar kiri untuk pengaturan, bilah tab di bawah (Home - Tools - Chat - Wallet), dan [NavHost].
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

    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val coroutineScope = rememberCoroutineScope()
    val openDrawer: () -> Unit = { coroutineScope.launch { drawerState.open() } }
    val closeDrawer: () -> Unit = { coroutineScope.launch { drawerState.close() } }

    // Batas geser untuk pindah tab, dihitung sekali di sini supaya tidak dihitung ulang setiap frame.
    val swipeThresholdPx = with(LocalDensity.current) { SWIPE_THRESHOLD.toPx() }
    val currentTab = tabs.indexOfFirst { destination?.hasRoute(it.route::class) == true }

    ModalNavigationDrawer(
        drawerState = drawerState,
        gesturesEnabled = showBottomBar,
        drawerContent = {
            AppDrawer(
                onNavigate = { route ->
                    closeDrawer()
                    nav.navigate(route)
                },
            )
        },
    ) {
        Scaffold(
            bottomBar = {
                if (showBottomBar) {
                    val scheme = MaterialTheme.colorScheme
                    Column {
                        HorizontalDivider(thickness = Sizes.borderThin, color = scheme.outlineVariant.copy(alpha = 0.5f))
                        NavigationBar(containerColor = scheme.cardSurface, tonalElevation = Sizes.elevationNone) {
                            tabs.forEach { tab ->
                                val selected = destination?.hasRoute(tab.route::class) == true
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { goTab(tab.route) },
                                    icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                                    label = {
                                        Text(
                                            stringResource(tab.labelRes),
                                            style = MaterialTheme.typography.labelMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        indicatorColor = scheme.navIndicatorColor,
                                        selectedIconColor = scheme.onNavIndicatorColor,
                                        selectedTextColor = scheme.primary,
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
                homeRoutes(nav, goTab, openDrawer, scope, container)
                toolsRoutes(nav, goTab, openDrawer, scope, container)
                walletRoutes(nav, scope, container)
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
private val SWIPE_THRESHOLD = Sizes.swipeThreshold
