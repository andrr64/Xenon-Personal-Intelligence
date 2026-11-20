package com.andreas.xenon.feature.hutang

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Receipt
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.andreas.xenon.R
import com.andreas.xenon.core.time.DateFormat
import com.andreas.xenon.core.ui.components.AmountText
import com.andreas.xenon.core.ui.components.AppButton
import com.andreas.xenon.core.ui.components.AppCard
import com.andreas.xenon.core.ui.components.AppTextField
import com.andreas.xenon.core.ui.components.BadgeRow
import com.andreas.xenon.core.ui.components.ButtonSize
import com.andreas.xenon.core.ui.components.ButtonVariant
import com.andreas.xenon.core.ui.components.IconBadge
import com.andreas.xenon.core.ui.components.InfoNote
import com.andreas.xenon.core.ui.components.ListCard
import com.andreas.xenon.core.ui.components.ListDivider
import com.andreas.xenon.core.ui.components.ListRow
import com.andreas.xenon.core.ui.components.NoteKind
import com.andreas.xenon.core.ui.components.SectionLabel
import com.andreas.xenon.core.ui.components.StatusPill
import com.andreas.xenon.core.ui.components.Tone
import com.andreas.xenon.core.ui.labels.tone
import com.andreas.xenon.core.ui.text.asString
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.domain.usecase.DebtJsonImport

/** Isian JSON: salin prompt, tempel hasil AI, lalu pratinjau hutang yang akan disimpan. */
@Composable
internal fun DebtJsonSection(
    ui: DebtFormUi,
    onCopyPrompt: () -> Unit,
    onJsonText: (String) -> Unit,
) {
    AppCard {
        InfoNote(stringResource(R.string.hutang_json_intro))
        AppButton(
            text = stringResource(R.string.hutang_json_copy_prompt),
            onClick = onCopyPrompt,
            variant = ButtonVariant.Tonal,
            size = ButtonSize.Medium,
            icon = Icons.Rounded.ContentCopy,
            modifier = Modifier.fillMaxWidth(),
        )
        AppTextField(
            value = ui.jsonText,
            onValueChange = onJsonText,
            label = stringResource(R.string.hutang_json_label),
            placeholder = stringResource(R.string.hutang_json_placeholder),
            singleLine = false,
            isError = ui.jsonProblems.isNotEmpty(),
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
        Column {
            SectionLabel(stringResource(R.string.hutang_json_preview_title), Modifier.padding(horizontal = Spacing.xs))
            ListCard {
                ui.jsonItems.forEachIndexed { index, item ->
                    if (index > 0) ListDivider()
                    JsonItemRow(item)
                }
            }
        }
    }
}

@Composable
internal fun JsonItemRow(item: DebtJsonImport.Item) {
    when (item) {
        is DebtJsonImport.Item.Classic -> ListRow(
            title = item.draft.title,
            subtitleContent = {
                BadgeRow {
                    StatusPill(item.draft.creditor, tone = Tone.Neutral)
                    StatusPill(stringResource(R.string.hutang_badge_due, DateFormat.day(item.draft.dueDate)))
                }
            },
            leading = { IconBadge(Icons.Rounded.Receipt, item.draft.urgency.tone()) },
            trailing = { AmountText(item.draft.amount) },
        )
        is DebtJsonImport.Item.Plan -> ListRow(
            title = item.draft.title,
            subtitleContent = {
                BadgeRow {
                    StatusPill(item.draft.creditor, tone = Tone.Neutral)
                    StatusPill(stringResource(R.string.hutang_months_value, item.draft.tenor))
                }
            },
            leading = { IconBadge(Icons.Rounded.CreditCard, item.draft.urgency.tone()) },
            trailing = { AmountText(item.draft.principal) },
        )
    }
}
