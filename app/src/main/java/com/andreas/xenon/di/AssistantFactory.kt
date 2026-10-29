package com.andreas.xenon.di

import com.andreas.xenon.domain.assistant.Assistant
import com.andreas.xenon.domain.assistant.FinanceContextProvider
import com.andreas.xenon.domain.assistant.tools.DefaultTools
import com.andreas.xenon.domain.assistant.understanding.ResolverChain
import com.andreas.xenon.domain.assistant.understanding.llm.LlmIntentResolver
import com.andreas.xenon.domain.assistant.understanding.llm.RepositoryLlm
import com.andreas.xenon.domain.assistant.understanding.rules.IndonesianRules

/**
 * Merakit [Assistant] dari isi [UnlockedScope]. Di sini urutan resolver dan gerbang privasi ditetapkan
 * (ADR-013/014), bukan di lapisan UI: aturan lokal dulu, AI hanya cadangan dan hanya bila pengguna mengizinkan.
 */
object AssistantFactory {
    fun create(scope: UnlockedScope, container: AppContainer): Assistant = Assistant(
        registry = DefaultTools.registry(scope.transactions, scope.wallets),
        resolvers = ResolverChain(
            resolvers = listOf(IndonesianRules.resolver(), LlmIntentResolver(RepositoryLlm(scope.ai))),
            allowRemote = { container.assistantRemoteAllowed.value },
        ),
        contextProvider = FinanceContextProvider(scope.wallets, scope.categories, container.clock),
    )
}
