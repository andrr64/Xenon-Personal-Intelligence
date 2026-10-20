@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ReceiptLong
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AttachFile
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.DonutLarge
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material.icons.rounded.NightsStay
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.WbSunny
import androidx.compose.material.icons.rounded.WbTwilight
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.domain.usecase.TransactionRules
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.attachments.openAttachment
import com.andreas.smartmoney.core.ui.attachments.readAttachment
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountEntry
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CatatButton
import com.andreas.smartmoney.core.ui.components.CategoryPicker
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DonutChart
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.FlowTiles
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.SelectField
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.WalletPicker
import com.andreas.smartmoney.core.ui.components.YearPicker
import com.andreas.smartmoney.core.ui.components.groupByDay
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.core.ui.components.transactionGroups
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TransactionAttachment
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText
import com.andreas.smartmoney.domain.usecase.CategorySlice
import com.andreas.smartmoney.domain.usecase.Stats
import com.andreas.smartmoney.domain.usecase.Summary
import com.andreas.smartmoney.feature.chat.messageRes
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.feature.wallets.UiEvent
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.Dispatchers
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
import kotlinx.coroutines.withContext

class TransactionsViewModel(
    private val transactions: TransactionRepository,
    private val clock: AppClock,
) : ViewModel() {
    data class Ui(
        val years: List<Int> = emptyList(),
        val year: Int = Periods.currentYear(),
        val filterType: TxType? = null,
        val summary: Summary? = null,
        val slices: List<CategorySlice> = emptyList(),
        val items: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val zone = Periods.zone()
    private val year = MutableStateFlow(clock.currentYear(zone))
    private val filterType = MutableStateFlow<TxType?>(null)
    private val range = year.map { Periods.yearRange(it, zone) }

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    private val statRows = range.flatMapLatest { transactions.observeStatRows(it) }
    private val listItems = combine(range, filterType) { r, t -> TxFilter(type = t, range = r) }
        .flatMapLatest { transactions.observeList(it) }

    val ui: StateFlow<Ui> = combine(
        transactions.observeYears(),
        year,
        filterType,
        statRows,
        listItems,
    ) { years, selectedYear, type, rows, items ->
        val days = Stats.elapsedDays(selectedYear, clock.today(zone))
        Ui(
            years = years,
            year = selectedYear,
            filterType = type,
            summary = Stats.summary(rows, days),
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
                val record = transactions.delete(id)
                _events.emit(UiEvent(uiText(R.string.tx_deleted), undo = record))
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.toUiText()))
            }
        }
    }

    fun undo(record: TransactionRecord) {
        viewModelScope.launch { transactions.restore(record) }
    }
}

