package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.finance.BalanceHero
import com.andreas.xenon.core.ui.components.input.PillChip
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.debt.HutangFilter
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter

@Composable
internal fun HutangHeroCard(
    ui: HutangUi,
    onPayMonth: () -> Unit,
) {
    BalanceHero(
        title = stringResource(R.string.hutang_summary_outstanding),
        amount = ui.outstanding,
        icon = Icons.Rounded.Payments,
        footer = if (ui.items.isNotEmpty()) {
            {
                Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                    ui.stats?.let { stats ->
                        KeyValueRow(
                            label = stringResource(R.string.hutang_stats_due_month),
                            value = stats.dueThisMonth.formatRupiah(),
                        )
                    }
                    if (ui.overdueCount > 0 || ui.nextDue != null) {
                        BadgeRow {
                            if (ui.overdueCount > 0) {
                                StatusPill(
                                    text = stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount),
                                    tone = Tone.Rose,
                                    dot = true,
                                )
                            }
                            ui.nextDue?.let { next ->
                                StatusPill(
                                    text = stringResource(R.string.hutang_badge_due, DateFormat.day(next)),
                                    tone = Tone.Neutral,
                                )
                            }
                        }
                    }
                    if (ui.monthlyPayable.isNotEmpty()) {
                        PayMonthButton(
                            count = ui.monthlyPayable.size,
                            creditor = ui.filter.creditor,
                            onClick = onPayMonth,
                        )
                    }
                }
            }
        } else {
            null
        },
    )
}

@Composable
internal fun HutangQuickFilters(
    filter: HutangFilter,
    onStatus: (HutangStatusFilter) -> Unit,
    onOpenFilters: () -> Unit,
    onClear: () -> Unit,
) {
    val activeCount = filter.activeCount()
    val filterLabel = if (activeCount > 0) {
        stringResource(R.string.hutang_filter_button_active, activeCount)
    } else {
        stringResource(R.string.hutang_filter_button)
    }
    LazyRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        item(key = "openSheet") {
            PillChip(
                label = filterLabel,
                selected = filter.isActive,
                onClick = onOpenFilters,
                leading = {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        modifier = Modifier.size(Sizes.iconXSmall),
                    )
                },
            )
        }
        items(HutangStatusFilter.entries, key = { it.name }) { status ->
            PillChip(
                label = status.label(),
                selected = filter.status == status,
                onClick = { onStatus(status) },
            )
        }
        if (filter.isActive) {
            item(key = "reset") {
                PillChip(
                    label = stringResource(R.string.hutang_filter_clear),
                    selected = false,
                    onClick = onClear,
                    leading = {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconXSmall),
                        )
                    },
                )
            }
        }
    }
}
