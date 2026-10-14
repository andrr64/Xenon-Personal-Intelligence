package com.andreas.smartmoney.feature.onboarding

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.ui.labels.label
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.AppButton
import com.andreas.smartmoney.core.ui.components.AppCard
import com.andreas.smartmoney.core.ui.components.AppTextField
import com.andreas.smartmoney.core.ui.components.ButtonVariant
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.ErrorBanner
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.InfoNote
import com.andreas.smartmoney.core.ui.components.MoneyField
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.WalletAvatar
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.WalletDraft
import com.andreas.smartmoney.domain.model.WalletType
import com.andreas.smartmoney.domain.repository.AppLock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

@Composable
fun IntroScreen(onNext: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(scheme.primaryContainer, scheme.background), endY = 1600f)),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(Spacing.xxl + Spacing.xs),
            verticalArrangement = Arrangement.Bottom,
        ) {
            IconBadge(Icons.Rounded.AccountBalanceWallet, scheme.surfaceContainerLowest, scheme.primary, size = BadgeSize.Hero)
            Text("Hola, amigo", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(top = Spacing.xxl + Spacing.xs))
            Text(
                "Selamat datang di Smart Money. Catat uang masuk dan keluar, dan lihat total kekayaanmu " +
                    "dalam satu tempat. Semua data tersimpan terenkripsi di ponselmu.",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xxxl),
            )
            AppButton("Lanjut", onNext, icon = Icons.AutoMirrored.Rounded.ArrowForward, modifier = Modifier.fillMaxWidth())
        }
    }
}

private data class FeaturePage(val icon: ImageVector, val tone: Tone, val title: String, val body: String)

private val featurePages = listOf(
    FeaturePage(Icons.Rounded.Receipt, Tone.Lavender, "Catat transaksi", "Pemasukan, pengeluaran, dan transfer antar wallet, lengkap dengan kategori dan ikon."),
    FeaturePage(Icons.Rounded.AccountBalanceWallet, Tone.Mint, "Banyak wallet", "Pisahkan uang tunai, rekening, e-wallet, dan tabungan. Saldo dihitung otomatis."),
    FeaturePage(Icons.Rounded.BarChart, Tone.Peach, "Statistik", "Lihat pemasukan dan pengeluaran per kuartal, per bulan, dan per kategori dalam grafik."),
    FeaturePage(Icons.Rounded.Lock, Tone.Rose, "Aman di ponselmu", "Data dienkripsi AES-256. Tambahkan PIN untuk mengunci aplikasi. Tanpa internet pun semua tetap berjalan."),
)

@Composable
fun FeaturesScreen(onNext: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { featurePages.size })
    val scope = rememberCoroutineScope()
    val last = pagerState.currentPage == featurePages.lastIndex
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val item = featurePages[page]
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = Spacing.xxl + Spacing.xs),
                verticalArrangement = Arrangement.Center,
            ) {
                IconBadge(item.icon, item.tone, size = BadgeSize.Hero)
                Text(item.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xxl + Spacing.xs))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.md),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xxl + Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            featurePages.indices.forEach { index ->
                val active = index == pagerState.currentPage
                val width by animateDpAsState(if (active) 24.dp else 8.dp, label = "dot")
                val color by animateColorAsState(
                    if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                    label = "dotColor",
                )
                Box(Modifier.height(8.dp).width(width).background(color, CircleShape))
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = Spacing.xl, vertical = Spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppButton("Lewati", onNext, variant = ButtonVariant.Text)
            AppButton(
                text = if (last) "Mulai" else "Lanjut",
                onClick = {
                    if (last) onNext() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                icon = if (last) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
            )
        }
    }
}

data class SetupUi(
    val name: String = "Tunai",
    val type: WalletType = WalletType.CASH,
    val balanceDigits: String = "",
    val error: String? = null,
    val busy: Boolean = false,
)

class SetupViewModel(private val lock: AppLock) : ViewModel() {
    private val _ui = MutableStateFlow(SetupUi())
    val ui: StateFlow<SetupUi> = _ui.asStateFlow()

    fun onName(value: String) = _ui.update { it.copy(name = value, error = null) }
    fun onType(value: WalletType) = _ui.update { it.copy(type = value) }
    fun onBalance(digits: String) = _ui.update { it.copy(balanceDigits = digits, error = null) }

    fun save() {
        val state = _ui.value
        if (state.busy) return
        val name = state.name.trim()
        if (name.isEmpty()) {
            _ui.update { it.copy(error = "Nama wallet tidak boleh kosong") }
            return
        }
        val balance = Money(MoneyInput.digitsOnly(state.balanceDigits).toLongOrNull() ?: 0L)
        _ui.update { it.copy(busy = true, error = null) }
        viewModelScope.launch {
            try {
                lock.initialize(WalletDraft(name, state.type, balance, colorHex = null))
            } catch (e: UserMessageException) {
                _ui.update { it.copy(busy = false, error = e.message) }
            }
        }
    }
}

@Composable
fun SetupScreen(viewModel: SetupViewModel) {
    val ui by viewModel.ui.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Spacing.gutter, vertical = Spacing.xxl),
        verticalArrangement = Arrangement.spacedBy(Spacing.lg),
    ) {
        Column(Modifier.padding(horizontal = Spacing.xs), verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
            Text("Wallet pertamamu", style = MaterialTheme.typography.headlineMedium)
            Text(
                "Mulai dari satu wallet. Kamu bisa menambah wallet lain nanti.",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        AppCard {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.md + Spacing.xxs)) {
                WalletAvatar(ui.type, null, size = BadgeSize.Large)
                Column {
                    Text(ui.name.ifBlank { "Nama wallet" }, style = MaterialTheme.typography.titleMedium)
                    Text(ui.type.label, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            }
            AppTextField(
                value = ui.name,
                onValueChange = viewModel::onName,
                label = "Nama wallet",
                isError = ui.error != null,
            )
            Dropdown(
                label = "Jenis",
                items = WalletType.entries,
                selected = ui.type,
                itemLabel = { it.label },
                onSelect = viewModel::onType,
                modifier = Modifier.fillMaxWidth(),
            )
            MoneyField(
                label = "Saldo awal",
                digits = ui.balanceDigits,
                onDigitsChange = viewModel::onBalance,
                supportingText = "Boleh Rp 0",
            )
        }
        ui.error?.let { ErrorBanner(it) }
        AppButton("Selesai", viewModel::save, loading = ui.busy, icon = Icons.Rounded.Check, modifier = Modifier.fillMaxWidth())
        InfoNote("Punya cadangan? Pulihkan lewat Setting › Data setelah masuk.")
    }
}
