@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components.input

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldColors
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.PlatformImeOptions
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import com.andreas.xenon.R
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.core.ui.components.feedback.icon

/** Warna field tonal tanpa border ala Claude: permukaan lembut [surfaceContainerLow] saat idle dan [surfaceContainer] saat fokus. */
@Composable
private fun fieldColors(): TextFieldColors {
    val scheme = MaterialTheme.colorScheme
    return TextFieldDefaults.colors(
        focusedContainerColor = scheme.surfaceContainer,
        unfocusedContainerColor = scheme.surfaceContainerLow,
        disabledContainerColor = scheme.surfaceContainerLow.copy(alpha = 0.55f),
        errorContainerColor = scheme.errorContainer.copy(alpha = 0.45f),
        focusedIndicatorColor = Color.Transparent,
        unfocusedIndicatorColor = Color.Transparent,
        disabledIndicatorColor = Color.Transparent,
        errorIndicatorColor = Color.Transparent,
        focusedLabelColor = scheme.primary,
        unfocusedLabelColor = scheme.onSurfaceVariant,
        errorLabelColor = scheme.error,
        cursorColor = scheme.primary,
    )
}

/**
 * Field teks standar. [error] menggantikan [supportingText] bila ada. Semua field di aplikasi memakai ini,
 * termasuk [Dropdown], [MoneyField], dan [SecretField].
 */
@Composable
fun AppTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
    error: String? = null,
    isError: Boolean = error != null,
    singleLine: Boolean = true,
    minLines: Int = 1,
    maxLines: Int = if (singleLine) 1 else Int.MAX_VALUE,
    enabled: Boolean = true,
    readOnly: Boolean = false,
    prefix: String? = null,
    leadingIcon: ImageVector? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    visualTransformation: VisualTransformation = VisualTransformation.None,
) {
    val support = error ?: supportingText
    TextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = MaterialTheme.colorScheme.outline) } },
        supportingText = support?.let { { Text(it) } },
        isError = isError,
        singleLine = singleLine,
        minLines = minLines,
        maxLines = maxLines,
        enabled = enabled,
        readOnly = readOnly,
        prefix = prefix?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.medium,
        colors = fieldColors(),
        modifier = modifier.fillMaxWidth(),
    )
}

/** Field rahasia (PIN, kata sandi, API key) dengan tombol tampil/sembunyikan. */
@Composable
fun SecretField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    supportingText: String? = null,
    error: String? = null,
    isError: Boolean = error != null,
    numeric: Boolean = false,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    imeDone: Boolean = false,
) {
    var visible by rememberSaveable { mutableStateOf(false) }
    AppTextField(
        value = value,
        onValueChange = onValueChange,
        label = label,
        modifier = modifier,
        supportingText = supportingText,
        error = error,
        isError = isError,
        visualTransformation = if (visible) VisualTransformation.None else PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(
            keyboardType = if (numeric) KeyboardType.NumberPassword else KeyboardType.Password,
            imeAction = if (imeDone) ImeAction.Done else ImeAction.Default,
            autoCorrectEnabled = false,
            platformImeOptions = PlatformImeOptions("flagNoPersonalizedLearning"),
        ),
        keyboardActions = keyboardActions,
        trailingIcon = {
            ActionIcon(
                icon = if (visible) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                contentDescription = if (visible) stringResource(R.string.ui_secret_hide) else stringResource(R.string.ui_secret_show),
                onClick = { visible = !visible },
            )
        },
    )
}

/** Dropdown sederhana untuk pilihan dari daftar (dokumen 06 §4). Tampilannya sama dengan [AppTextField]. */
@Composable
fun <T> Dropdown(
    label: String,
    items: List<T>,
    selected: T?,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    placeholder: String? = stringResource(R.string.ui_dropdown_placeholder),
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier,
    ) {
        AppTextField(
            value = selected?.let(itemLabel).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = label,
            placeholder = placeholder,
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled),
        )
        ExposedDropdownMenu(
            expanded = expanded,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = if (MaterialTheme.colorScheme.isLight) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            tonalElevation = Sizes.elevationNone,
            shadowElevation = Sizes.elevationNone,
            border = BorderStroke(Sizes.borderThin, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            itemLabel(item),
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Unspecified,
                        )
                    },
                    trailingIcon = if (isSelected) {
                        { Icon(Icons.Rounded.Check, contentDescription = null, tint = MaterialTheme.colorScheme.primary) }
                    } else {
                        null
                    },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

/**
 * Field teks dengan saran dari [suggestions] yang cocok dengan isinya. Pengguna tetap bebas mengetik nilai baru;
 * saran hanya muncul bila ada yang cocok dan belum sama persis dengan isi field. Dipakai untuk kreditur.
 */
@Composable
fun SuggestField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    suggestions: List<String>,
    modifier: Modifier = Modifier,
    placeholder: String? = null,
    supportingText: String? = null,
) {
    var expanded by remember { mutableStateOf(false) }
    val query = value.trim()
    val matches = remember(query, suggestions) {
        suggestions.filter { it.contains(query, ignoreCase = true) && !it.equals(query, ignoreCase = true) }
    }
    val open = expanded && matches.isNotEmpty()
    ExposedDropdownMenuBox(
        expanded = open,
        onExpandedChange = { expanded = it },
        modifier = modifier,
    ) {
        AppTextField(
            value = value,
            onValueChange = {
                onValueChange(it)
                expanded = true
            },
            label = label,
            placeholder = placeholder,
            supportingText = supportingText,
            modifier = Modifier.menuAnchor(MenuAnchorType.PrimaryEditable, enabled = true),
        )
        ExposedDropdownMenu(
            expanded = open,
            onDismissRequest = { expanded = false },
            shape = MaterialTheme.shapes.medium,
            containerColor = if (MaterialTheme.colorScheme.isLight) {
                MaterialTheme.colorScheme.surfaceContainerLowest
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            },
            tonalElevation = Sizes.elevationNone,
            shadowElevation = Sizes.elevationNone,
            border = BorderStroke(Sizes.borderThin, MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.45f)),
        ) {
            matches.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name, style = MaterialTheme.typography.bodyMedium) },
                    onClick = {
                        onValueChange(name)
                        expanded = false
                    },
                )
            }
        }
    }
}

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

/**
 * Field pilihan yang membuka pemilih lain (tanggal, dsb.). Bentuknya sama dengan [AppTextField]
 * supaya form terlihat seragam: ikon kiri, label kecil, nilai, dan panah.
 */
@Composable
fun SelectField(
    label: String,
    value: String,
    icon: ImageVector,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = Sizes.field),
        shape = MaterialTheme.shapes.medium,
        color = if (enabled) scheme.surfaceContainerLow else scheme.surfaceContainerLow.copy(alpha = 0.55f),
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm + Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge)
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}
