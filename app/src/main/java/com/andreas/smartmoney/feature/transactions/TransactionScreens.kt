@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material3.Button
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.BarChart
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.DonutChart
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.ChoiceChips
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TimeRange
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.usecase.CategorySlice
import com.andreas.smartmoney.domain.usecase.MonthlyTotals
import com.andreas.smartmoney.domain.usecase.Stats
import com.andreas.smartmoney.domain.usecase.Summary
import com.andreas.smartmoney.feature.wallets.UiEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.material.icons.filled.Delete as DeleteIcon
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import com.andreas.smartmoney.core.ui.components.AmountEntry
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.CategoryPicker
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.Panel
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.WalletPicker
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors

class TransactionsViewModel(private val scope: UnlockedScope) : ViewModel() {
    data class Ui(
        val years: List<Int> = emptyList(),
        val year: Int = Periods.currentYear(),
        val filterType: TxType? = null,
        val summary: Summary? = null,
        val monthly: MonthlyTotals? = null,
        val slices: List<CategorySlice> = emptyList(),
        val items: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val zone = Periods.zone()
    private val year = MutableStateFlow(Periods.currentYear(zone))
    private val filterType = MutableStateFlow<TxType?>(null)
    private val range = year.map { Periods.yearRange(it, zone) }

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val statRows = range.flatMapLatest { scope.transactions.observeStatRows(it) }
    private val listItems = combine(range, filterType) { r, t -> TxFilter(type = t, range = r) }
        .flatMapLatest { scope.transactions.observeList(it) }

    val ui: StateFlow<Ui> = combine(
        scope.transactions.observeYears(),
        year,
        filterType,
        statRows,
        listItems,
    ) { years, selectedYear, type, rows, items ->
        val today = LocalDate.now(zone)
        val days = if (selectedYear == today.year) today.dayOfYear else LocalDate.of(selectedYear, 1, 1).lengthOfYear()
        Ui(
            years = years,
            year = selectedYear,
            filterType = type,
            summary = Stats.summary(rows, days),
            monthly = Stats.monthly(rows, selectedYear, zone),
            slices = Stats.expenseByCategory(rows),
            items = items,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Ui())

    fun selectYear(value: Int) = year.update { value }

    fun selectType(value: TxType?) = filterType.update { value }

    fun delete(id: Long) {
        viewModelScope.launch {
            try {
                val record = scope.transactions.delete(id)
                _events.emit(UiEvent("Transaksi dihapus", undo = record))
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.message.orEmpty()))
            }
        }
    }

    fun undo(record: TransactionRecord) {
        viewModelScope.launch { scope.transactions.restore(record) }
    }
}

@Composable
fun TransactionsScreen(
    vm: TransactionsViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val result = snackbar.showSnackbar(event.message, actionLabel = if (event.undo != null) "Urungkan" else null)
            if (result == SnackbarResult.ActionPerformed) event.undo?.let { vm.undo(it) }
        }
    }
    val fallback = listOf(
        MaterialTheme.colorScheme.primary,
        MaterialTheme.colorScheme.tertiary,
        MaterialTheme.colorScheme.secondary,
        MaterialTheme.colorScheme.error,
        MaterialTheme.colorScheme.outline,
        MaterialTheme.colorScheme.primaryContainer,
    )
    val groups = remember(ui.items) { groupByDay(ui.items) }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = { CatatButton(onAddTransaction) },
    ) { padding ->
        val summary = ui.summary
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(padding),
            contentPadding = PaddingValues(bottom = 96.dp),
        ) {
            item {
                ScreenHeader("Transaksi") {
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            if (summary != null && ui.loaded) {
                item { SummaryPanel(summary) }
                item {
                    Panel(Modifier.padding(top = 12.dp), title = "Per bulan ${ui.year}") {
                        val monthly = ui.monthly
                        BarChart(
                            labels = (0 until 12).map { DateFormat.monthShort(it) },
                            first = monthly?.income.orEmpty(),
                            second = monthly?.expense.orEmpty(),
                            firstLabel = "Pemasukan",
                            secondLabel = "Pengeluaran",
                        )
                    }
                }
                item {
                    Panel(Modifier.padding(top = 12.dp), title = "Pengeluaran per kategori") {
                        if (ui.slices.isEmpty()) {
                            Text(
                                "Belum ada pengeluaran di tahun ini.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            DonutChart(
                                slices = ui.slices.map { it.name to it.amount },
                                colors = ui.slices.mapIndexed { i, slice ->
                                    slice.colorHex?.toComposeColor() ?: fallback[i % fallback.size]
                                },
                                centerLabel = "Total",
                            )
                        }
                    }
                }
            }
            item {
                Text(
                    "Semua transaksi",
                    style = MaterialTheme.typography.titleLarge,
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 24.dp),
                )
            }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    item {
                        FilterChip(selected = ui.filterType == null, onClick = { vm.selectType(null) }, label = { Text("Semua") })
                    }
                    items(TxType.entries) { type ->
                        FilterChip(
                            selected = ui.filterType == type,
                            onClick = { vm.selectType(type) },
                            label = { Text(type.label) },
                        )
                    }
                }
            }
            if (ui.loaded && ui.items.isEmpty()) {
                item {
                    EmptyState(
                        title = "Belum ada transaksi",
                        message = "Tekan Catat untuk menambah yang pertama.",
                        modifier = Modifier.fillMaxWidth().padding(vertical = 24.dp),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction, onDelete = vm::delete)
        }
    }
}

