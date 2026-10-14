package com.andreas.smartmoney.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowDropDown
import androidx.compose.material.icons.rounded.Delete
import androidx.compose.material.icons.rounded.Inbox
import androidx.compose.material.icons.rounded.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.AssistChipDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.graphics.toColorInt
import com.andreas.smartmoney.core.icons.IconCatalog
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.formatRupiah
import com.andreas.smartmoney.core.ui.theme.BalanceAmountStyle
import com.andreas.smartmoney.core.ui.theme.LocalMoneyColors
import com.andreas.smartmoney.domain.model.TxType

/** Nominal dengan tanda dan warna sesuai jenis. Angka tabular agar kolom nominal rata. */
@Composable
fun AmountText(
    money: Money,
    modifier: Modifier = Modifier,
    type: TxType? = null,
    style: TextStyle = MaterialTheme.typography.titleMedium,
    color: Color = Color.Unspecified,
    fontWeight: FontWeight? = FontWeight.SemiBold,
) {
    val colors = LocalMoneyColors.current
    val (prefix, typeColor) = when (type) {
        TxType.INCOME -> "+ " to colors.income
        TxType.EXPENSE -> "− " to colors.expense
        TxType.TRANSFER -> "" to MaterialTheme.colorScheme.onSurface
        null -> "" to MaterialTheme.colorScheme.onSurface
    }
    // Dengan jenis, tanda +/− ditampilkan sebagai awalan; tanpa jenis (saldo), tanda minus asli dipertahankan.
    val text = if (type != null) prefix + money.formatRupiah().removePrefix("-") else money.formatRupiah().replaceFirst("-", "−")
    Text(
        text = text,
        modifier = modifier.semantics {
            contentDescription = (type?.label ?: "Nominal") + " " + money.formatRupiah()
        },
        style = style,
        color = if (color == Color.Unspecified) typeColor else color,
        fontWeight = fontWeight,
        maxLines = 1,
    )
}

fun String.toComposeColor(): Color? = runCatching { Color(this.toColorInt()) }.getOrNull()

/**
 * Avatar kategori: lingkaran dengan warna kategori sebagai tint pastel.
 * Tanpa warna kustom, memakai warna sekunder tema.
 */
