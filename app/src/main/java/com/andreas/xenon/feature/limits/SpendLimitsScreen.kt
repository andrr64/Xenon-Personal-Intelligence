package com.andreas.xenon.feature.limits

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatCompact
import com.andreas.xenon.core.money.percentOf
import com.andreas.xenon.core.ui.components.feedback.CategoryAvatar
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.UsageProgressBar
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.layout.LoadingBox
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.icons.XenonIcons
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.PeriodWindow
import com.andreas.xenon.domain.model.SpendLimit
import com.andreas.xenon.domain.model.SpendLimitLevel
import com.andreas.xenon.domain.model.SpendLimitPeriod
import com.andreas.xenon.domain.model.SpendLimitStatus
import java.time.LocalDate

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
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                ) {
                    Text(
                        text = stringResource(R.string.limit_empty_title),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        textAlign = TextAlign.Center,
                    )
                    Text(
                        text = stringResource(R.string.limit_empty_message),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                    )
                }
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
    val progressColor = if (status.isUpcoming) MaterialTheme.colorScheme.onSurfaceVariant else tone.onContainer()
    val percent = status.spent.percentOf(limit.amount)
    AppCard(
        onClick = onClick,
        spacing = Spacing.sm,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            CategoryAvatar(
                iconKey = limit.categoryIconKey,
                colorHex = limit.categoryColorHex,
                size = BadgeSize.Medium,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
            ) {
                Text(
                    text = limit.categoryName,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = status.window.label(),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            Chevron()
        }
        BadgeRow {
            StatusPill(limit.periodLabel())
            if (status.isUpcoming) {
                StatusPill(stringResource(R.string.limit_upcoming_badge), tone = Tone.Neutral)
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Text(
                text = stringResource(
                    R.string.limit_used,
                    status.spent.formatCompact(),
                    limit.amount.formatCompact(),
                ),
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                softWrap = false,
            )
            Text(
                text = "$percent%",
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = progressColor,
                softWrap = false,
            )
        }
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            UsageProgressBar(status.usageFraction(), progressColor)
            Text(
                text = status.message(),
                style = MaterialTheme.typography.bodySmall,
                color = if (status.isUpcoming || status.level == SpendLimitLevel.OK) {
                    MaterialTheme.colorScheme.onSurfaceVariant
                } else {
                    tone.onContainer()
                },
            )
        }
    }
}

@XenonScreenPreview
@Composable
private fun SpendLimitsContentPreview() {
    val monthlyWindow = PeriodWindow(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 31))
    val weeklyWindow = PeriodWindow(LocalDate.of(2026, 12, 23), LocalDate.of(2026, 12, 29))
    val upcomingWindow = PeriodWindow(LocalDate.of(2027, 1, 31), LocalDate.of(2027, 2, 27))
    XenonTheme {
        SpendLimitsContent(
            statuses = listOf(
                SpendLimitStatus(
                    limit = SpendLimit(1L, 1L, "Makan", Money(1_500_000L), SpendLimitPeriod.MONTHLY),
                    spent = Money(950_000L),
                    window = monthlyWindow,
                    level = SpendLimitLevel.OK,
                ),
                SpendLimitStatus(
                    limit = SpendLimit(
                        2L,
                        2L,
                        "Hiburan",
                        Money(500_000L),
                        SpendLimitPeriod.CUSTOM_WEEKLY,
                        anchorDate = LocalDate.of(2026, 12, 23),
                    ),
                    spent = Money(420_000L),
                    window = weeklyWindow,
                    level = SpendLimitLevel.NEAR,
                ),
                SpendLimitStatus(
                    limit = SpendLimit(
                        3L,
                        3L,
                        "Liburan",
                        Money(2_000_000L),
                        SpendLimitPeriod.CUSTOM_DATE,
                        anchorDay = 31,
                        anchorDate = LocalDate.of(2027, 1, 31),
                    ),
                    spent = Money.ZERO,
                    window = upcomingWindow,
                    level = SpendLimitLevel.OK,
                    isUpcoming = true,
                ),
            ),
            onBack = {},
            onAdd = {},
            onOpen = {},
        )
    }
}
