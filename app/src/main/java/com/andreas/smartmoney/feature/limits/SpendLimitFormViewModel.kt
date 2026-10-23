package com.andreas.smartmoney.feature.limits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.SpendLimitDraft
import com.andreas.smartmoney.domain.model.SpendLimitPeriod
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.SpendLimitRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpendLimitFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val categories: List<Category> = emptyList(),
    val categoryId: Long? = null,
    val amountDigits: String = "",
    val period: SpendLimitPeriod = SpendLimitPeriod.MONTHLY,
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val deleted: Boolean = false,
    val confirmDelete: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
}

class SpendLimitFormViewModel(
    private val limits: SpendLimitRepository,
    categories: CategoryRepository,
    private val limitId: Long?,
) : ViewModel() {
    private val state = MutableStateFlow(SpendLimitFormUi(editId = limitId))
    val ui: StateFlow<SpendLimitFormUi> = state.asStateFlow()

    init {
        viewModelScope.launch {
            categories.observe(CategoryKind.EXPENSE).collect { list ->
                state.update { it.copy(categories = list) }
            }
        }
        if (limitId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = limits.get(limitId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(MsgKey.SPEND_LIMIT_NOT_FOUND).toUiText()) }
                } else {
                    state.update {
                        it.copy(
                            loaded = true,
                            categoryId = existing.categoryId,
                            amountDigits = existing.amount.minor.toString(),
                            period = existing.period,
                        )
                    }
                }
            }
        }
    }

    fun onCategory(id: Long) = state.update { it.copy(categoryId = id) }
    fun onAmount(digits: String) = state.update { it.copy(amountDigits = digits) }
    fun onPeriod(value: SpendLimitPeriod) = state.update { it.copy(period = value) }
    fun askDelete(value: Boolean) = state.update { it.copy(confirmDelete = value) }

    fun save() {
        val form = state.value
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                limits.save(
                    id = form.editId,
                    draft = SpendLimitDraft(
                        categoryId = form.categoryId,
                        amount = MoneyInput.parse(form.amountDigits) ?: Money.ZERO,
                        period = form.period,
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
                limits.delete(id)
                state.update { it.copy(deleted = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
