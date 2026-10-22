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

// Terang: sage pastel sebagai warna utama. Tombol dan FAB memakai primaryContainer (latar pastel, teks gelap);
// primary yang lebih pekat hanya untuk aksen teks dan ikon, karena pastel tidak terbaca di atas putih.
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF3F6B37),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD3E8C9),
    onPrimaryContainer = Color(0xFF1E3A17),
    secondary = Color(0xFF3F7F6B),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFCDEFE0),
    onSecondaryContainer = Color(0xFF17443A),
    tertiary = Color(0xFFA8613F),
    onTertiary = Color(0xFFFFFFFF),
    tertiaryContainer = Color(0xFFFBDDC6),
    onTertiaryContainer = Color(0xFF5A2A14),
    error = Color(0xFFC0485E),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFF9D3DC),
    onErrorContainer = Color(0xFF5B1424),
    background = Color(0xFFF5F7FB),
    onBackground = Color(0xFF1B2433),
    surface = Color(0xFFF5F7FB),
    onSurface = Color(0xFF1B2433),
    surfaceVariant = Color(0xFFE7EBF2),
    onSurfaceVariant = Color(0xFF5B6475),
    outline = Color(0xFF8A93A3),
    outlineVariant = Color(0xFFE2E7EF),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF0F3F8),
    surfaceContainer = Color(0xFFEAEEF4),
    surfaceContainerHigh = Color(0xFFE4E9F0),
    surfaceContainerHighest = Color(0xFFDDE3EC),
)

// Gelap netral murni: abu sangat gelap tanpa pastel. Tombol utama putih keabuan dengan teks gelap.
// Warna hijau dan merah hanya untuk teks nominal dan lencana status.
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFE4E5E8),
    onPrimary = Color(0xFF0E0F12),
    primaryContainer = Color(0xFFE4E5E8),
    onPrimaryContainer = Color(0xFF0E0F12),
    secondary = Color(0xFFA5DCC6),
    onSecondary = Color(0xFF10382D),
    secondaryContainer = Color(0xFF1D3A31),
    onSecondaryContainer = Color(0xFF86E0BC),
    tertiary = Color(0xFFF5C9A4),
    onTertiary = Color(0xFF3A2C1F),
    tertiaryContainer = Color(0xFF3A2C1F),
    onTertiaryContainer = Color(0xFFF5C9A4),
    error = Color(0xFFFFA3B4),
    onError = Color(0xFF3D2630),
    errorContainer = Color(0xFF3D2630),
    onErrorContainer = Color(0xFFFFA3B4),
    background = Color(0xFF0E0F12),
    onBackground = Color(0xFFE4E5E8),
    surface = Color(0xFF0E0F12),
    onSurface = Color(0xFFE4E5E8),
    surfaceVariant = Color(0xFF262930),
    onSurfaceVariant = Color(0xFFB4B9C2),
    outline = Color(0xFF5C616B),
    outlineVariant = Color(0xFF262930),
    surfaceContainerLowest = Color(0xFF16181C),
    surfaceContainerLow = Color(0xFF1A1C20),
    surfaceContainer = Color(0xFF1E2024),
    surfaceContainerHigh = Color(0xFF262930),
    surfaceContainerHighest = Color(0xFF2C2F35),
)

/**
 * Identitas visual tetap (tanpa dynamic color) supaya tampilan sama di semua ponsel.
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
