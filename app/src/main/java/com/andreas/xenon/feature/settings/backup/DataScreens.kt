@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.settings.backup

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.CheckRow
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.DialogText
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.layout.SectionCard
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.BackupCompatibility
import com.andreas.xenon.domain.model.BackupIntegrityStatus
import com.andreas.xenon.domain.model.BackupSecretKind
import com.andreas.xenon.domain.model.BackupWarningKind

@Composable
fun DataScreen(vm: DataViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbar = remember { SnackbarHostState() }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.resolve(context)) } }

    val saveLauncher = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")) { uri: Uri? ->
        if (uri != null) vm.saveBackupTo(uri.toString()) else vm.discardPendingBackup()
    }
    val openLauncher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri != null) vm.loadFileFrom(uri.toString())
    }

    DataContent(
        ui = ui,
        snackbar = snackbar,
        onBack = onBack,
        onOpenRestore = { openLauncher.launch(arrayOf("*/*")) },
        onNewRecoveryCode = vm::newRecoveryCode,
        onCreateBackup = { encrypted, kind, secret, includeKeys ->
            vm.createBackup(encrypted, kind, secret, includeKeys) {
                saveLauncher.launch(vm.suggestedFileName(encrypted = encrypted))
            }
        },
        onOpenFile = vm::openFile,
        onCancelRestore = vm::cancelRestore,
        onConfirmRestore = vm::confirmRestore,
        onResetApp = vm::resetApp,
    )
}

@Composable
internal fun DataContent(
    ui: DataViewModel.Ui,
    onBack: () -> Unit,
    onOpenRestore: () -> Unit,
    onNewRecoveryCode: () -> Unit,
    onCreateBackup: (Boolean, BackupSecretKind?, CharArray?, Boolean) -> Unit,
    onOpenFile: (CharArray) -> Unit,
    onCancelRestore: () -> Unit,
    onConfirmRestore: (Boolean) -> Unit,
    onResetApp: () -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var stage by remember { mutableStateOf(BackupStage.NONE) }
    var includeKeys by remember { mutableStateOf(false) }
    var confirmReset by remember { mutableStateOf(false) }
    var restoreKeys by remember { mutableStateOf(false) }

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
                    { onOpenRestore() },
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
                stage = BackupStage.CHOOSE_SECRET
            },
            secondaryLabel = stringResource(R.string.backup_no_encryption),
            onSecondary = {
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
                    onNewRecoveryCode()
                    stage = BackupStage.RECOVERY
                },
                size = ButtonSize.Medium,
                icon = Icons.Rounded.Key,
                modifier = Modifier.fillMaxWidth(),
            )
            AppButton(
                stringResource(R.string.backup_secret_password),
                {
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
                onCreateBackup(true, BackupSecretKind.RECOVERY_CODE, secret, includeKeys)
            },
            onDismiss = { stage = BackupStage.NONE },
        )
        BackupStage.PASSWORD -> PasswordDialog(
            includeKeys = includeKeys,
            onIncludeKeys = { includeKeys = it },
            onConfirm = { password ->
                stage = BackupStage.NONE
                onCreateBackup(true, BackupSecretKind.PASSWORD, password, includeKeys)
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
                onCreateBackup(false, null, null, false)
            },
        ) {
            DialogText(stringResource(R.string.backup_plain_warning))
        }
    }
    if (ui.needsSecret) {
        SecretDialog(
            onConfirm = { secret ->
                restoreKeys = false
                onOpenFile(secret)
            },
            onDismiss = onCancelRestore,
        )
    }

    ui.preview?.let { preview ->
        SoftDialog(
            title = stringResource(R.string.backup_preview_title),
            onDismissRequest = onCancelRestore,
            icon = Icons.Rounded.Restore,
            tone = Tone.Lavender,
            confirmLabel = stringResource(R.string.backup_restore_confirm),
            onConfirm = { onConfirmRestore(restoreKeys) },
            destructive = true,
            secondaryLabel = stringResource(R.string.common_cancel),
            onSecondary = onCancelRestore,
        ) {
            BadgeRow {
                when (preview.integrity) {
                    BackupIntegrityStatus.VERIFIED_ENCRYPTED -> StatusPill(
                        stringResource(R.string.backup_preview_status_verified_encrypted),
                        tone = Tone.Mint,
                        dot = true,
                    )
                    BackupIntegrityStatus.VERIFIED_CHECKSUM -> StatusPill(
                        stringResource(R.string.backup_preview_status_verified),
                        tone = Tone.Mint,
                        dot = true,
                    )
                    BackupIntegrityStatus.UNVERIFIED_LEGACY -> StatusPill(
                        stringResource(R.string.backup_preview_status_legacy),
                        tone = Tone.Neutral,
                    )
                }
                if (preview.compatibility == BackupCompatibility.COMPATIBLE_WITH_WARNINGS) {
                    StatusPill(
                        stringResource(R.string.backup_preview_status_warning),
                        tone = Tone.Peach,
                        dot = true,
                    )
                }
            }
            Column {
                KeyValueRow(stringResource(R.string.backup_preview_created), DateFormat.dayTime(preview.createdAt))
                if (preview.appVersion.isNotBlank()) {
                    val versionText = preview.appVersionCode?.let {
                        stringResource(R.string.backup_preview_app_version_with_code, preview.appVersion, it)
                    } ?: preview.appVersion
                    KeyValueRow(stringResource(R.string.backup_preview_app_version), versionText)
                }
                val formatText = preview.dbSchemaVersion?.let {
                    stringResource(R.string.backup_preview_format_with_schema, preview.formatVersion, it)
                } ?: stringResource(R.string.backup_preview_format_value, preview.formatVersion)
                KeyValueRow(stringResource(R.string.backup_preview_format), formatText)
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
            if (preview.warnings.isNotEmpty()) {
                val warningText = preview.warnings.map { kind ->
                    stringResource(
                        when (kind) {
                            BackupWarningKind.LEGACY_FORMAT -> R.string.backup_warning_legacy_format
                            BackupWarningKind.NEWER_APP_VERSION -> R.string.backup_warning_newer_app
                            BackupWarningKind.NEWER_DB_SCHEMA -> R.string.backup_warning_newer_schema
                            BackupWarningKind.OLDER_DB_SCHEMA -> R.string.backup_warning_older_schema
                            BackupWarningKind.DIFFERENT_BUILD_TYPE -> R.string.backup_warning_different_build
                            BackupWarningKind.UNKNOWN_OPTIONAL_FEATURES -> R.string.backup_warning_unknown_optional_features
                            BackupWarningKind.FUTURE_TIMESTAMP -> R.string.backup_warning_future_timestamp
                        },
                    )
                }.joinToString("\n")
                InfoNote(
                    text = warningText,
                    title = stringResource(R.string.backup_preview_compatibility_title),
                    kind = NoteKind.Warning,
                )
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
                onResetApp()
            },
            onDismiss = { confirmReset = false },
            destructive = true,
        )
    }
}

/** Tahap dialog berturut-turut saat membuat cadangan data. */
private enum class BackupStage { NONE, ASK_ENCRYPT, CHOOSE_SECRET, RECOVERY, PASSWORD, PLAIN_WARNING }

@XenonScreenPreview
@Composable
private fun DataContentPreview() {
    XenonTheme {
        DataContent(
            ui = DataViewModel.Ui(),
            onBack = {},
            onOpenRestore = {},
            onNewRecoveryCode = {},
            onCreateBackup = { _, _, _, _ -> },
            onOpenFile = {},
            onCancelRestore = {},
            onConfirmRestore = {},
            onResetApp = {},
        )
    }
}
