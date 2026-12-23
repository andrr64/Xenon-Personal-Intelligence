package com.andreas.xenon.feature.wallets

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.input.ColorChoices
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.layout.FormScaffold
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.components.layout.PreviewHeaderRow
import com.andreas.xenon.core.ui.components.feedback.WalletAvatar
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.WalletType

@Composable
fun WalletFormScreen(vm: WalletFormViewModel, onBack: () -> Unit) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    LaunchedEffect(ui.saved) { if (ui.saved) onBack() }
    WalletFormContent(
        ui = ui,
        onBack = onBack,
        onName = vm::onName,
        onType = vm::onType,
        onBalance = vm::onBalance,
        onColor = vm::onColor,
        onSave = vm::save,
    )
}

@Composable
internal fun WalletFormContent(
    ui: WalletFormViewModel.Ui,
    onBack: () -> Unit,
    onName: (String) -> Unit,
    onType: (WalletType) -> Unit,
    onBalance: (String) -> Unit,
    onColor: (String?) -> Unit,
    onSave: () -> Unit,
) {
    val typeLabels = WalletType.entries.associateWith { stringResource(it.labelRes()) }
    FormScaffold(
        title = stringResource(if (ui.isEdit) R.string.wallet_form_title_edit else R.string.wallet_new),
        onBack = onBack,
        saveLabel = stringResource(R.string.common_save),
        onSave = onSave,
        busy = ui.busy,
        error = ui.error,
        saveEnabled = !ui.busy,
    ) {
        AppCard {
            // Pratinjau langsung: nama, jenis, dan warna terlihat seperti di daftar wallet.
            PreviewHeaderRow(
                title = ui.name.ifBlank { stringResource(R.string.wallet_form_name_empty) },
                subtitle = stringResource(ui.type.labelRes()),
                titleColor = if (ui.name.isBlank()) MaterialTheme.colorScheme.outline else Color.Unspecified,
            ) {
                WalletAvatar(ui.type, ui.colorHex, size = BadgeSize.Large)
            }
            AppTextField(
                value = ui.name,
                onValueChange = onName,
                label = stringResource(R.string.common_name),
                placeholder = stringResource(R.string.wallet_form_name_placeholder),
                isError = ui.error != null,
            )
            Dropdown(
                label = stringResource(R.string.wallet_form_type_label),
                items = WalletType.entries,
                selected = ui.type,
                itemLabel = { typeLabels.getValue(it) },
                onSelect = onType,
                modifier = Modifier.fillMaxWidth(),
            )
        }
        if (!ui.isEdit) {
            // Saldo awal hanya dicatat saat wallet dibuat, jadi kelompok sendiri.
            AppCard {
                MoneyField(
                    label = stringResource(R.string.wallet_form_balance_label),
                    digits = ui.balanceDigits,
                    onDigitsChange = onBalance,
                    supportingText = stringResource(R.string.wallet_form_balance_support),
                )
            }
        }
        AppCard {
            FormSection(stringResource(R.string.wallet_form_color_section)) {
                ColorChoices(selected = ui.colorHex, onSelect = onColor)
            }
        }
    }
}

@XenonScreenPreview
@Composable
private fun WalletFormContentPreview() {
    XenonTheme {
        WalletFormContent(
            ui = WalletFormViewModel.Ui(name = "BCA Utama", type = WalletType.BANK, balanceDigits = "2500000"),
            onBack = {},
            onName = {},
            onType = {},
            onBalance = {},
            onColor = {},
            onSave = {},
        )
    }
}
