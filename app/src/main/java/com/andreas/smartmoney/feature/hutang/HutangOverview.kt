package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.usecase.DebtRules
import java.time.LocalDate
import java.time.YearMonth

/** Pilihan status di filter daftar hutang. [SEMUA] berarti tidak disaring. */
enum class HutangStatusFilter { SEMUA, BELUM_LUNAS, LEWAT_TEMPO, LUNAS }

/** Pilihan jenis di filter daftar hutang. */
enum class HutangKindFilter { SEMUA, SEKALI, CICILAN }

/** Isian filter daftar hutang. Nilai bawaan menampilkan semua hutang. */
data class HutangFilter(
    val status: HutangStatusFilter = HutangStatusFilter.SEMUA,
    val kind: HutangKindFilter = HutangKindFilter.SEMUA,
    /** Nama kreditur yang dipilih, dibandingkan tanpa membedakan huruf besar-kecil. Null berarti semua kreditur. */
    val creditor: String? = null,
    val urgency: DebtUrgency? = null,
) {
    val isActive: Boolean get() = this != HutangFilter()
}

/** Sisa hutang satu kreditur untuk grafik donat. [isOther] menandai gabungan kreditur yang tidak ditampilkan satu-satu. */
data class CreditorShare(val name: String, val amount: Money, val isOther: Boolean = false)

/** Jatuh tempo satu bulan, dipisah antara yang sudah dibayar dan yang belum. */
data class MonthDue(val month: YearMonth, val paid: Money, val unpaid: Money)

/**
 * Angka keseluruhan untuk kartu statistik. Tidak mengikuti filter.
 * [interest] adalah bunga semua kredit cicilan. [remainingInterest] adalah perkiraan bunga yang belum dibayar,
 * dihitung proporsional terhadap cicilan yang belum lunas, karena bunga dihitung flat dari pokok.
 */
data class HutangStats(
    val principal: Money,
    val interest: Money,
    val totalPayable: Money,
    val paid: Money,
    val remainingInterest: Money,
    val overdue: Money,
    val dueThisMonth: Money,
    val activeCount: Int,
    val percentPaid: Int,
    val interestPercent: Int,
)

/**
 * Penyaringan dan data grafik daftar hutang. Murni Kotlin, tanpa Android, supaya bisa diuji langsung.
 * Dipakai ViewModel; tidak menulis apa pun.
 */
object HutangOverview {
    fun filter(items: List<HutangItem>, filter: HutangFilter, today: LocalDate): List<HutangItem> =
        items.filter { matches(it, filter, today) }

    /** Kreditur sebuah baris. Cicilan memakai kreditur induknya. */
    fun creditorOf(item: HutangItem): String = when (item) {
        is HutangItem.Single -> item.debt.creditor
        is HutangItem.Plan -> item.plan.creditor
    }

    /** Kreditur yang ada di daftar, tanpa duplikat huruf besar-kecil, diurutkan abjad. */
    fun creditors(items: List<HutangItem>): List<String> =
        items.map { creditorOf(it) }.distinctBy { it.lowercase() }.sortedBy { it.lowercase() }

    fun isOverdue(item: HutangItem, today: LocalDate): Boolean = when (item) {
        is HutangItem.Single -> DebtRules.isOverdue(item.debt, today)
        is HutangItem.Plan -> item.installments.any { DebtRules.isOverdue(it, today) }
    }

    /** Sisa yang belum dibayar satu baris. */
    fun outstandingOf(item: HutangItem): Money = when (item) {
        is HutangItem.Single -> if (item.isPaid) Money.ZERO else item.debt.amount
        is HutangItem.Plan -> item.remaining
    }

    /**
     * Sisa per kreditur, terbesar dulu. Kreditur di luar [maxNamed] pertama digabung menjadi satu irisan "lainnya",
     * supaya donat tetap terbaca. Kreditur tanpa sisa tidak ikut.
     */
    fun outstandingByCreditor(items: List<HutangItem>, maxNamed: Int = 5): List<CreditorShare> {
        val byName = items
            .groupBy { creditorOf(it).lowercase() }
            .map { (_, rows) -> CreditorShare(creditorOf(rows.first()), Money.sum(rows.map { outstandingOf(it) })) }
            .filter { it.amount.minor > 0L }
            .sortedByDescending { it.amount.minor }
        if (byName.size <= maxNamed) return byName
        val rest = byName.drop(maxNamed)
        return byName.take(maxNamed) + CreditorShare("", Money.sum(rest.map { it.amount }), isOther = true)
    }

