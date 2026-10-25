package com.andreas.smartmoney.feature.wallets

import com.andreas.smartmoney.core.ui.state.UiEvent
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.repository.WalletRepository
import com.andreas.smartmoney.domain.repository.TransactionRepository
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.domain.model.TransactionItem
import com.andreas.smartmoney.domain.model.TransactionRecord
import com.andreas.smartmoney.domain.model.TxFilter
import com.andreas.smartmoney.domain.model.WalletWithBalance
import com.andreas.smartmoney.domain.usecase.Stats
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import com.andreas.smartmoney.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch

class WalletDetailViewModel(
    private val wallets: WalletRepository,
    private val transactions: TransactionRepository,
    private val walletId: Long,
) : ViewModel() {
    data class Ui(
        val wallet: WalletWithBalance? = null,
        val income: Money = Money.ZERO,
        val expense: Money = Money.ZERO,
        val transactions: List<TransactionItem> = emptyList(),
        val loaded: Boolean = false,
    )

    private val _events = MutableSharedFlow<UiEvent>(extraBufferCapacity = 4)
    val events: SharedFlow<UiEvent> = _events.asSharedFlow()

    val ui: StateFlow<Ui> = combine(
        wallets.observeWallet(walletId),
        transactions.observeList(TxFilter(walletId = walletId)),
    ) { wallet, items ->
        val totals = Stats.walletTotals(items, walletId)
        Ui(
            wallet = wallet,
            income = totals.income,
            expense = totals.expense,
            transactions = items,
            loaded = true,
        )
    }.stateInUi(viewModelScope, Ui())

    fun archive() {
        viewModelScope.launch {
            try {
                wallets.archive(walletId)
                _events.emit(UiEvent(uiText(R.string.wallet_snack_archived)))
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
