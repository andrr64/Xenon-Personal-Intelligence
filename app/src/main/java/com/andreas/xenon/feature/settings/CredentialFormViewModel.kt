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
import com.andreas.xenon.domain.model.AiProviderId
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

class CredentialFormViewModel(
    private val ai: AiRepository,
    private val credentialId: Long?,
    providerName: String,
) : ViewModel() {
    data class Ui(
        val provider: AiProviderId,
        val label: String = "",
        val apiKey: String = "",
        val baseUrl: String = "",
        val enabled: Boolean = true,
        val isEdit: Boolean = false,
        val showKey: Boolean = false,
        val error: UiText? = null,
        val testMessage: UiText? = null,
        /** Hasil tes terakhir: true berhasil, false gagal, null belum dites. */
        val testOk: Boolean? = null,
        val testing: Boolean = false,
        val busy: Boolean = false,
        val done: Boolean = false,
    )

    private val _ui = MutableStateFlow(
        Ui(provider = AiProviderId.valueOf(providerName), isEdit = credentialId != null),
    )
    val ui: kotlinx.coroutines.flow.StateFlow<Ui> = _ui

    init {
        if (credentialId != null) {
            viewModelScope.launch {
                val existing = ai.observeCredentials(_ui.value.provider).first().firstOrNull { it.id == credentialId }
                if (existing != null) {
                    _ui.update {
                        it.copy(
                            label = existing.label,
                            apiKey = existing.apiKey,
                            baseUrl = existing.baseUrl.orEmpty(),
                            enabled = existing.enabled,
                        )
                    }
                }
            }
        }
    }

    fun onLabel(v: String) = _ui.update { it.copy(label = v, error = null) }
    fun onKey(v: String) = _ui.update { it.copy(apiKey = v, error = null, testMessage = null, testOk = null) }
    fun onBaseUrl(v: String) = _ui.update { it.copy(baseUrl = v, error = null, testMessage = null, testOk = null) }
    fun onEnabled(v: Boolean) = _ui.update { it.copy(enabled = v) }
    fun toggleShowKey() = _ui.update { it.copy(showKey = !it.showKey) }

    /** Tes sebelum disimpan: cukup memeriksa daftar model dengan key yang sedang diisi. */
    fun testUnsaved() {
        val state = _ui.value
        _ui.update { it.copy(testing = true, testMessage = null, testOk = null) }
        viewModelScope.launch {
            val (ok, message) = try {
                val models = ai.listModels(state.provider, state.apiKey, state.baseUrl.ifBlank { null })
                true to uiText(R.string.ai_test_models_ok, models.size)
            } catch (e: UserMessageException) {
                false to e.toUiText()
            }
            _ui.update { it.copy(testing = false, testMessage = message, testOk = ok) }
        }
    }

    fun testSaved() {
        val id = credentialId ?: return
        _ui.update { it.copy(testing = true, testMessage = null, testOk = null) }
        viewModelScope.launch {
            val (ok, message) = try {
                val result = ai.testCredential(id)
                result.ok to result.message.toUiText()
            } catch (e: UserMessageException) {
                false to e.toUiText()
            }
            _ui.update { it.copy(testing = false, testMessage = message, testOk = ok) }
        }
    }

    fun save() {
        val state = _ui.value
        if (state.busy || state.done) return
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                ai.saveCredential(
                    id = credentialId,
                    provider = state.provider,
                    label = state.label,
                    apiKey = state.apiKey,
                    baseUrl = state.baseUrl.ifBlank { null },
                    enabled = state.enabled,
                )
                _ui.update { it.copy(busy = false, done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText()) }
            }
        }
    }

    fun delete() {
        val id = credentialId ?: return
        val state = _ui.value
        if (state.busy || state.done) return
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                ai.deleteCredential(id)
                _ui.update { it.copy(busy = false, done = true) }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText()) }
            }
        }
    }
}
