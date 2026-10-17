package com.andreas.smartmoney.feature.recurring

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.BadgeRow
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.RecurringRule
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.repository.RecurringRepository
import com.andreas.smartmoney.feature.future.shortLabel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.YearMonth

class RecurringListViewModel(recurring: RecurringRepository) : ViewModel() {
    /** Null selama data belum terbaca. */
    val rules: StateFlow<List<RecurringRule>?> = recurring.observe()
        .map<List<RecurringRule>, List<RecurringRule>?> { it }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}

/** Daftar transaksi berulang. Setiap baris menampilkan jenis, tanggal, dan rentang bulannya. */
@Composable
fun RecurringListScreen(
    vm: RecurringListViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpen: (Long) -> Unit,
) {
    val rules by vm.rules.collectAsStateWithLifecycle()
    DetailScaffold(
        title = stringResource(R.string.recurring_title),
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.recurring_add), onAdd) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            val list = rules
            when {
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyHint(
                    title = stringResource(R.string.recurring_empty_title),
                    message = stringResource(R.string.recurring_empty_message),
                    icon = Icons.Rounded.Repeat,
                    action = EmptyAction(stringResource(R.string.recurring_empty_action), onAdd, Icons.Rounded.Add),
                )
                else -> ListCard {
                    list.forEachIndexed { index, rule ->
                        if (index > 0) ListDivider()
                        RuleRow(rule) { onOpen(rule.id) }
                    }
                }
            }
            InfoNote(stringResource(R.string.recurring_form_note))
        }
    }
}

@Composable
private fun RuleRow(rule: RecurringRule, onClick: () -> Unit) {
    ListRow(
        title = rule.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.recurring_badge_day, rule.dayOfMonth))
                StatusPill(
                    stringResource(R.string.recurring_badge_range, rule.startMonth.compact(), rule.endMonth.compact()),
                )
            }
        },
        leading = {
            IconBadge(Icons.Rounded.Repeat, if (rule.type == TxType.INCOME) Tone.Mint else Tone.Rose)
        },
        trailing = {
            AmountText(rule.amount, type = rule.type)
            Chevron()
        },
        onClick = onClick,
    )
}

/** Bulan singkat dengan tahun, mis. Okt 2026, agar muat di badge. */
private fun YearMonth.compact(): String = "${shortLabel()} $year"
