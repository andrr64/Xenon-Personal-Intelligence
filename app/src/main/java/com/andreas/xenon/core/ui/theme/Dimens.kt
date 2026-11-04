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

/** Lencana ikon berbentuk squircle proporsional sesuai ukurannya. */
fun BadgeSize.shape(): RoundedCornerShape = when (this) {
    BadgeSize.XSmall -> RoundedCornerShape(8.dp)
    BadgeSize.Small -> RoundedCornerShape(10.dp)
    BadgeSize.Medium -> RoundedCornerShape(12.dp)
    BadgeSize.Large -> RoundedCornerShape(16.dp)
    BadgeSize.Hero -> RoundedCornerShape(26.dp)
}

/** Benar bila skema yang aktif adalah skema terang. */
val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/**
 * Permukaan yang "terangkat" dari latar sekitarnya: putih di mode terang, lebih terang dari kartu di mode gelap.
 * Dipakai untuk segmen terpilih dan kontrol di atas track.
 */
val ColorScheme.raised: Color get() = if (isLight) surfaceContainerLowest else surfaceContainerHighest

/**
 * Latar kepala kartu saldo: sage/pastel di mode terang, abu gelap di mode gelap.
 * Pasangannya [onLedgerHead].
 */
val ColorScheme.ledgerHead: Color get() = if (isLight) primaryContainer else surfaceContainer

/** Warna teks dan ikon di atas [ledgerHead]. */
val ColorScheme.onLedgerHead: Color get() = if (isLight) onPrimaryContainer else onSurface

/**
 * Gradien lembut untuk kartu Hero (BalanceHero) dan layar Intro:
 * - Light: Pastel Sky (#DCE7FF) → Pastel Lavender (#EADFF8) → Pastel Blossom (#FFE0EA)
 * - Dark: Deep Indigo (#182238) → Obsidian Violet (#221A36) → Dark Surface (#14161D)
 */
val ColorScheme.heroBrush: Brush
    get() = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFFDCE7FF), Color(0xFFEADFF8), Color(0xFFFFE0EA)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF182238), Color(0xFF221A36), Color(0xFF14161D)))
    }

/**
 * Ambient glow di bagian bawah layar Chat ala Gemini Mobile:
 * - Light: semburat pastel biru-lavender lembut
 * - Dark: semburat indigo-violet di atas hitam OLED
 */
val ColorScheme.geminiAmbientBrush: Brush
    get() = if (isLight) {
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x44D6E4FF), Color(0x66EADFF8)))
    } else {
        Brush.verticalGradient(listOf(Color.Transparent, Color(0x441E1B4B), Color(0x88312E81)))
    }

/**
 * Pendaran ambient aura blur di belakang HeroCard bergaya Spotify (warna identitas Xenon: ungu & tosca):
 * - Light: pendaran lembut pastel sky, lavender, dan mint
 * - Dark: pendaran lembut indigo, violet, dan tosca Xenon yang menyatu ke latar hitam OLED
 */
val ColorScheme.heroAmbientAuraBrush: Brush
    get() = if (isLight) {
        Brush.radialGradient(
            listOf(
                Color(0x38B4C8FF),
                Color(0x28D7C4F8),
                Color(0x18A7F3D0),
                Color.Transparent,
            ),
            radius = 700f,
        )
    } else {
        Brush.radialGradient(
            listOf(
                Color(0x456366F1),
                Color(0x328B5CF6),
                Color(0x2014B8A6),
                Color.Transparent,
            ),
            radius = 750f,
        )
    }

/** Cincin gradien warna-warni bergaya Instagram / Gemini untuk tombol/lencana asisten AI. */
val ColorScheme.accentRingBrush: Brush
    get() = if (isLight) {
        Brush.linearGradient(listOf(Color(0xFF6366F1), Color(0xFFEC4899), Color(0xFFF59E0B)))
    } else {
        Brush.linearGradient(listOf(Color(0xFF818CF8), Color(0xFFF472B6), Color(0xFFFBBF24)))
    }

/** Warna pil indikator aktif pada NavigationBar bawah (biru Google Play di mode gelap, pastel sky di mode terang). */
val ColorScheme.navIndicatorColor: Color
    get() = if (isLight) primaryContainer else Color(0xFF004A77)

/** Warna ikon di atas [navIndicatorColor]. */
val ColorScheme.onNavIndicatorColor: Color
    get() = if (isLight) onPrimaryContainer else Color(0xFFC2E7FF)
