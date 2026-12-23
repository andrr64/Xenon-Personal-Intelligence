package com.andreas.xenon.feature.transactions.form

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.layout.AmountEntry
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.WalletAvatar
import com.andreas.xenon.core.ui.components.feedback.container
import com.andreas.xenon.core.ui.components.feedback.onContainer
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.model.Wallet

@Composable
internal fun DirectAmountSection(
    ui: TransactionFormViewModel.Ui,
    currentWallet: Wallet?,
    currentBalance: Money,
    onAmountChange: (String) -> Unit,
    focusRequester: FocusRequester,
    accent: Color,
) {
    AmountEntry(
        digits = ui.amountDigits,
        onDigitsChange = onAmountChange,
        accent = accent,
        focusRequester = focusRequester,
        prefix = if (ui.currency == Currency.IDR) "Rp" else ui.currency.name,
    )
    if (ui.type != TxType.TRANSFER && currentWallet != null && ui.amountDigits.isNotEmpty()) {
        val amount = MoneyInput.parse(ui.amountDigits)?.minor ?: 0L
        val resultingMinor = when (ui.type) {
            TxType.EXPENSE -> currentBalance.minor - amount
            TxType.INCOME -> currentBalance.minor + amount
            TxType.TRANSFER -> currentBalance.minor
        }
        InfoNote(
            text = stringResource(
                R.string.tx_delta_preview_direct,
                currentWallet.name,
                Money(resultingMinor).formatRupiah(),
            ),
        )
    }
}

@Composable
internal fun DeltaAmountSection(
    ui: TransactionFormViewModel.Ui,
    currentWallet: Wallet?,
    currentBalance: Money,
    onTargetBalanceChange: (String) -> Unit,
    focusRequester: FocusRequester,
    accent: Color,
) {
    val walletLabel = buildAnnotatedString {
        append(stringResource(R.string.tx_delta_current_balance_prefix))
        append(" ")
        withStyle(SpanStyle(fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)) {
            append(currentWallet?.name ?: "-")
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceContainerHigh)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        currentWallet?.let {
            WalletAvatar(it.type, it.colorHex, size = BadgeSize.Medium)
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Spacing.xxs),
        ) {
            Text(
                text = walletLabel,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = currentBalance.formatRupiah(),
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }

    AmountEntry(
        label = stringResource(R.string.tx_delta_target_label),
        digits = ui.targetBalanceDigits,
        onDigitsChange = onTargetBalanceChange,
        accent = accent,
        focusRequester = focusRequester,
        error = ui.deltaError?.asString(),
        prefix = if (ui.currency == Currency.IDR) "Rp" else ui.currency.name,
    )

    if (ui.targetBalanceDigits.isNotEmpty() && ui.deltaError == null && ui.amountDigits.isNotEmpty()) {
        val deltaAmount = MoneyInput.parse(ui.amountDigits)?.formatRupiah() ?: "Rp 0"
        val targetAmount = MoneyInput.parse(ui.targetBalanceDigits)?.formatRupiah() ?: "Rp 0"
        val isExpense = ui.type == TxType.EXPENSE
        val badgeTone = if (isExpense) Tone.Rose else Tone.Mint
        val resultTitle = if (isExpense) {
            stringResource(R.string.tx_delta_result_expense, deltaAmount)
        } else {
            stringResource(R.string.tx_delta_result_income, deltaAmount)
        }
        val resultDetail = stringResource(
            R.string.tx_delta_diff_detail,
            currentBalance.formatRupiah(),
            targetAmount,
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clip(MaterialTheme.shapes.medium)
                .background(badgeTone.container())
                .padding(horizontal = Spacing.md, vertical = Spacing.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            Icon(
                imageVector = if (isExpense) Icons.Rounded.ArrowDownward else Icons.Rounded.ArrowUpward,
                contentDescription = null,
                tint = badgeTone.onContainer(),
                modifier = Modifier.size(Sizes.iconMedium),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = resultTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = badgeTone.onContainer(),
                )
                Text(
                    text = resultDetail,
                    style = MaterialTheme.typography.bodySmall,
                    color = badgeTone.onContainer().copy(alpha = 0.8f),
                )
            }
        }
    } else if (ui.targetBalanceDigits.isEmpty()) {
        InfoNote(stringResource(R.string.tx_delta_target_hint))
    }
}
