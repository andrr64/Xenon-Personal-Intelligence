package com.andreas.smartmoney.feature.limits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.time.AppClock
import com.andreas.smartmoney.core.ui.state.stateInUi
import com.andreas.smartmoney.domain.model.SpendLimitStatus
import com.andreas.smartmoney.domain.repository.SpendLimitRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

class SpendLimitsListViewModel(
    limits: SpendLimitRepository,
    clock: AppClock,
) : ViewModel() {
    /** Null selama data belum terbaca. */
    val statuses: StateFlow<List<SpendLimitStatus>?> = limits.observeStatuses(clock.today())
        .map<List<SpendLimitStatus>, List<SpendLimitStatus>?> { it }
        .stateInUi(viewModelScope, null)
}
