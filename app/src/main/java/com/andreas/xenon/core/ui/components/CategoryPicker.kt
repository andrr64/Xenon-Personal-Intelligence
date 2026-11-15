package com.andreas.xenon.core.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.icons.IconCatalog
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.domain.model.Category

/** Daftar kategori vertikal yang dapat dicari (mode search). Mendukung multi-pilihan dan tambah kategori baru. */
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onAddCategory: (() -> Unit)? = null,
    emptyAction: EmptyAction? = null,
) {
    CategoryPickerList(
        categories = categories,
        selectedIds = selectedIds,
        onToggle = onToggle,
        multiSelect = true,
        modifier = modifier,
        onAddCategory = onAddCategory,
        emptyAction = emptyAction,
    )
}

/** Daftar kategori vertikal dengan mode pencarian untuk single-selection (kompatibilitas dengan form sederhana). */
@Composable
fun CategoryPicker(
    categories: List<Category>,
    selectedId: Long?,
    onSelect: (Long) -> Unit,
    modifier: Modifier = Modifier,
    onAddCategory: (() -> Unit)? = null,
    emptyAction: EmptyAction? = null,
) {
    CategoryPickerList(
        categories = categories,
        selectedIds = if (selectedId != null) setOf(selectedId) else emptySet(),
        onToggle = onSelect,
        multiSelect = false,
        modifier = modifier,
        onAddCategory = onAddCategory,
        emptyAction = emptyAction,
    )
}

@Composable
private fun CategoryPickerList(
    categories: List<Category>,
    selectedIds: Set<Long>,
    onToggle: (Long) -> Unit,
    multiSelect: Boolean,
    modifier: Modifier = Modifier,
    onAddCategory: (() -> Unit)? = null,
    emptyAction: EmptyAction? = null,
) {
    if (categories.isEmpty()) {
        val action = emptyAction ?: onAddCategory?.let {
            EmptyAction(stringResource(R.string.tx_category_new), it, Icons.Rounded.Add)
        }
        EmptyHint(
            title = stringResource(R.string.ui_category_picker_empty_title),
            message = stringResource(R.string.ui_category_picker_empty_message),
            icon = IconCatalog.iconFor("other"),
            modifier = modifier,
            action = action,
        )
        return
    }

    val scheme = MaterialTheme.colorScheme
    var query by rememberSaveable { mutableStateOf("") }
    val trimmedQuery = query.trim()
    val filtered = if (trimmedQuery.isEmpty()) {
        categories
    } else {
        categories.filter { it.name.contains(trimmedQuery, ignoreCase = true) }
    }
    val listScroll = rememberScrollState()
    LaunchedEffect(trimmedQuery) { listScroll.scrollTo(0) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Spacing.sm),
    ) {
        AppTextField(
            value = query,
            onValueChange = { query = it },
            label = stringResource(R.string.tx_category_search_placeholder),
            leadingIcon = Icons.Rounded.Search,
            trailingIcon = if (query.isNotEmpty()) {
                {
                    ActionIcon(
                        icon = Icons.Rounded.Close,
                        contentDescription = stringResource(R.string.tx_category_search_clear),
                        onClick = { query = "" },
                    )
                }
            } else {
                null
            },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        )

        val selectedNames = categories.filter { it.id in selectedIds }.map { it.name }
        if (selectedNames.isNotEmpty() || onAddCategory != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                if (selectedNames.isNotEmpty()) {
                    val summaryText = if (multiSelect) {
                        stringResource(R.string.tx_category_selected_count, selectedNames.size) +
                            ": " + selectedNames.joinToString(", ")
                    } else {
                        selectedNames.first()
                    }
                    Text(
                        text = summaryText,
                        style = MaterialTheme.typography.labelLarge,
                        color = scheme.primary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f).padding(end = Spacing.sm),
                    )
                } else {
                    Spacer(Modifier.weight(1f))
                }
                if (onAddCategory != null) {
                    Row(
                        modifier = Modifier
                            .clip(ControlShape)
                            .clickable(onClick = onAddCategory)
                            .padding(horizontal = Spacing.sm, vertical = Spacing.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.tx_category_add),
                            modifier = Modifier.size(16.dp),
                            tint = scheme.primary,
                        )
                        Text(
                            text = stringResource(R.string.tx_category_new),
                            style = MaterialTheme.typography.labelLarge,
                            color = scheme.primary,
                            fontWeight = FontWeight.Medium,
                        )
                    }
                }
            }
        }

        if (filtered.isEmpty()) {
            EmptyHint(
                title = stringResource(R.string.tx_category_search_empty_title),
                message = stringResource(R.string.tx_category_search_empty_message),
                icon = Icons.Rounded.Search,
                action = onAddCategory?.let {
                    EmptyAction(stringResource(R.string.tx_category_new), it, Icons.Rounded.Add)
                },
            )
        } else {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                shape = MaterialTheme.shapes.large,
                color = scheme.surfaceContainer,
                border = BorderStroke(1.dp, scheme.outlineVariant),
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 264.dp)
                        .verticalScroll(listScroll),
                ) {
                    filtered.forEachIndexed { index, category ->
                        CategoryListRow(
                            category = category,
                            selected = category.id in selectedIds,
                            multiSelect = multiSelect,
                            onClick = { onToggle(category.id) },
                        )
                        if (index < filtered.lastIndex) {
                            HorizontalDivider(
                                thickness = 0.5.dp,
                                color = scheme.outlineVariant.copy(alpha = 0.5f),
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun CategoryListRow(
    category: Category,
    selected: Boolean,
    multiSelect: Boolean,
    onClick: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val background by animateColorAsState(
        targetValue = if (selected) scheme.primaryContainer else Color.Transparent,
        label = "categoryRowBg",
    )
    val textColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface
    val role = if (multiSelect) Role.Checkbox else Role.RadioButton
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .background(background)
            .selectable(selected = selected, role = role, onClick = onClick)
            .padding(horizontal = Spacing.md, vertical = Spacing.sm),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Spacing.md),
    ) {
        CategoryAvatar(category.iconKey, category.colorHex, size = BadgeSize.Small)
        Text(
            text = category.name,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f),
        )
        if (selected) {
            Icon(
                imageVector = Icons.Rounded.Check,
                contentDescription = null,
                tint = if (scheme.isLight) scheme.primary else scheme.onPrimaryContainer,
                modifier = Modifier.size(20.dp),
            )
        }
    }
}
