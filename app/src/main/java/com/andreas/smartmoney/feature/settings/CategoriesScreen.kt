@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.annotation.StringRes
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.selectable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AppBottomSheet
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.shape
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind

data class PendingCategoryDelete(val category: Category, val used: Int, val targets: List<Category>)

@Composable
fun CategoriesScreen(vm: CategoriesViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var tab by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }
    val visible = categories.filter { it.kind == tab }
    val kindLabels = categoryKindLabels()
    val tabLabel = kindLabels.getValue(tab).lowercase()

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text.resolve(context)) } }

    DetailScaffold(
        title = stringResource(R.string.common_category),
        onBack = onBack,
        snackbar = snackbar,
        floatingActionButton = { AddFab(stringResource(R.string.category_add), { creating = true }) },
    ) { padding ->
        LazyColumn(
            Modifier.fillMaxWidth().padding(padding),
            contentPadding = PaddingValues(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.sm, bottom = Spacing.fabClearance),
        ) {
            item {
                SegmentedChoice(
                    items = listOf(CategoryKind.EXPENSE, CategoryKind.INCOME),
                    selected = tab,
                    label = { kindLabels.getValue(it) },
                    onSelect = { tab = it },
                )
            }
            item {
                SectionLabel(
                    stringResource(R.string.category_count, visible.size, tabLabel),
                    Modifier.padding(horizontal = Spacing.xs),
                )
            }
            if (visible.isEmpty()) {
                item {
                    EmptyHint(
                        title = stringResource(R.string.category_empty_title),
                        message = stringResource(R.string.category_empty_message, tabLabel),
                        icon = Icons.Rounded.Category,
                        tone = Tone.Mint,
                        action = EmptyAction(stringResource(R.string.category_create), { creating = true }),
                    )
                }
            }
            itemsIndexed(visible, key = { _, it -> it.id }) { index, category ->
                // Baris digabung menjadi satu kartu: sudut atas di baris pertama, sudut bawah di baris terakhir.
                CategoryCardRow(
                    category = category,
                    first = index == 0,
                    last = index == visible.lastIndex,
                    onEdit = { editing = category },
                    onToggleArchived = { vm.setArchived(category, !category.isArchived) },
                    onDelete = { vm.requestDelete(category) },
                )
            }
        }
    }

    if (creating || editing != null) {
        CategoryEditorSheet(
            initial = editing,
            defaultKind = tab,
            onSave = { id, name, kind, icon, color ->
                vm.save(id, name, kind, icon, color) {
                    creating = false
                    editing = null
                }
            },
            onDismiss = {
                creating = false
                editing = null
            },
        )
    }

    pending?.let { request ->
        var target by remember(request) { mutableStateOf(request.targets.firstOrNull()) }
        SoftDialog(
            title = stringResource(R.string.category_delete_title, request.category.name),
            onDismissRequest = vm::cancelDelete,
            icon = Icons.Rounded.Warning,
            tone = Tone.Rose,
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { vm.confirmDelete(target?.id) },
            confirmEnabled = !(request.used > 0 && target == null),
            destructive = true,
        ) {
            if (request.used == 0) {
                DialogText(stringResource(R.string.category_delete_unused), centered = true)
            } else {
                DialogText(stringResource(R.string.category_delete_used, request.used), centered = true)
                if (request.targets.isEmpty()) {
                    InfoNote(stringResource(R.string.category_delete_no_target), kind = NoteKind.Warning)
                } else {
                    Dropdown(
                        label = stringResource(R.string.category_move_to),
                        items = request.targets,
                        selected = target,
                        itemLabel = { it.name },
                        onSelect = { target = it },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        }
    }
}

/** Teks jenis kategori: Pengeluaran atau Pemasukan. */
@StringRes
private fun CategoryKind.labelRes(): Int =
    if (this == CategoryKind.EXPENSE) R.string.common_expense else R.string.common_income

/** Label jenis untuk SegmentedChoice, yang lambda labelnya tidak boleh memanggil stringResource. */
@Composable
private fun categoryKindLabels(): Map<CategoryKind, String> = mapOf(
    CategoryKind.EXPENSE to stringResource(CategoryKind.EXPENSE.labelRes()),
    CategoryKind.INCOME to stringResource(CategoryKind.INCOME.labelRes()),
)

@Composable
private fun CategoryCardRow(
    category: Category,
    first: Boolean,
    last: Boolean,
    onEdit: () -> Unit,
    onToggleArchived: () -> Unit,
    onDelete: () -> Unit,
) {
    val corner = MaterialTheme.shapes.large.topStart
    val none = androidx.compose.foundation.shape.CornerSize(0.dp)
    val shape = androidx.compose.foundation.shape.RoundedCornerShape(
        topStart = if (first) corner else none,
        topEnd = if (first) corner else none,
        bottomStart = if (last) corner else none,
        bottomEnd = if (last) corner else none,
    )
    androidx.compose.material3.Surface(shape = shape, color = MaterialTheme.colorScheme.surfaceContainerLowest) {
        Column {
            if (!first) ListDivider()
            CategoryRow(category, onEdit, onToggleArchived, onDelete)
        }
    }
}

@Composable
private fun CategoryRow(category: Category, onEdit: () -> Unit, onToggleArchived: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ListRow(
        title = category.name,
        onClick = onEdit,
        leading = { CategoryAvatar(category.iconKey, category.colorHex) },
        subtitleContent = {
            Row(horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs)) {
                StatusPill(
                    stringResource(if (category.systemKey != null) R.string.category_badge_system else R.string.category_badge_custom),
                    tone = if (category.systemKey != null) Tone.Neutral else Tone.Lavender,
                )
                if (category.isArchived) StatusPill(stringResource(R.string.category_badge_archived), tone = Tone.Peach)
            }
        },
        trailing = {
            Box {
                ActionIcon(Icons.Rounded.MoreVert, stringResource(R.string.category_menu_desc, category.name), { menu = true })
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = MaterialTheme.shapes.medium,
                    containerColor = MaterialTheme.colorScheme.surfaceContainerLowest,
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(if (category.isArchived) R.string.category_activate else R.string.common_archive))
                        },
                        leadingIcon = { Icon(if (category.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null) },
                        onClick = {
                            menu = false
                            onToggleArchived()
                        },
                    )
                    if (category.systemKey == null) {
                        DropdownMenuItem(
                            text = { Text(stringResource(R.string.common_delete), color = MaterialTheme.colorScheme.error) },
                            leadingIcon = { Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.error) },
                            onClick = {
                                menu = false
                                onDelete()
                            },
                        )
                    }
                }
            }
        },
    )
}

@Composable
private fun CategoryEditorSheet(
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
