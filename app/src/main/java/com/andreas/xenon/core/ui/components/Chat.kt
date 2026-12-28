package com.andreas.xenon.core.ui.components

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

private val UserBubbleShape = RoundedCornerShape(20.dp)

/**
 * Percakapan editorial ala Claude:
 * pesan pengguna rata kanan memakai gelembung lembut tanpa border ([surfaceContainer]), sedangkan balasan
 * asisten tampil langsung di atas kanvas tanpa kotak/border dengan tipografi serif Newsreader yang lega.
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
        if (fromUser) {
            Column(
                Modifier
                    .widthIn(max = USER_BUBBLE_MAX)
                    .background(color = scheme.surfaceContainer, shape = UserBubbleShape)
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                content = content,
            )
        } else {
            Column(
                Modifier
                    .fillMaxWidth()
                    .widthIn(max = ASSISTANT_PROSE_MAX)
                    .padding(horizontal = Spacing.xs, vertical = Spacing.xs),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                content = content,
            )
        }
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
        color = scheme.onSurface,
        codeBg = if (fromUser) scheme.surfaceContainerHigh else scheme.surfaceContainerLow,
        codeColor = scheme.onSurface,
        quoteBarColor = scheme.primary,
        linkColor = scheme.primary,
    )
}

/**
 * Kolom tulis pesan ala Claude: permukaan kertas/charcoal membulat tanpa border dengan tombol kirim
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
    val shape = MaterialTheme.shapes.extraLarge
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        shape = shape,
        color = scheme.cardSurface,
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

private val USER_BUBBLE_MAX = 300.dp
private val ASSISTANT_PROSE_MAX = 560.dp
