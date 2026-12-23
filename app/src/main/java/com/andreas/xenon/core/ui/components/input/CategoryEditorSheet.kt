@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.core.ui.components.input

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.icons.CategoryPalette
import com.andreas.xenon.core.ui.icons.IconCatalog
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.shape
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind
import com.andreas.xenon.core.ui.components.feedback.AppBottomSheet
import com.andreas.xenon.core.ui.components.feedback.CategoryAvatar
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.FormSection
import com.andreas.xenon.core.ui.components.layout.PreviewHeaderRow

/** Label jenis kategori untuk tampilan, karena lambda [SegmentedChoice] tidak bersifat Composable. */
@Composable
fun categoryKindLabels(): Map<CategoryKind, String> = mapOf(
    CategoryKind.EXPENSE to stringResource(CategoryKind.EXPENSE.labelRes()),
    CategoryKind.INCOME to stringResource(CategoryKind.INCOME.labelRes()),
)

/** Sheet tambah/ubah kategori beserta pilihan jenis, ikon, dan warnanya. */
@Composable
fun CategoryEditorSheet(
    initial: Category?,
    defaultKind: CategoryKind,
    onSave: (Long?, String, CategoryKind, String, String?) -> Unit,
    onDismiss: () -> Unit,
    lockKind: Boolean = false,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.kind ?: defaultKind) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "other") }
    var colorHex by remember {
        mutableStateOf<String?>(initial?.colorHex ?: CategoryPalette.defaultColorFor(initial?.kind ?: defaultKind))
    }
    val kindLocked = initial != null || lockKind
    val kindLabels = categoryKindLabels()
    val untitled = stringResource(R.string.category_name_untitled)

    AppBottomSheet(
        title = stringResource(
            if (initial == null) R.string.category_editor_new_title else R.string.category_editor_edit_title,
        ),
        onDismissRequest = onDismiss,
        confirmLabel = stringResource(R.string.common_save),
        onConfirm = { onSave(initial?.id, name, kind, iconKey, colorHex) },
        confirmEnabled = name.isNotBlank(),
    ) {
        PreviewHeaderRow(
            title = name.ifBlank { untitled },
            subtitle = kindLabels.getValue(kind),
        ) {
            CategoryAvatar(iconKey, colorHex, size = BadgeSize.Large)
        }
        AppTextField(
            value = name,
            onValueChange = { name = it },
            label = stringResource(R.string.common_name),
            placeholder = stringResource(R.string.category_name_example),
        )
        if (kindLocked) {
            InfoNote(stringResource(R.string.category_kind_locked))
        } else {
            FormSection(stringResource(R.string.category_kind_section)) {
                SegmentedChoice(
                    items = listOf(CategoryKind.EXPENSE, CategoryKind.INCOME),
                    selected = kind,
                    label = { kindLabels.getValue(it) },
                    onSelect = { newKind ->
                        val oldDefault = CategoryPalette.defaultColorFor(kind)
                        if (colorHex == null || colorHex == oldDefault) {
                            colorHex = CategoryPalette.defaultColorFor(newKind)
                        }
                        kind = newKind
                    },
                )
            }
        }
        FormSection(stringResource(R.string.category_icon_section)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(BadgeSize.Medium.box + Spacing.sm),
                modifier = Modifier.height(Sizes.iconGridHeight),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                items(IconCatalog.keys, key = { it }) { key ->
                    val selected = key == iconKey
                    val ring = MaterialTheme.colorScheme.primary
                    val iconDesc = stringResource(R.string.category_icon_desc, key)
                    Box(
                        Modifier
                            .clip(BadgeSize.Medium.shape())
                            .then(
                                if (selected) Modifier.border(Sizes.selectionBorder, ring, BadgeSize.Medium.shape())
                                else Modifier
                            )
                            .selectable(selected = selected, role = Role.RadioButton, onClick = { iconKey = key })
                            .semantics { contentDescription = iconDesc }
                            .padding(Spacing.xs),
                        contentAlignment = Alignment.Center,
                    ) {
                        CategoryAvatar(iconKey = key, colorHex = if (selected) colorHex else null, size = BadgeSize.Medium)
                    }
                }
            }
        }
        FormSection(stringResource(R.string.category_color_section)) {
            ColorChoices(selected = colorHex, onSelect = { colorHex = it })
        }
    }
}
