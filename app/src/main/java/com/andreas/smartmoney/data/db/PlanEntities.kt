package com.andreas.smartmoney.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

/** Rencana pemasukan (dokumen 09 §2.3). Bulan disimpan sebagai yyyyMM, misalnya 202610. */
@Entity(tableName = "income_plans")
data class IncomePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
)

/** Rencana pengeluaran (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlanEntity]. */
@Entity(tableName = "expense_plans")
data class ExpensePlanEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val label: String,
    val amount: Long,
    val startMonth: Int,
    val endMonth: Int,
    val createdAt: Long,
)

/** Jenis rencana untuk [PlanOffMonthEntity.kind]. */
object PlanKind {
    const val INCOME = "INCOME"
    const val EXPENSE = "EXPENSE"
}

/**
 * Bulan nonaktif sebuah rencana pemasukan atau pengeluaran (dokumen 09 §2.3a). Tanpa baris, bulan itu berlaku.
 * Tidak ada kunci asing karena induknya dua tabel berbeda; penghapusan rencana membersihkannya di repositori.
 */
@Entity(tableName = "plan_off_months", primaryKeys = ["kind", "planId", "month"])
data class PlanOffMonthEntity(
    val kind: String,
    val planId: Long,
    /** Bulan disimpan sebagai yyyyMM, sama seperti kolom bulan lainnya. */
    val month: Int,
)
