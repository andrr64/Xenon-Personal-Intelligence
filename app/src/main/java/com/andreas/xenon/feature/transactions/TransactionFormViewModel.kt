@file:OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)

package com.andreas.xenon.feature.transactions

import androidx.compose.material.icons.rounded.Category
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.domain.usecase.TransactionRules
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.CategoryRepository
import com.andreas.xenon.domain.repository.ExchangeRateRepository
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.ExchangeRate
import com.andreas.xenon.domain.model.RateSource
import com.andreas.xenon.domain.model.TransactionAttachment
import com.andreas.xenon.domain.model.TransactionDraft
import com.andreas.xenon.domain.model.TxFx
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.speech.SpeechError
import com.andreas.xenon.domain.speech.SpeechToText
import com.andreas.xenon.domain.usecase.FxRules
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import java.math.BigDecimal
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Form transaksi dengan kategori yang sesuai jenisnya (dokumen 02 §2.3). */
enum class AmountEntryMode {
    DIRECT,
    DELTA,
}

class TransactionFormViewModel(
    private val transactions: TransactionRepository,
    private val wallets: WalletRepository,
    private val categories: CategoryRepository,
    private val fx: ExchangeRateRepository,
    private val clock: AppClock,
    private val speech: SpeechToText,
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
        /** Mata uang nominal yang dimasukkan. Rupiah bila transaksi tidak memakai kurs. */
        val currency: Currency = Currency.IDR,
        /** Kurs otomatis untuk tanggal transaksi. Null selama memuat, atau bila tidak ada kurs. */
        val rate: ExchangeRate? = null,
        val rateLoading: Boolean = false,
        val rateError: UiText? = null,
        /** Kurs yang diisi sendiri (rupiah per satuan). Kosong berarti memakai kurs otomatis. */
        val manualRate: String = "",
        /** Perkiraan rupiah untuk nominal yang diisi, dengan kurs yang sedang dipakai. */
        val previewIdr: Money? = null,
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
            wallets.observeWallets().collect { list ->
                val available = list.map { it.wallet }.filter { !it.isArchived }
                val balances = list.associate { it.wallet.id to it.balance }
                val shouldSetCurrency = txId == null && _ui.value.wallets.isEmpty()
                val targetWalletId = _ui.value.walletId ?: available.firstOrNull()?.id
                _ui.update { current ->
                    current.copy(
                        wallets = available,
                        walletId = targetWalletId,
                        walletBalances = balances,
                    ).recalculateDelta()
                }
                if (shouldSetCurrency) {
                    available.firstOrNull { it.id == targetWalletId }?.let { setCurrency(it.currency) }
                }
            }
        }
        if (txId != null) {
            viewModelScope.launch {
                transactions.get(txId)?.let { record ->
                    val saved = record.fx
                    _ui.update {
                        it.copy(
                            type = record.type,
                            amountDigits = if (saved.currency == Currency.IDR) {
                                record.amount.minor.toString()
                            } else {
                                (saved.originalAmount ?: 0L).div(pow10(saved.currency.digits)).toString()
                            },
                            walletId = record.walletId,
                            toWalletId = record.toWalletId,
                            categoryId = record.categoryId,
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
        val newMode = if (value == TxType.TRANSFER) AmountEntryMode.DIRECT else current.amountMode
        current.copy(
            type = value,
            amountMode = newMode,
            categoryId = if (value == TxType.TRANSFER || !keepCategory) null else current.categoryId,
            toWalletId = if (value == TxType.TRANSFER) current.toWalletId else null,
            error = null,
        ).recalculateDelta()
    }

    fun onAmount(digits: String) = _ui.update {
        it.copy(amountDigits = MoneyInput.digitsOnly(digits), error = null).withPreview()
    }

    fun onAmountMode(mode: AmountEntryMode) = _ui.update { current ->
        if (current.type == TxType.TRANSFER) {
            return@update current.copy(amountMode = AmountEntryMode.DIRECT)
        }
        if (mode == current.amountMode) return@update current

        val currentBalance = current.walletBalances[current.walletId] ?: Money.ZERO
        val currentAmount = MoneyInput.parse(current.amountDigits)?.minor ?: 0L

        val newTargetDigits = if (mode == AmountEntryMode.DELTA) {
            if (currentAmount > 0L) {
                val target = when (current.type) {
                    TxType.EXPENSE -> (currentBalance.minor - currentAmount).coerceAtLeast(0L)
                    TxType.INCOME -> currentBalance.minor + currentAmount
                    TxType.TRANSFER -> currentBalance.minor
                }
                target.toString()
            } else {
                current.targetBalanceDigits
            }
        } else {
            current.targetBalanceDigits
        }

        current.copy(
            amountMode = mode,
            targetBalanceDigits = newTargetDigits,
            error = null,
        ).recalculateDelta()
    }

    fun onTargetBalance(digits: String) = _ui.update { current ->
        val cleanDigits = MoneyInput.digitsOnly(digits)
        current.copy(targetBalanceDigits = cleanDigits, error = null).recalculateDelta()
    }

    fun onWallet(id: Long) {
        _ui.update {
            val updated = it.copy(walletId = id, error = null)
            if (updated.amountMode == AmountEntryMode.DELTA) {
                updated.recalculateDelta()
            } else {
                updated
            }
        }
        // Memilih dompet lain mengikuti mata uang bawaannya, kecuali transaksi yang sudah ada.
        if (txId == null) {
            _ui.value.wallets.firstOrNull { it.id == id }?.let { setCurrency(it.currency) }
        }
    }

    fun onToWallet(id: Long) = _ui.update { it.copy(toWalletId = id, error = null) }
    fun onCategory(id: Long) = _ui.update { it.copy(categoryId = id, error = null) }
    fun onNote(text: String) = _ui.update { it.copy(note = text.take(TransactionRules.MAX_NOTE_LENGTH)) }

    /** Memilih mata uang nominal. Rupiah tidak memerlukan kurs; mata uang lain mengambil kurs untuk tanggalnya. */
    fun onCurrency(currency: Currency) = setCurrency(currency)

    /** Kurs yang diisi sendiri. Hanya angka, titik, dan koma yang diterima. Kosong kembali ke kurs otomatis. */
    fun onManualRate(text: String) = _ui.update {
        it.copy(manualRate = text.filter { ch -> ch.isDigit() || ch == '.' || ch == ',' }.take(MAX_RATE_CHARS), error = null)
            .withPreview()
    }

    /** Pemilih tanggal memberi tengah malam UTC; tanggalnya diambil lalu jam aslinya dipertahankan. */
    fun onDatePicked(utcMillis: Long) {
        val date = Instant.ofEpochMilli(utcMillis).atZone(ZoneOffset.UTC).toLocalDate()
        val time = Instant.ofEpochMilli(_ui.value.occurredAt).atZone(zone).toLocalTime()
        val millis = date.atTime(time).atZone(zone).toInstant().toEpochMilli()
        _ui.update { it.copy(occurredAt = millis) }
        loadRate()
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

    private fun Ui.recalculateDelta(): Ui {
        if (amountMode != AmountEntryMode.DELTA || type == TxType.TRANSFER) {
            return copy(deltaError = null)
        }
        val currentBalance = walletBalances[walletId] ?: Money.ZERO
        if (targetBalanceDigits.isEmpty()) {
            return copy(amountDigits = "", deltaError = null).withPreview()
        }
        val targetMinor = MoneyInput.parse(targetBalanceDigits)?.minor ?: 0L

        return when (type) {
            TxType.EXPENSE -> {
                if (targetMinor >= currentBalance.minor) {
                    copy(
                        amountDigits = "",
                        deltaError = uiText(
                            R.string.tx_delta_error_expense_too_high,
                            currentBalance.formatRupiah(),
                        ),
                    ).withPreview()
                } else {
                    val expenseMinor = currentBalance.minor - targetMinor
                    copy(
                        amountDigits = expenseMinor.toString(),
                        deltaError = null,
                    ).withPreview()
                }
            }
            TxType.INCOME -> {
                if (targetMinor <= currentBalance.minor) {
                    copy(
                        amountDigits = "",
                        deltaError = uiText(
                            R.string.tx_delta_error_income_too_low,
                            currentBalance.formatRupiah(),
                        ),
                    ).withPreview()
                } else {
                    val incomeMinor = targetMinor - currentBalance.minor
                    copy(
                        amountDigits = incomeMinor.toString(),
                        deltaError = null,
                    ).withPreview()
                }
            }
            TxType.TRANSFER -> copy(deltaError = null)
        }
    }

    fun save() {
        val state = _ui.value
        if (state.busy || state.done) return
        if (state.amountMode == AmountEntryMode.DELTA && state.type != TxType.TRANSFER) {
            if (state.targetBalanceDigits.isEmpty()) {
                _ui.update { it.copy(error = uiText(R.string.tx_delta_error_empty)) }
                return
            }
            if (state.deltaError != null) {
                _ui.update { it.copy(error = state.deltaError) }
                return
            }
        }
        val walletId = state.walletId
        if (walletId == null) {
            _ui.update { it.copy(error = uiText(R.string.tx_error_wallet_required)) }
            return
        }
        val fxValue: TxFx
        val amount: Money
        if (state.currency == Currency.IDR) {
            amount = MoneyInput.parse(state.amountDigits) ?: Money.ZERO
            fxValue = TxFx.RUPIAH
        } else {
            val originalMinor = (MoneyInput.parse(state.amountDigits)?.minor ?: 0L) * pow10(state.currency.digits)
            val manual = state.manualRate.toRateOrNull()
            val rateValue = manual ?: state.rate?.idrPerUnit
            if (rateValue == null) {
                _ui.update { it.copy(error = uiText(R.string.tx_fx_rate_required)) }
                return
            }
            amount = FxRules.toIdr(originalMinor, state.currency, rateValue)
            val source = if (manual != null) RateSource.MANUAL else state.rate?.source ?: RateSource.AUTO
            fxValue = TxFx(state.currency, originalMinor, rateValue, source)
        }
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
            fx = fxValue,
        )
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                transactions.save(txId, draft)
                _ui.update { it.copy(busy = false, done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText()) }
            }
        }
    }

    fun delete() {
        val id = txId ?: return
        val state = _ui.value
        if (state.busy || state.done) return
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                transactions.delete(id)
                _ui.update { it.copy(busy = false, done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText()) }
            }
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
        val date: LocalDate = Instant.ofEpochMilli(state.occurredAt).atZone(zone).toLocalDate()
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

    /** Perkiraan rupiah dihitung ulang setiap nominal, kurs, atau mata uang berubah. */
    private fun Ui.withPreview(): Ui {
        if (currency == Currency.IDR) return copy(previewIdr = null)
        val whole = MoneyInput.parse(amountDigits)?.minor ?: return copy(previewIdr = null)
        val rateValue = manualRate.toRateOrNull() ?: rate?.idrPerUnit ?: return copy(previewIdr = null)
        return copy(previewIdr = FxRules.toIdr(whole * pow10(currency.digits), currency, rateValue))
    }

    private fun String.toRateOrNull(): BigDecimal? =
        replace(',', '.').toBigDecimalOrNull()?.takeIf { FxRules.isValidRate(it) }

    override fun onCleared() {
        speech.release()
    }

    private companion object {
        const val MAX_RATE_CHARS = 16
    }
}

/** 10 pangkat [digits]: faktor satuan terkecil untuk satu satuan utuh mata uang. */
private fun pow10(digits: Int): Long {
    var factor = 1L
    repeat(digits) { factor *= 10 }
    return factor
}
