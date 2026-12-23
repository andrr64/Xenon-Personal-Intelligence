package com.andreas.xenon.feature.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.domain.assistant.Assistant
import com.andreas.xenon.domain.assistant.InputSource
import com.andreas.xenon.domain.assistant.Interpretation
import com.andreas.xenon.domain.assistant.Problem
import com.andreas.xenon.domain.assistant.ToolReply
import com.andreas.xenon.domain.assistant.ToolSpec
import com.andreas.xenon.domain.assistant.Utterance
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

enum class ProposalStatus { PENDING, CONFIRMING, SAVED, DECLINED, FAILED }

/** Satu entri riwayat chat. */
sealed interface ChatItem {
    val id: Long

    data class User(override val id: Long, val text: String) : ChatItem

    /** Jawaban akhir sebuah tool; ditampilkan sebagai widget hasilnya atau balasan teks percakapan. */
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
    remoteAllowed: Flow<Boolean>,
    private val setRemoteAllowed: (Boolean) -> Unit,
    aiModelSelected: Flow<Boolean>,
) : ViewModel() {
    data class Ui(
        val items: List<ChatItem> = emptyList(),
        val draft: String = "",
        val working: Boolean = false,
        val tools: List<ToolSpec> = emptyList(),
        val remoteAllowed: Boolean = false,
        val aiModelSelected: Boolean = false,
        val askingConsent: Boolean = false,
    )

    private val _ui = MutableStateFlow(Ui(tools = assistant.tools))
    val ui: StateFlow<Ui> = _ui

    private var nextId = 1L

    init {
        viewModelScope.launch { remoteAllowed.collect { allowed -> _ui.update { it.copy(remoteAllowed = allowed) } } }
        viewModelScope.launch { aiModelSelected.collect { ready -> _ui.update { it.copy(aiModelSelected = ready) } } }
    }

    fun onDraft(text: String) = _ui.update { it.copy(draft = text.take(MAX_LENGTH)) }

    fun send() {
        val text = _ui.value.draft.trim()
        if (text.isEmpty() || _ui.value.working) return
        declinePending()
        val userItem = ChatItem.User(newId(), text)
        _ui.update { it.copy(items = (it.items + userItem).capped(), draft = "", working = true) }
        viewModelScope.launch {
            val result = try {
                assistant.interpret(Utterance(text, InputSource.TEXT))
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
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
            } catch (_: Exception) {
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

    // Izin AI (ADR-014)
    /** Menyalakan meminta persetujuan eksplisit dulu; mematikan langsung berlaku. */
    fun onRemoteToggle(enable: Boolean) {
        if (enable) _ui.update { it.copy(askingConsent = true) } else setRemoteAllowed(false)
    }

    fun grantRemote() {
        setRemoteAllowed(true)
        _ui.update { it.copy(askingConsent = false) }
    }

    fun dismissConsent() = _ui.update { it.copy(askingConsent = false) }

    private fun newId() = nextId++

    private fun List<ChatItem>.capped(): List<ChatItem> = if (size > MAX_ITEMS) takeLast(MAX_ITEMS) else this

    companion object {
        private const val MAX_LENGTH = 300
        private const val MAX_ITEMS = 200
    }
}
