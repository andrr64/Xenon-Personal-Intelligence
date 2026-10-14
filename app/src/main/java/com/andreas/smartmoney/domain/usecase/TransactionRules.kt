package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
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
    ): String? {
        if (draft.amount.minor <= 0L) return "Jumlah harus lebih dari 0"
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return "Jumlah terlalu besar"
        if (draft.note.length > MAX_NOTE_LENGTH) return "Catatan maksimal $MAX_NOTE_LENGTH karakter"

        val wallet = wallets[draft.walletId] ?: return "Wallet tidak ditemukan"
        if (wallet.isArchived) return "Wallet sudah diarsipkan"

        return when (draft.type) {
            TxType.TRANSFER -> validateTransfer(draft, wallets)
            TxType.INCOME, TxType.EXPENSE -> validateIncomeOrExpense(draft, categories)
        }
    }

    private fun validateTransfer(draft: TransactionDraft, wallets: Map<Long, Wallet>): String? {
        val toId = draft.toWalletId ?: return "Pilih wallet tujuan"
        if (toId == draft.walletId) return "Wallet tujuan harus berbeda"
        val target = wallets[toId] ?: return "Wallet tujuan tidak ditemukan"
        if (target.isArchived) return "Wallet tujuan sudah diarsipkan"
        if (draft.categoryId != null) return "Transfer tidak memakai kategori"
        return null
    }

    private fun validateIncomeOrExpense(draft: TransactionDraft, categories: Map<Long, Category>): String? {
        if (draft.toWalletId != null) return "Hanya transfer yang punya wallet tujuan"
        val categoryId = draft.categoryId ?: return "Pilih kategori"
        val category = categories[categoryId] ?: return "Kategori tidak ditemukan"
        if (category.isArchived) return "Kategori sudah diarsipkan, pilih kategori lain"
        val expected = if (draft.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE
        if (category.kind != expected) return "Kategori tidak sesuai jenis transaksi"
        return null
    }
}
