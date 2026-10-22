package com.andreas.smartmoney.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.goals.GoalFormScreen
import com.andreas.smartmoney.feature.goals.GoalFormViewModel
import com.andreas.smartmoney.feature.goals.GoalsListViewModel
import com.andreas.smartmoney.feature.goals.GoalsScreen

/** Impian: daftar dan formnya. Dibuka dari Beranda. */
internal fun NavGraphBuilder.goalRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<GoalsRoute> {
        val vm = viewModelFor(scope) { GoalsListViewModel(scope.goals) }
        GoalsScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAdd = { nav.navigate(GoalFormRoute()) },
            onOpen = { nav.navigate(GoalFormRoute(goalId = it)) },
        )
    }
    composable<GoalFormRoute> { backStack ->
        val route = backStack.toRoute<GoalFormRoute>()
        val vm = viewModelFor(scope, key = "goal-form-${backStack.id}") {
            GoalFormViewModel(scope.goals, container.clock, route.goalId.takeIf { it > 0 })
        }
        GoalFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}
