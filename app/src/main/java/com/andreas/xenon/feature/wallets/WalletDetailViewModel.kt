package com.andreas.xenon.feature.wallets

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.state.UiEvent
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.StatRow
import com.andreas.xenon.domain.model.TransactionItem
import com.andreas.xenon.domain.model.TransactionRecord
import com.andreas.xenon.domain.model.TxFilter
import com.andreas.xenon.domain.model.WalletWithBalance
import com.andreas.xenon.domain.repository.TransactionRepository
import com.andreas.xenon.domain.repository.WalletRepository
import com.andreas.xenon.domain.usecase.transaction.MonthFlow
import com.andreas.xenon.domain.usecase.transaction.Stats
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class WalletDetailViewModel(
    private val wallets: WalletRepository,
    private val transactions: TransactionRepository,
    private val clock: AppClock,
    private val walletId: Long,
) : ViewModel() {
    data class Ui(
        val wallet: WalletWithBalance? = null,
        val income: Money = Money.ZERO,
        val expense: Money = Money.ZERO,
        val transactions: List<TransactionItem> = emptyList(),
        /** Pemasukan dan pengeluaran wallet ini per bulan, 12 bulan terakhir. */
        val monthly: List<MonthFlow> = emptyList(),
        val loaded: Boolean = false,
        val archived: Boolean = false,
    )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()
    private val _archived = MutableStateFlow(false)

    val ui: StateFlow<Ui> = combine(
        wallets.observeWallet(walletId),
        transactions.observeList(TxFilter(walletId = walletId)),
        _archived,
    ) { wallet, items, archived ->
        val totals = Stats.walletTotals(items, walletId)
        val zone = Periods.zone()
        val rows = items.filter { it.walletId == walletId }.map { it.toStatRow() }
        Ui(
            wallet = wallet,
            income = totals.income,
            expense = totals.expense,
            transactions = items,
            monthly = Stats.recentMonths(rows, clock.today(zone), zone),
            loaded = true,
            archived = archived,
        )
    }.stateInUi(viewModelScope, Ui())

    private fun TransactionItem.toStatRow() = StatRow(
        type = type,
        amount = amount,
        occurredAt = occurredAt,
        categoryId = categoryId,
        categoryName = categoryName,
        iconKey = iconKey,
        colorHex = colorHex,
    )

    fun archive() {
        viewModelScope.launch {
            try {
                wallets.archive(walletId)
                _archived.value = true
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.toUiText()))
            }
        }
    }

    /** Hapus dengan undo: snackbar menawarkan "Urungkan" (dokumen 05 §5). */
    fun delete(id: Long) {
        viewModelScope.launch {
            try {
                val record = transactions.delete(id)
                _events.emit(UiEvent(uiText(R.string.wallet_snack_tx_deleted), undo = record))
            } catch (e: UserMessageException) {
                _events.emit(UiEvent(e.toUiText()))
            }
        }
    }

    fun undo(record: TransactionRecord) {
        viewModelScope.launch {
            transactions.restore(record)
        }
    }
}
