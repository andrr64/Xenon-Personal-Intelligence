package com.andreas.smartmoney.feature.hutang

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing

private val CHART_HEIGHT = 160.dp

/**
 * Sisa per kreditur sebagai satu batang bertumpuk, lalu daftar keterangan di bawahnya. Lebih mudah dibaca daripada
 * donat untuk banyak kreditur, dan tiap baris menunjukkan nominal serta persennya.
 */
@Composable
internal fun CreditorBreakdown(
    shares: List<CreditorShare>,
    colors: List<Color>,
    total: Money,
    otherLabel: String,
) {
    val onVariant = MaterialTheme.colorScheme.onSurfaceVariant
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Column {
            Text(stringResource(R.string.hutang_chart_creditor_total), style = MaterialTheme.typography.labelMedium, color = onVariant)
            Text(total.formatRupiah(), style = MaterialTheme.typography.headlineSmall)
        }
        Row(
            Modifier
                .fillMaxWidth()
                .height(Spacing.md)
                .clip(MaterialTheme.shapes.small),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            shares.forEachIndexed { index, share ->
                Box(Modifier.weight(share.amount.minor.toFloat()).fillMaxHeight().background(colors[index]))
            }
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
            shares.forEachIndexed { index, share ->
                val percent = (share.amount.minor * 100 / total.minor.coerceAtLeast(1L)).toInt()
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    Box(Modifier.size(Spacing.sm).background(colors[index], CircleShape))
                    Text(
                        if (share.isOther) otherLabel else share.name,
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Text(share.amount.formatRupiah(), style = MaterialTheme.typography.titleSmall)
                    Text(stringResource(R.string.hutang_chart_percent, percent), style = MaterialTheme.typography.labelMedium, color = onVariant)
                }
            }
        }
    }
}

/**
 * Jatuh tempo 12 bulan ke depan. Tiap bulan satu kolom membulat: bagian merah untuk yang belum lunas, bagian hijau
 * untuk yang sudah dibayar. Bulan pertama (bulan ini) diberi huruf tebal.
 */
@Composable
internal fun DueByMonthChart(
    months: List<MonthDue>,
    labels: List<String>,
    paidLabel: String,
    unpaidLabel: String,
    description: String,
) {
    val money = LocalMoneyColors.current
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    val peak = months.maxOf { it.paid.minor + it.unpaid.minor }.coerceAtLeast(1L)
    Column(
        verticalArrangement = Arrangement.spacedBy(Spacing.md),
        modifier = Modifier.semantics { contentDescription = description },
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            LegendDot(money.income, paidLabel)
            LegendDot(money.expense, unpaidLabel)
        }
        Canvas(Modifier.fillMaxWidth().height(CHART_HEIGHT)) {
            val slot = size.width / months.size
            val barWidth = slot * 0.6f
            val radius = CornerRadius(Spacing.xs.toPx())
            months.forEachIndexed { index, month ->
                val x = index * slot + (slot - barWidth) / 2f
                drawRoundRect(
                    color = track,
                    topLeft = Offset(x, 0f),
                    size = Size(barWidth, size.height),
                    cornerRadius = radius,
                )
                val unpaidHeight = size.height * month.unpaid.minor.toFloat() / peak
                val paidHeight = size.height * month.paid.minor.toFloat() / peak
                if (unpaidHeight > 0f) {
                    drawRoundRect(
                        color = money.expense,
                        topLeft = Offset(x, size.height - unpaidHeight),
                        size = Size(barWidth, unpaidHeight),
                        cornerRadius = radius,
                    )
                }
                if (paidHeight > 0f) {
                    drawRoundRect(
                        color = money.income,
                        topLeft = Offset(x, size.height - unpaidHeight - paidHeight),
                        size = Size(barWidth, paidHeight),
                        cornerRadius = radius,
                    )
                }
            }
        }
        Row(Modifier.fillMaxWidth()) {
            val primary = MaterialTheme.colorScheme.primary
            val onVariant = MaterialTheme.colorScheme.onSurfaceVariant
            labels.forEachIndexed { index, label ->
                val current = index == 0
                Text(
                    label,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelSmall,
                    color = if (current) primary else onVariant,
                    fontWeight = if (current) FontWeight.SemiBold else FontWeight.Normal,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Clip,
                )
            }
        }
    }
}

/** Kartu statistik berisi satu angka utama dan keterangan kecil di bawahnya. */
@Composable
internal fun StatsSection(stats: HutangStats) {
    val money = LocalMoneyColors.current
    val ink = MaterialTheme.colorScheme.onSurface
    val primary = MaterialTheme.colorScheme.primary
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.md)) {
        SectionLabel(stringResource(R.string.hutang_stats_title), Modifier.padding(horizontal = Spacing.xs))
        // Kartu sebaris dibuat setinggi yang terpanjang, supaya tepinya rata.
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatCard(
                label = stringResource(R.string.hutang_stats_interest),
                value = stats.interest.formatRupiah(),
                note = stringResource(R.string.hutang_stats_interest_note, stats.interestPercent),
                accent = ink,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.hutang_stats_remaining_interest),
                value = stats.remainingInterest.formatRupiah(),
                note = null,
                accent = ink,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatCard(
                label = stringResource(R.string.hutang_stats_payable),
                value = stats.totalPayable.formatRupiah(),
                note = stringResource(R.string.hutang_stats_principal_note, stats.principal.formatRupiah()),
                accent = ink,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.hutang_stats_paid),
                value = stats.paid.formatRupiah(),
                note = stringResource(R.string.hutang_stats_paid_note, stats.percentPaid),
                accent = money.income,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatCard(
                label = stringResource(R.string.hutang_stats_due_month),
                value = stats.dueThisMonth.formatRupiah(),
                note = stringResource(R.string.hutang_stats_due_month_note),
                accent = primary,
                modifier = Modifier.weight(1f),
            )
            StatCard(
                label = stringResource(R.string.hutang_stats_overdue),
                value = stats.overdue.formatRupiah(),
                note = null,
                accent = money.expense,
                modifier = Modifier.weight(1f),
            )
        }
        Row(Modifier.height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            StatCard(
                label = stringResource(R.string.hutang_stats_active),
                value = stats.activeCount.toString(),
                note = null,
                accent = ink,
                modifier = Modifier.weight(1f),
            )
            Spacer(Modifier.weight(1f))
        }
    }
}

@Composable
private fun StatCard(
    label: String,
    value: String,
    note: String?,
    accent: Color,
    modifier: Modifier = Modifier,
) {
    AppCard(modifier = modifier.fillMaxHeight(), contentPadding = PaddingValues(Spacing.lg), spacing = Spacing.xs) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, color = accent)
        if (note != null) {
            Text(note, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun LegendDot(color: Color, label: String) {
    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.xs)) {
        Box(Modifier.size(Spacing.sm).background(color, CircleShape))
        Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
