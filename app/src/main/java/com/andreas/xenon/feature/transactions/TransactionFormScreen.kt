@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.transactions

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
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.size
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.components.container
import com.andreas.xenon.core.ui.components.onContainer
import com.andreas.xenon.core.ui.components.WalletAvatar
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.feature.settings.CategoryEditorSheet
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.Wallet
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
import com.andreas.xenon.R
import com.andreas.xenon.core.time.Periods
import com.andreas.xenon.core.ui.attachments.newCameraTarget
import com.andreas.xenon.core.ui.attachments.openAttachment
import com.andreas.xenon.core.ui.attachments.readAttachments
import com.andreas.xenon.core.ui.components.ActionIcon
import com.andreas.xenon.core.ui.components.AmountEntry
import com.andreas.xenon.core.ui.components.AppButton
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.BottomActionBar
import com.andreas.xenon.core.ui.components.ConfirmDialog
import com.andreas.xenon.core.ui.components.DetailScaffold
import com.andreas.xenon.core.ui.components.ErrorBanner
import com.andreas.xenon.core.ui.components.SegmentedChoice
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.AttachmentFile
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.usecase.TransactionRules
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
    var showAddCategory by remember { mutableStateOf(false) }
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
                AppButton(
                    stringResource(R.string.common_save),
                    vm::save,
                    modifier = Modifier.fillMaxWidth(),
                    loading = ui.busy,
                    enabled = !ui.busy && ui.isSplitBalanced,
                )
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
                if (ui.type != TxType.TRANSFER) {
                    val modeLabels = mapOf(
                        AmountEntryMode.DIRECT to stringResource(R.string.tx_amount_mode_direct),
                        AmountEntryMode.DELTA to stringResource(R.string.tx_amount_mode_delta),
                    )
                    SegmentedChoice(
                        items = listOf(AmountEntryMode.DIRECT, AmountEntryMode.DELTA),
                        selected = ui.amountMode,
                        label = { modeLabels.getValue(it) },
                        onSelect = vm::onAmountMode,
                    )
                }

                val currentWallet = ui.wallets.firstOrNull { it.id == ui.walletId }
                val currentBalance = ui.walletBalances[ui.walletId] ?: Money.ZERO

                if (ui.amountMode == AmountEntryMode.DELTA && ui.type != TxType.TRANSFER) {
                    DeltaAmountSection(
                        ui = ui,
                        currentWallet = currentWallet,
                        currentBalance = currentBalance,
                        onTargetBalanceChange = vm::onTargetBalance,
                        focusRequester = amountFocus,
                        accent = accentOf(ui.type),
                    )
                } else {
                    DirectAmountSection(
                        ui = ui,
                        currentWallet = currentWallet,
                        currentBalance = currentBalance,
                        onAmountChange = vm::onAmount,
                        focusRequester = amountFocus,
                        accent = accentOf(ui.type),
                    )
                }

                if (ui.currency != com.andreas.xenon.domain.model.Currency.IDR) {
                    FxSection(ui = ui, onManualRate = vm::onManualRate)
                }
            }
            WalletCategorySection(
                vm = vm,
                ui = ui,
                onAddWallet = onAddWallet,
                onManageCategories = onManageCategories,
                onAddCategory = { showAddCategory = true },
            )
            if (ui.type != TxType.TRANSFER && ui.selectedCategoryIds.size > 1) {
                CategorySplitsSection(ui = ui, vm = vm)
            }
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

    if (showAddCategory) {
        CategoryEditorSheet(
            initial = null,
            defaultKind = if (ui.type == TxType.INCOME) CategoryKind.INCOME else CategoryKind.EXPENSE,
            onSave = { _, name, kind, icon, color ->
                vm.createCategory(name, kind, icon, color) {
                    showAddCategory = false
                }
            },
            onDismiss = { showAddCategory = false },
        )
    }
}


@Composable
private fun DirectAmountSection(
    ui: TransactionFormViewModel.Ui,
    currentWallet: Wallet?,
    currentBalance: Money,
    onAmountChange: (String) -> Unit,
    focusRequester: FocusRequester,
    accent: Color,
) {
    AmountEntry(
        digits = ui.amountDigits,
        onDigitsChange = onAmountChange,
        accent = accent,
        focusRequester = focusRequester,
        prefix = if (ui.currency == Currency.IDR) "Rp" else ui.currency.name,
    )
    if (ui.type != TxType.TRANSFER && currentWallet != null && ui.amountDigits.isNotEmpty()) {
        val amount = MoneyInput.parse(ui.amountDigits)?.minor ?: 0L
        val resultingMinor = when (ui.type) {
            TxType.EXPENSE -> currentBalance.minor - amount
            TxType.INCOME -> currentBalance.minor + amount
            TxType.TRANSFER -> currentBalance.minor
        }
        val resultingMoney = Money(resultingMinor)
        Text(
            text = stringResource(
                R.string.tx_delta_preview_direct,
                currentWallet.name,
                resultingMoney.formatRupiah(),
            ),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xxs),
        )
    }
}

@Composable
private fun DeltaAmountSection(
    ui: TransactionFormViewModel.Ui,
    currentWallet: Wallet?,
    currentBalance: Money,
    onTargetBalanceChange: (String) -> Unit,
    focusRequester: FocusRequester,
    accent: Color,
) {
    val walletLabel = buildAnnotatedString {
        append(stringResource(R.string.tx_delta_current_balance_prefix))
        append(" ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
            append(currentWallet?.name ?: "-")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        currentWallet?.let {
            WalletAvatar(it.type, it.colorHex, size = BadgeSize.Medium)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = walletLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = currentBalance.formatRupiah(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    AmountEntry(
        label = stringResource(R.string.tx_delta_target_label),
        digits = ui.targetBalanceDigits,
        onDigitsChange = onTargetBalanceChange,
        accent = accent,
        focusRequester = focusRequester,
        error = ui.deltaError?.asString(),
        prefix = if (ui.currency == Currency.IDR) "Rp" else ui.currency.name,
    )

    if (ui.targetBalanceDigits.isNotEmpty() && ui.deltaError == null && ui.amountDigits.isNotEmpty()) {
        val deltaAmount = MoneyInput.parse(ui.amountDigits)?.formatRupiah() ?: "Rp 0"
        val targetAmount = MoneyInput.parse(ui.targetBalanceDigits)?.formatRupiah() ?: "Rp 0"
        val isExpense = ui.type == TxType.EXPENSE
        val badgeTone = if (isExpense) Tone.Rose else Tone.Mint
        val resultTitle = if (isExpense) {
            stringResource(R.string.tx_delta_result_expense, deltaAmount)
        } else {
            stringResource(R.string.tx_delta_result_income, deltaAmount)
        }
        val resultDetail = stringResource(
            R.string.tx_delta_diff_detail,
            currentBalance.formatRupiah(),
            targetAmount,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(badgeTone.container())
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                imageVector = if (isExpense) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = badgeTone.onContainer(),
                modifier = Modifier.size(20.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resultTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeTone.onContainer(),
                )
                Text(
                    text = resultDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = badgeTone.onContainer().copy(alpha = 0.8f),
                )
            }
        }
    } else if (ui.targetBalanceDigits.isEmpty()) {
        Text(
            text = stringResource(R.string.tx_delta_target_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = Spacing.xxs),
        )
    }
}
