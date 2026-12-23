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

/** Warna uang: pemasukan emerald lembut, pengeluaran mawar lembut. Diturunkan dari skema tema aktif. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF187A5C), expense = Color(0xFFC23B4E)) }

// Terang: Orbital Graphite — monokrom minimalis presisi (#F7F7F8 kanvas, #FFFFFF kartu, #1F242D graphite utama).
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF1F242D),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFECEEF2),
    onPrimaryContainer = Color(0xFF181B22),
    secondary = Color(0xFF187A5C),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFEAF5F0),
    onSecondaryContainer = Color(0xFF11543F),
    tertiary = Color(0xFF475569),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFF1F2F5),
    onTertiaryContainer = Color(0xFF1E222B),
    error = Color(0xFFC23B4E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFBEFF1),
    onErrorContainer = Color(0xFF7D1F2D),
    background = Color(0xFFF7F7F8),
    onBackground = Color(0xFF16181D),
    surface = Color(0xFFF7F7F8),
    onSurface = Color(0xFF16181D),
    surfaceVariant = Color(0xFFECEEF2),
    onSurfaceVariant = Color(0xFF666A73),
    outline = Color(0xFF9CA3AF),
    outlineVariant = Color(0xFFE5E5EA),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF4F5F7),
    surfaceContainer = Color(0xFFECEEF2),
    surfaceContainerHigh = Color(0xFFE4E6EC),
    surfaceContainerHighest = Color(0xFFD9DCE4),
)

// Gelap: Orbital Graphite — hierarki elevasi charcoal yang jelas (#0D0F12 kanvas, #16191F kartu, #D4DAE3 silver-graphite tenang).
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFD4DAE3),
    onPrimary = Color(0xFF0F1217),
    primaryContainer = Color(0xFF2B313C),
    onPrimaryContainer = Color(0xFFF1F5F9),
    secondary = Color(0xFF56C29D),
    onSecondary = Color(0xFF0A2E22),
    secondaryContainer = Color(0xFF19352C),
    onSecondaryContainer = Color(0xFFCBF4E4),
    tertiary = Color(0xFFAAB4C4),
    onTertiary = Color(0xFF171C24),
    tertiaryContainer = Color(0xFF202530),
    onTertiaryContainer = Color(0xFFEDF1F7),
    error = Color(0xFFED8491),
    onError = Color(0xFF47121A),
    errorContainer = Color(0xFF382027),
    onErrorContainer = Color(0xFFFFDAE0),
    background = Color(0xFF0D0F12),
    onBackground = Color(0xFFEAECEF),
    surface = Color(0xFF0D0F12),
    onSurface = Color(0xFFEAECEF),
    surfaceVariant = Color(0xFF1F232B),
    onSurfaceVariant = Color(0xFF99A1AE),
    outline = Color(0xFF5B6372),
    outlineVariant = Color(0xFF2B303A),
    surfaceContainerLowest = Color(0xFF12151A),
    surfaceContainerLow = Color(0xFF16191F),
    surfaceContainer = Color(0xFF1F232B),
    surfaceContainerHigh = Color(0xFF282D37),
    surfaceContainerHighest = Color(0xFF343B48),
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
