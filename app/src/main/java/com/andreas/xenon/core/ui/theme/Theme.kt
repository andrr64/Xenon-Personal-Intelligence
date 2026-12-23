package com.andreas.xenon.core.ui.theme

import android.app.Activity
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import com.andreas.xenon.domain.model.ThemeMode

/** Warna uang: pemasukan teal mint, pengeluaran merah mawar. Selalu disertai tanda (+/−) agar tidak bergantung pada warna. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF178579), expense = Color(0xFFC93B62)) }

// Terang: Soft Minimalist Mint-Teal & Ice-Slate — kanvas off-white sejuk (#F8FAFC), kartu putih (#FFFFFF), aksen teal (#178579), hero ice-blue (#E6F2FC).
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF178579),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDFF5F1),
    onPrimaryContainer = Color(0xFF0D5C54),
    secondary = Color(0xFF178579),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD9F3EC),
    onSecondaryContainer = Color(0xFF0F5A4F),
    tertiary = Color(0xFF3B7CC4),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFE6F2FC),
    onTertiaryContainer = Color(0xFF1D283A),
    error = Color(0xFFC93B62),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFCE4EC),
    onErrorContainer = Color(0xFF7A1C37),
    background = Color(0xFFF8FAFC),
    onBackground = Color(0xFF1E293B),
    surface = Color(0xFFF8FAFC),
    onSurface = Color(0xFF1E293B),
    surfaceVariant = Color(0xFFEDF2F7),
    onSurfaceVariant = Color(0xFF64748B),
    outline = Color(0xFF94A3B8),
    outlineVariant = Color(0xFFE8EEF4),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF2F6FA),
    surfaceContainer = Color(0xFFEDF2F7),
    surfaceContainerHigh = Color(0xFFE4EBF2),
    surfaceContainerHighest = Color(0xFFD8E2EC),
)

// Gelap: Dark-Slate selaras dengan aksen mint-teal (#4FD1C5) dan hero slate-biru lembut (#162738).
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF4FD1C5),
    onPrimary = Color(0xFF062E2B),
    primaryContainer = Color(0xFF153835),
    onPrimaryContainer = Color(0xFFC8F5EE),
    secondary = Color(0xFF5CD6B8),
    onSecondary = Color(0xFF072F26),
    secondaryContainer = Color(0xFF13342C),
    onSecondaryContainer = Color(0xFFC5F5E7),
    tertiary = Color(0xFF93C5FD),
    onTertiary = Color(0xFF0E2944),
    tertiaryContainer = Color(0xFF162738),
    onTertiaryContainer = Color(0xFFE2F0FC),
    error = Color(0xFFF48BA7),
    onError = Color(0xFF4A1023),
    errorContainer = Color(0xFF381924),
    onErrorContainer = Color(0xFFFFD6E2),
    background = Color(0xFF0E1418),
    onBackground = Color(0xFFE8EFF5),
    surface = Color(0xFF0E1418),
    onSurface = Color(0xFFE8EFF5),
    surfaceVariant = Color(0xFF1E2831),
    onSurfaceVariant = Color(0xFF94A3B3),
    outline = Color(0xFF556677),
    outlineVariant = Color(0xFF232F3A),
    surfaceContainerLowest = Color(0xFF141C22),
    surfaceContainerLow = Color(0xFF161F26),
    surfaceContainer = Color(0xFF1E2831),
    surfaceContainerHigh = Color(0xFF27333E),
    surfaceContainerHighest = Color(0xFF31404D),
)

/**
 * Identitas visual tetap berbasis Material 3 murni (tanpa dynamic color) supaya tampilan sama di semua ponsel.
 */
@Composable
fun XenonTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    val scheme = if (dark) DarkScheme else LightScheme
    val money = MoneyColors(income = scheme.secondary, expense = scheme.error)
    CompositionLocalProvider(LocalMoneyColors provides money) {
        MaterialTheme(
            colorScheme = scheme,
            typography = XenonTypography,
            shapes = XenonShapes,
            content = content,
        )
    }
}
