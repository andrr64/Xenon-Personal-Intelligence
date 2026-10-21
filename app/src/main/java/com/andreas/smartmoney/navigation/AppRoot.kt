@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.navigation

import android.view.WindowManager
import androidx.activity.compose.LocalActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material3.Surface
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.andreas.smartmoney.di.AppContainer
import com.andreas.smartmoney.domain.repository.AppLockState
import com.andreas.smartmoney.feature.lock.LockScreen
import com.andreas.smartmoney.feature.lock.LockViewModel
import com.andreas.smartmoney.feature.onboarding.FeaturesScreen
import com.andreas.smartmoney.feature.onboarding.IntroScreen
import com.andreas.smartmoney.feature.onboarding.SetupScreen
import com.andreas.smartmoney.feature.onboarding.SetupViewModel
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.viewModelFor
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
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

