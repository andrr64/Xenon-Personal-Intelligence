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
import androidx.compose.material.icons.filled.AccountBalanceWallet
import androidx.compose.material.icons.filled.BarChart
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Receipt
import androidx.compose.material3.Button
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
    Column(
        modifier = Modifier.fillMaxSize().padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center,
    ) {
        Text("Hola, amigo", style = MaterialTheme.typography.displaySmall, fontWeight = FontWeight.Bold)
        Text(
            "Selamat datang di Smart Money. Catat uang masuk dan keluar, dan lihat total kekayaanmu " +
                "dalam satu tempat. Semua data tersimpan terenkripsi di ponselmu.",
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 16.dp),
        )
        Button(onClick = onNext, modifier = Modifier.fillMaxWidth().padding(top = 40.dp)) {
            Text("Lanjut")
        }
    }
}

private data class FeaturePage(val icon: ImageVector, val title: String, val body: String)

private val featurePages = listOf(
    FeaturePage(Icons.Filled.Receipt, "Catat transaksi", "Pemasukan, pengeluaran, dan transfer antar wallet, lengkap dengan kategori dan ikon."),
    FeaturePage(Icons.Filled.AccountBalanceWallet, "Banyak wallet", "Pisahkan uang tunai, rekening, e-wallet, dan tabungan. Saldo dihitung otomatis."),
    FeaturePage(Icons.Filled.BarChart, "Statistik", "Lihat pemasukan dan pengeluaran per kuartal, per bulan, dan per kategori dalam grafik."),
    FeaturePage(Icons.Filled.Lock, "Aman di ponselmu", "Data dienkripsi AES-256. Tambahkan PIN untuk mengunci aplikasi. Tanpa internet pun semua tetap berjalan."),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FeaturesScreen(onNext: () -> Unit) {
    val pagerState = rememberPagerState(pageCount = { featurePages.size })
    Column(Modifier.fillMaxSize().padding(vertical = 48.dp)) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val item = featurePages[page]
            Column(
                modifier = Modifier.fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(item.icon, contentDescription = null, modifier = Modifier.size(96.dp), tint = MaterialTheme.colorScheme.primary)
                Text(item.title, style = MaterialTheme.typography.headlineSmall, modifier = Modifier.padding(top = 24.dp), textAlign = TextAlign.Center)
                Text(
                    item.body,
                    style = MaterialTheme.typography.bodyLarge,
                    textAlign = TextAlign.Center,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 12.dp),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            featurePages.indices.forEach { index ->
                val active = index == pagerState.currentPage
                Box(
                    Modifier
                        .size(if (active) 10.dp else 8.dp)
                        .background(
                            if (active) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outline.copy(alpha = 0.4f),
                            CircleShape,
                        ),
                )
            }
        }
        Row(
            modifier = Modifier.fillMaxWidth().padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            TextButton(onClick = onNext) { Text("Lewati") }
            Button(onClick = onNext) { Text(if (pagerState.currentPage == featurePages.lastIndex) "Mulai" else "Lanjut") }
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

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SetupScreen(viewModel: SetupViewModel) {
    val ui by viewModel.ui.collectAsState()
    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .verticalScroll(rememberScrollState())
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Wallet pertamamu", style = MaterialTheme.typography.headlineSmall)
        Text(
            "Mulai dari satu wallet. Kamu bisa menambah wallet lain nanti.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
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
        Spacer(Modifier.height(8.dp))
        Button(onClick = viewModel::save, enabled = !ui.busy, modifier = Modifier.fillMaxWidth()) {
            Text("Selesai")
        }
        OutlinedButton(onClick = {}, enabled = false, modifier = Modifier.fillMaxWidth()) {
            Text("Pulihkan dari cadangan (tersedia di Setting › Data)")
        }
    }
}
