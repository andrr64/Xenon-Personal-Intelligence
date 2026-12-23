package com.andreas.xenon.domain.assistant.tools

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.validation.enumValueOrNull
import com.andreas.xenon.domain.assistant.ActionTool
import com.andreas.xenon.domain.assistant.AssistantContext
import com.andreas.xenon.domain.assistant.ParamType
import com.andreas.xenon.domain.assistant.PrepareResult
import com.andreas.xenon.domain.assistant.Problem
import com.andreas.xenon.domain.assistant.Risk
import com.andreas.xenon.domain.assistant.ToolCall
import com.andreas.xenon.domain.assistant.ToolParam
import com.andreas.xenon.domain.assistant.ToolPreview
import com.andreas.xenon.domain.assistant.ToolReply
import com.andreas.xenon.domain.assistant.ToolSpec
import com.andreas.xenon.domain.assistant.text.Words
import com.andreas.xenon.domain.model.WalletDraft
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.NameRules

/** "tambah_dompet": membuat dompet baru, opsional dengan jenis dan saldo awal. Menulis data, jadi wajib dikonfirmasi. */
class AddWalletTool(private val wallets: WalletRepository) : ActionTool {
    override val spec = ToolSpec(
        name = NAME,
        description = "Membuat dompet baru. Wajib ada nama; jenis dan saldo awal opsional.",
        params = listOf(
            ToolParam("name", "Nama dompet, maksimal ${NameRules.MAX_LENGTH} karakter.", ParamType.TEXT, required = true),
            ToolParam(
                "type", "Jenis dompet. Kosong = OTHER.", ParamType.ENUM, required = false,
                enumValues = WalletType.entries.map { it.name },
            ),
            ToolParam("initial_balance", "Saldo awal rupiah utuh, hanya digit. Kosong = 0.", ParamType.AMOUNT, required = false),
        ),
        risk = Risk.WRITE,
        examples = listOf(
            "Buat dompet baru bernama Mandiri dengan saldo 500 ribu",
            "Tambah dompet tabungan",
            "Bikin dompet Dana jenis e-wallet",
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
        val p = resolved.preview
        return try {
            wallets.create(WalletDraft(p.name, p.type, p.initialBalance, colorHex = null))
            ToolReply.WalletCreated(p)
        } catch (e: UserMessageException) {
            ToolReply.Failure(Problem.FAILED, e.msg)
        }
    }

    private sealed interface Resolved {
        data class Ok(val preview: ToolPreview.NewWallet) : Resolved
        data class Bad(val problem: Problem, val detail: com.andreas.xenon.core.result.UserMsg? = null) : Resolved
    }

    private fun resolve(call: ToolCall, ctx: AssistantContext): Resolved {
        val name = call.arg("name")?.trim().orEmpty()
        NameRules.error(name)?.let { return Resolved.Bad(Problem.FAILED, it) }
        if (ctx.finance.wallets.any { !it.isArchived && Words.normalize(it.name) == Words.normalize(name) }) {
            return Resolved.Bad(Problem.WALLET_EXISTS)
        }
        val type = call.arg("type")?.let { enumValueOrNull<WalletType>(it) } ?: WalletType.OTHER
        val balance = call.arg("initial_balance")?.toLongOrNull() ?: 0L
        if (balance < 0L) return Resolved.Bad(Problem.INVALID_ARGUMENT)
        if (balance > Money.MAX_PER_TRANSACTION) return Resolved.Bad(Problem.FAILED, userMsg(MsgKey.AMOUNT_TOO_LARGE))
        return Resolved.Ok(ToolPreview.NewWallet(name, type, Money(balance)))
    }

    companion object {
        const val NAME = "tambah_dompet"
    }
}
