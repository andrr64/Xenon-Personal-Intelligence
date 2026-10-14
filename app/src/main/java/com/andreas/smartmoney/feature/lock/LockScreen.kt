package com.andreas.smartmoney.feature.lock

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class LockUi(val input: String = "", val busy: Boolean = false, val error: String? = null)

class LockViewModel(private val lock: AppLock) : ViewModel() {
    private val _ui = MutableStateFlow(LockUi())
    val ui: StateFlow<LockUi> = _ui.asStateFlow()

    fun onInputChange(text: String) {
        _ui.update { it.copy(input = text, error = null) }
    }

    fun submit() {
        val text = _ui.value.input
        if (text.isEmpty() || _ui.value.busy) return
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            val pin = text.toCharArray()
            try {
                lock.unlock(pin)
                _ui.update { LockUi() }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, input = "", error = e.message) }
            } finally {
                pin.fill('\u0000')
            }
        }
    }
}

@Composable
fun LockScreen(viewModel: LockViewModel) {
    val ui by viewModel.ui.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.xxl + Spacing.xs, vertical = Spacing.xxxl),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        IconBadge(Icons.Rounded.Lock, Tone.Lavender, size = BadgeSize.Hero)
        Text("Smart Money", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xxl))
        Text(
            "Masukkan PIN untuk membuka data kamu.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.xxl + Spacing.xs),
        )
        SecretField(
            value = ui.input,
            onValueChange = viewModel::onInputChange,
            label = "PIN",
            error = ui.error,
            imeDone = true,
            keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
        )
        Spacer(Modifier.height(Spacing.lg))
        AppButton(
            text = "Buka",
            onClick = viewModel::submit,
            enabled = ui.input.isNotEmpty(),
            loading = ui.busy,
            icon = Icons.Rounded.LockOpen,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
