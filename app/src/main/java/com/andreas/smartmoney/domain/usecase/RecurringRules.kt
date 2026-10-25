package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.YearMonth

/** Aturan transaksi berulang: validasi, bulan yang sudah tiba, dan rencana pemasukan. */
object RecurringRules {
    const val MAX_TITLE = 40

    /**
     * Rentang field `dayOfMonth` di cadangan versi lama. Field itu tidak dipakai lagi oleh aturan, tetapi tetap
     * divalidasi saat cadangan diimpor supaya berkas yang rusak tetap ditolak.
     */
    const val MIN_DAY = 1
    const val MAX_DAY = 31

    fun validate(draft: RecurringDraft): UserMsg? {
        if (draft.type != TxType.INCOME && draft.type != TxType.EXPENSE) return userMsg(MsgKey.RECURRING_TYPE_INVALID)
        // Transaksi pemasukan dan pengeluaran wajib berkategori. Tanpa ini kejadiannya tidak akan pernah tercatat.
        if (draft.categoryId == null) return userMsg(MsgKey.CATEGORY_REQUIRED)
        val title = draft.title.trim()
        if (title.isEmpty() || title.length > MAX_TITLE) return userMsg(MsgKey.RECURRING_TITLE_INVALID, MAX_TITLE)
        if (draft.amount.minor <= 0L) return userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        if (draft.amount > Money(Money.MAX_PER_TRANSACTION)) return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        if (draft.startMonth.isAfter(draft.endMonth)) return userMsg(MsgKey.INCOME_RANGE_INVALID)
        return null
    }

    /** Rule berjenis pemasukan dipakai seperti rencana pemasukan Future, yaitu mencakup bulan-bulan rentangnya. */
    fun incomePlans(rules: List<RecurringRule>): List<IncomePlan> =
        rules.filter { it.type == TxType.INCOME }.map {
            IncomePlan(
                id = it.id,
                label = it.title,
                amount = it.amount,
                startMonth = it.startMonth,
                endMonth = it.endMonth,
                recurring = true,
            )
        }

    /** Rule yang rentangnya mencakup [month]. Setiap bulan dalam rentang punya tepat satu tagihan. */
    fun covers(rule: RecurringRule, month: YearMonth): Boolean =
        !month.isBefore(rule.startMonth) && !month.isAfter(rule.endMonth)

    /**
     * Bulan-bulan dalam rentang rule yang sudah tiba pada [today]. Karena aturannya per bulan, bulan ini sudah tiba
     * sejak tanggal 1, sedangkan bulan setelahnya belum.
     */
    fun dueMonths(rule: RecurringRule, today: LocalDate): List<YearMonth> {
        val last = minOf(rule.endMonth, YearMonth.from(today))
        if (last.isBefore(rule.startMonth)) return emptyList()
        return generateSequence(rule.startMonth) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(last) }
            .toList()
    }

    /** Tagihan yang belum dibayar: bulan yang sudah tiba, tanpa bulan yang sudah menjadi transaksi ([paid]). */
    fun pending(rule: RecurringRule, today: LocalDate, paid: Set<YearMonth>): List<YearMonth> =
        dueMonths(rule, today).filter { it !in paid }
}
