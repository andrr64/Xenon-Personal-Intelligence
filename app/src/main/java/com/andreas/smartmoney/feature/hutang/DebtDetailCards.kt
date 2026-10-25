package com.andreas.smartmoney.feature.hutang

import com.andreas.smartmoney.core.time.shortLabel
import com.andreas.smartmoney.core.time.label
import com.andreas.smartmoney.core.ui.labels.tone
import com.andreas.smartmoney.core.ui.components.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.res.stringResource
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.time.DateFormat
import com.andreas.smartmoney.core.ui.components.AmountText
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Debt
import com.andreas.smartmoney.domain.model.DebtPlan
import com.andreas.smartmoney.domain.usecase.DebtRules
import java.time.LocalDate

@Composable
internal fun DebtCard(debt: Debt, today: LocalDate) {
    val status = debtStatus(debt.isPaid, DebtRules.isOverdue(debt, today))
    SectionCard(
        title = debt.title,
        subtitle = debt.creditor,
        icon = if (debt.isInstallment) Icons.Rounded.CreditCard else Icons.Rounded.Receipt,
        tone = if (debt.isPaid) Tone.Mint else debt.urgency.tone(),
        trailing = { StatusPill(status.first, tone = status.second) },
    ) {
        KeyValueRow(stringResource(R.string.hutang_kv_amount), debt.amount.formatRupiah())
        if (!debt.isPaid && debt.paidAmount > Money.ZERO) {
            KeyValueRow(stringResource(R.string.hutang_kv_settled), debt.paidAmount.formatRupiah())
            KeyValueRow(stringResource(R.string.hutang_kv_remaining), debt.remaining.formatRupiah())
        }
        KeyValueRow(stringResource(R.string.hutang_kv_due), debt.dueDate.shortLabel())
        KeyValueRow(stringResource(R.string.hutang_kv_urgency), debt.urgency.label())
        debt.paidAt?.let {
            KeyValueRow(stringResource(R.string.hutang_kv_paid_on), DateFormat.day(it))
        }
        if (debt.description.isNotBlank()) Text(debt.description, style = MaterialTheme.typography.bodyMedium)
    }
    if (debt.isPaid) {
        InfoNote(
            stringResource(
                if (debt.paidAmount > Money.ZERO) R.string.hutang_paid_note else R.string.hutang_paid_note_recorded,
            ),
        )
    }
}

@Composable
internal fun PlanCard(plan: DebtPlan, installments: List<Debt>, today: LocalDate) {
    val interest = DebtRules.totalInterest(plan.principal, plan.interestBps, plan.tenor)
    val payable = plan.principal + interest
    val remaining = DebtRules.outstanding(installments)
    val unpaidCount = installments.count { !it.isPaid }
    val overdue = installments.any { DebtRules.isOverdue(it, today) }
    val allPaid = installments.isNotEmpty() && unpaidCount == 0
    val status = debtStatus(allPaid, overdue)
    SectionCard(
        title = plan.title,
        subtitle = plan.creditor,
        icon = Icons.Rounded.CreditCard,
        tone = if (allPaid) Tone.Mint else plan.urgency.tone(),
        trailing = { StatusPill(status.first, tone = status.second) },
    ) {
        KeyValueRow(stringResource(R.string.hutang_kv_kind), plan.category.label())
        KeyValueRow(stringResource(R.string.hutang_kv_principal), plan.principal.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_interest), plan.interestBps.percentLabel())
        KeyValueRow(stringResource(R.string.hutang_kv_total_interest), interest.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_total_payable), payable.formatRupiah())
        DebtRules.monthlyCost(installments)?.let { monthly ->
            KeyValueRow(stringResource(R.string.hutang_kv_monthly_cost), monthly.formatRupiah())
        }
        KeyValueRow(stringResource(R.string.hutang_kv_remaining), remaining.formatRupiah())
        KeyValueRow(stringResource(R.string.hutang_kv_tenor), stringResource(R.string.hutang_months_value, plan.tenor))
        KeyValueRow(stringResource(R.string.hutang_kv_remaining_tenor), stringResource(R.string.hutang_times_value, unpaidCount))
    }
}

@Composable
internal fun InstallmentRow(item: Debt, plan: DebtPlan, today: LocalDate, onClick: () -> Unit) {
    val status = debtStatus(item.isPaid, DebtRules.isOverdue(item, today))
    ListRow(
        title = stringResource(R.string.hutang_installment_title, item.installmentNo ?: 0, plan.tenor),
        subtitleContent = {
            BadgeRow { StatusPill(stringResource(R.string.hutang_badge_due, item.dueDate.shortLabel())) }
        },
        leading = { IconBadge(Icons.Rounded.Receipt, if (item.isPaid) Tone.Mint else item.urgency.tone()) },
        trailing = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                    AmountText(item.amount)
                    StatusPill(status.first, tone = status.second)
                }
                Chevron()
            }
        },
        onClick = onClick,
    )
}
