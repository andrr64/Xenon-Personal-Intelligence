package com.andreas.smartmoney.feature.limits

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatCompact
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.onContainer
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.SpendLimitLevel
import com.andreas.smartmoney.domain.model.SpendLimitStatus

/** Daftar batas pengeluaran beserta pemakaiannya pada periode berjalan. Tekan baris untuk mengubah atau menghapus. */
@Composable
fun SpendLimitsScreen(
    vm: SpendLimitsListViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val statuses by vm.statuses.collectAsStateWithLifecycle()
    DetailScaffold(
        title = stringResource(R.string.limit_title),
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.limit_add), onAdd) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            val list = statuses
            when {
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyHint(
                    title = stringResource(R.string.limit_empty_title),
                    message = stringResource(R.string.limit_empty_message),
                    icon = Icons.Rounded.Speed,
                    action = EmptyAction(stringResource(R.string.limit_add), onAdd, Icons.Rounded.Add),
                )
                else -> {
                    InfoNote(stringResource(R.string.limit_note))
                    ListCard {
                        list.forEach { status -> LimitListRow(status) { onOpen(status.limit.id) } }
                    }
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
                BadgeRow { StatusPill(stringResource(limit.period.labelRes())) }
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
                UsageBar(status.fraction(), tone.onContainer())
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

/** Batang pemakaian: latar tipis dengan bagian terpakai berwarna. */
@Composable
private fun UsageBar(fraction: Float, color: Color) {
    Box(
        Modifier
            .fillMaxWidth()
            .height(Spacing.xs)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh),
    ) {
        Box(
            Modifier
                .fillMaxWidth(fraction)
                .fillMaxHeight()
                .background(color),
        )
    }
}
