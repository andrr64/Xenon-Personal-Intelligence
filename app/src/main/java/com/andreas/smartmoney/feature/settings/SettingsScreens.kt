@file:OptIn(ExperimentalMaterial3Api::class)

package com.andreas.smartmoney.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.NavRow
import com.andreas.smartmoney.core.ui.components.ScreenHeader
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.StatusPill
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.core.ui.text.UiText
import com.andreas.smartmoney.domain.model.Category

/** Pesan singkat untuk snackbar di layar pengaturan. Teksnya berupa UiText, bukan String. */
data class SettingsMessage(val text: UiText)

/** Versi non-Composable dari asString(), dipakai untuk snackbar yang dikirim dari coroutine. */
@Composable
fun SettingsScreen(
    onSecurity: () -> Unit,
    onAppearance: () -> Unit,
    onCategories: () -> Unit,
    onAi: () -> Unit,
    onData: () -> Unit,
    onAbout: () -> Unit,
) {
    Scaffold(containerColor = MaterialTheme.colorScheme.background) { padding ->
        Column(Modifier.fillMaxWidth().padding(padding).verticalScroll(rememberScrollState()).padding(bottom = Spacing.xxl)) {
            ScreenHeader(stringResource(R.string.common_settings), subtitle = stringResource(R.string.settings_subtitle))
            SectionLabel(stringResource(R.string.settings_section_general), Modifier.padding(horizontal = Spacing.textGutter).padding(top = 0.dp))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.Shield, Tone.Lavender, R.string.settings_security_title, R.string.settings_security_subtitle, onSecurity)
                SettingRow(Icons.Rounded.Palette, Tone.Peach, R.string.settings_appearance_title, R.string.settings_appearance_subtitle, onAppearance)
                SettingRow(Icons.Rounded.Category, Tone.Mint, R.string.common_category, R.string.settings_categories_subtitle, onCategories)
                ListRow(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_value),
                    enabled = false,
                    leading = { IconBadge(Icons.Rounded.Language, Tone.Butter) },
                    trailing = { StatusPill(stringResource(R.string.settings_appearance_soon)) },
                )
            }
            SectionLabel(stringResource(R.string.settings_section_advanced), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.AutoAwesome, Tone.Rose, R.string.settings_ai_title, R.string.settings_ai_subtitle, onAi)
                SettingRow(Icons.Rounded.CloudSync, Tone.Sky, R.string.settings_data_title, R.string.settings_data_subtitle, onData)
            }
            SectionLabel(stringResource(R.string.common_other), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(Icons.Rounded.Info, Tone.Lavender, R.string.settings_about_title, R.string.settings_about_subtitle, onAbout)
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    tone: Tone,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    onClick: () -> Unit,
) {
    NavRow(
        title = stringResource(titleRes),
        subtitle = stringResource(subtitleRes),
        icon = icon,
        tone = tone,
        onClick = onClick,
    )
}

/* ---------- Kategori ---------- */
