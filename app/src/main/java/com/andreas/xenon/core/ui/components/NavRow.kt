package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.isLight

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

/**
 * Ubin persegi untuk membuka layar atau fitur: ikon berlatar di atas dan judul di bawah.
 * Dipakai di Beranda untuk pintasan fitur yang ringkas dalam tata letak kisi atau baris.
 */
@Composable
fun NavTile(
    title: String,
    icon: ImageVector,
    tone: Tone,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    badgeSize: BadgeSize = BadgeSize.Small,
) {
    val scheme = MaterialTheme.colorScheme
    val border = if (scheme.isLight) {
        BorderStroke(1.dp, tone.onContainer().copy(alpha = 0.08f))
    } else {
        BorderStroke(1.dp, tone.onContainer().copy(alpha = 0.22f))
    }
    val badgeContainer = if (scheme.isLight) {
        Color.White.copy(alpha = 0.70f)
    } else {
        Color.White.copy(alpha = 0.12f)
    }
    Surface(
        onClick = onClick,
        modifier = modifier.aspectRatio(1f),
        shape = MaterialTheme.shapes.large,
        color = tone.container(),
        border = border,
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = Spacing.xs, vertical = Spacing.sm),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            IconBadge(
                icon = icon,
                container = badgeContainer,
                content = tone.onContainer(),
                size = badgeSize,
            )
            Spacer(Modifier.height(Spacing.xs))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Medium,
                    color = tone.onContainer(),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
            }
        }
    }
}
