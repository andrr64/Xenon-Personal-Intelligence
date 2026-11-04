@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.icons.CategoryPalette
import com.andreas.xenon.core.icons.IconCatalog
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.raised
import com.andreas.xenon.core.ui.theme.shape
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.Wallet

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
                    modifier = Modifier.padding(horizontal = Spacing.sm),
                )
            }
        }
    }
}

/**
 * Chip standar berbentuk pil bergaya Google Play: permukaan tonal lembut (surfaceContainer) saat tidak terpilih,
 * dan primaryContainer beraksen saat terpilih.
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
    val container by animateColorAsState(
        if (selected) scheme.primaryContainer else scheme.surfaceContainer,
        label = "chip",
    )
    val content = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    Row(
        modifier
            .heightIn(min = 40.dp)
            .clip(ControlShape)
            .background(container, ControlShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .then(if (contentDescription != null) Modifier.semantics { this.contentDescription = contentDescription } else Modifier)
            .padding(start = if (leading != null) Spacing.sm else Spacing.lg, end = if (trailingIcon != null) Spacing.md else Spacing.lg),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        leading?.invoke()
        Text(
            label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = content,
        )
        if (trailingIcon != null) Icon(trailingIcon, contentDescription = null, tint = content, modifier = Modifier.size(18.dp))
    }
}

/** Chip kategori berlencana, mengalir ke baris berikutnya. Mendukung multi-pilihan dan tombol tambah kategori baru. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onAddCategory: (() -> Unit)? = null,
    emptyAction: EmptyAction? = null,
) {
    if (categories.isEmpty() && onAddCategory == null) {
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
        if (onAddCategory != null) {
            PillChip(
                label = stringResource(R.string.tx_category_new),
                selected = false,
                onClick = onAddCategory,
                leading = {
                    Icon(
                        Icons.Rounded.Add,
                        contentDescription = stringResource(R.string.tx_category_add),
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.primary,
                    )
                },
            )
        }
        categories.forEach { category ->
            val isSelected = category.id in selectedIds
            PillChip(
                label = category.name,
                selected = isSelected,
                onClick = { onToggle(category.id) },
                leading = { CategoryAvatar(category.iconKey, category.colorHex, size = BadgeSize.XSmall) },
            )
        }
    }
}

/** Chip kategori untuk single-selection (kompatibilitas dengan form sederhana). */
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onAddCategory: (() -> Unit)? = null,
    emptyAction: EmptyAction? = null,
) {
    CategoryPicker(
        categories = categories,
        selectedIds = if (selectedId != null) setOf(selectedId) else emptySet(),
        onToggle = onSelect,
        modifier = modifier,
        onAddCategory = onAddCategory,
        emptyAction = emptyAction,
    )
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
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ColorChoices(selected: String?, onSelect: (String?) -> Unit, modifier: Modifier = Modifier) {
    FlowRow(
        modifier = modifier.padding(vertical = Spacing.xs),
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm + Spacing.xxs),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm + Spacing.xxs),
    ) {
        ColorDot(color = MaterialTheme.colorScheme.secondaryContainer, selected = selected == null, label = stringResource(R.string.ui_color_default)) {
            onSelect(null)
        }
        CategoryPalette.hexes.forEach { hex ->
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
