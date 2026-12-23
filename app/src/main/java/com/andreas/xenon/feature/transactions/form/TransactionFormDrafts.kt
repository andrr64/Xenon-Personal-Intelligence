package com.andreas.xenon.feature.transactions.form

import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.uiText
import com.andreas.xenon.domain.model.Currency
import com.andreas.xenon.domain.model.TransactionDraft
import com.andreas.xenon.domain.model.TxType
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic.DeltaIssue
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic.DeltaResult
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic.SplitIssue
import com.andreas.xenon.domain.usecase.transaction.TransactionFormLogic.SplitsResult

internal sealed interface DraftResolution {
    data class Ready(val draft: TransactionDraft) : DraftResolution
    data class Invalid(val error: UiText) : DraftResolution
}

internal fun TransactionFormViewModel.Ui.recalculateDelta(): TransactionFormViewModel.Ui {
    if (amountMode != AmountEntryMode.DELTA || type == TxType.TRANSFER) return copy(deltaError = null)
    val currentBalance = walletBalances[walletId] ?: Money.ZERO
    val targetMinor = if (targetBalanceDigits.isEmpty()) null else (MoneyInput.parse(targetBalanceDigits)?.minor ?: 0L)
    return when (val result = TransactionFormLogic.calculateDelta(type, currentBalance, targetMinor)) {
        DeltaResult.Empty -> copy(amountDigits = "", deltaError = null).withPreview()
        is DeltaResult.Valid -> copy(amountDigits = result.amount.minor.toString(), deltaError = null).withPreview()
        is DeltaResult.Invalid -> {
            val resId = when (result.issue) {
                DeltaIssue.EXPENSE_TOO_HIGH -> R.string.tx_delta_error_expense_too_high
                DeltaIssue.INCOME_TOO_LOW -> R.string.tx_delta_error_income_too_low
            }
            copy(amountDigits = "", deltaError = uiText(resId, result.currentBalance.formatRupiah())).withPreview()
        }
    }
}

internal fun TransactionFormViewModel.Ui.withPreview(): TransactionFormViewModel.Ui {
    val whole = MoneyInput.parse(amountDigits)?.minor
    val rateValue = TransactionFormLogic.parseManualRate(manualRate) ?: rate?.idrPerUnit
    return copy(previewIdr = TransactionFormLogic.previewIdr(whole, currency, rateValue))
}

internal fun TransactionFormViewModel.Ui.toValidatedDraft(): DraftResolution {
    if (amountMode == AmountEntryMode.DELTA && type != TxType.TRANSFER) {
        val deltaErr = if (targetBalanceDigits.isEmpty()) uiText(R.string.tx_delta_error_empty) else deltaError
        if (deltaErr != null) return DraftResolution.Invalid(deltaErr)
    }
    val chosenWalletId = walletId ?: return DraftResolution.Invalid(uiText(R.string.tx_error_wallet_required))
    val wholeUnits = MoneyInput.parse(amountDigits)?.minor ?: 0L
    val fxResolved = TransactionFormLogic.resolveFx(
        currency = currency,
        wholeUnits = wholeUnits,
        autoRate = rate,
        manualRate = TransactionFormLogic.parseManualRate(manualRate),
    ) ?: return DraftResolution.Invalid(uiText(R.string.tx_fx_rate_required))

    val (amount, fxValue) = fxResolved
    val parsedAllocations = selectedCategoryIds.associateWith {
        MoneyInput.parse(categoryAllocations[it].orEmpty())?.minor ?: 0L
    }
    val splitResult = TransactionFormLogic.resolveSplits(
        type = type,
        totalAmount = amount,
        selectedIds = selectedCategoryIds,
        fallbackCategoryId = categoryId,
        allocations = parsedAllocations,
    )
    val (primaryCategory, splits) = when (splitResult) {
        is SplitsResult.Ok -> splitResult.primaryCategoryId to splitResult.splits
        is SplitsResult.Invalid -> {
            val msg = when (splitResult.issue) {
                SplitIssue.SUM_MISMATCH -> R.string.msg_tx_split_sum_mismatch
                SplitIssue.AMOUNT_INVALID -> R.string.msg_tx_split_amount_invalid
            }
            return DraftResolution.Invalid(uiText(msg))
        }
    }
    return DraftResolution.Ready(
        TransactionDraft(
            type = type,
            amount = amount,
            walletId = chosenWalletId,
            toWalletId = if (type == TxType.TRANSFER) toWalletId else null,
            categoryId = primaryCategory,
            splits = splits,
            note = note,
            occurredAt = occurredAt,
            newAttachments = pendingAttachments,
            removedAttachmentIds = removedAttachmentIds,
            fx = fxValue,
        ),
    )
}
