package com.andreas.xenon.feature.future

import androidx.compose.runtime.getValue
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.domain.model.IncomePlanDraft
import com.andreas.xenon.domain.repository.IncomePlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import java.time.YearMonth

class IncomePlanFormViewModel(
    private val plans: IncomePlanRepository,
    clock: AppClock,
    private val planId: Long?,
) : ViewModel() {
    private val current = YearMonth.from(clock.today())

    /** Rentang bulan yang bisa dipilih: dari bulan ini sampai 5 tahun ke depan. */
    val firstMonth: YearMonth = current
    val lastMonth: YearMonth = current.plusMonths(Periods.PICKER_HORIZON_MONTHS)

    private val state = MutableStateFlow(
        IncomeFormUi(editId = planId, start = current, end = current.plusMonths(11)),
    )
    val ui: StateFlow<IncomeFormUi> = state.asStateFlow()

    init {
        if (planId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = plans.get(planId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(MsgKey.INCOME_NOT_FOUND).toUiText()) }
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
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                plans.save(
                    id = current.editId,
                    draft = IncomePlanDraft(
                        label = current.label,
                        amount = MoneyInput.parse(current.amountDigits) ?: Money.ZERO,
                        startMonth = current.start,
                        endMonth = current.end,
                        inactiveMonths = current.inactive,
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
        val current = state.value
        val id = current.editId ?: return
        if (current.busy || current.saved) return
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
