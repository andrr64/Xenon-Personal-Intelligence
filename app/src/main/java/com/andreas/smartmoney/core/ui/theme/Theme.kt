package com.andreas.smartmoney.core.ui.theme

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
import com.andreas.smartmoney.domain.model.ThemeMode

/** Warna uang: pemasukan hijau mint, pengeluaran merah muda tua. Selalu disertai tanda (+/−) agar tidak bergantung pada warna. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF26805F), expense = Color(0xFFC2475F)) }

// Palet pastel: lavender (utama), mint, peach, dan mawar. Latar hampir putih dengan semburat lavender;
// kartu putih bersih tanpa bayangan. Kontainer pastel dipakai untuk penekanan, bukan warna jenuh.
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF5B5BBE),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFE4E2FF),
    onPrimaryContainer = Color(0xFF2A2A6B),
    secondary = Color(0xFF3F7F6B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFD6F3E6),
    onSecondaryContainer = Color(0xFF17443A),
    tertiary = Color(0xFFA8613F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFFE2D2),
    onTertiaryContainer = Color(0xFF5A2A14),
    error = Color(0xFFC0485E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDDE3),
    onErrorContainer = Color(0xFF5B1424),
    background = Color(0xFFFAF8FF),
    onBackground = Color(0xFF2B2A3A),
    surface = Color(0xFFFAF8FF),
    onSurface = Color(0xFF2B2A3A),
    surfaceVariant = Color(0xFFEBE7F5),
    onSurfaceVariant = Color(0xFF625F73),
    outline = Color(0xFF8D8A9E),
    outlineVariant = Color(0xFFE3DFEE),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF5F2FC),
    surfaceContainer = Color(0xFFF0ECF9),
    surfaceContainerHigh = Color(0xFFEBE7F5),
    surfaceContainerHighest = Color(0xFFE5E1F0),
)

// Mode gelap: pastel yang diredam di atas ungu-arang. Kartu sedikit lebih terang dari latar.
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFB8B6FF),
    onPrimary = Color(0xFF25235E),
    primaryContainer = Color(0xFF3A3977),
    onPrimaryContainer = Color(0xFFE4E2FF),
    secondary = Color(0xFFA5DCC6),
    onSecondary = Color(0xFF10382D),
    secondaryContainer = Color(0xFF2A5143),
    onSecondaryContainer = Color(0xFFD6F3E6),
    tertiary = Color(0xFFFFB895),
    onTertiary = Color(0xFF4A200C),
    tertiaryContainer = Color(0xFF6B3A22),
    onTertiaryContainer = Color(0xFFFFE2D2),
    error = Color(0xFFFFB1BF),
    onError = Color(0xFF561325),
    errorContainer = Color(0xFF7A2A3D),
    onErrorContainer = Color(0xFFFFDDE3),
    background = Color(0xFF16151D),
    onBackground = Color(0xFFE6E3F1),
    surface = Color(0xFF16151D),
    onSurface = Color(0xFFE6E3F1),
    surfaceVariant = Color(0xFF3B3A48),
    onSurfaceVariant = Color(0xFFC6C2D6),
    outline = Color(0xFF928FA3),
    outlineVariant = Color(0xFF3B3A48),
    surfaceContainerLowest = Color(0xFF1F1E28),
    surfaceContainerLow = Color(0xFF232230),
    surfaceContainer = Color(0xFF272634),
    surfaceContainerHigh = Color(0xFF2E2D3B),
    surfaceContainerHighest = Color(0xFF363544),
)

/**
 * Identitas visual tetap pastel (tanpa dynamic color) supaya tampilan sama di semua ponsel.
 * Mode gelap mengikuti sistem.
 */
@Composable
fun SmartMoneyTheme(themeMode: ThemeMode = ThemeMode.SYSTEM, content: @Composable () -> Unit) {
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
        MoneyColors(income = Color(0xFF26805F), expense = Color(0xFFC2475F))
    }
    CompositionLocalProvider(LocalMoneyColors provides money) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = SmartMoneyTypography,
            shapes = SmartMoneyShapes,
            content = content,
        )
    }
}
