package com.andreas.smartmoney.core.ui.theme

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

    /** Tombol di dalam kartu atau dialog. */
    val buttonMedium: Dp = 44.dp

    /** Tinggi minimum baris daftar. */
    val listRowMin: Dp = 64.dp

    /** Tinggi field input. */
    val field: Dp = 56.dp
}

/** Ukuran lencana ikon. Semua ikon berlatar memakai salah satu ukuran ini, tidak ada ukuran lain. */
enum class BadgeSize(val box: Dp, val icon: Dp) {
    /** Di dalam chip atau baris padat. */
    XSmall(24.dp, 14.dp),

    /** Catatan info, banner. */
    Small(32.dp, 18.dp),

    /** Baris daftar dan kepala kartu. */
    Medium(36.dp, 20.dp),

    /** Dialog dan keadaan kosong. */
    Large(48.dp, 26.dp),

    /** Identitas layar penuh (kunci, onboarding, tentang). */
    Hero(88.dp, 40.dp),
}

/** Lencana ikon berbentuk kotak dengan sudut 8 dp, sama di semua ukuran. Tidak ada lencana bulat. */
fun BadgeSize.shape(): RoundedCornerShape = RoundedCornerShape(8.dp)

/** Benar bila skema yang aktif adalah skema terang. */
val ColorScheme.isLight: Boolean get() = background.luminance() > 0.5f

/**
 * Permukaan yang "terangkat" dari latar sekitarnya: putih di mode terang, lebih terang dari kartu di mode gelap.
 * Dipakai untuk segmen terpilih dan kontrol di atas track.
 */
val ColorScheme.raised: Color get() = if (isLight) surfaceContainerLowest else surfaceContainerHighest


/**
 * Latar kepala kartu saldo: sage pastel di mode terang, abu gelap di mode gelap.
 * Pasangannya [onLedgerHead].
 */
val ColorScheme.ledgerHead: Color get() = if (isLight) primaryContainer else surfaceContainer

/** Warna teks dan ikon di atas [ledgerHead]. */
val ColorScheme.onLedgerHead: Color get() = if (isLight) onPrimaryContainer else onSurface
