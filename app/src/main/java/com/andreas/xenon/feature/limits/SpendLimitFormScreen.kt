package com.andreas.xenon.feature.limits

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.CategoryPicker
import com.andreas.xenon.core.ui.components.feedback.ConfirmDialog
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.domain.model.SpendLimitPeriod

/** Form batas pengeluaran: kategori, jumlah batas, dan periodenya. */
@Composable
fun SpendLimitFormScreen(
    vm: SpendLimitFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }
    SpendLimitFormContent(
        ui = ui,
        onBack = onBack,
        onCategory = vm::onCategory,
        onAmount = vm::onAmount,
        onPeriod = vm::onPeriod,
        onSave = vm::save,
        onAskDelete = vm::askDelete,
        onDelete = vm::delete,
    )
}

@Composable
internal fun SpendLimitFormContent(
    ui: SpendLimitFormUi,
    onBack: () -> Unit,
    onCategory: (Long) -> Unit,
    onAmount: (String) -> Unit,
    onPeriod: (SpendLimitPeriod) -> Unit,
    onSave: () -> Unit,
    onAskDelete: (Boolean) -> Unit,
    onDelete: () -> Unit,
) {
    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val periodLabels = SpendLimitPeriod.entries.associateWith { stringResource(it.labelRes()) }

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
                Text(stringResource(R.string.limit_field_category), style = MaterialTheme.typography.titleSmall)
                CategoryPicker(
                    categories = ui.categories,
                    selectedId = ui.categoryId,
                    onSelect = onCategory,
                )
                MoneyField(
                    label = stringResource(R.string.limit_field_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = onAmount,
                )
            }
            AppCard {
                Text(stringResource(R.string.limit_field_period), style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(
                    items = SpendLimitPeriod.entries,
                    selected = ui.period,
                    label = { periodLabels.getValue(it) },
                    onSelect = onPeriod,
                )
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
                period = SpendLimitPeriod.MONTHLY,
            ),
            onBack = {},
            onCategory = {},
            onAmount = {},
            onPeriod = {},
            onSave = {},
            onAskDelete = {},
            onDelete = {},
        )
    }
}
