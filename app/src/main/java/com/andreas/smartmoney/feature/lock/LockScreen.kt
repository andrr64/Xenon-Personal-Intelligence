package com.andreas.smartmoney.feature.lock

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import com.andreas.smartmoney.core.ui.components.StatusBarIconsOnInk
import com.andreas.smartmoney.core.ui.components.guilloche
import com.andreas.smartmoney.core.ui.theme.LocalBanknote
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.result.UserMessageException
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
    val note = LocalBanknote.current
    StatusBarIconsOnInk()
    Column(Modifier.fillMaxSize().imePadding()) {
        // Kepala bertinta dengan rosette: nada yang sama dengan kartu Total Kekayaan.
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(bottomStart = 36.dp, bottomEnd = 36.dp))
                .background(note.surface)
                .guilloche(note.line, rosetteCenter = Offset(0.5f, 0.55f), rosetteRadius = 0.52f, waves = false, frame = false)
                .windowInsetsPadding(WindowInsets.statusBars)
                .padding(horizontal = 32.dp, vertical = 40.dp),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Box(
                    Modifier.size(72.dp).background(note.line.copy(alpha = 0.14f), CircleShape),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Filled.Lock, contentDescription = null, tint = note.onSurface, modifier = Modifier.size(32.dp))
                }
                Text(
                    "Smart Money",
                    style = MaterialTheme.typography.headlineMedium,
                    color = note.onSurface,
                    modifier = Modifier.padding(top = 20.dp),
                )
                Text(
                    "Terkunci",
                    style = MaterialTheme.typography.bodyLarge,
                    color = note.onSurface.copy(alpha = 0.8f),
                )
            }
        }
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 24.dp, vertical = 28.dp),
        ) {
            Text("Masukkan PIN untuk membuka data Anda.", style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Spacer(Modifier.height(16.dp))
            OutlinedTextField(
                value = ui.input,
                onValueChange = viewModel::onInputChange,
                label = { Text("PIN") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { viewModel.submit() }),
                isError = ui.error != null,
                supportingText = { Text(ui.error.orEmpty()) },
                modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(8.dp))
            Button(
                onClick = viewModel::submit,
                enabled = ui.input.isNotEmpty() && !ui.busy,
                modifier = Modifier.fillMaxWidth().height(52.dp),
            ) {
                Text("Buka")
            }
        }
    }
}
