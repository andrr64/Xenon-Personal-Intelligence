package com.andreas.smartmoney.feature.settings

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.ui.components.AppBottomSheet
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.shape
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind

@Composable
internal fun CategoryEditorSheet(
    initial: Category?,
    defaultKind: CategoryKind,
    onSave: (Long?, String, CategoryKind, String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.kind ?: defaultKind) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "other") }
    var colorHex by remember { mutableStateOf(initial?.colorHex) }
    val kindLocked = initial != null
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
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs)) {
            CategoryAvatar(iconKey, colorHex, size = BadgeSize.Large)
            Column {
                Text(name.ifBlank { untitled }, style = MaterialTheme.typography.titleMedium)
                Text(kindLabels.getValue(kind), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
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
                    onSelect = { kind = it },
                )
            }
        }
        FormSection(stringResource(R.string.category_icon_section)) {
            LazyVerticalGrid(
                columns = GridCells.Adaptive(BadgeSize.Medium.box + Spacing.sm),
                modifier = Modifier.height(232.dp),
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
                            .then(if (selected) Modifier.border(2.dp, ring, BadgeSize.Medium.shape()) else Modifier)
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
