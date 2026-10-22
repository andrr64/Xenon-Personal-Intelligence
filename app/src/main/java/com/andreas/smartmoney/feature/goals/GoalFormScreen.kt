package com.andreas.smartmoney.feature.goals

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.attachments.readGoalPhoto
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.MonthPickerDialog
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.GoalPriority
import com.andreas.smartmoney.feature.future.label
import com.andreas.smartmoney.feature.transactions.TransactionDatePicker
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

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.goals_edit_title else R.string.goals_new_title),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.goals_delete),
                    onClick = { vm.askDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
        bottomBar = {
            BottomActionBar {
                ui.error?.let { ErrorBanner(it.asString()) }
                AppButton(
                    text = stringResource(R.string.common_save),
                    onClick = vm::save,
                    loading = ui.busy,
                    enabled = ui.loaded,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            AppCard {
                AppTextField(
                    value = ui.title,
                    onValueChange = vm::onTitle,
                    label = stringResource(R.string.goals_field_title),
                    placeholder = stringResource(R.string.goals_field_title_placeholder),
                )
                AppTextField(
                    value = ui.description,
                    onValueChange = vm::onDescription,
                    label = stringResource(R.string.goals_field_description),
                    singleLine = false,
                )
                MoneyField(
                    label = stringResource(R.string.goals_field_price),
                    digits = ui.priceDigits,
                    onDigitsChange = vm::onPrice,
                )
            }
            AppCard {
                Text(stringResource(R.string.goals_field_priority), style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(
                    items = GoalPriority.entries,
                    selected = ui.priority,
                    label = { priorityLabels.getValue(it) },
                    onSelect = vm::onPriority,
                )
                Text(stringResource(R.string.goals_field_target), style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(
                    items = GoalTargetKind.entries,
                    selected = ui.targetKind,
                    label = { targetLabels.getValue(it) },
                    onSelect = vm::onTargetKind,
                )
                when (ui.targetKind) {
                    GoalTargetKind.NONE -> Text(
                        stringResource(R.string.goals_target_none_value),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    GoalTargetKind.MONTH -> ListRow(
                        title = ui.targetMonth.label(),
                        subtitle = stringResource(R.string.goals_target_pick_month),
                        onClick = { pickingMonth = true },
                        trailing = { Chevron() },
                    )
                    GoalTargetKind.DAY -> ListRow(
                        title = ui.targetDate.dayLabel(),
                        subtitle = stringResource(R.string.goals_target_pick_day),
                        onClick = { pickingDate = true },
                        trailing = { Chevron() },
                    )
                }
            }
            GoalPhotoCard(
                photo = ui.photo,
                onPick = { pickPhoto.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                onRemove = vm::onPhotoRemoved,
            )
        }
    }

    if (pickingMonth) {
        MonthPickerDialog(
            title = stringResource(R.string.goals_target_pick_month),
            selected = ui.targetMonth,
            first = vm.firstMonth,
            last = vm.lastMonth,
            onSelect = {
                vm.onTargetMonth(it)
                pickingMonth = false
            },
            onDismiss = { pickingMonth = false },
        )
    }
    if (pickingDate) {
        TransactionDatePicker(
            occurredAt = ui.targetDate.toPickerMillis(),
            onPicked = { vm.onTargetDate(pickedDate(it)) },
            onDismiss = { pickingDate = false },
        )
    }
    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.goals_delete_title),
            text = stringResource(R.string.goals_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
