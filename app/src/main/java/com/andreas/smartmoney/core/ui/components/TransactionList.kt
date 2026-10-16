package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CornerSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.DayLabel
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Transaksi dalam satu hari, dengan arus bersih hari itu (transfer tidak dihitung). */
data class DayGroup(val date: LocalDate, val label: DayLabel, val net: Money, val items: List<TransactionItem>)

/** Mengelompokkan transaksi berurutan per hari. Daftar masukan sudah terurut dari yang terbaru. */
fun groupByDay(
    items: List<TransactionItem>,
    zone: ZoneId = Periods.zone(),
    today: LocalDate = LocalDate.now(zone),
): List<DayGroup> {
    val groups = LinkedHashMap<LocalDate, MutableList<TransactionItem>>()
    items.forEach { groups.getOrPut(Periods.dayOf(it.occurredAt, zone)) { mutableListOf() }.add(it) }
    return groups.map { (date, list) ->
        val net = list.fold(Money.ZERO) { acc, item ->
            when (item.type) {
                TxType.INCOME -> acc + item.amount
                TxType.EXPENSE -> acc - item.amount
                TxType.TRANSFER -> acc
            }
        }
        DayGroup(date, DateFormat.dayLabel(date, today), net, list)
    }
}

/**
 * Kepala kartu satu hari: nama hari di kiri dan badge arus bersih hari itu di kanan, di atas latar abu tipis.
 * Sudut atas membulat karena kepala ini adalah bagian atas kartu harian; dipanggil oleh [transactionGroups].
 */
@Composable
fun DayHeader(group: DayGroup, modifier: Modifier = Modifier) {
    val dayTitle = when (val label = group.label) {
        DayLabel.Today -> stringResource(R.string.common_today)
        DayLabel.Yesterday -> stringResource(R.string.common_yesterday)
        is DayLabel.Date -> label.text
    }
    val corner = MaterialTheme.shapes.large.topStart
    val shape = remember(corner) { RoundedCornerShape(topStart = corner, topEnd = corner, bottomStart = CornerSize(0.dp), bottomEnd = CornerSize(0.dp)) }
    Row(
        modifier
            .fillMaxWidth()
            .clip(shape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .padding(horizontal = Spacing.lg, vertical = Spacing.sm + Spacing.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            dayTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (group.net.minor != 0L) {
            val positive = group.net.minor > 0
            StatusPill(
                (if (positive) "+ " else "− ") + Money(abs(group.net.minor)).formatRupiah(),
                tone = if (positive) Tone.Mint else Tone.Rose,
            )
        }
    }
}

/**
 * Baris transaksi: lencana kategori, judul kategori, dan keterangan sebagai badge terpisah
 * (wallet, wallet tujuan untuk transfer, catatan), bukan satu kalimat bersambung.
 */
@Composable
fun TransactionRow(item: TransactionItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isTransfer = item.type == TxType.TRANSFER
    val title = if (isTransfer) stringResource(R.string.common_transfer) else item.categoryName ?: stringResource(R.string.ui_tx_no_category)
    val unavailableWallet = stringResource(R.string.ui_tx_wallet_unavailable)
    ListRow(
        title = title,
        onClick = onClick,
        modifier = modifier,
        leading = {
            if (isTransfer) TransferAvatar() else CategoryAvatar(iconKey = item.iconKey, colorHex = item.colorHex)
        },
        subtitleContent = {
            BadgeRow {
                StatusPill(item.walletName, tone = Tone.Lavender)
                if (isTransfer) {
                    // Wallet tujuan bisa kosong (mis. data lama); tetap tampilkan badge, jangan panah menggantung.
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(14.dp),
                    )
                    StatusPill(item.toWalletName ?: unavailableWallet, tone = Tone.Lavender)
                }
                if (item.note.isNotBlank()) {
                    StatusPill(item.note, Modifier.weight(1f, fill = false))
                }
            }
        },
        trailing = { AmountText(item.amount, type = item.type, style = MaterialTheme.typography.titleMedium) },
    )
}

/**
 * Daftar transaksi per hari di dalam LazyColumn. Satu hari = satu kartu: kepala abu ([DayHeader]) lalu baris-baris
 * transaksi; sudut bawah membulat di baris terakhir. Bila [onDelete] diisi, baris bisa digeser untuk menghapus.
 */
fun LazyListScope.transactionGroups(
    groups: List<DayGroup>,
    onOpen: (Long) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    groups.forEach { group ->
        item(key = "day-${group.date}", contentType = "day") {
            DayHeader(group, Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg))
        }
        val last = group.items.lastIndex
        group.items.forEachIndexed { index, tx ->
            item(key = tx.id, contentType = "tx") {
                val card = MaterialTheme.colorScheme.surfaceContainerLowest
                val corner = if (index == last) MaterialTheme.shapes.large.bottomStart else CornerSize(0.dp)
                val shape = remember(corner) { RoundedCornerShape(topStart = CornerSize(0.dp), topEnd = CornerSize(0.dp), bottomStart = corner, bottomEnd = corner) }
                Column(
                    Modifier
                        .padding(horizontal = Spacing.gutter)
                        .clip(shape)
                        .background(card),
                ) {
                    if (index > 0) ListDivider()
                    if (onDelete != null) {
                        SwipeToDeleteRow(onDelete = { onDelete(tx.id) }, background = card) {
                            TransactionRow(tx, onClick = { onOpen(tx.id) })
                        }
                    } else {
                        TransactionRow(tx, onClick = { onOpen(tx.id) })
                    }
                }
            }
        }
    }
}
