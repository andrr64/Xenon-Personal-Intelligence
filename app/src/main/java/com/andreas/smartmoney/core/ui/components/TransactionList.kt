package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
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
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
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

@Composable
fun DayHeader(group: DayGroup, modifier: Modifier = Modifier) {
    val dayTitle = when (val label = group.label) {
        DayLabel.Today -> stringResource(R.string.common_today)
        DayLabel.Yesterday -> stringResource(R.string.common_yesterday)
        is DayLabel.Date -> label.text
    }
    Row(
        modifier.fillMaxWidth().padding(start = Spacing.textGutter, end = Spacing.textGutter, top = Spacing.xl, bottom = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            dayTitle,
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.weight(1f),
        )
        if (group.net.minor != 0L) {
            Text(
                (if (group.net.minor > 0) "+ " else "− ") + Money(abs(group.net.minor)).formatRupiah(),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}

@Composable
fun TransactionRow(item: TransactionItem, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val isTransfer = item.type == TxType.TRANSFER
    val title = if (isTransfer) stringResource(R.string.common_transfer) else item.categoryName ?: stringResource(R.string.ui_tx_no_category)
    val unavailableWallet = stringResource(R.string.ui_tx_wallet_unavailable)
    val subtitle = buildString {
        if (isTransfer) {
            // Wallet tujuan bisa kosong (mis. data lama); tetap tampilkan keterangan, jangan panah menggantung.
            append("${item.walletName} → ${item.toWalletName ?: unavailableWallet}")
        } else {
            append(item.walletName)
        }
        if (item.note.isNotBlank()) append(" · ${item.note}")
    }
    ListRow(
        title = title,
        subtitle = subtitle,
        onClick = onClick,
        modifier = modifier,
        leading = {
            if (isTransfer) TransferAvatar() else CategoryAvatar(iconKey = item.iconKey, colorHex = item.colorHex)
        },
        trailing = { AmountText(item.amount, type = item.type, style = MaterialTheme.typography.titleMedium) },
    )
}

/** Bentuk potongan kartu untuk baris ke-[index] dari [count] baris, agar satu hari tampil sebagai satu kartu. */
@Composable
private fun groupedShape(index: Int, count: Int): Shape {
    val corner = MaterialTheme.shapes.large.topStart
    val none = CornerSize(0.dp)
    return RoundedCornerShape(
        topStart = if (index == 0) corner else none,
        topEnd = if (index == 0) corner else none,
        bottomStart = if (index == count - 1) corner else none,
        bottomEnd = if (index == count - 1) corner else none,
    )
}

/**
 * Daftar transaksi per hari di dalam LazyColumn; transaksi satu hari dibungkus satu kartu.
 * Bila [onDelete] diisi, baris bisa digeser untuk menghapus.
 */
fun LazyListScope.transactionGroups(
    groups: List<DayGroup>,
    onOpen: (Long) -> Unit,
    onDelete: ((Long) -> Unit)? = null,
) {
    groups.forEach { group ->
        item(key = "day-${group.date}") { DayHeader(group) }
        group.items.forEachIndexed { index, tx ->
            item(key = tx.id) {
                val card = MaterialTheme.colorScheme.surfaceContainerLowest
                Column(
                    Modifier
                        .padding(horizontal = Spacing.gutter)
                        .clip(groupedShape(index, group.items.size))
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
