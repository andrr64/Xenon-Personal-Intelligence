package com.andreas.xenon.feature.goals

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.core.ui.state.stateInUi
import com.andreas.xenon.domain.model.Goal
import com.andreas.xenon.domain.repository.GoalRepository
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map

class GoalsListViewModel(private val goals: GoalRepository) : ViewModel() {
    /** Null selama data belum terbaca. */
    val items: StateFlow<List<Goal>?> = goals.observe()
        .map<List<Goal>, List<Goal>?> { it }
        .stateInUi(viewModelScope, null)

    /** Foto satu impian untuk baris daftar. Dibaca per baris, jadi daftar tidak memuat semua foto sekaligus. */
    suspend fun photoOf(goalId: Long): ByteArray? = goals.photo(goalId)
}
