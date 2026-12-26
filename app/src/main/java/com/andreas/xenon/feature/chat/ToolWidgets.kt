package com.andreas.xenon.feature.chat

import com.andreas.xenon.core.ui.components.layout.BadgeRow
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NorthEast
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.finance.BalanceHero
import com.andreas.xenon.core.ui.components.ChatBubbleText
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.finance.FlowTiles
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.KeyValueRow
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.WalletAvatar
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.text.toUiText
import com.andreas.xenon.core.ui.theme.AmountHeadlineStyle
import com.andreas.xenon.core.ui.theme.AmountTitleStyle
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.assistant.Problem
import com.andreas.xenon.domain.assistant.SummaryPeriod
import com.andreas.xenon.domain.assistant.ToolPreview
import com.andreas.xenon.domain.assistant.ToolReply
import com.andreas.xenon.domain.model.TxType

/*
 * Widget hasil: satu tampilan untuk setiap jenis hasil tool. `when` di bawah sengaja tanpa `else` pada
 * sealed interface, jadi menambah tool dengan jenis hasil/ringkasan baru tidak akan lolos kompilasi
 * sebelum widgetnya dibuat (ADR-015).
 */

/** Widget untuk jawaban akhir sebuah tool. Dipakai di dalam [com.andreas.xenon.core.ui.components.ChatBubble]. */
@Composable
fun ColumnScope.ReplyWidget(reply: ToolReply) {
    when (reply) {
        is ToolReply.TransactionSaved -> TransactionWidget(reply.preview, status = stringResource(R.string.chat_status_saved))
        is ToolReply.WalletCreated -> WalletWidget(reply.preview, status = stringResource(R.string.chat_status_created))
        is ToolReply.Summary -> SummaryWidget(reply)
        is ToolReply.Balance -> BalanceWidget(reply)
        is ToolReply.Message -> ChatBubbleText(reply.text, fromUser = false)
        is ToolReply.Failure -> FailureWidget(reply)
    }
}

/** Widget untuk ringkasan yang menunggu persetujuan. */
@Composable
fun ColumnScope.PreviewWidget(preview: ToolPreview) {
    when (preview) {
        is ToolPreview.Transaction -> TransactionWidget(preview, status = null)
        is ToolPreview.NewWallet -> WalletWidget(preview, status = null)
    }
}

@Composable
private fun TransactionWidget(p: ToolPreview.Transaction, status: String?) {
    val income = p.type == TxType.INCOME
    AppCard(spacing = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            IconBadge(if (income) Icons.Rounded.SouthWest else Icons.Rounded.NorthEast, if (income) Tone.Mint else Tone.Rose)
            Column(Modifier.weight(1f)) {
                Text(
                    stringResource(p.type.labelRes()),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                AmountText(p.amount, type = p.type, style = AmountTitleStyle)
            }
            status?.let { StatusPill(it, tone = Tone.Mint, dot = true) }
        }
        KeyValueRow(stringResource(R.string.common_wallet), p.walletName)
        p.categoryName?.let { KeyValueRow(stringResource(R.string.common_category), it) }
        if (p.note.isNotEmpty()) KeyValueRow(stringResource(R.string.chat_label_note), p.note)
        KeyValueRow(stringResource(R.string.common_date), DateFormat.day(p.occurredAt))
    }
}

@Composable
private fun WalletWidget(p: ToolPreview.NewWallet, status: String?) {
    AppCard(spacing = Spacing.md) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md)) {
            WalletAvatar(p.type, colorHex = null)
            Column(Modifier.weight(1f)) {
                Text(p.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    stringResource(p.type.labelRes()),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            status?.let { StatusPill(it, tone = Tone.Mint, dot = true) }
        }
        KeyValueRow(stringResource(R.string.voice_line_initial_balance_label), p.initialBalance.formatRupiah())
    }
}

