package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.BadgeRow
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.labels.tone
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.debt.DebtRules
import com.andreas.xenon.domain.usecase.debt.HutangItem
import java.time.LocalDate

@Composable
internal fun SingleRow(item: HutangItem.Single, today: LocalDate, onClick: () -> Unit) {
    val debt = item.debt
    val status = debtStatus(item.isPaid, DebtRules.isOverdue(debt, today))
    ListRow(
        title = debt.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(debt.creditor, tone = Tone.Neutral)
                StatusPill(stringResource(R.string.hutang_badge_due, DateFormat.day(debt.dueDate)))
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
internal fun PlanRow(item: HutangItem.Plan, today: LocalDate, onClick: () -> Unit) {
    val overdue = item.installments.any { DebtRules.isOverdue(it, today) }
    val status = debtStatus(item.isPaid, overdue)
    ListRow(
        title = item.plan.title,
        subtitleContent = {
            BadgeRow {
                StatusPill(stringResource(R.string.hutang_badge_plan), tone = Tone.Sky)
                StatusPill(stringResource(R.string.hutang_badge_remaining, item.installments.size - item.paidCount, item.installments.size))
                DebtRules.monthlyCost(item.installments)?.let { monthly ->
                    StatusPill(stringResource(R.string.hutang_badge_monthly, monthly.formatRupiah()))
                }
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
