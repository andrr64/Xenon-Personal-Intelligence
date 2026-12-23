package com.andreas.xenon.core.ui.components.finance

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.minorPerUnit
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.DayLabel
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TxType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs
import com.andreas.xenon.core.ui.components.feedback.CategoryAvatar
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.TransferAvatar
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.layout.SwipeToDeleteRow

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
 * Kepala kelompok satu hari: nama hari di kiri dan badge arus bersih hari itu di kanan.
 * Bersih tanpa kotak pembungkus abu-abu.
 */
@Composable
fun DayHeader(group: DayGroup, modifier: Modifier = Modifier) {
    val dayTitle = when (val label = group.label) {
        DayLabel.Today -> stringResource(R.string.common_today)
        DayLabel.Yesterday -> stringResource(R.string.common_yesterday)
        is DayLabel.Date -> label.text
    }
    Row(
        modifier
            .fillMaxWidth()
            .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        Text(
            dayTitle,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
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
                StatusPill(item.walletName, tone = Tone.Neutral)
                if (isTransfer) {
                    Icon(
                        Icons.AutoMirrored.Rounded.ArrowForward,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.size(14.dp),
                    )
                    StatusPill(item.toWalletName ?: unavailableWallet, tone = Tone.Neutral)
                }
                if (item.currency != Currency.IDR) {
                    // Nominal asli dalam mata uang asal, misalnya "USD 100". Rupiah ada di kolom kanan.
                    val whole = (item.originalAmount ?: 0L) / item.currency.minorPerUnit
                    StatusPill("${item.currency.name} ${MoneyInput.grouped(whole.toString())}", tone = Tone.Sky)
                }
                if (item.note.isNotBlank()) {
                    StatusPill(item.note)
                }
            }
        },
        trailing = { AmountText(item.amount, type = item.type, style = MaterialTheme.typography.titleMedium) },
    )
}

/**
 * Daftar transaksi per hari di dalam LazyColumn bergaya Open List:
 * Tampil langsung di atas latar layar tanpa kotak kartu putih pembungkus.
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
        group.items.forEach { tx ->
            item(key = tx.id, contentType = "tx") {
                val bg = MaterialTheme.colorScheme.background
                Column(Modifier.padding(horizontal = Spacing.gutter)) {
                    if (onDelete != null) {
                        SwipeToDeleteRow(onDelete = { onDelete(tx.id) }, background = bg) {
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
