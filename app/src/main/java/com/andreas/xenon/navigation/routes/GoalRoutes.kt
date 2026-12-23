package com.andreas.xenon.navigation.routes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.goals.GoalFormScreen
import com.andreas.xenon.feature.goals.GoalFormViewModel
import com.andreas.xenon.feature.goals.GoalsListViewModel
import com.andreas.xenon.feature.goals.GoalsScreen
import com.andreas.xenon.navigation.GoalFormRoute
import com.andreas.xenon.navigation.GoalsRoute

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
