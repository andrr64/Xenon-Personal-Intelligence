package com.andreas.smartmoney.feature.limits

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
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.BottomActionBar
import com.andreas.smartmoney.core.ui.components.CategoryPicker
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.SpendLimitPeriod

/** Form batas pengeluaran: kategori, jumlah batas, dan periodenya. */
@Composable
fun SpendLimitFormScreen(
    vm: SpendLimitFormViewModel,
    onBack: () -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved, ui.deleted) { if (ui.saved || ui.deleted) onBack() }

    // Label dihitung di sini (konteks Composable), karena SegmentedChoice meminta lambda biasa.
    val periodLabels = SpendLimitPeriod.entries.associateWith { stringResource(it.labelRes()) }

    DetailScaffold(
        title = stringResource(if (ui.isEdit) R.string.limit_edit_title else R.string.limit_new_title),
        onBack = onBack,
        actions = {
            if (ui.isEdit) {
                ActionIcon(
                    icon = Icons.Rounded.Delete,
                    contentDescription = stringResource(R.string.limit_delete),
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
                Text(stringResource(R.string.limit_field_category), style = MaterialTheme.typography.titleSmall)
                CategoryPicker(
                    categories = ui.categories,
                    selectedId = ui.categoryId,
                    onSelect = vm::onCategory,
                )
                MoneyField(
                    label = stringResource(R.string.limit_field_amount),
                    digits = ui.amountDigits,
                    onDigitsChange = vm::onAmount,
                )
            }
            AppCard {
                Text(stringResource(R.string.limit_field_period), style = MaterialTheme.typography.titleSmall)
                SegmentedChoice(
                    items = SpendLimitPeriod.entries,
                    selected = ui.period,
                    label = { periodLabels.getValue(it) },
                    onSelect = vm::onPeriod,
                )
            }
        }
    }

    if (ui.confirmDelete) {
        ConfirmDialog(
            title = stringResource(R.string.limit_delete_title),
            text = stringResource(R.string.limit_delete_text),
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = vm::delete,
            onDismiss = { vm.askDelete(false) },
            destructive = true,
        )
    }
}
