package com.andreas.xenon.navigation.routes

import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraphBuilder
import androidx.navigation.NavHostController
import androidx.navigation.compose.composable
import androidx.navigation.toRoute
import com.andreas.xenon.core.ui.viewModelFor
import com.andreas.xenon.di.AppContainer
import com.andreas.xenon.di.UnlockedScope
import com.andreas.xenon.domain.model.ThemeMode
import com.andreas.xenon.feature.settings.ai.AiScreen
import com.andreas.xenon.feature.settings.ai.AiViewModel
import com.andreas.xenon.feature.settings.AppearanceScreen
import com.andreas.xenon.feature.settings.categories.CategoriesScreen
import com.andreas.xenon.feature.settings.categories.CategoriesViewModel
import com.andreas.xenon.feature.settings.ai.CredentialFormScreen
import com.andreas.xenon.feature.settings.ai.CredentialFormViewModel
import com.andreas.xenon.feature.settings.backup.DataScreen
import com.andreas.xenon.feature.settings.backup.DataViewModel
import com.andreas.xenon.feature.settings.security.SecurityScreen
import com.andreas.xenon.feature.settings.security.SecurityViewModel
import com.andreas.xenon.feature.settings.SettingsScreen
import com.andreas.xenon.navigation.AboutRoute
import com.andreas.xenon.navigation.AiRoute
import com.andreas.xenon.navigation.AppearanceRoute
import com.andreas.xenon.navigation.CategoriesRoute
import com.andreas.xenon.navigation.CredentialFormRoute
import com.andreas.xenon.navigation.DataRoute
import com.andreas.xenon.navigation.SecurityRoute
import com.andreas.xenon.navigation.SettingsRoute

/** Pengaturan dan semua layar di dalamnya: keamanan, tampilan, kategori, AI, dan data. */
internal fun NavGraphBuilder.settingsRoutes(
    nav: NavHostController,
    scope: UnlockedScope,
    container: AppContainer,
) {
    composable<SettingsRoute> {
        SettingsScreen(
            onBack = { nav.popBackStack() },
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