@Composable
fun CategoryAvatar(iconKey: String?, colorHex: String?, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    val tint = colorHex?.toComposeColor()
    val dark = isSystemInDarkTheme()
    // Di mode gelap warna gelap dicerahkan agar ikon tetap terbaca di atas tint.
    val foreground = when {
        tint == null -> MaterialTheme.colorScheme.onSecondaryContainer
        dark -> lerp(tint, Color.White, 0.4f)
        else -> tint
    }
    val background = if (tint == null) MaterialTheme.colorScheme.secondaryContainer else tint.copy(alpha = if (dark) 0.24f else 0.16f)
    Box(
        modifier = modifier
            .size(size)
            .background(background, CircleShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(
            imageVector = IconCatalog.iconFor(iconKey),
            contentDescription = null,
            tint = foreground,
            modifier = Modifier.size(size * 0.52f),
        )
    }
}

@Composable
fun EmptyState(
    title: String,
    message: String,
    modifier: Modifier = Modifier,
    icon: ImageVector = Icons.Rounded.Inbox,
    action: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Box(
            Modifier.size(72.dp).background(MaterialTheme.colorScheme.primaryContainer, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            Icon(icon, contentDescription = null, modifier = Modifier.size(32.dp), tint = MaterialTheme.colorScheme.onPrimaryContainer)
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center, modifier = Modifier.padding(top = 16.dp))
        Text(
            message,
            style = MaterialTheme.typography.bodyMedium,
            textAlign = TextAlign.Center,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(top = 4.dp),
        )
        if (action != null) Box(Modifier.padding(top = 16.dp)) { action() }
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        CircularProgressIndicator()
    }
}

/**
 * Dialog seragam: sudut besar, latar putih lembut, ikon pastel opsional, tombol utama berbentuk pil.
 * Tombol utama hanya tampil bila [confirmLabel] diisi; tombol kedua teks biasa ([secondaryLabel], null = tanpa).
 * [onSecondary] default menutup dialog, tapi boleh dipakai untuk pilihan lain (mis. "Tanpa enkripsi").
 */
@Composable
fun SoftDialog(
    title: String,
    onDismissRequest: () -> Unit,
    modifier: Modifier = Modifier,
    icon: ImageVector? = null,
    tone: Tone = Tone.Lavender,
    confirmLabel: String? = null,
    onConfirm: () -> Unit = {},
    confirmEnabled: Boolean = true,
    destructive: Boolean = false,
    secondaryLabel: String? = "Batal",
    onSecondary: () -> Unit = onDismissRequest,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    AlertDialog(
        onDismissRequest = onDismissRequest,
        modifier = modifier,
        shape = MaterialTheme.shapes.extraLarge,
        containerColor = scheme.surfaceContainerLowest,
        tonalElevation = 0.dp,
        icon = icon?.let { { ToneIcon(it, tone, size = 56.dp) } },
        title = { Text(title, style = MaterialTheme.typography.headlineSmall) },
        text = { Column(verticalArrangement = Arrangement.spacedBy(12.dp), content = content) },
        confirmButton = {
            if (confirmLabel != null) {
                Button(
                    onClick = onConfirm,
                    enabled = confirmEnabled,
                    colors = if (destructive) {
                        ButtonDefaults.buttonColors(containerColor = scheme.error, contentColor = scheme.onError)
                    } else {
                        ButtonDefaults.buttonColors()
                    },
                ) { Text(confirmLabel) }
            }
        },
        dismissButton = secondaryLabel?.let { label -> { TextButton(onClick = onSecondary) { Text(label) } } },
    )
}

/** Dialog konfirmasi. Yang merusak (hapus, atur ulang) diberi ikon peringatan dan tombol merah. */
@Composable
fun ConfirmDialog(
    title: String,
    text: String,
    confirmLabel: String,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    destructive: Boolean = false,
) {
    SoftDialog(
        title = title,
        onDismissRequest = onDismiss,
        icon = if (destructive) Icons.Rounded.Warning else null,
        tone = Tone.Rose,
        confirmLabel = confirmLabel,
        onConfirm = onConfirm,
        destructive = destructive,
    ) {
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Judul bagian, kecil dan redup. Pemanggil menambah padding horizontal (20dp di layar penuh) bila perlu. */
@Composable
fun SectionLabel(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(top = 24.dp, bottom = 8.dp),
    )
}

/** Judul layar untuk tab utama: besar, rata kiri, tanpa app bar. */
@Composable
fun ScreenHeader(
    title: String,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {},
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(start = 20.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            title,
            style = MaterialTheme.typography.headlineMedium,
            modifier = Modifier.weight(1f),
            maxLines = 1,
        )
        actions()
    }
}

@Composable
fun KeyValueRow(label: String, value: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().padding(vertical = 6.dp)) {
        Text(label, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
    }
}

/**
 * Baris yang bisa digeser ke kiri untuk menghapus. Pemanggil menampilkan "Urungkan" setelahnya.
 * Aksi hapus juga tersedia sebagai aksi aksesibilitas.
 */
@Composable
fun SwipeToDeleteRow(
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    val state = rememberSwipeToDismissBoxState(
        confirmValueChange = { value ->
            if (value == SwipeToDismissBoxValue.EndToStart) {
                onDelete()
                true
            } else {
                false
            }
        },
    )
    SwipeToDismissBox(
        state = state,
        modifier = modifier.semantics {
            customActions = listOf(CustomAccessibilityAction("Hapus transaksi") { onDelete(); true })
        },
        enableDismissFromStartToEnd = false,
        backgroundContent = {
            Box(
                Modifier.fillMaxSize().background(MaterialTheme.colorScheme.errorContainer).padding(end = 24.dp),
                contentAlignment = Alignment.CenterEnd,
            ) {
                Icon(Icons.Rounded.Delete, contentDescription = null, tint = MaterialTheme.colorScheme.onErrorContainer)
            }
        },
        content = { Box(Modifier.background(MaterialTheme.colorScheme.background)) { content() } },
    )
}

/** Kartu datar tanpa bayangan: latar putih lembut, sudut besar. Dasar bagi [Panel] dan kartu di layar pengaturan. */
@Composable
fun FlatCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Card(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest),
        content = content,
    )
}

/** [FlatCard] berisi untuk mengelompokkan grafik dan ringkasan, dengan judul kecil opsional. */
@Composable
fun Panel(
    modifier: Modifier = Modifier,
    title: String? = null,
    content: @Composable ColumnScope.() -> Unit,
) {
    FlatCard(modifier.padding(horizontal = 16.dp).fillMaxWidth()) {
        Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            if (title != null) {
                Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            content()
        }
    }
}

/** Kartu pastel besar (lavender) untuk satu hal yang paling penting di layar: saldo, atau identitas aplikasi. */
@Composable
fun HeroCard(modifier: Modifier = Modifier, content: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(MaterialTheme.colorScheme.primaryContainer, MaterialTheme.shapes.extraLarge)
            .padding(24.dp),
        content = content,
    )
}

