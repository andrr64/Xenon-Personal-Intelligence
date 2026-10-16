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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Archive
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.SmartToy
import androidx.compose.material.icons.rounded.Storage
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.Unarchive
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.ui.text.resolve
import com.andreas.smartmoney.R
import com.andreas.smartmoney.domain.usecase.CategoryRules
import com.andreas.smartmoney.domain.repository.CategoryRepository
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.ActionIcon
import com.andreas.smartmoney.core.ui.components.AddFab
import com.andreas.smartmoney.core.ui.components.AppBottomSheet
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonSize
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.Chevron
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.DialogText
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.EmptyAction
import com.andreas.smartmoney.core.ui.components.EmptyHint
import com.andreas.smartmoney.core.ui.components.FormSection
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NoteKind
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SecretField
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.SegmentedChoice
import com.andreas.smartmoney.core.ui.components.SoftDialog
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.theme.shape
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.core.ui.text.toUiText
import com.andreas.smartmoney.core.ui.text.uiText
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Pesan singkat untuk snackbar di layar pengaturan. Teksnya berupa UiText, bukan String. */
data class SettingsMessage(val text: UiText)

/** Versi non-Composable dari asString(), dipakai untuk snackbar yang dikirim dari coroutine. */
@Composable
fun SettingsScreen(
    onSecurity: () -> Unit,
    onAppearance: () -> Unit,
    onCategories: () -> Unit,
    onAi: () -> Unit,
    onData: () -> Unit,
    onAbout: () -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = Spacing.xxl)) {
            ScreenHeader(stringResource(R.string.common_settings), subtitle = stringResource(R.string.settings_subtitle))
            SectionLabel(stringResource(R.string.settings_section_general), Modifier.padding(horizontal = Spacing.textGutter).padding(top = 0.dp))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.Lock, Tone.Lavender, R.string.settings_security_title, R.string.settings_security_subtitle, onSecurity)
                ListDivider()
                SettingRow(Icons.Rounded.Palette, Tone.Peach, R.string.settings_appearance_title, R.string.settings_appearance_subtitle, onAppearance)
                ListDivider()
                SettingRow(Icons.Rounded.Category, Tone.Mint, R.string.common_category, R.string.settings_categories_subtitle, onCategories)
                ListDivider()
                ListRow(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_value),
                    enabled = false,
                    leading = { IconBadge(Icons.Rounded.Language, Tone.Neutral) },
                    trailing = { StatusPill(stringResource(R.string.settings_appearance_soon)) },
                )
            }
            SectionLabel(stringResource(R.string.settings_section_advanced), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.SmartToy, Tone.Rose, R.string.settings_ai_title, R.string.settings_ai_subtitle, onAi)
                ListDivider()
                SettingRow(Icons.Rounded.Storage, Tone.Lavender, R.string.settings_data_title, R.string.settings_data_subtitle, onData)
            }
            SectionLabel(stringResource(R.string.common_other), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.Info, Tone.Mint, R.string.settings_about_title, R.string.settings_about_subtitle, onAbout)
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    tone: Tone,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    onClick: () -> Unit,
) {
    ListRow(
        title = stringResource(titleRes),
        subtitle = stringResource(subtitleRes),
        onClick = onClick,
        leading = { IconBadge(icon, tone) },
        trailing = { Chevron() },
    )
}

class SecurityViewModel(private val lock: AppLock) : ViewModel() {
    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    val pinEnabled: StateFlow<Boolean> = lock.pinEnabled
    val autoLockMinutes: StateFlow<Int> = lock.autoLockMinutes

    /** PIN diterima sebagai CharArray dan diisi nol setelah dipakai (dokumen 03 §6). */
    fun enablePin(pin: CharArray, confirm: CharArray, onDone: () -> Unit) {
        val same = pin.contentEquals(confirm)
        confirm.fill('\u0000')
        if (!same) {
            pin.fill('\u0000')
            return reject(uiText(R.string.security_msg_pin_mismatch))
        }
        perform(onDone, pin) { lock.enablePin(pin); uiText(R.string.security_msg_pin_enabled) }
    }

