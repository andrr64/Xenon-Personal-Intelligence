package com.andreas.smartmoney.feature.hutang

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.smartmoney.core.ui.components.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Payments
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.LoadingBox
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.usecase.DebtRules
import java.time.LocalDate

/** Daftar semua hutang dan cicilan, dengan ringkasan sisa di atas. Dibuka dari Beranda. */
@Composable
fun HutangScreen(
    vm: HutangViewModel,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onOpenDebt: (Long) -> Unit,
    onOpenPlan: (Long) -> Unit,
) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    DetailScaffold(
        title = stringResource(R.string.hutang_title),
        onBack = onBack,
        floatingActionButton = { AddFab(stringResource(R.string.hutang_add), onAdd) },
    ) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm)
                .padding(bottom = Spacing.fabClearance),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            if (!ui.loaded) {
                LoadingBox()
            } else {
                AppCard {
                    KeyValueRow(stringResource(R.string.hutang_summary_outstanding), ui.outstanding.formatRupiah())
                    KeyValueRow(
                        stringResource(R.string.hutang_summary_overdue),
                        if (ui.overdueCount > 0) stringResource(R.string.hutang_summary_overdue_value, ui.overdueCount) else stringResource(R.string.hutang_summary_none),
                    )
                    KeyValueRow(
                        stringResource(R.string.hutang_summary_next),
                        ui.nextDue?.shortLabel() ?: stringResource(R.string.hutang_summary_none),
                    )
                }

                if (ui.items.isEmpty()) {
                    EmptyHint(
                        title = stringResource(R.string.hutang_empty_title),
                        message = stringResource(R.string.hutang_empty_message),
                        icon = Icons.Rounded.Payments,
                        action = EmptyAction(stringResource(R.string.hutang_empty_action), onAdd, Icons.Rounded.Add),
                    )
                } else {
                    Column {
                        SectionLabel(stringResource(R.string.hutang_list_title), Modifier.padding(horizontal = Spacing.xs))
                        ListCard {
                            ui.items.forEachIndexed { index, item ->
                                if (index > 0) ListDivider()
                                when (item) {
                                    is HutangItem.Single -> SingleRow(item, ui.today) { onOpenDebt(item.debt.id) }
                                    is HutangItem.Plan -> PlanRow(item, ui.today) { onOpenPlan(item.plan.id) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SingleRow(item: HutangItem.Single, today: LocalDate, onClick: () -> Unit) {
    val debt = item.debt
    val status = debtStatus(item.isPaid, DebtRules.isOverdue(debt, today))
    ListRow(
        title = debt.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(debt.creditor, Modifier.weight(1f, fill = false), tone = Tone.Lavender)
                StatusPill(stringResource(R.string.hutang_badge_due, debt.dueDate.shortLabel()))
            }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, if (item.isPaid) Tone.Mint else debt.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(debt.amount)
                StatusPill(status.first, tone = status.second)
            }
            Chevron()
        },
        onClick = onClick,
    )
}

@Composable
private fun PlanRow(item: HutangItem.Plan, today: LocalDate, onClick: () -> Unit) {
    val overdue = item.installments.any { DebtRules.isOverdue(it, today) }
    val status = debtStatus(item.isPaid, overdue)
    ListRow(
        title = item.plan.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.hutang_badge_plan), tone = Tone.Lavender)
                StatusPill(stringResource(R.string.hutang_badge_remaining, item.installments.size - item.paidCount, item.installments.size))
            }
        },
        leading = { IconBadge(Icons.Rounded.CreditCard, if (item.isPaid) Tone.Mint else item.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(item.remaining)
                StatusPill(status.first, tone = status.second)
            }
            Chevron()
        },
        onClick = onClick,
    )
}

/** Teks dan nada status hutang. Lunas diutamakan, lalu lewat tempo, lalu belum lunas. */
@Composable
internal fun debtStatus(isPaid: Boolean, overdue: Boolean): Pair<String, Tone> = when {
    isPaid -> stringResource(R.string.hutang_status_paid) to Tone.Mint
    overdue -> stringResource(R.string.hutang_status_overdue) to Tone.Rose
    else -> stringResource(R.string.hutang_status_unpaid) to Tone.Neutral
}
