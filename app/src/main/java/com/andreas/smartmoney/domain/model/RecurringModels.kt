package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money
import java.time.YearMonth

/**
 * Transaksi berulang: pemasukan atau pengeluaran tetap yang berlaku setiap bulan dalam rentang
 * [startMonth]..[endMonth] (keduanya termasuk). Aturannya per bulan; tanggal dan jam transaksinya baru dipilih
 * saat tagihan dibayar.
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
)

data class RecurringDraft(
    val type: TxType,
    val title: String,
    val amount: Money,
    val walletId: Long,
    val categoryId: Long?,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
)

/**
 * Pengingat tagihan untuk satu bulan yang sudah tiba dan belum dibayar. Baru menjadi transaksi saat pengguna
 * menekan Bayar atau Terima dan memilih tanggal serta jamnya.
 */
data class RecurringBill(val rule: RecurringRule, val period: YearMonth)
