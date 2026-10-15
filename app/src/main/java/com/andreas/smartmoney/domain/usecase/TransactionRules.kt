package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType

/**
 * Aturan keadaan yang sah untuk satu transaksi (dokumen 02 §2.3).
 * Room tidak mendukung CHECK lewat anotasi, jadi aturan dijaga di sini dan diuji.
 */
object TransactionRules {
    const val MAX_NOTE_LENGTH = 200

    /** Mengembalikan pesan kesalahan untuk pengguna, atau null bila draf sah. */
    fun validate(
        draft: TransactionDraft,
        wallets: Map<Long, Wallet>,
        categories: Map<Long, Category>,
    ): UserMsg? {
        if (draft.amount.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        if (draft.note.length > MAX_NOTE_LENGTH) return userMsg(MsgKey.NOTE_TOO_LONG, MAX_NOTE_LENGTH)

        val wallet = wallets[draft.walletId] ?: return userMsg(MsgKey.WALLET_NOT_FOUND)
        if (wallet.isArchived) return userMsg(MsgKey.WALLET_ARCHIVED)

        return when (draft.type) {
            TxType.TRANSFER -> validateTransfer(draft, wallets)
            TxType.INCOME, TxType.EXPENSE -> validateIncomeOrExpense(draft, categories)
        }
    }

    private fun validateTransfer(draft: TransactionDraft, wallets: Map<Long, Wallet>): UserMsg? {
        val toId = draft.toWalletId ?: return userMsg(MsgKey.WALLET_TARGET_REQUIRED)
        if (toId == draft.walletId) return userMsg(MsgKey.TX_TRANSFER_SAME_WALLET)
        val target = wallets[toId] ?: return userMsg(MsgKey.WALLET_TARGET_NOT_FOUND)
        if (target.isArchived) return userMsg(MsgKey.WALLET_TARGET_ARCHIVED)
        if (draft.categoryId != null) return userMsg(MsgKey.TX_TRANSFER_HAS_CATEGORY)
        return null
    }

    private fun validateIncomeOrExpense(draft: TransactionDraft, categories: Map<Long, Category>): UserMsg? {
        if (draft.toWalletId != null) return userMsg(MsgKey.TX_TARGET_NOT_TRANSFER)
        val categoryId = draft.categoryId ?: return userMsg(MsgKey.CATEGORY_REQUIRED)
        val category = categories[categoryId] ?: return userMsg(MsgKey.CATEGORY_NOT_FOUND)
        if (category.isArchived) return userMsg(MsgKey.CATEGORY_ARCHIVED)
        val expected = if (draft.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        if (category.kind != expected) return userMsg(MsgKey.TX_CATEGORY_KIND_MISMATCH)
        return null
    }
}
