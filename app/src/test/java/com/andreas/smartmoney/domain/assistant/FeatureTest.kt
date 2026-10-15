package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.StatRow
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.ZoneOffset

/** Tiga fitur utama: tambah transaksi (+/-), tambah dompet, dan ringkasan per periode. */
class FeatureTest {
    private val transactions = FakeTransactions()
    private val wallets = FakeWallets()
    private val assistant = testAssistant(transactions, wallets)

    private fun ms(date: LocalDate) = date.atStartOfDay(ZoneOffset.UTC).toInstant().toEpochMilli()

    private fun confirmed(text: String): Interpretation.NeedsConfirmation = assistant.say(text) as Interpretation.NeedsConfirmation

    private fun summary(text: String): ToolReply.Summary =
        (assistant.say(text) as Interpretation.Answer).reply as ToolReply.Summary

    // ---------- 1. transaksi + / -

    @Test
    fun plus_and_minus_words_choose_the_type() {
        val minus = confirmed("catat transaksi minus 20 ribu untuk parkir").preview as ToolPreview.Transaction
        assertEquals(TxType.EXPENSE, minus.type)
        val plus = confirmed("catat uang masuk 100 ribu dari teman").preview as ToolPreview.Transaction
        assertEquals(TxType.INCOME, plus.type)
        assertEquals(Money(100_000), plus.amount)
        assertTrue(transactions.saved.isEmpty())
    }

    @Test
    fun expense_and_income_are_saved_with_the_right_sign_after_confirmation() {
        runBlocking {
            assistant.confirm(confirmed("beli kopi 25 ribu"))
            assistant.confirm(confirmed("catat pemasukan gaji 3 juta"))
        }
        assertEquals(listOf(TxType.EXPENSE, TxType.INCOME), transactions.saved.map { it.type })
        assertEquals(listOf(25_000L, 3_000_000L), transactions.saved.map { it.amount.minor })
    }

    // ---------- 2. dompet baru

    @Test
    fun add_wallet_with_name_type_and_opening_balance() {
        val pending = confirmed("buat dompet baru bernama Mandiri dengan saldo 500 ribu")
        assertEquals(Risk.WRITE, pending.spec.risk)
        val preview = pending.preview as ToolPreview.NewWallet
        assertEquals("Mandiri", preview.name)
        assertEquals(WalletType.BANK, preview.type)
        assertEquals(Money(500_000), preview.initialBalance)
        assertTrue("belum boleh menulis", wallets.created.isEmpty())

        val reply = runBlocking { assistant.confirm(pending) }
        assertTrue(reply is ToolReply.WalletCreated)
        val draft = wallets.created.single()
        assertEquals("Mandiri", draft.name)
        assertEquals(WalletType.BANK, draft.type)
        assertEquals(Money(500_000), draft.initialBalance)
    }

    @Test
    fun add_wallet_defaults_and_title_case() {
        val cash = confirmed("tambah dompet cash").preview as ToolPreview.NewWallet
        assertEquals("Cash", cash.name)
        assertEquals(WalletType.CASH, cash.type)
        assertEquals(Money.ZERO, cash.initialBalance)

        val dana = confirmed("bikin dompet Dana jenis e-wallet").preview as ToolPreview.NewWallet
        assertEquals("Dana", dana.name)
        assertEquals(WalletType.EWALLET, dana.type)

        val tabungan = confirmed("buatkan dompet tabungan liburan").preview as ToolPreview.NewWallet
        assertEquals("Tabungan Liburan", tabungan.name)
        assertEquals(WalletType.SAVINGS, tabungan.type)
    }

    @Test
    fun add_wallet_without_name_is_rejected() {
        assertEquals(
            Interpretation.Rejected(Problem.MISSING_ARGUMENT, param = "name"),
            assistant.say("buat dompet baru"),
        )
    }

    @Test
    fun add_wallet_rejects_duplicates_and_overlong_names() {
        assertEquals(Interpretation.Rejected(Problem.WALLET_EXISTS), assistant.say("buat dompet baru bernama BCA"))
        assertEquals(Interpretation.Rejected(Problem.WALLET_EXISTS), assistant.say("tambah dompet tunai"))
        val long = assistant.say("buat dompet ${"abcdefghij ".repeat(10)}") as Interpretation.Rejected
        assertTrue(long.problem == Problem.FAILED || long.problem == Problem.WALLET_EXISTS)
        assertTrue(wallets.created.isEmpty())
    }

