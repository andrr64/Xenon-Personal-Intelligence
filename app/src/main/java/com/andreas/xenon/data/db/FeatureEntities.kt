package com.andreas.xenon.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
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
@Entity(
    tableName = "recurring_postings",
    foreignKeys = [
        ForeignKey(
            entity = RecurringRuleEntity::class,
            parentColumns = ["id"],
            childColumns = ["ruleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["ruleId", "period"], unique = true)],
)
data class RecurringPostingEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val ruleId: Long,
    val period: Int,
    val transactionId: Long?,
    val postedAt: Long,
)

/**
 * Impian. Target waktu disimpan di dua kolom opsional: [targetMonth] (format YYYYMM, lihat `toKey`) untuk target bulan,
 * atau [targetEpochDay] untuk target tanggal. Keduanya null bila impian tidak punya target.
 */
@Entity(tableName = "goals")
data class GoalEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val description: String,
    val amount: Long,
    val priority: String,
    val targetMonth: Int?,
    val targetEpochDay: Long?,
    val createdAt: Long,
)

/**
 * Foto impian dalam JPEG yang sudah diperkecil. Satu impian paling banyak satu foto. Menghapus impian ikut
 * menghapus fotonya.
 */
@Entity(
    tableName = "goal_photos",
    foreignKeys = [
        ForeignKey(
            entity = GoalEntity::class,
            parentColumns = ["id"],
            childColumns = ["goalId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class GoalPhotoEntity(
    @PrimaryKey val goalId: Long,
    val mimeType: String,
    val sizeBytes: Long,
    val data: ByteArray,
)

/**
 * Batas pengeluaran untuk satu kategori. [period] berisi nama `SpendLimitPeriod`. Satu kategori hanya boleh punya satu
 * batas, dijaga oleh indeks unik. Menghapus kategori ikut menghapus batasnya.
 */
@Entity(
    tableName = "spend_limits",
    foreignKeys = [
        ForeignKey(
            entity = CategoryEntity::class,
            parentColumns = ["id"],
            childColumns = ["categoryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index(value = ["categoryId"], unique = true)],
)
data class SpendLimitEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val categoryId: Long,
    val amount: Long,
    val period: String,
    val createdAt: Long,
    val anchorDay: Int? = null,
    val anchorEpochDay: Long? = null,
)
