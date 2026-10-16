@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.icons.CategoryPalette
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.ControlShape
import com.andreas.smartmoney.core.ui.theme.Sizes
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.raised
import com.andreas.smartmoney.core.ui.theme.shape
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.Wallet

/* ---------- Field ---------- */

/** Warna field standar: latar putih lembut, garis tipis, garis primer saat fokus. */
@Composable
private fun fieldColors() = OutlinedTextFieldDefaults.colors(
    focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    disabledContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
    errorContainerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
    unfocusedBorderColor = MaterialTheme.colorScheme.outlineVariant,
    disabledBorderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f),
)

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
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        label = { Text(label) },
        placeholder = placeholder?.let { { Text(it, color = MaterialTheme.colorScheme.outline) } },
        supportingText = support?.let { { Text(it) } },
        isError = isError,
        singleLine = singleLine,
        enabled = enabled,
        readOnly = readOnly,
        prefix = prefix?.let { { Text(it) } },
        leadingIcon = leadingIcon?.let { { Icon(it, contentDescription = null) } },
        trailingIcon = trailingIcon,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        visualTransformation = visualTransformation,
        shape = MaterialTheme.shapes.small,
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            items.forEach { item ->
                val isSelected = item == selected
                DropdownMenuItem(
                    text = {
                        Text(
                            itemLabel(item),
                            fontWeight = if (isSelected) FontWeight.SemiBold else null,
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
            containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
        ) {
            matches.forEach { name ->
                DropdownMenuItem(
                    text = { Text(name) },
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
private object MoneyVisualTransformation : VisualTransformation {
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
    Surface(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.fillMaxWidth().heightIn(min = Sizes.field),
        shape = MaterialTheme.shapes.small,
        color = if (enabled) MaterialTheme.colorScheme.surfaceContainerLowest else MaterialTheme.colorScheme.surfaceContainerLow,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
    ) {
        Row(
            Modifier.padding(horizontal = Spacing.lg, vertical = Spacing.sm + Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            Column(Modifier.weight(1f)) {
                Text(label, style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            }
            Icon(Icons.Rounded.ExpandMore, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
        }
    }
}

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

/* ---------- Pilihan ---------- */

/**
 * Pilihan tunggal berbentuk pil bersegmen di atas track lembut (mis. Pengeluaran | Pemasukan | Transfer).
 * [accent] opsional memberi warna teks segmen terpilih (mis. hijau untuk pemasukan).
 */
@Composable
fun <T> SegmentedChoice(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    accent: (@Composable (T) -> Color)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier
            .fillMaxWidth()
            .background(scheme.surfaceContainerHigh, ControlShape)
            .padding(Spacing.xs)
            .selectableGroup(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        items.forEach { item ->
            val isSelected = item == selected
            val background by animateColorAsState(if (isSelected) scheme.raised else Color.Transparent, label = "segment")
            val textColor = when {
                !isSelected -> scheme.onSurfaceVariant
                accent != null -> accent(item)
                else -> scheme.onSurface
            }
            Box(
                Modifier
                    .weight(1f)
                    .heightIn(min = 40.dp)
                    .clip(ControlShape)
                    .background(background, ControlShape)
                    .selectable(selected = isSelected, role = Role.Tab, onClick = { onSelect(item) }),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    label(item),
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(horizontal = Spacing.sm),
                )
            }
        }
    }
}

/**
 * Chip standar berbentuk pil. Terpilih = latar lavender tanpa garis; tidak terpilih = latar putih bergaris tipis.
 * [leading] opsional (mis. lencana kategori kecil).
 */
@Composable
fun PillChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    leading: (@Composable () -> Unit)? = null,
    trailingIcon: ImageVector? = null,
    contentDescription: String? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val container by animateColorAsState(if (selected) scheme.primaryContainer else scheme.surfaceContainerLowest, label = "chip")
    val content = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(ControlShape)
            .background(container, ControlShape)
            .then(if (selected) Modifier else Modifier.border(1.dp, scheme.outlineVariant, ControlShape))
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .padding(start = if (leading != null) Spacing.xs + Spacing.xxs else Spacing.lg, end = if (trailingIcon != null) Spacing.md else Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        leading?.invoke()
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = content,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
    }
}

/** Chip kategori berlencana, mengalir ke baris berikutnya. Bila kosong, tampil [EmptyHint] dengan [emptyAction]. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    emptyAction: EmptyAction? = null,
) {
    if (categories.isEmpty()) {
        EmptyHint(
            title = stringResource(R.string.ui_category_picker_empty_title),
            message = stringResource(R.string.ui_category_picker_empty_message),
            icon = IconCatalog.iconFor("other"),
            modifier = modifier,
            action = emptyAction,
        )
        return
    }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        categories.forEach { category ->
            PillChip(
                label = category.name,
                selected = category.id == selectedId,
                onClick = { onSelect(category.id) },
                leading = { CategoryAvatar(category.iconKey, category.colorHex, size = BadgeSize.XSmall) },
            )
        }
    }
}

/**
 * Chip wallet berlencana jenis wallet. Bila kosong, tampil [EmptyHint] dengan [emptyTitle]/[emptyMessage]
 * supaya bagian form tidak hanya berupa label tanpa isi.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletPicker(
    wallets: List<Wallet>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    emptyTitle: String = stringResource(R.string.ui_wallet_picker_empty_title),
    emptyMessage: String = stringResource(R.string.ui_wallet_picker_empty_message),
    emptyAction: EmptyAction? = null,
) {
    if (wallets.isEmpty()) {
        EmptyHint(
            title = emptyTitle,
            message = emptyMessage,
            icon = Icons.Rounded.AccountBalanceWallet,
            tone = Tone.Peach,
            modifier = modifier,
            action = emptyAction,
        )
        return
    }
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        wallets.forEach { wallet ->
            PillChip(
                label = wallet.name,
                selected = wallet.id == selectedId,
                onClick = { onSelect(wallet.id) },
                leading = { WalletAvatar(wallet.type, wallet.colorHex, size = BadgeSize.XSmall) },
            )
        }
    }
}

/** Pilihan warna kategori/wallet. Null = warna default tema. Bentuk titik sama dengan lencana ikon. */
@Composable
fun ColorChoices(selected: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm + Spacing.xxs),
    ) {
        item {
            ColorDot(color = MaterialTheme.colorScheme.secondaryContainer, selected = selected == null, label = stringResource(R.string.ui_color_default)) {
                onSelect(null)
            }
        }
        items(CategoryPalette.hexes, key = { it }) { hex ->
            ColorDot(color = hex.toComposeColor() ?: Color.Gray, selected = selected == hex, label = stringResource(R.string.ui_color_hex, hex)) { onSelect(hex) }
        }
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, label: String, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    val shape = BadgeSize.Medium.shape()
    Box(
        modifier = Modifier
            .size(BadgeSize.Medium.box)
            .clip(shape)
            .then(if (selected) Modifier.border(2.dp, ring, shape) else Modifier)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .semantics { contentDescription = label }
            .padding(Spacing.xs)
            .background(color, BadgeSize.Small.shape()),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Rounded.Check, contentDescription = null, tint = Color.White, modifier = Modifier.size(18.dp))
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
) {
    val style = MaterialTheme.typography.displaySmall.copy(color = accent)
    val amountDesc = stringResource(R.string.ui_amount_desc)
    Column(modifier.fillMaxWidth()) {
        Text(stringResource(R.string.common_amount), style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Row(verticalAlignment = Alignment.Bottom, modifier = Modifier.padding(top = Spacing.xs)) {
            Text(
                "Rp",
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
