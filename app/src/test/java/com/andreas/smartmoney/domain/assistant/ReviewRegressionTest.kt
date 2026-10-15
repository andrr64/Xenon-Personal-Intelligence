package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.domain.assistant.understanding.IndonesianAmount
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Regresi dari code review sebelum rilis 0.1.2. */
class ReviewRegressionTest {
    private val transactions = FakeTransactions()
    private val wallets = FakeWallets()
    private val assistant = testAssistant(transactions, wallets)

    private fun amount(text: String) = IndonesianAmount.find(IndonesianAmount.tokenize(text))?.money?.minor

    @Test
    fun a_year_after_a_month_or_the_word_tahun_is_not_money() {
        assertNull(amount("ringkasan oktober 2026"))
        assertNull(amount("pengeluaran tahun 2026"))
        assertEquals(25_000L, amount("makan tahun 2026 25 ribu"))
        // Angka 4 digit lain tetap nominal rupiah.
        assertEquals(2_000L, amount("bayar parkir 2000"))
        assertEquals(2_026L, amount("bayar 2026"))
    }

    @Test
    fun summary_with_a_year_is_still_understood() {
        val reply = (assistant.say("ringkasan oktober 2026") as Interpretation.Answer).reply as ToolReply.Summary
        assertEquals(10, reply.month)
        val year = (assistant.say("pengeluaran tahun 2026") as Interpretation.Answer).reply
        assertTrue(year is ToolReply.Summary)
    }

    @Test
    fun ordinary_notes_after_pakai_or_lewat_are_not_taken_as_wallets() {
        val sambal = assistant.say("catat pengeluaran 20 ribu makan pakai sambal") as Interpretation.NeedsConfirmation
        assertEquals("Tunai", (sambal.preview as ToolPreview.Transaction).walletName)
        val tol = assistant.say("bayar 15 ribu lewat tol") as Interpretation.NeedsConfirmation
        assertEquals("Tunai", (tol.preview as ToolPreview.Transaction).walletName)
    }

    @Test
    fun a_wallet_like_word_that_does_not_exist_is_still_rejected() {
        assertEquals(
            Interpretation.Rejected(Problem.WALLET_NOT_FOUND),
            assistant.say("catat pengeluaran 20 ribu makan pakai gopay"),
        )
        assertEquals(
            Interpretation.Rejected(Problem.WALLET_NOT_FOUND),
            assistant.say("catat pengeluaran 20 ribu bensin via ovo"),
        )
    }

    @Test
    fun one_approval_runs_one_write_only() {
        val pending = assistant.say("catat pengeluaran 25 ribu makan") as Interpretation.NeedsConfirmation
        val first = runBlocking { assistant.confirm(pending) }
        val second = runBlocking { assistant.confirm(pending) }
        assertTrue(first is ToolReply.TransactionSaved)
        assertEquals(ToolReply.Failure(Problem.FAILED), second)
        assertEquals("tidak boleh tercatat ganda", 1, transactions.saved.size)
    }

    @Test
    fun a_declined_proposal_cannot_be_confirmed_later() {
        val pending = assistant.say("buat dompet baru bernama Mandiri") as Interpretation.NeedsConfirmation
        assistant.decline(pending)
        val reply = runBlocking { assistant.confirm(pending) }
        assertEquals(ToolReply.Failure(Problem.FAILED), reply)
        assertTrue(wallets.created.isEmpty())
    }

    @Test
    fun declining_twice_reports_once() {
        val observer = RecordingObserver()
        val a = testAssistant(transactions, wallets, observer = observer)
        val pending = a.say("catat pengeluaran 25 ribu makan") as Interpretation.NeedsConfirmation
        a.decline(pending)
        a.decline(pending)
        assertEquals(1, observer.events.count { it is AssistantEvent.Declined })
    }
}
