package com.andreas.xenon.domain.usecase.debt

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.validation.isValidText
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.CustomSchedulePlanDraft
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtEditDraft
import com.andreas.xenon.domain.model.Installment
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import com.andreas.xenon.domain.model.InstallmentSchedule
import java.math.BigDecimal
import java.time.LocalDate
import java.time.YearMonth
import kotlin.math.abs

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
        draft.principal.validatePositive()?.let { return it }
        if (draft.interestBps !in 0..MAX_BPS) return userMsg(MsgKey.DEBT_INTEREST_INVALID)
        if (draft.tenor !in 1..MAX_TENOR) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        // Setiap cicilan minimal Rp 1, jadi pokok tidak boleh lebih kecil dari jangka waktu.
        if (draft.principal.minor < draft.tenor) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        if (draft.paidCount !in 0..draft.tenor) return userMsg(MsgKey.DEBT_PAID_COUNT_INVALID)
        val interest = try {
            totalInterest(draft.principal, draft.interestBps, draft.tenor)
        } catch (_: ArithmeticException) {
            return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        }
        try {
            Math.addExact(draft.principal.minor, interest.minor)
        } catch (_: ArithmeticException) {
            return userMsg(MsgKey.AMOUNT_TOO_LARGE)
        }
        return null
    }

    /**
     * Validasi cicilan dengan jadwal variabel per bulan. Total nominal harus masuk batas [Money.MAX_PER_TRANSACTION]
     * dan minimal sebesar jumlah cicilan agar konsisten dengan invariant backup/restore.
     */
    fun validateCustomSchedule(draft: CustomSchedulePlanDraft): UserMsg? {
        commonIssue(draft.title, draft.description, draft.creditor)?.let { return it }
        if (draft.entries.size !in 1..MAX_TENOR) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        var total = 0L
        for (entry in draft.entries) {
            entry.amount.validatePositive()?.let { return it }
            total = try {
                Math.addExact(total, entry.amount.minor)
            } catch (_: ArithmeticException) {
                return userMsg(MsgKey.AMOUNT_TOO_LARGE)
            }
        }
        Money(total).validatePositive()?.let { return it }
        if (total < draft.entries.size) return userMsg(MsgKey.DEBT_TENOR_INVALID)
        return null
    }

    /** True bila nominal tiap cicilan seragam (memperbolehkan selisih pembulatan kecil pada cicilan terakhir). */
    fun hasUniformInstallments(installments: List<Debt>): Boolean {
        if (installments.size <= 1) return true
        val sorted = installments.sortedBy { it.installmentNo ?: Int.MAX_VALUE }
        val base = sorted.first().amount.minor
        return sorted.dropLast(1).all { it.amount.minor == base } &&
            abs(sorted.last().amount.minor - base) < sorted.size
    }

    private fun commonIssue(title: String, description: String, creditor: String): UserMsg? = when {
        !isValidText(title, MAX_TITLE) -> userMsg(MsgKey.DEBT_TITLE_INVALID, MAX_TITLE)
        !isValidText(description, MAX_DESCRIPTION, allowEmpty = true) -> userMsg(MsgKey.DEBT_DESCRIPTION_TOO_LONG, MAX_DESCRIPTION)
        !isValidText(creditor, MAX_CREDITOR) -> userMsg(MsgKey.DEBT_CREDITOR_INVALID, MAX_CREDITOR)
        else -> null
    }

    private fun amountIssue(amount: Money): UserMsg? = amount.validatePositive()

    /**
     * Bunga flat per bulan dari pokok awal: pokok × persen per bulan × jangka waktu, dibulatkan ke rupiah
     * terdekat (setengah ke atas).
     */
    fun totalInterest(principal: Money, monthlyBps: Int, tenor: Int): Money {
        val raw = principal.minor.toBigInteger() * monthlyBps.toBigInteger() * tenor.toBigInteger()
        val interest = (raw + HALF_BPS.toBigInteger()) / BPS_UNIT.toBigInteger()
        if (interest > Long.MAX_VALUE.toBigInteger()) throw ArithmeticException("Total interest overflows Long")
        return Money(interest.toLong())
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

    fun outstanding(debts: List<Debt>): Money = Money.sum(debts.map { it.remaining })

    /** Pesan galat untuk nominal pembayaran sebagian, atau null bila sah: lebih dari nol dan tidak melebihi sisa. */
    fun partialIssue(amount: Money, remaining: Money): UserMsg? = when {
        amount.minor <= 0L -> userMsg(MsgKey.DEBT_PARTIAL_NOT_POSITIVE)
        amount > remaining -> userMsg(MsgKey.DEBT_PARTIAL_EXCEEDS_REMAINING)
        else -> null
    }

    /**
     * Pembagian merata satu nominal ke beberapa hutang. Hutang yang sisanya lebih kecil dari porsi rata dilunasi
     * penuh, dan kelebihannya dibagi rata ke hutang lain. Sisa rupiah dari pembagian bulat diberikan ke hutang
     * pertama dalam [debts]. Nominal harus tidak melebihi jumlah sisa; pemanggil memastikan itu.
     */
    fun splitEvenly(amount: Money, debts: List<Debt>): Map<Long, Money> {
        require(amount <= outstanding(debts)) { "nominal melebihi sisa" }
        val open = debts.filter { it.remaining > Money.ZERO }.toMutableList()
        val parts = linkedMapOf<Long, Long>()
        var left = amount.minor
        while (open.isNotEmpty()) {
            val share = left / open.size
            val small = open.filter { it.remaining.minor <= share }
            if (small.isEmpty()) break
            small.forEach { parts[it.id] = it.remaining.minor; left -= it.remaining.minor }
            open.removeAll(small.toSet())
        }
        if (open.isNotEmpty()) {
            val share = left / open.size
            var extra = left - share * open.size
            open.forEach { debt ->
                parts[debt.id] = share + if (extra > 0) 1L else 0L
                if (extra > 0) extra--
            }
        }
        return parts.filterValues { it > 0L }.mapValues { Money(it.value) }
    }

    /**
     * Pengisian berurutan: nominal dihabiskan ke hutang pertama sampai sisanya habis, lalu ke hutang berikutnya.
     * Dipakai untuk pembayaran cicilan yang melewati satu bulan. Null bila nominal melebihi jumlah sisa.
     */
    fun fillInOrder(amount: Money, debts: List<Debt>): Map<Long, Money>? {
        if (amount > outstanding(debts)) return null
        var left = amount.minor
        val parts = linkedMapOf<Long, Money>()
        for (debt in debts) {
            if (left == 0L) break
            val part = minOf(left, debt.remaining.minor)
            if (part > 0L) {
                parts[debt.id] = Money(part)
                left -= part
            }
        }
        return parts
    }

    /** Label satu aksi bayar dari judul hutangnya, dipotong agar tidak melebihi batas judul. */
    fun batchLabel(titles: List<String>): String =
        titles.map { it.trim() }.filter { it.isNotEmpty() }.distinct().joinToString(", ").take(MAX_TITLE)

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
        /** Jumlah pokok hutang. Hanya bisa diisi saat membuat hutang. */
        val principal: Boolean,
        /** Tanggal jatuh tempo. Bisa diubah untuk hutang satuan yang belum dilunasi. */
        val dueDate: Boolean,
        /** Sudah ada pembayaran atau transaksi. Dipakai untuk menjelaskan kunci di form. */
        val locked: Boolean,
    )

    /** Hutang baru: semua isian boleh diisi. */
    val CREATE_FIELDS = EditableFields(urgency = true, principal = true, dueDate = true, locked = false)

    /**
     * Isian yang bisa diubah saat mengubah hutang (dokumen 09 §1.5). Keputusan pemilik: judul, deskripsi, dan
     * kreditur selalu boleh diubah. Untuk hutang satuan yang belum dilunasi, tanggal jatuh tempo juga boleh diubah.
     * Jumlah, urgensi, dan jadwal cicilan dikunci, karena menjadi dasar riwayat pelunasan dan urutan pelunasan.
     * [hasPayment] menentukan apakah hutang sudah pernah dibayar/dicatat lunas.
     */
    fun editableFields(hasPayment: Boolean, isInstallment: Boolean = false): EditableFields =
        EditableFields(
            urgency = false,
            principal = false,
            dueDate = !isInstallment && !hasPayment,
            locked = hasPayment,
        )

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
