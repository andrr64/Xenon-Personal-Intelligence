package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.model.WalletWithBalance
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class RulesTest {
    private fun category(
        id: Long,
        kind: CategoryKind = CategoryKind.EXPENSE,
        systemKey: String? = null,
        archived: Boolean = false,
    ) = Category(
        id = id,
        name = "k$id",
        kind = kind,
        iconKey = "other",
        colorHex = null,
        systemKey = systemKey,
        isArchived = archived,
    )

    @Test
    fun nameError_rejects_empty_and_too_long_names() {
        assertEquals("Nama tidak boleh kosong", NameRules.error(""))
        assertEquals("Nama maksimal 40 karakter", NameRules.error("a".repeat(41)))
        assertNull(NameRules.error("a".repeat(40)))
    }

    @Test
    fun archiveError_requires_zero_balance() {
        assertNull(WalletRules.archiveError(Money.ZERO))
        assertEquals("Saldo wallet harus Rp 0 sebelum diarsipkan", WalletRules.archiveError(Money(1)))
        assertEquals("Saldo wallet harus Rp 0 sebelum diarsipkan", WalletRules.archiveError(Money(-1)))
    }

    @Test
    fun netWorth_leaves_out_archived_wallets() {
        val active = WalletWithBalance(Wallet(1, "Tunai", WalletType.CASH, null, isArchived = false), Money(500))
        val archived = WalletWithBalance(Wallet(2, "Lama", WalletType.BANK, null, isArchived = true), Money(900))
        assertEquals(Money(500), WalletRules.netWorth(listOf(active, archived)))
    }

    @Test
    fun deleteError_blocks_system_categories() {
        assertEquals(
            "Kategori bawaan tidak bisa dihapus, arsipkan saja",
            CategoryRules.deleteError(category(1, systemKey = "expense_food")),
        )
        assertNull(CategoryRules.deleteError(category(2)))
    }

    @Test
    fun transferTargets_same_kind_not_self_not_archived() {
        val source = category(1)
        val all = listOf(
            source,
            category(2),
            category(3, kind = CategoryKind.INCOME),
            category(4, archived = true),
        )
        assertEquals(listOf(2L), CategoryRules.transferTargets(source, all).map { it.id })
    }

    @Test
    fun transferError_requires_same_kind() {
        assertEquals("Kategori tujuan harus berjenis sama", CategoryRules.transferError(category(1), category(2, CategoryKind.INCOME)))
        assertNull(CategoryRules.transferError(category(1), category(2)))
    }

    @Test
    fun aiCredential_reports_first_failing_rule_in_order() {
        assertEquals("Label tidak boleh kosong", AiCredentialRules.firstError(AiProviderId.OPENAI, "", "sk-12345678", null))
        assertEquals("API key terlalu pendek", AiCredentialRules.firstError(AiProviderId.OPENAI, "Utama", "short", null))
        assertEquals(
            "Base URL wajib diisi untuk penyedia kustom",
            AiCredentialRules.firstError(AiProviderId.CUSTOM_OPENAI, "Utama", "sk-12345678", null),
        )
        assertNull(AiCredentialRules.firstError(AiProviderId.OPENAI, "Utama", "sk-12345678", null))
    }
}
