package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.Category

/** Aturan kategori (dokumen 02 §6.3 dan 06 §3.10). */
object CategoryRules {
    /** Kategori bawaan tidak bisa dihapus, hanya diarsipkan. */
    fun deleteError(category: Category): UserMsg? =
        if (category.systemKey != null) userMsg(MsgKey.CATEGORY_DELETE_SYSTEM) else null

    /** Transaksi yang masih memakai kategori harus dipindahkan dulu ke kategori lain. */
    fun transferRequiredError(usageCount: Int): UserMsg = userMsg(MsgKey.CATEGORY_TRANSFER_REQUIRED, usageCount)

    /** Tujuan pemindahan harus berjenis sama dengan kategori yang dihapus. */
    fun transferError(from: Category, to: Category): UserMsg? =
        if (to.kind != from.kind) userMsg(MsgKey.CATEGORY_TRANSFER_KIND) else null

    /** Kategori yang boleh jadi tujuan pemindahan: jenis sama, bukan dirinya sendiri, dan tidak diarsipkan. */
    fun transferTargets(category: Category, all: List<Category>): List<Category> =
        all.filter { it.kind == category.kind && it.id != category.id && !it.isArchived }
}
