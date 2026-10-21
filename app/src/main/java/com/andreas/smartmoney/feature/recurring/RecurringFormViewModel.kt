package com.andreas.smartmoney.feature.recurring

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
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.model.RecurringDraft
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.domain.repository.WalletRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.YearMonth

class RecurringFormViewModel(
    private val recurring: RecurringRepository,
    wallets: WalletRepository,
    private val categories: CategoryRepository,
    private val clock: AppClock,
    private val ruleId: Long?,
) : ViewModel() {
    private val today = clock.today()

    /** Rentang bulan yang bisa dipilih: dari bulan ini sampai 5 tahun ke depan, sama dengan rencana Future. */
    val firstMonth: YearMonth = YearMonth.from(today)
    val lastMonth: YearMonth = firstMonth.plusMonths(Periods.PICKER_HORIZON_MONTHS)

    private val state = MutableStateFlow(
        RecurringFormUi(
            start = YearMonth.from(today),
            end = YearMonth.from(today).plusMonths(11),
            day = today.dayOfMonth,
        ),
    )
    val ui: StateFlow<RecurringFormUi> = state.asStateFlow()

    init {
        viewModelScope.launch {
            wallets.observeWallets().collect { list ->
                val active = list.map { it.wallet }.filter { !it.isArchived }
                state.update { s -> s.copy(wallets = active, walletId = s.walletId ?: active.firstOrNull()?.id) }
            }
        }
        viewModelScope.launch {
            state.map { it.type }
                .distinctUntilChanged()
                .flatMapLatest { type ->
                    categories.observe(if (type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE)
                }
                .collect { list -> state.update { it.copy(categories = list.filter { c -> !c.isArchived }) } }
        }
        if (ruleId == null) {
            state.update { it.copy(loaded = true) }
        } else {
            viewModelScope.launch {
                val existing = recurring.get(ruleId)
                if (existing == null) {
                    state.update { it.copy(error = userMsg(MsgKey.RECURRING_NOT_FOUND).toUiText()) }
                } else {
                    state.update {
                        it.copy(
                            loaded = true,
                            editId = existing.id,
                            type = existing.type,
                            title = existing.title,
                            amountDigits = existing.amount.minor.toString(),
                            walletId = existing.walletId,
                            categoryId = existing.categoryId,
                            start = existing.startMonth,
                            end = existing.endMonth,
                            day = existing.dayOfMonth,
                        )
                    }
                }
            }
        }
    }

    /** Ganti jenis mengosongkan kategori, karena kategori pemasukan dan pengeluaran tidak bisa dipakai bersama. */
    fun onType(type: TxType) = state.update { it.copy(type = type, categoryId = null, error = null) }
    fun onTitle(value: String) = state.update { it.copy(title = value, error = null) }
    fun onAmount(digits: String) = state.update { it.copy(amountDigits = digits, error = null) }
    fun onWallet(id: Long) = state.update { it.copy(walletId = id, error = null) }
    fun onCategory(id: Long) = state.update { it.copy(categoryId = id, error = null) }
    fun onStart(month: YearMonth) = state.update { it.copy(start = month, error = null) }
    fun onEnd(month: YearMonth) = state.update { it.copy(end = month, error = null) }
    fun onDay(day: Int) = state.update { it.copy(day = day, error = null) }
    fun askDelete(value: Boolean) = state.update { it.copy(confirmDelete = value) }

    fun save() {
        val current = state.value
        val walletId = current.walletId
        if (walletId == null) {
            state.update { it.copy(error = userMsg(MsgKey.WALLET_NOT_FOUND).toUiText()) }
            return
        }
        viewModelScope.launch {
            state.update { it.copy(busy = true, error = null) }
            try {
                val draft = RecurringDraft(
                    type = current.type,
                    title = current.title,
                    amount = MoneyInput.parse(current.amountDigits) ?: Money.ZERO,
                    walletId = walletId,
                    categoryId = current.categoryId,
                    startMonth = current.start,
                    endMonth = current.end,
                    dayOfMonth = current.day,
                )
                recurring.save(current.editId, draft)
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
                recurring.delete(id)
                state.update { it.copy(deleted = true) }
            } catch (e: UserMessageException) {
                state.update { it.copy(error = e.toUiText()) }
            } finally {
                state.update { it.copy(busy = false) }
            }
        }
    }
}
