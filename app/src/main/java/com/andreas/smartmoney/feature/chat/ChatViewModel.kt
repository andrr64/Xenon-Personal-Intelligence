package com.andreas.smartmoney.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.assistant.Assistant
import com.andreas.smartmoney.domain.assistant.InputSource
import com.andreas.smartmoney.domain.assistant.Interpretation
import com.andreas.smartmoney.domain.assistant.Problem
import com.andreas.smartmoney.domain.assistant.ToolReply
import com.andreas.smartmoney.domain.assistant.ToolSpec
import com.andreas.smartmoney.domain.assistant.Utterance
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class MicPermission { UNKNOWN, DENIED, BLOCKED }

enum class ProposalStatus { PENDING, CONFIRMING, SAVED, DECLINED, FAILED }

/** Satu entri riwayat chat. */
sealed interface ChatItem {
    val id: Long

    data class User(override val id: Long, val text: String, val viaVoice: Boolean) : ChatItem

    /** Jawaban akhir sebuah tool; ditampilkan sebagai widget hasilnya. */
    data class Reply(override val id: Long, val reply: ToolReply) : ChatItem

    /** Usulan yang mengubah data. Tombol Simpan/Batal aktif selama [status] PENDING. */
    data class Proposal(
        override val id: Long,
        val pending: Interpretation.NeedsConfirmation,
        val status: ProposalStatus,
    ) : ChatItem
}

/**
 * State layar chat. Riwayat hanya hidup di memori ViewModel, yang mati saat aplikasi terkunci
 * (UnlockedScope), jadi percakapan keuangan tidak tersimpan di disk (ADR-015).
 *
 * Aturan: hanya satu usulan yang boleh menunggu. Pesan baru membatalkan usulan sebelumnya, dan
 * penulisan data hanya terjadi lewat [confirm] untuk usulan yang masih PENDING.
 */
