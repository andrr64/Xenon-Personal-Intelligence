package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMsg
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtEditDraft
import com.andreas.smartmoney.domain.model.Installment
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import com.andreas.smartmoney.domain.model.InstallmentSchedule
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth

/** Aturan hutang: validasi, jadwal cicilan, dan urutan pelunasan (dokumen 09 §1). */
object DebtRules {
    const val MAX_TITLE = 60
    const val MAX_DESCRIPTION = 200
    const val MAX_CREDITOR = 40
    const val MAX_TENOR = 120
    const val MAX_BPS = 10_000

    /** Mengembalikan pesan galat untuk pengguna, atau null bila sah. */
    fun validateClassic(draft: ClassicDebtDraft): UserMsg? =
        commonIssue(draft.title, draft.description, draft.creditor)
            ?: amountIssue(draft.amount)

    fun validateInstallment(draft: InstallmentPlanDraft): UserMsg? {
        commonIssue(draft.title, draft.description, draft.creditor)?.let { return it }
        amountIssue(draft.principal)?.let { return it }
        if (draft.interestBps !in 0..MAX_BPS) return userMsg(MsgKey.DEBT_INTEREST_INVALID)
        if (draft.tenor !in 1..MAX_TENOR) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        // Setiap cicilan minimal Rp 1, jadi pokok tidak boleh lebih kecil dari jangka waktu.
        if (draft.principal.minor < draft.tenor) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        if (draft.paidCount !in 0..draft.tenor) return userMsg(MsgKey.DEBT_PAID_COUNT_INVALID)
        return null
    }

    private fun commonIssue(title: String, description: String, creditor: String): UserMsg? {
        val t = title.trim()
        if (t.isEmpty() || t.length > MAX_TITLE) return userMsg(MsgKey.DEBT_TITLE_INVALID, MAX_TITLE)
        if (description.trim().length > MAX_DESCRIPTION) {
            return userMsg(MsgKey.DEBT_DESCRIPTION_TOO_LONG, MAX_DESCRIPTION)
        }
        val c = creditor.trim()
        if (c.isEmpty() || c.length > MAX_CREDITOR) return userMsg(MsgKey.DEBT_CREDITOR_INVALID, MAX_CREDITOR)
        return null
    }

    private fun amountIssue(amount: Money): UserMsg? = when {
        amount.minor <= 0L -> userMsg(MsgKey.AMOUNT_NOT_POSITIVE)
        amount > Money(Money.MAX_PER_TRANSACTION) -> userMsg(MsgKey.AMOUNT_TOO_LARGE)
        else -> null
    }

    /**
     * Bunga flat per bulan dari pokok awal: pokok × persen per bulan × jangka waktu, dibulatkan ke rupiah
     * terdekat (setengah ke atas).
     */
    fun totalInterest(principal: Money, monthlyBps: Int, tenor: Int): Money {
        val raw = Math.multiplyExact(Math.multiplyExact(principal.minor, monthlyBps.toLong()), tenor.toLong())
        return Money((raw + HALF_BPS) / BPS_UNIT)
    }

    /**
     * Persen bunga per bulan dari cicilan per bulan (mode otomatis). Kebalikan dari [schedule]: total bayar
     * = cicilan × jangka waktu, bunga = total bayar − pokok, lalu dibagi pokok × jangka waktu. Null bila di
     * luar batas, atau bila cicilan lebih kecil dari pokok ÷ jangka waktu (bunga negatif).
     */
    fun monthlyBpsFromInstallment(principal: Money, tenor: Int, installment: Money): Int? {
        if (tenor !in 1..MAX_TENOR) return null
        if (principal.minor !in 1L..Money.MAX_PER_TRANSACTION) return null
        if (installment.minor !in 1L..Money.MAX_PER_TRANSACTION) return null
        val interest = installment.minor * tenor - principal.minor
        if (interest < 0L) return null
        val denominator = principal.minor * tenor
        // Dibulatkan setengah ke atas. Nilai terbesar sekitar 2,4 × 10^18, masih muat di Long.
        val bps = (interest * BPS_UNIT * 2 + denominator) / (denominator * 2)
        return bps.takeIf { it <= MAX_BPS }?.toInt()
    }

    /**
     * Jadwal cicilan. Cicilan ke-1 sampai ke-(tenor-1) sama besar; cicilan terakhir menyerap selisih
     * pembulatan. Jatuh tempo bergeser per bulan, dan hari yang tidak ada dipotong ke akhir bulan.
     */
    fun schedule(principal: Money, interestBps: Int, tenor: Int, firstDueDate: LocalDate): InstallmentSchedule {
        require(tenor >= 1) { "tenor harus minimal 1" }
        val interest = totalInterest(principal, interestBps, tenor)
        val payable = principal + interest
        val base = payable.minor / tenor
        val last = payable.minor - base * (tenor - 1)
        val installments = (1..tenor).map { no ->
            Installment(
                no = no,
                amount = Money(if (no == tenor) last else base),
                dueDate = firstDueDate.plusMonths((no - 1).toLong()),
            )
        }
        return InstallmentSchedule(totalInterest = interest, totalPayable = payable, installments = installments)
    }

