package com.andreas.xenon.feature.goals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.toUtcPickerMillis
import com.andreas.xenon.core.time.utcPickerMillisToLocalDate
import com.andreas.xenon.core.ui.attachments.readGoalPhoto
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.input.MonthPickerDialog
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.GoalPriority
import java.time.LocalDate
import java.time.YearMonth
import kotlinx.coroutines.launch

/** Form impian: judul, deskripsi, harga, prioritas, target bulan atau tanggal, dan foto. */
@Composable
fun GoalFormScreen(
    vm: GoalFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val pickPhoto = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) scope.launch { vm.onPhotoPicked(readGoalPhoto(context, uri)) }
    }
    GoalFormContent(
        ui = ui,
        firstMonth = vm.firstMonth,
        lastMonth = vm.lastMonth,
        onBack = onBack,
        onTitle = vm::onTitle,
        onDescription = vm::onDescription,
        onPrice = vm::onPrice,
        onPriority = vm::onPriority,
        onTargetKind = vm::onTargetKind,
        onTargetMonth = vm::onTargetMonth,
        onTargetDate = vm::onTargetDate,
        onPickPhoto = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
        onRemovePhoto = vm::onPhotoRemoved,
        onSave = vm::save,
        onAskDelete = vm::askDelete,
        onDelete = vm::delete,
    )
}

@Composable
internal fun GoalFormContent(
    ui: GoalFormUi,
    firstMonth: YearMonth,
    lastMonth: YearMonth,
    onBack: () -> Unit,
    onTitle: (String) -> Unit,
    onDescription: (String) -> Unit,
    onPrice: (String) -> Unit,
    onPriority: (GoalPriority) -> Unit,
    onTargetKind: (GoalTargetKind) -> Unit,
    onTargetMonth: (YearMonth) -> Unit,
    onTargetDate: (LocalDate) -> Unit,
    onPickPhoto: () -> Unit,
    onRemovePhoto: () -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    var pickingMonth by remember { mutableStateOf(false) }
    var pickingDate by remember { mutableStateOf(false) }

    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val priorityLabels = GoalPriority.entries.associateWith { stringResource(it.labelRes()) }
    val targetLabels = GoalTargetKind.entries.associateWith {
        stringResource(
            when (it) {
                GoalTargetKind.NONE -> R.string.goals_target_none
                GoalTargetKind.MONTH -> R.string.goals_target_month
                GoalTargetKind.DAY -> R.string.goals_target_day
            },
        )
    }

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.goals_edit_title else R.string.goals_new_title),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = onSave,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = ui.loaded,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.goals_delete),
                    onClick = { onAskDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        AppCard {
                AppTextField(
                    value = ui.title,
                    onValueChange = onTitle,
                    label = stringResource(R.string.goals_field_title),
                    placeholder = stringResource(R.string.goals_field_title_placeholder),
                )
                AppTextField(
                    value = ui.description,
                    onValueChange = onDescription,
                    label = stringResource(R.string.goals_field_description),
                    singleLine = false,
                )
                MoneyField(
                    label = stringResource(R.string.goals_field_price),
                    digits = ui.priceDigits,
                    onDigitsChange = onPrice,
                )
            }
            AppCard {
                FormSection(stringResource(R.string.goals_field_priority)) {
                    SegmentedChoice(
                        items = GoalPriority.entries,
                        selected = ui.priority,
                        label = { priorityLabels.getValue(it) },
                        onSelect = onPriority,
                    )
                }
                FormSection(stringResource(R.string.goals_field_target)) {
                    SegmentedChoice(
                        items = GoalTargetKind.entries,
                        selected = ui.targetKind,
                        label = { targetLabels.getValue(it) },
                        onSelect = onTargetKind,
                    )
                    when (ui.targetKind) {
                        GoalTargetKind.NONE -> InfoNote(stringResource(R.string.goals_target_none_value))
                        GoalTargetKind.MONTH -> ListRow(
                            title = DateFormat.monthYear(ui.targetMonth),
                            subtitle = stringResource(R.string.goals_target_pick_month),
                            onClick = { pickingMonth = true },
                            trailing = { Chevron() },
                        )
                        GoalTargetKind.DAY -> ListRow(
                            title = DateFormat.day(ui.targetDate),
                            subtitle = stringResource(R.string.goals_target_pick_day),
                            onClick = { pickingDate = true },
                            trailing = { Chevron() },
                        )
                    }
                }
            }
            GoalPhotoCard(
                photo = ui.photo,
                onPick = onPickPhoto,
                onRemove = onRemovePhoto,
            )
    }

    if (pickingMonth) {
        MonthPickerDialog(
            title = stringResource(R.string.goals_target_pick_month),
            selected = ui.targetMonth,
            first = firstMonth,
            last = lastMonth,
            onSelect = {
                onTargetMonth(it)
                pickingMonth = false
            },
            onDismiss = { pickingMonth = false },
        )
    }
    if (pickingDate) {
        AppDatePickerDialog(
            initialMillis = ui.targetDate.toUtcPickerMillis(),
            onConfirm = { onTargetDate(utcPickerMillisToLocalDate(it)) },
            onDismiss = { pickingDate = false },
        )
    }
    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.goals_delete_title),
            text = stringResource(R.string.goals_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = onDelete,
            onDismiss = { onAskDelete(false) },
            destructive = true,
        )
    }
}

@XenonScreenPreview
@Composable
private fun GoalFormContentPreview() {
    val month = YearMonth.of(2027, 6)
    XenonTheme {
        GoalFormContent(
            ui = GoalFormUi(
                loaded = true,
                title = "Dana Darurat",
                description = "Target 6 bulan pengeluaran rutin",
                priceDigits = "30000000",
                priority = GoalPriority.PRIMARY,
                targetKind = GoalTargetKind.MONTH,
                targetMonth = month,
                targetDate = LocalDate.of(2027, 6, 1),
            ),
            firstMonth = YearMonth.of(2026, 12),
            lastMonth = YearMonth.of(2031, 12),
            onBack = {},
            onTitle = {},
            onDescription = {},
            onPrice = {},
            onPriority = {},
            onTargetKind = {},
            onTargetMonth = {},
            onTargetDate = {},
            onPickPhoto = {},
            onRemovePhoto = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