    /**
     * Jatuh tempo per bulan untuk [months] bulan, mulai dari bulan ini. Tunggakan (belum lunas dan sudah lewat
     * jatuh tempo) masuk ke bulan ini, supaya tetap terlihat. Pelunasan di bulan yang sudah lewat tidak ditampilkan.
     * Jatuh tempo setelah jendela tidak dihitung.
     */
    fun dueByMonth(items: List<HutangItem>, today: LocalDate, months: Int = 12): List<MonthDue> {
        val start = YearMonth.from(today)
        val debts = items.flatMap { debtsOf(it) }
        val windowMonths = (0 until months).map { start.plusMonths(it.toLong()) }
        return windowMonths.map { month ->
            val inMonth = debts.filter { bucketOf(it, start) == month }
            MonthDue(
                month = month,
                paid = Money.sum(inMonth.filter { it.isPaid }.map { it.amount }),
                unpaid = Money.sum(inMonth.filter { !it.isPaid }.map { it.amount }),
            )
        }
    }

    /** Angka kartu statistik dari semua hutang dan cicilan. */
    fun stats(rows: List<Debt>, plans: List<DebtPlan>, today: LocalDate): HutangStats {
        val currentMonth = YearMonth.from(today)
        val planById = plans.associateBy { it.id }
        val classic = rows.filter { it.planId == null }
        val installmentsByPlan = rows.filter { it.planId != null }.groupBy { it.planId!! }
        val unpaidRows = rows.filter { !it.isPaid }

        val planPrincipal = Money.sum(installmentsByPlan.keys.mapNotNull { planById[it]?.principal })
        val principal = planPrincipal + Money.sum(classic.map { it.amount })
        val interest = Money.sum(
            installmentsByPlan.keys.mapNotNull { id ->
                planById[id]?.let { DebtRules.totalInterest(it.principal, it.interestBps, it.tenor) }
            },
        )
        val totalPayable = principal + interest
        val remainingInterest = Money.sum(
            installmentsByPlan.mapNotNull { (id, installments) ->
                val plan = planById[id] ?: return@mapNotNull null
                val unpaid = installments.count { !it.isPaid }
                val planInterest = DebtRules.totalInterest(plan.principal, plan.interestBps, plan.tenor)
                Money(planInterest.minor * unpaid / plan.tenor.coerceAtLeast(1))
            },
        )
        return HutangStats(
            principal = principal,
            interest = interest,
            totalPayable = totalPayable,
            paid = Money.sum(rows.filter { it.isPaid }.map { it.amount }),
            remainingInterest = remainingInterest,
            overdue = Money.sum(unpaidRows.filter { it.dueDate.isBefore(today) }.map { it.amount }),
            dueThisMonth = Money.sum(unpaidRows.filter { YearMonth.from(it.dueDate) <= currentMonth }.map { it.amount }),
            activeCount = classic.count { !it.isPaid } + installmentsByPlan.values.count { list -> list.any { !it.isPaid } },
            percentPaid = percentOf(Money.sum(rows.filter { it.isPaid }.map { it.amount }), totalPayable),
            interestPercent = percentOf(interest, planPrincipal),
        )
    }

    private fun percentOf(part: Money, whole: Money): Int =
        if (whole.minor <= 0L) 0 else (part.minor * 100 / whole.minor).toInt()

    private fun bucketOf(debt: Debt, start: YearMonth): YearMonth? {
        val due = YearMonth.from(debt.dueDate)
        return when {
            due >= start -> due
            !debt.isPaid -> start
            else -> null
        }
    }

    private fun debtsOf(item: HutangItem): List<Debt> = when (item) {
        is HutangItem.Single -> listOf(item.debt)
        is HutangItem.Plan -> item.installments
    }

    private fun matches(item: HutangItem, filter: HutangFilter, today: LocalDate): Boolean {
        val creditorOk = filter.creditor == null || creditorOf(item).equals(filter.creditor, ignoreCase = true)
        val urgencyOk = filter.urgency == null || item.urgency == filter.urgency
        val kindOk = when (filter.kind) {
            HutangKindFilter.SEMUA -> true
            HutangKindFilter.SEKALI -> item is HutangItem.Single
            HutangKindFilter.CICILAN -> item is HutangItem.Plan
        }
        val statusOk = when (filter.status) {
            HutangStatusFilter.SEMUA -> true
            HutangStatusFilter.LUNAS -> item.isPaid
            HutangStatusFilter.BELUM_LUNAS -> !item.isPaid
            HutangStatusFilter.LEWAT_TEMPO -> !item.isPaid && isOverdue(item, today)
        }
        return creditorOk && urgencyOk && kindOk && statusOk
    }
}
