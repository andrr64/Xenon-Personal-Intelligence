package com.andreas.smartmoney.domain.assistant.tools

import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.time.TimeRange
import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.ParamType
import com.andreas.smartmoney.domain.assistant.Problem
import com.andreas.smartmoney.domain.assistant.QueryTool
import com.andreas.smartmoney.domain.assistant.Risk
import com.andreas.smartmoney.domain.assistant.SummaryPeriod
import com.andreas.smartmoney.domain.assistant.ToolCall
import com.andreas.smartmoney.domain.assistant.ToolParam
import com.andreas.smartmoney.domain.assistant.ToolReply
import com.andreas.smartmoney.domain.assistant.ToolSpec
import com.andreas.smartmoney.domain.assistant.text.Words
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.usecase.Stats
import kotlinx.coroutines.flow.first
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.ZoneId

/** "lihat_ringkasan": total pemasukan dan pengeluaran untuk satu periode. Hanya membaca. */
class SummaryTool(private val transactions: TransactionRepository) : QueryTool {
    override val spec = ToolSpec(
        name = NAME,
        description = "Menampilkan total pemasukan dan pengeluaran untuk satu periode.",
        params = listOf(
            ToolParam("period", "Periode.", ParamType.ENUM, required = false, enumValues = SummaryPeriod.entries.map { it.name }),
            ToolParam("month", "Nomor bulan 1-12 di tahun ini; menggantikan period.", ParamType.INTEGER, required = false, range = 1..12),
            ToolParam("quarter", "Nomor kuartal 1-4 di tahun ini; menggantikan period.", ParamType.INTEGER, required = false, range = 1..4),
            ToolParam("type", "Hanya pengeluaran atau hanya pemasukan. Kosong = keduanya.", ParamType.ENUM, required = false, enumValues = listOf("EXPENSE", "INCOME")),
        ),
        risk = Risk.READ,
        examples = listOf(
            "Berapa pengeluaran hari ini",
            "Pemasukan kuartal ini",
            "Ringkasan minggu ini",
            "Total pengeluaran bulan lalu",
        ),
    )

    override suspend fun query(call: ToolCall, ctx: AssistantContext): ToolReply {
        val month = call.arg("month")?.toIntOrNull()
        val quarter = call.arg("quarter")?.toIntOrNull().takeIf { month == null }
        val focus = call.arg("type")?.let { runCatching { TxType.valueOf(it) }.getOrNull() }
        val period = call.arg("period")?.let { runCatching { SummaryPeriod.valueOf(it) }.getOrNull() } ?: SummaryPeriod.THIS_MONTH
        val range = when {
            month != null -> Periods.monthRange(ctx.today.year, month, ctx.zone)
            quarter != null -> quarterRange(ctx.today.year, quarter, ctx.zone)
            else -> rangeOf(period, ctx.today, ctx.zone)
        }
        val rows = transactions.observeStatRows(range).first()
        val totals = Stats.totals(rows)
        val counted = rows.count { it.type != TxType.TRANSFER && (focus == null || it.type == focus) }
        val top = if (focus == TxType.INCOME) null else Stats.expenseByCategory(rows).firstOrNull { !it.isOther }?.name
        return ToolReply.Summary(period, month, totals.income, totals.expense, counted, top, quarter, focus)
    }

    companion object {
        const val NAME = "lihat_ringkasan"

        /** Kuartal [quarter] (1-4) pada [year]: Q1 = Jan-Mar, dst. */
        fun quarterRange(year: Int, quarter: Int, zone: ZoneId): TimeRange {
            val bounds = Periods.quarterBoundaries(year, zone)
            return TimeRange(bounds[quarter - 1], bounds[quarter])
        }

        /** Rentang setengah terbuka untuk [period]. Minggu dimulai hari Senin. */
        fun rangeOf(period: SummaryPeriod, today: LocalDate, zone: ZoneId): TimeRange {
            fun ms(d: LocalDate) = d.atStartOfDay(zone).toInstant().toEpochMilli()
            return when (period) {
                SummaryPeriod.TODAY -> TimeRange(ms(today), ms(today.plusDays(1)))
                SummaryPeriod.YESTERDAY -> TimeRange(ms(today.minusDays(1)), ms(today))
                SummaryPeriod.THIS_WEEK -> {
                    val monday = today.with(DayOfWeek.MONDAY)
                    TimeRange(ms(monday), ms(monday.plusDays(7)))
                }
                SummaryPeriod.LAST_WEEK -> {
                    val monday = today.with(DayOfWeek.MONDAY)
                    TimeRange(ms(monday.minusDays(7)), ms(monday))
                }
                SummaryPeriod.THIS_QUARTER -> quarterRange(today.year, (today.monthValue - 1) / 3 + 1, zone)
                SummaryPeriod.LAST_QUARTER -> {
                    val current = (today.monthValue - 1) / 3 + 1
                    if (current == 1) quarterRange(today.year - 1, 4, zone) else quarterRange(today.year, current - 1, zone)
                }
                SummaryPeriod.LAST_YEAR -> Periods.yearRange(today.year - 1, zone)
                SummaryPeriod.THIS_MONTH -> Periods.monthRange(today.year, today.monthValue, zone)
                SummaryPeriod.LAST_MONTH -> {
                    val last = today.withDayOfMonth(1).minusMonths(1)
                    Periods.monthRange(last.year, last.monthValue, zone)
                }
                SummaryPeriod.THIS_YEAR -> Periods.yearRange(today.year, zone)
            }
        }
    }
}

/** "lihat_saldo": saldo satu dompet (bila disebut) atau total semua dompet. Hanya membaca. */
class BalanceTool(private val wallets: WalletRepository) : QueryTool {
    override val spec = ToolSpec(
        name = NAME,
        description = "Menampilkan saldo satu dompet, atau total saldo semua dompet bila tidak ada dompet yang disebut.",
        params = listOf(ToolParam("wallet", "Nama dompet. Kosong = total semua dompet.", ParamType.TEXT, required = false)),
        risk = Risk.READ,
        examples = listOf("Berapa saldo saya", "Saldo BCA", "Sisa uang di dompet tunai"),
    )

    override suspend fun query(call: ToolCall, ctx: AssistantContext): ToolReply {
        val wanted = call.arg("wallet") ?: return ToolReply.Balance(null, wallets.observeNetWorth().first())
        val found = wallets.observeWallets().first()
            .firstOrNull { !it.wallet.isArchived && Words.normalize(it.wallet.name) == Words.normalize(wanted) }
            ?: return ToolReply.Failure(Problem.WALLET_NOT_FOUND)
        return ToolReply.Balance(found.wallet.name, found.balance)
    }

    companion object {
        const val NAME = "lihat_saldo"
    }
}
