package com.andreas.xenon.navigation

import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import com.andreas.xenon.BuildConfig
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.data.speech.AndroidSpeechToText
import com.andreas.xenon.feature.about.UpdateViewModel
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.AssistantFactory
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.feature.about.AboutScreen
import com.andreas.xenon.feature.chat.ChatScreen
import com.andreas.xenon.feature.chat.ChatViewModel
import com.andreas.xenon.feature.dashboard.DashboardScreen
import com.andreas.xenon.feature.dashboard.DashboardViewModel
import kotlinx.coroutines.flow.map

/** Beranda, Chat (tab), dan Tentang. Chat memakai satu ViewModel selama aplikasi terbuka. */
internal fun NavGraphBuilder.homeRoutes(
    nav: NavHostController,
    goTab: (Any) -> Unit,
    onOpenDrawer: () -> Unit,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<DashboardRoute> {
        val vm = viewModelFor(scope) { DashboardViewModel(scope.wallets, scope.transactions, container.clock, scope.spendLimits) }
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
                onOpenLimit = { nav.navigate(SpendLimitFormRoute(limitId = it)) },
                onOpenDrawer = onOpenDrawer,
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
