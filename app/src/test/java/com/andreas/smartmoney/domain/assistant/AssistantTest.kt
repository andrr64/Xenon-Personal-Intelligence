package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TxType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

class AssistantTest {
    private val transactions = FakeTransactions()
    private val assistant = testAssistant(transactions)

    private fun ms(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    @Test
    fun write_tool_never_saves_before_confirmation() {
        val result = assistant.say("catat pengeluaran 25 ribu untuk makan siang pakai BCA")
        result as Interpretation.NeedsConfirmation
        assertEquals(Risk.WRITE, result.spec.risk)
        assertEquals(Confirmation.STANDARD, result.confirmation)
        val preview = result.preview as ToolPreview.Transaction
        assertEquals(Money(25_000), preview.amount)
        assertEquals("BCA", preview.walletName)
        assertEquals("Makan", preview.categoryName)
        assertTrue("belum boleh menulis", transactions.saved.isEmpty())
    }

    @Test
    fun confirm_saves_exactly_the_previewed_transaction() {
        val pending = assistant.say("catat pemasukan gaji 5 juta") as Interpretation.NeedsConfirmation
        val reply = runBlocking { assistant.confirm(pending) }
        assertTrue(reply is ToolReply.TransactionSaved)
        val draft = transactions.saved.single()
        assertEquals(TxType.INCOME, draft.type)
        assertEquals(Money(5_000_000), draft.amount)
        assertEquals(1L, draft.walletId)
        assertEquals(13L, draft.categoryId)
        assertEquals(testNow, draft.occurredAt)
    }

    @Test
    fun declined_confirmation_leaves_no_trace() {
        val pending = assistant.say("catat pengeluaran 25 ribu makan") as Interpretation.NeedsConfirmation
        assistant.decline(pending)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun defaults_are_first_active_wallet_and_other_category() {
        val pending = assistant.say("catat pengeluaran 10 ribu untuk parfum") as Interpretation.NeedsConfirmation
        val preview = pending.preview as ToolPreview.Transaction
        assertEquals("Tunai", preview.walletName)
        assertEquals("Lainnya", preview.categoryName)
    }

    @Test
    fun past_date_is_saved_at_noon_of_that_day() {
        val pending = assistant.say("catat pengeluaran 20 ribu makan kemarin") as Interpretation.NeedsConfirmation
        runBlocking { assistant.confirm(pending) }
        val expected = testToday.minusDays(1).atTime(12, 0).toInstant(ZoneOffset.UTC).toEpochMilli()
        assertEquals(expected, transactions.saved.single().occurredAt)
    }

    @Test
    fun missing_amount_is_rejected_by_schema_validation() {
        val result = assistant.say("catat pengeluaran makan siang")
        assertEquals(Interpretation.Rejected(Problem.AMOUNT_MISSING, param = "amount"), result)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun unknown_wallet_is_rejected_instead_of_using_another() {
        assertEquals(
            Interpretation.Rejected(Problem.WALLET_NOT_FOUND),
            assistant.say("catat pengeluaran 20 ribu makan pakai gopay"),
        )
    }

    @Test
    fun amount_over_the_limit_is_rejected_by_transaction_rules() {
        val result = assistant.say("catat pengeluaran 5 triliun makan") as Interpretation.Rejected
        assertEquals(Problem.FAILED, result.problem)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun not_understood_text_is_rejected() {
        assertEquals(Interpretation.Rejected(Problem.NOT_UNDERSTOOD), assistant.say("halo apa kabar"))
    }

    @Test
    fun read_tools_answer_immediately_and_never_write() {
        transactions.rows = listOf(
            row(TxType.INCOME, 5_000_000, null),
            row(TxType.EXPENSE, 100_000, "Makan"),
            row(TxType.EXPENSE, 300_000, "Transport"),
            row(TxType.TRANSFER, 999, null),
        )
        val reply = (assistant.say("berapa pengeluaran bulan ini") as Interpretation.Answer).reply as ToolReply.Summary
        assertEquals(SummaryPeriod.THIS_MONTH, reply.period)
        assertEquals(Money(5_000_000), reply.income)
        assertEquals(Money(400_000), reply.expense)
        assertEquals(Money(4_600_000), reply.net)
        assertEquals("hanya pengeluaran yang dihitung", 2, reply.count)
        assertEquals("Transport", reply.topCategory)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun summary_ranges_match_the_period() {
        assistant.say("ringkasan bulan lalu")
        assertEquals(ms(LocalDate.of(2026, 9, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 10, 1)), transactions.lastRange!!.toMillis)

        assistant.say("rekap minggu ini") // 15 Okt 2026 = Kamis, minggu mulai Senin 12 Okt
        assertEquals(ms(LocalDate.of(2026, 10, 12)), transactions.lastRange!!.fromMillis)

        assistant.say("ringkasan bulan maret")
        assertEquals(ms(LocalDate.of(2026, 3, 1)), transactions.lastRange!!.fromMillis)
    }

    @Test
    fun balance_for_total_and_for_one_wallet() {
        val total = (assistant.say("berapa saldo saya") as Interpretation.Answer).reply as ToolReply.Balance
        assertNull(total.walletName)
        assertEquals(Money(1_000_000), total.balance)
        val bank = (assistant.say("saldo bca") as Interpretation.Answer).reply as ToolReply.Balance
        assertEquals("BCA", bank.walletName)
        assertEquals(Money(900_000), bank.balance)
    }

    private fun row(type: TxType, amount: Long, category: String?) =
        StatRow(type, Money(amount), testNow, null, category, null, null)
}
