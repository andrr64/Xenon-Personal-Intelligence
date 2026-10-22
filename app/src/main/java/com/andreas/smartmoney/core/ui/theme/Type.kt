package com.andreas.smartmoney.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Satu keluarga sans-serif untuk semuanya; hierarki dibangun dari ukuran dan bobot, bukan dari ganti huruf.
// Memakai keluarga huruf sistem: aplikasi ini offline-first, tidak mengunduh font.
private val Sans = FontFamily.SansSerif

private const val TABULAR = "tnum"

private val base = Typography()

val SmartMoneyTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 44.sp, lineHeight = 52.sp, letterSpacing = (-1).sp, fontFeatureSettings = TABULAR),
    displayMedium = base.displayMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 36.sp, lineHeight = 44.sp, letterSpacing = (-0.8).sp, fontFeatureSettings = TABULAR),
    displaySmall = base.displaySmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.6).sp, fontFeatureSettings = TABULAR),
    headlineLarge = base.headlineLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 30.sp, lineHeight = 38.sp, letterSpacing = (-0.4).sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 26.sp, lineHeight = 34.sp, letterSpacing = (-0.3).sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 22.sp, lineHeight = 30.sp, letterSpacing = (-0.2).sp),
    titleLarge = base.titleLarge.copy(fontFamily = Sans, fontWeight = FontWeight.SemiBold, fontSize = 19.sp, lineHeight = 26.sp, letterSpacing = (-0.1).sp),
    titleMedium = base.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = TABULAR),
    titleSmall = base.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 13.sp, lineHeight = 18.sp, letterSpacing = 0.2.sp, fontFeatureSettings = TABULAR),
    bodyLarge = base.bodyLarge.copy(fontFamily = Sans, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
    bodyMedium = base.bodyMedium.copy(fontFamily = Sans, lineHeight = 20.sp, fontFeatureSettings = TABULAR),
    bodySmall = base.bodySmall.copy(fontFamily = Sans, lineHeight = 16.sp, fontFeatureSettings = TABULAR),
    labelLarge = base.labelLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

/** Gaya angka besar di kartu saldo. */
val BalanceAmountStyle = TextStyle(
    fontFamily = Sans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 36.sp,
    lineHeight = 44.sp,
    letterSpacing = (-0.8).sp,
    fontFeatureSettings = TABULAR,
)

// Sudut kecil dan tegas. Kartu 12 dp, dialog dan kartu saldo 16 dp. Tidak ada bentuk bulat penuh.
val SmartMoneyShapes = Shapes(
    extraSmall = RoundedCornerShape(4.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(10.dp),
    large = RoundedCornerShape(12.dp),
    extraLarge = RoundedCornerShape(16.dp),
)

/** Sudut tombol, chip, dan wadah segmen. */
val ControlShape = RoundedCornerShape(8.dp)

/** Sudut pil keterangan (StatusPill): persegi panjang membulat, bukan kapsul penuh. */
val PillShape = RoundedCornerShape(6.dp)
