package com.andreas.xenon.navigation.routes

import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.feature.transactions.form.TransactionFormScreen
import com.andreas.xenon.feature.transactions.form.TransactionFormViewModel
import com.andreas.xenon.feature.transactions.TransactionsScreen
import com.andreas.xenon.feature.transactions.TransactionsViewModel
import com.andreas.xenon.navigation.CategoriesRoute
import com.andreas.xenon.navigation.TransactionFormRoute
import com.andreas.xenon.navigation.TransactionsRoute
import com.andreas.xenon.navigation.WalletFormRoute

/** Daftar transaksi dan form transaksi (tambah atau ubah). */
internal fun NavGraphBuilder.transactionRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<TransactionsRoute> {
        val vm = viewModelFor(scope) { TransactionsViewModel(scope.transactions, container.clock) }
        TransactionsScreen(
            vm = vm,
            onAddTransaction = { nav.navigate(TransactionFormRoute()) },
            onOpenTransaction = { nav.navigate(TransactionFormRoute(txId = it)) },
        )
    }
    composable<TransactionFormRoute> { backStack ->
        val route = backStack.toRoute<TransactionFormRoute>()
        // Kunci per pembukaan (id entri back stack), bukan per argumen: form baru tidak boleh berbagi
        // ViewModel dengan form sebelumnya, karena `done` dan isian lama ikut terbawa.
        val vm = viewModelFor(scope, key = "tx-${backStack.id}") {
            TransactionFormViewModel(
                transactions = scope.transactions,
                wallets = scope.wallets,
                categories = scope.categories,
                fx = scope.fx,
                clock = container.clock,
                txId = route.txId.takeIf { it > 0 },
                initialWalletId = route.walletId.takeIf { it > 0 },
                initialType = TxType.valueOf(route.type),
            )
        }
        TransactionFormScreen(
            vm = vm,
            onBack = { nav.popBackStack() },
            onAddWallet = { nav.navigate(WalletFormRoute()) },
            onManageCategories = { nav.navigate(CategoriesRoute) },
        )
    }
}
