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

// Palet navy bank: biru navy sebagai warna utama, latar abu kebiruan yang sangat terang, kartu putih tanpa bayangan.
// Aksen mint, peach, dan mawar tetap dipakai untuk lencana dan status; navy dipakai untuk kepala kartu saldo dan aksi utama.
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF163A6B),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFDCE6F4),
    onPrimaryContainer = Color(0xFF0E2A52),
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

// Mode gelap: navy diredam di atas abu-biru gelap. Kartu sedikit lebih terang dari latar; warna utama biru muda
// supaya tetap terbaca, dan kepala kartu saldo memakai primaryContainer (navy tua).
private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFFA9C4EE),
    onPrimary = Color(0xFF0B2346),
    primaryContainer = Color(0xFF1E3A63),
    onPrimaryContainer = Color(0xFFDCE6F4),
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
    background = Color(0xFF12151B),
    onBackground = Color(0xFFE3E7EF),
    surface = Color(0xFF12151B),
    onSurface = Color(0xFFE3E7EF),
    surfaceVariant = Color(0xFF353B47),
    onSurfaceVariant = Color(0xFFC0C7D4),
    outline = Color(0xFF8D95A4),
    outlineVariant = Color(0xFF343A46),
    surfaceContainerLowest = Color(0xFF1A1E26),
    surfaceContainerLow = Color(0xFF1E232C),
    surfaceContainer = Color(0xFF232832),
    surfaceContainerHigh = Color(0xFF2A303B),
    surfaceContainerHighest = Color(0xFF333A46),
)

/**
 * Identitas visual tetap navy (tanpa dynamic color) supaya tampilan sama di semua ponsel.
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