class ChatViewModel(
    private val assistant: Assistant,
    private val speech: SpeechToText,
    remoteAllowed: Flow<Boolean>,
    private val setRemoteAllowed: (Boolean) -> Unit,
    aiModelSelected: Flow<Boolean>,
    /** Batas diam tanpa kabar dari pengenal suara sebelum sesi dihentikan paksa. */
    private val listenTimeoutMs: Long = LISTEN_TIMEOUT_MS,
) : ViewModel() {
    data class Ui(
        val items: List<ChatItem> = emptyList(),
        val draft: String = "",
        val working: Boolean = false,
        val listening: Boolean = false,
        val partial: String = "",
        val speechAvailable: Boolean = true,
        val speechError: SpeechError? = null,
        val micPermission: MicPermission = MicPermission.UNKNOWN,
        val tools: List<ToolSpec> = emptyList(),
        val remoteAllowed: Boolean = false,
        val aiModelSelected: Boolean = false,
        val askingConsent: Boolean = false,
    )

    private val _ui = MutableStateFlow(Ui(speechAvailable = speech.isAvailable(), tools = assistant.tools))
    val ui: StateFlow<Ui> = _ui

    private var nextId = 1L

    init {
        viewModelScope.launch { remoteAllowed.collect { allowed -> _ui.update { it.copy(remoteAllowed = allowed) } } }
        viewModelScope.launch { aiModelSelected.collect { ready -> _ui.update { it.copy(aiModelSelected = ready) } } }
    }

    // ---------- tulis dan kirim

    fun onDraft(text: String) = _ui.update { it.copy(draft = text.take(MAX_LENGTH)) }

    fun send() = submit(_ui.value.draft, InputSource.TEXT)

    private fun submit(raw: String, source: InputSource) {
        val text = raw.trim()
        if (text.isEmpty()) return
        if (_ui.value.working) {
            // Jangan buang ucapan: taruh di kolom tulis supaya pengguna bisa mengirimnya setelah yang sebelumnya selesai.
            _ui.update { it.copy(draft = text.take(MAX_LENGTH)) }
            return
        }
        declinePending()
        val userItem = ChatItem.User(newId(), text, viaVoice = source == InputSource.VOICE)
        _ui.update { it.copy(items = (it.items + userItem).capped(), draft = "", working = true, speechError = null) }
        viewModelScope.launch {
            val result = try {
                assistant.interpret(Utterance(text, source))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Interpretation.Rejected(Problem.FAILED)
            }
            val item: ChatItem = when (result) {
                is Interpretation.Answer -> ChatItem.Reply(newId(), result.reply)
                is Interpretation.Rejected -> ChatItem.Reply(newId(), ToolReply.Failure(result.problem, result.detail, result.param))
                is Interpretation.NeedsConfirmation -> ChatItem.Proposal(newId(), result, ProposalStatus.PENDING)
            }
            _ui.update { it.copy(items = (it.items + item).capped(), working = false) }
        }
    }

    // ---------- konfirmasi

    /** Pengguna menyetujui usulan [id]. Hanya usulan PENDING yang bisa dijalankan, dan hanya sekali. */
    fun confirm(id: Long) {
        val proposal = _ui.value.items.filterIsInstance<ChatItem.Proposal>().firstOrNull { it.id == id }
        if (proposal == null || proposal.status != ProposalStatus.PENDING) return
        setStatus(id, ProposalStatus.CONFIRMING)
        viewModelScope.launch {
            val reply = try {
                assistant.confirm(proposal.pending)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                ToolReply.Failure(Problem.FAILED)
            }
            val ok = reply !is ToolReply.Failure
            _ui.update { state ->
                state.copy(
                    items = (state.items.map { item ->
                        if (item is ChatItem.Proposal && item.id == id) {
                            item.copy(status = if (ok) ProposalStatus.SAVED else ProposalStatus.FAILED)
                        } else {
                            item
                        }
                    } + ChatItem.Reply(newId(), reply)).capped(),
                )
            }
        }
    }

    fun decline(id: Long) {
        val proposal = _ui.value.items.filterIsInstance<ChatItem.Proposal>().firstOrNull { it.id == id }
        if (proposal == null || proposal.status != ProposalStatus.PENDING) return
        assistant.decline(proposal.pending)
        setStatus(id, ProposalStatus.DECLINED)
    }

    private fun declinePending() {
        _ui.value.items.filterIsInstance<ChatItem.Proposal>()
            .filter { it.status == ProposalStatus.PENDING }
            .forEach { decline(it.id) }
    }

    private fun setStatus(id: Long, status: ProposalStatus) = _ui.update { state ->
        state.copy(items = state.items.map { if (it is ChatItem.Proposal && it.id == id) it.copy(status = status) else it })
    }

    /** Menghapus riwayat. Usulan yang menunggu dibatalkan dulu. */
    fun clear() {
        declinePending()
        _ui.update { it.copy(items = emptyList(), draft = "") }
    }

    // ---------- suara

    private val listener = object : SpeechToText.Listener {
        override fun onListening() {
            _ui.update { it.copy(listening = true, speechError = null) }
            armWatchdog()
        }

        override fun onPartial(text: String) {
            _ui.update { it.copy(partial = text) }
            armWatchdog()
        }

        override fun onFinal(text: String) {
            watchdog?.cancel()
            _ui.update { it.copy(listening = false, partial = "") }
            submit(text, InputSource.VOICE)
        }

        override fun onError(error: SpeechError) {
            watchdog?.cancel()
            _ui.update {
                it.copy(
                    listening = false,
                    partial = "",
                    speechError = error,
                    micPermission = if (error == SpeechError.PERMISSION_DENIED) MicPermission.DENIED else it.micPermission,
                )
            }
        }
    }

    private var watchdog: Job? = null

    /**
     * Pengaman: bila pengenal suara tidak memberi kabar apa pun selama [listenTimeoutMs], sesi dibatalkan dan
     * pengguna diberi tahu, supaya layar tidak terjebak di "mendengarkan". Dimulai ulang tiap ada kabar.
     */
    private fun armWatchdog() {
        watchdog?.cancel()
        watchdog = viewModelScope.launch {
            delay(listenTimeoutMs)
            if (_ui.value.listening) {
                speech.cancel()
                _ui.update { it.copy(listening = false, partial = "", speechError = SpeechError.NO_SPEECH) }
            }
        }
    }

    /** Dipanggil layar setelah izin mikrofon dipastikan ada. */
    fun startListening() {
        _ui.update { it.copy(micPermission = MicPermission.UNKNOWN, speechError = null, partial = "", listening = true) }
        armWatchdog()
        speech.start(listener)
    }

    fun stopListening() = speech.stop()

    fun onMicPermissionDenied(blocked: Boolean) = _ui.update {
        it.copy(micPermission = if (blocked) MicPermission.BLOCKED else MicPermission.DENIED)
    }

    // ---------- izin AI (ADR-014)

    /** Menyalakan meminta persetujuan eksplisit dulu; mematikan langsung berlaku. */
    fun onRemoteToggle(enable: Boolean) {
        if (enable) _ui.update { it.copy(askingConsent = true) } else setRemoteAllowed(false)
    }

    fun grantRemote() {
        setRemoteAllowed(true)
        _ui.update { it.copy(askingConsent = false) }
    }

    fun dismissConsent() = _ui.update { it.copy(askingConsent = false) }

    override fun onCleared() {
        speech.release()
    }

    private fun newId() = nextId++

    private fun List<ChatItem>.capped(): List<ChatItem> = if (size > MAX_ITEMS) takeLast(MAX_ITEMS) else this

    companion object {
        private const val MAX_LENGTH = 300
        private const val MAX_ITEMS = 200
        const val LISTEN_TIMEOUT_MS = 15_000L
    }
}
