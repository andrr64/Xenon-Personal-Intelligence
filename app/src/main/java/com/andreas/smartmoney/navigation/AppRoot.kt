@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.navigation

import java.time.YearMonth
import android.view.WindowManager
import androidx.annotation.StringRes
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.ChatBubble
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.outlined.AccountBalanceWallet
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Receipt
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Surface
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavDestination.Companion.hasRoute
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.toRoute
import com.andreas.smartmoney.data.speech.AndroidSpeechToText
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.AssistantFactory
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.AppLockState
import com.andreas.smartmoney.feature.about.AboutScreen
import com.andreas.smartmoney.feature.dashboard.DashboardScreen
import com.andreas.smartmoney.feature.future.FutureMonthScreen
import com.andreas.smartmoney.feature.future.FutureScreen
import com.andreas.smartmoney.feature.future.FutureViewModel
import com.andreas.smartmoney.feature.future.ExpensePlanFormScreen
import com.andreas.smartmoney.feature.future.ExpensePlanFormViewModel
import com.andreas.smartmoney.feature.future.IncomePlanFormScreen
import com.andreas.smartmoney.feature.future.IncomePlanFormViewModel
import com.andreas.smartmoney.feature.recurring.RecurringFormScreen
import com.andreas.smartmoney.feature.recurring.RecurringFormViewModel
import com.andreas.smartmoney.feature.recurring.RecurringListScreen
import com.andreas.smartmoney.feature.recurring.RecurringListViewModel
import com.andreas.smartmoney.feature.hutang.DebtDetailScreen
import com.andreas.smartmoney.feature.hutang.DebtDetailViewModel
import com.andreas.smartmoney.feature.hutang.DebtFormScreen
import com.andreas.smartmoney.feature.hutang.DebtFormViewModel
import com.andreas.smartmoney.feature.hutang.HutangScreen
import com.andreas.smartmoney.feature.hutang.HutangViewModel
import com.andreas.smartmoney.feature.dashboard.DashboardViewModel
import com.andreas.smartmoney.feature.lock.LockScreen
import com.andreas.smartmoney.feature.lock.LockViewModel
import com.andreas.smartmoney.feature.onboarding.FeaturesScreen
import com.andreas.smartmoney.feature.onboarding.IntroScreen
import com.andreas.smartmoney.feature.onboarding.SetupScreen
import com.andreas.smartmoney.feature.onboarding.SetupViewModel
import com.andreas.smartmoney.domain.model.ThemeMode
import com.andreas.smartmoney.feature.settings.AiScreen
import com.andreas.smartmoney.feature.settings.AppearanceScreen
import com.andreas.smartmoney.feature.settings.AiViewModel
import com.andreas.smartmoney.feature.settings.CategoriesScreen
import com.andreas.smartmoney.feature.settings.CategoriesViewModel
import com.andreas.smartmoney.feature.settings.CredentialFormScreen
import com.andreas.smartmoney.feature.settings.CredentialFormViewModel
import com.andreas.smartmoney.feature.settings.DataScreen
import com.andreas.smartmoney.feature.settings.DataViewModel
import com.andreas.smartmoney.feature.settings.SecurityScreen
import com.andreas.smartmoney.feature.settings.SecurityViewModel
import com.andreas.smartmoney.feature.settings.SettingsScreen
import com.andreas.smartmoney.feature.transactions.TransactionFormScreen
import com.andreas.smartmoney.feature.transactions.TransactionFormViewModel
import com.andreas.smartmoney.feature.transactions.TransactionsScreen
import com.andreas.smartmoney.feature.transactions.TransactionsViewModel
import com.andreas.smartmoney.feature.chat.ChatScreen
import com.andreas.smartmoney.feature.chat.ChatViewModel
import com.andreas.smartmoney.feature.wallets.WalletDetailScreen
import com.andreas.smartmoney.feature.wallets.WalletDetailViewModel
import com.andreas.smartmoney.feature.wallets.WalletFormScreen
import com.andreas.smartmoney.feature.wallets.WalletFormViewModel
import com.andreas.smartmoney.feature.wallets.WalletsScreen
import com.andreas.smartmoney.feature.wallets.WalletsViewModel
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Gerbang: memilih layar pertama berdasarkan status kunci (dokumen 01 §5). */
@Composable
fun AppRoot(container: AppContainer) {
    val state by container.lock.state.collectAsStateWithLifecycle()
    val scope by container.scope.collectAsStateWithLifecycle()
    val pinEnabled by container.lock.pinEnabled.collectAsStateWithLifecycle()
    val activity = LocalActivity.current

    // FLAG_SECURE saat PIN aktif: tidak ada screenshot dan pratinjau Recent Apps (dokumen 03 §9).
    DisposableEffect(pinEnabled) {
        val window = activity?.window
        if (pinEnabled) window?.addFlags(WindowManager.LayoutParams.FLAG_SECURE)
        else window?.clearFlags(WindowManager.LayoutParams.FLAG_SECURE)
        onDispose { }
    }

    Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
    when (val current = state) {
        AppLockState.Booting -> Box(Modifier.fillMaxSize())
        AppLockState.NeedsOnboarding -> OnboardingNav(container)
        is AppLockState.Locked -> {
            val vm = viewModelFor { LockViewModel(container.lock) }
            LockScreen(vm)
        }
        is AppLockState.Fatal -> {
            val uiScope = rememberCoroutineScope()
            FatalScreen(current.msg) { uiScope.launch { container.lock.resetApp() } }
        }
        AppLockState.Unlocked -> {
            val unlocked = scope
            if (unlocked != null) MainScaffold(unlocked, container)
            else Box(Modifier.fillMaxSize())
        }
    }
    }
}

