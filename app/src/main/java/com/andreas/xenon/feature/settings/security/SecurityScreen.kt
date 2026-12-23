@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.settings.security

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.DialogText
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.input.SecretField
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme

@Composable
fun SecurityScreen(vm: SecurityViewModel, onBack: () -> Unit) {
    val pinEnabled by vm.pinEnabled.collectAsStateWithLifecycle()
    val autoLock by vm.autoLockMinutes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.resolve(context)) } }

    SecurityContent(
        pinEnabled = pinEnabled,
        autoLock = autoLock,
        snackbar = snackbar,
        onBack = onBack,
        onSetAutoLock = vm::setAutoLock,
        onEnablePin = vm::enablePin,
        onChangePin = vm::changePin,
        onDisablePin = vm::disablePin,
    )
}

@Composable
internal fun SecurityContent(
    pinEnabled: Boolean,
    autoLock: Int,
    onBack: () -> Unit,
    onSetAutoLock: (Int) -> Unit,
    onEnablePin: (CharArray, CharArray, () -> Unit) -> Unit,
    onChangePin: (CharArray, CharArray, CharArray, () -> Unit) -> Unit,
    onDisablePin: (CharArray, () -> Unit) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var dialog by remember { mutableStateOf<PinDialogKind?>(null) }

    DetailScaffold(title = stringResource(R.string.settings_security_title), onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SectionCard(
                title = stringResource(R.string.security_pin_title),
                subtitle = if (pinEnabled) {
                    stringResource(R.string.security_pin_on_desc)
                } else {
                    stringResource(R.string.security_pin_off_desc)
                },
                icon = if (pinEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                tone = if (pinEnabled) Tone.Mint else Tone.Peach,
                trailing = {
                    StatusPill(
                        stringResource(if (pinEnabled) R.string.security_pin_status_on else R.string.security_pin_status_off),
                        tone = if (pinEnabled) Tone.Mint else Tone.Neutral,
                        dot = true,
                    )
                },
            ) {
                if (!pinEnabled) {
                    AppButton(
                        stringResource(R.string.security_pin_enable),
                        { dialog = PinDialogKind.ENABLE },
                        size = ButtonSize.Medium,
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppButton(
                            stringResource(R.string.security_pin_change),
                            { dialog = PinDialogKind.CHANGE },
                            variant = ButtonVariant.Tonal,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.Password,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            stringResource(R.string.security_pin_disable_action),
                            { dialog = PinDialogKind.DISABLE },
                            variant = ButtonVariant.DangerSoft,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.LockOpen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (pinEnabled) {
                SectionCard(
                    title = stringResource(R.string.security_autolock_title),
                    subtitle = stringResource(R.string.security_autolock_subtitle),
                    icon = Icons.Rounded.Timer,
                    tone = Tone.Lavender,
                ) {
                    val autoLockItems = AUTO_LOCK_OPTIONS.map { (minutes, labelRes) -> minutes to stringResource(labelRes) }
                    Dropdown(
                        label = stringResource(R.string.security_autolock_limit),
                        items = autoLockItems,
                        selected = autoLockItems.firstOrNull { it.first == autoLock },
                        itemLabel = { it.second },
                        onSelect = { onSetAutoLock(it.first) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            InfoNote(stringResource(R.string.security_info_encryption))
        }
    }

    when (dialog) {
        PinDialogKind.ENABLE -> PinDialog(
            title = R.string.security_pin_enable,
            labels = listOf(R.string.security_pin_new, R.string.security_pin_repeat),
            hint = R.string.security_pin_hint_new,
            onSubmit = { values -> onEnablePin(values[0].toCharArray(), values[1].toCharArray()) { dialog = null } },
            onDismiss = { dialog = null },
        )
        PinDialogKind.CHANGE -> PinDialog(
            title = R.string.security_pin_change,
            labels = listOf(R.string.security_pin_old, R.string.security_pin_new, R.string.security_pin_repeat_new),
            hint = null,
            onSubmit = { values ->
                onChangePin(values[0].toCharArray(), values[1].toCharArray(), values[2].toCharArray()) { dialog = null }
            },
            onDismiss = { dialog = null },
        )
        PinDialogKind.DISABLE -> PinDialog(
            title = R.string.security_pin_disable,
            labels = listOf(R.string.security_pin_current),
            hint = R.string.security_pin_hint_disable,
            onSubmit = { values -> onDisablePin(values[0].toCharArray()) { dialog = null } },
            onDismiss = { dialog = null },
            destructive = true,
        )
        null -> Unit
    }
}

private enum class PinDialogKind { ENABLE, CHANGE, DISABLE }

/** Pasangan (menit, id teks label). Teks di-resolve di Composable dengan stringResource. */
private val AUTO_LOCK_OPTIONS = listOf(
    0 to R.string.settings_autolock_now,
    1 to R.string.settings_autolock_1m,
    5 to R.string.settings_autolock_5m,
    15 to R.string.settings_autolock_15m,
)

@Composable
private fun PinDialog(
    @StringRes title: Int,
    labels: List<Int>,
    @StringRes hint: Int?,
    onSubmit: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val values = remember { mutableStateListOf(*Array(labels.size) { "" }) }
    SoftDialog(
        title = stringResource(title),
        onDismissRequest = onDismiss,
        icon = if (destructive) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
        tone = if (destructive) Tone.Rose else Tone.Lavender,
        confirmLabel = stringResource(if (destructive) R.string.security_pin_disable_action else R.string.common_save),
        onConfirm = { onSubmit(values.toList()) },
        confirmEnabled = values.all { it.isNotEmpty() },
        destructive = destructive,
    ) {
        hint?.let { DialogText(stringResource(it), centered = true) }
        labels.forEachIndexed { index, label ->
            SecretField(value = values[index], onValueChange = { values[index] = it }, label = stringResource(label))
        }
    }
}

@XenonScreenPreview
@Composable
private fun SecurityContentPreview() {
    XenonTheme {
        SecurityContent(
            pinEnabled = true,
            autoLock = 5,
            onBack = {},
            onSetAutoLock = {},
            onEnablePin = { _, _, _ -> },
            onChangePin = { _, _, _, _ -> },
            onDisablePin = { _, _ -> },
        )
    }
}
