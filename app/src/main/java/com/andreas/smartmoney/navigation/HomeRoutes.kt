package com.andreas.smartmoney.navigation

import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.andreas.smartmoney.BuildConfig
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.data.speech.AndroidSpeechToText
import com.andreas.smartmoney.feature.about.UpdateViewModel
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.AssistantFactory
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.feature.about.AboutScreen
import com.andreas.smartmoney.feature.chat.ChatScreen
import com.andreas.smartmoney.feature.chat.ChatViewModel
import com.andreas.smartmoney.feature.dashboard.DashboardScreen
import com.andreas.smartmoney.feature.dashboard.DashboardViewModel
import kotlinx.coroutines.flow.map

/** Beranda, Chat (tab), dan Tentang. Chat memakai satu ViewModel selama aplikasi terbuka. */
internal fun NavGraphBuilder.homeRoutes(
    nav: NavHostController,
    goTab: (Any) -> Unit,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<DashboardRoute> {
        val vm = viewModelFor(scope) { DashboardViewModel(scope.wallets, scope.transactions, container.clock) }
        WithBalanceVisibility(container) {
            DashboardScreen(
                vm = vm,
                onAddTransaction = { nav.navigate(TransactionFormRoute()) },
                onOpenTransaction = { nav.navigate(TransactionFormRoute(txId = it)) },
                onChat = { goTab(ChatRoute) },
                onFuture = { nav.navigate(FutureRoute) },
                onDebts = { nav.navigate(HutangRoute) },
                onRecurring = { nav.navigate(RecurringRoute) },
                onGoals = { nav.navigate(GoalsRoute) },
                onSpendLimits = { nav.navigate(SpendLimitsRoute) },
            )
        }
    }
    composable<ChatRoute> {
        val appContext = LocalContext.current.applicationContext
        // Tab: satu ViewModel selama aplikasi terbuka, jadi riwayat chat bertahan antar tab dan hilang saat terkunci.
        val vm = viewModelFor(scope) {
            ChatViewModel(
                assistant = AssistantFactory.create(scope, container),
                speech = AndroidSpeechToText(appContext),
                remoteAllowed = container.assistantRemoteAllowed,
                setRemoteAllowed = container::setAssistantRemoteAllowed,
                aiModelSelected = scope.ai.observeConfig().map { it.model != null },
            )
        }
        ChatScreen(vm = vm)
    }
    composable<AboutRoute> {
        val vm = viewModelFor(scope) { UpdateViewModel(container.updates, BuildConfig.VERSION_NAME) }
        AboutScreen(vm = vm, onBack = { nav.popBackStack() })
    }
}
