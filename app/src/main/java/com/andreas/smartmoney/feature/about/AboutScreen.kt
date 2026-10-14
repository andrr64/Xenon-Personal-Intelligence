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
import com.andreas.smartmoney.core.ui.components.HeroCard
import com.andreas.smartmoney.core.ui.components.ScreenHeader

@Composable
fun AboutScreen() {
    val onHero = MaterialTheme.colorScheme.onPrimaryContainer
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = 24.dp),
        ) {
            ScreenHeader("About")
            HeroCard(Modifier.padding(horizontal = 16.dp)) {
                Text("Smart Money", style = MaterialTheme.typography.headlineMedium, color = onHero)
                Text(
                    "Versi 1.0.0",
                    style = MaterialTheme.typography.bodyLarge,
                    color = onHero.copy(alpha = 0.8f),
                    modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
                )
                Text("Pembuat", style = MaterialTheme.typography.labelMedium, color = onHero.copy(alpha = 0.75f))
                Text("Derza Andreas", style = MaterialTheme.typography.titleMedium, color = onHero)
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