    @Test
    fun topping_up_an_existing_wallet_is_not_creating_one() {
        // Ada nominal tanpa kata "saldo awal": ini bukan perintah membuat dompet.
        val result = assistant.say("tambahkan 50 ribu ke dompet BCA")
        assertTrue(result !is Interpretation.NeedsConfirmation || result.spec.name != "tambah_dompet")
        assertTrue(wallets.created.isEmpty())
    }

    @Test
    fun wallet_commands_do_not_steal_balance_questions() {
        val answer = (assistant.say("berapa saldo dompet BCA") as Interpretation.Answer).reply as ToolReply.Balance
        assertEquals("BCA", answer.walletName)
    }

    // ---------- 3. ringkasan

    @Test
    fun expense_today_is_focused_on_expenses() {
        transactions.rows = listOf(
            StatRow(TxType.INCOME, Money(500_000), testNow, null, null, null, null),
            StatRow(TxType.EXPENSE, Money(40_000), testNow, null, "Makan", null, null),
            StatRow(TxType.EXPENSE, Money(10_000), testNow, null, "Makan", null, null),
        )
        val reply = summary("pengeluaran hari ini berapa")
        assertEquals(SummaryPeriod.TODAY, reply.period)
        assertEquals(TxType.EXPENSE, reply.focus)
        assertEquals(Money(50_000), reply.expense)
        assertEquals(2, reply.count) // hanya pengeluaran yang dihitung
        assertEquals("Makan", reply.topCategory)
        assertEquals(ms(testToday), transactions.lastRange!!.fromMillis)
        assertEquals(ms(testToday.plusDays(1)), transactions.lastRange!!.toMillis)
    }

    @Test
    fun income_focus_and_no_focus() {
        transactions.rows = listOf(
            StatRow(TxType.INCOME, Money(500_000), testNow, null, null, null, null),
            StatRow(TxType.EXPENSE, Money(40_000), testNow, null, "Makan", null, null),
        )
        val income = summary("pemasukan bulan ini")
        assertEquals(TxType.INCOME, income.focus)
        assertEquals(1, income.count)
        assertNull(income.topCategory)
        val both = summary("ringkasan bulan ini")
        assertNull(both.focus)
        assertEquals(2, both.count)
    }

    @Test
    fun weeks() {
        summary("pengeluaran minggu ini")
        assertEquals(ms(LocalDate.of(2026, 10, 12)), transactions.lastRange!!.fromMillis)
        summary("pengeluaran minggu lalu")
        assertEquals(ms(LocalDate.of(2026, 10, 5)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 10, 12)), transactions.lastRange!!.toMillis)
    }

    @Test
    fun quarters() {
        // 15 Okt 2026 ada di kuartal 4.
        assertEquals(SummaryPeriod.THIS_QUARTER, summary("pemasukan kuartal ini").period)
        assertEquals(ms(LocalDate.of(2026, 10, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2027, 1, 1)), transactions.lastRange!!.toMillis)

        assertEquals(SummaryPeriod.LAST_QUARTER, summary("pengeluaran kuartal lalu").period)
        assertEquals(ms(LocalDate.of(2026, 7, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 10, 1)), transactions.lastRange!!.toMillis)

        val second = summary("ringkasan kuartal 2")
        assertEquals(2, second.quarter)
        assertEquals(ms(LocalDate.of(2026, 4, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 7, 1)), transactions.lastRange!!.toMillis)

        assertEquals(3, summary("pengeluaran triwulan ketiga").quarter)
        assertEquals(1, summary("rekap q1").quarter)
    }

    @Test
    fun years() {
        assertEquals(SummaryPeriod.THIS_YEAR, summary("pengeluaran tahun ini").period)
        assertEquals(ms(LocalDate.of(2026, 1, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(SummaryPeriod.LAST_YEAR, summary("pengeluaran tahun lalu").period)
        assertEquals(ms(LocalDate.of(2025, 1, 1)), transactions.lastRange!!.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 1, 1)), transactions.lastRange!!.toMillis)
    }

    @Test
    fun last_quarter_in_january_goes_to_previous_year() {
        val range = com.andreas.smartmoney.domain.assistant.tools.SummaryTool.rangeOf(
            SummaryPeriod.LAST_QUARTER, LocalDate.of(2026, 2, 10), ZoneOffset.UTC,
        )
        assertEquals(ms(LocalDate.of(2025, 10, 1)), range.fromMillis)
        assertEquals(ms(LocalDate.of(2026, 1, 1)), range.toMillis)
    }

    @Test
    fun a_quarter_number_beats_the_generic_period() {
        val reply = summary("pengeluaran kuartal 3 tahun ini")
        assertEquals(3, reply.quarter)
    }
}
