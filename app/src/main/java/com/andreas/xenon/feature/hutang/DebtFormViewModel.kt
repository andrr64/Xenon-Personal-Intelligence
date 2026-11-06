package com.andreas.xenon.feature.hutang

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.domain.model.ClassicDebtDraft
import com.andreas.xenon.domain.model.DebtEditDraft
import com.andreas.xenon.domain.model.DebtUrgency
import com.andreas.xenon.domain.model.InstallmentCategory
import com.andreas.xenon.domain.model.InstallmentPlanDraft
import com.andreas.xenon.domain.model.InstallmentSchedule
import com.andreas.xenon.domain.repository.DebtRepository
import com.andreas.xenon.domain.usecase.DebtJsonImport
import com.andreas.xenon.domain.usecase.DebtRules
import kotlinx.coroutines.flow.MutableStateFlow
import com.andreas.xenon.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDate

/** Cara mengisi bunga: langsung persen per bulan, atau dihitung dari cicilan per bulan. */
enum class InterestMode { PERCENT, INSTALLMENT }

/** Cara mengisi hutang baru: form biasa, atau JSON hasil AI. Tidak berlaku saat mengubah hutang. */
enum class DebtInputMode { FORM, JSON }

/** Galat impor JSON untuk ditampilkan. [index] null bila galat ada di JSON secara keseluruhan. */
data class JsonProblem(val index: Int?, val text: UiText)

data class DebtFormUi(
    val loaded: Boolean = false,
    val editId: Long? = null,
    /** True bila membuat kredit cicilan. Jenis tidak bisa diganti saat mengubah hutang. */
    val installment: Boolean = false,
    /** True bila yang diubah adalah satu cicilan. Jumlah dan jatuh tempo mengikuti jadwal, bukan diubah langsung. */
    val editingInstallment: Boolean = false,
    /** Isian yang boleh diubah. Saat membuat hutang, semuanya boleh. */
    val editable: DebtRules.EditableFields = DebtRules.CREATE_FIELDS,
    val title: String = "",
    val description: String = "",
    val creditor: String = "",
    val urgency: DebtUrgency = DebtUrgency.PRIMER,
    val amountDigits: String = "",
    val dueDate: LocalDate = LocalDate.of(1970, 1, 1),
    val category: InstallmentCategory = InstallmentCategory.KREDIT,
    val interestMode: InterestMode = InterestMode.PERCENT,
    val interestText: String = "",
    /** Cicilan per bulan, hanya dipakai pada mode [InterestMode.INSTALLMENT]. */
    val installmentDigits: String = "",
    val tenorText: String = "",
    /** Jumlah cicilan pertama yang sudah lunas saat input. Kosong berarti 0. */
    val paidCountText: String = "",
    /** Hutang sekali bayar yang dicatat sudah lunas saat input. */
    val alreadyPaid: Boolean = false,
    val pickingDate: Boolean = false,
    val busy: Boolean = false,
    val error: UiText? = null,
    val saved: Boolean = false,
    val inputMode: DebtInputMode = DebtInputMode.FORM,
    /** Tanggal hari ini, dipakai prompt JSON agar AI bisa menghitung tanggal relatif. */
    val today: LocalDate = LocalDate.of(1970, 1, 1),
    val jsonText: String = "",
    val jsonItems: List<DebtJsonImport.Item> = emptyList(),
    val jsonProblems: List<JsonProblem> = emptyList(),
) {
    val isEdit: Boolean get() = editId != null
    val interestValid: Boolean get() =
        interestMode == InterestMode.INSTALLMENT ||
            interestText.isBlank() ||
            DebtRules.parseInterestBps(interestText) != null
}

/** Persen bunga per bulan yang berlaku dari isian, dalam basis poin. Null bila belum valid. */
fun DebtFormUi.monthlyBps(principal: Money, tenor: Int): Int? = when (interestMode) {
    InterestMode.PERCENT -> DebtRules.parseInterestBps(interestText)
    InterestMode.INSTALLMENT -> MoneyInput.parse(installmentDigits)
        ?.let { DebtRules.monthlyBpsFromInstallment(principal, tenor, it) }
}

/** Persen bunga per bulan dari isian form, untuk ditampilkan. Null bila pokok atau jangka waktu belum lengkap. */
fun DebtFormUi.effectiveBps(): Int? {
    val principal = MoneyInput.parse(amountDigits) ?: return null
    val tenor = tenorText.toIntOrNull() ?: return null
    return monthlyBps(principal, tenor)
}

/** Perkiraan cicilan untuk pratinjau. Null bila isian belum lengkap atau tidak valid. */
fun DebtFormUi.schedule(): InstallmentSchedule? {
    if (!installment || isEdit) return null
    val principal = MoneyInput.parse(amountDigits) ?: return null
    val tenor = tenorText.toIntOrNull() ?: return null
    if (tenor !in 1..DebtRules.MAX_TENOR || principal.minor < tenor) return null
    val bps = monthlyBps(principal, tenor) ?: return null
    return DebtRules.schedule(principal, bps, tenor, dueDate)
}

