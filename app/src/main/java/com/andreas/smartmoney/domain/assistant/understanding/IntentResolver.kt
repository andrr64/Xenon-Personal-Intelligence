package com.andreas.smartmoney.domain.assistant.understanding

import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.ToolCall
import com.andreas.smartmoney.domain.assistant.ToolSpec
import com.andreas.smartmoney.domain.assistant.Utterance

/**
 * Ke mana data ucapan pergi saat resolver bekerja. Ini bagian dari kontrak privasi (ADR-012, ADR-013):
 * resolver [REMOTE] tidak pernah dipanggil kecuali pengguna mengizinkan secara eksplisit.
 */
enum class DataBoundary { ON_DEVICE, REMOTE }

sealed interface Resolution {
    /** [confidence] 0..1. */
    data class Matched(val call: ToolCall, val confidence: Double) : Resolution
    data object NoMatch : Resolution
}

/**
 * Mengubah ucapan menjadi satu [ToolCall]. Hari ini hanya [RuleBasedResolver]; resolver berbasis
 * model bahasa nantinya memakai [specs] apa adanya sebagai daftar fungsi. Hasil resolver tidak dipercaya:
 * [com.andreas.smartmoney.domain.assistant.Assistant] memvalidasinya terhadap skema.
 */
interface IntentResolver {
    val boundary: DataBoundary
    suspend fun resolve(utterance: Utterance, ctx: AssistantContext, specs: List<ToolSpec>): Resolution
}

/**
 * Mencoba resolver berurutan; yang pertama dengan keyakinan >= [minConfidence] menang. Resolver
 * [DataBoundary.REMOTE] dilewati sepenuhnya selama [allowRemote] false.
 */
class ResolverChain(
    private val resolvers: List<IntentResolver>,
    private val allowRemote: () -> Boolean = { false },
    private val minConfidence: Double = MIN_CONFIDENCE,
) {
    data class Result(val call: ToolCall, val boundary: DataBoundary)

    suspend fun resolve(utterance: Utterance, ctx: AssistantContext, specs: List<ToolSpec>): Result? {
        for (resolver in resolvers) {
            if (resolver.boundary == DataBoundary.REMOTE && !allowRemote()) continue
            val resolution = resolver.resolve(utterance, ctx, specs)
            if (resolution is Resolution.Matched && resolution.confidence >= minConfidence) {
                return Result(resolution.call, resolver.boundary)
            }
        }
        return null
    }

    companion object {
        const val MIN_CONFIDENCE = 0.5
    }
}
