package com.andreas.smartmoney.feature.about

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.core.ui.components.BanknoteCard
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.theme.LocalBanknote

@Composable
fun AboutScreen() {
    val note = LocalBanknote.current
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            ScreenHeader("About")
            BanknoteCard(Modifier.padding(horizontal = 16.dp)) {
                Text("Smart Money", style = MaterialTheme.typography.headlineMedium, color = note.onSurface)
                Text(
                    "Versi 1.0.0",
                    style = MaterialTheme.typography.bodyLarge,
                    color = note.onSurface.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
                )
                Text("Pembuat", style = MaterialTheme.typography.labelMedium, color = note.onSurface.copy(alpha = 0.75f))
                Text("Derza Andreas", style = MaterialTheme.typography.titleMedium, color = note.onSurface)
            }
            Column(Modifier.padding(horizontal = 20.dp, vertical = 24.dp)) {
                Text(
                    "Aplikasi manajemen keuangan pribadi yang offline-first. Data disimpan terenkripsi di ponselmu. " +
                        "Fitur AI memakai API key milikmu sendiri.",
                    style = MaterialTheme.typography.bodyLarge,
                )
                Text(
                    "Pustaka pihak ketiga",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 24.dp),
                )
                Text(
                    "SQLCipher (BSD-style), argon2kt (Argon2id), Room, Jetpack Compose, OkHttp.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp),
                )
            }
        }
    }
}
