@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.xenon.feature.settings.categories

import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.input.ActionIcon
import com.andreas.xenon.core.ui.components.input.AddFab
import com.andreas.xenon.core.ui.components.feedback.CategoryAvatar
import com.andreas.xenon.core.ui.components.input.CategoryEditorSheet
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.feedback.DialogText
import com.andreas.xenon.core.ui.components.input.Dropdown
import com.andreas.xenon.core.ui.components.feedback.EmptyAction
import com.andreas.xenon.core.ui.components.feedback.EmptyHint
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.input.SegmentedChoice
import com.andreas.xenon.core.ui.components.feedback.SoftDialog
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.input.categoryKindLabels
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.resolve
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.core.ui.theme.isLight
import com.andreas.xenon.domain.model.Category
import com.andreas.xenon.domain.model.CategoryKind

data class PendingCategoryDelete(val category: Category, val used: Int, val targets: List<Category>)

@Composable
fun CategoriesScreen(vm: CategoriesViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsStateWithLifecycle()
    val pending by vm.pending.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.resolve(context)) } }

    CategoriesContent(
        categories = categories,
        pending = pending,
        snackbar = snackbar,
        onBack = onBack,
        onSetArchived = vm::setArchived,
        onRequestDelete = vm::requestDelete,
        onSave = vm::save,
        onCancelDelete = vm::cancelDelete,
        onConfirmDelete = vm::confirmDelete,
    )
}

@Composable
internal fun CategoriesContent(
    categories: List<Category>,
    pending: PendingCategoryDelete?,
    onBack: () -> Unit,
    onSetArchived: (Category, Boolean) -> Unit,
    onRequestDelete: (Category) -> Unit,
    onSave: (Long?, String, CategoryKind, String, String?, () -> Unit) -> Unit,
    onCancelDelete: () -> Unit,
    onConfirmDelete: (Long?) -> Unit,
    snackbar: SnackbarHostState = remember { SnackbarHostState() },
) {
    var tab by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }
    val visible = categories.filter { it.kind == tab }
    val kindLabels = categoryKindLabels()
    val tabLabel = kindLabels.getValue(tab).lowercase()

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
            itemsIndexed(visible, key = { _, it -> it.id }) { _, category ->
                CategoryRow(
                    category = category,
                    onEdit = { editing = category },
                    onToggleArchived = { onSetArchived(category, !category.isArchived) },
                    onDelete = { onRequestDelete(category) },
                )
            }
        }
    }

    if (creating || editing != null) {
        CategoryEditorSheet(
            initial = editing,
            defaultKind = tab,
            onSave = { id, name, kind, icon, color ->
                onSave(id, name, kind, icon, color) {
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
            onDismissRequest = onCancelDelete,
            icon = Icons.Rounded.Warning,
            tone = Tone.Rose,
            confirmLabel = stringResource(R.string.common_delete),
            onConfirm = { onConfirmDelete(target?.id) },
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
                val scheme = MaterialTheme.colorScheme
                DropdownMenu(
                    expanded = menu,
                    onDismissRequest = { menu = false },
                    shape = MaterialTheme.shapes.medium,
                    containerColor = if (scheme.isLight) scheme.surfaceContainerLowest else scheme.surfaceContainerLow,
                    tonalElevation = Sizes.elevationNone,
                    shadowElevation = Sizes.elevationNone,
                    border = BorderStroke(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.45f)),
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(
                                stringResource(if (category.isArchived) R.string.category_activate else R.string.common_archive),
                                style = MaterialTheme.typography.bodyMedium,
                            )
                        },
                        leadingIcon = { Icon(if (category.isArchived) Icons.Rounded.Unarchive else Icons.Rounded.Archive, contentDescription = null) },
                        onClick = {
                            menu = false
                            onToggleArchived()
                        },
                    )
                    if (category.systemKey == null) {
                        DropdownMenuItem(
                            text = {
                                Text(
                                    stringResource(R.string.common_delete),
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.error,
                                )
                            },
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

@XenonScreenPreview
@Composable
private fun CategoriesContentPreview() {
    XenonTheme {
        CategoriesContent(
            categories = listOf(
                Category(1L, "Makan", CategoryKind.EXPENSE, "restaurant", null, systemKey = "food", isArchived = false),
                Category(2L, "Transport", CategoryKind.EXPENSE, "directions_car", null, systemKey = null, isArchived = false),
                Category(3L, "Gaji", CategoryKind.INCOME, "payments", null, systemKey = "salary", isArchived = false),
            ),
            pending = null,
            onBack = {},
            onSetArchived = { _, _ -> },
            onRequestDelete = {},
            onSave = { _, _, _, _, _, _ -> },
            onCancelDelete = {},
            onConfirmDelete = {},
        )
    }
}
