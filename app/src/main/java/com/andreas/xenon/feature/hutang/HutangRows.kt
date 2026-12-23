package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatCompact
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.Chevron
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.labels.tone
import com.andreas.xenon.core.ui.theme.LocalMoneyColors
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.debt.DebtRules
import com.andreas.xenon.domain.usecase.debt.HutangItem
import java.time.LocalDate

@Composable
internal fun SingleRow(item: HutangItem.Single, today: LocalDate, onClick: () -> Unit) {
    val debt = item.debt
    val overdue = DebtRules.isOverdue(debt, today)
    val status = debtStatus(item.isPaid, overdue)
    ListRow(
        title = debt.title,
        subtitle = stringResource(R.string.hutang_single_subtitle, debt.creditor, DateFormat.day(debt.dueDate)),
        leading = { IconBadge(Icons.Rounded.Receipt, if (item.isPaid) Tone.Mint else debt.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(if (item.isPaid) debt.amount else debt.remaining, style = MaterialTheme.typography.titleMedium)
                when {
                    item.isPaid || overdue -> StatusPill(status.first, tone = status.second)
                    debt.paidAmount > Money.ZERO -> Text(
                        text = stringResource(R.string.hutang_monthly_paid_summary, debt.paidAmount.formatCompact()),
                        style = MaterialTheme.typography.labelSmall,
                        color = LocalMoneyColors.current.income,
                    )
                }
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
        subtitle = stringResource(
            R.string.hutang_plan_subtitle,
            item.plan.creditor,
            item.installments.size - item.paidCount,
            item.installments.size,
        ),
        leading = { IconBadge(Icons.Rounded.CreditCard, if (item.isPaid) Tone.Mint else item.urgency.tone()) },
        trailing = {
            Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                AmountText(item.remaining, style = MaterialTheme.typography.titleMedium)
                if (item.isPaid || overdue) {
                    StatusPill(status.first, tone = status.second)
                } else if (DebtRules.hasUniformInstallments(item.installments)) {
                    DebtRules.monthlyCost(item.installments)?.let { monthly ->
                        Text(
                            text = stringResource(R.string.hutang_badge_monthly_short, monthly.formatCompact()),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                } else {
                    Text(
                        text = stringResource(R.string.hutang_badge_variable),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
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
