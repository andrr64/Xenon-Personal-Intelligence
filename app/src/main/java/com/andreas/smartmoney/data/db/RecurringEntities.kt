package com.andreas.smartmoney.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Aturan transaksi berulang (dokumen 09 §4). Periode disimpan sebagai tahun*100+bulan, seperti rencana pemasukan. */
@Entity(tableName = "recurring_rules")
data class RecurringRuleEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val title: String,
    val amount: Long,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: Int,
    val endMonth: Int,
    val dayOfMonth: Int,
    val createdAt: Long,
)

/**
 * Satu kejadian yang sudah dicatat. Unik per (aturan, periode) agar tidak tercatat dua kali. Transaksi yang dibuat
 * tidak dikaitkan dengan kunci asing supaya menghapus transaksi tidak mengubah catatan kejadian.
 */
data class RecurringPostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val period: Int,
    val transactionId: Long?,
    val postedAt: Long,
)