class DebtFormViewModel(
    private val debts: DebtRepository,
    private val clock: AppClock,
    private val debtId: Long?,
    installment: Boolean,
) : ViewModel() {
    private val state = MutableStateFlow(
        DebtFormUi(
            installment = installment && debtId == null,
            dueDate = clock.today(),
            editId = debtId,
            today = clock.today(),
        ),
    )
    val ui: StateFlow<DebtFormUi> = state.asStateFlow()

    /**
     * Kreditur yang pernah dipakai, untuk saran di field kreditur. Cicilan satu kredit membawa kreditur yang sama,
     * jadi yang dihitung hanya hutang sekali bayar dan induk cicilan.
     */
    val creditors: StateFlow<List<String>> = combine(debts.observeDebts(), debts.observePlans()) { rows, plans ->
        DebtRules.creditorSuggestions(rows.filter { !it.isInstallment }.map { it.creditor } + plans.map { it.creditor })
    }.stateInUi(viewModelScope, emptyList())

    init {
        if (debtId != null) {
            viewModelScope.launch {
                val existing = debts.debt(debtId)
                if (existing != null) {
                    // Satu cicilan pun yang lunas sudah berarti ada pembayaran, untuk seluruh kredit.
                    val siblings = existing.planId?.let { debts.installments(it) } ?: listOf(existing)
                    val hasPayment = existing.isPaid || siblings.any { it.settled > Money.ZERO }
                    val editable = DebtRules.editableFields(hasPayment = hasPayment, isInstallment = existing.isInstallment)
                    val planCategory = existing.planId?.let { debts.plan(it)?.category }
                    state.update {
                        it.copy(
                            loaded = true,
                            editingInstallment = existing.isInstallment,
                            editable = editable,
                            title = existing.title,
                            description = existing.description,
                            creditor = existing.creditor,
                            urgency = existing.urgency,
                            amountDigits = existing.amount.minor.toString(),
                            dueDate = existing.dueDate,
                            category = planCategory ?: it.category,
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
    fun onInterestMode(value: InterestMode) = state.update { it.copy(interestMode = value) }
    fun onInterest(value: String) = state.update { it.copy(interestText = value) }
    fun onInstallmentDigits(digits: String) = state.update { it.copy(installmentDigits = digits) }
    fun onTenor(value: String) = state.update { it.copy(tenorText = value.filter { c -> c.isDigit() }.take(3)) }
    fun onPaidCount(value: String) = state.update { it.copy(paidCountText = value.filter { c -> c.isDigit() }.take(3)) }
    fun onAlreadyPaid(value: Boolean) = state.update { it.copy(alreadyPaid = value) }
    fun setInstallment(value: Boolean) = state.update { if (it.isEdit) it else it.copy(installment = value) }
    fun openDate() = state.update { it.copy(pickingDate = true) }
    fun dismissDate() = state.update { it.copy(pickingDate = false) }
    fun onDate(value: LocalDate) = state.update { it.copy(dueDate = value, pickingDate = false) }
    fun onInputMode(value: DebtInputMode) = state.update { it.copy(inputMode = value, error = null) }

    /** Memeriksa JSON setiap kali berubah, supaya pratinjau dan galat langsung terlihat. */
    fun onJsonText(value: String) = state.update { current ->
        if (value.isBlank()) {
            current.copy(jsonText = value, jsonItems = emptyList(), jsonProblems = emptyList())
        } else {
            when (val result = DebtJsonImport.parse(value)) {
                is DebtJsonImport.ParseResult.Ok -> current.copy(
                    jsonText = value,
                    jsonItems = result.items,
                    jsonProblems = emptyList(),
                )
                is DebtJsonImport.ParseResult.Invalid -> current.copy(
                    jsonText = value,
                    jsonItems = emptyList(),
                    jsonProblems = result.problems.map { JsonProblem(it.index, it.msg.toUiText()) },
                )
            }
        }
    }

    private fun saveJson(current: DebtFormUi) {
        if (current.jsonItems.isEmpty() || current.busy || current.saved) return
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                debts.importDebts(
                    classic = current.jsonItems.filterIsInstance<DebtJsonImport.Item.Classic>().map { it.draft },
                    plans = current.jsonItems.filterIsInstance<DebtJsonImport.Item.Plan>().map { it.draft },
                )
                state.update { it.copy(saved = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }

    fun save() {
        val current = state.value
        if (current.busy || current.saved) return
        if (current.inputMode == DebtInputMode.JSON) {
            saveJson(current)
            return
        }
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                val amount = MoneyInput.parse(current.amountDigits) ?: Money.ZERO
                val editId = current.editId
                if (editId != null) {
                    // Hanya teks yang disimpan, kecuali tanggal jatuh tempo untuk hutang satuan yang belum dilunasi.
                    debts.updateDebt(
                        editId,
                        DebtEditDraft(
                            title = current.title,
                            description = current.description,
                            creditor = current.creditor,
                            category = if (current.editingInstallment) current.category else null,
                            dueDate = if (!current.editingInstallment && current.editable.dueDate) current.dueDate else null,
                        ),
                    )
                } else if (current.installment) {
                    val tenor = current.tenorText.toIntOrNull()
                        ?: throw UserMessageException(userMsg(MsgKey.DEBT_TENOR_INVALID))
                    if (tenor !in 1..DebtRules.MAX_TENOR) throw UserMessageException(userMsg(MsgKey.DEBT_TENOR_INVALID))
                    val bps = current.monthlyBps(amount, tenor)
                        ?: throw UserMessageException(
                            userMsg(
                                if (current.interestMode == InterestMode.INSTALLMENT) {
                                    MsgKey.DEBT_INSTALLMENT_INVALID
                                } else {
                                    MsgKey.DEBT_INTEREST_INVALID
                                },
                            ),
                        )
                    val paidCount = if (current.paidCountText.isBlank()) {
                        0
                    } else {
                        current.paidCountText.toIntOrNull()
                            ?: throw UserMessageException(userMsg(MsgKey.DEBT_PAID_COUNT_INVALID))
                    }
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
                            paidCount = paidCount,
                        ),
                    )
                } else {
                    debts.createClassic(
                        ClassicDebtDraft(
                            title = current.title,
                            description = current.description,
                            creditor = current.creditor,
                            urgency = current.urgency,
                            amount = amount,
                            dueDate = current.dueDate,
                            alreadyPaid = current.alreadyPaid,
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
