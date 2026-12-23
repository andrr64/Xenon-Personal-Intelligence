@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.andreas.xenon.feature.transactions.form

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.state.launchMutation
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.ExchangeRate
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TransactionAttachment
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.repository.CategoryRepository
import com.andreas.xenon.domain.repository.ExchangeRateRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic
import com.andreas.xenon.domain.usecase.transaction.TransactionRules
import java.time.Instant
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Cara mengisi nominal transaksi: langsung menulis jumlah atau dari target saldo akhir. */
enum class AmountEntryMode {
    DIRECT,
    DELTA,
}

/** Form transaksi dengan kategori yang sesuai jenisnya (dokumen 02 §2.3). */
class TransactionFormViewModel(
    private val transactions: TransactionRepository,
    private val wallets: WalletRepository,
    private val categories: CategoryRepository,
    private val fx: ExchangeRateRepository,
    private val clock: AppClock,
    private val txId: Long?,
    private val initialWalletId: Long?,
    private val initialType: TxType,
) : ViewModel() {
    data class Ui(
        val type: TxType = TxType.EXPENSE,
        val amountMode: AmountEntryMode = AmountEntryMode.DIRECT,
        /** Nominal dalam mata uang [currency], dalam satuan utuh. Rupiah tanpa kurs memakai nilai yang sama. */
        val amountDigits: String = "",
        /** Digit saldo akhir saat dalam mode delta. */
        val targetBalanceDigits: String = "",
        val walletId: Long? = null,
        val toWalletId: Long? = null,
        val categoryId: Long? = null,
        val selectedCategoryIds: List<Long> = emptyList(),
        val categoryAllocations: Map<Long, String> = emptyMap(),
        val note: String = "",
        val occurredAt: Long = 0L,
        val wallets: List<Wallet> = emptyList(),
        val walletBalances: Map<Long, Money> = emptyMap(),
        val categories: List<Category> = emptyList(),
        val error: UiText? = null,
        val deltaError: UiText? = null,
        val isEdit: Boolean = false,
        val busy: Boolean = false,
        val done: Boolean = false,
        val savedAttachments: List<TransactionAttachment> = emptyList(),
        val removedAttachmentIds: Set<Long> = emptySet(),
        val pendingAttachments: List<AttachmentFile> = emptyList(),
        val currency: Currency = Currency.IDR,
        val rate: ExchangeRate? = null,
        val rateLoading: Boolean = false,
        val rateError: UiText? = null,
        val manualRate: String = "",
        val previewIdr: Money? = null,
    ) {
        val totalAllocatedMinor: Long
            get() = selectedCategoryIds.sumOf { id ->
                MoneyInput.parse(categoryAllocations[id].orEmpty())?.minor ?: 0L
            }

        val transactionTotalMinor: Long
            get() = previewIdr?.minor ?: (MoneyInput.parse(amountDigits)?.minor ?: 0L)

        val splitDifferenceMinor: Long
            get() = transactionTotalMinor - totalAllocatedMinor

        val isSplitBalanced: Boolean
            get() = selectedCategoryIds.size <= 1 || splitDifferenceMinor == 0L
    }

    private val zone = Periods.zone()
    private val _ui = MutableStateFlow(
        Ui(type = initialType, walletId = initialWalletId, isEdit = txId != null, occurredAt = clock.nowMillis()),
    )
    val ui: StateFlow<Ui> = _ui

    init {
        viewModelScope.launch {
            wallets.observeWallets().collect { list ->
                val available = list.map { it.wallet }.filter { !it.isArchived }
                val balances = list.associate { it.wallet.id to it.balance }
                val shouldSetCurrency = txId == null && _ui.value.wallets.isEmpty()
                val targetWalletId = _ui.value.walletId ?: available.firstOrNull()?.id
                _ui.update { current ->
                    current.copy(wallets = available, walletId = targetWalletId, walletBalances = balances)
                        .recalculateDelta()
                }
                if (shouldSetCurrency) {
                    available.firstOrNull { it.id == targetWalletId }?.let { setCurrency(it.currency) }
                }
            }
        }
        if (txId != null) {
            viewModelScope.launch { loadExisting(txId) }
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
                        TxType.TRANSFER -> flowOf(emptyList())
                    }
                }
                .collect { list -> _ui.update { it.copy(categories = list.filter { c -> !c.isArchived }) } }
        }
    }

    private suspend fun loadExisting(id: Long) {
        val record = transactions.get(id) ?: return
        val saved = record.fx
        val (selectedIds, rawAllocations) = TransactionFormLogic.initialCategorySelection(record.splits, record.categoryId)
        val allocations = if (record.splits.isEmpty() && record.categoryId != null) {
            mapOf(record.categoryId to record.amount.minor.toString())
        } else {
            rawAllocations
        }
        _ui.update {
            it.copy(
                type = record.type,
                amountDigits = if (saved.currency == Currency.IDR) {
                    record.amount.minor.toString()
                } else {
                    TransactionFormLogic.originalDigitsFromMinor(saved.originalAmount, saved.currency)
                },
                walletId = record.walletId,
                toWalletId = record.toWalletId,
                categoryId = record.categoryId,
                selectedCategoryIds = selectedIds,
                categoryAllocations = allocations,
                note = record.note,
                occurredAt = record.occurredAt,
                currency = saved.currency,
                // Kurs tersimpan dipakai apa adanya; mengubah tanggal akan mengambil kurs baru.
                rate = saved.idrPerUnit?.let { rate ->
                    val day = Instant.ofEpochMilli(record.occurredAt).atZone(zone).toLocalDate()
                    ExchangeRate(saved.currency, day, rate, day, saved.source ?: RateSource.CACHE)
                },
                manualRate = if (saved.source == RateSource.MANUAL) saved.idrPerUnit?.toPlainString().orEmpty() else "",
            ).withPreview()
        }
    }

    fun onType(value: TxType) = _ui.update { current ->
        val newMode = if (value == TxType.TRANSFER) AmountEntryMode.DIRECT else current.amountMode
        val newSelected = if (value == TxType.TRANSFER) {
            emptyList()
        } else {
            current.selectedCategoryIds.filter { id -> current.categories.any { it.id == id } }
        }
        val newAllocations = if (value == TxType.TRANSFER) emptyMap() else current.categoryAllocations.filterKeys { it in newSelected }
        val keepCategory = newSelected.contains(current.categoryId)
        current.copy(
            type = value,
            amountMode = newMode,
            categoryId = if (value == TxType.TRANSFER || !keepCategory) newSelected.firstOrNull() else current.categoryId,
            selectedCategoryIds = newSelected,
            categoryAllocations = newAllocations,
            toWalletId = if (value == TxType.TRANSFER) current.toWalletId else null,
            error = null,
        ).recalculateDelta()
    }

    fun onAmount(digits: String) = _ui.update { current ->
        val cleanDigits = MoneyInput.digitsOnly(digits)
        val updatedAllocations = if (current.selectedCategoryIds.size == 1) {
            mapOf(current.selectedCategoryIds.first() to cleanDigits)
        } else {
            current.categoryAllocations
        }
        current.copy(amountDigits = cleanDigits, categoryAllocations = updatedAllocations, error = null).withPreview()
    }

    fun onAmountMode(mode: AmountEntryMode) = _ui.update { current ->
        if (current.type == TxType.TRANSFER) return@update current.copy(amountMode = AmountEntryMode.DIRECT)
        if (mode == current.amountMode) return@update current
        val currentBalance = current.walletBalances[current.walletId] ?: Money.ZERO
        val currentAmount = MoneyInput.parse(current.amountDigits)?.minor ?: 0L
        val newTargetDigits = if (mode == AmountEntryMode.DELTA && currentAmount > 0L) {
            TransactionFormLogic.suggestedTargetMinor(current.type, currentBalance, currentAmount).toString()
        } else {
            current.targetBalanceDigits
        }
        current.copy(amountMode = mode, targetBalanceDigits = newTargetDigits, error = null).recalculateDelta()
    }

    fun onTargetBalance(digits: String) = _ui.update { current ->
        current.copy(targetBalanceDigits = MoneyInput.digitsOnly(digits), error = null).recalculateDelta()
    }

    fun onWallet(id: Long) {
        _ui.update {
            val updated = it.copy(walletId = id, error = null)
            if (updated.amountMode == AmountEntryMode.DELTA) updated.recalculateDelta() else updated
        }
        // Memilih dompet lain mengikuti mata uang bawaannya, kecuali transaksi yang sudah ada.
        if (txId == null) {
            _ui.value.wallets.firstOrNull { it.id == id }?.let { setCurrency(it.currency) }
        }
    }

    fun onToWallet(id: Long) = _ui.update { it.copy(toWalletId = id, error = null) }

    fun onCategoryToggle(id: Long) = _ui.update { current ->
        val selected = current.selectedCategoryIds.toMutableList()
        val allocations = current.categoryAllocations.toMutableMap()
        val totalMinor = MoneyInput.parse(current.amountDigits)?.minor ?: 0L
        if (id in selected) {
            selected.remove(id)
            allocations.remove(id)
            if (selected.size == 1) allocations[selected.first()] = current.amountDigits
        } else {
            selected.add(id)
            if (selected.size == 1) {
                allocations[id] = current.amountDigits
            } else if (selected.size > 1 && totalMinor > 0L) {
                allocations.putAll(TransactionFormLogic.allocationsForEqualSplit(selected, totalMinor))
            }
        }
        current.copy(
            categoryId = selected.firstOrNull(),
            selectedCategoryIds = selected,
            categoryAllocations = allocations,
            error = null,
        )
    }

    fun onCategory(id: Long) = onCategoryToggle(id)

    fun onSplitAllocationChange(categoryId: Long, digits: String) = _ui.update { current ->
        val updated = current.categoryAllocations.toMutableMap()
        updated[categoryId] = MoneyInput.digitsOnly(digits)
        current.copy(categoryAllocations = updated, error = null)
    }

    fun splitEvenly() = _ui.update { current ->
        val selected = current.selectedCategoryIds
        val totalMinor = MoneyInput.parse(current.amountDigits)?.minor ?: 0L
        if (selected.isEmpty() || totalMinor <= 0L) return@update current
        current.copy(categoryAllocations = TransactionFormLogic.allocationsForEqualSplit(selected, totalMinor), error = null)
    }

    fun createCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: String?,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val newId = categories.create(name, kind, iconKey, colorHex)
                onCategoryToggle(newId)
                onDone()
            } catch (e: UserMessageException) {
                _ui.update { it.copy(error = e.toUiText()) }
            }
        }
    }

    fun onNote(text: String) = _ui.update { it.copy(note = text.take(TransactionRules.MAX_NOTE_LENGTH)) }

    /** Memilih mata uang nominal. Rupiah tidak memerlukan kurs; mata uang lain mengambil kurs untuk tanggalnya. */
    fun onCurrency(currency: Currency) = setCurrency(currency)

    /** Kurs yang diisi sendiri. Hanya angka, titik, dan koma yang diterima. Kosong kembali ke kurs otomatis. */
    fun onManualRate(text: String) = _ui.update {
        it.copy(manualRate = TransactionFormLogic.sanitizeManualRateInput(text), error = null).withPreview()
    }

    /** Pemilih tanggal memberi tengah malam UTC; tanggalnya diambil lalu jam aslinya dipertahankan. */
    fun onDatePicked(utcMillis: Long) {
        val merged = Periods.mergeUtcDateAndTime(_ui.value.occurredAt, utcMillis, zone)
        _ui.update { it.copy(occurredAt = merged) }
        loadRate()
    }

    /** Mengganti jam dan menit dengan [hour]:[minute]; tanggalnya tetap. Dipakai shortcut Pagi, Siang, Malam dan pemilih jam. */
    fun onTimeOfDay(hour: Int, minute: Int) = _ui.update { current ->
        current.copy(occurredAt = TransactionRules.withTimeOfDay(current.occurredAt, zone, hour, minute))
    }

    /** Menerima berkas dari pemilih berkas dan menyaring berkas kosong, terlalu besar, atau berlebih. */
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

    suspend fun savedAttachmentFile(id: Long): AttachmentFile? = transactions.attachmentFile(id)

    fun reportError(text: UiText) = _ui.update { it.copy(error = text) }

    fun save() {
        val state = _ui.value
        if (state.busy || state.done) return
        val draft = when (val resolved = state.toValidatedDraft()) {
            is DraftResolution.Ready -> resolved.draft
            is DraftResolution.Invalid -> {
                _ui.update { it.copy(error = resolved.error) }
                return
            }
        }
        launchMutation(
            state = _ui,
            onStart = { it.copy(busy = true, error = null) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            transactions.save(txId, draft)
            _ui.update { it.copy(busy = false, done = true) }
        }
    }

    fun delete() {
        val id = txId ?: return
        val state = _ui.value
        if (state.busy || state.done) return
        launchMutation(
            state = _ui,
            onStart = { it.copy(busy = true, error = null) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            transactions.delete(id)
            _ui.update { it.copy(busy = false, done = true) }
        }
    }

    private fun setCurrency(currency: Currency) {
        _ui.update { it.copy(currency = currency, rate = null, rateError = null, manualRate = "", error = null).withPreview() }
        loadRate()
    }

    /** Mengambil kurs untuk mata uang dan tanggal transaksi saat ini. Rupiah tidak perlu kurs. */
    private fun loadRate() {
        val state = _ui.value
        val currency = state.currency
        if (currency == Currency.IDR) {
            _ui.update { it.copy(rate = null, rateLoading = false, rateError = null).withPreview() }
            return
        }
        val date = Instant.ofEpochMilli(state.occurredAt).atZone(zone).toLocalDate()
        _ui.update { it.copy(rateLoading = true, rateError = null) }
        viewModelScope.launch {
            try {
                val rate = fx.rateOn(currency, date)
                _ui.update {
                    if (it.currency == currency) it.copy(rate = rate, rateLoading = false).withPreview() else it.copy(rateLoading = false)
                }
            } catch (e: UserMessageException) {
                _ui.update {
                    if (it.currency == currency) it.copy(rate = null, rateLoading = false, rateError = e.toUiText()) else it
                }
            }
        }
    }
}