/** Terjemahan UiText di luar Composable (di dalam coroutine); padanan asString(). */
@Composable
fun TransactionsScreen(
    vm: TransactionsViewModel,
    onAddTransaction: () -> Unit,
    onOpenTransaction: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    val undoLabel = stringResource(R.string.common_undo)
    LaunchedEffect(Unit) {
        vm.events.collect { event ->
            val result = snackbar.showSnackbar(event.message.resolve(context), actionLabel = if (event.undo != null) undoLabel else null)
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
            contentPadding = PaddingValues(bottom = Spacing.fabClearance),
        ) {
            item {
                ScreenHeader(stringResource(R.string.common_transactions), subtitle = stringResource(R.string.tx_subtitle)) {
                    YearPicker(ui.years, ui.year, vm::selectYear)
                }
            }
            if (summary != null && ui.loaded) {
                item { SummaryPanel(summary) }
                item {
                    SectionCard(
                        title = stringResource(R.string.tx_chart_title),
                        modifier = Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.md),
                    ) {
                        if (ui.slices.isEmpty()) {
                            EmptyHint(
                                title = stringResource(R.string.tx_chart_empty_title),
                                message = stringResource(R.string.tx_chart_empty_message, ui.year),
                                icon = Icons.Rounded.DonutLarge,
                            )
                        } else {
                            // Nama slice: null = tanpa kategori, isOther = gabungan "Lainnya" (kontrak B8a).
                            val sliceNames = ui.slices.map { slice ->
                                if (slice.isOther) stringResource(R.string.common_other) else slice.name ?: stringResource(R.string.tx_uncategorized)
                            }
                            DonutChart(
                                slices = ui.slices.mapIndexed { i, slice -> sliceNames[i] to slice.amount },
                                colors = ui.slices.mapIndexed { i, slice ->
                                    slice.colorHex?.toComposeColor() ?: fallback[i % fallback.size]
                                },
                                centerLabel = stringResource(R.string.common_total),
                            )
                        }
                    }
                }
            }
            item { SectionLabel(stringResource(R.string.tx_all_title), Modifier.padding(horizontal = Spacing.textGutter)) }
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = Spacing.gutter),
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    item {
                        PillChip(stringResource(R.string.tx_filter_all), selected = ui.filterType == null, onClick = { vm.selectType(null) })
                    }
                    items(TxType.entries, key = { it.name }) { type ->
                        PillChip(stringResource(type.labelRes()), selected = ui.filterType == type, onClick = { vm.selectType(type) })
                    }
                }
            }
            if (ui.loaded && ui.items.isEmpty()) {
                item {
                    val filter = ui.filterType
                    EmptyHint(
                        title = if (filter == null) {
                            stringResource(R.string.tx_empty_title)
                        } else {
                            stringResource(R.string.tx_empty_filtered_title, stringResource(filter.labelRes()).lowercase())
                        },
                        message = if (filter == null) {
                            stringResource(R.string.tx_empty_message, ui.year)
                        } else {
                            stringResource(R.string.tx_empty_filtered_message, ui.year)
                        },
                        icon = Icons.AutoMirrored.Rounded.ReceiptLong,
                        tone = Tone.Lavender,
                        action = if (filter == null) EmptyAction(stringResource(R.string.tx_empty_action), onAddTransaction, Icons.Rounded.Add) else null,
                        modifier = Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.lg),
                    )
                }
            }
            transactionGroups(groups, onOpen = onOpenTransaction, onDelete = vm::delete)
        }
    }
}

@Composable
private fun SummaryPanel(summary: Summary) {
    AppCard(Modifier.padding(horizontal = Spacing.gutter).padding(top = Spacing.xs)) {
        FlowTiles(stringResource(R.string.common_income), summary.income, stringResource(R.string.common_expense), summary.expense)
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.tx_summary_net), style = MaterialTheme.typography.titleSmall, modifier = Modifier.weight(1f))
            AmountText(summary.net, style = MaterialTheme.typography.titleMedium)
        }
        Column {
            KeyValueRow(stringResource(R.string.tx_summary_count), summary.count.toString())
            KeyValueRow(stringResource(R.string.tx_summary_average_expense), summary.averageDailyExpense.formatRupiah())
            val largest = summary.largestExpense.formatRupiah()
            val largestCategory = summary.largestExpenseCategory
            KeyValueRow(
                stringResource(R.string.tx_summary_largest_expense),
                if (largestCategory == null) largest else stringResource(R.string.tx_summary_largest_category, largest, largestCategory),
            )
        }
    }
}

