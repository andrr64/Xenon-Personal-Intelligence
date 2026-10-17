package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMsg
import java.time.LocalDate
import java.time.YearMonth

/** Rencana pemasukan per bulan. Berlaku dari [startMonth] sampai [endMonth] (keduanya termasuk). */
data class IncomePlan(
    val id: Long,
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
)

data class IncomePlanDraft(
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
)

/** Satu pengeluaran untuk statistik. Pelunasan hutang sudah dikeluarkan sebelum sampai ke sini. */
data class ExpenseSample(
    val month: YearMonth,
    val amount: Money,
    val categoryId: Long?,
    val categoryName: String?,
)

/**
 * Semua masukan proyeksi. Diisi dari repository, dihitung oleh FutureForecaster (dokumen 09 §2).
 * [expenses] memuat bulan ini juga; pengeluaran bulan ini dipakai untuk menghitung sisanya.
 */
data class ForecastInput(
    val today: LocalDate,
    val startBalance: Money,
    val incomePlans: List<IncomePlan>,
    val expenses: List<ExpenseSample>,
    val firstTransactionMonth: YearMonth?,
    val unpaidDebts: List<Debt>,
    /** Pemasukan yang sudah tercatat bulan ini. Sudah ada di saldo sekarang, jadi dikurangkan dari rencana bulan ini. */
    val incomeReceivedThisMonth: Money = Money.ZERO,
    /** Aturan transaksi berulang berjenis pengeluaran. Dimodelkan sebagai arus keluar tetap per bulan. */
    val recurringExpenses: List<RecurringRule> = emptyList(),
)

enum class FutureStatus {
    /** Rencana gaji mencakup bulan ini sampai bulan B. Proyeksi tersedia. */
    READY,

    /** Ada bulan antara bulan ini dan bulan B yang belum ada rencana gajinya. */
    NEEDS_PLAN,

    /** Bulan B sudah lewat. Pengguna harus memperbarui rencana gaji. */
    EXPIRED,
}

enum class AdviceSeverity { INFO, WARNING, CRITICAL }

/** Saran atau peringatan. [msg] berisi kunci dan argumen, teksnya ada di strings.xml. */
data class Advice(val severity: AdviceSeverity, val msg: UserMsg)

/**
 * Proyeksi satu bulan. Skenario normal memakai garis dasar; skenario pengeluaran tinggi memakai persentil ke-90.
 * Untuk bulan ini (bulan pertama), pemasukan dan pengeluaran dasar berisi sisanya saja.
 */
data class MonthForecast(
    val month: YearMonth,
    val income: Money,
    val baseline: Money,
    val baselineHigh: Money,
    val debt: Money,
    val balance: Money,
    val balanceHigh: Money,
    /**
     * Hutang yang dibayar di bulan ini. Bulan pertama (bulan ini) juga memuat tunggakan yang sudah lewat jatuh tempo.
     */
    val debts: List<Debt> = emptyList(),
    /** Pengeluaran transaksi berulang pada bulan ini. Untuk bulan ini hanya kejadian yang belum tercatat. */
    val fixedOut: Money = Money.ZERO,
    /** Rincian [fixedOut], satu baris per kejadian yang dihitung, diurutkan menurut tanggal. */
    val fixedItems: List<FixedOutItem> = emptyList(),
) {
    val net: Money get() = income - baseline - debt - fixedOut
}

/** Satu kejadian transaksi berulang yang dihitung sebagai pengeluaran rutin pada bulan proyeksi. */
data class FixedOutItem(val title: String, val amount: Money, val date: LocalDate)

data class FutureResult(
    val status: FutureStatus,
    val currentMonth: YearMonth,
    val startBalance: Money,
    /** Bulan pertama tanpa rencana gaji (hanya bila NEEDS_PLAN). */
    val firstUncovered: YearMonth?,
    /** Bulan B, yaitu bulan akhir rencana gaji terjauh (null bila belum ada rencana). */
    val horizonEnd: YearMonth?,
    val months: List<MonthForecast>,
    /** Jumlah bulan riwayat yang dipakai untuk statistik. */
    val historyMonths: Int,
    val advice: List<Advice>,
    /** Pengeluaran bulan lalu tanpa transaksi berulang dan hutang. Dipakai sebagai perkiraan pengeluaran bulan ini. */
    val lastMonthSpend: Money = Money.ZERO,
) {
    val lowestBalance: MonthForecast? get() = months.minByOrNull { it.balance }
    val endBalance: MonthForecast? get() = months.lastOrNull()
}