    fun changePin(old: CharArray, pin: CharArray, confirm: CharArray, onDone: () -> Unit) {
        val same = pin.contentEquals(confirm)
        confirm.fill('\u0000')
        if (!same) {
            old.fill('\u0000')
            pin.fill('\u0000')
            return reject(uiText(R.string.security_msg_pin_mismatch))
        }
        perform(onDone, old, pin) { lock.changePin(old, pin); uiText(R.string.security_msg_pin_changed) }
    }

    fun disablePin(pin: CharArray, onDone: () -> Unit) {
        perform(onDone, pin) { lock.disablePin(pin); uiText(R.string.security_msg_pin_disabled) }
    }

    fun setAutoLock(minutes: Int) {
        viewModelScope.launch { lock.setAutoLockMinutes(minutes) }
    }

    private fun reject(text: UiText) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }

    /** Menjalankan aksi PIN; pesan galat tampil, dialog tetap terbuka bila gagal. PIN diisi nol di akhir. */
    private fun perform(onDone: () -> Unit, vararg pins: CharArray, block: suspend () -> UiText) {
        viewModelScope.launch {
            try {
                val text = block()
                _message.emit(SettingsMessage(text))
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            } finally {
                pins.forEach { it.fill('\u0000') }
            }
        }
    }
}

