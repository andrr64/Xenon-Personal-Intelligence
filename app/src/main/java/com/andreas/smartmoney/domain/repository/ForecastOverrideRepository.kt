package com.andreas.smartmoney.domain.repository

import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

/**
 * Nonaktif per bulan khusus proyeksi Masa depan. Mengubah ini tidak mengubah hutang atau rencananya di tempat lain.
 * Implementasinya di data/repository; domain hanya tahu kontraknya.
 */
interface ForecastOverrideRepository {
    /** Pasangan (id hutang, bulan) yang dinonaktifkan di proyeksi. */
    fun observeDebtOffMonths(): Flow<Set<Pair<Long, YearMonth>>>

    /** Menonaktifkan ([off] = true) atau mengaktifkan kembali hutang pada bulan [month] di proyeksi. */
    suspend fun setDebtOff(debtId: Long, month: YearMonth, off: Boolean)

    /** Menonaktifkan ([off] = true) atau mengaktifkan kembali rencana pengeluaran pada bulan [month]. */
    suspend fun setPlanOff(planId: Long, month: YearMonth, off: Boolean)
}
