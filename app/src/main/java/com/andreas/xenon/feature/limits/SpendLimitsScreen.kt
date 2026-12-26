package com.andreas.xenon.feature.limits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatCompact
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.PeriodWindow
import com.andreas.xenon.domain.model.SpendLimit
import com.andreas.xenon.domain.model.SpendLimitPeriod
import java.time.LocalDate
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.icons.XenonIcons
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.UsageProgressBar
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitStatus

/** Daftar batas pengeluaran beserta pemakaiannya pada periode berjalan. Tekan baris untuk mengubah atau menghapus. */
@Composable
fun SpendLimitsScreen(
    vm: SpendLimitsListViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    SpendLimitsContent(
        statuses = statuses,
        onBack = onBack,
        onAdd = onAdd,
        onOpen = onOpen,
    )
}

@Composable
internal fun SpendLimitsContent(
    statuses: List<SpendLimitStatus>?,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    DetailScaffold(
        title = stringResource(R.string.limit_title),
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.limit_add), onAdd) },
    ) { padding ->
        val list = statuses
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.xxxl),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(Spacing.lg, Alignment.CenterVertically),
            ) {
                IconBadge(XenonIcons.SpendLimit, Tone.Mint, size = BadgeSize.Hero)
                Text(
                    text = stringResource(R.string.limit_empty_title),
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                    textAlign = TextAlign.Center,
                )
            }
            else -> LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(padding),
                contentPadding = PaddingValues(
                    start = Spacing.gutter,
                    end = Spacing.gutter,
                    top = Spacing.sm,
                    bottom = Spacing.fabClearance,
                ),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                item(key = "note") {
                    InfoNote(stringResource(R.string.limit_note))
                }
                items(list, key = { it.limit.id }) { status ->
                    LimitListRow(status) { onOpen(status.limit.id) }
                }
            }
        }
    }
}

@Composable
private fun LimitListRow(status: SpendLimitStatus, onClick: () -> Unit) {
    val limit = status.limit
    val tone = status.level.tone()
    ListRow(
        title = limit.categoryName,
        subtitleContent = {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                BadgeRow { StatusPill(limit.periodLabel()) }
                Text(
                    status.window.label(),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    status.message(),
                    style = MaterialTheme.typography.bodySmall,
                    color = if (status.level == SpendLimitLevel.OK) {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    } else {
                        tone.onContainer()
                    },
                )
                UsageProgressBar(status.usageFraction(), tone.onContainer())
            }
        },
        trailing = {
            Text(
                stringResource(
                    R.string.limit_used,
                    status.spent.formatCompact(),
                    limit.amount.formatCompact(),
                ),
                style = MaterialTheme.typography.labelMedium,
            )
            Chevron()
        },
        onClick = onClick,
    )
}

@XenonScreenPreview
@Composable
private fun SpendLimitsContentPreview() {
    val window = PeriodWindow(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
    XenonTheme {
        SpendLimitsContent(
            statuses = listOf(
                SpendLimitStatus(
                    limit = SpendLimit(1L, 1L, "Makan", Money(1_500_000L), SpendLimitPeriod.MONTHLY),
                    spent = Money(950_000L),
                    window = window,
                    level = SpendLimitLevel.OK,
                ),
                SpendLimitStatus(
                    limit = SpendLimit(2L, 2L, "Hiburan", Money(500_000L), SpendLimitPeriod.MONTHLY),
                    spent = Money(420_000L),
                    window = window,
                    level = SpendLimitLevel.NEAR,
                ),
            ),
            onBack = {},
            onAdd = {},
            onOpen = {},
        )
    }
}
