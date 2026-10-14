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

/** Warna uang: pemasukan hijau, pengeluaran merah bata. Selalu disertai tanda (+/−) agar tidak bergantung pada warna. */
@Immutable
data class MoneyColors(val income: Color, val expense: Color)

/** Warna "uang kertas": kartu bertinta tua dengan cetakan guilloche. Sama di mode terang dan gelap. */
@Immutable
data class BanknoteColors(
    val surface: Color,
    val onSurface: Color,
    val line: Color,
    val income: Color,
    val expense: Color,
)

val LocalMoneyColors = staticCompositionLocalOf { MoneyColors(income = Color(0xFF1F7A4D), expense = Color(0xFFB5402F)) }

val LocalBanknote = staticCompositionLocalOf {
    BanknoteColors(
        surface = Color(0xFF173A66),
        onSurface = Color(0xFFF2F6FC),
        line = Color.White,
        income = Color(0xFF8FE0AE),
        expense = Color(0xFFFFAB9B),
    )
}

// Tinta biru (utama), kertas dingin (latar), cap emas (satu-satunya aksen, hanya untuk aksi utama).
private val LightScheme: ColorScheme = lightColorScheme(
    primary = Color(0xFF173A66),
    onPrimary = Color(0xFFFFFFFF),
    primaryContainer = Color(0xFFD8E4F7),
    onPrimaryContainer = Color(0xFF0A2142),
    secondary = Color(0xFF4A5D78),
    onSecondary = Color(0xFFFFFFFF),
    secondaryContainer = Color(0xFFDCE4F0),
    onSecondaryContainer = Color(0xFF16233A),
    tertiary = Color(0xFFC58A1E),
    onTertiary = Color(0xFF2A1B00),
    tertiaryContainer = Color(0xFFFFDEA8),
    onTertiaryContainer = Color(0xFF3A2600),
    error = Color(0xFFB5402F),
    onError = Color(0xFFFFFFFF),
    errorContainer = Color(0xFFFFDAD3),
    onErrorContainer = Color(0xFF410A02),
    background = Color(0xFFF0F3F5),
    onBackground = Color(0xFF162033),
    surface = Color(0xFFF0F3F5),
    onSurface = Color(0xFF162033),
    surfaceVariant = Color(0xFFDDE3EA),
    onSurfaceVariant = Color(0xFF424B59),
    outline = Color(0xFF737C8A),
    outlineVariant = Color(0xFFC4CCD6),
    surfaceContainerLowest = Color(0xFFFFFFFF),
    surfaceContainerLow = Color(0xFFF6F8FA),
    surfaceContainer = Color(0xFFEAEEF2),
    surfaceContainerHigh = Color(0xFFE4E9EE),
    surfaceContainerHighest = Color(0xFFDEE4EA),
)

private val DarkScheme: ColorScheme = darkColorScheme(
    primary = Color(0xFF9DB9E8),
    onPrimary = Color(0xFF0B2347),
    primaryContainer = Color(0xFF244A7E),
    onPrimaryContainer = Color(0xFFD8E4F7),
    secondary = Color(0xFFB4C4DC),
    onSecondary = Color(0xFF1E2E45),
    secondaryContainer = Color(0xFF34455E),
    onSecondaryContainer = Color(0xFFDCE4F0),
    tertiary = Color(0xFFE0B25A),
    onTertiary = Color(0xFF3A2600),
    tertiaryContainer = Color(0xFF5A3E00),
    onTertiaryContainer = Color(0xFFFFDEA8),
    error = Color(0xFFFFB4A6),
    onError = Color(0xFF601104),
    errorContainer = Color(0xFF8B2415),
    onErrorContainer = Color(0xFFFFDAD3),
    background = Color(0xFF0D141F),
    onBackground = Color(0xFFE1E6EE),
    surface = Color(0xFF0D141F),
    onSurface = Color(0xFFE1E6EE),
    surfaceVariant = Color(0xFF3B4452),
    onSurfaceVariant = Color(0xFFC0C8D4),
    outline = Color(0xFF8B94A2),
    outlineVariant = Color(0xFF3B4452),
    surfaceContainerLowest = Color(0xFF080E17),
    surfaceContainerLow = Color(0xFF121A26),
    surfaceContainer = Color(0xFF16202D),
    surfaceContainerHigh = Color(0xFF1C2736),
    surfaceContainerHighest = Color(0xFF243042),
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
        MoneyColors(income = Color(0xFF6FD29B), expense = Color(0xFFFF9C8A))
    } else {
        MoneyColors(income = Color(0xFF1F7A4D), expense = Color(0xFFB5402F))
    }
    val banknote = BanknoteColors(
        surface = if (dark) Color(0xFF1D467D) else Color(0xFF173A66),
        onSurface = Color(0xFFF2F6FC),
        line = Color.White,
        income = Color(0xFF8FE0AE),
        expense = Color(0xFFFFAB9B),
    )
    CompositionLocalProvider(LocalMoneyColors provides money, LocalBanknote provides banknote) {
        MaterialTheme(
            colorScheme = if (dark) DarkScheme else LightScheme,
            typography = SmartMoneyTypography,
            shapes = SmartMoneyShapes,
            content = content,
        )
    }
}
