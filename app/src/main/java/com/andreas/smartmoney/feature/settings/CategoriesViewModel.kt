package com.andreas.smartmoney.feature.settings

import androidx.compose.material.icons.rounded.Category
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.domain.usecase.CategoryRules
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import com.andreas.smartmoney.core.ui.state.stateInUi
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.launch

class CategoriesViewModel(private val repository: CategoryRepository) : ViewModel() {
    val categories: StateFlow<List<Category>> = repository.observe(null)
        .stateInUi(viewModelScope, emptyList())

    private val _pending = MutableStateFlow<PendingCategoryDelete?>(null)
    val pending: StateFlow<PendingCategoryDelete?> = _pending

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    fun save(id: Long?, name: String, kind: CategoryKind, iconKey: String, colorHex: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                if (id == null) repository.create(name, kind, iconKey, colorHex)
                else repository.update(id, name, iconKey, colorHex)
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun setArchived(category: Category, archived: Boolean) {
        viewModelScope.launch { repository.setArchived(category.id, archived) }
    }

    fun requestDelete(category: Category) {
        viewModelScope.launch {
            val used = repository.usageCount(category.id)
            val targets = CategoryRules.transferTargets(category, repository.all())
            _pending.value = PendingCategoryDelete(category, used, targets)
        }
    }

    fun confirmDelete(moveTo: Long?) {
        val pending = _pending.value ?: return
        viewModelScope.launch {
            try {
                repository.delete(pending.category.id, moveTo)
                _pending.value = null
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun cancelDelete() {
        _pending.value = null
    }
}
