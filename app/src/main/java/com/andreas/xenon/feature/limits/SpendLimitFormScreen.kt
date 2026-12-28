package com.andreas.xenon.feature.limits

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.time.toUtcPickerMillis
import com.andreas.xenon.core.time.utcPickerMillisToLocalDate
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AppDatePickerDialog
import com.andreas.xenon.core.ui.components.input.CategoryEditorSheet
import com.andreas.xenon.core.ui.components.input.CategoryPicker
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.usecase.SpendLimitRules
import java.time.LocalDate

/** Form batas pengeluaran: kategori, jumlah batas, dan periodenya. */
@Composable
fun SpendLimitFormScreen(
    vm: SpendLimitFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    var showAddCategory by remember { mutableStateOf(false) }
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }
    SpendLimitFormContent(
        ui = ui,
        onBack = onBack,
        onCategory = vm::onCategory,
        onAddCategory = { showAddCategory = true },
        onAmount = vm::onAmount,
        onMode = vm::onMode,
        onPeriod = vm::onPeriod,
        onAnchorDate = vm::onAnchorDate,
        onSave = vm::save,
        onAskDelete = vm::askDelete,
        onDelete = vm::delete,
    )
    if (showAddCategory) {
        CategoryEditorSheet(
            initial = null,
            defaultKind = CategoryKind.EXPENSE,
            lockKind = true,
            onSave = { _, name, kind, icon, color ->
                vm.createCategory(name, kind, icon, color) { showAddCategory = false }
            },
            onDismiss = { showAddCategory = false },
        )
    }
}

@Composable
internal fun SpendLimitFormContent(
    ui: SpendLimitFormUi,
    onBack: () -> Unit,
    onCategory: (Long) -> Unit,
    onAddCategory: () -> Unit,
    onAmount: (String) -> Unit,
    onMode: (SpendLimitMode) -> Unit,
    onPeriod: (SpendLimitPeriod) -> Unit,
    onAnchorDate: (LocalDate) -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val modeLabels = mapOf(
        SpendLimitMode.REGULAR to stringResource(R.string.limit_mode_regular),
        SpendLimitMode.CUSTOM to stringResource(R.string.limit_mode_custom),
    )
    val regularPeriods = remember {
        listOf(SpendLimitPeriod.DAILY, SpendLimitPeriod.WEEKLY, SpendLimitPeriod.MONTHLY)
    }
    val customPeriods = remember {
        listOf(SpendLimitPeriod.CUSTOM_WEEKLY, SpendLimitPeriod.CUSTOM_DATE)
    }
    val periodLabels = SpendLimitPeriod.entries.associateWith { stringResource(it.labelRes()) }
    var pickingDate by remember { mutableStateOf(false) }

    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.limit_edit_title else R.string.limit_new_title),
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
                    contentDescription = stringResource(R.string.limit_delete),
                    onClick = { onAskDelete(true) },
                    tint = MaterialTheme.colorScheme.error,
                )
            }
        },
    ) {
        AppCard {
            FormSection(stringResource(R.string.limit_field_category)) {
                CategoryPicker(
                    categories = ui.categories,
                    selectedId = ui.categoryId,
                    onSelect = onCategory,
                    onAddCategory = onAddCategory,
                )
            }
            MoneyField(
                label = stringResource(R.string.limit_field_amount),
                digits = ui.amountDigits,
                onDigitsChange = onAmount,
            )
        }
        AppCard {
            FormSection(stringResource(R.string.limit_field_mode)) {
                SegmentedChoice(
                    items = SpendLimitMode.entries,
                    selected = ui.mode,
                    label = { modeLabels.getValue(it) },
                    onSelect = onMode,
                )
            }
            if (ui.mode == SpendLimitMode.REGULAR) {
                FormSection(stringResource(R.string.limit_field_period)) {
                    SegmentedChoice(
                        items = regularPeriods,
                        selected = ui.period,
                        label = { periodLabels.getValue(it) },
                        onSelect = onPeriod,
                    )
                }
            } else {
                FormSection(stringResource(R.string.limit_field_start_date)) {
                    ListRow(
                        title = DateFormat.day(ui.anchorDate),
                        subtitle = stringResource(R.string.limit_pick_start_date),
                        onClick = { pickingDate = true },
                        trailing = { Chevron() },
                    )
                }
                FormSection(stringResource(R.string.limit_field_recurrence)) {
                    SegmentedChoice(
                        items = customPeriods,
                        selected = ui.period,
                        label = { periodLabels.getValue(it) },
                        onSelect = onPeriod,
                    )
                }
                val previewWindow = remember(ui.period, ui.today, ui.anchorDate) {
                    SpendLimitRules.windowOf(
                        period = ui.period,
                        today = ui.today,
                        anchorDay = ui.anchorDate.dayOfMonth,
                        anchorDate = ui.anchorDate,
                    )
                }
                val upcoming = SpendLimitRules.isUpcoming(previewWindow, ui.today)
                val previewTitle = if (upcoming) {
                    stringResource(R.string.limit_preview_title_upcoming, previewWindow.label())
                } else {
                    stringResource(R.string.limit_preview_title_active, previewWindow.label())
                }
                val previewBody = when (ui.period) {
                    SpendLimitPeriod.CUSTOM_WEEKLY -> if (upcoming) {
                        stringResource(R.string.limit_preview_body_weekly_upcoming, DateFormat.day(ui.anchorDate))
                    } else {
                        stringResource(R.string.limit_preview_body_weekly, DateFormat.day(ui.anchorDate))
                    }
                    else -> if (upcoming) {
                        stringResource(R.string.limit_preview_body_monthly_upcoming, DateFormat.day(ui.anchorDate))
                    } else {
                        stringResource(R.string.limit_preview_body_monthly, ui.anchorDate.dayOfMonth)
                    }
                }
                InfoNote(title = previewTitle, text = previewBody)
            }
        }
    }

    if (pickingDate) {
        AppDatePickerDialog(
            initialMillis = ui.anchorDate.toUtcPickerMillis(),
            onConfirm = { onAnchorDate(utcPickerMillisToLocalDate(it)) },
            onDismiss = { pickingDate = false },
        )
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.limit_delete_title),
            text = stringResource(R.string.limit_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = onDelete,
            onDismiss = { onAskDelete(false) },
            destructive = true,
        )
    }
}

@XenonScreenPreview
@Composable
private fun SpendLimitFormContentPreview() {
    XenonTheme {
        SpendLimitFormContent(
            ui = SpendLimitFormUi(
                loaded = true,
                categories = listOf(
                    Category(1L, "Makan", CategoryKind.EXPENSE, "restaurant", null, systemKey = null, isArchived = false),
                    Category(2L, "Transport", CategoryKind.EXPENSE, "directions_car", null, systemKey = null, isArchived = false),
                ),
                categoryId = 1L,
                amountDigits = "1500000",
                period = SpendLimitPeriod.CUSTOM_DATE,
                anchorDate = LocalDate.of(2026, 1, 31),
                today = LocalDate.of(2026, 2, 15),
            ),
            onBack = {},
            onCategory = {},
            onAddCategory = {},
            onAmount = {},
            onMode = {},
            onPeriod = {},
            onAnchorDate = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
