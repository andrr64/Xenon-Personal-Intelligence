package com.andreas.xenon.domain.usecase.transaction

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.CategorySplit
import com.andreas.xenon.domain.model.TransactionDraft
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class TransactionRulesTest {
    private val wallet = Wallet(1L, "Tunai", WalletType.CASH, colorHex = null, isArchived = false)
    private val bank = Wallet(2L, "BCA", WalletType.BANK, colorHex = null, isArchived = false)
    private val wallets = mapOf(1L to wallet, 2L to bank)

    private val food = Category(10L, "Makan", CategoryKind.EXPENSE, "food", null, null, false)
    private val drink = Category(11L, "Minum", CategoryKind.EXPENSE, "coffee", null, null, false)
    private val salary = Category(12L, "Gaji", CategoryKind.INCOME, "salary", null, null, false)
    private val archived = Category(13L, "Arsip", CategoryKind.EXPENSE, "other", null, null, true)
    private val categories = mapOf(10L to food, 11L to drink, 12L to salary, 13L to archived)

    @Test
    fun validSingleCategoryExpense() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(50_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            note = "",
            occurredAt = 1000L,
        )
        assertNull(TransactionRules.validate(draft, wallets, categories))
    }

    @Test
    fun validMultiCategorySplitsExpense() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            splits = listOf(
                CategorySplit(10L, Money(70_000L)),
                CategorySplit(11L, Money(30_000L)),
            ),
            note = "",
            occurredAt = 1000L,
        )
        assertNull(TransactionRules.validate(draft, wallets, categories))
    }

    @Test
    fun multiCategorySplitsSumMismatch() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            splits = listOf(
                CategorySplit(10L, Money(60_000L)),
                CategorySplit(11L, Money(30_000L)), // Total 90k != 100k
            ),
            note = "",
            occurredAt = 1000L,
        )
        val err = TransactionRules.validate(draft, wallets, categories)
        assertEquals(MsgKey.TX_SPLIT_SUM_MISMATCH, err?.key)
    }

    @Test
    fun multiCategorySplitsAmountZeroOrNegative() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            splits = listOf(
                CategorySplit(10L, Money(100_000L)),
                CategorySplit(11L, Money(0L)),
            ),
            note = "",
            occurredAt = 1000L,
        )
        val err = TransactionRules.validate(draft, wallets, categories)
        assertEquals(MsgKey.TX_SPLIT_AMOUNT_INVALID, err?.key)
    }

    @Test
    fun multiCategorySplitsKindMismatch() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            splits = listOf(
                CategorySplit(10L, Money(50_000L)),
                CategorySplit(12L, Money(50_000L)), // 12L is INCOME!
            ),
            note = "",
            occurredAt = 1000L,
        )
        val err = TransactionRules.validate(draft, wallets, categories)
        assertEquals(MsgKey.TX_CATEGORY_KIND_MISMATCH, err?.key)
    }

    @Test
    fun multiCategorySplitsArchivedCategory() {
        val draft = TransactionDraft(
            type = TxType.EXPENSE,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = null,
            categoryId = 10L,
            splits = listOf(
                CategorySplit(10L, Money(50_000L)),
                CategorySplit(13L, Money(50_000L)), // 13L is archived!
            ),
            note = "",
            occurredAt = 1000L,
        )
        val err = TransactionRules.validate(draft, wallets, categories)
        assertEquals(MsgKey.CATEGORY_ARCHIVED, err?.key)
    }

    @Test
    fun transferWithSplitsFails() {
        val draft = TransactionDraft(
            type = TxType.TRANSFER,
            amount = Money(100_000L),
            walletId = 1L,
            toWalletId = 2L,
            categoryId = null,
            splits = listOf(CategorySplit(10L, Money(100_000L))),
            note = "",
            occurredAt = 1000L,
        )
        val err = TransactionRules.validate(draft, wallets, categories)
        assertEquals(MsgKey.TX_TRANSFER_HAS_CATEGORY, err?.key)
    }
}
