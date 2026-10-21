package com.andreas.smartmoney.feature.future

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

class ExpensePlanFormViewModel(
    private val plans: ExpensePlanRepository,
    clock: AppClock,
    private val planId: Long?,
) : ViewModel() {
    private val currentMonth = YearMonth.from(clock.today())

    /** Rentang bulan yang bisa dipilih: dari bulan ini sampai 5 tahun ke depan. */
    val firstMonth: YearMonth = currentMonth
    val lastMonth: YearMonth = currentMonth.plusMonths(Periods.PICKER_HORIZON_MONTHS)

    private val state = MutableStateFlow(
        ExpenseFormUi(editId = planId, start = currentMonth, end = currentMonth.plusMonths(11)),
    )
    val ui: StateFlow<ExpenseFormUi> = state.asStateFlow()

    init {
        if (planId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = plans.get(planId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(MsgKey.EXPENSE_NOT_FOUND).toUiText()) }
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
        val form = state.value
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                plans.save(
                    id = form.editId,
                    draft = ExpensePlanDraft(
                        label = form.label,
                        amount = MoneyInput.parse(form.amountDigits) ?: Money.ZERO,
                        startMonth = form.start,
                        endMonth = form.end,
                        inactiveMonths = form.inactive,
                    ),
                )
                state.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun delete() {
        val id = state.value.editId ?: return
        viewModelScope.launch {
            state.update { it.copy(busy = true, confirmDelete = false) }
            try {
                plans.delete(id)
                state.update { it.copy(deleted = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
