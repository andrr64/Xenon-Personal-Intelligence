package com.andreas.smartmoney.core.ui.components

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.vector.ImageVector

/**
 * Baris untuk membuka layar lain: ikon berlatar di kiri, judul (dan subjudul bila ada), lalu panah di kanan.
 * Dipakai bersama oleh beranda dan pengaturan agar baris navigasi tampil sama di mana pun.
 */
@Composable
fun NavRow(
    title: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    subtitle: String? = null,
) {
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        leading = { IconBadge(icon, tone) },
        trailing = { Chevron() },
    )
}
