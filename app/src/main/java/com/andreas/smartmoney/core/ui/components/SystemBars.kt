package com.andreas.smartmoney.core.ui.components

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

/**
 * Layar penuh bertinta tua (kunci, sambutan) butuh ikon status bar terang.
 * Dikembalikan ke gaya tema saat layar meninggalkan komposisi.
 */
@Composable
fun StatusBarIconsOnInk() {
    val view = LocalView.current
    val activity = LocalContext.current as? Activity ?: return
    val themeDark = MaterialTheme.colorScheme.background.luminance() < 0.5f
    DisposableEffect(view) {
        val controller = WindowCompat.getInsetsController(activity.window, view)
        controller.isAppearanceLightStatusBars = false
        onDispose { controller.isAppearanceLightStatusBars = !themeDark }
    }
}
