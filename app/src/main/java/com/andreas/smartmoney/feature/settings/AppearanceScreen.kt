package com.andreas.smartmoney.feature.settings

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrightnessAuto
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material3.RadioButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.andreas.smartmoney.R
import com.andreas.smartmoney.core.ui.components.DetailScaffold
import com.andreas.smartmoney.core.ui.components.IconBadge
import com.andreas.smartmoney.core.ui.components.ListCard
import com.andreas.smartmoney.core.ui.components.ListDivider
import com.andreas.smartmoney.core.ui.components.ListRow
import com.andreas.smartmoney.core.ui.components.SectionLabel
import com.andreas.smartmoney.core.ui.components.Tone
import com.andreas.smartmoney.core.ui.theme.Spacing
import com.andreas.smartmoney.domain.model.ThemeMode

/** Pilihan tema. Perubahan langsung berlaku dan tersimpan. */
@Composable
fun AppearanceScreen(
    selected: ThemeMode,
    onSelect: (ThemeMode) -> Unit,
    onBack: () -> Unit,
) {
    DetailScaffold(title = stringResource(R.string.appearance_title), onBack = onBack) { padding ->
        Column(Modifier.fillMaxSize().padding(padding)) {
            SectionLabel(stringResource(R.string.appearance_section_theme), Modifier.padding(horizontal = Spacing.textGutter).padding(top = 0.dp))
            ListCard(Modifier.padding(horizontal = Spacing.gutter).selectableGroup()) {
                ThemeMode.entries.forEachIndexed { index, mode ->
                    if (index > 0) ListDivider()
                    val (icon, tone) = mode.visual()
                    ListRow(
                        title = stringResource(mode.labelRes),
                        subtitle = stringResource(mode.hintRes),
                        onClick = { onSelect(mode) },
                        role = Role.RadioButton,
                        leading = { IconBadge(icon, tone) },
                        trailing = { RadioButton(selected = mode == selected, onClick = null) },
                    )
                }
            }
        }
    }
}

@get:StringRes
private val ThemeMode.labelRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.appearance_theme_system
        ThemeMode.LIGHT -> R.string.appearance_theme_light
        ThemeMode.DARK -> R.string.appearance_theme_dark
    }

@get:StringRes
private val ThemeMode.hintRes: Int
    get() = when (this) {
        ThemeMode.SYSTEM -> R.string.appearance_theme_system_hint
        ThemeMode.LIGHT -> R.string.appearance_theme_light_hint
        ThemeMode.DARK -> R.string.appearance_theme_dark_hint
    }

private fun ThemeMode.visual(): Pair<ImageVector, Tone> = when (this) {
    ThemeMode.SYSTEM -> Icons.Rounded.BrightnessAuto to Tone.Lavender
    ThemeMode.LIGHT -> Icons.Rounded.LightMode to Tone.Peach
    ThemeMode.DARK -> Icons.Rounded.DarkMode to Tone.Mint
}
