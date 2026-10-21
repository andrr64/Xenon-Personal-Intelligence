package com.andreas.smartmoney.feature.recurring

import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.domain.model.RecurringBill
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import com.andreas.smartmoney.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class RecurringListViewModel(
    private val recurring: RecurringRepository,
    clock: AppClock,
) : ViewModel() {
    /** Null selama data belum terbaca. */
    val rules: StateFlow<List<RecurringRule>?> = recurring.observe()
        .map<List<RecurringRule>, List<RecurringRule>?> { it }
        .stateInUi(viewModelScope, null)

    /** Tagihan yang sudah jatuh tempo dan belum dibayar. Berubah otomatis saat ada pembayaran. */
    val bills: StateFlow<List<RecurringBill>> = recurring.observePending(clock.today())
        .stateInUi(viewModelScope, emptyList())

    val messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    /** Membayar satu tagihan: membuatnya menjadi transaksi. Galat (misalnya dompet diarsipkan) ditampilkan. */
    fun pay(bill: RecurringBill) {
        viewModelScope.launch {
            try {
                recurring.pay(bill.rule.id, bill.period)
                messages.emit(uiText(R.string.recurring_paid_message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            }
        }
    }
}
