package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.MonthItemKey
import java.time.YearMonth
import kotlin.math.max

/**
 * Pengurangan nominal satu item pada satu bulan proyeksi Masa depan. Hanya memengaruhi bulan itu; nominal item di bulan
 * lain dan di tempat lain tetap utuh. Pengurangan nol berarti tidak ada pengurangan (nominal semula).
 */
object MonthReductionRules {
    /** Nominal setelah dikurangi [reduction]. Tidak pernah negatif. Tanpa pengurangan, nominal semula. */
    fun effective(amount: Money, reduction: Money?): Money =
        if (reduction == null) amount else Money(max(0L, amount.minor - reduction.minor))

    /** Kunci untuk item [kind] dengan id [itemId] pada [month]. */
    fun key(kind: ForecastItemKind, itemId: Long, month: YearMonth): MonthItemKey = MonthItemKey(kind, itemId, month)

    /** Pengurangan yang disimpan hanya bila positif. Nol atau kurang berarti dihapus. */
    fun isStored(reduction: Money): Boolean = reduction.minor > 0L
}
