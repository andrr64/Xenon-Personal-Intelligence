package com.andreas.smartmoney.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.DebtUrgency

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun FilterSection(
    ui: HutangUi,
    onStatus: (HutangStatusFilter) -> Unit,
    onKind: (HutangKindFilter) -> Unit,
    onCreditor: (String?) -> Unit,
    onUrgency: (DebtUrgency?) -> Unit,
    onClear: () -> Unit,
) {
    val all = stringResource(R.string.hutang_filter_all)
    val kindLabels = HutangKindFilter.entries.associateWith { it.label() }
    Column {
        SectionLabel(stringResource(R.string.hutang_filter_title), Modifier.padding(horizontal = Spacing.xs))
        AppCard {
            FormSection(stringResource(R.string.hutang_filter_status_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    HutangStatusFilter.entries.forEach { value ->
                        PillChip(label = value.label(), selected = ui.filter.status == value, onClick = { onStatus(value) })
                    }
                }
            }
            FormSection(stringResource(R.string.hutang_filter_kind_label)) {
                SegmentedChoice(
                    items = HutangKindFilter.entries,
                    selected = ui.filter.kind,
                    label = { kindLabels.getValue(it) },
                    onSelect = onKind,
                )
            }
            FormSection(stringResource(R.string.hutang_filter_creditor_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PillChip(label = all, selected = ui.filter.creditor == null, onClick = { onCreditor(null) })
                    ui.creditors.forEach { name ->
                        PillChip(
                            label = name,
                            selected = name.equals(ui.filter.creditor, ignoreCase = true),
                            onClick = { onCreditor(name) },
                        )
                    }
                }
            }
            FormSection(stringResource(R.string.hutang_filter_urgency_label)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    PillChip(label = all, selected = ui.filter.urgency == null, onClick = { onUrgency(null) })
                    DebtUrgency.entries.forEach { urgency ->
                        PillChip(
                            label = urgency.label(),
                            selected = ui.filter.urgency == urgency,
                            onClick = { onUrgency(urgency) },
                        )
                    }
                }
            }
            if (ui.filter.isActive) {
                AppButton(
                    text = stringResource(R.string.hutang_filter_clear),
                    onClick = onClear,
                    variant = ButtonVariant.Outline,
                    size = ButtonSize.Medium,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }
}

@Composable
internal fun HutangStatusFilter.label(): String = stringResource(
    when (this) {
        HutangStatusFilter.SEMUA -> R.string.hutang_filter_all
        HutangStatusFilter.BELUM_LUNAS -> R.string.hutang_status_unpaid
        HutangStatusFilter.LEWAT_TEMPO -> R.string.hutang_status_overdue
        HutangStatusFilter.LUNAS -> R.string.hutang_status_paid
    },
)

@Composable
internal fun HutangKindFilter.label(): String = stringResource(
    when (this) {
        HutangKindFilter.SEMUA -> R.string.hutang_filter_all
        HutangKindFilter.SEKALI -> R.string.hutang_filter_kind_single
        HutangKindFilter.CICILAN -> R.string.hutang_filter_kind_plan
    },
)
