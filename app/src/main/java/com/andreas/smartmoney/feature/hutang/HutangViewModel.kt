package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update

/** Satu baris di daftar: hutang sekali bayar, atau satu kredit cicilan beserta semua cicilannya. */
sealed interface HutangItem {
    val isPaid: Boolean
    val urgency: DebtUrgency
    /** Jatuh tempo yang paling dekat untuk baris ini (cicilan belum lunas yang pertama). */
    val dueDate: java.time.LocalDate

    data class Single(val debt: Debt) : HutangItem {
        override val isPaid: Boolean get() = debt.isPaid
        override val urgency: DebtUrgency get() = debt.urgency
        override val dueDate: java.time.LocalDate get() = debt.dueDate
    }

    data class Plan(val plan: DebtPlan, val installments: List<Debt>) : HutangItem {
        val paidCount: Int get() = installments.count { it.isPaid }
        val remaining: Money get() = DebtRules.outstanding(installments)
        override val isPaid: Boolean get() = installments.all { it.isPaid }
        override val urgency: DebtUrgency get() = plan.urgency
        override val dueDate: java.time.LocalDate
            get() = installments.filter { !it.isPaid }.minOfOrNull { it.dueDate }
                ?: installments.lastOrNull()?.dueDate
                ?: plan.firstDueDate
    }
}

data class HutangUi(
    val loaded: Boolean = false,
    val today: java.time.LocalDate = java.time.LocalDate.of(1970, 1, 1),
    /** Semua baris tanpa filter. Dipakai untuk membedakan daftar yang memang kosong dari filter yang tidak cocok. */
    val items: List<HutangItem> = emptyList(),
    val filter: HutangFilter = HutangFilter(),
    /** Baris yang lolos filter, dalam urutan tampil. */
    val visible: List<HutangItem> = emptyList(),
    /** Pilihan kreditur untuk filter, dari semua hutang. */
    val creditors: List<String> = emptyList(),
    /** Data grafik sisa per kreditur, mengikuti hasil filter. */
    val creditorShares: List<CreditorShare> = emptyList(),
    /** Data grafik jatuh tempo per bulan, mengikuti hasil filter. */
    val monthlyDue: List<MonthDue> = emptyList(),
    /** Ringkasan di atas selalu untuk semua hutang, tidak mengikuti filter. */
    val outstanding: Money = Money.ZERO,
    val overdueCount: Int = 0,
    val nextDue: java.time.LocalDate? = null,
    /** Kartu statistik dari semua hutang, tanpa filter. Null sebelum data dimuat. */
    val stats: HutangStats? = null,
)

class HutangViewModel(private val debts: DebtRepository, private val clock: AppClock) : ViewModel() {
    private val filter = MutableStateFlow(HutangFilter())

    val ui: StateFlow<HutangUi> = combine(debts.observeDebts(), debts.observePlans(), filter) { rows, plans, current ->
        build(rows, plans, current)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), HutangUi())

    fun onStatus(value: HutangStatusFilter) = filter.update { it.copy(status = value) }
    fun onKind(value: HutangKindFilter) = filter.update { it.copy(kind = value) }
    fun onCreditor(value: String?) = filter.update { it.copy(creditor = value) }
    fun onUrgency(value: DebtUrgency?) = filter.update { it.copy(urgency = value) }
    fun clearFilter() = filter.update { HutangFilter() }

    private fun build(rows: List<Debt>, plans: List<DebtPlan>, current: HutangFilter): HutangUi {
        val today = clock.today()
        val planById = plans.associateBy { it.id }
        val singles = rows.filter { it.planId == null }.map { HutangItem.Single(it) }
        val planItems = rows.filter { it.planId != null }
            .groupBy { it.planId!! }
            .mapNotNull { (planId, installments) ->
                planById[planId]?.let { HutangItem.Plan(it, installments.sortedBy { d -> d.installmentNo }) }
            }
        val items = (singles + planItems).sortedWith(
            compareBy<HutangItem> { it.isPaid }.thenBy { it.urgency.ordinal }.thenBy { it.dueDate },
        )
        val visible = HutangOverview.filter(items, current, today)
        val unpaid = rows.filter { !it.isPaid }
        return HutangUi(
            loaded = true,
            today = today,
            items = items,
            filter = current,
            visible = visible,
            creditors = HutangOverview.creditors(items),
            creditorShares = HutangOverview.outstandingByCreditor(visible),
            monthlyDue = HutangOverview.dueByMonth(visible, today),
            outstanding = DebtRules.outstanding(unpaid),
            overdueCount = unpaid.count { DebtRules.isOverdue(it, today) },
            nextDue = unpaid.minOfOrNull { it.dueDate },
            stats = HutangOverview.stats(rows, plans, today),
        )
    }
}
