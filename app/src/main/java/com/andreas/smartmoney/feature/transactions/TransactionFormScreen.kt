@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.transactions

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.pm.PackageManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.MicOff
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.core.content.ContextCompat
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.time.Periods
import com.andreas.smartmoney.core.ui.attachments.newCameraTarget
import com.andreas.smartmoney.core.ui.attachments.openAttachment
import com.andreas.smartmoney.core.ui.attachments.readAttachments
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AmountEntry
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.labels.labelRes
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.usecase.TransactionRules
import java.time.Instant
import kotlinx.coroutines.launch

@Composable
fun TransactionFormScreen(
    vm: TransactionFormViewModel,
    onBack: () -> Unit,
    onAddWallet: () -> Unit,
    onManageCategories: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val money = LocalMoneyColors.current
    val primary = MaterialTheme.colorScheme.primary
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    // Label jenis dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val typeLabels = TxType.entries.associateWith { stringResource(it.labelRes()) }
    val accentOf: (TxType) -> Color = { type ->
        when (type) {
            TxType.INCOME -> money.income
            TxType.EXPENSE -> money.expense
            TxType.TRANSFER -> primary
        }
    }
    LaunchedEffect(ui.done) { if (ui.done) onBack() }
    // Transaksi baru: langsung siap mengetik nominal.
    LaunchedEffect(Unit) { if (!ui.isEdit) runCatching { amountFocus.requestFocus() } }

    var sourcesOpen by rememberSaveable { mutableStateOf(false) }
    var cameraUri by rememberSaveable { mutableStateOf<Uri?>(null) }
    val addAttachments: (List<Uri>) -> Unit = { uris ->
        if (uris.isNotEmpty()) {
            scope.launch {
                val files = readAttachments(context, uris)
                vm.onAttachmentsPicked(files, unreadable = uris.size - files.size)
            }
        }
    }
    val pickFiles = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { addAttachments(it) }
    val pickGallery = rememberLauncherForActivityResult(ActivityResultContracts.PickMultipleVisualMedia(TransactionRules.MAX_ATTACHMENTS)) {
        addAttachments(it)
    }
    val takePhoto = rememberLauncherForActivityResult(ActivityResultContracts.TakePicture()) { saved ->
        val uri = cameraUri
        cameraUri = null
        if (saved && uri != null) addAttachments(listOf(uri))
    }
    val startCamera: () -> Unit = {
        val uri = newCameraTarget(context)
        cameraUri = uri
        try {
            takePhoto.launch(uri)
        } catch (_: ActivityNotFoundException) {
            cameraUri = null
            vm.reportError(uiText(R.string.tx_attachment_no_camera))
        }
    }
    val openFile: (AttachmentFile) -> Unit = { file ->
        scope.launch {
            val opened = openAttachment(context, file)
            if (!opened) vm.reportError(uiText(R.string.tx_attachment_no_app))
        }
    }
    val openSaved: (Long) -> Unit = { id ->
        scope.launch {
            vm.savedAttachmentFile(id)?.let(openFile)
        }
    }
    if (sourcesOpen) {
        AttachmentSourceDialog(
            onDismiss = { sourcesOpen = false },
            onFile = {
                sourcesOpen = false
                pickFiles.launch(arrayOf("*/*"))
            },
            onGallery = {
                sourcesOpen = false
                pickGallery.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo))
            },
            onCamera = {
                sourcesOpen = false
                startCamera()
            },
        )
    }
    val micPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) vm.startSpeech() else vm.onMicDenied()
    }
    val onMic: () -> Unit = {
        when {
            ui.listening -> vm.stopSpeech()
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED ->
                vm.startSpeech()
            else -> micPermission.launch(Manifest.permission.RECORD_AUDIO)
        }
    }

    val isTransfer = ui.type == TxType.TRANSFER
    val localTime = Instant.ofEpochMilli(ui.occurredAt).atZone(Periods.zone())
    val savedVisible = ui.savedAttachments.filter { it.id !in ui.removedAttachmentIds }
    val micTrailing: (@Composable () -> Unit)? = if (ui.speechAvailable) {
        {
            ActionIcon(
                if (ui.listening) Icons.Rounded.MicOff else Icons.Rounded.Mic,
                stringResource(if (ui.listening) R.string.voice_mic_stop else R.string.voice_mic_start),
                onMic,
            )
        }
    } else {
        null
    }

    DetailScaffold(
        title = if (ui.isEdit) stringResource(R.string.tx_form_title_edit) else stringResource(R.string.tx_form_title_add),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(Icons.Rounded.Delete, stringResource(R.string.tx_delete_description), { confirmDelete = true }, tint = MaterialTheme.colorScheme.error)
            }
        },
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(stringResource(R.string.common_save), vm::save, modifier = Modifier.fillMaxWidth())
            }
        },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SegmentedChoice(
                items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
                selected = ui.type,
                label = { typeLabels.getValue(it) },
                onSelect = vm::onType,
                accent = { accentOf(it) },
            )
            AppCard {
                CurrencyChoices(selected = ui.currency, onSelect = vm::onCurrency)
                AmountEntry(
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                    accent = accentOf(ui.type),
                    focusRequester = amountFocus,
                    prefix = if (ui.currency == com.andreas.smartmoney.domain.model.Currency.IDR) "Rp" else ui.currency.name,
                )
                if (ui.currency != com.andreas.smartmoney.domain.model.Currency.IDR) {
                    FxSection(ui = ui, onManualRate = vm::onManualRate)
                }
            }
            WalletCategorySection(
                vm = vm,
                ui = ui,
                onAddWallet = onAddWallet,
                onManageCategories = onManageCategories,
            )
            AppCard {
                DateTimeFields(
                    occurredAt = ui.occurredAt,
                    localTime = localTime,
                    onDateClick = { showDatePicker = true },
                    onTimeClick = { showTimePicker = true },
                    onTimeOfDay = vm::onTimeOfDay,
                )
                NoteField(
                    note = ui.note,
                    isTransfer = isTransfer,
                    listening = ui.listening,
                    partialSpeech = ui.partialSpeech,
                    speechError = ui.speechError,
                    micDenied = ui.micDenied,
                    trailing = micTrailing,
                    onNote = vm::onNote,
                )
            }
            AttachmentSection(
                saved = savedVisible,
                pending = ui.pendingAttachments,
                onAdd = { sourcesOpen = true },
                onOpenSaved = openSaved,
                onRemoveSaved = vm::removeSavedAttachment,
                onOpenPending = openFile,
                onRemovePending = vm::removePendingAttachment,
            )
        }
    }

    if (showDatePicker) {
        TransactionDatePicker(
            occurredAt = ui.occurredAt,
            onPicked = vm::onDatePicked,
            onDismiss = { showDatePicker = false },
        )
    }

    if (showTimePicker) {
        TransactionTimePicker(
            localTime = localTime,
            onPicked = vm::onTimeOfDay,
            onDismiss = { showTimePicker = false },
        )
    }

    if (confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.tx_delete_confirm_title),
            text = stringResource(R.string.tx_delete_confirm_message),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = {
                confirmDelete = false
                vm.delete()
            },
            onDismiss = { confirmDelete = false },
            destructive = true,
        )
    }
}
