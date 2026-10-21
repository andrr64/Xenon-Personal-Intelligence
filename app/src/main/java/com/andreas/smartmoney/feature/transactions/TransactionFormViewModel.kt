package com.andreas.smartmoney.feature.transactions

import androidx.compose.material.icons.rounded.Category
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.usecase.TransactionRules
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TransactionAttachment
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import java.time.Instant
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