@Composable
private fun SummaryPanel(summary: Summary) {
    Panel(Modifier.padding(top = 4.dp), title = "Ringkasan") {
        Row(Modifier.fillMaxWidth()) {
            Column(Modifier.weight(1f)) {
                Text("Pemasukan", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(summary.income, type = TxType.INCOME, style = MaterialTheme.typography.titleMedium)
            }
            Column(Modifier.weight(1f)) {
                Text("Pengeluaran", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                AmountText(summary.expense, type = TxType.EXPENSE, style = MaterialTheme.typography.titleMedium)
            }
        }
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text("Arus kas bersih", style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
            AmountText(summary.net, style = MaterialTheme.typography.titleLarge, fontWeight = null)
        }
        Column {
            KeyValueRow("Jumlah transaksi", summary.count.toString())
            KeyValueRow("Rata-rata pengeluaran per hari", summary.averageDailyExpense.formatRupiah())
            KeyValueRow(
                "Pengeluaran terbesar",
                summary.largestExpense.formatRupiah() + (summary.largestExpenseCategory?.let { " · $it" } ?: ""),
            )
        }
    }
}

/** Form transaksi dengan kategori yang sesuai jenisnya (dokumen 02 §2.3). */
class TransactionFormViewModel(
    private val scope: UnlockedScope,
    private val txId: Long?,
    private val initialWalletId: Long?,
    private val initialType: TxType,
) : ViewModel() {
    data class Ui(
        val type: TxType = TxType.EXPENSE,
        val amountDigits: String = "",
        val walletId: Long? = null,
        val toWalletId: Long? = null,
        val categoryId: Long? = null,
        val note: String = "",
        val occurredAt: Long = System.currentTimeMillis(),
        val wallets: List<Wallet> = emptyList(),
        val categories: List<Category> = emptyList(),
        val error: String? = null,
        val isEdit: Boolean = false,
        val done: Boolean = false,
    )

    private val zone = Periods.zone()
    private val _ui = MutableStateFlow(Ui(type = initialType, walletId = initialWalletId, isEdit = txId != null))
    val ui: StateFlow<Ui> = _ui

    init {
        viewModelScope.launch {
            val wallets = scope.wallets.wallets().filter { !it.isArchived }
            _ui.update { it.copy(wallets = wallets, walletId = it.walletId ?: wallets.firstOrNull()?.id) }
        }
        if (txId != null) {
            viewModelScope.launch {
                scope.transactions.get(txId)?.let { record ->
                    _ui.update {
                        it.copy(
                            type = record.type,
                            amountDigits = record.amount.minor.toString(),
                            walletId = record.walletId,
                            toWalletId = record.toWalletId,
                            categoryId = record.categoryId,
                            note = record.note,
                            occurredAt = record.occurredAt,
                        )
                    }
                }
            }
        }
        viewModelScope.launch {
            _ui.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type ->
                    when (type) {
                        TxType.INCOME -> scope.categories.observe(CategoryKind.INCOME)
                        TxType.EXPENSE -> scope.categories.observe(CategoryKind.EXPENSE)
                        TxType.TRANSFER -> flowOf(emptyList<Category>())
                    }
                }
                .collect { list -> _ui.update { it.copy(categories = list.filter { c -> !c.isArchived }) } }
        }
    }

    fun onType(value: TxType) = _ui.update { current ->
        val keepCategory = current.categories.any { it.id == current.categoryId }
        current.copy(
            type = value,
            categoryId = if (value == TxType.TRANSFER || !keepCategory) null else current.categoryId,
            toWalletId = if (value == TxType.TRANSFER) current.toWalletId else null,
            error = null,
        )
    }

    fun onAmount(digits: String) = _ui.update { it.copy(amountDigits = MoneyInput.digitsOnly(digits), error = null) }
    fun onWallet(id: Long) = _ui.update { it.copy(walletId = id, error = null) }
    fun onToWallet(id: Long) = _ui.update { it.copy(toWalletId = id, error = null) }
    fun onCategory(id: Long) = _ui.update { it.copy(categoryId = id, error = null) }
    fun onNote(text: String) = _ui.update { it.copy(note = text.take(200)) }

    /** Pemilih tanggal memberi tengah malam UTC; tanggalnya diambil lalu jam aslinya dipertahankan. */
    fun onDatePicked(utcMillis: Long) {
        val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val time = Instant.ofEpochMilli(_ui.value.occurredAt).atZone(zone).toLocalTime()
        val millis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        _ui.update { it.copy(occurredAt = millis) }
    }

    fun save() {
        val state = _ui.value
        val walletId = state.walletId
        if (walletId == null) {
            _ui.update { it.copy(error = "Pilih wallet dulu") }
            return
        }
        val amount = Money(state.amountDigits.toLongOrNull() ?: 0L)
        val draft = TransactionDraft(
            type = state.type,
            amount = amount,
            walletId = walletId,
            toWalletId = if (state.type == TxType.TRANSFER) state.toWalletId else null,
            categoryId = if (state.type == TxType.TRANSFER) null else state.categoryId,
            note = state.note,
            occurredAt = state.occurredAt,
        )
        viewModelScope.launch {
            try {
                scope.transactions.save(txId, draft)
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.message) }
            }
        }
    }

    fun delete() {
        val id = txId ?: return
        viewModelScope.launch {
            try {
                scope.transactions.delete(id)
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.message) }
            }
        }
    }
}

