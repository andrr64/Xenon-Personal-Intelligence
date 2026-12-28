package com.andreas.xenon.core.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ColorScheme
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

    /** Tombol di dalam kartu atau dialog (minimal 44 dp untuk target sentuh). */
    val buttonMedium: Dp = 44.dp

    /** Tinggi minimum baris daftar. */
    val listRowMin: Dp = 64.dp

    /** Tinggi field input. */
    val field: Dp = 56.dp

    /** Tebal garis tepi tipis kartu dan pembatas. */
    val borderThin: Dp = 1.dp

    /** Tinggi minimum ubin pintasan cepat vertikal di beranda. */
    val shortcutTileMin: Dp = 72.dp

    /** Ukuran ikon ekstra kecil untuk badge status dan chip filter. */
    val iconXSmall: Dp = 16.dp

    /** Ukuran ikon kecil pada chip, pintasan cepat, dan baris ringkas. */
    val iconSmall: Dp = 18.dp

    /** Ukuran ikon standar di bubble, chevron, dan tombol aksi. */
    val iconMedium: Dp = 20.dp

    /** Ukuran ikon pada ubin pintasan cepat vertikal di beranda (selaras grid 24×24 dp XenonIcons). */
    val iconShortcut: Dp = 24.dp

    /** Ukuran ikon besar untuk pengantar layar kosong AI. */
    val iconLarge: Dp = 36.dp

    /** Tebal garis cincin pilihan aktif (opsi warna, ikon, kartu terpilih). */
    val selectionBorder: Dp = 2.dp

    /** Tebal indikator progress melingkar kecil. */
    val spinnerStroke: Dp = 2.dp

    /** Tinggi maksimum kisi pemilihan ikon kategori di bottom sheet. */
    val iconGridHeight: Dp = 232.dp

    /** Tinggi grafik batang kecil (mis. kolom kuartal). */
    val chartSmall: Dp = 88.dp

    /** Tinggi grafik batang sedang (mis. kolom bulan). */
    val chartMedium: Dp = 96.dp

    /** Tinggi grafik batang besar (mis. arus kas berjangka). */
    val chartLarge: Dp = 200.dp

    /** Tinggi grafik batang default (`BarChart`). */
    val chartBar: Dp = 180.dp

    /** Tinggi grafik jatuh tempo hutang 12 bulan. */
    val chartHutang: Dp = 160.dp

    /** Tinggi grafik batang tahunan di beranda. */
    val chartDashboard: Dp = 150.dp

    /** Lebar kolom input nominal pada split multi-kategori. */
    val splitFieldWidth: Dp = 140.dp

    /** Ukuran titik indikator halaman onboarding. */
    val pagerDot: Dp = 8.dp
    val pagerDotActive: Dp = 24.dp

    /** Lebar panel laci navigasi samping. */
    val drawerWidth: Dp = 320.dp

    /** Ambang jarak geser horizontal untuk berpindah tab utama. */
    val swipeThreshold: Dp = 80.dp

    /** Elevasi datar untuk bilah navigasi tonal. */
    val elevationNone: Dp = 0.dp

    /** Diameter grafik donat. */
    val donutSize: Dp = 144.dp

    /** Ukuran titik legenda grafik. */
    val legendDotSmall: Dp = 8.dp
    val legendDotMedium: Dp = 10.dp
}

/** Ukuran lencana ikon bulat. */
enum class BadgeSize(val box: Dp, val icon: Dp) {
    /** Di dalam chip atau baris padat. */
    XSmall(24.dp, 14.dp),

    /** Catatan info, banner. */
    Small(32.dp, 18.dp),

    /** Baris daftar dan kepala kartu. */
    Medium(40.dp, 20.dp),

    /** Dialog dan keadaan kosong. */
    Large(48.dp, 24.dp),

    /** Kartu keadaan kosong yang lapang di dalam layar. */
    XLarge(64.dp, 32.dp),

    /** Identitas layar penuh (kunci, onboarding, tentang). */
    Hero(80.dp, 36.dp),
}

/** Lencana ikon bulat penuh sesuai gaya Soft Minimalist. */
fun BadgeSize.shape(): RoundedCornerShape = RoundedCornerShape(50)

/** Benar bila skema yang aktif adalah skema terang. */
val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/**
 * Permukaan kartu utama: kertas putih bersih di atas kanvas soft lavender-paper (#F4F3F8) di mode terang,
 * deep lavender-charcoal terangkat (#201F28) di atas kanvas (#16151C) di mode gelap.
 */
val ColorScheme.cardSurface: Color get() = if (isLight) surfaceContainerLowest else surfaceContainerLow

/**
 * Permukaan yang "terangkat" dari latar sekitarnya: putih di mode terang, lebih terang dari track di mode gelap.
 * Dipakai untuk segmen terpilih dan kontrol di atas track.
 */
val ColorScheme.raised: Color get() = if (isLight) surfaceContainerLowest else surfaceContainerHighest

/**
 * Latar kepala kartu saldo: soft lavender-stone (#E5E2EE) di mode terang, (#282733) di mode gelap.
 * Pasangannya [onLedgerHead].
 */
val ColorScheme.ledgerHead: Color get() = surfaceContainer

/** Warna teks dan ikon di atas [ledgerHead]. */
val ColorScheme.onLedgerHead: Color get() = onSurface

/** Warna indikator aktif pada NavigationBar bawah (kapsul lavender lembut). */
val ColorScheme.navIndicatorColor: Color get() = primaryContainer

/** Warna ikon di atas [navIndicatorColor]. */
val ColorScheme.onNavIndicatorColor: Color get() = onPrimaryContainer