/** Kartu saldo: judul kecil dan satu angka besar. [footer] opsional untuk keterangan tambahan. */
@Composable
fun BalanceHero(
    title: String,
    amount: Money,
    modifier: Modifier = Modifier,
    footer: (@Composable ColumnScope.() -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    HeroCard(modifier) {
        Text(title, style = MaterialTheme.typography.labelLarge, color = scheme.onPrimaryContainer.copy(alpha = 0.75f))
        // Angka sangat panjang (ratusan miliar ke atas) mengecil agar tidak terpotong.
        val long = amount.formatRupiah().length > 16
        AmountText(
            money = amount,
            style = if (long) BalanceAmountStyle.copy(fontSize = 28.sp, lineHeight = 36.sp) else BalanceAmountStyle,
            color = scheme.onPrimaryContainer,
            fontWeight = null,
            modifier = Modifier.padding(top = 6.dp),
        )
        footer?.invoke(this)
    }
}

/** Kartu saldo dengan dua ubin arus kas di bawahnya. Dipakai di Wallets dan detail wallet. */
@Composable
fun BalanceSummary(
    title: String,
    amount: Money,
    incomeLabel: String,
    income: Money,
    expenseLabel: String,
    expense: Money,
    modifier: Modifier = Modifier,
) {
    BalanceHero(title, amount, modifier) {
        FlowTiles(incomeLabel, income, expenseLabel, expense, Modifier.padding(top = 20.dp))
    }
}

/** Dua ubin pastel berdampingan: pemasukan (mint) dan pengeluaran (mawar). */
@Composable
fun FlowTiles(
    incomeLabel: String,
    income: Money,
    expenseLabel: String,
    expense: Money,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FlowTile(incomeLabel, "+ " + income.formatRupiah(), scheme.secondaryContainer, scheme.onSecondaryContainer, Modifier.weight(1f))
        FlowTile(expenseLabel, "− " + expense.formatRupiah(), scheme.errorContainer, scheme.onErrorContainer, Modifier.weight(1f))
    }
}

@Composable
private fun FlowTile(label: String, value: String, container: Color, content: Color, modifier: Modifier = Modifier) {
    Column(
        modifier
            .background(container, MaterialTheme.shapes.medium)
            .padding(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Text(label, style = MaterialTheme.typography.labelMedium, color = content.copy(alpha = 0.8f))
        Text(value, style = MaterialTheme.typography.titleMedium, color = content, maxLines = 1, modifier = Modifier.padding(top = 2.dp))
    }
}

/** Pasangan warna pastel (latar, isi) untuk ubin ikon; dipakai berselang-seling agar layar tidak monoton. */
enum class Tone { Lavender, Mint, Peach, Rose }

@Composable
fun Tone.container(): Color = with(MaterialTheme.colorScheme) {
    when (this@container) {
        Tone.Lavender -> primaryContainer
        Tone.Mint -> secondaryContainer
        Tone.Peach -> tertiaryContainer
        Tone.Rose -> errorContainer
    }
}

@Composable
fun Tone.onContainer(): Color = with(MaterialTheme.colorScheme) {
    when (this@onContainer) {
        Tone.Lavender -> onPrimaryContainer
        Tone.Mint -> onSecondaryContainer
        Tone.Peach -> onTertiaryContainer
        Tone.Rose -> onErrorContainer
    }
}

/** Ikon di dalam lingkaran pastel, untuk kepala kartu dan baris pengaturan. */
@Composable
fun ToneIcon(icon: ImageVector, tone: Tone, modifier: Modifier = Modifier, size: Dp = 44.dp) {
    Box(modifier.size(size).background(tone.container(), CircleShape), contentAlignment = Alignment.Center) {
        Icon(icon, contentDescription = null, tint = tone.onContainer(), modifier = Modifier.size(size * 0.5f))
    }
}

/** Aksi utama di seluruh aplikasi: satu-satunya tombol berwarna penuh (lavender tua). */
@Composable
fun CatatButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    ExtendedFloatingActionButton(
        onClick = onClick,
        modifier = modifier,
        shape = CircleShape,
        containerColor = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary,
        elevation = FloatingActionButtonDefaults.elevation(0.dp, 0.dp, 0.dp, 0.dp),
        icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
        text = { Text("Catat", style = MaterialTheme.typography.titleMedium) },
    )
}

/** Pemilih tahun berbentuk chip kecil dengan menu. */
@Composable
fun YearPicker(years: List<Int>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        AssistChip(
            onClick = { expanded = true },
            label = { Text(selected.toString()) },
            trailingIcon = { Icon(Icons.Rounded.ArrowDropDown, contentDescription = null) },
            shape = CircleShape,
            colors = AssistChipDefaults.assistChipColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                labelColor = MaterialTheme.colorScheme.onPrimaryContainer,
                trailingIconContentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            ),
            border = null,
        )
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            years.ifEmpty { listOf(selected) }.forEach { year ->
                DropdownMenuItem(
                    text = { Text(year.toString()) },
                    onClick = {
                        onSelect(year)
                        expanded = false
                    },
                )
            }
        }
    }
}

val ScreenPadding = PaddingValues(horizontal = 16.dp, vertical = 8.dp)
