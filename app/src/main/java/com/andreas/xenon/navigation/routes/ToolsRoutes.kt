package com.andreas.xenon.navigation.routes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.tools.ToolsScreen
import com.andreas.xenon.navigation.FutureRoute
import com.andreas.xenon.navigation.GoalsRoute
import com.andreas.xenon.navigation.HutangRoute
import com.andreas.xenon.navigation.RecurringRoute
import com.andreas.xenon.navigation.SpendLimitsRoute
import com.andreas.xenon.navigation.ToolsRoute
import com.andreas.xenon.navigation.TransactionFormRoute
import com.andreas.xenon.navigation.TransactionsRoute

internal fun NavGraphBuilder.toolsRoutes(
    nav: NavHostController,
    goTab: (Any) -> Unit,
    onOpenDrawer: () -> Unit,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<ToolsRoute> {
        ToolsScreen(
            onFuture = { nav.navigate(FutureRoute) },
            onDebts = { nav.navigate(HutangRoute) },
            onRecurring = { nav.navigate(RecurringRoute) },
            onGoals = { nav.navigate(GoalsRoute) },
            onSpendLimits = { nav.navigate(SpendLimitsRoute) },
            onTransactions = { nav.navigate(TransactionsRoute) },
            onOpenDrawer = onOpenDrawer,
            onAddTransaction = { nav.navigate(TransactionFormRoute()) },
        )
    }
}
