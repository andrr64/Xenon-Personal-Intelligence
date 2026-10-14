package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.domain.model.Category

/** Aturan kategori (dokumen 02 §6.3 dan 06 §3.10). */
object CategoryRules {
    /** Kategori bawaan tidak bisa dihapus, hanya diarsipkan. */
    fun deleteError(category: Category): String? =
        if (category.systemKey != null) "Kategori bawaan tidak bisa dihapus, arsipkan saja" else null

    /** Transaksi yang masih memakai kategori harus dipindahkan dulu ke kategori lain. */
    fun transferRequiredError(usageCount: Int): String = "Pilih kategori tujuan untuk $usageCount transaksi"

    /** Tujuan pemindahan harus berjenis sama dengan kategori yang dihapus. */
    fun transferError(from: Category, to: Category): String? =
        if (to.kind != from.kind) "Kategori tujuan harus berjenis sama" else null

    /** Kategori yang boleh jadi tujuan pemindahan: jenis sama, bukan dirinya sendiri, dan tidak diarsipkan. */
    fun transferTargets(category: Category, all: List<Category>): List<Category> =
        all.filter { it.kind == category.kind && it.id != category.id && !it.isArchived }
}
