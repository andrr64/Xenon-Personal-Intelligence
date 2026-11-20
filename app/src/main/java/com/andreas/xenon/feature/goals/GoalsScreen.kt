package com.andreas.xenon.feature.goals

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.attachments.rememberGoalPhoto
import com.andreas.xenon.core.ui.components.AddFab
import com.andreas.xenon.core.ui.components.BadgeRow
import com.andreas.xenon.core.ui.components.Chevron
import com.andreas.xenon.core.ui.components.DetailScaffold
import com.andreas.xenon.core.ui.components.EmptyAction
import com.andreas.xenon.core.ui.components.EmptyHint
import com.andreas.xenon.core.ui.components.IconBadge
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.ListRow
import com.andreas.xenon.core.ui.components.LoadingBox
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.Goal

/** Daftar impian, diurutkan menurut prioritas. Tekan baris untuk mengubah atau menghapus. */
@Composable
fun GoalsScreen(
    vm: GoalsListViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val items by vm.items.collectAsStateWithLifecycle()
    DetailScaffold(
        title = stringResource(R.string.goals_title),
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.goals_add), onAdd) },
    ) { padding ->
        val list = items
        when {
            list == null -> LoadingBox(Modifier.padding(padding))
            list.isEmpty() -> Column(
                Modifier
                    .fillMaxSize()
                    .padding(padding)
                    .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            ) {
                EmptyHint(
                    title = stringResource(R.string.goals_empty_title),
                    message = stringResource(R.string.goals_empty_message),
                    icon = Icons.Rounded.Star,
                    action = EmptyAction(stringResource(R.string.goals_add), onAdd, Icons.Rounded.Add),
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
                    InfoNote(stringResource(R.string.goals_note))
                }
                items(list, key = { it.id }) { goal ->
                    GoalListRow(goal, vm) { onOpen(goal.id) }
                }
            }
        }
    }
}

@Composable
private fun GoalListRow(goal: Goal, vm: GoalsListViewModel, onClick: () -> Unit) {
    val target = goal.target.summaryOrNull()
    ListRow(
        title = goal.title,
        leading = { GoalThumbnail(goal, vm) },
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(goal.priority.labelRes()), tone = goal.priority.tone())
                target?.let { StatusPill(it) }
            }
        },
        trailing = {
            Text(goal.price.formatRupiah(), style = MaterialTheme.typography.titleSmall)
            Chevron()
        },
        onClick = onClick,
    )
}

/** Foto impian kalau ada, atau lencana ikon berwarna prioritas. Foto dibaca per baris saat tampil. */
@Composable
private fun GoalThumbnail(goal: Goal, vm: GoalsListViewModel) {
    val bytes by produceState<ByteArray?>(initialValue = null, goal.id, goal.hasPhoto) {
        value = if (goal.hasPhoto) vm.photoOf(goal.id) else null
    }
    val bitmap = rememberGoalPhoto(bytes)
    if (bitmap != null) {
        Image(
            bitmap = bitmap,
            contentDescription = stringResource(R.string.goals_photo_content),
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(BadgeSize.Medium.box).clip(MaterialTheme.shapes.medium),
        )
    } else {
        IconBadge(Icons.Rounded.Star, goal.priority.tone(), size = BadgeSize.Medium)
    }
}
