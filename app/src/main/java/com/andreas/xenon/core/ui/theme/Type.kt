package com.andreas.xenon.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.material3.Typography
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.xenon.R

// Gaya tipografi ala Claude (100% offline-first, dibundel di res/font/):
// - Newsreader (tegak & miring): serif editorial untuk judul, header layar, dialog, serta balasan & rich text chat.
// - Inter: sans-serif netral presisi untuk isi, label, kontrol UI, dan nominal tabular.
@OptIn(ExperimentalTextApi::class)
val EditorialSerif = FontFamily(
    Font(R.font.newsreader, FontWeight.Normal, FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.newsreader, FontWeight.Medium, FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.newsreader, FontWeight.SemiBold, FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.newsreader, FontWeight.Bold, FontStyle.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
    Font(R.font.newsreader_italic, FontWeight.Normal, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.newsreader_italic, FontWeight.Medium, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.newsreader_italic, FontWeight.SemiBold, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.newsreader_italic, FontWeight.Bold, FontStyle.Italic, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

@OptIn(ExperimentalTextApi::class)
private val UiSans = FontFamily(
    Font(R.font.inter, FontWeight.Normal, variationSettings = FontVariation.Settings(FontVariation.weight(400))),
    Font(R.font.inter, FontWeight.Medium, variationSettings = FontVariation.Settings(FontVariation.weight(500))),
    Font(R.font.inter, FontWeight.SemiBold, variationSettings = FontVariation.Settings(FontVariation.weight(600))),
    Font(R.font.inter, FontWeight.Bold, variationSettings = FontVariation.Settings(FontVariation.weight(700))),
)

private const val TABULAR = "tnum"
private const val SERIF_TABULAR = "lnum, tnum"

private val base = Typography()

val XenonTypography = Typography(
    displayLarge = base.displayLarge.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 40.sp,
        lineHeight = 46.sp,
        letterSpacing = (-0.6).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    displayMedium = base.displayMedium.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.Medium,
        fontSize = 32.sp,
        lineHeight = 38.sp,
        letterSpacing = (-0.5).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    displaySmall = base.displaySmall.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Bold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = TABULAR,
    ),
    headlineLarge = base.headlineLarge.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 28.sp,
        lineHeight = 34.sp,
        letterSpacing = (-0.4).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    headlineMedium = base.headlineMedium.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = (-0.3).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    headlineSmall = base.headlineSmall.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 21.sp,
        lineHeight = 27.sp,
        letterSpacing = (-0.2).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    titleLarge = base.titleLarge.copy(
        fontFamily = EditorialSerif,
        fontWeight = FontWeight.SemiBold,
        fontSize = 19.sp,
        lineHeight = 25.sp,
        letterSpacing = (-0.15).sp,
        fontFeatureSettings = SERIF_TABULAR,
    ),
    titleMedium = base.titleMedium.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
        fontFeatureSettings = TABULAR,
    ),
    titleSmall = base.titleSmall.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
        fontFeatureSettings = TABULAR,
    ),
    bodyLarge = base.bodyLarge.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 16.sp,
        lineHeight = 24.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = base.bodyMedium.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = base.bodySmall.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelLarge = base.labelLarge.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = base.labelMedium.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    labelSmall = base.labelSmall.copy(
        fontFamily = UiSans,
        fontWeight = FontWeight.Medium,
        fontSize = 11.sp,
        lineHeight = 14.sp,
        letterSpacing = 0.15.sp,
    ),
)

/** Gaya angka besar di kartu saldo (Inter tabular presisi, tidak dempet). */
val BalanceAmountStyle = TextStyle(
    fontFamily = UiSans,
    fontWeight = FontWeight.SemiBold,
    fontSize = 34.sp,
    lineHeight = 40.sp,
    letterSpacing = (-0.6).sp,
    fontFeatureSettings = TABULAR,
)

/** Gaya teks balasan asisten dan rich text di layar Chat (Newsreader editorial ala Claude). */
val ChatAssistantTextStyle = TextStyle(
    fontFamily = EditorialSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 15.5.sp,
    lineHeight = 23.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = SERIF_TABULAR,
)

/** Gaya teks catatan rich text berukuran ringkas di dalam InfoNote (Newsreader editorial). */
val ChatAssistantNoteStyle = TextStyle(
    fontFamily = EditorialSerif,
    fontWeight = FontWeight.Normal,
    fontSize = 13.sp,
    lineHeight = 19.sp,
    letterSpacing = 0.sp,
    fontFeatureSettings = SERIF_TABULAR,
)

// Soft Minimalist: tangga radius lapang dan lembut (8 / 12 / 16 / 20 / 24 dp) dengan kontrol kapsul penuh.
val XenonShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(16.dp),
    large = RoundedCornerShape(20.dp),
    extraLarge = RoundedCornerShape(24.dp),
)

/** Sudut tombol, segmen, dan kontrol interaktif: kapsul penuh. */
val ControlShape = RoundedCornerShape(999.dp)

/** Sudut label status (StatusPill): kapsul penuh. */
val PillShape = RoundedCornerShape(999.dp)
