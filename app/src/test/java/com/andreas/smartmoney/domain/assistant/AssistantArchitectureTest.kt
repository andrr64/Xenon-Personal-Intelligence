package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.domain.assistant.understanding.DataBoundary
import com.andreas.smartmoney.domain.assistant.understanding.IntentResolver
import com.andreas.smartmoney.domain.assistant.understanding.Resolution
import com.andreas.smartmoney.domain.assistant.understanding.rules.IndonesianRules
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Menjaga invarian pondasi: privasi resolver, jenjang konfirmasi, validasi skema, dan pengamat. */
class AssistantArchitectureTest {
    private class FakeResolver(
        override val boundary: DataBoundary,
        private val result: Resolution,
    ) : IntentResolver {
        var calls = 0
        override suspend fun resolve(utterance: Utterance, ctx: AssistantContext, specs: List<ToolSpec>): Resolution {
            calls++
            return result
        }
    }

    private fun balanceCall(args: Map<String, String> = emptyMap()) =
        Resolution.Matched(ToolCall("lihat_saldo", args), 0.9)

    /** Tool yang menghapus data; dipakai untuk menguji jenjang konfirmasi tanpa tool nyata. */
    private class ClearEverythingTool : ActionTool {
        var committed = 0
        override val spec = ToolSpec("hapus_semua", "Menghapus semuanya.", emptyList(), Risk.DESTRUCTIVE, listOf("hapus semua"))
        override suspend fun prepare(call: ToolCall, ctx: AssistantContext) =
            PrepareResult.Ready(ToolPreview.Transaction(com.andreas.smartmoney.domain.model.TxType.EXPENSE, com.andreas.smartmoney.core.money.Money(1), "x", null, "", 0))

        override suspend fun commit(call: ToolCall, ctx: AssistantContext): ToolReply {
            committed++
            return ToolReply.Failure(Problem.FAILED)
        }
    }

    @Test
    fun remote_resolvers_are_never_called_unless_allowed() {
        val remote = FakeResolver(DataBoundary.REMOTE, balanceCall())
        val blocked = testAssistant(resolvers = listOf(remote), allowRemote = false)
        assertEquals(Interpretation.Rejected(Problem.NOT_UNDERSTOOD), blocked.say("apa saja"))
        assertEquals(0, remote.calls)

        val allowed = testAssistant(resolvers = listOf(remote), allowRemote = true)
        assertTrue(allowed.say("apa saja") is Interpretation.Answer)
        assertEquals(1, remote.calls)
    }

    @Test
    fun on_device_resolver_wins_first_and_remote_is_only_a_fallback() {
        val remote = FakeResolver(DataBoundary.REMOTE, balanceCall())
        val assistant = testAssistant(resolvers = listOf(IndonesianRules.resolver(), remote), allowRemote = true)
        assertTrue(assistant.say("berapa saldo saya") is Interpretation.Answer)
        assertEquals("resolver jarak jauh tidak boleh dipanggil bila aturan lokal sudah paham", 0, remote.calls)
        assertTrue(assistant.say("tolong lakukan sesuatu") is Interpretation.Answer)
        assertEquals(1, remote.calls)
    }

    @Test
    fun low_confidence_resolution_is_ignored() {
        val weak = FakeResolver(DataBoundary.ON_DEVICE, Resolution.Matched(ToolCall("lihat_saldo", emptyMap()), 0.2))
        assertEquals(Interpretation.Rejected(Problem.NOT_UNDERSTOOD), testAssistant(resolvers = listOf(weak)).say("x"))
    }

    @Test
    fun resolver_output_is_validated_against_the_schema() {
        fun run(args: Map<String, String>) =
            testAssistant(resolvers = listOf(FakeResolver(DataBoundary.ON_DEVICE, balanceCall(args)))).say("x")
        assertEquals(Interpretation.Rejected(Problem.INVALID_ARGUMENT, param = "diretas"), run(mapOf("diretas" to "1")))
        val bogusTool = testAssistant(
            resolvers = listOf(FakeResolver(DataBoundary.ON_DEVICE, Resolution.Matched(ToolCall("tidak_ada", emptyMap()), 0.9))),
        ).say("x")
        assertEquals(Interpretation.Rejected(Problem.NOT_UNDERSTOOD), bogusTool)
    }

