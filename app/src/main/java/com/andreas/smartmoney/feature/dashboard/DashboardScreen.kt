@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.dashboard

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.BarChart
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TxType
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

data class DashboardUi(
    val netWorth: Money = Money.ZERO,
    val year: Int = Periods.currentYear(),
    val years: List<Int> = emptyList(),
    val quarters: QuarterTotals = QuarterTotals.EMPTY,
    val recent: List<TransactionItem> = emptyList(),
    val loaded: Boolean = false,
)

class DashboardViewModel(scope: UnlockedScope) : ViewModel() {
    private val year = MutableStateFlow(Periods.currentYear())

    val ui: StateFlow<DashboardUi> = combine(
        scope.wallets.observeNetWorth(),
        scope.transactions.observeYears(),
        year.flatMapLatest { scope.transactions.observeQuarterTotals(it) },
        scope.transactions.observeRecent(RECENT_LIMIT),
        year,
    ) { netWorth, years, quarters, recent, selected ->
        DashboardUi(netWorth, selected, years, quarters, recent, loaded = true)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), DashboardUi(year = year.value))

    fun selectYear(value: Int) {
        year.update { value }
    }

    private companion object {
        const val RECENT_LIMIT = 20
    }
}

@Composable
fun DashboardScreen(
    vm: DashboardViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsState()
    Scaffold(
        topBar = { TopAppBar(title = { Text("Dashboard") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) { Icon(Icons.Filled.Add, contentDescription = "Tambah transaksi") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding),
            // Ruang di bawah agar FAB tidak menutupi baris terakhir.
            contentPadding = androidx.compose.foundation.layout.PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Total Kekayaan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(
                            money = ui.netWorth,
                            style = MaterialTheme.typography.displaySmall,
                            modifier = Modifier.padding(top = 4.dp),
                        )
                    }
                }
            }
            item {
                Dropdown(
                    label = "Tahun",
                    items = ui.years.ifEmpty { listOf(ui.year) },
                    selected = ui.year,
                    itemLabel = { it.toString() },
                    onSelect = vm::selectYear,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            item { SectionLabel("Per kuartal ${ui.year}") }
            item { QuarterCards(ui.quarters) }
            item {
                BarChart(
                    labels = listOf("Q1", "Q2", "Q3", "Q4"),
                    first = ui.quarters.income,
                    second = ui.quarters.expense,
                    firstLabel = "Pemasukan",
                    secondLabel = "Pengeluaran",
                )
            }
            item { SectionLabel("Transaksi terbaru") }
            if (ui.recent.isEmpty() && ui.loaded) {
                item {
                    Text(
                        "Belum ada transaksi. Tekan + untuk mencatat yang pertama.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(16.dp),
                    )
                }
            }
            items(ui.recent, key = { it.id }) { item ->
                TransactionRow(item, onClick = { onOpenTransaction(item.id) })
            }
        }
    }
}

@Composable
private fun QuarterCards(quarters: QuarterTotals) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        QuarterRow("Pemasukan", quarters.income, TxType.INCOME)
        QuarterRow("Pengeluaran", quarters.expense, TxType.EXPENSE)
    }
}

@Composable
private fun QuarterRow(title: String, values: List<Money>, type: TxType) {
    ElevatedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp)) {
            Text(title, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(8.dp))
            values.forEachIndexed { index, money ->
                Row(Modifier.fillMaxWidth().padding(vertical = 2.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Q${index + 1}", style = MaterialTheme.typography.bodyMedium)
                    AmountText(money, type = type, style = MaterialTheme.typography.bodyMedium)
                }
            }
        }
    }
}

@Composable
fun TransactionRow(item: TransactionItem, onClick: () -> Unit) {
    val title = when (item.type) {
        TxType.TRANSFER -> "Transfer ke ${item.toWalletName.orEmpty()}"
        else -> item.categoryName ?: item.type.label
    }
    val subtitle = buildString {
        append(item.walletName)
        append(" · ")
        append(DateFormat.day(item.occurredAt))
        if (item.note.isNotBlank()) append(" · ${item.note}")
    }
    ListItem(
        headlineContent = { Text(title, maxLines = 1) },
        supportingContent = { Text(subtitle, maxLines = 1) },
        leadingContent = {
            CategoryAvatar(
                iconKey = if (item.type == TxType.TRANSFER) "wallet" else item.iconKey,
                colorHex = item.colorHex,
            )
        },
        trailingContent = { AmountText(item.amount, type = item.type) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

/** Ringkas untuk dipakai layar lain: nominal rupiah tanpa tanda. */
internal fun Money.plainRupiah(): String = formatRupiah()
