package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money
import java.time.LocalDate
import java.time.YearMonth

/**
 * Transaksi berulang: pemasukan atau pengeluaran tetap yang dicatat otomatis setiap bulan dalam rentang
 * [startMonth]..[endMonth] (keduanya termasuk) pada [dayOfMonth]. Bila tanggal itu tidak ada di bulan tersebut,
 * dipakai tanggal terakhir bulan itu (31 Februari menjadi 28 atau 29 Februari).
 */
data class RecurringRule(
    val id: Long,
    val type: TxType,
    val title: String,
    val amount: Money,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val dayOfMonth: Int,
)

data class RecurringDraft(
    val type: TxType,
    val title: String,
    val amount: Money,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val dayOfMonth: Int,
)

/** Satu kejadian transaksi berulang: bulan periodenya dan tanggal jatuh temponya. */
data class RecurringOccurrence(val period: YearMonth, val date: LocalDate)

/**
 * Pengingat yang sudah jatuh tempo tetapi belum dibayar. Baru menjadi transaksi saat pengguna menekan Bayar.
 */
data class RecurringBill(val rule: RecurringRule, val period: YearMonth, val date: LocalDate)
