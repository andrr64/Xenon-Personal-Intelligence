package com.andreas.xenon.feature.about

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.BuildConfig
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.layout.ListCard
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.core.ui.theme.isLight

/** Layar Tentang: identitas aplikasi, pembaruan, lalu keterangan singkat dalam daftar polos. */
@Composable
fun AboutScreen(vm: UpdateViewModel, onBack: () -> Unit) {
    val update by vm.ui.collectAsStateWithLifecycle()
    AboutContent(update = update, onCheck = vm::check, onBack = onBack)
}

@Composable
internal fun AboutContent(
    update: UpdateUi,
    onCheck: () -> Unit,
    onBack: () -> Unit,
) {
    DetailScaffold(title = stringResource(R.string.about_title), onBack = onBack) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(start = Spacing.gutter, end = Spacing.gutter, top = Spacing.sm, bottom = Spacing.xxl),
        ) {
            AppIdentity()
            SectionLabel(stringResource(R.string.update_section_title), Modifier.padding(horizontal = Spacing.sm))
            UpdateSection(ui = update, onCheck = onCheck)
            SectionLabel(stringResource(R.string.about_section_info), Modifier.padding(horizontal = Spacing.sm))
            ListCard {
                ListRow(title = stringResource(R.string.about_section_author), subtitle = stringResource(R.string.about_author_name))
//                ListRow(title = stringResource(R.string.about_row_data), subtitle = stringResource(R.string.about_row_data_value))
//                ListRow(title = stringResource(R.string.about_row_ai), subtitle = stringResource(R.string.about_row_ai_value))
                ListRow(title = stringResource(R.string.about_section_libraries), subtitle = stringResource(R.string.about_libraries))
            }
        }
    }
}

/** Logo, nama, dan versi rata kiri seperti halaman aplikasi di toko aplikasi, lalu satu kalimat penjelas. */
@Composable
private fun AppIdentity() {
    Column(Modifier.padding(horizontal = Spacing.sm), verticalArrangement = Arrangement.spacedBy(Spacing.lg)) {
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(Spacing.lg)) {
            // Logo mengikuti tema aplikasi (bukan hanya tema sistem): tile pastel di terang, tile OLED di gelap.
            Image(
                painter = painterResource(
                    if (MaterialTheme.colorScheme.isLight) R.drawable.xenon_logo_light else R.drawable.xenon_logo_dark,
                ),
                contentDescription = null,
                modifier = Modifier.size(BadgeSize.Large.box + Spacing.lg),
            )
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xxs)) {
                Text(stringResource(R.string.app_name), style = MaterialTheme.typography.headlineSmall)
                Text(
                    stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Text(
            stringResource(R.string.about_tagline),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@XenonScreenPreview
@Composable
private fun AboutContentPreview() {
    XenonTheme {
        AboutContent(update = UpdateUi.Idle, onCheck = {}, onBack = {})
    }
}
