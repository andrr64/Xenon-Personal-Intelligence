package com.andreas.smartmoney.navigation

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.future.ExpensePlanFormScreen
import com.andreas.smartmoney.feature.future.ExpensePlanFormViewModel
import com.andreas.smartmoney.feature.future.FutureMonthScreen
import com.andreas.smartmoney.feature.future.FutureScreen
import com.andreas.smartmoney.feature.future.FutureViewModel
import com.andreas.smartmoney.feature.future.IncomePlanFormScreen
import com.andreas.smartmoney.feature.future.IncomePlanFormViewModel
import com.andreas.smartmoney.feature.recurring.RecurringFormScreen
import com.andreas.smartmoney.feature.recurring.RecurringFormViewModel
import com.andreas.smartmoney.feature.recurring.RecurringListScreen
import com.andreas.smartmoney.feature.recurring.RecurringListViewModel
import java.time.YearMonth

/** Masa depan (ringkasan dan per bulan), rencana pemasukan dan pengeluaran, serta transaksi berulang. */
internal fun NavGraphBuilder.planRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<FutureRoute> {
        val vm = futureViewModel(scope, container)
        FutureScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAddPlan = { nav.navigate(IncomePlanFormRoute()) },
            onOpenPlan = { nav.navigate(IncomePlanFormRoute(planId = it)) },
            onAddExpensePlan = { nav.navigate(ExpensePlanFormRoute()) },
            onOpenExpensePlan = { nav.navigate(ExpensePlanFormRoute(planId = it)) },
            onOpenMonth = { nav.navigate(FutureMonthRoute(it.year, it.monthValue)) },
        )
    }
    composable<FutureMonthRoute> { backStack ->
        val route = backStack.toRoute<FutureMonthRoute>()
        val vm = futureViewModel(scope, container)
        FutureMonthScreen(
            vm = vm,
            month = YearMonth.of(route.year, route.month),
            onBack = { nav.popBackStack() },
            onOpenDebt = { nav.navigate(DebtDetailRoute(debtId = it)) },
        )
    }
    composable<IncomePlanFormRoute> { backStack ->
        val route = backStack.toRoute<IncomePlanFormRoute>()
        val vm = viewModelFor(scope, key = "income-form-${backStack.id}") {
            IncomePlanFormViewModel(scope.incomePlans, container.clock, route.planId.takeIf { it > 0 })
        }
        IncomePlanFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
    composable<ExpensePlanFormRoute> { backStack ->
        val route = backStack.toRoute<ExpensePlanFormRoute>()
        val vm = viewModelFor(scope, key = "expense-form-${backStack.id}") {
            ExpensePlanFormViewModel(scope.expensePlans, container.clock, route.planId.takeIf { it > 0 })
        }
        ExpensePlanFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
    composable<RecurringRoute> {
        val vm = viewModelFor(scope) { RecurringListViewModel(scope.recurring, container.clock) }
        RecurringListScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAdd = { nav.navigate(RecurringFormRoute()) },
            onOpen = { nav.navigate(RecurringFormRoute(ruleId = it)) },
        )
    }
    composable<RecurringFormRoute> { backStack ->
        val route = backStack.toRoute<RecurringFormRoute>()
        val vm = viewModelFor(scope, key = "recurring-form-${backStack.id}") {
            RecurringFormViewModel(
                scope.recurring,
                scope.wallets,
                scope.categories,
                container.clock,
                route.ruleId.takeIf { it > 0 },
            )
        }
        RecurringFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}

/** ViewModel Masa depan dipakai bersama oleh layar ringkasan dan layar per bulan. */
@Composable
private fun futureViewModel(scope: UnlockedScope, container: AppContainer): FutureViewModel =
    viewModelFor(scope) {
        FutureViewModel(
            scope.wallets,
            scope.transactions,
            scope.debts,
            scope.incomePlans,
            scope.expensePlans,
            scope.recurring,
            container.clock,
            scope.forecastOverrides,
        )
    }
