package com.andreas.xenon.feature.limits

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.CategoryEditorSheet
import com.andreas.xenon.core.ui.components.input.CategoryPicker
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.layout.FormSection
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
        onPeriod = vm::onPeriod,
        onAnchorDay = vm::onAnchorDay,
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
    onPeriod: (SpendLimitPeriod) -> Unit,
    onAnchorDay: (Int) -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val periodLabels = SpendLimitPeriod.entries.associateWith { stringResource(it.labelRes()) }
    val dayOptions = remember { (SpendLimitRules.MIN_ANCHOR_DAY..SpendLimitRules.MAX_ANCHOR_DAY).toList() }
    val dayLabels = dayOptions.associateWith { stringResource(R.string.limit_anchor_day_option, it) }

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
            FormSection(stringResource(R.string.limit_field_period)) {
                SegmentedChoice(
                    items = SpendLimitPeriod.entries,
                    selected = ui.period,
                    label = { periodLabels.getValue(it) },
                    onSelect = onPeriod,
                )
            }
            if (ui.period == SpendLimitPeriod.CUSTOM_DATE) {
                Dropdown(
                    label = stringResource(R.string.limit_field_anchor_day),
                    items = dayOptions,
                    selected = ui.anchorDay,
                    itemLabel = { dayLabels.getValue(it) },
                    onSelect = onAnchorDay,
                    modifier = Modifier.fillMaxWidth(),
                )
                val previewWindow = remember(ui.today, ui.anchorDay) {
                    SpendLimitRules.windowOf(SpendLimitPeriod.CUSTOM_DATE, ui.today, ui.anchorDay)
                }
                InfoNote(
                    text = stringResource(R.string.limit_anchor_day_preview, previewWindow.label()),
                )
            }
        }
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
                anchorDay = 31,
                today = LocalDate.of(2026, 2, 15),
            ),
            onBack = {},
            onCategory = {},
            onAddCategory = {},
            onAmount = {},
            onPeriod = {},
            onAnchorDay = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
