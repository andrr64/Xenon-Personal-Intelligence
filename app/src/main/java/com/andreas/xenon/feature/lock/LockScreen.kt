package com.andreas.xenon.feature.lock

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.input.SecretField
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme

data class LockUi(val busy: Boolean = false, val error: UiText? = null, val attempt: Int = 0)

@Composable
fun LockScreen(viewModel: LockViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    LockContent(
        ui = ui,
        onTyped = viewModel::onTyped,
        onSubmit = viewModel::submit,
    )
}

@Composable
internal fun LockContent(
    ui: LockUi,
    onTyped: () -> Unit,
    onSubmit: (CharArray) -> Unit,
) {
    // Teks PIN hanya dipegang layar untuk ditampilkan. VM menerima salinan CharArray saat dikirim.
    var pinText by remember { mutableStateOf("") }
    LaunchedEffect(ui.attempt) { pinText = "" }
    fun submit() = onSubmit(pinText.toCharArray())
    val scheme = MaterialTheme.colorScheme
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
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
            IconBadge(Icons.Rounded.Lock, Tone.Sky, size = BadgeSize.Hero)
            Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xxl))
            Text(
                stringResource(R.string.lock_subtitle),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(top = Spacing.xs, bottom = Spacing.xxl + Spacing.xs),
            )
            SecretField(
                value = pinText,
                onValueChange = {
                    pinText = it
                    onTyped()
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
}

@XenonScreenPreview
@Composable
private fun LockContentPreview() {
    XenonTheme {
        LockContent(ui = LockUi(), onTyped = {}, onSubmit = {})
    }
}
