package com.andreas.xenon.domain.assistant

import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.domain.assistant.understanding.DataBoundary
import com.andreas.xenon.domain.assistant.understanding.ResolverChain

/** Hasil [Assistant.interpret]. */
sealed interface Interpretation {
    data class Answer(val reply: ToolReply) : Interpretation

    data class Rejected(val problem: Problem, val detail: UserMsg? = null, val param: String? = null) : Interpretation

    /**
     * Kemampuan yang mengubah data berhenti di sini sampai pengguna menyetujui. Konstruktor internal:
     * hanya [Assistant] yang bisa membuatnya, jadi UI tidak bisa memalsukan persetujuan.
     */
    class NeedsConfirmation internal constructor(
        internal val call: ToolCall,
        val spec: ToolSpec,
        val preview: ToolPreview,
        val confirmation: Confirmation,
        /** Siapa yang memahami ucapan. [DataBoundary.REMOTE] = diusulkan model bahasa; UI menandainya. */
        val origin: DataBoundary,
    ) : Interpretation {
        private val used = java.util.concurrent.atomic.AtomicBoolean(false)

        /** Menandai persetujuan/penolakan ini terpakai. True hanya untuk pemanggil pertama. */
        internal fun claim(): Boolean = used.compareAndSet(false, true)
    }
}

/**
 * Pintu tunggal dari ucapan ke hasil, tidak peduli ucapan itu dari suara atau ketikan. Urutannya:
 * konteks -> resolver (urut, dengan batas privasi) -> validasi skema -> tool.
 *
 * Aturan keselamatan yang dijaga di sini, bukan di tiap tool:
 * 1. [ActionTool] tidak pernah dijalankan oleh [interpret]; hanya [confirm] yang boleh.
 * 2. Tingkat konfirmasi tidak bisa lebih lemah dari yang diwajibkan [Risk].
 * 3. Argumen dari resolver mana pun divalidasi terhadap [ToolSpec] sebelum tool disentuh.
 */
class Assistant(
    private val registry: ToolRegistry,
    private val resolvers: ResolverChain,
    private val contextProvider: AssistantContextProvider,
    private val policy: ConfirmationPolicy = ConfirmationPolicy.Default,
    private val observer: AssistantObserver = AssistantObserver.None,
) {
    val tools: List<ToolSpec> get() = registry.specs

    suspend fun interpret(utterance: Utterance): Interpretation {
        val ctx = contextProvider.load()
        val resolved = resolvers.resolve(utterance, ctx, registry.specs)
        if (resolved is ResolverChain.Result.Reply) {
            emit(AssistantEvent.Unmatched(utterance.source))
            return Interpretation.Answer(ToolReply.Message(resolved.text))
        }
        val callResult = resolved as? ResolverChain.Result.Call
        val tool = callResult?.let { registry.find(it.call.tool) }
        if (callResult == null || tool == null) {
            emit(AssistantEvent.Unmatched(utterance.source))
            return Interpretation.Rejected(Problem.NOT_UNDERSTOOD)
        }
        val call = callResult.call
        emit(AssistantEvent.Resolved(tool.spec.name, utterance.source, callResult.boundary))

        ToolCallValidator.validate(tool.spec, call)?.let { violation ->
            emit(AssistantEvent.Rejected(tool.spec.name, violation.problem))
            return Interpretation.Rejected(violation.problem, param = violation.param)
        }

        return when (tool) {
            is QueryTool -> Interpretation.Answer(tool.query(call, ctx)).also { emitExecuted(tool.spec, it.reply) }
            is ActionTool -> when (val prepared = tool.prepare(call, ctx)) {
                is PrepareResult.Invalid -> {
                    emit(AssistantEvent.Rejected(tool.spec.name, prepared.problem))
                    Interpretation.Rejected(prepared.problem, prepared.detail)
                }
                is PrepareResult.Ready -> {
                    val level = strictest(policy.levelFor(tool.spec), floorFor(tool.spec.risk))
                    emit(AssistantEvent.Proposed(tool.spec.name, level))
                    Interpretation.NeedsConfirmation(call, tool.spec, prepared.preview, level, callResult.boundary)
                }
            }
        }
    }

    /** Dipanggil hanya setelah pengguna menyetujui [pending]. Konteks dibaca ulang agar tidak memakai data basi. */
    suspend fun confirm(pending: Interpretation.NeedsConfirmation): ToolReply {
        // Satu persetujuan hanya boleh menjalankan satu penulisan, apa pun pemanggilnya.
        if (!pending.claim()) return ToolReply.Failure(Problem.FAILED)
        val tool = registry.find(pending.call.tool) as? ActionTool
            ?: return ToolReply.Failure(Problem.NOT_UNDERSTOOD)
        val reply = tool.commit(pending.call, contextProvider.load())
        emitExecuted(tool.spec, reply)
        return reply
    }

    /** Pengguna menolak ringkasan. Tidak ada yang ditulis. */
    fun decline(pending: Interpretation.NeedsConfirmation) {
        if (!pending.claim()) return
        emit(AssistantEvent.Declined(pending.spec.name))
    }

    private fun emitExecuted(spec: ToolSpec, reply: ToolReply) =
        emit(AssistantEvent.Executed(spec.name, reply !is ToolReply.Failure))

    private fun emit(event: AssistantEvent) {
        runCatching { observer.onEvent(event) }
    }

    private fun floorFor(risk: Risk) = if (risk == Risk.DESTRUCTIVE) Confirmation.STRICT else Confirmation.STANDARD

    private fun strictest(a: Confirmation, b: Confirmation) = if (a == Confirmation.STRICT || b == Confirmation.STRICT) {
        Confirmation.STRICT
    } else {
        Confirmation.STANDARD
    }
}