@Composable
private fun FatalScreen(msg: UserMsg, onReset: () -> Unit) {
    EmptyState(
        title = stringResource(R.string.nav_fatal_title),
        message = msg.toUiText().asString(),
        icon = Icons.Rounded.ErrorOutline,
        tone = Tone.Rose,
        action = EmptyAction(stringResource(R.string.nav_fatal_reset), onReset, Icons.Rounded.RestartAlt),
        modifier = Modifier.safeDrawingPadding(),
    )
}

@Composable
private fun OnboardingNav(container: AppContainer) {
    val nav = rememberNavController()
    NavHost(navController = nav, startDestination = IntroRoute) {
        composable<IntroRoute> {
            IntroScreen(onNext = { nav.navigate(FeaturesRoute) })
        }
        composable<FeaturesRoute> {
            FeaturesScreen(onNext = { nav.navigate(SetupRoute) })
        }
        composable<SetupRoute> {
            val defaultName = stringResource(R.string.onboarding_default_wallet_name)
            val vm = viewModelFor { SetupViewModel(container.lock, defaultName) }
            SetupScreen(vm)
        }
    }
}

private data class Tab(
    val route: Any,
    @StringRes val labelRes: Int,
    val icon: androidx.compose.ui.graphics.vector.ImageVector,
    val selectedIcon: androidx.compose.ui.graphics.vector.ImageVector,
)

private val tabs = listOf(
    Tab(DashboardRoute, R.string.common_home, Icons.Outlined.Home, Icons.Rounded.Home),
    Tab(WalletsRoute, R.string.common_wallet, Icons.Outlined.AccountBalanceWallet, Icons.Rounded.AccountBalanceWallet),
    Tab(ChatRoute, R.string.common_chat, Icons.Outlined.ChatBubbleOutline, Icons.Rounded.ChatBubble),
    Tab(TransactionsRoute, R.string.common_transactions, Icons.Outlined.Receipt, Icons.Rounded.Receipt),
    Tab(SettingsRoute, R.string.common_settings, Icons.Outlined.Settings, Icons.Rounded.Settings),
)

