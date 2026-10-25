package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.andreas.smartmoney.core.money.MoneyInput

/**
 * Tampilan nominal: digit mentah diberi titik ribuan. Tidak mengubah isi state, hanya bentuk tampilannya,
 * sehingga kursor dipetakan lewat [MoneyInput] dan tetap di tempat pengguna mengetik.
 */
internal object MoneyVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val digits = text.text
        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int = MoneyInput.displayOffset(digits, offset)
            override fun transformedToOriginal(offset: Int): Int = MoneyInput.digitOffset(digits, offset)
        }
        return TransformedText(AnnotatedString(MoneyInput.grouped(digits)), mapping)
    }
}

/** Field uang: digit disimpan mentah, tampilan dikelompokkan dengan titik. Semua field nominal memakai ini. */
@Composable
fun MoneyField(
    label: String,
    digits: String,
    onDigitsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    supportingText: String? = null,
    enabled: Boolean = true,
) {
    AppTextField(
        value = digits,
        onValueChange = { onDigitsChange(MoneyInput.normalize(it)) },
        label = label,
        prefix = "Rp ",
        placeholder = "0",
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
        visualTransformation = MoneyVisualTransformation,
        enabled = enabled,
        error = error,
        supportingText = supportingText,
        modifier = modifier,
    )
}
