package com.andreas.xenon.feature.limits

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.time.AppClock
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.domain.model.SpendLimitStatus
import com.andreas.xenon.domain.repository.SpendLimitRepository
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
