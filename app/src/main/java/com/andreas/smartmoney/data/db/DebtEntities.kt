package com.andreas.smartmoney.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Induk cicilan (dokumen 09 §1.1). Setiap cicilan adalah baris [DebtEntity]. */
@Entity(tableName = "debt_plans")
data class DebtPlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val creditor: String,
    val category: String,
    val urgency: String,
    val principal: Long,
    val interestBps: Int,
    val tenor: Int,
    val firstDueEpochDay: Long,
    val createdAt: Long,
)

/**
 * Hutang sekali bayar ([planId] null) atau satu cicilan ([planId] terisi). Jatuh tempo disimpan sebagai
 * epochDay agar tidak bergantung zona waktu. Lunas ditandai [paidAt]; jumlah yang sudah dibayar sebagian ada di
 * [DebtPaymentEntity]. [paymentTransactionId] adalah kolom lama (v5) dan tidak lagi diisi; baris baru selalu null.
 */
data class DebtEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val planId: Long?,
    val installmentNo: Int?,
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: String,
    val amount: Long,
    val dueEpochDay: Long,
    val paidAt: Long?,
    val paymentTransactionId: Long?,
    val createdAt: Long,
)

/**
 * Satu aksi bayar: parsial ke satu hutang, atau merata ke beberapa hutang. Membatalkan aksi ini membatalkan semua
 * anaknya ([DebtPaymentEntity]) beserta transaksinya.
 */
@Entity(tableName = "debt_payment_batches")
data class DebtPaymentBatchEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val createdAt: Long,
)

/**
 * Bagian pembayaran untuk satu hutang: satu transaksi pengeluaran dan jumlahnya. Jumlah yang sudah dibayar sebuah
 * hutang adalah total [amount] barisnya. Hutang lunas ketika totalnya sama dengan jumlah hutang.
 */
data class DebtPaymentEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val batchId: Long,
    val debtId: Long,
    val transactionId: Long,
    val amount: Long,
    val paidAt: Long,
)
