package com.andreas.xenon.navigation.routes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.limits.SpendLimitFormScreen
import com.andreas.xenon.feature.limits.SpendLimitFormViewModel
import com.andreas.xenon.feature.limits.SpendLimitsListViewModel
import com.andreas.xenon.feature.limits.SpendLimitsScreen
import com.andreas.xenon.navigation.SpendLimitFormRoute
import com.andreas.xenon.navigation.SpendLimitsRoute

/** Batas pengeluaran per kategori: daftar dan formnya. Dibuka dari Beranda. */
internal fun NavGraphBuilder.spendLimitRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<SpendLimitsRoute> {
        val vm = viewModelFor(scope) { SpendLimitsListViewModel(scope.spendLimits, container.clock) }
        SpendLimitsScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAdd = { nav.navigate(SpendLimitFormRoute()) },
            onOpen = { nav.navigate(SpendLimitFormRoute(limitId = it)) },
        )
    }
    composable<SpendLimitFormRoute> { backStack ->
        val route = backStack.toRoute<SpendLimitFormRoute>()
        val vm = viewModelFor(scope, key = "limit-form-${backStack.id}") {
            SpendLimitFormViewModel(
                limits = scope.spendLimits,
                categories = scope.categories,
                limitId = route.limitId.takeIf { it > 0 },
                clock = container.clock,
            )
        }
        SpendLimitFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}