@Composable
fun SecurityScreen(vm: SecurityViewModel, onBack: () -> Unit) {
    val pinEnabled by vm.pinEnabled.collectAsStateWithLifecycle()
    val autoLock by vm.autoLockMinutes.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    val context = LocalContext.current
    var dialog by remember { mutableStateOf<PinDialogKind?>(null) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text.resolve(context)) } }

    DetailScaffold(title = stringResource(R.string.settings_security_title), onBack = onBack, snackbar = snackbar) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            SectionCard(
                title = stringResource(R.string.security_pin_title),
                subtitle = if (pinEnabled) {
                    stringResource(R.string.security_pin_on_desc)
                } else {
                    stringResource(R.string.security_pin_off_desc)
                },
                icon = if (pinEnabled) Icons.Rounded.Lock else Icons.Rounded.LockOpen,
                tone = if (pinEnabled) Tone.Mint else Tone.Peach,
                trailing = {
                    StatusPill(
                        stringResource(if (pinEnabled) R.string.security_pin_status_on else R.string.security_pin_status_off),
                        tone = if (pinEnabled) Tone.Mint else Tone.Neutral,
                        dot = true,
                    )
                },
            ) {
                if (!pinEnabled) {
                    AppButton(
                        stringResource(R.string.security_pin_enable),
                        { dialog = PinDialogKind.ENABLE },
                        size = ButtonSize.Medium,
                        icon = Icons.Rounded.Lock,
                        modifier = Modifier.fillMaxWidth(),
                    )
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(Spacing.sm)) {
                        AppButton(
                            stringResource(R.string.security_pin_change),
                            { dialog = PinDialogKind.CHANGE },
                            variant = ButtonVariant.Tonal,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.Password,
                            modifier = Modifier.weight(1f),
                        )
                        AppButton(
                            stringResource(R.string.security_pin_disable_action),
                            { dialog = PinDialogKind.DISABLE },
                            variant = ButtonVariant.DangerSoft,
                            size = ButtonSize.Medium,
                            icon = Icons.Rounded.LockOpen,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }
            if (pinEnabled) {
                SectionCard(
                    title = stringResource(R.string.security_autolock_title),
                    subtitle = stringResource(R.string.security_autolock_subtitle),
                    icon = Icons.Rounded.Timer,
                    tone = Tone.Lavender,
                ) {
                    val autoLockItems = AUTO_LOCK_OPTIONS.map { (minutes, labelRes) -> minutes to stringResource(labelRes) }
                    Dropdown(
                        label = stringResource(R.string.security_autolock_limit),
                        items = autoLockItems,
                        selected = autoLockItems.firstOrNull { it.first == autoLock },
                        itemLabel = { it.second },
                        onSelect = { vm.setAutoLock(it.first) },
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
            InfoNote(stringResource(R.string.security_info_encryption))
        }
    }

    when (dialog) {
        PinDialogKind.ENABLE -> PinDialog(
            title = R.string.security_pin_enable,
            labels = listOf(R.string.security_pin_new, R.string.security_pin_repeat),
            hint = R.string.security_pin_hint_new,
            onSubmit = { values -> vm.enablePin(values[0].toCharArray(), values[1].toCharArray()) { dialog = null } },
            onDismiss = { dialog = null },
        )
        PinDialogKind.CHANGE -> PinDialog(
            title = R.string.security_pin_change,
            labels = listOf(R.string.security_pin_old, R.string.security_pin_new, R.string.security_pin_repeat_new),
            hint = null,
            onSubmit = { values ->
                vm.changePin(values[0].toCharArray(), values[1].toCharArray(), values[2].toCharArray()) { dialog = null }
            },
            onDismiss = { dialog = null },
        )
        PinDialogKind.DISABLE -> PinDialog(
            title = R.string.security_pin_disable,
            labels = listOf(R.string.security_pin_current),
            hint = R.string.security_pin_hint_disable,
            onSubmit = { values -> vm.disablePin(values[0].toCharArray()) { dialog = null } },
            onDismiss = { dialog = null },
            destructive = true,
        )
        null -> Unit
    }
}

private enum class PinDialogKind { ENABLE, CHANGE, DISABLE }

/** Pasangan (menit, id teks label). Teks di-resolve di Composable dengan stringResource. */
private val AUTO_LOCK_OPTIONS = listOf(
    0 to R.string.settings_autolock_now,
    1 to R.string.settings_autolock_1m,
    5 to R.string.settings_autolock_5m,
    15 to R.string.settings_autolock_15m,
)

@Composable
private fun PinDialog(
    @StringRes title: Int,
    labels: List<Int>,
    @StringRes hint: Int?,
    onSubmit: (List<String>) -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    val values = remember { mutableStateListOf(*Array(labels.size) { "" }) }
    SoftDialog(
        title = stringResource(title),
        onDismissRequest = onDismiss,
        icon = if (destructive) Icons.Rounded.LockOpen else Icons.Rounded.Lock,
        tone = if (destructive) Tone.Rose else Tone.Lavender,
        confirmLabel = stringResource(if (destructive) R.string.security_pin_disable_action else R.string.common_save),
        onConfirm = { onSubmit(values.toList()) },
        confirmEnabled = values.all { it.isNotEmpty() },
        destructive = destructive,
    ) {
        hint?.let { DialogText(stringResource(it), centered = true) }
        labels.forEachIndexed { index, label ->
            SecretField(value = values[index], onValueChange = { values[index] = it }, label = stringResource(label))
        }
    }
}

/* ---------- Kategori ---------- */

data class PendingCategoryDelete(val category: Category, val used: Int, val targets: List<Category>)

class CategoriesViewModel(private val repository: CategoryRepository) : ViewModel() {
    val categories: StateFlow<List<Category>> = repository.observe(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _pending = MutableStateFlow<PendingCategoryDelete?>(null)
    val pending: StateFlow<PendingCategoryDelete?> = _pending

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    fun save(id: Long?, name: String, kind: CategoryKind, iconKey: String, colorHex: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                if (id == null) repository.create(name, kind, iconKey, colorHex)
                else repository.update(id, name, iconKey, colorHex)
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun setArchived(category: Category, archived: Boolean) {
        viewModelScope.launch { repository.setArchived(category.id, archived) }
    }

    fun requestDelete(category: Category) {
        viewModelScope.launch {
            val used = repository.usageCount(category.id)
            val targets = CategoryRules.transferTargets(category, repository.all())
            _pending.value = PendingCategoryDelete(category, used, targets)
        }
    }

    fun confirmDelete(moveTo: Long?) {
        val pending = _pending.value ?: return
        viewModelScope.launch {
            try {
                repository.delete(pending.category.id, moveTo)
                _pending.value = null
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.toUiText()))
            }
        }
    }

    fun cancelDelete() {
        _pending.value = null
    }
}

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
