package com.andreas.xenon.feature.hutang.form

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.andreas.xenon.R
import com.andreas.xenon.core.money.Money
import com.andreas.xenon.core.money.formatRupiah
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.feedback.AppBottomSheet
import com.andreas.xenon.core.ui.components.feedback.IconBadge
import com.andreas.xenon.core.ui.components.feedback.InfoNote
import com.andreas.xenon.core.ui.components.feedback.NoteKind
import com.andreas.xenon.core.ui.components.finance.AmountText
import com.andreas.xenon.core.ui.components.input.AppButton
import com.andreas.xenon.core.ui.components.input.AppTextField
import com.andreas.xenon.core.ui.components.input.ButtonSize
import com.andreas.xenon.core.ui.components.input.ButtonVariant
import com.andreas.xenon.core.ui.components.layout.AppCard
import com.andreas.xenon.core.ui.components.layout.ListDivider
import com.andreas.xenon.core.ui.components.layout.ListRow
import com.andreas.xenon.core.ui.components.layout.SectionLabel
import com.andreas.xenon.core.ui.labels.tone
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.debt.DebtJsonImport
import com.andreas.xenon.domain.usecase.debt.DebtRules
import com.andreas.xenon.feature.hutang.label

/** Isian JSON: salin aturan AI, lihat aturan, tempel hasil JSON, lalu pratinjau hutang yang akan disimpan. */
@Composable
internal fun DebtJsonSection(
    ui: DebtFormUi,
    rulesText: String,
    onCopyPrompt: () -> Unit,
    onPasteJson: () -> Unit,
    onJsonText: (String) -> Unit,
) {
    var showRules by remember { mutableStateOf(false) }

    AppCard(spacing = Spacing.md) {
        InfoNote(stringResource(R.string.hutang_json_intro))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
        ) {
            AppButton(
                text = stringResource(R.string.hutang_json_copy_prompt),
                onClick = onCopyPrompt,
                variant = ButtonVariant.Tonal,
                size = ButtonSize.Medium,
                icon = Icons.Rounded.ContentCopy,
                modifier = Modifier.weight(1f),
            )
            AppButton(
                text = stringResource(R.string.hutang_json_view_rules),
                onClick = { showRules = true },
                variant = ButtonVariant.Outline,
                size = ButtonSize.Medium,
            )
        }
        AppTextField(
            value = ui.jsonText,
            onValueChange = onJsonText,
            label = stringResource(R.string.hutang_json_label),
            placeholder = stringResource(R.string.hutang_json_placeholder),
            singleLine = false,
            minLines = 3,
            maxLines = 5,
            isError = ui.jsonProblems.isNotEmpty(),
        )
        AppButton(
            text = stringResource(R.string.hutang_json_paste),
            onClick = onPasteJson,
            variant = ButtonVariant.Outline,
            size = ButtonSize.Medium,
            icon = Icons.Rounded.ContentPaste,
            modifier = Modifier.fillMaxWidth(),
        )
    }

    ui.jsonProblems.forEach { problem ->
        val text = problem.text.asString()
        InfoNote(
            text = problem.index?.let { stringResource(R.string.hutang_json_item_problem, it, text) } ?: text,
            kind = NoteKind.Error,
        )
    }

    if (ui.jsonItems.isNotEmpty()) {
        val total = Money.sum(ui.jsonItems.map { it.previewAmount() })
        Column(verticalArrangement = Arrangement.spacedBy(Spacing.sm)) {
            SectionLabel(stringResource(R.string.hutang_json_preview_title), Modifier.padding(horizontal = Spacing.xs))
            InfoNote(
                text = stringResource(R.string.hutang_json_summary, ui.jsonItems.size, total.formatRupiah()),
                kind = NoteKind.Success,
            )
            AppCard(
                contentPadding = PaddingValues(horizontal = Spacing.sm, vertical = Spacing.xs),
                spacing = 0.dp,
            ) {
                ui.jsonItems.forEachIndexed { index, item ->
                    if (index > 0) ListDivider(inset = true)
                    JsonItemRow(item)
                }
            }
        }
    }

    if (showRules) {
        AppBottomSheet(
            title = stringResource(R.string.hutang_json_rules_title),
            onDismissRequest = { showRules = false },
            confirmLabel = stringResource(R.string.hutang_json_copy_prompt),
            onConfirm = {
                showRules = false
                onCopyPrompt()
            },
        ) {
            AppCard {
                SelectionContainer {
                    Text(
                        text = rulesText,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
    }
}

private fun DebtJsonImport.Item.previewAmount(): Money = when (this) {
    is DebtJsonImport.Item.Classic -> draft.amount
    is DebtJsonImport.Item.Plan -> draft.principal + DebtRules.totalInterest(draft.principal, draft.interestBps, draft.tenor)
    is DebtJsonImport.Item.CustomPlan -> Money.sum(draft.entries.map { it.amount })
}

@Composable
internal fun JsonItemRow(item: DebtJsonImport.Item) {
    when (item) {
        is DebtJsonImport.Item.Classic -> ListRow(
            title = item.draft.title,
            subtitle = stringResource(R.string.hutang_single_subtitle, item.draft.creditor, DateFormat.day(item.draft.dueDate)),
            leading = { IconBadge(Icons.Rounded.Receipt, item.draft.urgency.tone()) },
            trailing = { AmountText(item.draft.amount, style = MaterialTheme.typography.titleMedium) },
        )
        is DebtJsonImport.Item.Plan -> ListRow(
            title = item.draft.title,
            subtitle = stringResource(
                R.string.hutang_json_plan_subtitle,
                item.draft.creditor,
                item.draft.category.label(),
                item.draft.tenor,
            ),
            leading = { IconBadge(Icons.Rounded.CreditCard, item.draft.urgency.tone()) },
            trailing = { AmountText(item.previewAmount(), style = MaterialTheme.typography.titleMedium) },
        )
        is DebtJsonImport.Item.CustomPlan -> ListRow(
            title = item.draft.title,
            subtitle = stringResource(
                R.string.hutang_json_custom_subtitle,
                item.draft.creditor,
                item.draft.category.label(),
                item.draft.entries.size,
            ),
            leading = { IconBadge(Icons.Rounded.CreditCard, item.draft.urgency.tone()) },
            trailing = { AmountText(item.previewAmount(), style = MaterialTheme.typography.titleMedium) },
        )
    }
}
