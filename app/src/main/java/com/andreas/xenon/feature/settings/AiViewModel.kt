package com.andreas.xenon.feature.settings

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.xenon.R
import com.andreas.xenon.domain.repository.AiRepository
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.AiConfig
import com.andreas.xenon.domain.model.AiCredential
import com.andreas.xenon.domain.model.AiProviderId
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@OptIn(kotlinx.coroutines.ExperimentalCoroutinesApi::class)
class AiViewModel(private val ai: AiRepository) : ViewModel() {
    data class Ui(
        val provider: AiProviderId = AiProviderId.OPENAI,
        val model: String = "",
        val modelOptions: List<String> = emptyList(),
        val credentials: List<AiCredential> = emptyList(),
        val busyIds: Set<Long> = emptySet(),
        val poolBusy: Boolean = false,
        val loadingModels: Boolean = false,
        val pendingProvider: AiProviderId? = null,
    )

    private val _ui = MutableStateFlow(Ui())
    val ui: kotlinx.coroutines.flow.StateFlow<Ui> = _ui

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 8)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    init {
        viewModelScope.launch {
            ai.observeConfig().collect { config: AiConfig ->
                _ui.update { it.copy(provider = config.activeProvider, model = config.model.orEmpty()) }
            }
        }
        viewModelScope.launch {
            ai.observeConfig()
                .map { it.activeProvider }
                .distinctUntilChanged()
                .flatMapLatest { ai.observeCredentials(it) }
                .collect { list -> _ui.update { it.copy(credentials = list) } }
        }
    }

    fun requestProvider(provider: AiProviderId) {
        if (provider == _ui.value.provider) return
        _ui.update { it.copy(pendingProvider = provider) }
    }

    fun confirmProvider() {
        val target = _ui.value.pendingProvider ?: return
        _ui.update { it.copy(pendingProvider = null, modelOptions = emptyList()) }
        viewModelScope.launch { ai.setActiveProvider(target) }
    }

    fun cancelProvider() = _ui.update { it.copy(pendingProvider = null) }

    fun saveModel(model: String) {
        viewModelScope.launch {
            ai.setModel(_ui.value.provider, model)
            _message.emit(SettingsMessage(uiText(R.string.ai_msg_model_saved)))
        }
    }

    fun loadModels() {
        val first = _ui.value.credentials.firstOrNull { it.enabled }
        if (first == null) {
            emit(uiText(R.string.ai_msg_add_key_first))
            return
        }
        _ui.update { it.copy(loadingModels = true) }
        viewModelScope.launch {
            try {
                val models = ai.listModels(_ui.value.provider, first.apiKey, first.baseUrl)
                _ui.update { it.copy(modelOptions = models, loadingModels = false) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(loadingModels = false) }
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun delete(id: Long) {
        viewModelScope.launch { ai.deleteCredential(id) }
    }

    fun setEnabled(id: Long, enabled: Boolean) {
        viewModelScope.launch { ai.setEnabled(id, enabled) }
    }

    fun move(id: Long, up: Boolean) {
        viewModelScope.launch { ai.move(id, up) }
    }

    fun test(id: Long) {
        _ui.update { it.copy(busyIds = it.busyIds + id) }
        viewModelScope.launch {
            try {
                val result = ai.testCredential(id)
                _message.emit(SettingsMessage(result.message.toUiText()))
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            } finally {
                _ui.update { it.copy(busyIds = it.busyIds - id) }
            }
        }
    }

    fun testAll() {
        val ids = _ui.value.credentials.map { it.id }
        viewModelScope.launch {
            for (id in ids) {
                _ui.update { it.copy(busyIds = it.busyIds + id) }
                val text: UiText = try {
                    ai.testCredential(id).message.toUiText()
                } catch (e: UserMessageException) {
                    e.toUiText()
                }
                _ui.update { it.copy(busyIds = it.busyIds - id) }
                _message.emit(SettingsMessage(text))
            }
        }
    }

    /** Uji pool: failover berjalan, dan hasilnya menunjukkan key mana yang dipakai. */
    fun poolCheck() {
        _ui.update { it.copy(poolBusy = true) }
        viewModelScope.launch {
            try {
                _message.emit(SettingsMessage(ai.poolCheck().message.toUiText()))
            } finally {
                _ui.update { it.copy(poolBusy = false) }
            }
        }
    }

    private fun emit(text: UiText) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }
}
