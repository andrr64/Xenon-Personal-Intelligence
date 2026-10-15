package com.andreas.smartmoney.domain.assistant.tools

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.domain.assistant.ActionTool
import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.ParamType
import com.andreas.smartmoney.domain.assistant.PrepareResult
import com.andreas.smartmoney.domain.assistant.Problem
import com.andreas.smartmoney.domain.assistant.Risk
import com.andreas.smartmoney.domain.assistant.ToolCall
import com.andreas.smartmoney.domain.assistant.ToolParam
import com.andreas.smartmoney.domain.assistant.ToolPreview
import com.andreas.smartmoney.domain.assistant.ToolReply
import com.andreas.smartmoney.domain.assistant.ToolSpec
import com.andreas.smartmoney.domain.assistant.text.Words
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.domain.usecase.TransactionRules
import java.time.LocalDate
import java.time.LocalTime

/**
 * "catat_transaksi": mencatat satu pemasukan atau pengeluaran. Menulis data, jadi wajib dikonfirmasi.
 * Transfer antar dompet belum didukung.
 */
class RecordTransactionTool(private val transactions: TransactionRepository) : ActionTool {
    override val spec = ToolSpec(
        name = NAME,
        description = "Mencatat satu pemasukan atau pengeluaran. Wajib ada nominal; dompet, kategori, tanggal, dan catatan opsional.",
        params = listOf(
            ToolParam("type", "Jenis transaksi.", ParamType.ENUM, required = true, enumValues = listOf("EXPENSE", "INCOME")),
            ToolParam("amount", "Nominal rupiah utuh, hanya digit.", ParamType.AMOUNT, required = true),
            ToolParam("wallet", "Nama dompet. Kosong = dompet aktif pertama.", ParamType.TEXT, required = false),
            ToolParam("category", "Nama kategori yang sudah ada. Kosong = kategori Lainnya.", ParamType.TEXT, required = false),
            ToolParam("note", "Catatan singkat.", ParamType.TEXT, required = false),
            ToolParam("date", "Tanggal (yyyy-MM-dd). Kosong = sekarang.", ParamType.DATE, required = false),
        ),
        risk = Risk.WRITE,
        examples = listOf(
            "Catat pengeluaran 25 ribu untuk makan siang",
            "Beli bensin 50 ribu pakai tunai",
            "Catat pemasukan gaji 5 juta",
        ),
    )

    override suspend fun prepare(call: ToolCall, ctx: AssistantContext): PrepareResult =
        when (val r = resolve(call, ctx)) {
            is Resolved.Bad -> PrepareResult.Invalid(r.problem, r.detail)
            is Resolved.Ok -> PrepareResult.Ready(r.preview)
        }

    override suspend fun commit(call: ToolCall, ctx: AssistantContext): ToolReply {
        val resolved = when (val r = resolve(call, ctx)) {
            is Resolved.Bad -> return ToolReply.Failure(r.problem, r.detail)
            is Resolved.Ok -> r
        }
        return try {
            transactions.save(null, resolved.draft)
            ToolReply.TransactionSaved(resolved.preview)
        } catch (e: UserMessageException) {
            ToolReply.Failure(Problem.FAILED, e.msg)
        }
    }

    private sealed interface Resolved {
        data class Ok(val draft: TransactionDraft, val preview: ToolPreview.Transaction) : Resolved
        data class Bad(val problem: Problem, val detail: UserMsg? = null) : Resolved
    }

    private fun resolve(call: ToolCall, ctx: AssistantContext): Resolved {
        val type = call.arg("type")?.let { runCatching { TxType.valueOf(it) }.getOrNull() }
            ?.takeIf { it != TxType.TRANSFER } ?: return Resolved.Bad(Problem.INVALID_ARGUMENT)
        val minor = call.arg("amount")?.toLongOrNull()?.takeIf { it > 0 } ?: return Resolved.Bad(Problem.AMOUNT_MISSING)

        val finance = ctx.finance
        val activeWallets = finance.wallets.filter { !it.isArchived }
        if (activeWallets.isEmpty()) return Resolved.Bad(Problem.NO_WALLET)
        val wallet: Wallet = call.arg("wallet")?.let { wanted ->
            activeWallets.firstOrNull { Words.normalize(it.name) == Words.normalize(wanted) }
                ?: return Resolved.Bad(Problem.WALLET_NOT_FOUND)
        } ?: activeWallets.first()

        val kind = if (type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        val candidates = finance.categories.filter { !it.isArchived && it.kind == kind }
        val category = call.arg("category")?.let { wanted -> candidates.firstOrNull { Words.normalize(it.name) == Words.normalize(wanted) } }
            ?: candidates.firstOrNull { it.systemKey == if (kind == CategoryKind.INCOME) "income_other" else "expense_other" }
            ?: return Resolved.Bad(Problem.NO_CATEGORY)

        val occurredAt = call.arg("date")?.let { runCatching { LocalDate.parse(it) }.getOrNull() }
            ?.takeIf { it != ctx.today }
            ?.let { it.atTime(LocalTime.NOON).atZone(ctx.zone).toInstant().toEpochMilli() }
            ?: ctx.nowMillis
        val note = call.arg("note").orEmpty()

        val draft = TransactionDraft(type, Money(minor), wallet.id, null, category.id, note, occurredAt)
        val error = TransactionRules.validate(draft, finance.wallets.associateBy { it.id }, finance.categories.associateBy { it.id })
        if (error != null) return Resolved.Bad(Problem.FAILED, error)
        return Resolved.Ok(draft, ToolPreview.Transaction(type, Money(minor), wallet.name, category.name, note, occurredAt))
    }

    companion object {
        const val NAME = "catat_transaksi"
    }
}