@Composable
fun TransactionFormScreen(vm: TransactionFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    var showDatePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val money = LocalMoneyColors.current
    val accent = when (ui.type) {
        TxType.INCOME -> money.income
        TxType.EXPENSE -> money.expense
        TxType.TRANSFER -> MaterialTheme.colorScheme.primary
    }
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    // Transaksi baru: langsung siap mengetik nominal.
    LaunchedEffect(Unit) { if (!ui.isEdit) runCatching { amountFocus.requestFocus() } }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        topBar = {
            TopAppBar(
                title = { Text(if (ui.isEdit) "Ubah transaksi" else "Catat transaksi") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") } },
                actions = {
                    if (ui.isEdit) {
                        IconButton(onClick = { confirmDelete = true }) { Icon(Icons.Filled.Delete, contentDescription = "Hapus") }
                    }
                },
            )
        },
        bottomBar = {
            Column(Modifier.fillMaxWidth().imePadding().padding(horizontal = 20.dp, vertical = 12.dp)) {
                ui.error?.let {
                    Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall, modifier = Modifier.padding(bottom = 8.dp))
                }
                Button(onClick = vm::save, modifier = Modifier.fillMaxWidth().height(52.dp)) { Text("Simpan") }
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(22.dp),
        ) {
            SegmentedChoice(
                items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                selected = ui.type,
                label = { it.label },
                onSelect = vm::onType,
            )
            AmountEntry(
                digits = ui.amountDigits,
                onDigitsChange = vm::onAmount,
                accent = accent,
                focusRequester = amountFocus,
            )
            FormGroup(if (ui.type == TxType.TRANSFER) "Dari wallet" else "Wallet") {
                WalletPicker(wallets = ui.wallets, selectedId = ui.walletId, onSelect = vm::onWallet)
            }
            if (ui.type == TxType.TRANSFER) {
                FormGroup("Ke wallet") {
                    WalletPicker(
                        wallets = ui.wallets.filter { it.id != ui.walletId },
                        selectedId = ui.toWalletId,
                        onSelect = vm::onToWallet,
                    )
                }
            } else {
                FormGroup("Kategori") {
                    CategoryPicker(categories = ui.categories, selectedId = ui.categoryId, onSelect = vm::onCategory)
                }
            }
            Row(
                Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.medium)
                    .clickable { showDatePicker = true }
                    .padding(vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Icon(Icons.Filled.CalendarMonth, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Column {
                    Text("Tanggal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text(DateFormat.dayTime(ui.occurredAt), style = MaterialTheme.typography.bodyLarge)
                }
            }
            OutlinedTextField(
                value = ui.note,
                onValueChange = vm::onNote,
                label = { Text("Catatan (opsional)") },
                supportingText = { Text("${ui.note.length}/200") },
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = ui.occurredAt)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(onClick = {
                    pickerState.selectedDateMillis?.let(vm::onDatePicked)
                    showDatePicker = false
                }) { Text("OK") }
            },
            dismissButton = { TextButton(onClick = { showDatePicker = false }) { Text("Batal") } },
        ) {
            DatePicker(state = pickerState)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = "Hapus transaksi?",
            text = "Transaksi ini akan dihapus permanen dari riwayat.",
            confirmLabel = "Hapus",
            onConfirm = {
                confirmDelete = false
                vm.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

@Composable
private fun FormGroup(label: String, content: @Composable () -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        content()
    }
}
