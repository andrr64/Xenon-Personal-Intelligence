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

// Terang: Google Gemini Clean Canvas (#FFFFFF) dengan permukaan tonal dingin (#F0F4F9 / #E9EEF6)
// dan Google Blue (#0B57D0 / #D3E3FD) sebagai aksen utama.
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF0B57D0),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E3FD),
    onPrimaryContainer = Color(0xFF041E49),
    secondary = Color(0xFF1E7E5A),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD3F2E3),
    onSecondaryContainer = Color(0xFF0C4730),
    tertiary = Color(0xFF6842C2),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFECE4FF),
    onTertiaryContainer = Color(0xFF32186E),
    error = Color(0xFFC83759),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFDE2E7),
    onErrorContainer = Color(0xFF63122A),
    background = Color(0xFFFFFFFF),
    onBackground = Color(0xFF1F1F1F),
    surface = Color(0xFFFFFFFF),
    onSurface = Color(0xFF1F1F1F),
    surfaceVariant = Color(0xFFE1E5EC),
    onSurfaceVariant = Color(0xFF444746),
    outline = Color(0xFF747775),
    outlineVariant = Color(0xFFE1E5EC),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F4F9),
    surfaceContainer = Color(0xFFE9EEF6),
    surfaceContainerHigh = Color(0xFFDFE5F0),
    surfaceContainerHighest = Color(0xFFD3DBE8),
)

// Gelap: Google Gemini Deep Charcoal (#131314) dengan kartu tonal (#1E1F20 / #252729) tanpa garis kotak ramai.
// primaryContainer memakai biru navy tenang (#1B355C) dengan teks lembut (#D3E3FD) agar nyaman di mode malam.
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFA8C7FA),
    onPrimary = Color(0xFF062E6F),
    primaryContainer = Color(0xFF1B355C),
    onPrimaryContainer = Color(0xFFD3E3FD),
    secondary = Color(0xFF86E0BC),
    onSecondary = Color(0xFF0A3828),
    secondaryContainer = Color(0xFF143329),
    onSecondaryContainer = Color(0xFF86E0BC),
    tertiary = Color(0xFFD0BCFF),
    onTertiary = Color(0xFF381E72),
    tertiaryContainer = Color(0xFF2A233D),
    onTertiaryContainer = Color(0xFFEADDFF),
    error = Color(0xFFFFA3B4),
    onError = Color(0xFF471220),
    errorContainer = Color(0xFF3B1B24),
    onErrorContainer = Color(0xFFFFA3B4),
    background = Color(0xFF131314),
    onBackground = Color(0xFFE3E3E3),
    surface = Color(0xFF131314),
    onSurface = Color(0xFFE3E3E3),
    surfaceVariant = Color(0xFF2B2D30),
    onSurfaceVariant = Color(0xFFC4C7C5),
    outline = Color(0xFF8E918F),
    outlineVariant = Color(0xFF2E3134),
    surfaceContainerLowest = Color(0xFF18191B),
    surfaceContainerLow = Color(0xFF1E1F20),
    surfaceContainer = Color(0xFF252729),
    surfaceContainerHigh = Color(0xFF2D2F31),
    surfaceContainerHighest = Color(0xFF383A3E),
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
