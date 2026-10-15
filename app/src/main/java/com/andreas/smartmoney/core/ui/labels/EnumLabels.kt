package com.andreas.smartmoney.core.ui.labels

import androidx.annotation.StringRes
import com.andreas.smartmoney.R
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.CredentialStatus
import com.andreas.smartmoney.domain.model.TxType
import com.andreas.smartmoney.domain.model.WalletType

/*
 * Nama tampilan untuk enum domain. Teksnya ada di strings.xml; fungsi ini hanya mengembalikan ID resource.
 * Di Composable, terjemahkan dengan stringResource(x.labelRes()).
 */

@StringRes
fun WalletType.labelRes(): Int = when (this) {
    WalletType.CASH -> R.string.ui_wallet_type_cash
    WalletType.BANK -> R.string.ui_wallet_type_bank
    WalletType.EWALLET -> R.string.ui_wallet_type_ewallet
    WalletType.SAVINGS -> R.string.ui_wallet_type_savings
    WalletType.OTHER -> R.string.common_other
}

@StringRes
fun TxType.labelRes(): Int = when (this) {
    TxType.INCOME -> R.string.common_income
    TxType.EXPENSE -> R.string.common_expense
    TxType.TRANSFER -> R.string.common_transfer
}

@StringRes
fun AiProviderId.labelRes(): Int = when (this) {
    AiProviderId.OPENAI -> R.string.ui_ai_provider_openai
    AiProviderId.GEMINI -> R.string.ui_ai_provider_gemini
    AiProviderId.CLAUDE -> R.string.ui_ai_provider_claude
    AiProviderId.OPENROUTER -> R.string.ui_ai_provider_openrouter
    AiProviderId.CUSTOM_OPENAI -> R.string.ui_ai_provider_custom_openai
}

@StringRes
fun CredentialStatus.labelRes(): Int = when (this) {
    CredentialStatus.ACTIVE -> R.string.ui_credential_status_active
    CredentialStatus.COOLING_DOWN -> R.string.ui_credential_status_cooling_down
    CredentialStatus.EXHAUSTED -> R.string.ui_credential_status_exhausted
    CredentialStatus.INVALID -> R.string.ui_credential_status_invalid
}
