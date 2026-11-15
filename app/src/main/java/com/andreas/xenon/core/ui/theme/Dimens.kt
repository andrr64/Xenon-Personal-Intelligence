package com.andreas.xenon.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Skala jarak tunggal untuk seluruh aplikasi (kelipatan 4 dp). Layar tidak boleh memakai angka lepas
 * selain dari sini, supaya ritme vertikal dan tepi kiri-kanan selalu sama.
 */
object Spacing {
    val xxs: Dp = 2.dp
    val xs: Dp = 4.dp
    val sm: Dp = 8.dp
    val md: Dp = 12.dp
    val lg: Dp = 16.dp
    val xl: Dp = 20.dp
    val xxl: Dp = 24.dp
    val xxxl: Dp = 32.dp

    /** Tepi kiri-kanan kartu terhadap layar. */
    val gutter: Dp = 16.dp

    /** Tepi kiri-kanan teks lepas (judul bagian, catatan) agar sejajar dengan isi kartu. */
    val textGutter: Dp = 20.dp

    /** Isi kartu. */
    val cardPadding: Dp = 20.dp

    /** Ruang bawah daftar agar FAB tidak menutupi baris terakhir. */
    val fabClearance: Dp = 96.dp
}

/** Ukuran komponen yang dipakai berulang. */
object Sizes {
    /** Tombol aksi utama selebar layar (Simpan, Buka, Selesai). */
    val buttonLarge: Dp = 52.dp

    /** Tombol di dalam kartu atau dialog. */
    val buttonMedium: Dp = 44.dp

    /** Tinggi minimum baris daftar. */
    val listRowMin: Dp = 64.dp

    /** Tinggi field input. */
    val field: Dp = 56.dp
}

/** Ukuran lencana ikon bergaya squircle Google Play. */
enum class BadgeSize(val box: Dp, val icon: Dp) {
    /** Di dalam chip atau baris padat. */
    XSmall(24.dp, 14.dp),

    /** Catatan info, banner. */
    Small(32.dp, 18.dp),

    /** Baris daftar dan kepala kartu. */
    Medium(40.dp, 20.dp),

    /** Dialog dan keadaan kosong. */
    Large(48.dp, 24.dp),

    /** Identitas layar penuh (kunci, onboarding, tentang). */
    Hero(88.dp, 40.dp),
}

/** Lencana ikon berbentuk squircle halus proporsional sesuai ukurannya. */
fun BadgeSize.shape(): RoundedCornerShape = when (this) {
    BadgeSize.XSmall -> RoundedCornerShape(8.dp)
    BadgeSize.Small -> RoundedCornerShape(12.dp)
    BadgeSize.Medium -> RoundedCornerShape(14.dp)
    BadgeSize.Large -> RoundedCornerShape(18.dp)
    BadgeSize.Hero -> RoundedCornerShape(28.dp)
}

/** Benar bila skema yang aktif adalah skema terang. */
val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/**
 * Permukaan yang "terangkat" dari latar sekitarnya: putih di mode terang, lebih terang dari track di mode gelap.
 * Dipakai untuk segmen terpilih dan kontrol di atas track.
 */
val ColorScheme.raised: Color get() = if (isLight) surfaceContainerLowest else surfaceContainerHighest

/**
 * Latar kepala kartu saldo: tonal biru lembut di mode terang, slate arang di mode gelap.
 * Pasangannya [onLedgerHead].
 */
val ColorScheme.ledgerHead: Color get() = if (isLight) primaryContainer else surfaceContainerHigh

/** Warna teks dan ikon di atas [ledgerHead]. */
val ColorScheme.onLedgerHead: Color get() = if (isLight) onPrimaryContainer else onSurface

/**
 * Gradien lembut untuk kartu Hero (BalanceHero) bergaya Google Gemini Canvas:
 * - Light: Gemini Ice Sky (#EDF3FF) → Cool Blue (#E5EEFE) → Soft Iris (#F0E9FE)
 * - Dark: Gemini Night Blue (#1B2335) → Deep Slate Violet (#211F2E) → Charcoal (#1C1D21)
 */
val ColorScheme.heroBrush: Brush
    get() = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFFEDF3FF), Color(0xFFE5EEFE), Color(0xFFF0E9FE)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF1B2335), Color(0xFF211F2E), Color(0xFF1C1D21)))
    }

/**
 * Gradien khas Google Gemini Sparkle (Biru → Indigo/Violet → Coral Rose) untuk ikon AI,
 * avatar asisten, dan aksen hero.
 */
val ColorScheme.geminiSparkleBrush: Brush
    get() = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFF4285F4), Color(0xFF7B6EF6), Color(0xFFD96570)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF8AB4F8), Color(0xFFA68AF9), Color(0xFFE88B98)))
    }

/**
 * Ambient glow lembut di bagian bawah layar Chat ala Gemini Mobile:
 * - Light: semburat sangat halus biru-violet di atas putih
 * - Dark: semburat deep blue-violet halus di atas arang #131314
 */
val ColorScheme.geminiAmbientBrush: Brush
    get() = if (isLight) {
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x2AD3E3FD), Color(0x4CECE4FF)))
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x331B355C), Color(0x55241E3E)))
    }

/**
 * Pendaran ambient aura lembut di layar sambutan & hero bergaya Gemini:
 */
val ColorScheme.heroAmbientAuraBrush: Brush
    get() = if (isLight) {
        Brush.radialGradient(
            listOf(
                Color(0x40A8C7FA),
                Color(0x28C4B5FD),
                Color(0x18F9A8D4),
                Color.Transparent,
            ),
            radius = 750f,
        )
    } else {
        Brush.radialGradient(
            listOf(
                Color(0x3D4285F4),
                Color(0x2B9B72CB),
                Color(0x18D96570),
                Color.Transparent,
            ),
            radius = 800f,
        )
    }

/** Cincin gradien aksen multi-warna ala Gemini untuk tombol/lencana asisten AI. */
val ColorScheme.accentRingBrush: Brush get() = geminiSparkleBrush

/** Warna pil indikator aktif pada NavigationBar bawah (menyelaraskan primaryContainer/onPrimaryContainer). */
val ColorScheme.navIndicatorColor: Color
    get() = primaryContainer

/** Warna ikon di atas [navIndicatorColor]. */
val ColorScheme.onNavIndicatorColor: Color
    get() = onPrimaryContainer
