package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.IncomePlan
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.RecurringOccurrence
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import java.time.LocalDate
import java.time.YearMonth

/** Aturan transaksi berulang: validasi, tanggal efektif, dan kejadian yang sudah jatuh tempo. */
object RecurringRules {
    const val MAX_TITLE = 40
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
        if (draft.dayOfMonth !in MIN_DAY..MAX_DAY) return userMsg(MsgKey.RECURRING_DAY_INVALID)
        return null
    }

    /** Tanggal [day] pada [month]. Bila bulan itu lebih pendek, dipakai tanggal terakhir bulan itu. */
    fun effectiveDate(month: YearMonth, day: Int): LocalDate =
        month.atDay(minOf(day, month.lengthOfMonth()))

    /** Rule berjenis pemasukan dipakai seperti rencana pemasukan Future, yaitu mencakup bulan-bulan rentangnya. */
    fun incomePlans(rules: List<RecurringRule>): List<IncomePlan> =
        rules.filter { it.type == TxType.INCOME }.map {
            IncomePlan(id = it.id, label = it.title, amount = it.amount, startMonth = it.startMonth, endMonth = it.endMonth)
        }

    /** Rule yang rentangnya mencakup [month]. Setiap bulan dalam rentang punya tepat satu kejadian. */
    fun covers(rule: RecurringRule, month: YearMonth): Boolean =
        !month.isBefore(rule.startMonth) && !month.isAfter(rule.endMonth)

    /**
     * Kejadian rentang rule yang tanggalnya sudah tiba pada [today]. Bulan setelah bulan ini tidak dihitung,
     * dan bulan ini hanya dihitung bila tanggalnya sudah lewat atau hari ini.
     */
    fun dueOccurrences(rule: RecurringRule, today: LocalDate): List<RecurringOccurrence> {
        val last = minOf(rule.endMonth, YearMonth.from(today))
        if (last.isBefore(rule.startMonth)) return emptyList()
        return generateSequence(rule.startMonth) { it.plusMonths(1) }
            .takeWhile { !it.isAfter(last) }
            .map { RecurringOccurrence(it, effectiveDate(it, rule.dayOfMonth)) }
            .filter { !it.date.isAfter(today) }
            .toList()
    }

    /**
     * Pengingat yang belum dibayar: kejadian yang sudah jatuh tempo pada [today], tanpa periode yang sudah dibayar
     * ([paid] berisi periode yang sudah menjadi transaksi).
     */
    fun pending(rule: RecurringRule, today: LocalDate, paid: Set<YearMonth>): List<RecurringOccurrence> =
        dueOccurrences(rule, today).filter { it.period !in paid }
}
