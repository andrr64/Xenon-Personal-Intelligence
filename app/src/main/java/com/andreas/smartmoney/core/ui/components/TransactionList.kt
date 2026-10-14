package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.ZoneId
import kotlin.math.abs

/** Transaksi dalam satu hari, dengan arus bersih hari itu (transfer tidak dihitung). */
data class DayGroup(val date: LocalDate, val label: String, val net: Money, val items: List<TransactionItem>)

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
    Row(
        modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            group.label,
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
    val title = if (isTransfer) "Transfer" else item.categoryName ?: item.type.label
    val subtitle = buildString {
        if (isTransfer) append("${item.walletName} → ${item.toWalletName.orEmpty()}") else append(item.walletName)
        if (item.note.isNotBlank()) append(" · ${item.note}")
    }
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        CategoryAvatar(iconKey = if (isTransfer) "wallet" else item.iconKey, colorHex = item.colorHex)
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        AmountText(item.amount, type = item.type, style = MaterialTheme.typography.titleMedium)
    }
}

/**
 * Daftar transaksi per hari di dalam LazyColumn. Bila [onDelete] diisi, baris bisa digeser untuk menghapus.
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
                Column {
                    if (onDelete != null) {
                        SwipeToDeleteRow(onDelete = { onDelete(tx.id) }) {
                            TransactionRow(tx, onClick = { onOpen(tx.id) })
                        }
                    } else {
                        TransactionRow(tx, onClick = { onOpen(tx.id) })
                    }
                    if (index < group.items.lastIndex) {
                        HorizontalDivider(
                            modifier = Modifier.padding(start = 78.dp, end = 20.dp),
                            color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f),
                        )
                    }
                }
            }
        }
    }
}
