package com.andreas.smartmoney

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.domain.model.ThemeMode
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.andreas.smartmoney.core.ui.theme.SmartMoneyTheme
import com.andreas.smartmoney.domain.repository.AppLockState
import com.andreas.smartmoney.navigation.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as SmartMoneyApp).container
        // Splash sistem bertahan selama status kunci belum diketahui (dokumen 03 §9).
        splash.setKeepOnScreenCondition {
            container.lock.state.value == AppLockState.Booting || container.themeMode.value == null
        }

        setContent {
            val themeMode by container.themeMode.collectAsStateWithLifecycle()
            SmartMoneyTheme(themeMode ?: ThemeMode.SYSTEM) {
                AppRoot(container)
            }
        }
    }
}
