package com.andreas.smartmoney.feature.about

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Code
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.andreas.smartmoney.BuildConfig
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.KeyValueRow
import com.andreas.smartmoney.core.ui.components.SectionCard
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.BadgeSize
import com.andreas.smartmoney.core.ui.theme.Spacing

@Composable
fun AboutScreen(vm: UpdateViewModel, onBack: () -> Unit) {
    val update by vm.ui.collectAsStateWithLifecycle()
    DetailScaffold(title = stringResource(R.string.about_title), onBack = onBack) { padding ->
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
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineMedium, modifier = Modifier.padding(top = Spacing.xl))
                StatusPill(stringResource(R.string.about_version, BuildConfig.VERSION_NAME), tone = Tone.Lavender, modifier = Modifier.padding(top = Spacing.sm))
                Text(
                    stringResource(R.string.about_description),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(top = Spacing.lg, start = Spacing.sm, end = Spacing.sm),
                )
            }
            UpdateSection(
                ui = update,
                installedVersion = BuildConfig.VERSION_NAME,
                onCheck = vm::check,
            )
            SectionCard(title = stringResource(R.string.about_section_author), icon = Icons.Rounded.Person, tone = Tone.Mint) {
                KeyValueRow(stringResource(R.string.common_name), stringResource(R.string.about_author_name))
            }
            SectionCard(title = stringResource(R.string.about_section_libraries), icon = Icons.Rounded.Code, tone = Tone.Peach) {
                Text(
                    stringResource(R.string.about_libraries),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
    }
}
