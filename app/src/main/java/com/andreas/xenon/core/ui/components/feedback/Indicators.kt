package com.andreas.xenon.core.ui.components.feedback

import androidx.annotation.DrawableRes
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.isLight

/** Ikon penanda asisten AI memakai warna aksen utama MaterialTheme tanpa gradien. */
@Composable
fun SparkleIcon(size: Dp, modifier: Modifier = Modifier) {
    Icon(
        imageVector = Icons.Rounded.AutoAwesome,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.primary,
        modifier = modifier.size(size),
    )
}

/** Batang pemakaian anggaran: latar tipis dengan bagian terpakai berwarna. */
@Composable
fun UsageProgressBar(
    fraction: Float,
    color: Color,
    modifier: Modifier = Modifier,
    height: Dp = Spacing.xs,
    trackColor: Color = MaterialTheme.colorScheme.surfaceContainerHigh,
) {
    val clamped = fraction.coerceIn(0f, 1f)
    Box(
        modifier
            .fillMaxWidth()
            .height(height)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(trackColor),
    ) {
        Box(
            Modifier
                .fillMaxWidth(clamped)
                .fillMaxHeight()
                .clip(MaterialTheme.shapes.extraSmall)
                .background(color),
        )
    }
}

/**
 * Pintasan cepat vertikal minimalis bertepi tipis sesuai gaya Soft Minimalist.
 * [tone] mewarnai latar, ikon, dan label dari palet tema; [Tone.Neutral] memakai permukaan kartu standar.
 */
@Composable
fun QuickShortcutPill(
    label: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Neutral,
) {
    val scheme = MaterialTheme.colorScheme
    val neutral = tone == Tone.Neutral
    QuickShortcutTile(
        label = label,
        onClick = onClick,
        modifier = modifier,
        tone = tone,
    ) {
        Icon(
            icon,
            contentDescription = null,
            tint = when {
                !neutral -> tone.onContainer()
                scheme.isLight -> scheme.tertiary
                else -> scheme.primary
            },
            modifier = Modifier.size(Sizes.iconShortcut),
        )
    }
}

/**
 * Pintasan cepat vertikal dengan ikon multi-warna Pure Flat 2D (tanpa tinting).
 * [tone] mewarnai latar kartu dan label dari palet tema; warna asli drawable tetap utuh di mode Terang maupun Gelap.
 */
@Composable
fun QuickShortcutPill(
    label: String,
    @DrawableRes iconRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tone: Tone = Tone.Neutral,
) {
    QuickShortcutTile(
        label = label,
        onClick = onClick,
        modifier = modifier,
        tone = tone,
    ) {
        Image(
            painter = painterResource(iconRes),
            contentDescription = null,
            modifier = Modifier.size(Sizes.iconShortcut),
        )
    }
}

@Composable
private fun QuickShortcutTile(
    label: String,
    onClick: () -> Unit,
    modifier: Modifier,
    tone: Tone,
    iconContent: @Composable () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val neutral = tone == Tone.Neutral
    Surface(
        onClick = onClick,
        shape = MaterialTheme.shapes.medium,
        color = tone.cardContainer(),
        border = BorderStroke(Sizes.borderThin, scheme.outlineVariant),
        modifier = modifier.heightIn(min = Sizes.shortcutTileMin),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = Spacing.xs, vertical = Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs, Alignment.CenterVertically),
        ) {
            iconContent()
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (neutral) scheme.onSurfaceVariant else tone.onContainer(),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}