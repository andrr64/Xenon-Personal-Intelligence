package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.ClassicDebtDraft
import com.andreas.smartmoney.domain.model.DebtUrgency
import com.andreas.smartmoney.domain.model.InstallmentCategory
import com.andreas.smartmoney.domain.model.InstallmentPlanDraft
import com.andreas.smartmoney.domain.model.InstallmentSchedule
import com.andreas.smartmoney.domain.repository.DebtRepository
import com.andreas.smartmoney.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

data class DebtFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    /** True bila membuat kredit cicilan. Jenis tidak bisa diganti saat mengubah hutang. */
    val installment: Boolean = false,
    val title: String = "",
    val description: String = "",
    val creditor: String = "",
    val urgency: DebtUrgency = DebtUrgency.PRIMER,
    val amountDigits: String = "",
    val dueDate: LocalDate = LocalDate.of(1970, 1, 1),
    val category: InstallmentCategory = InstallmentCategory.KREDIT,
    val interestText: String = "",
    val tenorText: String = "",
    val pickingDate: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
) {
    val isEdit: Boolean get() = editId != null
    val interestValid: Boolean get() = interestText.isBlank() || DebtRules.parseInterestBps(interestText) != null
}

/** Perkiraan cicilan untuk pratinjau. Null bila isian belum lengkap atau tidak valid. */
fun DebtFormUi.schedule(): InstallmentSchedule? {
    if (!installment || isEdit) return null
    val principal = MoneyInput.parse(amountDigits) ?: return null
    val bps = DebtRules.parseInterestBps(interestText) ?: return null
    val tenor = tenorText.toIntOrNull() ?: return null
    if (tenor !in 1..DebtRules.MAX_TENOR || principal.minor < tenor) return null
    return DebtRules.schedule(principal, bps, tenor, dueDate)
}

class DebtFormViewModel(
    private val debts: DebtRepository,
    private val clock: AppClock,
    private val debtId: Long?,
    installment: Boolean,
) : ViewModel() {
    private val state = MutableStateFlow(
        DebtFormUi(installment = installment && debtId == null, dueDate = clock.today(), editId = debtId),
    )
    val ui: StateFlow<DebtFormUi> = state.asStateFlow()

    init {
        if (debtId != null) {
            viewModelScope.launch {
                val existing = debts.debt(debtId)
                if (existing != null) {
                    state.update {
                        it.copy(
                            loaded = true,
                            title = existing.title,
                            description = existing.description,
                            creditor = existing.creditor,
                            urgency = existing.urgency,
                            amountDigits = existing.amount.minor.toString(),
                            dueDate = existing.dueDate,
                        )
                    }
                } else {
                    state.update { it.copy(error = userMsg(MsgKey.DEBT_NOT_FOUND).toUiText()) }
                }
            }
        } else {
            state.update { it.copy(loaded = true) }
        }
    }

    fun onTitle(value: String) = state.update { it.copy(title = value) }
    fun onDescription(value: String) = state.update { it.copy(description = value) }
    fun onCreditor(value: String) = state.update { it.copy(creditor = value) }
    fun onUrgency(value: DebtUrgency) = state.update { it.copy(urgency = value) }
    fun onAmount(digits: String) = state.update { it.copy(amountDigits = digits) }
    fun onCategory(value: InstallmentCategory) = state.update { it.copy(category = value) }
    fun onInterest(value: String) = state.update { it.copy(interestText = value) }
    fun onTenor(value: String) = state.update { it.copy(tenorText = value.filter { c -> c.isDigit() }.take(3)) }
    fun setInstallment(value: Boolean) = state.update { if (it.isEdit) it else it.copy(installment = value) }
    fun openDate() = state.update { it.copy(pickingDate = true) }
    fun dismissDate() = state.update { it.copy(pickingDate = false) }
    fun onDate(value: LocalDate) = state.update { it.copy(dueDate = value, pickingDate = false) }

    fun save() {
        val current = state.value
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                val amount = MoneyInput.parse(current.amountDigits) ?: Money.ZERO
                if (current.installment && !current.isEdit) {
                    val bps = DebtRules.parseInterestBps(current.interestText)
                        ?: throw UserMessageException(userMsg(MsgKey.DEBT_INTEREST_INVALID))
                    val tenor = current.tenorText.toIntOrNull()
                        ?: throw UserMessageException(userMsg(MsgKey.DEBT_TENOR_INVALID))
                    debts.createPlan(
                        InstallmentPlanDraft(
                            title = current.title,
                            description = current.description,
                            creditor = current.creditor,
                            category = current.category,
                            urgency = current.urgency,
                            principal = amount,
                            interestBps = bps,
                            tenor = tenor,
                            firstDueDate = current.dueDate,
                        ),
                    )
                } else {
                    debts.saveClassic(
                        id = current.editId,
                        draft = ClassicDebtDraft(
                            title = current.title,
                            description = current.description,
                            creditor = current.creditor,
                            urgency = current.urgency,
                            amount = amount,
                            dueDate = current.dueDate,
                        ),
                    )
                }
                state.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