    /**
     * Persentase dari teks (koma atau titik) menjadi basis poin, misalnya "2,5" menjadi 250.
     * Hanya sampai dua angka di belakang koma. Null bila tidak valid atau di luar 0–100.
     */
    fun parseInterestBps(text: String): Int? {
        val value = text.trim().replace(',', '.').toBigDecimalOrNull() ?: return null
        if (value.signum() < 0 || value > BigDecimal("100")) return null
        val bps = value.movePointRight(2)
        if (bps.stripTrailingZeros().scale() > 0) return null
        return bps.toInt()
    }

    fun isOverdue(debt: Debt, today: LocalDate): Boolean = !debt.isPaid && debt.dueDate.isBefore(today)

    /** Urutan pelunasan: yang belum lunas dulu, lalu urgensi (PRIMER dulu), lalu jatuh tempo terdekat. */
    fun paymentOrder(debts: List<Debt>): List<Debt> = debts.sortedWith(
        compareBy<Debt> { it.isPaid }
            .thenBy { it.urgency.ordinal }
            .thenBy { it.dueDate }
            .thenBy { it.id },
    )

    fun outstanding(debts: List<Debt>): Money = Money.sum(debts.filter { !it.isPaid }.map { it.amount })

    /**
     * Hutang yang ikut "lunasi bulan ini": belum lunas dan jatuh tempo sampai [month], termasuk yang sudah lewat (sama
     * seperti "dueThisMonth" di statistik). Bila [creditor] diisi, hanya kreditur itu. Urutannya urutan pelunasan.
     */
    fun monthlyPayable(debts: List<Debt>, month: YearMonth, creditor: String?): List<Debt> = paymentOrder(
        debts.filter { debt ->
            !debt.isPaid &&
                YearMonth.from(debt.dueDate) <= month &&
                (creditor == null || debt.creditor.equals(creditor, ignoreCase = true))
        },
    )

    /**
     * Biaya per bulan dari angsuran ke-1. Angsuran terakhir bisa sedikit berbeda karena menyerap selisih
     * pembulatan. Null bila belum ada angsuran.
     */
    fun monthlyCost(installments: List<Debt>): Money? =
        installments.minByOrNull { it.installmentNo ?: Int.MAX_VALUE }?.amount

    /**
     * Dompet untuk melunasi. Bila pengguna sudah memilih, pilihan itu dipakai. Bila hanya ada satu
     * dompet aktif, dompet itu dipakai otomatis. Selain itu null: pengguna wajib memilih.
     */
    fun payerWallet(activeWalletIds: List<Long>, chosen: Long?): Long? = when {
        chosen != null -> chosen
        activeWalletIds.size == 1 -> activeWalletIds.single()
        else -> null
    }

    /**
     * Isian yang boleh diubah pada hutang yang sudah ada (dokumen 09 §1.5). Judul, deskripsi, dan kreditur
     * selalu boleh diubah. Isian lain mengikuti aturan di [editableFields].
     */
    data class EditableFields(
        /** Urgensi, yang menentukan urutan pelunasan. Hanya bisa diisi saat membuat hutang. */
        val urgency: Boolean,
        /** Jumlah dan jatuh tempo. Hanya bisa diisi saat membuat hutang. */
        val principalAndDue: Boolean,
        /** Sudah ada pembayaran atau transaksi. Dipakai untuk menjelaskan kunci di form. */
        val locked: Boolean,
    )

    /** Hutang baru: semua isian boleh diisi. */
    val CREATE_FIELDS = EditableFields(urgency = true, principalAndDue = true, locked = false)

    /**
     * Isian yang bisa diubah saat mengubah hutang (dokumen 09 §1.5). Keputusan pemilik: hanya judul, deskripsi, dan
     * kreditur, dengan atau tanpa pembayaran. Jumlah, jatuh tempo, urgensi, dan jadwal cicilan dikunci, karena
     * menjadi dasar riwayat pelunasan dan urutan pelunasan. [hasPayment] hanya menentukan pesan di form.
     */
    fun editableFields(hasPayment: Boolean): EditableFields =
        EditableFields(urgency = false, principalAndDue = false, locked = hasPayment)

    /** Validasi ubah hutang. Hanya judul, deskripsi, dan kreditur yang diperiksa, karena hanya itu yang bisa diubah. */
    fun validateEdit(draft: DebtEditDraft): UserMsg? = commonIssue(draft.title, draft.description, draft.creditor)

    /**
     * Saran kreditur untuk form: nama dirapikan (spasi di tepi dibuang), digabung tanpa membedakan huruf besar-kecil,
     * lalu diurutkan dari yang paling sering dipakai dan berikutnya menurut abjad. Ejaan yang pertama kali dipakai
     * yang ditampilkan.
     */
    fun creditorSuggestions(names: List<String>): List<String> = names
        .map { it.trim() }
        .filter { it.isNotEmpty() }
        .groupBy { it.lowercase() }
        .map { (_, same) -> same.first() to same.size }
        .sortedWith(compareByDescending<Pair<String, Int>> { it.second }.thenBy { it.first.lowercase() })
        .map { it.first }

    private const val BPS_UNIT = 10_000L
    private const val HALF_BPS = 5_000L
}
