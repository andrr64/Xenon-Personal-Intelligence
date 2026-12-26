package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.ui.theme.ChatAssistantTextStyle
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.cardSurface
import com.andreas.xenon.core.ui.theme.isLight

private val UserBubbleShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 4.dp)
private val AssistantBubbleShape = RoundedCornerShape(topStart = 16.dp, topEnd = 16.dp, bottomStart = 4.dp, bottomEnd = 16.dp)

/**
 * Gelembung percakapan Soft Minimalist:
 * pesan pengguna rata kanan memakai [primaryContainer] dengan [onPrimaryContainer], sedangkan balasan asisten
 * rata kiri memakai [surfaceContainer] dengan sudut asimetris menghadap kiri.
 * [content] bebas berupa teks maupun widget terstruktur.
 */
@Composable
fun ChatBubble(
    fromUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = if (fromUser) Arrangement.End else Arrangement.Start,
    ) {
        Column(
            Modifier
                .then(if (fromUser) Modifier else Modifier.padding(end = Spacing.lg))
                .widthIn(max = if (fromUser) USER_BUBBLE_MAX else ASSISTANT_BUBBLE_MAX)
                .background(
                    color = if (fromUser) scheme.primaryContainer else scheme.surfaceContainer,
                    shape = if (fromUser) UserBubbleShape else AssistantBubbleShape,
                )
                .padding(horizontal = Spacing.lg, vertical = Spacing.md),
            verticalArrangement = Arrangement.spacedBy(Spacing.sm),
            content = content,
        )
    }
}

/** Teks di dalam [ChatBubble], mendukung Markdown ringan (tebal, miring, kode, daftar, kutipan, tautan http/https). */
@Composable
fun ChatBubbleText(text: String, fromUser: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    RichChatText(
        text = text,
        modifier = modifier,
        style = if (fromUser) MaterialTheme.typography.bodyMedium else ChatAssistantTextStyle,
        color = if (fromUser) scheme.onPrimaryContainer else scheme.onSurface,
        codeBg = if (fromUser) scheme.onPrimaryContainer.copy(alpha = 0.12f) else scheme.surfaceContainerHigh,
        codeColor = if (fromUser) scheme.onPrimaryContainer else scheme.onSurface,
        quoteBarColor = if (fromUser) scheme.onPrimaryContainer.copy(alpha = 0.45f) else scheme.primary,
        linkColor = if (fromUser) scheme.onPrimaryContainer else if (scheme.isLight) scheme.onPrimaryContainer else scheme.primary,
    )
}

/**
 * Kolom tulis pesan Soft Minimalist: permukaan kartu berbatas tipis `outlineVariant` dengan tombol kirim
 * berukuran minimal 44 dp di sisi kanan.
 */
@Composable
fun ChatComposer(
    value: String,
    onValueChange: (String) -> Unit,
    onSend: () -> Unit,
    label: String,
    placeholder: String,
    sendDescription: String,
    modifier: Modifier = Modifier,
    sendEnabled: Boolean = value.isNotBlank(),
) {
    val scheme = MaterialTheme.colorScheme
    val shape = MaterialTheme.shapes.large
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        shape = shape,
        color = scheme.cardSurface,
        border = BorderStroke(Sizes.borderThin, scheme.outlineVariant),
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = { Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = scheme.outline) },
            singleLine = false,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (sendEnabled) onSend() }),
            shape = shape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            trailingIcon = {
                IconButton(
                    onClick = onSend,
                    enabled = sendEnabled,
                    modifier = Modifier
                        .padding(end = Spacing.xs)
                        .size(Sizes.buttonMedium),
                    colors = IconButtonDefaults.iconButtonColors(
                        containerColor = if (sendEnabled) scheme.primary else scheme.surfaceContainerHigh,
                        contentColor = if (sendEnabled) scheme.onPrimary else scheme.outline,
                        disabledContainerColor = scheme.surfaceContainerHigh,
                        disabledContentColor = scheme.outline,
                    ),
                ) {
                    Icon(
                        Icons.AutoMirrored.Rounded.Send,
                        contentDescription = sendDescription,
                        modifier = Modifier.size(Sizes.iconSmall),
                    )
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
        )
    }
}

private val USER_BUBBLE_MAX = 280.dp
private val ASSISTANT_BUBBLE_MAX = 340.dp
