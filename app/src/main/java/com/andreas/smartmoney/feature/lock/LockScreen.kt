package com.andreas.smartmoney.feature.lock

import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.toUiText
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

data class LockUi(val busy: Boolean = false, val error: UiText? = null, val attempt: Int = 0)

class LockViewModel(private val lock: AppLock) : ViewModel() {
    private val _ui = MutableStateFlow(LockUi())
    val ui: StateFlow<LockUi> = _ui.asStateFlow()

    /** Pengguna mengetik ulang: pesan galat lama dihapus. Teks PIN tidak disimpan di sini. */
    fun onTyped() {
        _ui.update { if (it.error == null) it else it.copy(error = null) }
    }

    /** PIN diterima sebagai CharArray dan diisi nol setelah dipakai (dokumen 03 §6). */
    fun submit(pin: CharArray) {
        if (pin.isEmpty() || _ui.value.busy) {
            pin.fill('\u0000')
            return
        }
        _ui.update { it.copy(busy = true) }
        viewModelScope.launch {
            try {
                lock.unlock(pin)
                _ui.update { LockUi() }
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.toUiText(), attempt = it.attempt + 1) }
            } finally {
                pin.fill('\u0000')
            }
        }
    }
}

@Composable
fun LockScreen(viewModel: LockViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    // Teks PIN hanya dipegang layar untuk ditampilkan. VM menerima salinan CharArray saat dikirim.
    var pinText by remember { mutableStateOf("") }
    LaunchedEffect(ui.attempt) { pinText = "" }
    fun submit() = viewModel.submit(pinText.toCharArray())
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
        Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xxl))
        Text(
            stringResource(R.string.lock_subtitle),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.xxl + Spacing.xs),
        )
        SecretField(
            value = pinText,
            onValueChange = {
                pinText = it
                viewModel.onTyped()
            },
            label = stringResource(R.string.common_pin),
            error = ui.error?.asString(),
            imeDone = true,
            keyboardActions = KeyboardActions(onDone = { submit() }),
        )
        Spacer(Modifier.height(Spacing.lg))
        AppButton(
            text = stringResource(R.string.lock_unlock),
            onClick = { submit() },
            enabled = pinText.isNotEmpty(),
            loading = ui.busy,
            icon = Icons.Rounded.LockOpen,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}
