package com.andreas.xenon.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.layout.DetailScaffold
import com.andreas.xenon.core.ui.components.layout.ListCard
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.NavRow
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.components.layout.StatusPill
import com.andreas.xenon.core.ui.icons.XenonNavIcons
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme

@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onSecurity: () -> Unit,
    onAppearance: () -> Unit,
    onCategories: () -> Unit,
    onAi: () -> Unit,
    onData: () -> Unit,
    onAbout: () -> Unit,
) {
    SettingsContent(
        onBack = onBack,
        onSecurity = onSecurity,
        onAppearance = onAppearance,
        onCategories = onCategories,
        onAi = onAi,
        onData = onData,
        onAbout = onAbout,
    )
}

@Composable
internal fun SettingsContent(
    onBack: () -> Unit,
    onSecurity: () -> Unit,
    onAppearance: () -> Unit,
    onCategories: () -> Unit,
    onAi: () -> Unit,
    onData: () -> Unit,
    onAbout: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    DetailScaffold(title = stringResource(R.string.common_settings), onBack = onBack) { padding ->
        Column(
            Modifier
                .fillMaxWidth()
                .padding(padding)
                .verticalScroll(rememberScrollState())
                .padding(bottom = Spacing.xxl),
        ) {
            SectionLabel(stringResource(R.string.settings_section_general), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(XenonNavIcons.Security, R.string.settings_security_title, R.string.settings_security_subtitle, onSecurity)
                SettingRow(XenonNavIcons.Appearance, R.string.settings_appearance_title, R.string.settings_appearance_subtitle, onAppearance)
                SettingRow(XenonNavIcons.Categories, R.string.common_category, R.string.settings_categories_subtitle, onCategories)
                ListRow(
                    title = stringResource(R.string.settings_language_title),
                    subtitle = stringResource(R.string.settings_language_value),
                    enabled = false,
                    leading = {
                        IconBadge(
                            icon = XenonNavIcons.Language,
                            container = scheme.surfaceContainerHigh,
                            content = scheme.onSurfaceVariant,
                        )
                    },
                    trailing = { StatusPill(stringResource(R.string.settings_appearance_soon)) },
                )
            }
            SectionLabel(stringResource(R.string.settings_section_advanced), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(XenonNavIcons.Assistant, R.string.settings_ai_title, R.string.settings_ai_subtitle, onAi)
                SettingRow(XenonNavIcons.DataBackup, R.string.settings_data_title, R.string.settings_data_subtitle, onData)
            }
            SectionLabel(stringResource(R.string.common_other), Modifier.padding(horizontal = Spacing.textGutter))
            ListCard(Modifier.padding(horizontal = Spacing.gutter)) {
                SettingRow(XenonNavIcons.About, R.string.settings_about_title, R.string.settings_about_subtitle, onAbout)
            }
        }
    }
}

@Composable
private fun SettingRow(
    icon: ImageVector,
    @StringRes titleRes: Int,
    @StringRes subtitleRes: Int,
    onClick: () -> Unit,
) {
    NavRow(
        title = stringResource(titleRes),
        subtitle = stringResource(subtitleRes),
        icon = icon,
        tone = Tone.Neutral,
        iconTint = MaterialTheme.colorScheme.onSurface,
        onClick = onClick,
    )
}

@XenonScreenPreview
@Composable
private fun SettingsContentPreview() {
    XenonTheme {
        SettingsContent(
            onBack = {},
            onSecurity = {},
            onAppearance = {},
            onCategories = {},
            onAi = {},
            onData = {},
            onAbout = {},
        )
    }
}
