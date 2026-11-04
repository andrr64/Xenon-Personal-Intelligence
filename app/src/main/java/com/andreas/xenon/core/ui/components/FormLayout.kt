@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.ui.theme.Spacing

/** Kelompok form: label kecil di atas isi. Semua bagian form memakai ini agar jarak label-isi sama. */
@Composable
fun FormSection(label: String, modifier: Modifier = Modifier, hint: String? = null, content: @Composable () -> Unit) {
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.weight(1f))
            hint?.let { Text(it, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.outline) }
        }
        content()
    }
}

/** Kotak centang dengan label; seluruh baris bisa diketuk. */
@Composable
fun CheckRow(checked: Boolean, onCheckedChange: (Boolean) -> Unit, label: String, modifier: Modifier = Modifier) {
    Row(
        modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.small)
            .toggleable(value = checked, role = Role.Checkbox, onValueChange = onCheckedChange)
            .padding(vertical = Spacing.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        Checkbox(checked = checked, onCheckedChange = null, modifier = Modifier.padding(Spacing.sm))
        Text(label, style = MaterialTheme.typography.bodyMedium)
    }
}

/**
 * Nominal besar untuk form transaksi: angka yang membesar sambil diketik, diberi warna sesuai jenis.
 * Digit disimpan mentah; tampilan dikelompokkan dengan titik.
 */
@Composable
fun AmountEntry(
    digits: String,
    onDigitsChange: (String) -> Unit,
    accent: Color,
    modifier: Modifier = Modifier,
    error: String? = null,
    focusRequester: FocusRequester? = null,
    /** Awalan nominal: "Rp" untuk rupiah, atau kode mata uang asing. */
    prefix: String = "Rp",
    label: String = stringResource(R.string.common_amount),
) {
    val style = MaterialTheme.typography.displaySmall.copy(color = accent)
    val amountDesc = stringResource(R.string.ui_amount_desc)
    Column(modifier.fillMaxWidth()) {
        Text(label, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = Spacing.xs)) {
            Text(
                prefix,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = Spacing.sm + Spacing.xxs, bottom = Spacing.xs + Spacing.xxs),
            )
            BasicTextField(
                value = digits,
                onValueChange = { onDigitsChange(MoneyInput.normalize(it)) },
                textStyle = style,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                visualTransformation = MoneyVisualTransformation,
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .semantics { contentDescription = amountDesc },
                decorationBox = { inner ->
                    Box {
                        if (digits.isEmpty()) Text("0", style = style.copy(color = MaterialTheme.colorScheme.outlineVariant))
                        inner()
                    }
                },
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = Spacing.sm),
            thickness = if (error != null) 2.dp else 1.dp,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        )
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = Spacing.xs))
        }
    }
}
