package com.andreas.smartmoney.feature.future

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.ExpensePlanDraft
import com.andreas.smartmoney.domain.repository.ExpensePlanRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

data class ExpenseFormUi(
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

class ExpensePlanFormViewModel(
    private val plans: ExpensePlanRepository,
    clock: AppClock,
    private val planId: Long?,
) : ViewModel() {
    private val currentMonth = YearMonth.from(clock.today())

    /** Bulan yang bisa dipilih: 12 bulan ke belakang sampai 5 tahun ke depan. */
    val months: List<YearMonth> = (-12..60).map { currentMonth.plusMonths(it.toLong()) }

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

/** Form rencana pengeluaran: nama, perkiraan per bulan, rentang bulan, dan bulan yang dinonaktifkan (dokumen 09 §2.3b). */
@Composable
fun ExpensePlanFormScreen(
    vm: ExpensePlanFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.expense_form_edit_title else R.string.expense_form_new_title),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.expense_form_delete),
                    onClick = { vm.askDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(
                    text = stringResource(R.string.common_save),
                    onClick = vm::save,
                    loading = ui.busy,
                    enabled = ui.loaded,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            AppCard {
                AppTextField(
                    value = ui.label,
                    onValueChange = vm::onLabel,
                    label = stringResource(R.string.expense_form_label),
                    placeholder = stringResource(R.string.expense_form_label_placeholder),
                )
                MoneyField(
                    label = stringResource(R.string.expense_form_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                )
                Dropdown(
                    label = stringResource(R.string.expense_form_start),
                    items = vm.months,
                    selected = ui.start,
                    itemLabel = { it.label() },
                    onSelect = vm::onStart,
                )
                Dropdown(
                    label = stringResource(R.string.expense_form_end),
                    items = vm.months,
                    selected = ui.end,
                    itemLabel = { it.label() },
                    onSelect = vm::onEnd,
                )
            }
            PlanMonthToggles(
                months = monthRange(ui.start, ui.end),
                inactive = ui.inactive,
                onToggle = vm::onToggleMonth,
            )
            InfoNote(stringResource(R.string.expense_form_note))
            if (ui.end.isBefore(ui.start)) {
                InfoNote(stringResource(R.string.expense_form_months_hint), kind = NoteKind.Warning)
            }
        }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.expense_form_delete_title),
            text = stringResource(R.string.expense_form_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
