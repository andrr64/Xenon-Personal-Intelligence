package com.andreas.smartmoney.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.hutang.DebtDetailScreen
import com.andreas.smartmoney.feature.hutang.DebtDetailViewModel
import com.andreas.smartmoney.feature.hutang.DebtFormScreen
import com.andreas.smartmoney.feature.hutang.DebtFormViewModel
import com.andreas.smartmoney.feature.hutang.HutangScreen
import com.andreas.smartmoney.feature.hutang.HutangViewModel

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
            onOpenDebt = { nav.navigate(DebtDetailRoute(debtId = it)) },
            onOpenPlan = { nav.navigate(DebtDetailRoute(planId = it)) },
        )
    }
    composable<DebtFormRoute> { backStack ->
        val route = backStack.toRoute<DebtFormRoute>()
        val vm = viewModelFor(scope, key = "debt-form-${backStack.id}") {
            DebtFormViewModel(scope.debts, container.clock, route.debtId.takeIf { it > 0 }, route.installment)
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
