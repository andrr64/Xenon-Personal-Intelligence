package com.andreas.xenon.feature.hutang

import com.andreas.xenon.core.money.Money
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.usecase.DebtRules
import java.time.LocalDate
import java.time.YearMonth

/** Pilihan status di filter daftar hutang. [SEMUA] berarti tidak disaring. */
/** Mode tampilan daftar pada layar Hutang: daftar hutang terperinci atau ringkasan bulanan per kreditur. */
enum class HutangViewMode { NORMAL, MONTHLY }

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

    fun activeCount(): Int = listOf(
        status != HutangStatusFilter.SEMUA,
        kind != HutangKindFilter.SEMUA,
        creditor != null,
        urgency != null,
    ).count { it }
}

/** Ringkasan tagihan satu kreditur untuk satu bulan tertentu pada mode Bulanan. */
data class CreditorMonthSummary(
    val creditor: String,
    val total: Money,
    val paid: Money,
    val remaining: Money,
    val debtCount: Int,
    val unpaidCount: Int,
    val overdueCount: Int,
    val items: List<Debt>,
)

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
        is HutangItem.Single -> item.debt.remaining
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
                paid = Money.sum(inMonth.map { it.settled }),
                unpaid = Money.sum(inMonth.map { it.remaining }),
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
            paid = Money.sum(rows.map { it.settled }),
            remainingInterest = remainingInterest,
            overdue = Money.sum(unpaidRows.filter { it.dueDate.isBefore(today) }.map { it.remaining }),
            dueThisMonth = Money.sum(unpaidRows.filter { YearMonth.from(it.dueDate) <= currentMonth }.map { it.remaining }),
            activeCount = classic.count { !it.isPaid } + installmentsByPlan.values.count { list -> list.any { !it.isPaid } },
            percentPaid = percentOf(Money.sum(rows.map { it.settled }), totalPayable),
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

    /**
     * Merangkum semua hutang pada [month] dan mengelompokkannya per kreditur tanpa membedakan huruf
     * besar-kecil. Jika [month] adalah bulan berjalan ([today]), tagihan tertunggak dari bulan lalu
     * yang belum lunas ikut dimasukkan ke bulan ini.
     */
    fun creditorMonthSummaries(
        rows: List<Debt>,
        plans: List<DebtPlan>,
        month: YearMonth,
        today: LocalDate,
        filter: HutangFilter = HutangFilter(),
    ): List<CreditorMonthSummary> {
        val currentMonth = YearMonth.from(today)
        val planCreditors = plans.associate { it.id to it.creditor }
        val inMonth = rows.filter { debt ->
            val dueMonth = YearMonth.from(debt.dueDate)
            val matchesMonth = dueMonth == month || (month == currentMonth && dueMonth < currentMonth && !debt.isPaid)
            if (!matchesMonth) return@filter false
            val resolvedCreditor = (debt.planId?.let { planCreditors[it] } ?: debt.creditor).trim()
            val creditorOk = filter.creditor == null || resolvedCreditor.equals(filter.creditor.trim(), ignoreCase = true)
            val urgencyOk = filter.urgency == null || debt.urgency == filter.urgency
            val kindOk = when (filter.kind) {
                HutangKindFilter.SEMUA -> true
                HutangKindFilter.SEKALI -> debt.planId == null
                HutangKindFilter.CICILAN -> debt.planId != null
            }
            val statusOk = when (filter.status) {
                HutangStatusFilter.SEMUA -> true
                HutangStatusFilter.LUNAS -> debt.isPaid
                HutangStatusFilter.BELUM_LUNAS -> !debt.isPaid
                HutangStatusFilter.LEWAT_TEMPO -> !debt.isPaid && DebtRules.isOverdue(debt, today)
            }
            creditorOk && urgencyOk && kindOk && statusOk
        }

        return inMonth
            .groupBy { (it.planId?.let { id -> planCreditors[id] } ?: it.creditor).trim().lowercase() }
            .values
            .map { group ->
                val sortedItems = group.sortedWith(
                    compareBy<Debt> { it.isPaid }
                        .thenBy { it.urgency.ordinal }
                        .thenBy { it.dueDate }
                        .thenBy { it.id },
                )
                val first = sortedItems.first()
                val label = (first.planId?.let { planCreditors[it] } ?: first.creditor).trim().ifBlank { first.creditor }
                CreditorMonthSummary(
                    creditor = label,
                    total = Money.sum(sortedItems.map { it.amount }),
                    paid = Money.sum(sortedItems.map { it.settled }),
                    remaining = Money.sum(sortedItems.map { it.remaining }),
                    debtCount = sortedItems.size,
                    unpaidCount = sortedItems.count { !it.isPaid },
                    overdueCount = sortedItems.count { DebtRules.isOverdue(it, today) },
                    items = sortedItems,
                )
            }
            .sortedWith(
                compareByDescending<CreditorMonthSummary> { it.remaining.minor }
                    .thenByDescending { it.total.minor }
                    .thenBy { it.creditor.lowercase() },
            )
    }
}
