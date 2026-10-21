package com.andreas.smartmoney.navigation

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.ThemeMode
import com.andreas.smartmoney.feature.settings.AiScreen
import com.andreas.smartmoney.feature.settings.AiViewModel
import com.andreas.smartmoney.feature.settings.AppearanceScreen
import com.andreas.smartmoney.feature.settings.CategoriesScreen
import com.andreas.smartmoney.feature.settings.CategoriesViewModel
import com.andreas.smartmoney.feature.settings.CredentialFormScreen
import com.andreas.smartmoney.feature.settings.CredentialFormViewModel
import com.andreas.smartmoney.feature.settings.DataScreen
import com.andreas.smartmoney.feature.settings.DataViewModel
import com.andreas.smartmoney.feature.settings.SecurityScreen
import com.andreas.smartmoney.feature.settings.SecurityViewModel
import com.andreas.smartmoney.feature.settings.SettingsScreen

/** Pengaturan dan semua layar di dalamnya: keamanan, tampilan, kategori, AI, dan data. */
internal fun NavGraphBuilder.settingsRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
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
}
