package com.andreas.xenon.domain.model

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.UserMsg
import java.time.LocalDate
import java.time.YearMonth

/**
 * Rencana pemasukan per bulan. Berlaku dari [startMonth] sampai [endMonth] (keduanya termasuk).
 * [inactiveMonths] adalah bulan di dalam rentang yang tidak berlaku (dokumen 09 §2.3a).
 */
data class IncomePlan(
    val id: Long,
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveMonths: Set<YearMonth> = emptySet(),
    /** Berasal dari aturan berulang (RecurringRules.incomePlans), bukan rencana. Tidak punya pengurangan per bulan. */
    val recurring: Boolean = false,
)

/** Jenis item proyeksi yang bisa dikurangi nominalnya pada satu bulan. */
enum class ForecastItemKind { DEBT, EXPENSE_PLAN, INCOME_PLAN }

/** Kunci satu item di satu bulan proyeksi. [itemId] adalah id hutang atau rencana sesuai [kind]. */
data class MonthItemKey(val kind: ForecastItemKind, val itemId: Long, val month: YearMonth)

/** Pengaturan proyeksi per bulan yang dibaca dari repository: nonaktif dan pengurangan nominal. */
data class ForecastOverrides(
    val offDebtMonths: Set<Pair<Long, YearMonth>> = emptySet(),
    val reductions: Map<MonthItemKey, Money> = emptyMap(),
) {
    companion object {
        val NONE = ForecastOverrides()
    }
}

data class IncomePlanDraft(
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveMonths: Set<YearMonth> = emptySet(),
)

/** Rencana pengeluaran per bulan (dokumen 09 §2.3b). Bentuknya sama dengan [IncomePlan]. */
data class ExpensePlan(
    val id: Long,
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveMonths: Set<YearMonth> = emptySet(),
)

data class ExpensePlanDraft(
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveMonths: Set<YearMonth> = emptySet(),
)

/** Semua masukan proyeksi. Diisi dari repository, dihitung oleh FutureForecaster (dokumen 09 §2). */
data class ForecastInput(
    val today: LocalDate,
    val startBalance: Money,
    val incomePlans: List<IncomePlan>,
    val unpaidDebts: List<Debt>,
    /** Pemasukan yang sudah tercatat bulan ini. Sudah ada di saldo sekarang, jadi dikurangkan dari rencana bulan ini. */
    val incomeReceivedThisMonth: Money = Money.ZERO,
    /** Aturan transaksi berulang berjenis pengeluaran. Dimodelkan sebagai arus keluar tetap per bulan. */
    val recurringExpenses: List<RecurringRule> = emptyList(),
    /** Rencana pengeluaran. Dijumlahkan di setiap bulan aktifnya (dokumen 09 §2.3b). */
    val expensePlans: List<ExpensePlan> = emptyList(),
    /** Pasangan (hutang, bulan) yang dinonaktifkan di proyeksi Masa depan saja. Hutang di tempat lain tetap aktif. */
    val offDebtMonths: Set<Pair<Long, YearMonth>> = emptySet(),
    /**
     * Pengurangan nominal per item per bulan, hanya untuk proyeksi bulan itu. Nominal item di tempat lain tetap utuh.
     * Pengurangan lebih besar dari nominal membuat item bernilai nol di bulan itu, tidak negatif.
     */
    val reductions: Map<MonthItemKey, Money> = emptyMap(),
    /**
     * Tagihan berulang yang sudah jatuh tempo bulan ini tetapi belum dibayar. Belum ada di saldo sekarang, jadi
     * dihitung sebagai pengeluaran bulan ini. Hanya yang berjenis pengeluaran dan berperiode bulan ini yang dipakai.
     */
    val unpaidRecurring: List<RecurringBill> = emptyList(),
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
 * Proyeksi satu bulan: pemasukan, rencana pengeluaran, pengeluaran rutin, dan hutang. Tidak ada prediksi pengeluaran
 * dari riwayat. Untuk bulan ini (bulan pertama), pemasukan berisi sisanya saja.
 */
data class MonthForecast(
    val month: YearMonth,
    val income: Money,
    val debt: Money,
    val balance: Money,
    /**
     * Hutang yang dibayar di bulan ini. Bulan pertama (bulan ini) juga memuat tunggakan yang sudah lewat jatuh tempo.
     */
    val debts: List<Debt> = emptyList(),
    /** Pengeluaran transaksi berulang pada bulan ini. Untuk bulan ini hanya kejadian yang belum tercatat. */
    val fixedOut: Money = Money.ZERO,
    /** Rincian [fixedOut], satu baris per kejadian yang dihitung, diurutkan menurut tanggal. */
    val fixedItems: List<FixedOutItem> = emptyList(),
    /** Rencana pengeluaran yang aktif pada bulan ini. Bulan ini memakai jumlah penuh, karena rencana tidak tercatat otomatis. */
    val planned: Money = Money.ZERO,
    /** Rincian [planned], satu baris per rencana yang aktif pada bulan ini. */
    val plannedItems: List<ExpensePlan> = emptyList(),
    /** Hutang yang jatuh tempo bulan ini tetapi dinonaktifkan di proyeksi bulan ini. Tidak ikut dihitung. */
    val offDebts: List<Debt> = emptyList(),
    /** Rencana pengeluaran yang tercakup bulan ini tetapi dinonaktifkan di bulan ini. Tidak ikut dihitung. */
    val offPlannedItems: List<ExpensePlan> = emptyList(),
    /** Rencana pemasukan yang aktif pada bulan ini, termasuk yang berulang. Nominalnya sebelum pengurangan. */
    val incomePlans: List<IncomePlan> = emptyList(),
    /** Pengurangan yang berlaku pada bulan ini, per item. Item yang tidak ada di sini utuh nominalnya. */
    val reductions: Map<MonthItemKey, Money> = emptyMap(),
) {
    /** Pengeluaran tanpa hutang: rencana pengeluaran dan transaksi berulang. */
    val spending: Money get() = planned + fixedOut
    val net: Money get() = income - spending - debt
}

/** Satu kejadian transaksi berulang yang dihitung sebagai pengeluaran rutin pada bulan proyeksi. */
/** Pengeluaran rutin bulanan. Tidak punya tanggal: aturannya per bulan, dan tanggal transaksinya dipilih saat dibayar. */
data class FixedOutItem(val title: String, val amount: Money)

data class FutureResult(
    val status: FutureStatus,
    val currentMonth: YearMonth,
    val startBalance: Money,
    /** Bulan pertama tanpa rencana gaji (hanya bila NEEDS_PLAN). */
    val firstUncovered: YearMonth?,
    /** Bulan B, yaitu bulan akhir rencana gaji terjauh (null bila belum ada rencana). */
    val horizonEnd: YearMonth?,
    val months: List<MonthForecast>,
    val advice: List<Advice>,
) {
    val lowestBalance: MonthForecast? get() = months.minByOrNull { it.balance }
    val endBalance: MonthForecast? get() = months.lastOrNull()
}
