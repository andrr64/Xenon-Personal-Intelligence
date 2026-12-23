package com.andreas.xenon.feature.onboarding

import androidx.annotation.StringRes
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.andreas.xenon.R
import com.andreas.xenon.core.money.MoneyInput
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.ui.components.feedback.ErrorBanner
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.Tone
import com.andreas.xenon.core.ui.components.feedback.WalletAvatar
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.input.MoneyField
import com.andreas.xenon.core.ui.labels.labelRes
import com.andreas.xenon.core.ui.preview.XenonScreenPreview
import com.andreas.xenon.core.ui.text.UiText
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.BadgeSize
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.XenonTheme
import com.andreas.xenon.domain.model.WalletType
import kotlinx.coroutines.launch

@Composable
fun IntroScreen(onNext: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    Box(
        Modifier
            .fillMaxSize()
            .background(scheme.background),
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(Spacing.xxl + Spacing.xs),
            verticalArrangement = Arrangement.Bottom,
        ) {
            IconBadge(
                icon = Icons.Rounded.AccountBalanceWallet,
                container = scheme.primaryContainer,
                content = scheme.onPrimaryContainer,
                size = BadgeSize.Hero,
            )
            Text(
                text = stringResource(R.string.onboarding_intro_title),
                style = MaterialTheme.typography.displayMedium,
                color = scheme.onBackground,
                modifier = Modifier.padding(top = Spacing.xxl + Spacing.xs),
            )
            Text(
                text = stringResource(R.string.onboarding_intro_body),
                style = MaterialTheme.typography.bodyLarge,
                color = scheme.onSurfaceVariant,
                modifier = Modifier.padding(top = Spacing.md, bottom = Spacing.xxxl),
            )
            AppButton(
                text = stringResource(R.string.common_next),
                onClick = onNext,
                icon = Icons.AutoMirrored.Rounded.ArrowForward,
                modifier = Modifier.fillMaxWidth(),
            )
        }
    }
}

private data class FeaturePage(
    val icon: ImageVector,
    val tone: Tone,
    @param:StringRes val titleRes: Int,
    @param:StringRes val bodyRes: Int,
)

private val featurePages = listOf(
    FeaturePage(Icons.Rounded.Receipt, Tone.Lavender, R.string.onboarding_feature_tx_title, R.string.onboarding_feature_tx_body),
    FeaturePage(Icons.Rounded.AccountBalanceWallet, Tone.Mint, R.string.onboarding_feature_wallet_title, R.string.onboarding_feature_wallet_body),
    FeaturePage(Icons.Rounded.BarChart, Tone.Peach, R.string.onboarding_feature_stats_title, R.string.onboarding_feature_stats_body),
    FeaturePage(Icons.Rounded.Lock, Tone.Rose, R.string.onboarding_feature_secure_title, R.string.onboarding_feature_secure_body),
)

@Composable
fun FeaturesScreen(onNext: () -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val pagerState = rememberPagerState(pageCount = { featurePages.size })
    val scope = rememberCoroutineScope()
    val last = pagerState.currentPage == featurePages.lastIndex
    Column(
        Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        HorizontalPager(state = pagerState, modifier = Modifier.weight(1f)) { page ->
            val item = featurePages[page]
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = Spacing.xxl + Spacing.xs),
                verticalArrangement = Arrangement.Center,
            ) {
                IconBadge(item.icon, item.tone, size = BadgeSize.Hero)
                Text(
                    text = stringResource(item.titleRes),
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onBackground,
                    modifier = Modifier.padding(top = Spacing.xxl + Spacing.xs),
                )
                Text(
                    text = stringResource(item.bodyRes),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = Spacing.md),
                )
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xxl + Spacing.xs),
            horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            featurePages.indices.forEach { index ->
                val active = index == pagerState.currentPage
                val width by animateDpAsState(if (active) Sizes.pagerDotActive else Sizes.pagerDot, label = "dot")
                val color by animateColorAsState(
                    if (active) scheme.primary else scheme.surfaceContainerHighest,
                    label = "dotColor",
                )
                Box(Modifier.height(Sizes.pagerDot).width(width).background(color, CircleShape))
            }
        }
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Spacing.xl, vertical = Spacing.lg),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AppButton(stringResource(R.string.onboarding_skip), onNext, variant = ButtonVariant.Text)
            AppButton(
                text = stringResource(if (last) R.string.onboarding_start else R.string.common_next),
                onClick = {
                    if (last) onNext() else scope.launch { pagerState.animateScrollToPage(pagerState.currentPage + 1) }
                },
                icon = if (last) Icons.Rounded.Check else Icons.AutoMirrored.Rounded.ArrowForward,
            )
        }
    }
}

data class SetupUi(
    val name: String = "",
    val type: WalletType = WalletType.CASH,
    val balanceDigits: String = "",
    val error: UiText? = null,
    val busy: Boolean = false,
)

