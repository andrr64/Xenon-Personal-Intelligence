@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.HorizontalDivider
import androidx.compose.ui.draw.clip
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Category
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.CategoryAvatar
import com.andreas.smartmoney.core.ui.components.ColorChoices
import com.andreas.smartmoney.core.ui.components.ConfirmDialog
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.toComposeColor
import com.andreas.smartmoney.di.UnlockedScope
import com.andreas.smartmoney.domain.model.Category
import com.andreas.smartmoney.domain.model.CategoryKind
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import androidx.compose.material.icons.automirrored.filled.ArrowBack as Back

/** Pesan singkat untuk snackbar di layar pengaturan. */
data class SettingsMessage(val text: String)

@Composable
fun SettingsScreen(
    onSecurity: () -> Unit,
    onAppearance: () -> Unit,
    onCategories: () -> Unit,
    onAi: () -> Unit,
    onData: () -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = 24.dp)) {
            ScreenHeader("Setting")
            Column(
                Modifier
                    .padding(horizontal = 16.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(20.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
            ) {
                SettingRow(Icons.Filled.Lock, "Keamanan", "PIN dan kunci otomatis", onSecurity)
                SettingDivider()
                SettingRow(Icons.Filled.Palette, "Tampilan", "Tema terang, gelap, atau ikuti sistem", onAppearance)
                SettingDivider()
                SettingRow(Icons.Filled.Category, "Kategori", "Kelola kategori pemasukan dan pengeluaran", onCategories)
                SettingDivider()
                SettingRow(Icons.Filled.SmartToy, "AI", "Penyedia AI dan API key", onAi)
                SettingDivider()
                SettingRow(Icons.Filled.Storage, "Data", "Backup, restore, dan atur ulang", onData)
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text("Bahasa", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.outline)
                Text("Still under development", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.outline)
            }
        }
    }
}

