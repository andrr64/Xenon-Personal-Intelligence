package com.andreas.xenon.feature.limits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.state.launchMutation
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.SpendLimitDraft
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.repository.CategoryRepository
import com.andreas.xenon.domain.repository.SpendLimitRepository
import com.andreas.xenon.domain.usecase.SpendLimitRules
import java.time.LocalDate
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SpendLimitFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    val categories: List<Category> = emptyList(),
    val categoryId: Long? = null,
    val amountDigits: String = "",
    val period: SpendLimitPeriod = SpendLimitPeriod.MONTHLY,
    val anchorDay: Int = 1,
    val today: LocalDate = LocalDate.now(Periods.zone()),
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
    private val categories: CategoryRepository,
    private val limitId: Long?,
    private val clock: AppClock,
) : ViewModel() {
    private val state = MutableStateFlow(
        SpendLimitFormUi(
            editId = limitId,
            today = clock.today(Periods.zone()),
        ),
    )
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
                            anchorDay = existing.anchorDay ?: it.today.dayOfMonth,
                        )
                    }
                }
            }
        }
    }

    fun onCategory(id: Long) = state.update { it.copy(categoryId = id) }
    fun onAmount(digits: String) = state.update { it.copy(amountDigits = digits) }
    fun onPeriod(value: SpendLimitPeriod) = state.update { current ->
        val day = if (value == SpendLimitPeriod.CUSTOM_DATE && current.period != SpendLimitPeriod.CUSTOM_DATE) {
            current.anchorDay.coerceIn(SpendLimitRules.MIN_ANCHOR_DAY, SpendLimitRules.MAX_ANCHOR_DAY)
        } else {
            current.anchorDay
        }
        current.copy(period = value, anchorDay = day)
    }

    fun onAnchorDay(day: Int) = state.update {
        it.copy(anchorDay = day.coerceIn(SpendLimitRules.MIN_ANCHOR_DAY, SpendLimitRules.MAX_ANCHOR_DAY))
    }

    fun askDelete(value: Boolean) = state.update { it.copy(confirmDelete = value) }

    fun createCategory(
        name: String,
        kind: CategoryKind,
        iconKey: String,
        colorHex: String?,
        onDone: () -> Unit,
    ) {
        viewModelScope.launch {
            try {
                val newId = categories.create(name, kind, iconKey, colorHex)
                val refreshed = categories.observe(CategoryKind.EXPENSE).first()
                state.update { current ->
                    current.copy(
                        categories = refreshed,
                        categoryId = if (kind == CategoryKind.EXPENSE) newId else current.categoryId,
                        error = null,
                    )
                }
                onDone()
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            }
        }
    }

    fun save() {
        val form = state.value
        if (form.busy || form.saved) return
        val draft = SpendLimitDraft(
            categoryId = form.categoryId,
            amount = MoneyInput.parseOrZero(form.amountDigits),
            period = form.period,
            anchorDay = if (form.period == SpendLimitPeriod.CUSTOM_DATE) form.anchorDay else null,
        )
        launchMutation(
            state = state,
            onStart = { it.copy(busy = true, error = null) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            limits.save(id = form.editId, draft = draft)
            state.update { it.copy(busy = false, saved = true) }
        }
    }

    fun delete() {
        val form = state.value
        val id = form.editId ?: return
        if (form.busy || form.deleted) return
        launchMutation(
            state = state,
            onStart = { it.copy(busy = true, confirmDelete = false) },
            onFailure = { s, err -> s.copy(busy = false, error = err) },
        ) {
            limits.delete(id)
            state.update { it.copy(busy = false, deleted = true) }
        }
    }
}
