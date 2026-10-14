package com.andreas.smartmoney.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.andreas.smartmoney.BuildConfig
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing

@Composable
fun AboutScreen(onBack: () -> Unit) {
    DetailScaffold(title = "Tentang", onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Spacing.gutter, vertical = Spacing.lg),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                IconBadge(Icons.Rounded.AccountBalanceWallet, Tone.Lavender, size = BadgeSize.Hero)
                Text("Smart Money", style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xl))
                StatusPill("Versi ${BuildConfig.VERSION_NAME}", tone = Tone.Lavender, modifier = Modifier.padding(top = Spacing.sm))
                Text(
                    "Aplikasi manajemen keuangan pribadi yang offline-first. Data disimpan terenkripsi di ponselmu. " +
                        "Fitur AI memakai API key milikmu sendiri.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.lg, start = Spacing.sm, end = Spacing.sm),
                )
            }
            SectionCard(title = "Pembuat", icon = Icons.Rounded.Person, tone = Tone.Mint) {
                KeyValueRow("Nama", "Derza Andreas")
            }
            SectionCard(title = "Pustaka pihak ketiga", icon = Icons.Rounded.Code, tone = Tone.Peach) {
                Text(
                    "SQLCipher (BSD-style), argon2kt (Argon2id), Room, Jetpack Compose, OkHttp.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
