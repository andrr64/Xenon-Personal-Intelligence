package com.andreas.smartmoney.feature.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.BanknoteSummary
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.Panel
import com.andreas.smartmoney.core.ui.components.QuarterColumns
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.QuarterTotals
import com.andreas.smartmoney.domain.model.TransactionItem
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
    val groups = remember(ui.recent) { groupByDay(ui.recent) }
    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            // Ruang di bawah agar tombol Catat tidak menutupi baris terakhir.
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                ScreenHeader("Smart Money") {
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            item {
                BanknoteSummary(
                    title = "Total kekayaan",
                    amount = ui.netWorth,
                    incomeLabel = "Masuk ${ui.year}",
                    income = Money.sum(ui.quarters.income),
                    expenseLabel = "Keluar ${ui.year}",
                    expense = Money.sum(ui.quarters.expense),
                    modifier = Modifier.padding(horizontal = 16.dp),
                )
            }
            item {
                Panel(Modifier.padding(top = 16.dp), title = "Per kuartal ${ui.year}") {
                    QuarterColumns(income = ui.quarters.income, expense = ui.quarters.expense)
                }
            }
            item {
                Text(
                    "Transaksi terbaru",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                )
            }
            if (ui.recent.isEmpty() && ui.loaded) {
                item {
                    Box(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp)) {
                        Text(
                            "Belum ada transaksi. Tekan Catat untuk menambah yang pertama.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction)
        }
    }
}