    @Test
    fun validator_checks_types_enums_ranges_and_required() {
        val summary = ToolSpec(
            "t", "t",
            listOf(
                ToolParam("e", "e", ParamType.ENUM, false, enumValues = listOf("A")),
                ToolParam("n", "n", ParamType.INTEGER, false, range = 1..12),
                ToolParam("d", "d", ParamType.DATE, false),
                ToolParam("a", "a", ParamType.AMOUNT, true),
            ),
            Risk.READ, listOf("t"),
        )
        fun check(vararg pairs: Pair<String, String>) = ToolCallValidator.validate(summary, ToolCall("t", mapOf(*pairs)))
        assertEquals(CallViolation(Problem.AMOUNT_MISSING, "a"), check())
        assertEquals(null, check("a" to "5"))
        assertEquals(CallViolation(Problem.INVALID_ARGUMENT, "a"), check("a" to "-5"))
        assertEquals(CallViolation(Problem.INVALID_ARGUMENT, "e"), check("a" to "5", "e" to "B"))
        assertEquals(CallViolation(Problem.INVALID_ARGUMENT, "n"), check("a" to "5", "n" to "13"))
        assertEquals(CallViolation(Problem.INVALID_ARGUMENT, "d"), check("a" to "5", "d" to "kemarin"))
        assertEquals(CallViolation(Problem.INVALID_ARGUMENT, "x"), check("a" to "5", "x" to "1"))
    }

    @Test
    fun destructive_tools_are_always_strict_even_if_policy_is_lenient() {
        val tool = ClearEverythingTool()
        val registry = ToolRegistry(listOf(tool))
        val lenient = ConfirmationPolicy { Confirmation.STANDARD }
        val assistant = testAssistant(
            registry = registry,
            resolvers = listOf(FakeResolver(DataBoundary.ON_DEVICE, Resolution.Matched(ToolCall("hapus_semua", emptyMap()), 0.9))),
            policy = lenient,
        )
        val pending = assistant.say("hapus semua") as Interpretation.NeedsConfirmation
        assertEquals(Confirmation.STRICT, pending.confirmation)
        assertEquals("belum boleh dijalankan", 0, tool.committed)
        runBlocking { assistant.confirm(pending) }
        assertEquals(1, tool.committed)
    }

    @Test
    fun policy_can_tighten_a_write_tool() {
        val strict = ConfirmationPolicy { Confirmation.STRICT }
        val pending = testAssistant(policy = strict).say("catat pengeluaran 25 ribu makan")
        assertEquals(Confirmation.STRICT, (pending as Interpretation.NeedsConfirmation).confirmation)
    }

    @Test
    fun registry_enforces_tool_kind_matches_risk_and_naming() {
        class BadQuery : QueryTool {
            override val spec = ToolSpec("buruk", "x", emptyList(), Risk.WRITE, listOf("x"))
            override suspend fun query(call: ToolCall, ctx: AssistantContext) = ToolReply.Failure(Problem.FAILED)
        }
        class BadAction : ActionTool {
            override val spec = ToolSpec("buruk", "x", emptyList(), Risk.READ, listOf("x"))
            override suspend fun prepare(call: ToolCall, ctx: AssistantContext) = PrepareResult.Invalid(Problem.FAILED)
            override suspend fun commit(call: ToolCall, ctx: AssistantContext) = ToolReply.Failure(Problem.FAILED)
        }
        class BadName : QueryTool {
            override val spec = ToolSpec("Buruk Nama", "x", emptyList(), Risk.READ, listOf("x"))
            override suspend fun query(call: ToolCall, ctx: AssistantContext) = ToolReply.Failure(Problem.FAILED)
        }
        for (bad in listOf<Tool>(BadQuery(), BadAction(), BadName())) {
            try {
                ToolRegistry(listOf(bad))
                error("registry harus menolak ${bad.spec.name}")
            } catch (_: IllegalArgumentException) {
            }
        }
    }

    @Test
    fun observer_sees_the_whole_lifecycle_without_user_content() {
        val observer = RecordingObserver()
        val assistant = testAssistant(observer = observer)
        val pending = assistant.say("catat pengeluaran 25 ribu makan", InputSource.VOICE) as Interpretation.NeedsConfirmation
        runBlocking { assistant.confirm(pending) }
        assistant.say("halo apa kabar")
        val declined = assistant.say("catat pengeluaran 5 ribu parkir") as Interpretation.NeedsConfirmation
        assistant.decline(declined)

        assertEquals(
            listOf(
                AssistantEvent.Resolved("catat_transaksi", InputSource.VOICE, DataBoundary.ON_DEVICE),
                AssistantEvent.Proposed("catat_transaksi", Confirmation.STANDARD),
                AssistantEvent.Executed("catat_transaksi", true),
                AssistantEvent.Unmatched(InputSource.TEXT),
                AssistantEvent.Resolved("catat_transaksi", InputSource.TEXT, DataBoundary.ON_DEVICE),
                AssistantEvent.Proposed("catat_transaksi", Confirmation.STANDARD),
                AssistantEvent.Declined("catat_transaksi"),
            ),
            observer.events,
        )
    }

    @Test
    fun a_throwing_observer_cannot_break_the_flow() {
        val assistant = testAssistant(observer = { error("pengamat rusak") })
        assertTrue(assistant.say("berapa saldo saya") is Interpretation.Answer)
    }
}
