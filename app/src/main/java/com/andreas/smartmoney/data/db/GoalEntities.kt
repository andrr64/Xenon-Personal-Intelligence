package com.andreas.smartmoney.data.db

import androidx.room.Entity
import androidx.room.PrimaryKey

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
data class GoalPhotoEntity(
    @PrimaryKey val goalId: Long,
    val mimeType: String,
    val sizeBytes: Long,
    val data: ByteArray,
)