@Composable
fun SetupScreen(viewModel: SetupViewModel) {
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    SetupContent(
        ui = ui,
        onName = viewModel::onName,
        onType = viewModel::onType,
        onBalance = viewModel::onBalance,
        onSave = viewModel::save,
    )
}

@Composable
internal fun SetupContent(
    ui: SetupUi,
    onName: (String) -> Unit,
    onType: (WalletType) -> Unit,
    onBalance: (String) -> Unit,
    onSave: () -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(scheme.background)
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .imePadding()
            .padding(horizontal = Spacing.gutter),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState())
                .padding(vertical = Spacing.xxl),
            verticalArrangement = Arrangement.spacedBy(Spacing.lg),
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(Spacing.xs)) {
                Text(
                    text = stringResource(R.string.onboarding_setup_title),
                    style = MaterialTheme.typography.headlineMedium,
                    color = scheme.onBackground,
                )
                Text(
                    text = stringResource(R.string.onboarding_setup_body),
                    style = MaterialTheme.typography.bodyLarge,
                    color = scheme.onSurfaceVariant,
                )
            }
            WalletPreviewCard(ui)
            WalletTypeChips(selected = ui.type, onSelect = onType)
            AppTextField(
                value = ui.name,
                onValueChange = onName,
                label = stringResource(R.string.onboarding_name_label),
                isError = ui.error != null,
            )
            MoneyField(
                label = stringResource(R.string.onboarding_balance_label),
                digits = ui.balanceDigits,
                onDigitsChange = onBalance,
                supportingText = stringResource(R.string.onboarding_balance_support),
            )
            ui.error?.let { ErrorBanner(it.asString()) }
            InfoNote(stringResource(R.string.onboarding_backup_note))
        }
        AppButton(
            text = stringResource(R.string.onboarding_finish),
            onClick = onSave,
            loading = ui.busy,
            icon = Icons.Rounded.Check,
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = Spacing.md),
        )
    }
}

@Composable
private fun WalletPreviewCard(ui: SetupUi) {
    val scheme = MaterialTheme.colorScheme
    val (container, content) = when (ui.type) {
        WalletType.CASH -> scheme.tertiaryContainer to scheme.onTertiaryContainer
        WalletType.BANK -> scheme.primaryContainer to scheme.onPrimaryContainer
        else -> scheme.secondaryContainer to scheme.onSecondaryContainer
    }
    val animatedContainer by animateColorAsState(container, label = "walletContainer")
    val animatedContent by animateColorAsState(content, label = "walletContent")

    Surface(
        color = animatedContainer,
        contentColor = animatedContent,
        shape = MaterialTheme.shapes.extraLarge,
        border = BorderStroke(Sizes.borderThin, scheme.outlineVariant.copy(alpha = 0.7f)),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(Spacing.xl),
            verticalArrangement = Arrangement.spacedBy(Spacing.xl),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            ) {
                WalletAvatar(ui.type, null, size = BadgeSize.Large)
                Column {
                    Text(
                        text = ui.name.ifBlank { stringResource(R.string.onboarding_name_label) },
                        style = MaterialTheme.typography.titleMedium,
                    )
                    Text(
                        text = stringResource(ui.type.labelRes()),
                        style = MaterialTheme.typography.bodySmall,
                        color = animatedContent.copy(alpha = 0.72f),
                    )
                }
            }
            Text(
                text = MoneyInput.parseOrZero(ui.balanceDigits).formatRupiah(),
                style = MaterialTheme.typography.displaySmall,
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun WalletTypeChips(selected: WalletType, onSelect: (WalletType) -> Unit) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        verticalArrangement = Arrangement.spacedBy(Spacing.xs),
    ) {
        WalletType.entries.forEach { type ->
            FilterChip(
                selected = type == selected,
                onClick = { onSelect(type) },
                label = { Text(stringResource(type.labelRes())) },
                leadingIcon = if (type == selected) {
                    { Icon(Icons.Rounded.Check, contentDescription = null, modifier = Modifier.size(Sizes.iconSmall)) }
                } else {
                    null
                },
            )
        }
    }
}

@XenonScreenPreview
@Composable
private fun IntroScreenPreview() {
    XenonTheme { IntroScreen(onNext = {}) }
}

@XenonScreenPreview
@Composable
private fun FeaturesScreenPreview() {
    XenonTheme { FeaturesScreen(onNext = {}) }
}

@XenonScreenPreview
@Composable
private fun SetupContentPreview() {
    XenonTheme {
        SetupContent(
            ui = SetupUi(name = "BCA Utama", type = WalletType.BANK, balanceDigits = "1500000"),
            onName = {},
            onType = {},
            onBalance = {},
            onSave = {},
        )
    }
}
