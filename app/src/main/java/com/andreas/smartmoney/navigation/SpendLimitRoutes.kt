package com.andreas.smartmoney.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.limits.SpendLimitFormScreen
import com.andreas.smartmoney.feature.limits.SpendLimitFormViewModel
import com.andreas.smartmoney.feature.limits.SpendLimitsListViewModel
import com.andreas.smartmoney.feature.limits.SpendLimitsScreen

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
            SpendLimitFormViewModel(scope.spendLimits, scope.categories, route.limitId.takeIf { it > 0 })
        }
        SpendLimitFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}
