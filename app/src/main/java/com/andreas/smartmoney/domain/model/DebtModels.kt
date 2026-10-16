package com.andreas.smartmoney.domain.model

import com.andreas.smartmoney.core.money.Money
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
    val paymentTransactionId: Long?,
) {
    val isPaid: Boolean get() = paymentTransactionId != null
    val isInstallment: Boolean get() = planId != null
}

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
)

data class InstallmentPlanDraft(
    val title: String,
    val description: String,
    val creditor: String,
    val category: InstallmentCategory,
    val urgency: DebtUrgency,
    /** Pokok: jumlah awal sebelum bunga. */
    val principal: Money,
    /** Persentase bunga dari pokok awal, dalam basis poin (2,5% = 250). */
    val interestBps: Int,
    val tenor: Int,
    val firstDueDate: LocalDate,
)

/** Satu cicilan hasil jadwal. [no] dimulai dari 1. */
data class Installment(val no: Int, val amount: Money, val dueDate: LocalDate)

/** Hasil hitungan cicilan (dokumen 09 §1.2). */
data class InstallmentSchedule(
    val totalInterest: Money,
    val totalPayable: Money,
    val installments: List<Installment>,
)
