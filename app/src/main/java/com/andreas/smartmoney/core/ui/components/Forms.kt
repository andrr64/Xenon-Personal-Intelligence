@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.Wallet
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.material3.MenuAnchorType
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import com.andreas.smartmoney.core.icons.CategoryPalette
import com.andreas.smartmoney.core.money.MoneyInput

/** Dropdown sederhana untuk pilihan dari daftar (dokumen 06 §4). */
@Composable
fun <T> Dropdown(
    label: String,
    items: List<T>,
    selected: T?,
    itemLabel: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(
        expanded = expanded && enabled,
        onExpandedChange = { if (enabled) expanded = !expanded },
        modifier = modifier,
    ) {
        OutlinedTextField(
            value = selected?.let(itemLabel).orEmpty(),
            onValueChange = {},
            readOnly = true,
            enabled = enabled,
            label = { Text(label) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            modifier = Modifier
                .menuAnchor(MenuAnchorType.PrimaryNotEditable, enabled)
                .fillMaxWidth(),
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            items.forEach { item ->
                DropdownMenuItem(
                    text = { Text(itemLabel(item)) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

/** Field uang: digit disimpan mentah, tampilan dikelompokkan dengan titik. */
@Composable
fun MoneyField(
    label: String,
    digits: String,
    onDigitsChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    error: String? = null,
    supportingText: String? = null,
) {
    OutlinedTextField(
        value = MoneyInput.grouped(digits),
        onValueChange = { onDigitsChange(MoneyInput.digitsOnly(it)) },
        label = { Text(label) },
        prefix = { Text("Rp ") },
        singleLine = true,
        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Number),
        isError = error != null,
        supportingText = { Text(error ?: supportingText.orEmpty()) },
        modifier = modifier.fillMaxWidth(),
    )
}

/** Pilihan warna kategori/wallet. Null = warna default tema. */
@Composable
fun ColorChoices(selected: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    LazyRow(
        modifier = modifier.padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        item {
            ColorDot(color = MaterialTheme.colorScheme.secondaryContainer, selected = selected == null) {
                onSelect(null)
            }
        }
        items(CategoryPalette.hexes) { hex ->
            ColorDot(color = hex.toComposeColor() ?: Color.Gray, selected = selected == hex) { onSelect(hex) }
        }
    }
}

@Composable
private fun ColorDot(color: Color, selected: Boolean, onClick: () -> Unit) {
    val ring = MaterialTheme.colorScheme.onSurface
    Box(
        modifier = Modifier
            .size(40.dp)
            .then(if (selected) Modifier.border(2.dp, ring, RoundedCornerShape(13.dp)) else Modifier)
            .padding(4.dp)
            .background(color, RoundedCornerShape(9.dp))
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) {
        if (selected) Icon(Icons.Filled.Check, contentDescription = "Dipilih", tint = Color.White, modifier = Modifier.size(18.dp))
    }
}

/**
 * Nominal besar untuk form transaksi: angka serif yang membesar sambil diketik, diberi warna sesuai jenis.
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
    Column(modifier.fillMaxWidth()) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(
                "Rp",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(end = 10.dp, bottom = 6.dp),
            )
            BasicTextField(
                value = MoneyInput.grouped(digits),
                onValueChange = { onDigitsChange(MoneyInput.digitsOnly(it)) },
                textStyle = style,
                singleLine = true,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                cursorBrush = SolidColor(accent),
                modifier = Modifier
                    .weight(1f)
                    .then(if (focusRequester != null) Modifier.focusRequester(focusRequester) else Modifier)
                    .semantics { contentDescription = "Jumlah dalam rupiah" },
                decorationBox = { inner ->
                    Box {
                        if (digits.isEmpty()) Text("0", style = style.copy(color = MaterialTheme.colorScheme.outlineVariant))
                        inner()
                    }
                },
            )
        }
        HorizontalDivider(
            modifier = Modifier.padding(top = 8.dp),
            thickness = if (error != null) 2.dp else 1.dp,
            color = if (error != null) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.outlineVariant,
        )
        if (error != null) {
            Text(error, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

/** Pilihan jenis dalam satu baris segmented, misalnya Pengeluaran | Pemasukan | Transfer. */
@Composable
fun <T> SegmentedChoice(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    SingleChoiceSegmentedButtonRow(modifier.fillMaxWidth()) {
        items.forEachIndexed { index, item ->
            SegmentedButton(
                selected = item == selected,
                onClick = { onSelect(item) },
                shape = SegmentedButtonDefaults.itemShape(index = index, count = items.size),
                label = { Text(label(item), maxLines = 1) },
            )
        }
    }
}

/** Chip kategori berikon, mengalir ke baris berikutnya bila tidak muat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        categories.forEach { category ->
            val tint = category.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary
            FilterChip(
                selected = category.id == selectedId,
                onClick = { onSelect(category.id) },
                label = { Text(category.name, maxLines = 1) },
                leadingIcon = {
                    Icon(
                        IconCatalog.iconFor(category.iconKey),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

/** Chip wallet, mengalir ke baris berikutnya bila tidak muat. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WalletPicker(
    wallets: List<Wallet>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
) {
    FlowRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        wallets.forEach { wallet ->
            val tint = wallet.colorHex?.toComposeColor() ?: MaterialTheme.colorScheme.primary
            FilterChip(
                selected = wallet.id == selectedId,
                onClick = { onSelect(wallet.id) },
                label = { Text(wallet.name, maxLines = 1) },
                leadingIcon = {
                    Icon(
                        IconCatalog.iconFor("wallet"),
                        contentDescription = null,
                        tint = tint,
                        modifier = Modifier.size(18.dp),
                    )
                },
            )
        }
    }
}

/** Baris chip pilihan tunggal (mis. jenis transaksi). */
@Composable
fun <T> ChoiceChips(
    items: List<T>,
    selected: T,
    label: (T) -> String,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(modifier = modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { item ->
            FilterChip(
                selected = item == selected,
                onClick = { onSelect(item) },
                label = { Text(label(item)) },
            )
        }
    }
}
