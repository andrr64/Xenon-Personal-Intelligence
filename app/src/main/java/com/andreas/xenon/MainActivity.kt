package com.andreas.xenon

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.domain.model.ThemeMode
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.repository.AppLockState
import com.andreas.xenon.navigation.AppRoot

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        val splash = installSplashScreen()
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val container = (application as XenonApp).container
        // Splash sistem bertahan selama status kunci belum diketahui (dokumen 03 §9).
        splash.setKeepOnScreenCondition {
            container.lock.state.value == AppLockState.Booting || container.themeMode.value == null
        }

        setContent {
            val themeMode by container.themeMode.collectAsStateWithLifecycle()
            XenonTheme(themeMode ?: ThemeMode.SYSTEM) {
                AppRoot(container)
            }
        }
    }
}
