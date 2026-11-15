package com.andreas.xenon.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.Debt
import com.andreas.xenon.domain.model.DebtPayment
import com.andreas.xenon.domain.model.DebtPlan
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import com.andreas.xenon.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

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
    /** Hutang yang ikut "lunasi bulan ini", mengikuti filter kreditur. Dalam urutan pelunasan. */
    val monthlyPayable: List<Debt> = emptyList(),
    /** Ringkasan di atas selalu untuk semua hutang, tidak mengikuti filter. */
    val outstanding: Money = Money.ZERO,
    val overdueCount: Int = 0,
    val nextDue: java.time.LocalDate? = null,
    /** Kartu statistik dari semua hutang, tanpa filter. Null sebelum data dimuat. */
    val stats: HutangStats? = null,
    val viewMode: HutangViewMode = HutangViewMode.NORMAL,
    val selectedMonth: YearMonth = YearMonth.of(1970, 1),
    val monthlyCreditors: List<CreditorMonthSummary> = emptyList(),
    val monthlyTotal: Money = Money.ZERO,
    val monthlyPaid: Money = Money.ZERO,
    val monthlyRemaining: Money = Money.ZERO,
)

/**
 * Sheet "lunasi bulan ini". [checked] dan [sources] hanya hidup selama sheet terbuka. Setiap hutang yang dicentang
 * harus sudah punya dompet sumber sebelum bisa dikonfirmasi.
 */
data class PayMonthUi(
    val open: Boolean = false,
    val busy: Boolean = false,
    val wallets: List<Wallet> = emptyList(),
    /** Hutang yang dicentang. Saat dibuka semuanya tercentang, dan pengguna bisa mengurangi. */
    val checked: Set<Long> = emptySet(),
    /** Dompet sumber per hutang. Bisa beda-beda untuk pembayaran campuran. */
    val sources: Map<Long, Long> = emptyMap(),
    /** Nominal total yang dibagi rata ke hutang yang dicentang. Kosong berarti setiap hutang dilunasi penuh. */
    val totalDigits: String = "",
)