@Composable
private fun SummaryWidget(r: ToolReply.Summary) {
    val periodLabel = summaryPeriodLabel(r)
    if (r.count == 0) {
        BadgeRow {
            Text(periodLabel, style = MaterialTheme.typography.titleMedium)
            r.focus?.let { StatusPill(stringResource(it.labelRes()), tone = Tone.Sky) }
        }
        EmptyHint(
            title = stringResource(R.string.voice_summary_empty_title),
            message = stringResource(R.string.voice_summary_empty_message),
        )
        return
    }
    AppCard(spacing = Spacing.md) {
        BadgeRow {
            Text(periodLabel, style = MaterialTheme.typography.titleMedium)
            r.focus?.let { StatusPill(stringResource(it.labelRes()), tone = Tone.Sky) }
        }
        when (r.focus) {
            null -> {
                FlowTiles(stringResource(R.string.common_income), r.income, stringResource(R.string.common_expense), r.expense)
                KeyValueRow(stringResource(R.string.voice_summary_net), r.net.formatRupiah())
            }
            TxType.INCOME -> AmountText(r.income, type = TxType.INCOME, style = AmountHeadlineStyle)
            TxType.EXPENSE -> AmountText(r.expense, type = TxType.EXPENSE, style = AmountHeadlineStyle)
            TxType.TRANSFER -> Unit
        }
        KeyValueRow(stringResource(R.string.voice_summary_count), r.count.toString())
        r.topCategory?.let { KeyValueRow(stringResource(R.string.voice_summary_top), it) }
    }
}

@Composable
private fun BalanceWidget(r: ToolReply.Balance) {
    BalanceHero(
        title = r.walletName ?: stringResource(R.string.voice_balance_all),
        amount = r.balance,
        modifier = Modifier.fillMaxWidth().padding(vertical = Spacing.xs),
    )
}

@Composable
private fun FailureWidget(r: ToolReply.Failure) {
    val text = r.detail?.toUiText()?.asString()
        ?: if (r.problem == Problem.MISSING_ARGUMENT && r.param == "name") {
            stringResource(R.string.voice_problem_name_missing)
        } else {
            stringResource(r.problem.messageRes())
        }
    if (r.problem == Problem.NOT_UNDERSTOOD) {
        ChatBubbleText(text, fromUser = false)
    } else {
        InfoNote(text, kind = NoteKind.Error, richText = r.detail == null)
    }
}

@Composable
private fun summaryPeriodLabel(r: ToolReply.Summary): String = when {
    r.month != null -> DateFormat.monthName(r.month - 1)
    r.quarter != null -> stringResource(R.string.voice_period_quarter_n, r.quarter)
    else -> stringResource(r.period.labelRes())
}

private fun SummaryPeriod.labelRes(): Int = when (this) {
    SummaryPeriod.TODAY -> R.string.voice_period_today
    SummaryPeriod.YESTERDAY -> R.string.voice_period_yesterday
    SummaryPeriod.THIS_WEEK -> R.string.voice_period_week
    SummaryPeriod.LAST_WEEK -> R.string.voice_period_last_week
    SummaryPeriod.THIS_MONTH -> R.string.voice_period_month
    SummaryPeriod.LAST_MONTH -> R.string.voice_period_last_month
    SummaryPeriod.THIS_QUARTER -> R.string.voice_period_quarter
    SummaryPeriod.LAST_QUARTER -> R.string.voice_period_last_quarter
    SummaryPeriod.THIS_YEAR -> R.string.voice_period_year
    SummaryPeriod.LAST_YEAR -> R.string.voice_period_last_year
}

internal fun Problem.messageRes(): Int = when (this) {
    Problem.NOT_UNDERSTOOD -> R.string.voice_problem_not_understood
    Problem.AMOUNT_MISSING -> R.string.voice_problem_amount_missing
    Problem.MISSING_ARGUMENT -> R.string.voice_problem_missing_argument
    Problem.INVALID_ARGUMENT -> R.string.voice_problem_invalid_argument
    Problem.NO_WALLET -> R.string.voice_problem_no_wallet
    Problem.WALLET_NOT_FOUND -> R.string.voice_problem_wallet_not_found
    Problem.WALLET_EXISTS -> R.string.voice_problem_wallet_exists
    Problem.NO_CATEGORY -> R.string.voice_problem_no_category
    Problem.FAILED -> R.string.voice_problem_failed
}
