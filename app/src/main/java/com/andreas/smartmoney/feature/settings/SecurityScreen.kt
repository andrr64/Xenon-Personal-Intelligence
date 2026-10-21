@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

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
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing

@Composable
fun SecurityScreen(vm: SecurityViewModel, onBack: () -> Unit) {
    val pinEnabled by vm.pinEnabled.collectAsStateWithLifecycle()
    val autoLock by vm.autoLockMinutes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<PinDialogKind?>(null) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text.resolve(context)) } }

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
                        onSelect = { vm.setAutoLock(it.first) },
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
            onSubmit = { values -> vm.enablePin(values[0].toCharArray(), values[1].toCharArray()) { dialog = null } },
            onDismiss = { dialog = null },
        )
        PinDialogKind.CHANGE -> PinDialog(
            title = R.string.security_pin_change,
            labels = listOf(R.string.security_pin_old, R.string.security_pin_new, R.string.security_pin_repeat_new),
            hint = null,
            onSubmit = { values ->
                vm.changePin(values[0].toCharArray(), values[1].toCharArray(), values[2].toCharArray()) { dialog = null }
            },
            onDismiss = { dialog = null },
        )
        PinDialogKind.DISABLE -> PinDialog(
            title = R.string.security_pin_disable,
            labels = listOf(R.string.security_pin_current),
            hint = R.string.security_pin_hint_disable,
            onSubmit = { values -> vm.disablePin(values[0].toCharArray()) { dialog = null } },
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
