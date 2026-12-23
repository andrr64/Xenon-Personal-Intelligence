package com.andreas.xenon.feature.chat

import com.andreas.xenon.domain.assistant.Assistant
import com.andreas.xenon.domain.assistant.FakeTransactions
import com.andreas.xenon.domain.assistant.FakeWallets
import com.andreas.xenon.domain.assistant.Problem
import com.andreas.xenon.domain.assistant.ToolReply
import com.andreas.xenon.domain.assistant.testAssistant
import com.andreas.xenon.domain.assistant.testContext
import com.andreas.xenon.domain.assistant.tools.DefaultTools
import com.andreas.xenon.domain.assistant.understanding.ResolverChain
import com.andreas.xenon.domain.assistant.understanding.rules.IndonesianRules
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ChatViewModelTest {
    private val transactions = FakeTransactions()
    private val wallets = FakeWallets()
    private val remote = MutableStateFlow(false)
    private val remoteWrites = mutableListOf<Boolean>()
    private val dispatcher = UnconfinedTestDispatcher()
    private lateinit var vm: ChatViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(dispatcher)
        vm = ChatViewModel(
            assistant = testAssistant(transactions, wallets),
            remoteAllowed = remote,
            setRemoteAllowed = { remoteWrites += it; remote.value = it },
            aiModelSelected = MutableStateFlow(true),
        )
    }

    @After
    fun tearDown() = Dispatchers.resetMain()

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
    fun unknown_commands_get_a_chat_reply() {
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
    fun a_message_while_busy_stays_in_draft() {
        val gate = CompletableDeferred<Unit>()
        val slow = ChatViewModel(
            assistant = Assistant(
                registry = DefaultTools.registry(transactions, FakeWallets()),
                resolvers = ResolverChain(listOf(IndonesianRules.resolver())),
                contextProvider = { gate.await(); testContext() },
            ),
            remoteAllowed = remote,
            setRemoteAllowed = {},
            aiModelSelected = MutableStateFlow(true),
        )
        slow.onDraft("berapa saldo saya")
        slow.send()
        assertTrue(slow.ui.value.working)
        slow.onDraft("saldo bca")
        slow.send()
        assertEquals("saldo bca", slow.ui.value.draft)
        assertEquals(1, slow.ui.value.items.size)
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
    fun tools_are_exposed() {
        assertEquals(4, vm.ui.value.tools.size)
    }
}
