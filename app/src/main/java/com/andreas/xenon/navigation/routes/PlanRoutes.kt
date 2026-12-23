package com.andreas.xenon.navigation.routes

import androidx.compose.runtime.Composable
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.future.FutureMonthScreen
import com.andreas.xenon.feature.future.FutureScreen
import com.andreas.xenon.feature.future.FutureViewModel
import com.andreas.xenon.feature.future.plan.PlanFormKind
import com.andreas.xenon.feature.future.plan.PlanFormScreen
import com.andreas.xenon.feature.future.plan.PlanFormViewModel
import com.andreas.xenon.feature.recurring.RecurringFormScreen
import com.andreas.xenon.feature.recurring.RecurringFormViewModel
import com.andreas.xenon.feature.recurring.RecurringListScreen
import com.andreas.xenon.feature.recurring.RecurringListViewModel
import java.time.YearMonth
import com.andreas.xenon.navigation.DebtDetailRoute
import com.andreas.xenon.navigation.ExpensePlanFormRoute
import com.andreas.xenon.navigation.FutureMonthRoute
import com.andreas.xenon.navigation.FutureRoute
import com.andreas.xenon.navigation.IncomePlanFormRoute
import com.andreas.xenon.navigation.RecurringFormRoute
import com.andreas.xenon.navigation.RecurringRoute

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
            PlanFormViewModel(scope.incomePlans, container.clock, route.planId.takeIf { it > 0 })
        }
        PlanFormScreen(kind = PlanFormKind.INCOME, vm = vm, onBack = { nav.popBackStack() })
    }
    composable<ExpensePlanFormRoute> { backStack ->
        val route = backStack.toRoute<ExpensePlanFormRoute>()
        val vm = viewModelFor(scope, key = "expense-form-${backStack.id}") {
            PlanFormViewModel(scope.expensePlans, container.clock, route.planId.takeIf { it > 0 })
        }
        PlanFormScreen(kind = PlanFormKind.EXPENSE, vm = vm, onBack = { nav.popBackStack() })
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
