package com.andreas.xenon.feature.settings.backup

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.layout.CheckRow
import com.andreas.xenon.core.ui.components.feedback.DialogText
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.input.SecretField
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.theme.Spacing

@Composable
internal fun RecoveryDialog(
    code: String,
    includeKeys: Boolean,
    onIncludeKeys: (Boolean) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    var typed by remember { mutableStateOf("") }
    // Dua kelompok pertama, tanpa tanda hubung. Input dinormalkan agar huruf kecil dan spasi tetap diterima.
    val expected = code.split('-').take(2).joinToString("")
    val ok = typed.uppercase().filter { it.isLetterOrDigit() } == expected
    SoftDialog(
        title = stringResource(R.string.backup_recovery_title),
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Key,
        tone = Tone.Lavender,
        confirmLabel = stringResource(R.string.common_next),
        onConfirm = onConfirm,
        confirmEnabled = ok,
    ) {
        Text(
            code,
            style = MaterialTheme.typography.titleMedium,
            fontFamily = FontFamily.Monospace,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onPrimaryContainer,
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.medium)
                .padding(Spacing.lg),
        )
        InfoNote(stringResource(R.string.backup_recovery_save_hint), kind = NoteKind.Warning)
        AppTextField(
            value = typed,
            onValueChange = { typed = it },
            label = stringResource(R.string.backup_recovery_type_label),
            placeholder = expected,
        )
        CheckRow(includeKeys, onIncludeKeys, stringResource(R.string.backup_include_keys))
    }
}

@Composable
internal fun PasswordDialog(
    includeKeys: Boolean,
    onIncludeKeys: (Boolean) -> Unit,
    onConfirm: (CharArray) -> Unit,
    onDismiss: () -> Unit,
) {
    var password by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    val valid = password.length >= 10 && !password.all { it.isDigit() } && password == repeat
    SoftDialog(
        title = stringResource(R.string.backup_password_title),
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Password,
        tone = Tone.Lavender,
        confirmLabel = stringResource(R.string.common_next),
        onConfirm = { onConfirm(password.toCharArray()) },
        confirmEnabled = valid,
    ) {
        DialogText(stringResource(R.string.backup_password_rule), centered = true)
        SecretField(value = password, onValueChange = { password = it }, label = stringResource(R.string.backup_password_label))
        SecretField(
            value = repeat,
            onValueChange = { repeat = it },
            label = stringResource(R.string.backup_password_repeat_label),
            error = if (repeat.isNotEmpty() && repeat != password) stringResource(R.string.backup_password_mismatch) else null,
        )
        CheckRow(includeKeys, onIncludeKeys, stringResource(R.string.backup_include_keys))
    }
}

@Composable
internal fun SecretDialog(onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
    var secret by remember { mutableStateOf("") }
    SoftDialog(
        title = stringResource(R.string.backup_open_title),
        onDismissRequest = onDismiss,
        icon = Icons.Rounded.Lock,
        tone = Tone.Lavender,
        confirmLabel = stringResource(R.string.backup_open_action),
        onConfirm = { onConfirm(secret.toCharArray()) },
        confirmEnabled = secret.isNotBlank(),
    ) {
        DialogText(stringResource(R.string.backup_open_explanation), centered = true)
        SecretField(value = secret, onValueChange = { secret = it }, label = stringResource(R.string.backup_secret_label))
    }
}
