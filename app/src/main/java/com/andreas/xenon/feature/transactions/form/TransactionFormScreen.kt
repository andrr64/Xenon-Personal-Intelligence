@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.transactions.form

import android.content.ActivityNotFoundException
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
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
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.attachments.newCameraTarget
import com.andreas.xenon.core.ui.attachments.openAttachment
import com.andreas.xenon.core.ui.attachments.readAttachments
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.input.AppTimePickerDialog
import com.andreas.xenon.core.ui.components.input.CategoryEditorSheet
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.TransactionAttachment
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet
import com.andreas.xenon.domain.model.WalletType
import com.andreas.xenon.domain.usecase.transaction.TransactionRules
import java.time.Instant
import java.time.ZonedDateTime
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
    var showAddCategory by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    val amountFocus = remember { FocusRequester() }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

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
            if (!openAttachment(context, file)) vm.reportError(uiText(R.string.tx_attachment_no_app))
        }
    }
    val openSaved: (Long) -> Unit = { id ->
        scope.launch { vm.savedAttachmentFile(id)?.let(openFile) }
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

    val localTime = Instant.ofEpochMilli(ui.occurredAt).atZone(Periods.zone())
    val savedVisible = ui.savedAttachments.filter { it.id !in ui.removedAttachmentIds }

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.tx_form_title_edit else R.string.tx_form_title_add),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = vm::save,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = !ui.busy && ui.isSplitBalanced,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    Icons.Rounded.Delete,
                    stringResource(R.string.tx_delete_description),
                    { confirmDelete = true },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        TransactionFormContent(
            ui = ui,
            savedVisible = savedVisible,
            localTime = localTime,
            amountFocus = amountFocus,
            onType = vm::onType,
            onCurrency = vm::onCurrency,
            onAmountMode = vm::onAmountMode,
            onTargetBalance = vm::onTargetBalance,
            onAmount = vm::onAmount,
            onManualRate = vm::onManualRate,
            onWallet = vm::onWallet,
            onToWallet = vm::onToWallet,
            onCategoryToggle = vm::onCategoryToggle,
            onSplitEvenly = vm::splitEvenly,
            onSplitAllocationChange = vm::onSplitAllocationChange,
            onTimeOfDay = vm::onTimeOfDay,
            onNote = vm::onNote,
            onRemoveSavedAttachment = vm::removeSavedAttachment,
            onRemovePendingAttachment = vm::removePendingAttachment,
            onOpenDate = { showDatePicker = true },
            onOpenTime = { showTimePicker = true },
            onOpenAttachmentSources = { sourcesOpen = true },
            onOpenSavedAttachment = openSaved,
            onOpenPendingAttachment = openFile,
            onAddWallet = onAddWallet,
            onManageCategories = onManageCategories,
            onAddCategory = { showAddCategory = true },
        )
    }

    if (showDatePicker) {
        AppDatePickerDialog(
            initialMillis = ui.occurredAt,
            onConfirm = vm::onDatePicked,
            onDismiss = { showDatePicker = false },
        )
    }
    if (showTimePicker) {
        AppTimePickerDialog(
            initialHour = localTime.hour,
            initialMinute = localTime.minute,
            onConfirm = vm::onTimeOfDay,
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
    if (showAddCategory) {
        CategoryEditorSheet(
            initial = null,
            defaultKind = if (ui.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE,
            onSave = { _, name, kind, icon, color ->
                vm.createCategory(name, kind, icon, color) { showAddCategory = false }
            },
            onDismiss = { showAddCategory = false },
        )
    }
}

@Composable
internal fun TransactionFormContent(
    ui: TransactionFormViewModel.Ui,
    savedVisible: List<TransactionAttachment>,
    localTime: ZonedDateTime,
    amountFocus: FocusRequester,
    onType: (TxType) -> Unit,
    onCurrency: (Currency) -> Unit,
    onAmountMode: (AmountEntryMode) -> Unit,
    onTargetBalance: (String) -> Unit,
    onAmount: (String) -> Unit,
    onManualRate: (String) -> Unit,
    onWallet: (Long) -> Unit,
    onToWallet: (Long) -> Unit,
    onCategoryToggle: (Long) -> Unit,
    onSplitEvenly: () -> Unit,
    onSplitAllocationChange: (Long, String) -> Unit,
    onTimeOfDay: (Int, Int) -> Unit,
    onNote: (String) -> Unit,
    onRemoveSavedAttachment: (Long) -> Unit,
    onRemovePendingAttachment: (Int) -> Unit,
    onOpenDate: () -> Unit,
    onOpenTime: () -> Unit,
    onOpenAttachmentSources: () -> Unit,
    onOpenSavedAttachment: (Long) -> Unit,
    onOpenPendingAttachment: (AttachmentFile) -> Unit,
    onAddWallet: () -> Unit,
    onManageCategories: () -> Unit,
    onAddCategory: () -> Unit,
) {
    val money = LocalMoneyColors.current
    val primary = MaterialTheme.colorScheme.primary
    val typeLabels = TxType.entries.associateWith { stringResource(it.labelRes()) }
    val accentOf: (TxType) -> Color = { type ->
        when (type) {
            TxType.INCOME -> money.income
            TxType.EXPENSE -> money.expense
            TxType.TRANSFER -> primary
        }
    }

    SegmentedChoice(
        items = listOf(TxType.EXPENSE, TxType.INCOME, TxType.TRANSFER),
        selected = ui.type,
        label = { typeLabels.getValue(it) },
        onSelect = onType,
        containerColor = { accentOf(it).copy(alpha = 0.18f) },
        contentColor = { accentOf(it) },
    )
    AmountCard(
        ui = ui,
        amountFocus = amountFocus,
        accent = accentOf(ui.type),
        onCurrency = onCurrency,
        onAmountMode = onAmountMode,
        onTargetBalance = onTargetBalance,
        onAmount = onAmount,
        onManualRate = onManualRate,
    )
    WalletCategorySection(
        ui = ui,
        onWallet = onWallet,
        onToWallet = onToWallet,
        onCategoryToggle = onCategoryToggle,
        onAddWallet = onAddWallet,
        onManageCategories = onManageCategories,
        onAddCategory = onAddCategory,
    )
    if (ui.type != TxType.TRANSFER && ui.selectedCategoryIds.size > 1) {
        CategorySplitsSection(
            ui = ui,
            onSplitEvenly = onSplitEvenly,
            onSplitAllocationChange = onSplitAllocationChange,
            onCategoryToggle = onCategoryToggle,
        )
    }
    AppCard {
        DateTimeFields(
            occurredAt = ui.occurredAt,
            localTime = localTime,
            onDateClick = onOpenDate,
            onTimeClick = onOpenTime,
            onTimeOfDay = onTimeOfDay,
        )
        NoteField(
            note = ui.note,
            isTransfer = ui.type == TxType.TRANSFER,
            onNote = onNote,
        )
    }
    AttachmentSection(
        saved = savedVisible,
        pending = ui.pendingAttachments,
        onAdd = onOpenAttachmentSources,
        onOpenSaved = onOpenSavedAttachment,
        onRemoveSaved = onRemoveSavedAttachment,
        onOpenPending = onOpenPendingAttachment,
        onRemovePending = onRemovePendingAttachment,
    )
}

/** Kartu nominal: cara isi, angka, lalu mata uang dan kurs sebagai pelengkap. */
@Composable
private fun AmountCard(
    ui: TransactionFormViewModel.Ui,
    amountFocus: FocusRequester,
    accent: Color,
    onCurrency: (Currency) -> Unit,
    onAmountMode: (AmountEntryMode) -> Unit,
    onTargetBalance: (String) -> Unit,
    onAmount: (String) -> Unit,
    onManualRate: (String) -> Unit,
) {
    val isTransfer = ui.type == TxType.TRANSFER
    val currentWallet = ui.wallets.firstOrNull { it.id == ui.walletId }
    val currentBalance = ui.walletBalances[ui.walletId] ?: Money.ZERO

    AppCard {
        if (!isTransfer) {
            val modeLabels = mapOf(
                AmountEntryMode.DIRECT to stringResource(R.string.tx_amount_mode_direct),
                AmountEntryMode.DELTA to stringResource(R.string.tx_amount_mode_delta),
            )
            SegmentedChoice(
                items = listOf(AmountEntryMode.DIRECT, AmountEntryMode.DELTA),
                selected = ui.amountMode,
                label = { modeLabels.getValue(it) },
                onSelect = onAmountMode,
            )
        }
        if (ui.amountMode == AmountEntryMode.DELTA && !isTransfer) {
            DeltaAmountSection(
                ui = ui,
                currentWallet = currentWallet,
                currentBalance = currentBalance,
                onTargetBalanceChange = onTargetBalance,
                focusRequester = amountFocus,
                accent = accent,
            )
        } else {
            DirectAmountSection(
                ui = ui,
                currentWallet = currentWallet,
                currentBalance = currentBalance,
                onAmountChange = onAmount,
                focusRequester = amountFocus,
                accent = accent,
            )
        }
        CurrencyChoices(selected = ui.currency, onSelect = onCurrency)
        if (ui.currency != Currency.IDR) {
            FxSection(ui = ui, onManualRate = onManualRate)
        }
    }
}

@XenonScreenPreview
@Composable
private fun TransactionFormContentPreview() {
    val now = 1796115600000L
    val localTime = remember { Instant.ofEpochMilli(now).atZone(Periods.zone()) }
    val focus = remember { FocusRequester() }
    val ui = TransactionFormViewModel.Ui(
        type = TxType.EXPENSE,
        amountDigits = "75000",
        walletId = 1L,
        selectedCategoryIds = listOf(1L),
        wallets = listOf(Wallet(1L, "BCA Utama", WalletType.BANK, null, false)),
        walletBalances = mapOf(1L to Money(2_500_000L)),
        categories = listOf(Category(1L, "Makan", CategoryKind.EXPENSE, "restaurant", null, systemKey = null, isArchived = false)),
        occurredAt = now,
        note = "Makan siang",
    )
    XenonTheme {
        FormScaffold(
            title = stringResource(R.string.tx_form_title_add),
            onBack = {},
            saveLabel = stringResource(R.string.common_save),
            onSave = {},
            busy = false,
            error = null,
            saveEnabled = true,
        ) {
            TransactionFormContent(
                ui = ui,
                savedVisible = emptyList(),
                localTime = localTime,
                amountFocus = focus,
                onType = {},
                onCurrency = {},
                onAmountMode = {},
                onTargetBalance = {},
                onAmount = {},
                onManualRate = {},
                onWallet = {},
                onToWallet = {},
                onCategoryToggle = {},
                onSplitEvenly = {},
                onSplitAllocationChange = { _, _ -> },
                onTimeOfDay = { _, _ -> },
                onNote = {},
                onRemoveSavedAttachment = {},
                onRemovePendingAttachment = {},
                onOpenDate = {},
                onOpenTime = {},
                onOpenAttachmentSources = {},
                onOpenSavedAttachment = {},
                onOpenPendingAttachment = {},
                onAddWallet = {},
                onManageCategories = {},
                onAddCategory = {},
            )
        }
    }
}