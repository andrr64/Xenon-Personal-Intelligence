package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.input.PillChip
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.debt.HutangFilter
import com.andreas.xenon.domain.usecase.debt.HutangStatusFilter

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun HutangHeroCard(
    ui: HutangUi,
    onOpenStats: () -> Unit,
    onPayMonth: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AppCard(spacing = Spacing.md) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.Top,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = stringResource(R.string.hutang_summary_outstanding),
                    style = MaterialTheme.typography.labelLarge,
                    color = scheme.onSurfaceVariant,
                )
                Text(
                    text = ui.outstanding.formatRupiah(),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold,
                )
            }
            if (ui.items.isNotEmpty()) {
                Surface(
                    modifier = Modifier
                        .clip(ControlShape)
                        .clickable(onClick = onOpenStats),
                    shape = ControlShape,
                    color = scheme.secondaryContainer,
                    contentColor = scheme.onSecondaryContainer,
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Spacing.md, vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Insights,
                            contentDescription = null,
                            modifier = Modifier.size(Sizes.iconXSmall),
                        )
                        Text(
                            text = stringResource(R.string.hutang_stats_button),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }
        BadgeRow {
            ui.stats?.let { stats ->
                StatusPill(
                    text = "${stringResource(R.string.hutang_stats_due_month)}: ${stats.dueThisMonth.formatRupiah()}",
                    tone = Tone.Sky,
                )
            }
            if (ui.overdueCount > 0) {
                StatusPill(
                    text = stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount),
                    tone = Tone.Rose,
                )
            }
            ui.nextDue?.let { next ->
                StatusPill(
                    text = stringResource(R.string.hutang_badge_due, DateFormat.day(next)),
                    tone = Tone.Neutral,
                )
            }
        }
        if (ui.monthlyPayable.isNotEmpty()) {
            PayMonthButton(count = ui.monthlyPayable.size, creditor = ui.filter.creditor, onClick = onPayMonth)
        }
    }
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