/** Form transaksi dengan kategori yang sesuai jenisnya (dokumen 02 §2.3). */
class TransactionFormViewModel(
    private val transactions: TransactionRepository,
    private val wallets: WalletRepository,
    private val categories: CategoryRepository,
    private val clock: AppClock,
    private val speech: SpeechToText,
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
        val occurredAt: Long = 0L,
        val wallets: List<Wallet> = emptyList(),
        val categories: List<Category> = emptyList(),
        val error: UiText? = null,
        val isEdit: Boolean = false,
        val done: Boolean = false,
        /** Lampiran yang sudah tersimpan untuk transaksi ini. */
        val savedAttachments: List<TransactionAttachment> = emptyList(),
        /** Lampiran tersimpan yang ditandai hapus. Baru hilang saat transaksi disimpan. */
        val removedAttachmentIds: Set<Long> = emptySet(),
        /** Lampiran baru yang sudah dipilih, belum disimpan. */
        val pendingAttachments: List<AttachmentFile> = emptyList(),
        val speechAvailable: Boolean = false,
        val listening: Boolean = false,
        /** Teks sementara selama mendengarkan, sebelum hasil akhir. */
        val partialSpeech: String = "",
        val speechError: SpeechError? = null,
        val micDenied: Boolean = false,
    )

    private val zone = Periods.zone()
    private val _ui = MutableStateFlow(
        Ui(type = initialType, walletId = initialWalletId, isEdit = txId != null, occurredAt = clock.nowMillis()),
    )
    val ui: StateFlow<Ui> = _ui

    private val speechListener = object : SpeechToText.Listener {
        override fun onListening() = _ui.update { it.copy(listening = true) }
        override fun onPartial(text: String) = _ui.update { it.copy(partialSpeech = text) }
        override fun onFinal(text: String) = _ui.update {
            it.copy(listening = false, partialSpeech = "", note = appendSpoken(it.note, text))
        }
        override fun onError(error: SpeechError) = _ui.update {
            it.copy(
                listening = false,
                partialSpeech = "",
                speechError = error,
                micDenied = it.micDenied || error == SpeechError.PERMISSION_DENIED,
            )
        }
    }

    init {
        _ui.update { it.copy(speechAvailable = speech.isAvailable()) }
        viewModelScope.launch {
            val available = wallets.wallets().filter { !it.isArchived }
            _ui.update { it.copy(wallets = available, walletId = it.walletId ?: available.firstOrNull()?.id) }
        }
        if (txId != null) {
            viewModelScope.launch {
                transactions.get(txId)?.let { record ->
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
            viewModelScope.launch {
                transactions.observeAttachments(txId).collect { list ->
                    _ui.update { it.copy(savedAttachments = list) }
                }
            }
        }
        viewModelScope.launch {
            _ui.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type ->
                    when (type) {
                        TxType.INCOME -> categories.observe(CategoryKind.INCOME)
                        TxType.EXPENSE -> categories.observe(CategoryKind.EXPENSE)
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
    fun onNote(text: String) = _ui.update { it.copy(note = text.take(TransactionRules.MAX_NOTE_LENGTH)) }

    /** Pemilih tanggal memberi tengah malam UTC; tanggalnya diambil lalu jam aslinya dipertahankan. */
    fun onDatePicked(utcMillis: Long) {
        val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val time = Instant.ofEpochMilli(_ui.value.occurredAt).atZone(zone).toLocalTime()
        val millis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        _ui.update { it.copy(occurredAt = millis) }
    }

    /** Mengganti jam dan menit dengan [hour]:[minute]; tanggalnya tetap. Dipakai shortcut Pagi, Siang, Malam dan pemilih jam. */
    fun onTimeOfDay(hour: Int, minute: Int) = _ui.update { current ->
        current.copy(occurredAt = TransactionRules.withTimeOfDay(current.occurredAt, zone, hour, minute))
    }

    /**
     * Menerima berkas dari pemilih berkas. Berkas yang kosong, terlalu besar, atau melewati batas jumlah ditolak satu
     * per satu, dan yang lolos ditambahkan ke daftar baru. [unreadable] adalah jumlah berkas yang gagal dibaca.
     */
    fun onAttachmentsPicked(files: List<AttachmentFile>, unreadable: Int) = _ui.update { current ->
        val kept = current.savedAttachments.count { it.id !in current.removedAttachmentIds } + current.pendingAttachments.size
        val accepted = mutableListOf<AttachmentFile>()
        var error: UiText? = if (unreadable > 0) uiText(R.string.tx_attachment_unreadable) else null
        for (file in files) {
            val issue = TransactionRules.attachmentSizeIssue(file.bytes.size.toLong())
                ?: TransactionRules.attachmentCountIssue(kept + accepted.size + 1)
            if (issue == null) accepted += file else error = issue.toUiText()
        }
        current.copy(pendingAttachments = current.pendingAttachments + accepted, error = error ?: current.error)
    }

    fun removePendingAttachment(index: Int) = _ui.update {
        it.copy(pendingAttachments = it.pendingAttachments.filterIndexed { i, _ -> i != index })
    }

    fun removeSavedAttachment(id: Long) = _ui.update { it.copy(removedAttachmentIds = it.removedAttachmentIds + id) }

    /** Isi lampiran tersimpan untuk dibuka. Null bila sudah tidak ada. */
    suspend fun savedAttachmentFile(id: Long): AttachmentFile? = transactions.attachmentFile(id)

    fun reportError(text: UiText) = _ui.update { it.copy(error = text) }

    /** Mulai mendengarkan untuk kolom catatan. Izin mikrofon diurus layar sebelum memanggil ini. */
    fun startSpeech() {
        _ui.update { it.copy(micDenied = false, speechError = null, partialSpeech = "") }
        speech.start(speechListener)
    }

    fun stopSpeech() = speech.stop()

    fun onMicDenied() = _ui.update { it.copy(micDenied = true) }

    /** Hasil ucapan ditambahkan di belakang catatan yang sudah ada, dengan spasi, dan dibatasi panjangnya. */
    private fun appendSpoken(note: String, spoken: String): String =
        (if (note.isBlank()) spoken else "${note.trimEnd()} $spoken").take(TransactionRules.MAX_NOTE_LENGTH)

    fun save() {
        val state = _ui.value
        val walletId = state.walletId
        if (walletId == null) {
            _ui.update { it.copy(error = uiText(R.string.tx_error_wallet_required)) }
            return
        }
        val amount = MoneyInput.parse(state.amountDigits) ?: Money.ZERO
        val draft = TransactionDraft(
            type = state.type,
            amount = amount,
            walletId = walletId,
            toWalletId = if (state.type == TxType.TRANSFER) state.toWalletId else null,
            categoryId = if (state.type == TxType.TRANSFER) null else state.categoryId,
            note = state.note,
            occurredAt = state.occurredAt,
            newAttachments = state.pendingAttachments,
            removedAttachmentIds = state.removedAttachmentIds,
        )
        viewModelScope.launch {
            try {
                transactions.save(txId, draft)
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.toUiText()) }
            }
        }
    }

    fun delete() {
        val id = txId ?: return
        viewModelScope.launch {
            try {
                transactions.delete(id)
                _ui.update { it.copy(done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.toUiText()) }
            }
        }
    }

    override fun onCleared() {
        speech.release()
    }
}

@Composable
fun TransactionFormScreen(
    vm: TransactionFormViewModel,
    onBack: () -> Unit,
    onAddWallet: () -> Unit,
    onManageCategories: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val money = LocalMoneyColors.current
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Label jenis dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val typeLabels = TxType.entries.associateWith { stringResource(it.labelRes()) }
    val accentOf: (TxType) -> Color = { type ->
        when (type) {
            TxType.INCOME -> money.income
            TxType.EXPENSE -> money.expense
            TxType.TRANSFER -> primary
        }
    }
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    // Transaksi baru: langsung siap mengetik nominal.
    LaunchedEffect(Unit) { if (!ui.isEdit) runCatching { amountFocus.requestFocus() } }

    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val files = withContext(Dispatchers.IO) { uris.mapNotNull { readAttachment(context, it) } }
                vm.onAttachmentsPicked(files, unreadable = uris.size - files.size)
            }
        }
    }
    val openFile: (AttachmentFile) -> Unit = { file ->
        scope.launch {
            val opened = withContext(Dispatchers.IO) { openAttachment(context, file) }
            if (!opened) vm.reportError(uiText(R.string.tx_attachment_no_app))
        }
    }
    val openSaved: (Long) -> Unit = { id ->
        scope.launch {
            vm.savedAttachmentFile(id)?.let(openFile)
        }
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startSpeech() else vm.onMicDenied()
    }
    val onMic: () -> Unit = {
        when {
            ui.listening -> vm.stopSpeech()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                vm.startSpeech()
            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isTransfer = ui.type == TxType.TRANSFER
    val destinations = ui.wallets.filter { it.id != ui.walletId }
    val localTime = Instant.ofEpochMilli(ui.occurredAt).atZone(Periods.zone())
    val savedVisible = ui.savedAttachments.filter { it.id !in ui.removedAttachmentIds }
    val micTrailing: (@Composable () -> Unit)? = if (ui.speechAvailable) {
        {
            ActionIcon(
                if (ui.listening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                stringResource(if (ui.listening) R.string.voice_mic_stop else R.string.voice_mic_start),
                onMic,
            )
        }
    } else {
        null
    }

    DetailScaffold(
        title = if (ui.isEdit) stringResource(R.string.tx_form_title_edit) else stringResource(R.string.tx_form_title_add),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(Icons.Rounded.Delete, stringResource(R.string.tx_delete_description), { confirmDelete = true }, tint = MaterialTheme.colorScheme.error)
            }
        },
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(stringResource(R.string.common_save), vm::save, modifier = Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SegmentedChoice(
                items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                selected = ui.type,
                label = { typeLabels.getValue(it) },
                onSelect = vm::onType,
                accent = { accentOf(it) },
            )
            AppCard {
                AmountEntry(
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                    accent = accentOf(ui.type),
                    focusRequester = amountFocus,
                )
            }
            AppCard(spacing = Spacing.xl) {
                FormSection(if (isTransfer) stringResource(R.string.tx_section_from_wallet) else stringResource(R.string.common_wallet)) {
                    WalletPicker(
                        wallets = ui.wallets,
                        selectedId = ui.walletId,
                        onSelect = vm::onWallet,
                        emptyAction = EmptyAction(stringResource(R.string.tx_wallet_add_action), onAddWallet, Icons.Rounded.Add),
                    )
                }
                if (isTransfer) {
                    FormSection(stringResource(R.string.tx_section_to_wallet)) {
                        // Tanpa wallet lain, bagian ini menjelaskan kenapa kosong alih-alih hanya menampilkan label.
                        WalletPicker(
                            wallets = destinations,
                            selectedId = ui.toWalletId,
                            onSelect = vm::onToWallet,
                            emptyTitle = stringResource(R.string.tx_to_wallet_empty_title),
                            emptyMessage = when (val only = ui.wallets.singleOrNull()) {
                                null -> stringResource(R.string.tx_to_wallet_empty_message)
                                else -> stringResource(R.string.tx_to_wallet_empty_message_single, only.name)
                            },
                            emptyAction = EmptyAction(stringResource(R.string.tx_wallet_add_action), onAddWallet, Icons.Rounded.Add),
                        )
                    }
                } else {
                    FormSection(stringResource(R.string.common_category)) {
                        CategoryPicker(
                            categories = ui.categories,
                            selectedId = ui.categoryId,
                            onSelect = vm::onCategory,
                            emptyAction = EmptyAction(stringResource(R.string.tx_category_manage_action), onManageCategories, Icons.Rounded.Category),
                        )
                    }
                }
            }
            AppCard {
                SelectField(
                    label = stringResource(R.string.common_date),
                    value = DateFormat.day(ui.occurredAt),
                    icon = Icons.Rounded.CalendarMonth,
                    onClick = { showDatePicker = true },
                )
                // Waktu di field sendiri, dengan shortcut ikon di sebelahnya. Shortcut yang sedang berlaku ditandai.
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    SelectField(
                        label = stringResource(R.string.tx_time_label),
                        value = DateFormat.time(ui.occurredAt),
                        icon = Icons.Rounded.Schedule,
                        onClick = { showTimePicker = true },
                        modifier = Modifier.weight(1f),
                    )
                    listOf(
                        Triple(R.string.tx_time_morning, Icons.Rounded.WbTwilight, TransactionRules.MORNING),
                        Triple(R.string.tx_time_afternoon, Icons.Rounded.WbSunny, TransactionRules.AFTERNOON),
                        Triple(R.string.tx_time_evening, Icons.Rounded.NightsStay, TransactionRules.EVENING),
                    ).forEach { (label, icon, time) ->
                        ActionIcon(
                            icon = icon,
                            contentDescription = stringResource(label),
                            onClick = { vm.onTimeOfDay(time.first, time.second) },
                            tonal = localTime.hour == time.first && localTime.minute == time.second,
                        )
                    }
                }
                AppTextField(
                    value = ui.note,
                    onValueChange = vm::onNote,
                    label = stringResource(R.string.tx_note_label),
                    placeholder = if (isTransfer) {
                        stringResource(R.string.tx_note_placeholder_transfer)
                    } else {
                        stringResource(R.string.tx_note_placeholder_default)
                    },
                    supportingText = "${ui.note.length}/200",
                    singleLine = false,
                    trailingIcon = micTrailing,
                )
                if (ui.listening) {
                    InfoNote(ui.partialSpeech.ifBlank { stringResource(R.string.voice_listening_hint) })
                }
                ui.speechError?.takeIf { it != SpeechError.PERMISSION_DENIED }?.let {
                    InfoNote(stringResource(it.messageRes()), kind = NoteKind.Warning)
                }
                if (ui.micDenied) InfoNote(stringResource(R.string.voice_permission_denied), kind = NoteKind.Warning)
            }
            SectionCard(title = stringResource(R.string.tx_attachments_title)) {
                if (savedVisible.isEmpty() && ui.pendingAttachments.isEmpty()) {
                    EmptyHint(
                        title = stringResource(R.string.tx_attachments_empty_title),
                        message = stringResource(R.string.tx_attachments_empty_message),
                        icon = Icons.Rounded.AttachFile,
                        tone = Tone.Lavender,
                        action = EmptyAction(
                            stringResource(R.string.tx_attachments_add),
                            { pickFiles.launch(arrayOf("*/*")) },
                            Icons.Rounded.AttachFile,
                        ),
                    )
                } else {
                    ListCard {
                        savedVisible.forEachIndexed { index, item ->
                            if (index > 0) ListDivider()
                            AttachmentRow(
                                name = item.fileName,
                                sizeBytes = item.sizeBytes,
                                mimeType = item.mimeType,
                                onOpen = { openSaved(item.id) },
                                onRemove = { vm.removeSavedAttachment(item.id) },
                            )
                        }
                        ui.pendingAttachments.forEachIndexed { index, file ->
                            if (savedVisible.isNotEmpty() || index > 0) ListDivider()
                            AttachmentRow(
                                name = file.fileName,
                                sizeBytes = file.bytes.size.toLong(),
                                mimeType = file.mimeType,
                                onOpen = { openFile(file) },
                                onRemove = { vm.removePendingAttachment(index) },
                            )
                        }
                    }
                    AppButton(
                        text = stringResource(R.string.tx_attachments_add),
                        onClick = { pickFiles.launch(arrayOf("*/*")) },
                        variant = ButtonVariant.Outline,
                        size = ButtonSize.Medium,
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }

    if (showDatePicker) {
        val pickerState = rememberDatePickerState(initialSelectedDateMillis = ui.occurredAt)
        val pickerColors = DatePickerDefaults.colors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            shape = MaterialTheme.shapes.extraLarge,
            colors = pickerColors,
            confirmButton = {
                AppButton(
                    stringResource(R.string.tx_date_confirm),
                    onClick = {
                        pickerState.selectedDateMillis?.let(vm::onDatePicked)
                        showDatePicker = false
                    },
                    variant = ButtonVariant.Text,
                )
            },
            dismissButton = { AppButton(stringResource(R.string.common_cancel), { showDatePicker = false }, variant = ButtonVariant.Text) },
        ) {
            DatePicker(state = pickerState, colors = pickerColors)
        }
    }

    if (showTimePicker) {
        val timeState = rememberTimePickerState(initialHour = localTime.hour, initialMinute = localTime.minute, is24Hour = true)
        SoftDialog(
            title = stringResource(R.string.tx_time_label),
            onDismissRequest = { showTimePicker = false },
            icon = Icons.Rounded.Schedule,
            tone = Tone.Lavender,
            confirmLabel = stringResource(R.string.tx_time_confirm),
            onConfirm = {
                vm.onTimeOfDay(timeState.hour, timeState.minute)
                showTimePicker = false
            },
        ) {
            TimePicker(state = timeState)
        }
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.tx_delete_confirm_title),
            text = stringResource(R.string.tx_delete_confirm_message),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                vm.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}

/** Satu baris lampiran: nama dan ukuran, ketuk untuk membuka, tombol tutup untuk menghapus dari daftar. */
@Composable
private fun AttachmentRow(
    name: String,
    sizeBytes: Long,
    mimeType: String,
    onOpen: () -> Unit,
    onRemove: () -> Unit,
) {
    ListRow(
        title = name,
        subtitle = "${formatSize(sizeBytes)} · $mimeType",
        leading = { IconBadge(Icons.Rounded.AttachFile, Tone.Lavender) },
        trailing = { ActionIcon(Icons.Rounded.Close, stringResource(R.string.tx_attachment_remove), onRemove) },
        onClick = onOpen,
    )
}

@Composable
private fun formatSize(bytes: Long): String = if (bytes < 1024L * 1024L) {
    stringResource(R.string.tx_attachment_size_kb, (bytes / 1024L).coerceAtLeast(1L))
} else {
    stringResource(R.string.tx_attachment_size_mb, bytes / (1024.0 * 1024.0))
}
