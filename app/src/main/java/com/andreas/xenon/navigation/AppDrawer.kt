package com.andreas.xenon.navigation

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Category
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import com.andreas.xenon.BuildConfig
import com.andreas.xenon.R
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.ControlShape
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.isLight

/**
 * Sidebar kiri (Left Navigation Drawer) untuk Pengaturan dan utilitas aplikasi.
 */
@Composable
internal fun AppDrawer(
    onNavigate: (Any) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    ModalDrawerSheet(
        modifier = modifier.width(Sizes.drawerWidth),
        drawerContainerColor = scheme.cardSurface,
    ) {
        Column(
            modifier = Modifier
                .fillMaxHeight()
                .verticalScroll(rememberScrollState())
                .padding(vertical = Spacing.lg),
        ) {
            // Header: Xenon branding
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Spacing.xl, vertical = Spacing.sm),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                Image(
                    painter = painterResource(
                        if (scheme.isLight) R.drawable.xenon_logo_light else R.drawable.xenon_logo_dark,
                    ),
                    contentDescription = null,
                    modifier = Modifier.size(BadgeSize.Large.box),
                )
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.drawer_app_tagline),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
            }

            Spacer(Modifier.height(Spacing.lg))
            HorizontalDivider(thickness = Sizes.borderThin, color = scheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(Spacing.md))

            // Section Label: Pengaturan
            Text(
                text = stringResource(R.string.drawer_title_settings),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.xs),
            )

            DrawerItem(
                title = stringResource(R.string.settings_appearance_title),
                icon = Icons.Rounded.Palette,
                onClick = { onNavigate(AppearanceRoute) },
            )
            DrawerItem(
                title = stringResource(R.string.settings_security_title),
                icon = Icons.Rounded.Shield,
                onClick = { onNavigate(SecurityRoute) },
            )
            DrawerItem(
                title = stringResource(R.string.common_category),
                icon = Icons.Rounded.Category,
                onClick = { onNavigate(CategoriesRoute) },
            )
            DrawerItem(
                title = stringResource(R.string.settings_ai_title),
                icon = Icons.Rounded.AutoAwesome,
                onClick = { onNavigate(AiRoute) },
            )
            DrawerItem(
                title = stringResource(R.string.settings_data_title),
                icon = Icons.Rounded.CloudSync,
                onClick = { onNavigate(DataRoute) },
            )

            Spacer(Modifier.height(Spacing.lg))
            HorizontalDivider(thickness = Sizes.borderThin, color = scheme.outlineVariant.copy(alpha = 0.5f))
            Spacer(Modifier.height(Spacing.md))

            // Section Label: Lainnya
            Text(
                text = stringResource(R.string.drawer_title_other),
                style = MaterialTheme.typography.labelMedium,
                fontWeight = FontWeight.SemiBold,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(horizontal = Spacing.xl, vertical = Spacing.xs),
            )

            DrawerItem(
                title = stringResource(R.string.common_settings),
                icon = Icons.Rounded.Settings,
                onClick = { onNavigate(SettingsRoute) },
            )
            DrawerItem(
                title = stringResource(R.string.settings_about_title),
                icon = Icons.Rounded.Info,
                onClick = { onNavigate(AboutRoute) },
            )

            Spacer(Modifier.weight(1f, fill = false))
            Spacer(Modifier.height(Spacing.xl))

            // Footer version
            Text(
                text = stringResource(R.string.about_version, BuildConfig.VERSION_NAME),
                style = MaterialTheme.typography.labelSmall,
                color = scheme.onSurfaceVariant.copy(alpha = 0.7f),
                modifier = Modifier.padding(horizontal = Spacing.xl),
            )
        }
    }
}

@Composable
private fun DrawerItem(
    title: String,
    icon: ImageVector,
    onClick: () -> Unit,
) {
    NavigationDrawerItem(
        label = { Text(title, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium) },
        icon = { Icon(icon, contentDescription = null) },
        selected = false,
        onClick = onClick,
        shape = ControlShape,
        modifier = Modifier.padding(horizontal = Spacing.md),
        colors = NavigationDrawerItemDefaults.colors(
            unselectedContainerColor = Color.Transparent,
            unselectedTextColor = MaterialTheme.colorScheme.onSurface,
            unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
        ),
    )
}
