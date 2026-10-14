package com.andreas.smartmoney.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

// Serif untuk judul dan angka besar (nuansa numeral uang); sans untuk isi.
// Memakai keluarga huruf sistem: aplikasi ini offline-first, tidak mengunduh font.
private val Serif = FontFamily.Serif
private val Sans = FontFamily.SansSerif

private const val TABULAR = "tnum"

private val base = Typography()

val SmartMoneyTypography = Typography(
    displayLarge = base.displayLarge.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 44.sp, lineHeight = 52.sp, letterSpacing = (-0.5).sp, fontFeatureSettings = TABULAR),
    displayMedium = base.displayMedium.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 38.sp, lineHeight = 46.sp, letterSpacing = (-0.4).sp, fontFeatureSettings = TABULAR),
    displaySmall = base.displaySmall.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 32.sp, lineHeight = 40.sp, letterSpacing = (-0.3).sp, fontFeatureSettings = TABULAR),
    headlineLarge = base.headlineLarge.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 30.sp, lineHeight = 38.sp),
    headlineMedium = base.headlineMedium.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 26.sp, lineHeight = 34.sp),
    headlineSmall = base.headlineSmall.copy(fontFamily = Serif, fontWeight = FontWeight.Medium, fontSize = 22.sp, lineHeight = 30.sp),
    titleLarge = base.titleLarge.copy(fontFamily = Serif, fontWeight = FontWeight.SemiBold, fontSize = 20.sp, lineHeight = 28.sp),
    titleMedium = base.titleMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 16.sp, lineHeight = 22.sp, fontFeatureSettings = TABULAR),
    titleSmall = base.titleSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp, lineHeight = 20.sp, fontFeatureSettings = TABULAR),
    bodyLarge = base.bodyLarge.copy(fontFamily = Sans, lineHeight = 24.sp, fontFeatureSettings = TABULAR),
    bodyMedium = base.bodyMedium.copy(fontFamily = Sans, lineHeight = 20.sp, fontFeatureSettings = TABULAR),
    bodySmall = base.bodySmall.copy(fontFamily = Sans, lineHeight = 16.sp, fontFeatureSettings = TABULAR),
    labelLarge = base.labelLarge.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 14.sp),
    labelMedium = base.labelMedium.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 12.sp),
    labelSmall = base.labelSmall.copy(fontFamily = Sans, fontWeight = FontWeight.Medium, fontSize = 11.sp),
)

/** Gaya angka besar di kartu uang. */
val BanknoteAmountStyle = TextStyle(
    fontFamily = Serif,
    fontWeight = FontWeight.Medium,
    fontSize = 36.sp,
    lineHeight = 44.sp,
    letterSpacing = (-0.5).sp,
    fontFeatureSettings = TABULAR,
)

// Radius sengaja dibedakan per tingkat; kartu uang memakai extraLarge.
val SmartMoneyShapes = Shapes(
    extraSmall = RoundedCornerShape(6.dp),
    small = RoundedCornerShape(10.dp),
    medium = RoundedCornerShape(14.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(28.dp),
)