@Composable
private fun MainScaffold(scope: UnlockedScope, container: AppContainer) {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val destination = entry?.destination
    val showBottomBar = tabs.any { tab -> destination?.hasRoute(tab.route::class) == true }
    val goTab: (Any) -> Unit = { route ->
        nav.navigate(route) {
            popUpTo(nav.graph.findStartDestination().id) { saveState = true }
            launchSingleTop = true
            restoreState = true
        }
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest, tonalElevation = 0.dp) {
                    tabs.forEach { tab ->
                        val selected = destination?.hasRoute(tab.route::class) == true
                        NavigationBarItem(
                            selected = selected,
                            onClick = { goTab(tab.route) },
                            icon = { Icon(if (selected) tab.selectedIcon else tab.icon, contentDescription = null) },
                            label = { Text(stringResource(tab.labelRes)) },
                            colors = NavigationBarItemDefaults.colors(
                                indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                selectedIconColor = MaterialTheme.colorScheme.onPrimaryContainer,
                                selectedTextColor = MaterialTheme.colorScheme.onSurface,
                            ),
                        )
                    }
                }
            }
        },
    ) { padding ->
        NavHost(
            navController = nav,
            startDestination = DashboardRoute,
            modifier = Modifier.padding(padding).consumeWindowInsets(padding),
            // Fade bawaan 700 ms terasa seperti memuat ulang; pindah halaman cukup sekilas.
            enterTransition = { fadeIn(tween(120)) },
            exitTransition = { fadeOut(tween(80)) },
            popEnterTransition = { fadeIn(tween(120)) },
            popExitTransition = { fadeOut(tween(80)) },
        ) {
            composable<DashboardRoute> {
                val vm = viewModelFor(scope) {
                    DashboardViewModel(
                        wallets = scope.wallets,
                        transactions = scope.transactions,
                        debts = scope.debts,
                        incomePlans = scope.incomePlans,
                        expensePlans = scope.expensePlans,
                        recurring = scope.recurring,
                        clock = container.clock,
                    )
                }
                DashboardScreen(
                    vm = vm,
                    onAddTransaction = { nav.navigate(TransactionFormRoute()) },
                    onOpenTransaction = { nav.navigate(TransactionFormRoute(txId = it)) },
                    onChat = { goTab(ChatRoute) },
                    onFuture = { nav.navigate(FutureRoute) },
                    onDebts = { nav.navigate(HutangRoute) },
                    onRecurring = { nav.navigate(RecurringRoute) },
                )
            }
            composable<WalletsRoute> {
                val vm = viewModelFor(scope) { WalletsViewModel(scope.wallets, scope.transactions) }
                WalletsScreen(
                    vm = vm,
                    onOpenWallet = { nav.navigate(WalletDetailRoute(it)) },
                    onAddWallet = { nav.navigate(WalletFormRoute()) },
                    onAddTransaction = { nav.navigate(TransactionFormRoute()) },
                )
            }
            composable<WalletDetailRoute> { backStack ->
                val route = backStack.toRoute<WalletDetailRoute>()
                val vm = viewModelFor(scope, key = "wallet-${route.walletId}") {
                    WalletDetailViewModel(scope.wallets, scope.transactions, route.walletId)
                }
                WalletDetailScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onEdit = { nav.navigate(WalletFormRoute(route.walletId)) },
                    onAddTransaction = { nav.navigate(TransactionFormRoute(walletId = route.walletId)) },
                    onOpenTransaction = { nav.navigate(TransactionFormRoute(txId = it)) },
                )
            }
            composable<WalletFormRoute> { backStack ->
                val route = backStack.toRoute<WalletFormRoute>()
                val vm = viewModelFor(scope, key = "wallet-form-${route.walletId}") {
                    WalletFormViewModel(scope.wallets, route.walletId.takeIf { it > 0 })
                }
                WalletFormScreen(vm = vm, onBack = { nav.popBackStack() })
            }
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
            composable<SettingsRoute> {
                SettingsScreen(
                    onSecurity = { nav.navigate(SecurityRoute) },
                    onAppearance = { nav.navigate(AppearanceRoute) },
                    onCategories = { nav.navigate(CategoriesRoute) },
                    onAi = { nav.navigate(AiRoute) },
                    onData = { nav.navigate(DataRoute) },
                    onAbout = { nav.navigate(AboutRoute) },
                )
            }
            composable<AppearanceRoute> {
                val mode by container.themeMode.collectAsStateWithLifecycle()
                AppearanceScreen(
                    selected = mode ?: ThemeMode.SYSTEM,
                    onSelect = container::setThemeMode,
                    onBack = { nav.popBackStack() },
                )
            }
            composable<SecurityRoute> {
                val vm = viewModelFor { SecurityViewModel(container.lock) }
                SecurityScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable<CategoriesRoute> {
                val vm = viewModelFor(scope) { CategoriesViewModel(scope.categories) }
                CategoriesScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable<AiRoute> {
                val vm = viewModelFor(scope) { AiViewModel(scope.ai) }
                AiScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onAddCredential = { provider -> nav.navigate(CredentialFormRoute(provider = provider.name)) },
                    onEditCredential = { id, provider ->
                        nav.navigate(CredentialFormRoute(credentialId = id, provider = provider.name))
                    },
                )
            }
            composable<CredentialFormRoute> { backStack ->
                val route = backStack.toRoute<CredentialFormRoute>()
                // Kunci per pembukaan (id entri back stack), sama seperti form transaksi: form baru tidak
                // boleh memakai ulang `done` dari simpan sebelumnya.
                val vm = viewModelFor(scope, key = "cred-${backStack.id}") {
                    CredentialFormViewModel(scope.ai, route.credentialId.takeIf { it > 0 }, route.provider)
                }
                CredentialFormScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable<DataRoute> {
                val vm = viewModelFor(scope) {
                    DataViewModel(scope.backup, container.lock, container.backupFiles, container.clock)
                }
                DataScreen(vm = vm, onBack = { nav.popBackStack() })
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
            composable<FutureRoute> {
                val vm = viewModelFor(scope) {
                    FutureViewModel(
                        scope.wallets,
                        scope.transactions,
                        scope.debts,
                        scope.incomePlans,
                        scope.expensePlans,
                        scope.recurring,
                        container.clock,
                    )
                }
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
                val vm = viewModelFor(scope) {
                    FutureViewModel(
                        scope.wallets,
                        scope.transactions,
                        scope.debts,
                        scope.incomePlans,
                        scope.expensePlans,
                        scope.recurring,
                        container.clock,
                    )
                }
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
                    IncomePlanFormViewModel(scope.incomePlans, container.clock, route.planId.takeIf { it > 0 })
                }
                IncomePlanFormScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable<ExpensePlanFormRoute> { backStack ->
                val route = backStack.toRoute<ExpensePlanFormRoute>()
                val vm = viewModelFor(scope, key = "expense-form-${backStack.id}") {
                    ExpensePlanFormViewModel(scope.expensePlans, container.clock, route.planId.takeIf { it > 0 })
                }
                ExpensePlanFormScreen(vm = vm, onBack = { nav.popBackStack() })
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
            composable<HutangRoute> {
                val vm = viewModelFor(scope) { HutangViewModel(scope.debts, scope.wallets, container.clock) }
                HutangScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onAdd = { nav.navigate(DebtFormRoute()) },
                    onOpenDebt = { nav.navigate(DebtDetailRoute(debtId = it)) },
                    onOpenPlan = { nav.navigate(DebtDetailRoute(planId = it)) },
                )
            }
            composable<DebtFormRoute> { backStack ->
                val route = backStack.toRoute<DebtFormRoute>()
                val vm = viewModelFor(scope, key = "debt-form-${backStack.id}") {
                    DebtFormViewModel(scope.debts, container.clock, route.debtId.takeIf { it > 0 }, route.installment)
                }
                DebtFormScreen(vm = vm, onBack = { nav.popBackStack() })
            }
            composable<DebtDetailRoute> { backStack ->
                val route = backStack.toRoute<DebtDetailRoute>()
                val vm = viewModelFor(scope, key = "debt-detail-${backStack.id}") {
                    DebtDetailViewModel(scope.debts, scope.wallets, container.clock, route.debtId, route.planId)
                }
                DebtDetailScreen(
                    vm = vm,
                    onBack = { nav.popBackStack() },
                    onOpenInstallment = { nav.navigate(DebtDetailRoute(debtId = it)) },
                    onEdit = { nav.navigate(DebtFormRoute(debtId = it)) },
                )
            }
            composable<AboutRoute> {
                AboutScreen(onBack = { nav.popBackStack() })
            }
        }
    }
}
