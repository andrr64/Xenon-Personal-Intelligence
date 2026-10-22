package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.FlowRowScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.PillShape
import com.andreas.smartmoney.core.ui.theme.Sizes
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.isLight
import com.andreas.smartmoney.domain.model.TxType

/**
 * Kartu dasar: latar putih lembut, sudut besar, tanpa bayangan. Isi diberi padding standar dan jarak antar
 * elemen yang sama. Untuk kartu berisi baris daftar (tanpa padding), pakai [ListCard].
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    contentPadding: PaddingValues = PaddingValues(Spacing.cardPadding),
    spacing: Dp = Spacing.lg,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    val shape = MaterialTheme.shapes.large
    val color = MaterialTheme.colorScheme.surfaceContainerLowest
    val inner: @Composable () -> Unit = {
        Column(Modifier.padding(contentPadding), verticalArrangement = Arrangement.spacedBy(spacing), content = content)
    }
    if (onClick != null) {
        Surface(onClick = onClick, modifier = modifier.fillMaxWidth(), shape = shape, color = color, content = inner)
    } else {
        Surface(modifier = modifier.fillMaxWidth(), shape = shape, color = color, content = inner)
    }
}

/** Kartu pembungkus baris-baris [ListRow]. Baris sudah punya padding sendiri, jadi kartu ini tanpa padding. */
@Composable
fun ListCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerLowest,
    ) {
        Column(Modifier.padding(vertical = Spacing.sm), content = content)
    }
}

/** Garis pemisah tipis di dalam [ListCard], menjorok sejajar teks (setelah lencana ikon). */
@Composable
fun ListDivider(modifier: Modifier = Modifier, inset: Boolean = true) {
    HorizontalDivider(
        modifier = modifier.padding(start = if (inset) Spacing.lg + BadgeSize.Medium.box + Spacing.md + Spacing.xxs else Spacing.lg, end = Spacing.lg),
        thickness = 1.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
    )
}

/**
 * Kartu bertopik bergaya pernyataan rekening: kepala abu tipis berisi lencana ikon, judul, subjudul, dan elemen
 * kanan opsional ([trailing], mis. [StatusPill]), lalu badan putih berisi [content].
 * Tanpa [content], kartu hanya berisi kepalanya di atas latar putih.
 */
@Composable
fun SectionCard(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    icon: ImageVector? = null,
    tone: Tone = Tone.Lavender,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    content: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxWidth(), shape = MaterialTheme.shapes.large, color = scheme.surfaceContainerLowest) {
        Column {
            Row(
                Modifier
                    .fillMaxWidth()
                    .then(if (content != null) Modifier.background(scheme.surfaceContainerLow) else Modifier)
                    .padding(horizontal = Spacing.xl, vertical = if (content != null) Spacing.md else Spacing.xl),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                if (icon != null) IconBadge(icon, tone, size = if (content != null) BadgeSize.Small else BadgeSize.Medium)
                Column(Modifier.weight(1f)) {
                    Text(
                        title,
                        style = if (icon != null) MaterialTheme.typography.titleMedium else MaterialTheme.typography.titleSmall,
                        color = if (icon != null) scheme.onSurface else scheme.onSurfaceVariant,
                    )
                    subtitle?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = scheme.onSurfaceVariant)
                    }
                }
                trailing?.invoke(this)
            }
            if (content != null) {
                Column(
                    Modifier.padding(Spacing.cardPadding),
                    verticalArrangement = Arrangement.spacedBy(Spacing.lg),
                    content = content,
                )
            }
        }
    }
}

/**
 * Baris daftar standar: [leading] (biasanya lencana ikon), judul + subjudul, dan [trailing].
 * Tinggi minimum, padding, dan jarak sama di semua daftar (transaksi, wallet, kategori, pengaturan).
 */
@Composable
fun ListRow(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    leading: (@Composable () -> Unit)? = null,
    trailing: (@Composable RowScope.() -> Unit)? = null,
    onClick: (() -> Unit)? = null,
    enabled: Boolean = true,
    role: Role? = null,
    titleColor: Color = Color.Unspecified,
    subtitleContent: (@Composable () -> Unit)? = null,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(enabled = enabled, role = role, onClick = onClick) else Modifier)
            .heightIn(min = Sizes.listRowMin)
            .padding(horizontal = Spacing.lg, vertical = Spacing.md)
            .then(if (enabled) Modifier else Modifier.alpha(0.5f)),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs),
    ) {
        leading?.invoke()
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
            Text(
                title,
                style = MaterialTheme.typography.titleMedium,
                color = titleColor,
            )
            when {
                subtitleContent != null -> subtitleContent()
                subtitle != null -> Text(
                    subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        trailing?.invoke(this)
    }
}

/** Panah kanan untuk baris yang membuka layar lain. */
@Composable
fun Chevron() {
    Icon(
        Icons.AutoMirrored.Rounded.KeyboardArrowRight,
        contentDescription = null,
        tint = MaterialTheme.colorScheme.outline,
    )
}

/**
 * Deretan badge ([StatusPill]) berjarak rapat, sebagai ganti subjudul yang disambung titik pemisah
 * ("BCA" lalu "Makan siang" sebagai dua badge). Biasanya dipakai di `ListRow(subtitleContent = { BadgeRow { ... } })`.
 * Badge yang tidak muat pindah ke baris berikutnya, jadi tidak terpotong. Hanya satu badge yang lebih lebar dari
 * seluruh baris yang terpotong dengan elipsis di dalam [StatusPill].
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BadgeRow(modifier: Modifier = Modifier, content: @Composable FlowRowScope.() -> Unit) {
    FlowRow(
        modifier,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
        content = content,
    )
}

/**
 * Badge kecil berbentuk pil: status (Aktif, Diarsipkan, Segera) sekaligus keterangan ringkas (tanggal, wallet,
 * catatan, jumlah). Pakai beberapa badge berjajar sebagai ganti kalimat yang disambung dengan titik pemisah.
 */
@Composable
fun StatusPill(text: String, modifier: Modifier = Modifier, tone: Tone = Tone.Neutral, dot: Boolean = false) {
    Row(
        modifier
            .background(tone.container(), PillShape)
            .padding(horizontal = Spacing.sm + Spacing.xxs, vertical = Spacing.xxs + 1.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
    ) {
        if (dot) Dot(tone.onContainer())
        Text(text, style = MaterialTheme.typography.labelSmall, color = tone.onContainer())
    }
}

/**
 * Ubin angka untuk mosaik beranda: label kecil dan satu nominal bertanda ([type]). Di mode terang berlatar pastel
 * sesuai jenisnya (masuk mint, keluar rose); di mode gelap berlatar kartu netral dengan garis tipis.
 */
@Composable
fun MetricTile(label: String, amount: Money, type: TxType, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    val tone = if (type == TxType.INCOME) Tone.Mint else Tone.Rose
    val light = scheme.isLight
    val textColor = if (light) tone.onContainer() else Color.Unspecified
    Column(
        modifier
            .clip(MaterialTheme.shapes.medium)
            .background(if (light) tone.container() else scheme.surfaceContainerLowest)
            .then(if (light) Modifier else Modifier.border(1.dp, scheme.outlineVariant, MaterialTheme.shapes.medium))
            .padding(Spacing.md),
        verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = if (light) textColor else scheme.onSurfaceVariant)
        AmountText(amount, type = type, style = MaterialTheme.typography.titleMedium, color = textColor)
    }
}
