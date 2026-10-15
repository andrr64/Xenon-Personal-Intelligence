package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.domain.assistant.tools.DefaultTools
import com.andreas.smartmoney.domain.assistant.understanding.IntentResolver
import com.andreas.smartmoney.domain.assistant.understanding.ResolverChain
import com.andreas.smartmoney.domain.assistant.understanding.rules.IndonesianRules
import kotlinx.coroutines.runBlocking

internal class RecordingObserver : AssistantObserver {
    val events = mutableListOf<AssistantEvent>()
    override fun onEvent(event: AssistantEvent) {
        events += event
    }
}

internal fun testAssistant(
    transactions: FakeTransactions = FakeTransactions(),
    wallets: FakeWallets = FakeWallets(),
    registry: ToolRegistry = DefaultTools.registry(transactions, wallets),
    resolvers: List<IntentResolver> = listOf(IndonesianRules.resolver()),
    allowRemote: Boolean = false,
    policy: ConfirmationPolicy = ConfirmationPolicy.Default,
    observer: AssistantObserver = AssistantObserver.None,
) = Assistant(
    registry = registry,
    resolvers = ResolverChain(resolvers, allowRemote = { allowRemote }),
    contextProvider = { testContext() },
    policy = policy,
    observer = observer,
)

internal fun Assistant.say(text: String, source: InputSource = InputSource.TEXT): Interpretation =
    runBlocking { interpret(Utterance(text, source)) }
