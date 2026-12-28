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

/** Warna uang: pemasukan teal-emerald selaras logo Xenon, pengeluaran rose editorial. Diturunkan dari skema tema aktif. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF1B7A68), expense = Color(0xFFBC3B52)) }

/** Pasangan warna pastel editorial tambahan (Peach & Butter) untuk Mode Terang dan Mode Gelap. */
@Immutable
data class PastelTones(
    val peachContainer: Color,
    val onPeachContainer: Color,
    val butterContainer: Color,
    val onButterContainer: Color,
)

internal val LightPastelTones = PastelTones(
    peachContainer = Color(0xFFF5E2D4),
    onPeachContainer = Color(0xFF693917),
    butterContainer = Color(0xFFF1E8CE),
    onButterContainer = Color(0xFF574212),
)

internal val DarkPastelTones = PastelTones(
    peachContainer = Color(0xFF382B24),
    onPeachContainer = Color(0xFFF5DCCB),
    butterContainer = Color(0xFF353023),
    onButterContainer = Color(0xFFF0E6C8),
)

val LocalPastelTones = staticCompositionLocalOf { LightPastelTones }

// Terang: Soft Lavender-Stone — Editorial Minim Outline (#F4F3F8 kanvas, #FFFFFF kartu, #57516E aksen lavender-stone).
internal val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF57516E),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE2DFEC),
    onPrimaryContainer = Color(0xFF363147),
    secondary = Color(0xFF1B7A68),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6EFE7),
    onSecondaryContainer = Color(0xFF0F483D),
    tertiary = Color(0xFF4B5E78),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFDAE7F6),
    onTertiaryContainer = Color(0xFF1B3554),
    error = Color(0xFFBC3B52),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF4DCE2),
    onErrorContainer = Color(0xFF701D2E),
    background = Color(0xFFF4F3F8),
    onBackground = Color(0xFF18171F),
    surface = Color(0xFFF4F3F8),
    onSurface = Color(0xFF18171F),
    surfaceVariant = Color(0xFFE5E2EE),
    onSurfaceVariant = Color(0xFF5D5A6B),
    outline = Color(0xFF8A8699),
    outlineVariant = Color(0xFFE0DCEB),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFECEAF3),
    surfaceContainer = Color(0xFFE5E2EE),
    surfaceContainerHigh = Color(0xFFDCD8E7),
    surfaceContainerHighest = Color(0xFFD1CCE0),
)

// Gelap: Soft Lavender-Stone — Deep Charcoal (#16151C kanvas, #201F28 kartu, #C7C1D9 aksen lavender-stone).
internal val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFC7C1D9),
    onPrimary = Color(0xFF1C1A24),
    primaryContainer = Color(0xFF2E2C3A),
    onPrimaryContainer = Color(0xFFE6E3F0),
    secondary = Color(0xFF5ED3C3),
    onSecondary = Color(0xFF092925),
    secondaryContainer = Color(0xFF193430),
    onSecondaryContainer = Color(0xFFC7F2EA),
    tertiary = Color(0xFFA7B8D4),
    onTertiary = Color(0xFF152033),
    tertiaryContainer = Color(0xFF222B3B),
    onTertiaryContainer = Color(0xFFDEE9FA),
    error = Color(0xFFF08A9B),
    onError = Color(0xFF42121B),
    errorContainer = Color(0xFF3B222A),
    onErrorContainer = Color(0xFFFFDCE2),
    background = Color(0xFF16151C),
    onBackground = Color(0xFFECEBF4),
    surface = Color(0xFF16151C),
    onSurface = Color(0xFFECEBF4),
    surfaceVariant = Color(0xFF282733),
    onSurfaceVariant = Color(0xFFA29FB2),
    outline = Color(0xFF69657A),
    outlineVariant = Color(0xFF312F3D),
    surfaceContainerLowest = Color(0xFF1B1A22),
    surfaceContainerLow = Color(0xFF201F28),
    surfaceContainer = Color(0xFF282733),
    surfaceContainerHigh = Color(0xFF32303F),
    surfaceContainerHighest = Color(0xFF3D3B4D),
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
    val pastels = if (dark) DarkPastelTones else LightPastelTones
    CompositionLocalProvider(LocalMoneyColors provides money, LocalPastelTones provides pastels) {
        MaterialTheme(
            colorScheme = scheme,
            typography = XenonTypography,
            shapes = XenonShapes,
            content = content,
        )
    }
}
