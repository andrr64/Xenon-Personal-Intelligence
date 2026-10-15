package com.andreas.smartmoney.domain.assistant

import com.andreas.smartmoney.domain.assistant.tools.DefaultTools
import com.andreas.smartmoney.domain.assistant.understanding.rules.IndonesianRules
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Tes kontrak untuk seluruh isi registry bawaan. Tool atau aturan baru otomatis ikut diperiksa,
 * sehingga pondasi tetap benar tanpa menulis tes khusus untuk setiap penambahan.
 */
class AssistantContractTest {
    private val transactions = FakeTransactions()
    private val registry = DefaultTools.registry(transactions, FakeWallets())
    private val assistant = testAssistant(transactions, registry = registry)

    @Test
    fun every_tool_is_fully_documented() {
        for (spec in registry.specs) {
            assertTrue("${spec.name}: deskripsi kosong", spec.description.isNotBlank())
            assertTrue("${spec.name}: contoh kosong", spec.examples.isNotEmpty())
            for (p in spec.params) {
                assertTrue("${spec.name}.${p.name}: deskripsi kosong", p.description.isNotBlank())
                if (p.type == ParamType.ENUM) assertTrue("${spec.name}.${p.name}: enum kosong", p.enumValues.isNotEmpty())
            }
            assertEquals("${spec.name}: nama param tidak unik", spec.params.size, spec.params.map { it.name }.toSet().size)
        }
    }

    @Test
    fun every_example_routes_to_its_own_tool() {
        for (spec in registry.specs) for (example in spec.examples) {
            val result = assistant.say(example)
            val tool = when (result) {
                is Interpretation.NeedsConfirmation -> result.spec.name
                is Interpretation.Answer -> spec.name.takeIf { result.reply !is ToolReply.Failure }
                is Interpretation.Rejected -> null
            }
            assertEquals("contoh \"$example\" harus menuju ${spec.name}", spec.name, tool)
        }
    }

    @Test
    fun no_example_writes_without_confirmation() {
        for (spec in registry.specs) for (example in spec.examples) assistant.say(example)
        assertTrue("interpret tidak boleh menulis", transactions.saved.isEmpty())
    }

    @Test
    fun every_non_read_example_asks_for_confirmation_at_least_as_strict_as_its_risk() {
        for (spec in registry.specs.filter { it.risk != Risk.READ }) for (example in spec.examples) {
            val result = assistant.say(example) as Interpretation.NeedsConfirmation
            if (spec.risk == Risk.DESTRUCTIVE) assertEquals(Confirmation.STRICT, result.confirmation)
        }
    }

    @Test
    fun every_rule_matcher_targets_a_registered_tool() {
        val names = registry.specs.map { it.name }.toSet()
        for (matcher in IndonesianRules.default()) assertTrue("${matcher.tool} tidak terdaftar", matcher.tool in names)
    }

    @Test
    fun every_default_tool_has_a_rule_matcher() {
        val covered = IndonesianRules.default().map { it.tool }.toSet()
        for (spec in registry.specs) assertTrue("${spec.name} belum punya aturan bahasa", spec.name in covered)
    }

    @Test
    fun resolver_arguments_always_satisfy_the_schema() {
        for (spec in registry.specs) for (example in spec.examples) {
            val result = assistant.say(example)
            assertFalse("$example: argumen melanggar skema", result is Interpretation.Rejected && result.param != null)
        }
    }
}
