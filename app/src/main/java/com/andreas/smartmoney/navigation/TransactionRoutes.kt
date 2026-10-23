package com.andreas.smartmoney.navigation

import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.data.speech.AndroidSpeechToText
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.feature.transactions.TransactionFormScreen
import com.andreas.smartmoney.feature.transactions.TransactionFormViewModel
import com.andreas.smartmoney.feature.transactions.TransactionsScreen
import com.andreas.smartmoney.feature.transactions.TransactionsViewModel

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
        val appContext = LocalContext.current.applicationContext
        val vm = viewModelFor(scope, key = "tx-${backStack.id}") {
            TransactionFormViewModel(
                transactions = scope.transactions,
                wallets = scope.wallets,
                categories = scope.categories,
                fx = scope.fx,
                clock = container.clock,
                speech = AndroidSpeechToText(appContext),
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
