package com.andreas.smartmoney.feature.transactions

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.PillChip
import com.andreas.smartmoney.core.ui.text.asString
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.Currency
import java.math.RoundingMode

/** Pilihan mata uang nominal. Rupiah adalah bawaan; yang lain memakai kurs untuk tanggal transaksi. */
@Composable
fun CurrencyChoices(selected: Currency, onSelect: (Currency) -> Unit) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        items(Currency.entries, key = { it.name }) { currency ->
            PillChip(
                label = currency.name,
                selected = currency == selected,
                onClick = { onSelect(currency) },
            )
        }
    }
}

/**
 * Bagian kurs di bawah nominal mata uang asing: perkiraan rupiah, kurs yang dipakai, galat bila kurs tidak ada, dan
 * kolom untuk kurs sendiri. Angkanya datang dari ViewModel; bagian ini hanya menampilkan.
 */
@Composable
fun FxSection(ui: TransactionFormViewModel.Ui, onManualRate: (String) -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        ui.previewIdr?.let {
            Text(
                stringResource(R.string.tx_fx_preview, it.formatRupiah()),
                style = MaterialTheme.typography.titleSmall,
            )
        }
        val rate = ui.rate
        when {
            ui.rateLoading -> Text(
                stringResource(R.string.tx_fx_rate_loading),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            rate != null -> Text(
                stringResource(
                    R.string.tx_fx_rate_line,
                    ui.currency.name,
                    Money(rate.idrPerUnit.setScale(0, RoundingMode.HALF_UP).toLong()).formatRupiah(),
                    rate.sourceDate.toString(),
                ),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        ui.rateError?.let { InfoNote(it.asString(), kind = NoteKind.Error) }
        AppTextField(
            value = ui.manualRate,
            onValueChange = onManualRate,
            label = stringResource(R.string.tx_fx_manual_label),
            placeholder = stringResource(R.string.tx_fx_manual_hint),
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
        )
    }
}
