package com.andreas.smartmoney.domain.repository

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.ForecastItemKind
import com.andreas.smartmoney.domain.model.ForecastOverrides
import kotlinx.coroutines.flow.Flow
import java.time.YearMonth

/**
 * Pengaturan per bulan khusus proyeksi Masa depan: nonaktif dan pengurangan nominal. Mengubah ini tidak mengubah hutang
 * atau rencananya di tempat lain. Implementasinya di data/repository; domain hanya tahu kontraknya.
 */
interface ForecastOverrideRepository {
    /** Nonaktif dan pengurangan per bulan. Berubah setiap kali salah satunya diubah. */
    fun observeOverrides(): Flow<ForecastOverrides>

    /** Menonaktifkan ([off] = true) atau mengaktifkan kembali hutang pada bulan [month] di proyeksi. */
    suspend fun setDebtOff(debtId: Long, month: YearMonth, off: Boolean)

    /** Menonaktifkan ([off] = true) atau mengaktifkan kembali rencana pengeluaran pada bulan [month]. */
    suspend fun setPlanOff(planId: Long, month: YearMonth, off: Boolean)

    /**
     * Mengurangi nominal item [kind] berid [itemId] pada bulan [month] sebesar [amount]. Nol atau kurang berarti
     * pengurangan dihapus dan nominalnya kembali semula. Hanya untuk hutang, rencana pengeluaran, dan rencana pemasukan.
     */
    suspend fun setReduction(kind: ForecastItemKind, itemId: Long, month: YearMonth, amount: Money)
}
