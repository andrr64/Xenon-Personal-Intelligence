package com.andreas.smartmoney.feature.chat

import com.andreas.smartmoney.core.ui.state.StateCompute
import com.andreas.smartmoney.domain.assistant.FakeTransactions
import com.andreas.smartmoney.domain.assistant.FakeWallets
import com.andreas.smartmoney.domain.assistant.InputSource
import com.andreas.smartmoney.domain.assistant.Problem
import com.andreas.smartmoney.domain.assistant.ToolReply
import com.andreas.smartmoney.domain.assistant.testAssistant
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private class FakeSpeech(private val available: Boolean = true) : SpeechToText {
        var listener: SpeechToText.Listener? = null
        var released = false
        override fun isAvailable() = available
        override fun start(listener: SpeechToText.Listener) {
            this.listener = listener
            listener.onListening()
        }

        var cancelled = false
        override fun stop() = Unit
        override fun cancel() {
            cancelled = true
        }
        override fun release() {
            released = true
        }
    }

    private val transactions = FakeTransactions()
    private val wallets = FakeWallets()
    private val speech = FakeSpeech()
    private val remote = MutableStateFlow(false)
    private val remoteWrites = mutableListOf<Boolean>()
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var vm: ChatViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        StateCompute.dispatcher = dispatcher
        vm = ChatViewModel(
            assistant = testAssistant(transactions, wallets),
            speech = speech,
            remoteAllowed = remote,
            setRemoteAllowed = { remoteWrites += it; remote.value = it },
            aiModelSelected = MutableStateFlow(true),
        )
    }

    @After
    fun tearDown() {
        StateCompute.dispatcher = Dispatchers.Default
        Dispatchers.resetMain()
    }

    private fun say(text: String) {
        vm.onDraft(text)
        vm.send()
    }

    private val items get() = vm.ui.value.items
    private val proposals get() = items.filterIsInstance<ChatItem.Proposal>()

    @Test
    fun a_write_command_becomes_a_pending_proposal_and_saves_nothing() {
        say("catat pengeluaran 25 ribu makan")
        assertEquals(listOf("User", "Proposal"), items.map { it::class.simpleName })
        assertEquals(ProposalStatus.PENDING, proposals.single().status)
        assertEquals("", vm.ui.value.draft)
        assertFalse(vm.ui.value.working)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun confirm_saves_once_and_appends_the_result_widget() {
        say("catat pengeluaran 25 ribu makan")
        val id = proposals.single().id
        vm.confirm(id)
        vm.confirm(id) // ketukan ganda tidak boleh menyimpan dua kali
        assertEquals(1, transactions.saved.size)
        assertEquals(ProposalStatus.SAVED, proposals.single().status)
        val reply = items.last() as ChatItem.Reply
        assertTrue(reply.reply is ToolReply.TransactionSaved)
    }

    @Test
    fun decline_keeps_the_proposal_but_never_saves() {
        say("catat pengeluaran 25 ribu makan")
        vm.decline(proposals.single().id)
        vm.confirm(proposals.single().id) // sudah dibatalkan: tidak bisa dihidupkan lagi
        assertEquals(ProposalStatus.DECLINED, proposals.single().status)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun a_new_message_declines_the_pending_proposal() {
        say("catat pengeluaran 25 ribu makan")
        val first = proposals.single().id
        say("berapa saldo saya")
        assertEquals(ProposalStatus.DECLINED, proposals.single { it.id == first }.status)
        vm.confirm(first)
        assertTrue("usulan lama tidak boleh dijalankan", transactions.saved.isEmpty())
        assertTrue((items.last() as ChatItem.Reply).reply is ToolReply.Balance)
    }

    @Test
    fun read_commands_answer_with_a_widget_and_no_proposal() {
        say("berapa pengeluaran bulan ini")
        assertEquals(listOf("User", "Reply"), items.map { it::class.simpleName })
        assertTrue((items.last() as ChatItem.Reply).reply is ToolReply.Summary)
    }

    @Test
    fun unknown_commands_get_a_friendly_failure_reply() {
        say("halo apa kabar")
        val reply = (items.last() as ChatItem.Reply).reply as ToolReply.Failure
        assertEquals(Problem.NOT_UNDERSTOOD, reply.problem)
    }

    @Test
    fun blank_messages_are_ignored() {
        say("   ")
        assertTrue(items.isEmpty())
    }

    @Test
    fun item_ids_are_unique_and_increasing() {
        say("berapa saldo saya")
        say("saldo bca")
        val ids = items.map { it.id }
        assertEquals(ids.sorted(), ids)
        assertEquals(ids.size, ids.toSet().size)
    }

    @Test
    fun voice_result_is_sent_as_a_voice_message() {
        vm.startListening()
        assertTrue(vm.ui.value.listening)
        speech.listener!!.onPartial("berapa sal")
        assertEquals("berapa sal", vm.ui.value.partial)
        speech.listener!!.onFinal("berapa saldo saya")
        val user = items.first() as ChatItem.User
        assertTrue(user.viaVoice)
        assertEquals("berapa saldo saya", user.text)
        assertFalse(vm.ui.value.listening)
        assertEquals("", vm.ui.value.partial)
    }

    @Test
    fun typed_message_is_not_marked_as_voice() {
        say("berapa saldo saya")
        assertFalse((items.first() as ChatItem.User).viaVoice)
    }

    @Test
    fun speech_errors_are_exposed_and_permission_denial_is_tracked() {
        vm.startListening()
        speech.listener!!.onError(SpeechError.NO_SPEECH)
        assertEquals(SpeechError.NO_SPEECH, vm.ui.value.speechError)
        assertFalse(vm.ui.value.listening)

        vm.startListening()
        speech.listener!!.onError(SpeechError.PERMISSION_DENIED)
        assertEquals(MicPermission.DENIED, vm.ui.value.micPermission)

        vm.onMicPermissionDenied(blocked = true)
        assertEquals(MicPermission.BLOCKED, vm.ui.value.micPermission)
        vm.startListening()
        assertEquals(MicPermission.UNKNOWN, vm.ui.value.micPermission)
    }

    @Test
    fun silent_recognizer_is_stopped_by_the_watchdog() {
        vm.startListening()
        assertTrue(vm.ui.value.listening)
        dispatcher.scheduler.advanceTimeBy(ChatViewModel.LISTEN_TIMEOUT_MS - 1)
        assertTrue("belum waktunya", vm.ui.value.listening)
        dispatcher.scheduler.advanceTimeBy(2)
        dispatcher.scheduler.runCurrent()
        assertFalse(vm.ui.value.listening)
        assertEquals(SpeechError.NO_SPEECH, vm.ui.value.speechError)
        assertTrue(speech.cancelled)
    }

    @Test
    fun activity_rearms_the_watchdog_and_a_result_disarms_it() {
        vm.startListening()
        dispatcher.scheduler.advanceTimeBy(ChatViewModel.LISTEN_TIMEOUT_MS - 1000)
        speech.listener!!.onPartial("halo") // ada kabar: hitung ulang
        dispatcher.scheduler.advanceTimeBy(ChatViewModel.LISTEN_TIMEOUT_MS - 1000)
        dispatcher.scheduler.runCurrent()
        assertTrue(vm.ui.value.listening)

        speech.listener!!.onFinal("berapa saldo saya")
        dispatcher.scheduler.advanceTimeBy(ChatViewModel.LISTEN_TIMEOUT_MS * 2)
        dispatcher.scheduler.runCurrent()
        assertNull("hasil tidak boleh ditimpa galat watchdog", vm.ui.value.speechError)
        assertFalse(speech.cancelled)
    }

    @Test
    fun a_voice_result_arriving_while_busy_is_kept_in_the_draft() {
        // Simulasikan "sedang memproses" dengan menahan balasan tool.
        val gate = kotlinx.coroutines.CompletableDeferred<Unit>()
        val slow = ChatViewModel(
            assistant = com.andreas.smartmoney.domain.assistant.Assistant(
                registry = com.andreas.smartmoney.domain.assistant.tools.DefaultTools.registry(transactions, FakeWallets()),
                resolvers = com.andreas.smartmoney.domain.assistant.understanding.ResolverChain(
                    listOf(com.andreas.smartmoney.domain.assistant.understanding.rules.IndonesianRules.resolver()),
                ),
                contextProvider = { gate.await(); com.andreas.smartmoney.domain.assistant.testContext() },
            ),
            speech = speech,
            remoteAllowed = remote,
            setRemoteAllowed = {},
            aiModelSelected = MutableStateFlow(true),
        )
        slow.onDraft("berapa saldo saya")
        slow.send()
        assertTrue(slow.ui.value.working)
        slow.startListening()
        speech.listener!!.onFinal("saldo bca")
        assertEquals("saldo bca", slow.ui.value.draft)
        assertEquals(1, slow.ui.value.items.size) // hanya pesan pertama
        gate.complete(Unit)
        assertFalse(slow.ui.value.working)
    }

    @Test
    fun a_failed_confirmation_is_marked_failed_not_declined() {
        say("buat dompet baru bernama Mandiri")
        val id = proposals.single().id
        wallets.failNext = true
        vm.confirm(id)
        assertEquals(ProposalStatus.FAILED, proposals.single().status)
        assertTrue((items.last() as ChatItem.Reply).reply is ToolReply.Failure)
    }

    @Test
    fun clear_removes_history_and_cancels_pending_proposals() {
        say("catat pengeluaran 25 ribu makan")
        vm.clear()
        assertTrue(items.isEmpty())
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun enabling_ai_needs_explicit_consent_but_disabling_is_immediate() {
        vm.onRemoteToggle(true)
        assertTrue(vm.ui.value.askingConsent)
        assertTrue("belum boleh menyala sebelum disetujui", remoteWrites.isEmpty())
        assertFalse(vm.ui.value.remoteAllowed)

        vm.dismissConsent()
        assertFalse(vm.ui.value.askingConsent)
        assertTrue(remoteWrites.isEmpty())

        vm.onRemoteToggle(true)
        vm.grantRemote()
        assertEquals(listOf(true), remoteWrites)
        assertTrue(vm.ui.value.remoteAllowed)

        vm.onRemoteToggle(false)
        assertEquals(listOf(true, false), remoteWrites)
        assertFalse(vm.ui.value.remoteAllowed)
    }

    @Test
    fun speech_availability_and_tools_are_exposed() {
        assertTrue(vm.ui.value.speechAvailable)
        assertEquals(4, vm.ui.value.tools.size)
        assertNull(vm.ui.value.speechError)
        val unavailable = ChatViewModel(
            testAssistant(), FakeSpeech(available = false), MutableStateFlow(false), {}, MutableStateFlow(false),
        )
        assertFalse(unavailable.ui.value.speechAvailable)
    }
}
