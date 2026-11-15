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

/** Warna uang: pemasukan hijau mint, pengeluaran merah mawar. Selalu disertai tanda (+/−) agar tidak bergantung pada warna. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF1E7E5A), expense = Color(0xFFC83759)) }

// Terang: Pastel Colorful Soft dengan Periwinkle/Sky Blue sebagai warna utama (gaya Google Play & Gemini).
// Tombol utama dan FAB memakai primaryContainer (#D6E4FF) dengan teks gelap (#102A56).
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF2851A3),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD6E4FF),
    onPrimaryContainer = Color(0xFF102A56),
    secondary = Color(0xFF1E7E5A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD1F4E4),
    onSecondaryContainer = Color(0xFF0F4C35),
    tertiary = Color(0xFF8A4218),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE4CC),
    onTertiaryContainer = Color(0xFF5C280B),
    error = Color(0xFFC83759),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAE5),
    onErrorContainer = Color(0xFF63122A),
    background = Color(0xFFF7F8FC),
    onBackground = Color(0xFF141824),
    surface = Color(0xFFF7F8FC),
    onSurface = Color(0xFF141824),
    surfaceVariant = Color(0xFFE6EAF4),
    onSurfaceVariant = Color(0xFF555E70),
    outline = Color(0xFF848D9F),
    outlineVariant = Color(0xFFE1E6F0),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3FA),
    surfaceContainer = Color(0xFFE9EDF6),
    surfaceContainerHigh = Color(0xFFE2E7F2),
    surfaceContainerHighest = Color(0xFFD8DFEE),
)

// Gelap: OLED Deep Black (#000000) bergaya Gemini, Instagram, dan Google Play.
// primaryContainer memakai biru navy tenang (#1B355C) dengan teks terang (#D6E4FF) agar tidak menyilaukan di mode malam.
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF8AB4F8),
    onPrimary = Color(0xFF072352),
    primaryContainer = Color(0xFF1B355C),
    onPrimaryContainer = Color(0xFFD6E4FF),
    secondary = Color(0xFF86E0BC),
    onSecondary = Color(0xFF0A3828),
    secondaryContainer = Color(0xFF143329),
    onSecondaryContainer = Color(0xFF86E0BC),
    tertiary = Color(0xFFF7C9A6),
    onTertiary = Color(0xFF3E2412),
    tertiaryContainer = Color(0xFF332217),
    onTertiaryContainer = Color(0xFFF7C9A6),
    error = Color(0xFFFFA3B4),
    onError = Color(0xFF471220),
    errorContainer = Color(0xFF3A1A24),
    onErrorContainer = Color(0xFFFFA3B4),
    background = Color(0xFF000000),
    onBackground = Color(0xFFF1F3F9),
    surface = Color(0xFF000000),
    onSurface = Color(0xFFF1F3F9),
    surfaceVariant = Color(0xFF22252F),
    onSurfaceVariant = Color(0xFF9EA5B5),
    outline = Color(0xFF636A79),
    outlineVariant = Color(0xFF222630),
    surfaceContainerLowest = Color(0xFF12141A),
    surfaceContainerLow = Color(0xFF171920),
    surfaceContainer = Color(0xFF1C1E26),
    surfaceContainerHigh = Color(0xFF232630),
    surfaceContainerHighest = Color(0xFF2C303C),
)

/**
 * Identitas visual tetap (tanpa dynamic color) supaya tampilan sama di semua ponsel.
 * Mode gelap mengikuti sistem.
 */
@Composable
fun XenonTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
    val dark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }
    // Ikon status bar dan navigasi mengikuti tema pilihan, bukan tema sistem.
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !dark
            controller.isAppearanceLightNavigationBars = !dark
        }
    }
    val money = if (dark) {
        MoneyColors(income = Color(0xFF86E0BC), expense = Color(0xFFFFA3B4))
    } else {
        MoneyColors(income = Color(0xFF1E7E5A), expense = Color(0xFFC83759))
    }
    CompositionLocalProvider(LocalMoneyColors provides money) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = XenonTypography,
            shapes = XenonShapes,
            content = content,
        )
    }
}
