@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.wallets

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.Icon as MIcon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyState
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.TimeRange
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.usecase.Stats
import com.andreas.smartmoney.feature.dashboard.TransactionRow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.ArrowBack as Back
import androidx.compose.material.icons.filled.Edit as EditIcon
import androidx.compose.material.icons.filled.Add as AddIcon
import androidx.compose.material.icons.filled.Delete as DeleteIcon
import androidx.compose.material.icons.filled.Archive as ArchiveIcon

/** Pesan singkat untuk snackbar, termasuk aksi undo bila ada. */
data class UiEvent(val message: String, val undo: TransactionRecord? = null)

class WalletsViewModel(scope: UnlockedScope) : ViewModel() {
    data class Ui(
        val wallets: List<WalletWithBalance> = emptyList(),
        val netWorth: Money = Money.ZERO,
        val totalIncome: Money = Money.ZERO,
        val totalExpense: Money = Money.ZERO,
        val loaded: Boolean = false,
    )

    val ui: StateFlow<Ui> = combine(
        scope.wallets.observeWallets(),
        scope.wallets.observeNetWorth(),
        scope.transactions.observeStatRows(TimeRange.ALL),
    ) { wallets, netWorth, rows ->
        val summary = Stats.summary(rows, days = 1)
        Ui(
            wallets = wallets,
            netWorth = netWorth,
            totalIncome = summary.income,
            totalExpense = summary.expense,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Ui())
}

@Composable
fun WalletsScreen(
    vm: WalletsViewModel,
    onOpenWallet: (Long) -> Unit,
    onAddWallet: () -> Unit,
    onAddTransaction: () -> Unit,
) {
    val ui by vm.ui.collectAsState()
    Scaffold(
        topBar = { TopAppBar(title = { Text("Wallets") }) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) { MIcon(Icons.Filled.Add, contentDescription = "Tambah transaksi") }
        },
    ) { padding ->
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text("Total Kekayaan", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(ui.netWorth, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Pemasukan", style = MaterialTheme.typography.labelMedium)
                                AmountText(ui.totalIncome, type = TxType.INCOME, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Pengeluaran", style = MaterialTheme.typography.labelMedium)
                                AmountText(ui.totalExpense, type = TxType.EXPENSE, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilledTonalButton(onClick = onAddTransaction, modifier = Modifier.weight(1f)) { Text("Tambah transaksi") }
                    OutlinedButton(onClick = onAddWallet, modifier = Modifier.weight(1f)) { Text("Tambah wallet") }
                }
            }
            item { SectionLabel("Daftar wallet") }
            if (ui.loaded && ui.wallets.none { !it.wallet.isArchived }) {
                item { Text("Belum ada wallet aktif.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(ui.wallets, key = { it.wallet.id }) { item ->
                WalletRow(item, onClick = { onOpenWallet(item.wallet.id) })
            }
        }
    }
}

@Composable
private fun WalletRow(item: WalletWithBalance, onClick: () -> Unit) {
    ListItem(
        headlineContent = { Text(item.wallet.name, fontWeight = FontWeight.SemiBold) },
        supportingContent = {
            Text(item.wallet.type.label + if (item.wallet.isArchived) " · Diarsipkan" else "")
        },
        leadingContent = {
            CategoryAvatar(iconKey = "wallet", colorHex = item.wallet.colorHex)
        },
        trailingContent = { AmountText(item.balance) },
        modifier = Modifier.clickable(onClick = onClick),
    )
}

class WalletDetailViewModel(private val scope: UnlockedScope, private val walletId: Long) : ViewModel() {
    data class Ui(
        val wallet: WalletWithBalance? = null,
        val income: Money = Money.ZERO,
        val expense: Money = Money.ZERO,
        val transactions: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val ui: StateFlow<Ui> = combine(
        scope.wallets.observeWallet(walletId),
        scope.transactions.observeList(TxFilter(walletId = walletId)),
    ) { wallet, items ->
        val mine = items.filter { it.walletId == walletId }
        Ui(
            wallet = wallet,
            income = Money.sum(mine.filter { it.type == TxType.INCOME }.map { it.amount }),
            expense = Money.sum(mine.filter { it.type == TxType.EXPENSE }.map { it.amount }),
            transactions = items,
            loaded = true,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), Ui())

    fun archive() {
        viewModelScope.launch {
            try {
                scope.wallets.archive(walletId)
                _events.emit(UiEvent("Wallet diarsipkan"))
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.message.orEmpty()))
            }
        }
    }

    /** Hapus dengan undo: snackbar menawarkan "Urungkan" (dokumen 05 §5). */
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
        viewModelScope.launch {
            scope.transactions.restore(record)
        }
    }
}

@Composable
fun WalletDetailScreen(
    vm: WalletDetailViewModel,
    onBack: () -> Unit,
    onEdit: () -> Unit,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    val uiScope = rememberCoroutineScope()
    var confirmArchive by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val result = snackbar.showSnackbar(
                message = event.message,
                actionLabel = if (event.undo != null) "Urungkan" else null,
            )
            if (result == SnackbarResult.ActionPerformed) event.undo?.let { vm.undo(it) }
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(ui.wallet?.wallet?.name ?: "Wallet") },
                navigationIcon = { IconButton(onClick = onBack) { MIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") } },
                actions = { IconButton(onClick = onEdit) { MIcon(Icons.Filled.Edit, contentDescription = "Ubah wallet") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = onAddTransaction) { MIcon(Icons.Filled.Add, contentDescription = "Tambah transaksi") }
        },
    ) { padding ->
        val wallet = ui.wallet
        if (wallet == null) {
            if (ui.loaded) EmptyState("Wallet tidak ditemukan", "Mungkin sudah dihapus.", Modifier.padding(padding))
            return@Scaffold
        }
        LazyColumn(
            modifier = Modifier.fillMaxWidth().padding(padding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            item {
                ElevatedCard(Modifier.fillMaxWidth()) {
                    Column(Modifier.padding(20.dp)) {
                        Text(wallet.wallet.type.label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        AmountText(wallet.balance, style = MaterialTheme.typography.displaySmall, modifier = Modifier.padding(top = 4.dp))
                        Row(Modifier.fillMaxWidth().padding(top = 12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                            Column {
                                Text("Pemasukan", style = MaterialTheme.typography.labelMedium)
                                AmountText(ui.income, type = TxType.INCOME, style = MaterialTheme.typography.bodyLarge)
                            }
                            Column(horizontalAlignment = Alignment.End) {
                                Text("Pengeluaran", style = MaterialTheme.typography.labelMedium)
                                AmountText(ui.expense, type = TxType.EXPENSE, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            }
            item {
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onEdit, modifier = Modifier.weight(1f)) { Text("Ubah") }
                    OutlinedButton(
                        onClick = { confirmArchive = true },
                        enabled = wallet.balance.minor == 0L,
                        modifier = Modifier.weight(1f),
                    ) { Text("Arsipkan") }
                }
                if (wallet.balance.minor != 0L) {
                    Text(
                        "Wallet hanya bisa diarsipkan saat saldo Rp 0.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 4.dp),
                    )
                }
            }
            item { SectionLabel("Transaksi") }
            if (ui.transactions.isEmpty()) {
                item { Text("Belum ada transaksi di wallet ini.", color = MaterialTheme.colorScheme.onSurfaceVariant) }
            }
            items(ui.transactions, key = { it.id }) { item ->
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        TransactionRow(item, onClick = { onOpenTransaction(item.id) })
                    }
                    IconButton(onClick = { vm.delete(item.id) }) {
                        MIcon(Icons.Filled.Delete, contentDescription = "Hapus transaksi")
                    }
                }
            }
        }
    }

    if (confirmArchive) {
        ConfirmDialog(
            title = "Arsipkan wallet?",
            text = "Wallet tidak akan muncul di daftar, tetapi riwayat transaksinya tetap tersimpan.",
            confirmLabel = "Arsipkan",
            onConfirm = {
                confirmArchive = false
                vm.archive()
                uiScope.launch { onBack() }
            },
            onDismiss = { confirmArchive = false },
            destructive = true,
        )
    }
}

class WalletFormViewModel(private val scope: UnlockedScope, private val walletId: Long?) : ViewModel() {
    data class Ui(
        val name: String = "",
        val type: WalletType = WalletType.CASH,
        val balanceDigits: String = "",
        val colorHex: String? = null,
        val isEdit: Boolean = false,
        val error: String? = null,
        val saved: Boolean = false,
    )

    private val _ui = MutableStateFlow(Ui(isEdit = walletId != null))
    val ui: StateFlow<Ui> = _ui

    init {
        if (walletId != null) {
            viewModelScope.launch {
                val existing = scope.wallets.observeWallet(walletId).first()?.wallet
                if (existing != null) {
                    _ui.update { it.copy(name = existing.name, type = existing.type, colorHex = existing.colorHex) }
                }
            }
        }
    }

    fun onName(value: String) = _ui.update { it.copy(name = value, error = null) }
    fun onType(value: WalletType) = _ui.update { it.copy(type = value) }
    fun onBalance(digits: String) = _ui.update { it.copy(balanceDigits = digits, error = null) }
    fun onColor(value: String?) = _ui.update { it.copy(colorHex = value) }

    fun save() {
        val state = _ui.value
        val balance = Money(state.balanceDigits.toLongOrNull() ?: 0L)
        viewModelScope.launch {
            try {
                val draft = WalletDraft(state.name, state.type, balance, state.colorHex)
                if (walletId == null) scope.wallets.create(draft) else scope.wallets.update(walletId, draft)
                _ui.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.message) }
            }
        }
    }
}

@Composable
fun WalletFormScreen(vm: WalletFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsState()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (ui.isEdit) "Ubah wallet" else "Wallet baru") },
                navigationIcon = { IconButton(onClick = onBack) { MIcon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") } },
                colors = TopAppBarDefaults.topAppBarColors(),
            )
        },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            OutlinedTextField(
                value = ui.name,
                onValueChange = vm::onName,
                label = { Text("Nama") },
                singleLine = true,
                isError = ui.error != null,
                modifier = Modifier.fillMaxWidth(),
            )
            Dropdown(
                label = "Jenis",
                items = WalletType.entries,
                selected = ui.type,
                itemLabel = { it.label },
                onSelect = vm::onType,
                modifier = Modifier.fillMaxWidth(),
            )
            if (!ui.isEdit) {
                MoneyField(
                    label = "Saldo awal",
                    digits = ui.balanceDigits,
                    onDigitsChange = vm::onBalance,
                    supportingText = "Saldo awal bisa diubah lewat transaksi penyesuaian.",
                )
            }
            Text("Warna", style = MaterialTheme.typography.labelLarge)
            ColorChoices(selected = ui.colorHex, onSelect = vm::onColor)
            ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
            Button(onClick = vm::save, modifier = Modifier.fillMaxWidth()) { Text("Simpan") }
        }
    }
}
