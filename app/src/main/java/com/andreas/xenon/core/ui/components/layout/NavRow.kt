package com.andreas.xenon.core.ui.components.layout

import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.container
import com.andreas.xenon.core.ui.components.feedback.onContainer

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
    iconTint: Color = tone.onContainer(),
) {
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        leading = { IconBadge(icon = icon, container = tone.container(), content = iconTint) },
        trailing = { Chevron() },
    )
}
