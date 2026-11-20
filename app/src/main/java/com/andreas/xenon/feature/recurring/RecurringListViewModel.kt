package com.andreas.xenon.feature.recurring

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.RecurringBill
import com.andreas.xenon.domain.model.RecurringRule
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.repository.RecurringRepository
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class RecurringListViewModel(
    private val recurring: RecurringRepository,
    private val clock: AppClock,
) : ViewModel() {
    /** Null selama data belum terbaca. */
    val rules: StateFlow<List<RecurringRule>?> = recurring.observe()
        .map<List<RecurringRule>, List<RecurringRule>?> { it }
        .stateInUi(viewModelScope, null)

    /** Tagihan yang sudah jatuh tempo dan belum dibayar. Berubah otomatis saat ada pembayaran. */
    val bills: StateFlow<List<RecurringBill>> = recurring.observePending(clock.today())
        .stateInUi(viewModelScope, emptyList())

    val messages = MutableSharedFlow<UiText>(extraBufferCapacity = 4)

    fun nowMillis(): Long = clock.nowMillis()

    /**
     * Membayar satu tagihan: membuatnya menjadi transaksi pada waktu [occurredAt] yang dipilih pengguna. Galat
     * (misalnya dompet diarsipkan) ditampilkan.
     */
    fun pay(bill: RecurringBill, occurredAt: Long) {
        viewModelScope.launch {
            try {
                recurring.pay(bill.rule.id, bill.period, occurredAt)
                val message = if (bill.rule.type == TxType.INCOME) R.string.recurring_received_message else R.string.recurring_paid_message
                messages.emit(uiText(message))
            } catch (e: UserMessageException) {
                messages.emit(e.toUiText())
            }
        }
    }
}
