package com.andreas.xenon.feature.future

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.state.launchMutation
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.domain.model.ExpensePlanDraft
import com.andreas.xenon.domain.model.IncomePlanDraft
import com.andreas.xenon.domain.repository.ExpensePlanRepository
import com.andreas.xenon.domain.repository.IncomePlanRepository
import java.time.YearMonth
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Jenis rencana Masa depan yang disunting form: pemasukan atau pengeluaran. */
enum class PlanFormKind { INCOME, EXPENSE }

data class PlanFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val label: String = "",
    val amountDigits: String = "",
    val start: YearMonth,
    val end: YearMonth,
    val inactive: Set<YearMonth> = emptySet(),
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

internal data class PlanSnapshot(
    val label: String,
    val amount: Money,
    val startMonth: YearMonth,
    val endMonth: YearMonth,
    val inactiveMonths: Set<YearMonth>,
)

/**
 * ViewModel bersama untuk form rencana pemasukan dan pengeluaran. Kedua alur identik selain repository dan labelnya.
 */
class PlanFormViewModel internal constructor(
    private val notFoundKey: MsgKey,
    private val loadPlan: suspend (Long) -> PlanSnapshot?,
    private val savePlan: suspend (id: Long?, PlanSnapshot) -> Unit,
    private val deletePlan: suspend (Long) -> Unit,
    clock: AppClock,
    planId: Long?,
) : ViewModel() {
    constructor(
        plans: IncomePlanRepository,
        clock: AppClock,
        planId: Long?,
    ) : this(
        notFoundKey = MsgKey.INCOME_NOT_FOUND,
        loadPlan = { id ->
            plans.get(id)?.let { PlanSnapshot(it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths) }
        },
        savePlan = { id, snap ->
            plans.save(id, IncomePlanDraft(snap.label, snap.amount, snap.startMonth, snap.endMonth, snap.inactiveMonths))
        },
        deletePlan = plans::delete,
        clock = clock,
        planId = planId,
    )

    constructor(
        plans: ExpensePlanRepository,
        clock: AppClock,
        planId: Long?,
    ) : this(
        notFoundKey = MsgKey.EXPENSE_NOT_FOUND,
        loadPlan = { id ->
            plans.get(id)?.let { PlanSnapshot(it.label, it.amount, it.startMonth, it.endMonth, it.inactiveMonths) }
        },
        savePlan = { id, snap ->
            plans.save(id, ExpensePlanDraft(snap.label, snap.amount, snap.startMonth, snap.endMonth, snap.inactiveMonths))
        },
        deletePlan = plans::delete,
        clock = clock,
        planId = planId,
    )

    private val currentMonth = YearMonth.from(clock.today())

    /** Rentang bulan yang bisa dipilih: dari bulan ini sampai horizon picker. */
    val firstMonth: YearMonth = currentMonth
    val lastMonth: YearMonth = currentMonth.plusMonths(Periods.PICKER_HORIZON_MONTHS)

    private val state = MutableStateFlow(
        PlanFormUi(editId = planId, start = currentMonth, end = currentMonth.plusMonths(11)),
    )
    val ui: StateFlow<PlanFormUi> = state.asStateFlow()

    init {
        if (planId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = loadPlan(planId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(notFoundKey).toUiText()) }
                } else {
                    state.update {
                        it.copy(
                            loaded = true,
                            label = existing.label,
                            amountDigits = existing.amount.minor.toString(),
                            start = existing.startMonth,
                            end = existing.endMonth,
                            inactive = existing.inactiveMonths,
                        )
                    }
                }
            }
        }
    }

    fun onLabel(value: String) = state.update { it.copy(label = value) }
    fun onAmount(digits: String) = state.update { it.copy(amountDigits = digits) }
    fun onStart(month: YearMonth) = state.update { it.copy(start = month) }
    fun onEnd(month: YearMonth) = state.update { it.copy(end = month) }
    fun onToggleMonth(month: YearMonth) = state.update {
        it.copy(inactive = if (month in it.inactive) it.inactive - month else it.inactive + month)
    }
    fun askDelete(value: Boolean) = state.update { it.copy(confirmDelete = value) }

    fun save() {
        val current = state.value
        if (current.busy || current.saved) return
        val snap = PlanSnapshot(
            label = current.label,
            amount = MoneyInput.parse(current.amountDigits) ?: Money.ZERO,
            startMonth = current.start,
            endMonth = current.end,
            inactiveMonths = current.inactive,
        )
        launchMutation(
            state = state,
            onStart = { it.copy(busy = true, error = null) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            savePlan(current.editId, snap)
            state.update { it.copy(busy = false, saved = true) }
        }
    }

    fun delete() {
        val current = state.value
        val id = current.editId ?: return
        if (current.busy || current.saved) return
        launchMutation(
            state = state,
            onStart = { it.copy(busy = true, confirmDelete = false) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            deletePlan(id)
            state.update { it.copy(busy = false, deleted = true) }
        }
    }
}
