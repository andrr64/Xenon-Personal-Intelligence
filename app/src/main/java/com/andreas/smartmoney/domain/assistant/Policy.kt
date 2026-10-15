package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import java.time.ZoneId

/**
 * Kebijakan konfirmasi. Hanya bisa memperketat: [Assistant] menjamin setiap [ActionTool] minimal
 * [Confirmation.STANDARD] dan setiap [Risk.DESTRUCTIVE] minimal [Confirmation.STRICT], apa pun jawaban kebijakan.
 */
fun interface ConfirmationPolicy {
    fun levelFor(spec: ToolSpec): Confirmation

    companion object {
        val Default = ConfirmationPolicy { spec ->
            if (spec.risk == Risk.DESTRUCTIVE) Confirmation.STRICT else Confirmation.STANDARD
        }
    }
}

/** Kejadian yang bisa diamati. Sengaja tanpa isi ucapan atau nominal: hanya nama tool, agar aman dicatat. */
sealed interface AssistantEvent {
    data class Resolved(val tool: String, val source: InputSource, val boundary: com.andreas.smartmoney.domain.assistant.understanding.DataBoundary) : AssistantEvent
    data class Unmatched(val source: InputSource) : AssistantEvent
    data class Rejected(val tool: String, val problem: Problem) : AssistantEvent
    data class Proposed(val tool: String, val confirmation: Confirmation) : AssistantEvent
    data class Declined(val tool: String) : AssistantEvent
    data class Executed(val tool: String, val succeeded: Boolean) : AssistantEvent
}

/** Titik pasang untuk pencatatan/audit/analitik lokal. Implementasi tidak boleh melempar atau memblokir. */
fun interface AssistantObserver {
    fun onEvent(event: AssistantEvent)

    companion object {
        val None = AssistantObserver { }
    }
}

/** Sumber [AssistantContext]. Modul data baru (kalender, catatan, dst.) menambah potongannya di sini. */
fun interface AssistantContextProvider {
    suspend fun load(): AssistantContext
}

/** Konteks dari repositori keuangan. */
class FinanceContextProvider(
    private val wallets: WalletRepository,
    private val categories: CategoryRepository,
    private val clock: AppClock,
    private val zone: () -> ZoneId = Periods::zone,
) : AssistantContextProvider {
    override suspend fun load() = AssistantContext(
        nowMillis = clock.nowMillis(),
        zone = zone(),
        finance = FinanceSnapshot(wallets.wallets(), categories.all()),
    )
}
