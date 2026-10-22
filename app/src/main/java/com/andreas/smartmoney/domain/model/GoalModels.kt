package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money
import java.time.LocalDate
import java.time.YearMonth

/** Prioritas impian. Urutannya dari yang paling penting: primer, sekunder, lalu tersier. */
enum class GoalPriority { PRIMARY, SECONDARY, TERTIARY }

/** Target waktu sebuah impian: tidak ada, satu bulan, atau satu tanggal. */
sealed interface GoalTarget {
    data object None : GoalTarget
    data class Month(val month: YearMonth) : GoalTarget
    data class Day(val date: LocalDate) : GoalTarget
}

/** Impian (barang atau tujuan yang ingin dicapai). [hasPhoto] menandai foto ada, tanpa memuat isinya. */
data class Goal(
    val id: Long,
    val title: String,
    val description: String,
    val price: Money,
    val priority: GoalPriority,
    val target: GoalTarget,
    val hasPhoto: Boolean,
)

/** Perubahan foto saat impian disimpan. [Keep] membiarkan foto lama, bukan mengosongkannya. */
sealed interface GoalPhotoChange {
    data object Keep : GoalPhotoChange
    data object Remove : GoalPhotoChange
    class Replace(val jpeg: ByteArray) : GoalPhotoChange
}

/** Isian form impian. [photo] sudah berupa JPEG yang diperkecil oleh lapisan UI. */
data class GoalDraft(
    val title: String,
    val description: String,
    val price: Money,
    val priority: GoalPriority,
    val target: GoalTarget,
    val photo: GoalPhotoChange,
)
