package com.andreas.xenon.navigation.routes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.hutang.detail.DebtDetailScreen
import com.andreas.xenon.feature.hutang.detail.DebtDetailViewModel
import com.andreas.xenon.feature.hutang.form.DebtFormScreen
import com.andreas.xenon.feature.hutang.form.DebtFormViewModel
import com.andreas.xenon.feature.hutang.HutangScreen
import com.andreas.xenon.feature.hutang.HutangViewModel
import com.andreas.xenon.navigation.DebtDetailRoute
import com.andreas.xenon.navigation.DebtFormRoute
import com.andreas.xenon.navigation.HutangRoute

/** Daftar hutang, form hutang (sekali bayar, cicilan, atau JSON), dan detail hutang. */
internal fun NavGraphBuilder.hutangRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<HutangRoute> {
        val vm = viewModelFor(scope) { HutangViewModel(scope.debts, scope.wallets, container.clock) }
        HutangScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAdd = { nav.navigate(DebtFormRoute()) },
            onImportJson = { nav.navigate(DebtFormRoute(jsonMode = true)) },
            onOpenDebt = { nav.navigate(DebtDetailRoute(debtId = it)) },
            onOpenPlan = { nav.navigate(DebtDetailRoute(planId = it)) },
        )
    }
    composable<DebtFormRoute> { backStack ->
        val route = backStack.toRoute<DebtFormRoute>()
        val vm = viewModelFor(scope, key = "debt-form-${backStack.id}") {
            DebtFormViewModel(
                debts = scope.debts,
                clock = container.clock,
                debtId = route.debtId.takeIf { it > 0 },
                installment = route.installment,
                jsonMode = route.jsonMode,
            )
        }
        DebtFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
    composable<DebtDetailRoute> { backStack ->
        val route = backStack.toRoute<DebtDetailRoute>()
        val vm = viewModelFor(scope, key = "debt-detail-${backStack.id}") {
            DebtDetailViewModel(scope.debts, scope.wallets, container.clock, route.debtId, route.planId)
        }
        DebtDetailScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onOpenInstallment = { nav.navigate(DebtDetailRoute(debtId = it)) },
            onEdit = { nav.navigate(DebtFormRoute(debtId = it)) },
        )
    }
}