@Composable
private fun SettingDivider() {
    HorizontalDivider(modifier = Modifier.padding(start = 70.dp, end = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
}

@Composable
private fun SettingRow(icon: androidx.compose.ui.graphics.vector.ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(
            Modifier.size(40.dp).background(MaterialTheme.colorScheme.primaryContainer, RoundedCornerShape(12.dp)),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, contentDescription = null, tint = MaterialTheme.colorScheme.outline)
    }
}

class SecurityViewModel(private val lock: AppLock) : ViewModel() {
    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    val pinEnabled: StateFlow<Boolean> = lock.pinEnabled
    val autoLockMinutes: StateFlow<Int> = lock.autoLockMinutes

    fun enablePin(pin: String, confirm: String, onDone: () -> Unit) {
        if (pin != confirm) return reject("Konfirmasi PIN tidak sama")
        perform(onDone) { lock.enablePin(pin.toCharArray()); "PIN diaktifkan" }
    }

    fun changePin(old: String, pin: String, confirm: String, onDone: () -> Unit) {
        if (pin != confirm) return reject("Konfirmasi PIN tidak sama")
        perform(onDone) { lock.changePin(old.toCharArray(), pin.toCharArray()); "PIN diubah" }
    }

    fun disablePin(pin: String, onDone: () -> Unit) {
        perform(onDone) { lock.disablePin(pin.toCharArray()); "PIN dimatikan" }
    }

    fun setAutoLock(minutes: Int) {
        viewModelScope.launch { lock.setAutoLockMinutes(minutes) }
    }

    private fun reject(text: String) {
        viewModelScope.launch { _message.emit(SettingsMessage(text)) }
    }

    /** Menjalankan aksi PIN; pesan galat tampil, dialog tetap terbuka bila gagal. */
    private fun perform(onDone: () -> Unit, block: suspend () -> String) {
        viewModelScope.launch {
            try {
                val text = block()
                _message.emit(SettingsMessage(text))
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }
}

@Composable
fun SecurityScreen(vm: SecurityViewModel, onBack: () -> Unit) {
    val pinEnabled by vm.pinEnabled.collectAsState()
    val autoLock by vm.autoLockMinutes.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var dialog by remember { mutableStateOf<PinDialogKind?>(null) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Keamanan") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
    ) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
                "Data dienkripsi AES-256 di ponselmu. Dengan PIN aktif, aplikasi dikunci sesuai batas di bawah. " +
                    "PIN yang hilang tidak bisa dipulihkan, jadi simpan cadangan.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            if (!pinEnabled) {
                Button(onClick = { dialog = PinDialogKind.ENABLE }, modifier = Modifier.fillMaxWidth()) { Text("Aktifkan PIN") }
            } else {
                OutlinedButtonRow(
                    onChange = { dialog = PinDialogKind.CHANGE },
                    onDisable = { dialog = PinDialogKind.DISABLE },
                )
                Dropdown(
                    label = "Kunci otomatis saat di latar belakang",
                    items = AUTO_LOCK_OPTIONS,
                    selected = AUTO_LOCK_OPTIONS.firstOrNull { it.first == autoLock },
                    itemLabel = { it.second },
                    onSelect = { vm.setAutoLock(it.first) },
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
    }

    when (dialog) {
        PinDialogKind.ENABLE -> PinDialog(
            title = "Aktifkan PIN",
            labels = listOf("PIN baru", "Ulangi PIN"),
            hint = "6–12 digit angka atau minimal 8 karakter kata sandi.",
            onSubmit = { values -> vm.enablePin(values[0], values[1]) { dialog = null } },
            onDismiss = { dialog = null },
        )
        PinDialogKind.CHANGE -> PinDialog(
            title = "Ubah PIN",
            labels = listOf("PIN lama", "PIN baru", "Ulangi PIN baru"),
            hint = null,
            onSubmit = { values -> vm.changePin(values[0], values[1], values[2]) { dialog = null } },
            onDismiss = { dialog = null },
        )
        PinDialogKind.DISABLE -> PinDialog(
            title = "Matikan PIN",
            labels = listOf("PIN saat ini"),
            hint = "Data tetap terenkripsi, tetapi aplikasi tidak lagi memakai PIN.",
            onSubmit = { values -> vm.disablePin(values[0]) { dialog = null } },
            onDismiss = { dialog = null },
        )
        null -> Unit
    }
}

@Composable
private fun OutlinedButtonRow(onChange: () -> Unit, onDisable: () -> Unit) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Button(onClick = onChange, modifier = Modifier.weight(1f)) { Text("Ubah PIN") }
        androidx.compose.material3.OutlinedButton(onClick = onDisable, modifier = Modifier.weight(1f)) { Text("Matikan") }
    }
}

private enum class PinDialogKind { ENABLE, CHANGE, DISABLE }

private val AUTO_LOCK_OPTIONS = listOf(0 to "Segera", 1 to "1 menit", 5 to "5 menit", 15 to "15 menit")

@Composable
private fun PinDialog(
    title: String,
    labels: List<String>,
    hint: String?,
    onSubmit: (List<String>) -> Unit,
    onDismiss: () -> Unit,
) {
    val values = remember { mutableStateListOf(*Array(labels.size) { "" }) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                hint?.let { Text(it, style = MaterialTheme.typography.bodySmall) }
                labels.forEachIndexed { index, label ->
                    OutlinedTextField(
                        value = values[index],
                        onValueChange = { values[index] = it },
                        label = { Text(label) },
                        singleLine = true,
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = androidx.compose.foundation.text.KeyboardOptions(keyboardType = KeyboardType.Password),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = { onSubmit(values.toList()) }) { Text("Simpan") }
        },
        dismissButton = { TextButton(onClick = onDismiss) { Text("Batal") } },
    )
}

/* ---------- Kategori ---------- */

data class PendingCategoryDelete(val category: Category, val used: Int, val targets: List<Category>)

class CategoriesViewModel(private val scope: UnlockedScope) : ViewModel() {
    val categories: StateFlow<List<Category>> = scope.categories.observe(null)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), emptyList())

    private val _pending = MutableStateFlow<PendingCategoryDelete?>(null)
    val pending: StateFlow<PendingCategoryDelete?> = _pending

    private val _message = MutableSharedFlow<SettingsMessage>(extraBufferCapacity = 4)
    val message: SharedFlow<SettingsMessage> = _message.asSharedFlow()

    fun save(id: Long?, name: String, kind: CategoryKind, iconKey: String, colorHex: String?, onDone: () -> Unit) {
        viewModelScope.launch {
            try {
                if (id == null) scope.categories.create(name, kind, iconKey, colorHex)
                else scope.categories.update(id, name, iconKey, colorHex)
                onDone()
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }

    fun setArchived(category: Category, archived: Boolean) {
        viewModelScope.launch { scope.categories.setArchived(category.id, archived) }
    }

    fun requestDelete(category: Category) {
        viewModelScope.launch {
            val used = scope.categories.usageCount(category.id)
            val targets = scope.categories.all()
                .filter { it.kind == category.kind && it.id != category.id && !it.isArchived }
            _pending.value = PendingCategoryDelete(category, used, targets)
        }
    }

    fun confirmDelete(moveTo: Long?) {
        val pending = _pending.value ?: return
        viewModelScope.launch {
            try {
                scope.categories.delete(pending.category.id, moveTo)
                _pending.value = null
            } catch (e: UserMessageException) {
                _message.emit(SettingsMessage(e.message.orEmpty()))
            }
        }
    }

    fun cancelDelete() {
        _pending.value = null
    }
}

@Composable
fun CategoriesScreen(vm: CategoriesViewModel, onBack: () -> Unit) {
    val categories by vm.categories.collectAsState()
    val pending by vm.pending.collectAsState()
    val snackbar = remember { SnackbarHostState() }
    var tab by remember { mutableStateOf(CategoryKind.EXPENSE) }
    var editing by remember { mutableStateOf<Category?>(null) }
    var creating by remember { mutableStateOf(false) }

    LaunchedEffect(Unit) { vm.message.collect { snackbar.showSnackbar(it.text) } }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Kategori") },
                navigationIcon = { IconButton(onClick = onBack) { Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Kembali") } },
            )
        },
        snackbarHost = { SnackbarHost(snackbar) },
        floatingActionButton = {
            FloatingActionButton(onClick = { creating = true }) { Icon(Icons.Filled.Add, contentDescription = "Kategori baru") }
        },
    ) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding)) {
            TabRow(selectedTabIndex = if (tab == CategoryKind.EXPENSE) 0 else 1) {
                Tab(selected = tab == CategoryKind.EXPENSE, onClick = { tab = CategoryKind.EXPENSE }, text = { Text("Pengeluaran") })
                Tab(selected = tab == CategoryKind.INCOME, onClick = { tab = CategoryKind.INCOME }, text = { Text("Pemasukan") })
            }
            LazyColumn(contentPadding = PaddingValues(bottom = 96.dp)) {
                items(categories.filter { it.kind == tab }, key = { it.id }) { category ->
                    ListItem(
                        headlineContent = {
                            Text(category.name, fontWeight = FontWeight.Medium)
                        },
                        supportingContent = {
                            Text(
                                listOfNotNull(
                                    if (category.systemKey != null) "Bawaan" else "Kustom",
                                    if (category.isArchived) "Diarsipkan" else null,
                                ).joinToString(" · "),
                            )
                        },
                        leadingContent = { CategoryAvatar(category.iconKey, category.colorHex) },
                        trailingContent = {
                            Row {
                                IconButton(onClick = { editing = category }) { Icon(Icons.Filled.Edit, contentDescription = "Ubah") }
                                IconButton(onClick = { vm.setArchived(category, !category.isArchived) }) {
                                    Icon(
                                        if (category.isArchived) Icons.Filled.Unarchive else Icons.Filled.Archive,
                                        contentDescription = if (category.isArchived) "Aktifkan" else "Arsipkan",
                                    )
                                }
                                if (category.systemKey == null) {
                                    IconButton(onClick = { vm.requestDelete(category) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Hapus")
                                    }
                                }
                            }
                        },
                    )
                }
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
        AlertDialog(
            onDismissRequest = vm::cancelDelete,
            title = { Text("Hapus kategori \"${request.category.name}\"?") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (request.used == 0) {
                        Text("Kategori ini belum dipakai transaksi.")
                    } else {
                        Text("${request.used} transaksi memakai kategori ini. Pindahkan ke kategori lain:")
                        if (request.targets.isEmpty()) {
                            Text("Tidak ada kategori lain yang aktif. Buat dulu, atau arsipkan saja.")
                        } else {
                            Dropdown(
                                label = "Pindahkan ke",
                                items = request.targets,
                                selected = target,
                                itemLabel = { it.name },
                                onSelect = { target = it },
                                modifier = Modifier.fillMaxWidth(),
                            )
                        }
                    }
                }
            },
            confirmButton = {
                val blocked = request.used > 0 && target == null
                TextButton(
                    onClick = { vm.confirmDelete(target?.id) },
                    enabled = !blocked,
                ) { Text("Hapus", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = vm::cancelDelete) { Text("Batal") } },
        )
    }
}

@Composable
private fun CategoryEditorSheet(
    initial: Category?,
    defaultKind: CategoryKind,
    onSave: (Long?, String, CategoryKind, String, String?) -> Unit,
    onDismiss: () -> Unit,
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var name by remember { mutableStateOf(initial?.name.orEmpty()) }
    var kind by remember { mutableStateOf(initial?.kind ?: defaultKind) }
    var iconKey by remember { mutableStateOf(initial?.iconKey ?: "other") }
    var colorHex by remember { mutableStateOf(initial?.colorHex) }
    val kindLocked = initial != null

    ModalBottomSheet(onDismissRequest = onDismiss, sheetState = sheetState) {
        Column(
            Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Text(if (initial == null) "Kategori baru" else "Ubah kategori", style = MaterialTheme.typography.titleLarge)
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                label = { Text("Nama") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
            )
            Dropdown(
                label = "Jenis",
                items = CategoryKind.entries,
                selected = kind,
                itemLabel = { if (it == CategoryKind.EXPENSE) "Pengeluaran" else "Pemasukan" },
                onSelect = { kind = it },
                enabled = !kindLocked,
                modifier = Modifier.fillMaxWidth(),
            )
            Text("Ikon", style = MaterialTheme.typography.labelLarge)
            LazyVerticalGrid(
                columns = GridCells.Fixed(6),
                modifier = Modifier.height(220.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                items(IconCatalog.keys) { key ->
                    val selected = key == iconKey
                    Column(
                        modifier = Modifier
                            .size(52.dp)
                            .clickable { iconKey = key },
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center,
                    ) {
                        CategoryAvatar(
                            iconKey = key,
                            colorHex = if (selected) colorHex ?: "#00694C" else null,
                            size = 40.dp,
                        )
                    }
                }
            }
            Text("Warna", style = MaterialTheme.typography.labelLarge)
            ColorChoices(selected = colorHex, onSelect = { colorHex = it })
            Button(
                onClick = { onSave(initial?.id, name, kind, iconKey, colorHex) },
                enabled = name.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
            ) { Text("Simpan") }
            Spacer(Modifier.height(24.dp))
        }
    }
}
