package com.andreas.smartmoney.domain.assistant.understanding

import com.andreas.smartmoney.domain.assistant.InputSource
import com.andreas.smartmoney.domain.assistant.ToolCall
import com.andreas.smartmoney.domain.assistant.Utterance
import com.andreas.smartmoney.domain.assistant.testContext
import com.andreas.smartmoney.domain.assistant.tools.BalanceTool
import com.andreas.smartmoney.domain.assistant.tools.DefaultTools
import com.andreas.smartmoney.domain.assistant.tools.RecordTransactionTool
import com.andreas.smartmoney.domain.assistant.tools.SummaryTool
import com.andreas.smartmoney.domain.assistant.understanding.rules.IndonesianRules
import com.andreas.smartmoney.domain.assistant.FakeTransactions
import com.andreas.smartmoney.domain.assistant.FakeWallets
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RuleBasedResolverTest {
    private val resolver = IndonesianRules.resolver()
    private val specs = DefaultTools.registry(FakeTransactions(), FakeWallets()).specs
    private val ctx = testContext()

    private fun route(text: String): ToolCall? = runBlocking {
        (resolver.resolve(Utterance(text, InputSource.TEXT), ctx, specs) as? Resolution.Matched)?.call
    }

    @Test
    fun records_expense_with_category_wallet_and_note() {
        val call = route("Catat pengeluaran 25 ribu untuk makan siang pakai BCA")!!
        assertEquals(RecordTransactionTool.NAME, call.tool)
        assertEquals("EXPENSE", call.arg("type"))
        assertEquals("25000", call.arg("amount"))
        assertEquals("BCA", call.arg("wallet"))
        assertEquals("Makan", call.arg("category"))
        assertEquals("Makan siang", call.arg("note"))
    }

    @Test
    fun records_without_explicit_verb_when_type_word_and_amount() {
        val call = route("beli bensin 50 ribu")!!
        assertEquals(RecordTransactionTool.NAME, call.tool)
        assertEquals("50000", call.arg("amount"))
        assertEquals("Transport", call.arg("category"))
        assertNull(call.arg("wallet"))
    }

    @Test
    fun income_words_make_income() {
        val call = route("catat pemasukan gaji 5 juta")!!
        assertEquals("INCOME", call.arg("type"))
        assertEquals("5000000", call.arg("amount"))
        assertEquals("Gaji", call.arg("category"))
    }

    @Test
    fun user_category_name_wins_over_synonyms() {
        assertEquals("Kopi Kenangan", route("beli kopi kenangan 30 ribu")!!.arg("category"))
    }

    @Test
    fun unknown_category_leaves_the_argument_out() {
        assertNull(route("catat pengeluaran 10 ribu untuk parfum")!!.arg("category"))
    }

    @Test
    fun relative_dates() {
        assertEquals("2026-10-14", route("catat pengeluaran 20 ribu makan kemarin")!!.arg("date"))
        assertEquals("2026-10-12", route("catat pengeluaran 20 ribu parkir 3 hari lalu")!!.arg("date"))
        assertEquals("Makan", route("catat pengeluaran 20 ribu makan kemarin")!!.arg("note"))
    }

    @Test
    fun unknown_wallet_after_pakai_is_kept_so_it_can_be_rejected() {
        assertEquals("gopay", route("catat pengeluaran 20 ribu makan pakai gopay")!!.arg("wallet"))
    }

    @Test
    fun record_without_amount_still_routes_so_user_gets_a_clear_error() {
        val call = route("catat pengeluaran makan siang")!!
        assertEquals(RecordTransactionTool.NAME, call.tool)
        assertNull(call.arg("amount"))
    }

    @Test
    fun summary_by_period() {
        assertEquals("THIS_MONTH", route("berapa pengeluaran bulan ini")!!.arg("period"))
        assertEquals("LAST_MONTH", route("ringkasan bulan lalu")!!.arg("period"))
        assertEquals("THIS_WEEK", route("rekap minggu ini")!!.arg("period"))
        assertEquals("TODAY", route("total pengeluaran hari ini")!!.arg("period"))
        assertEquals(SummaryTool.NAME, route("pengeluaran bulan ini")!!.tool)
    }

    @Test
    fun summary_defaults_to_this_month_and_reads_month_names() {
        assertEquals("THIS_MONTH", route("tampilkan ringkasan")!!.arg("period"))
        val march = route("ringkasan bulan maret")!!
        assertEquals("3", march.arg("month"))
        assertNull(march.arg("period"))
    }

    @Test
    fun balance_total_and_per_wallet() {
        val all = route("berapa saldo saya")!!
        assertEquals(BalanceTool.NAME, all.tool)
        assertNull(all.arg("wallet"))
        assertEquals("BCA", route("saldo BCA")!!.arg("wallet"))
        assertNull(route("saldo lama")!!.arg("wallet")) // dompet diarsipkan tidak dicocokkan
        assertEquals(BalanceTool.NAME, route("total saldo")!!.tool)
    }

    @Test
    fun unrelated_or_empty_text_is_not_routed() {
        assertNull(route("hari ini cuacanya cerah"))
        assertNull(route("   "))
        assertNull(route("50 ribu"))
    }

    @Test
    fun matchers_for_unregistered_tools_are_ignored() {
        val onlyBalance = specs.filter { it.name == BalanceTool.NAME }
        val result = runBlocking {
            resolver.resolve(Utterance("catat pengeluaran 25 ribu makan", InputSource.TEXT), ctx, onlyBalance)
        }
        assertEquals(Resolution.NoMatch, result)
    }
}
