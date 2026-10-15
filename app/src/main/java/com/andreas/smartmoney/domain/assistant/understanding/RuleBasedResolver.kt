package com.andreas.smartmoney.domain.assistant.understanding

import com.andreas.smartmoney.domain.assistant.AssistantContext
import com.andreas.smartmoney.domain.assistant.ToolCall
import com.andreas.smartmoney.domain.assistant.ToolSpec
import com.andreas.smartmoney.domain.assistant.Utterance

/** Pencocok aturan untuk satu tool: murni teks ke argumen, tanpa database dan tanpa efek samping. */
interface RuleMatcher {
    /** Nama tool yang dituju; harus ada di registry. */
    val tool: String

    /** Null bila ucapan bukan untuk tool ini. */
    fun match(text: String, ctx: AssistantContext): ScoredCall?
}

data class ScoredCall(val args: Map<String, String>, val score: Double)

/**
 * Resolver berbasis aturan, berjalan penuh di perangkat. Setiap [RuleMatcher] memberi skor dan yang
 * tertinggi menang; seri dimenangkan matcher yang didaftarkan lebih dulu.
 */
class RuleBasedResolver(private val matchers: List<RuleMatcher>) : IntentResolver {
    override val boundary = DataBoundary.ON_DEVICE

    val matcherTools: List<String> get() = matchers.map { it.tool }

    override suspend fun resolve(utterance: Utterance, ctx: AssistantContext, specs: List<ToolSpec>): Resolution {
        val text = utterance.text.trim()
        if (text.isEmpty()) return Resolution.NoMatch
        val known = specs.mapTo(HashSet()) { it.name }
        val best = matchers
            .filter { it.tool in known }
            .mapNotNull { m -> m.match(text, ctx)?.let { m to it } }
            .maxByOrNull { it.second.score }
            ?: return Resolution.NoMatch
        return Resolution.Matched(ToolCall(best.first.tool, best.second.args), best.second.score.coerceAtMost(1.0))
    }
}
