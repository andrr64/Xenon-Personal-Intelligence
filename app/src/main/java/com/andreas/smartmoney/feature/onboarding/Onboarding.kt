package com.andreas.smartmoney.feature.onboarding

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.Button
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.components.container
import com.andreas.smartmoney.core.ui.components.onContainer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.andreas.smartmoney.core.money.MoneyInput
import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.ui.components.Dropdown
import com.andreas.smartmoney.core.ui.components.MoneyField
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
                .padding(28.dp),
            verticalArrangement = Arrangement.Bottom,
        ) {
            Box(
                Modifier.size(88.dp).background(scheme.surfaceContainerLowest, CircleShape),
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Rounded.AccountBalanceWallet, contentDescription = null, tint = scheme.primary, modifier = Modifier.size(40.dp))
            }
            Text("Hola, amigo", style = MaterialTheme.typography.displayMedium, modifier = Modifier.padding(top = 28.dp))
            Text(
                "Selamat datang di Smart Money. Catat uang masuk dan keluar, dan lihat total kekayaanmu " +
                    "dalam satu tempat. Semua data tersimpan terenkripsi di ponselmu.",
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 12.dp, bottom = 32.dp),
            )
            Button(onClick = onNext, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(56.dp)) {
                Text("Lanjut")
            }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturesScreen(onNext: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { featurePages.size })
    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val item = featurePages[page]
            Column(
                modifier = Modifier.fillMaxSize().padding(horizontal = 28.dp),
                verticalArrangement = Arrangement.Center,
            ) {
                Box(
                    Modifier.size(144.dp).background(item.tone.container(), MaterialTheme.shapes.extraLarge),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(item.icon, contentDescription = null, modifier = Modifier.size(56.dp), tint = item.tone.onContainer())
                }
                Text(item.title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = 28.dp))
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            featurePages.indices.forEach { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .height(8.dp)
                        .width(if (active) 24.dp else 8.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
                            RoundedCornerShape(4.dp),
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            TextButton(onClick = onNext) { Text("Lewati") }
            Button(onClick = onNext, shape = CircleShape) { Text(if (pagerState.currentPage == featurePages.lastIndex) "Mulai" else "Lanjut") }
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
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 24.dp, vertical = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Wallet pertamamu", style = MaterialTheme.typography.headlineMedium)
        Text(
            "Mulai dari satu wallet. Kamu bisa menambah wallet lain nanti.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(4.dp))
        OutlinedTextField(
            value = ui.name,
            onValueChange = viewModel::onName,
            label = { Text("Nama wallet") },
            singleLine = true,
            isError = ui.error != null,
            modifier = Modifier.fillMaxWidth(),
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
        ui.error?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
        Button(onClick = viewModel::save, enabled = !ui.busy, shape = CircleShape, modifier = Modifier.fillMaxWidth().height(52.dp)) {
            Text("Selesai")
        }
        Text(
            "Punya cadangan? Pulihkan lewat Setting › Data setelah masuk.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}
