@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backup
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CheckRow
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.BackupSecretKind
import kotlinx.coroutines.launch

@Composable
fun DataScreen(vm: DataViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }
    var stage by remember { mutableStateOf(BackupStage.NONE) }
    var encryptChoice by remember { mutableStateOf(true) }
    var kindChoice by remember { mutableStateOf(BackupSecretKind.RECOVERY_CODE) }
    var includeKeys by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var secretDialog by remember { mutableStateOf(false) }
    var restoreKeys by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text.resolve(context)) } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) vm.saveBackupTo(uri.toString()) else vm.discardPendingBackup()
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.loadFileFrom(uri.toString())
    }

    DetailScaffold(title = stringResource(R.string.data_title), onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SectionCard(
                title = stringResource(R.string.backup_title),
                subtitle = ui.lastBackupAt?.let { stringResource(R.string.backup_last_at, DateFormat.dayTime(it)) } ?: stringResource(R.string.backup_never),
                icon = Icons.Rounded.Backup,
                tone = Tone.Mint,
                trailing = if (ui.lastBackupAt == null) {
                    { StatusPill(stringResource(R.string.backup_recommended), tone = Tone.Peach) }
                } else {
                    null
                },
            ) {
                DialogText(stringResource(R.string.backup_description))
                AppButton(
                    stringResource(R.string.backup_create),
                    { stage = BackupStage.ASK_ENCRYPT },
                    enabled = !ui.busy,
                    loading = ui.busy,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.Backup,
                    modifier = Modifier.fillMaxWidth(),
                )
                AppButton(
                    stringResource(R.string.backup_restore),
                    { openLauncher.launch(arrayOf("*/*")) },
                    enabled = !ui.busy,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.Restore,
                    modifier = Modifier.fillMaxWidth(),
                )
            }

            SectionCard(
                title = stringResource(R.string.data_reset_title),
                subtitle = stringResource(R.string.data_reset_subtitle),
                icon = Icons.Rounded.DeleteForever,
                tone = Tone.Rose,
            ) {
                InfoNote(stringResource(R.string.data_reset_warning), kind = NoteKind.Warning)
                AppButton(
                    stringResource(R.string.data_reset_action),
                    { confirmReset = true },
                    variant = ButtonVariant.DangerSoft,
                    size = ButtonSize.Medium,
                    icon = Icons.Rounded.RestartAlt,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    // Alur pembuatan cadangan: tanya enkripsi, pilih rahasia, konfirmasi, lalu pilih lokasi simpan.
    when (stage) {
        BackupStage.NONE -> Unit
        BackupStage.ASK_ENCRYPT -> SoftDialog(
            title = stringResource(R.string.backup_encrypt_question),
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Lock,
            tone = Tone.Mint,
            confirmLabel = stringResource(R.string.backup_encrypt_recommended),
            onConfirm = {
                encryptChoice = true
                stage = BackupStage.CHOOSE_SECRET
            },
            secondaryLabel = stringResource(R.string.backup_no_encryption),
            onSecondary = {
                encryptChoice = false
                stage = BackupStage.PLAIN_WARNING
            },
        ) {
            DialogText(stringResource(R.string.backup_encrypt_explanation))
        }
        BackupStage.CHOOSE_SECRET -> SoftDialog(
            title = stringResource(R.string.backup_secret_choose_title),
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Key,
            tone = Tone.Lavender,
        ) {
            DialogText(stringResource(R.string.backup_secret_explanation))
            AppButton(
                stringResource(R.string.backup_secret_recovery_code),
                {
                    kindChoice = BackupSecretKind.RECOVERY_CODE
                    vm.newRecoveryCode()
                    stage = BackupStage.RECOVERY
                },
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxWidth(),
            )
            AppButton(
                stringResource(R.string.backup_secret_password),
                {
                    kindChoice = BackupSecretKind.PASSWORD
                    stage = BackupStage.PASSWORD
                },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Password,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        BackupStage.RECOVERY -> RecoveryDialog(
            code = ui.recoveryCode.orEmpty(),
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = {
                val secret = (ui.recoveryCode.orEmpty()).toCharArray()
                stage = BackupStage.NONE
                vm.createBackup(true, BackupSecretKind.RECOVERY_CODE, secret, includeKeys) {
                    saveLauncher.launch(vm.suggestedFileName(encrypted = true))
                }
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PASSWORD -> PasswordDialog(
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = { password ->
                stage = BackupStage.NONE
                vm.createBackup(true, BackupSecretKind.PASSWORD, password, includeKeys) {
                    saveLauncher.launch(vm.suggestedFileName(encrypted = true))
                }
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PLAIN_WARNING -> SoftDialog(
            title = stringResource(R.string.backup_plain_title),
            onDismissRequest = { stage = BackupStage.NONE },
            icon = Icons.Rounded.Warning,
            tone = Tone.Peach,
            confirmLabel = stringResource(R.string.backup_plain_confirm),
            onConfirm = {
                stage = BackupStage.NONE
                vm.createBackup(false, null, null, false) {
                    saveLauncher.launch(vm.suggestedFileName(encrypted = false))
                }
            },
        ) {
            DialogText(stringResource(R.string.backup_plain_warning))
        }
    }
    if (ui.needsSecret) {
        SecretDialog(
            onConfirm = { secret ->
                restoreKeys = false
                vm.openFile(secret)
            },
            onDismiss = vm::cancelRestore,
        )
    }

    ui.preview?.let { preview ->
        SoftDialog(
            title = stringResource(R.string.backup_preview_title),
            onDismissRequest = vm::cancelRestore,
            icon = Icons.Rounded.Restore,
            tone = Tone.Lavender,
            confirmLabel = stringResource(R.string.backup_restore_confirm),
            onConfirm = { vm.confirmRestore(restoreKeys) },
            destructive = true,
            secondaryLabel = stringResource(R.string.common_cancel),
            onSecondary = vm::cancelRestore,
        ) {
            Column {
                KeyValueRow(stringResource(R.string.backup_preview_created), DateFormat.dayTime(preview.createdAt))
                KeyValueRow(stringResource(R.string.common_wallet), preview.walletCount.toString())
                KeyValueRow(stringResource(R.string.common_category), preview.categoryCount.toString())
                KeyValueRow(stringResource(R.string.common_transactions), preview.transactionCount.toString())
                preview.earliestMillis?.let { first ->
                    preview.latestMillis?.let { last ->
                        KeyValueRow(
                            stringResource(R.string.backup_preview_range),
                            stringResource(R.string.data_preview_range_value, DateFormat.day(first), DateFormat.day(last)),
                        )
                    }
                }
                KeyValueRow(stringResource(R.string.backup_preview_total_balance), preview.netWorth.formatRupiah())
            }
            if (preview.encrypted && preview.credentialCount > 0) {
                CheckRow(
                    checked = restoreKeys,
                    onCheckedChange = { restoreKeys = it },
                    label = stringResource(R.string.backup_restore_keys, preview.credentialCount),
                )
            }
            InfoNote(stringResource(R.string.backup_restore_warning), kind = NoteKind.Warning)
        }
    }

    if (confirmReset) {
        ConfirmDialog(
            title = stringResource(R.string.data_reset_confirm_title),
            text = stringResource(R.string.data_reset_confirm_text),
            confirmLabel = stringResource(R.string.data_reset_action),
            onConfirm = {
                confirmReset = false
                vm.resetApp()
            },
            onDismiss = { confirmReset = false },
            destructive = true,
        )
    }
}

/** Menerjemahkan UiText di luar Composable, misalnya saat menampilkan snackbar dari coroutine. */
private enum class BackupStage { NONE, ASK_ENCRYPT, CHOOSE_SECRET, RECOVERY, PASSWORD, PLAIN_WARNING }

@Composable
private fun RecoveryDialog(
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
private fun PasswordDialog(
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
private fun SecretDialog(onConfirm: (CharArray) -> Unit, onDismiss: () -> Unit) {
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
