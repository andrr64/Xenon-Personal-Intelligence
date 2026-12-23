package com.andreas.xenon.domain.model

import com.andreas.xenon.core.money.Money
import java.time.LocalDate

/** Urgensi hutang. Urutan deklarasi = prioritas pelunasan (PRIMER paling dulu). */
enum class DebtUrgency { PRIMER, TERSIER, SEKUNDER }

enum class InstallmentCategory { BNPL, KREDIT, PINJOL, KARTU_KREDIT, LAINNYA }

/**
 * Satu hutang sekali bayar ([planId] null), atau satu cicilan dari [DebtPlan] ([planId] terisi).
 * Cicilan adalah kumpulan hutang sekali (dokumen 09 §1.1).
 */
data class Debt(
    val id: Long,
    val planId: Long?,
    val installmentNo: Int?,
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: DebtUrgency,
    val amount: Money,
    val dueDate: LocalDate,
    val paidAt: Long?,
    /** Jumlah yang sudah dibayar lewat pembayaran sebagian. Hutang yang dicatat lunas saat input tidak punya ini. */
    val paidAmount: Money = Money.ZERO,
) {
    /** Lunas bila [paidAt] terisi: lewat pembayaran (penuh atau bertahap), atau dicatat saat input. */
    val isPaid: Boolean get() = paidAt != null
    val isInstallment: Boolean get() = planId != null

    /** Bagian hutang yang sudah terbayar: seluruhnya bila lunas, atau [paidAmount] bila belum. */
    val settled: Money get() = if (isPaid) amount else paidAmount

    /** Sisa yang belum terbayar. Nol bila lunas. */
    val remaining: Money get() = amount - settled
}

/**
 * Satu bagian pembayaran untuk satu hutang: hutang mana, dari dompet mana, dan berapa. Satu daftar berisi satu
 * aksi bayar ([com.andreas.xenon.domain.repository.DebtRepository.payAll]).
 */
data class DebtPayment(val debtId: Long, val walletId: Long, val amount: Money)

/** Satu bagian pembayaran yang sudah tercatat, untuk riwayat di detail hutang. */
data class DebtPaymentRecord(
    val id: Long,
    val batchId: Long,
    val debtId: Long,
    val amount: Money,
    val paidAt: Long,
)

/** Induk cicilan: data kredit yang tidak dimiliki satu cicilan. Jadwal dihitung di DebtRules. */
data class DebtPlan(
    val id: Long,
    val title: String,
    val description: String,
    val creditor: String,
    val category: InstallmentCategory,
    val urgency: DebtUrgency,
    val principal: Money,
    val interestBps: Int,
    val tenor: Int,
    val firstDueDate: LocalDate,
)

data class ClassicDebtDraft(
    val title: String,
    val description: String,
    val creditor: String,
    val urgency: DebtUrgency,
    val amount: Money,
    val dueDate: LocalDate,
    /** Dicatat lunas saat input, tanpa transaksi dan tanpa mengubah saldo dompet. */
    val alreadyPaid: Boolean = false,
)

/**
 * Isian ubah hutang. Judul, deskripsi, dan kreditur bisa diubah untuk semua hutang. [category] hanya dipakai untuk
 * induk cicilan (dokumen 09 §1.5), dan null untuk hutang sekali bayar.
 */
data class DebtEditDraft(
    val title: String,
    val description: String,
    val creditor: String,
    val category: InstallmentCategory? = null,
    val dueDate: LocalDate? = null,
)

data class InstallmentPlanDraft(
    val title: String,
    val description: String,
    val creditor: String,
    val category: InstallmentCategory,
    val urgency: DebtUrgency,
    /** Pokok: jumlah awal sebelum bunga. */
    val principal: Money,
    /** Persentase bunga flat per bulan dari pokok awal, dalam basis poin (2,5% per bulan = 250). */
    val interestBps: Int,
    val tenor: Int,
    val firstDueDate: LocalDate,
    /** Jumlah cicilan pertama yang sudah lunas saat input (0 sampai [tenor]). */
    val paidCount: Int = 0,
)

/** Satu entri jatuh tempo pada cicilan dengan jadwal dan nominal per bulan yang ditentukan langsung. */
data class CustomInstallmentEntry(
    val amount: Money,
    val dueDate: LocalDate,
    val alreadyPaid: Boolean = false,
)

/** Induk cicilan dengan jadwal nominal variabel per bulan (mis. PayLater atau Pinjol dari spreadsheet). */
data class CustomSchedulePlanDraft(
    val title: String,
    val description: String,
    val creditor: String,
    val category: InstallmentCategory,
    val urgency: DebtUrgency,
    val entries: List<CustomInstallmentEntry>,
)

/** Satu cicilan hasil jadwal. [no] dimulai dari 1. */
data class Installment(val no: Int, val amount: Money, val dueDate: LocalDate)

/** Hasil hitungan cicilan (dokumen 09 §1.2). */
data class InstallmentSchedule(
    val totalInterest: Money,
    val totalPayable: Money,
    val installments: List<Installment>,
)