class HutangViewModel(
    private val debts: DebtRepository,
    private val wallets: WalletRepository,
    private val clock: AppClock,
) : ViewModel() {
    private val filter = MutableStateFlow(HutangFilter())
    private val viewMode = MutableStateFlow(HutangViewMode.NORMAL)
    private val selectedMonth = MutableStateFlow(YearMonth.from(clock.today()))
    private val paySheet = MutableStateFlow(PayMonthUi())

    val messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    val payMonth: StateFlow<PayMonthUi> = paySheet.asStateFlow()

    val ui: StateFlow<HutangUi> = combine(
        debts.observeDebts(),
        debts.observePlans(),
        filter,
        viewMode,
        selectedMonth,
    ) { rows, plans, current, mode, month ->
        build(rows, plans, current, mode, month)
    }.stateInUi(viewModelScope, HutangUi())

    fun onViewMode(value: HutangViewMode) { viewMode.value = value }
    fun onMonth(value: YearMonth) { selectedMonth.value = value }
    fun stepMonth(delta: Long) { selectedMonth.update { it.plusMonths(delta) } }

    fun onStatus(value: HutangStatusFilter) = filter.update { it.copy(status = value) }
    fun onKind(value: HutangKindFilter) = filter.update { it.copy(kind = value) }
    fun onCreditor(value: String?) = filter.update { it.copy(creditor = value) }
    fun onUrgency(value: DebtUrgency?) = filter.update { it.copy(urgency = value) }
    fun clearFilter() = filter.update { HutangFilter() }

    /** Membuka sheet dengan semua hutang bulan ini tercentang. Bila hanya ada satu dompet aktif, dompet itu dipakai. */
    fun openPayMonth() {
        val candidates = ui.value.monthlyPayable
        if (candidates.isEmpty()) return
        viewModelScope.launch {
            val active = wallets.wallets().filter { !it.isArchived }
            val only = DebtRules.payerWallet(active.map { it.id }, chosen = null)
            paySheet.value = PayMonthUi(
                open = true,
                wallets = active,
                checked = candidates.map { it.id }.toSet(),
                sources = only?.let { id -> candidates.associate { it.id to id } }.orEmpty(),
            )
        }
    }

    fun dismissPayMonth() {
        if (!paySheet.value.busy) paySheet.update { PayMonthUi() }
    }

    fun toggleChecked(debtId: Long) = paySheet.update { sheet ->
        sheet.copy(checked = if (debtId in sheet.checked) sheet.checked - debtId else sheet.checked + debtId)
    }

    /** Dompet sumber untuk semua hutang yang sedang tercentang. */
    fun setSourceForChecked(walletId: Long) = paySheet.update { sheet ->
        sheet.copy(sources = sheet.sources + sheet.checked.associateWith { walletId })
    }

    /** Dompet sumber untuk satu hutang, untuk pembayaran campuran. */
    fun setSource(debtId: Long, walletId: Long) = paySheet.update { sheet ->
        sheet.copy(sources = sheet.sources + (debtId to walletId))
    }

    fun setTotal(digits: String) = paySheet.update { it.copy(totalDigits = MoneyInput.normalize(digits)) }

    /**
     * Membayar hutang yang tercentang, masing-masing dari dompet sumbernya, dalam satu aksi bayar. Tanpa nominal total,
     * setiap hutang dilunasi penuh. Dengan nominal total, nominal itu dibagi rata ke hutang yang tercentang.
     */
    fun confirmPayMonth() {
        val sheet = paySheet.value
        if (sheet.busy) return
        val selected = ui.value.monthlyPayable.filter { it.id in sheet.checked }
        val walletOf = selected.mapNotNull { debt -> sheet.sources[debt.id]?.let { debt.id to it } }.toMap()
        if (selected.isEmpty() || walletOf.size != selected.size) return
        val total = MoneyInput.parse(sheet.totalDigits)
        val payments = if (total == null) {
            selected.map { DebtPayment(it.id, walletOf.getValue(it.id), it.remaining) }
        } else {
            val issue = DebtRules.partialIssue(total, DebtRules.outstanding(selected))
            if (issue != null) {
                viewModelScope.launch { messages.emit(UserMessageException(issue).toUiText()) }
                return
            }
            DebtRules.splitEvenly(total, selected).map { (id, part) -> DebtPayment(id, walletOf.getValue(id), part) }
        }
        viewModelScope.launch {
            paySheet.update { it.copy(busy = true) }
            try {
                debts.payAll(payments)
                paySheet.value = PayMonthUi()
                messages.emit(uiText(R.string.hutang_paid_month_message, payments.size))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            } finally {
                paySheet.update { it.copy(busy = false) }
            }
        }
    }

    private fun build(
        rows: List<Debt>,
        plans: List<DebtPlan>,
        current: HutangFilter,
        mode: HutangViewMode,
        month: YearMonth,
    ): HutangUi {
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
        val monthlyCreditors = HutangOverview.creditorMonthSummaries(rows, plans, month, today, current)
        return HutangUi(
            loaded = true,
            today = today,
            items = items,
            filter = current,
            visible = visible,
            creditors = HutangOverview.creditors(items),
            creditorShares = HutangOverview.outstandingByCreditor(visible),
            monthlyDue = HutangOverview.dueByMonth(visible, today),
            monthlyPayable = DebtRules.monthlyPayable(rows, YearMonth.from(today), current.creditor),
            outstanding = DebtRules.outstanding(unpaid),
            overdueCount = unpaid.count { DebtRules.isOverdue(it, today) },
            nextDue = unpaid.minOfOrNull { it.dueDate },
            stats = HutangOverview.stats(rows, plans, today),
            viewMode = mode,
            selectedMonth = month,
            monthlyCreditors = monthlyCreditors,
            monthlyTotal = Money.sum(monthlyCreditors.map { it.total }),
            monthlyPaid = Money.sum(monthlyCreditors.map { it.paid }),
            monthlyRemaining = Money.sum(monthlyCreditors.map { it.remaining }),
        )
    }
}
