package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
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

    /** Pesan galat dibandingkan lewat kunci dan argumennya, bukan lewat teks (teks ada di strings.xml). */
    private fun UserMsg?.assertIs(key: MsgKey, vararg args: Any) {
        assertEquals(key, this?.key)
        assertEquals(args.toList(), this?.args.orEmpty())
    }

    @Test
    fun nameError_rejects_empty_and_too_long_names() {
        NameRules.error("").assertIs(MsgKey.NAME_EMPTY)
        NameRules.error("a".repeat(41)).assertIs(MsgKey.NAME_TOO_LONG, 40)
        assertNull(NameRules.error("a".repeat(40)))
    }

    @Test
    fun archiveError_requires_zero_balance() {
        assertNull(WalletRules.archiveError(Money.ZERO))
        WalletRules.archiveError(Money(1)).assertIs(MsgKey.WALLET_ARCHIVE_NOT_ZERO)
        WalletRules.archiveError(Money(-1)).assertIs(MsgKey.WALLET_ARCHIVE_NOT_ZERO)
    }

    @Test
    fun netWorth_leaves_out_archived_wallets() {
        val active = WalletWithBalance(Wallet(1, "Tunai", WalletType.CASH, null, isArchived = false), Money(500))
        val archived = WalletWithBalance(Wallet(2, "Lama", WalletType.BANK, null, isArchived = true), Money(900))
        assertEquals(Money(500), WalletRules.netWorth(listOf(active, archived)))
    }

    @Test
    fun deleteError_blocks_system_categories() {
        CategoryRules.deleteError(category(1, systemKey = "expense_food")).assertIs(MsgKey.CATEGORY_DELETE_SYSTEM)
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
        CategoryRules.transferError(category(1), category(2, CategoryKind.INCOME)).assertIs(MsgKey.CATEGORY_TRANSFER_KIND)
        assertNull(CategoryRules.transferError(category(1), category(2)))
    }

    @Test
    fun aiCredential_reports_first_failing_rule_in_order() {
        AiCredentialRules.firstError(AiProviderId.OPENAI, "", "sk-12345678", null).assertIs(MsgKey.CRED_LABEL_EMPTY)
        AiCredentialRules.firstError(AiProviderId.OPENAI, "Utama", "short", null).assertIs(MsgKey.CRED_KEY_TOO_SHORT)
        AiCredentialRules.firstError(AiProviderId.CUSTOM_OPENAI, "Utama", "sk-12345678", null)
            .assertIs(MsgKey.CRED_BASE_URL_REQUIRED)
        assertNull(AiCredentialRules.firstError(AiProviderId.OPENAI, "Utama", "sk-12345678", null))
    }
}
