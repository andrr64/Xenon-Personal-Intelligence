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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.andreas.xenon.core.ui.theme.Spacing
import com.andreas.xenon.core.ui.theme.geminiSparkleBrush
import com.andreas.xenon.core.ui.theme.isLight

private val UserBubbleShape = RoundedCornerShape(topStart = 22.dp, topEnd = 22.dp, bottomStart = 22.dp, bottomEnd = 6.dp)
private val ComposerPillShape = RoundedCornerShape(28.dp)

/**
 * Gelembung percakapan bergaya Google Gemini Mobile:
 * pesan pengguna rata kanan dalam kapsul tonal hangat, sedangkan balasan asisten tampil terbuka
 * tanpa kotak batas dengan ikon sparkle di kiri. [content] bebas berupa teks maupun widget terstruktur.
 */
@Composable
fun ChatBubble(
    fromUser: Boolean,
    modifier: Modifier = Modifier,
    content: @Composable ColumnScope.() -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    if (fromUser) {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            Column(
                Modifier
                    .widthIn(max = USER_BUBBLE_MAX)
                    .background(scheme.surfaceContainerHigh, UserBubbleShape)
                    .padding(horizontal = Spacing.lg, vertical = Spacing.md),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                content = content,
            )
        }
    } else {
        val sparkleBrush = scheme.geminiSparkleBrush
        Row(
            modifier = modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(Spacing.md),
            verticalAlignment = Alignment.Top,
        ) {
            Icon(
                imageVector = Icons.Rounded.AutoAwesome,
                contentDescription = null,
                modifier = Modifier
                    .padding(top = Spacing.xxs)
                    .size(20.dp)
                    .graphicsLayer(compositingStrategy = CompositingStrategy.Offscreen)
                    .drawWithContent {
                        drawContent()
                        drawRect(brush = sparkleBrush, blendMode = BlendMode.SrcIn)
                    },
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Spacing.sm),
                content = content,
            )
        }
    }
}

/** Teks di dalam [ChatBubble]. */
@Composable
fun ChatBubbleText(text: String, fromUser: Boolean, modifier: Modifier = Modifier) {
    val scheme = MaterialTheme.colorScheme
    Text(
        text,
        modifier = modifier,
        style = if (fromUser) MaterialTheme.typography.bodyMedium else MaterialTheme.typography.bodyLarge,
        color = scheme.onSurface,
    )
}

/**
 * Kolom tulis pesan bergaya Gemini Mobile: kapsul mengambang tonal tanpa garis kotak field,
 * dengan tombol mikrofon dan tombol kirim bulat beraksen di sisi kanan.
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
    onMic: (() -> Unit)? = null,
    listening: Boolean = false,
    micStartDescription: String = "",
    micStopDescription: String = "",
) {
    val scheme = MaterialTheme.colorScheme
    val light = scheme.isLight
    val activeSendContainer = if (light) scheme.primary else scheme.primaryContainer
    val activeSendContent = if (light) scheme.onPrimary else scheme.onPrimaryContainer
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .imePadding()
            .padding(horizontal = Spacing.gutter, vertical = Spacing.sm),
        shape = ComposerPillShape,
        color = scheme.surfaceContainer,
    ) {
        TextField(
            value = value,
            onValueChange = onValueChange,
            placeholder = { Text(placeholder, color = scheme.outline) },
            singleLine = false,
            maxLines = 4,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Send),
            keyboardActions = KeyboardActions(onSend = { if (sendEnabled) onSend() }),
            shape = ComposerPillShape,
            colors = TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                disabledContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                disabledIndicatorColor = Color.Transparent,
            ),
            trailingIcon = {
                Row(
                    modifier = Modifier.padding(end = Spacing.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Spacing.xs),
                ) {
                    if (onMic != null) {
                        ActionIcon(
                            icon = if (listening) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (listening) micStopDescription else micStartDescription,
                            onClick = onMic,
                            tonal = listening,
                        )
                    }
                    IconButton(
                        onClick = onSend,
                        enabled = sendEnabled,
                        modifier = Modifier.size(40.dp),
                        colors = IconButtonDefaults.iconButtonColors(
                            containerColor = if (sendEnabled) activeSendContainer else scheme.surfaceContainerHigh,
                            contentColor = if (sendEnabled) activeSendContent else scheme.outline,
                            disabledContainerColor = scheme.surfaceContainerHigh,
                            disabledContentColor = scheme.outline,
                        ),
                    ) {
                        Icon(
                            Icons.AutoMirrored.Rounded.Send,
                            contentDescription = sendDescription,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .semantics { contentDescription = label },
        )
    }
}

private val USER_BUBBLE_MAX = 280.dp
