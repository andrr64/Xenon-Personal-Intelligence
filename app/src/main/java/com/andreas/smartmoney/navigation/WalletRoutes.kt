package com.andreas.smartmoney.navigation

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.wallets.WalletDetailScreen
import com.andreas.smartmoney.feature.wallets.WalletDetailViewModel
import com.andreas.smartmoney.feature.wallets.WalletFormScreen
import com.andreas.smartmoney.feature.wallets.WalletFormViewModel
import com.andreas.smartmoney.feature.wallets.WalletsScreen
import com.andreas.smartmoney.feature.wallets.WalletsViewModel

/** Daftar dompet, detail, dan form dompet. */
internal fun NavGraphBuilder.walletRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<WalletsRoute> {
        val vm = viewModelFor(scope) { WalletsViewModel(scope.wallets, scope.transactions) }
        WithBalanceVisibility(container) {
            WalletsScreen(
                vm = vm,
                onOpenWallet = { nav.navigate(WalletDetailRoute(it)) },
                onAddWallet = { nav.navigate(WalletFormRoute()) },
                onAddTransaction = { nav.navigate(TransactionFormRoute()) },
            )
        }
    }
    composable<WalletDetailRoute> { backStack ->
        val route = backStack.toRoute<WalletDetailRoute>()
        val vm = viewModelFor(scope, key = "wallet-${route.walletId}") {
            WalletDetailViewModel(scope.wallets, scope.transactions, route.walletId)
        }
        WithBalanceVisibility(container) {
            WalletDetailScreen(
                vm = vm,
                onBack = { nav.popBackStack() },
                onEdit = { nav.navigate(WalletFormRoute(route.walletId)) },
                onAddTransaction = { nav.navigate(TransactionFormRoute(walletId = route.walletId)) },
                onOpenTransaction = { nav.navigate(TransactionFormRoute(txId = it)) },
            )
        }
    }
    composable<WalletFormRoute> { backStack ->
        val route = backStack.toRoute<WalletFormRoute>()
        val vm = viewModelFor(scope, key = "wallet-form-${route.walletId}") {
            WalletFormViewModel(scope.wallets, route.walletId.takeIf { it > 0 })
        }
        WalletFormScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}
