package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.Wallet
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import java.time.Instant
import java.time.ZoneId

/**
 * Aturan keadaan yang sah untuk satu transaksi (dokumen 02 §2.3).
 * Room tidak mendukung CHECK lewat anotasi, jadi aturan dijaga di sini dan diuji.
 */
object TransactionRules {
    const val MAX_NOTE_LENGTH = 200
    const val MAX_ATTACHMENTS = 10
    /** Batas per berkas. Isi berkas disimpan di dalam database, jadi tidak dibuat terlalu besar. */
    const val MAX_ATTACHMENT_BYTES = 10L * 1024 * 1024
    const val MAX_ATTACHMENT_NAME = 120

    /**
     * Jam default untuk shortcut form, dalam (jam, menit). Dipakai tombol Pagi, Siang, dan Malam.
     */
    val MORNING = 9 to 0
    val AFTERNOON = 13 to 0
    val EVENING = 19 to 0

    /**
     * Mengganti jam dan menit dari [occurredAt] dengan [hour]:[minute] di zona [zone]. Tanggalnya tidak berubah.
     * Detik dan milidetik dibuang, supaya jam yang dipilih tepat di menit itu.
     */
    fun withTimeOfDay(occurredAt: Long, zone: ZoneId, hour: Int, minute: Int): Long {
        val date = Instant.ofEpochMilli(occurredAt).atZone(zone).toLocalDate()
        return date.atTime(hour, minute).atZone(zone).toInstant().toEpochMilli()
    }

    /** Pesan untuk berkas yang kosong atau melebihi [MAX_ATTACHMENT_BYTES], atau null bila sah. */
    fun attachmentSizeIssue(sizeBytes: Long): UserMsg? = when {
        sizeBytes <= 0L -> userMsg(MsgKey.ATTACHMENT_EMPTY)
        sizeBytes > MAX_ATTACHMENT_BYTES -> userMsg(MsgKey.ATTACHMENT_TOO_LARGE, MAX_ATTACHMENT_BYTES / (1024 * 1024))
        else -> null
    }

    /** Pesan bila jumlah lampiran melebihi [MAX_ATTACHMENTS], atau null bila sah. */
    fun attachmentCountIssue(count: Int): UserMsg? =
        if (count > MAX_ATTACHMENTS) userMsg(MsgKey.ATTACHMENT_TOO_MANY, MAX_ATTACHMENTS) else null

    /**
     * Lampiran sebuah draf: setiap berkas baru harus lolos [attachmentSizeIssue], dan jumlah setelah simpan (yang
     * tersimpan dikurangi yang dihapus, ditambah yang baru) tidak boleh melebihi [MAX_ATTACHMENTS].
     */
    fun validateAttachments(draft: TransactionDraft, existingIds: List<Long>): UserMsg? {
        draft.newAttachments.forEach { file -> attachmentSizeIssue(file.bytes.size.toLong())?.let { return it } }
        val kept = existingIds.count { it !in draft.removedAttachmentIds }
        return attachmentCountIssue(kept + draft.newAttachments.size)
    }

    /** Nama berkas yang disimpan: spasi di tepi dibuang, dan dipotong bila terlalu panjang. */
    fun cleanAttachmentName(file: AttachmentFile): String =
        file.fileName.trim().ifEmpty { "lampiran" }.take(MAX_ATTACHMENT_NAME)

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
