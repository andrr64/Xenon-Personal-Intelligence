package com.andreas.xenon.core.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.andreas.xenon.core.ui.theme.Sizes
import com.andreas.xenon.core.ui.theme.Spacing

internal sealed interface RichBlock {
    data class Heading(val level: Int, val spans: List<RichSpan>) : RichBlock
    data class Paragraph(val spans: List<RichSpan>) : RichBlock
    data class BulletItem(val spans: List<RichSpan>) : RichBlock
    data class NumberedItem(val number: String, val spans: List<RichSpan>) : RichBlock
    data class Quote(val spans: List<RichSpan>) : RichBlock
    data class CodeBlock(val code: String, val language: String?) : RichBlock
}

internal sealed interface RichSpan {
    data class Text(val value: String) : RichSpan
    data class Bold(val children: List<RichSpan>) : RichSpan
    data class Italic(val children: List<RichSpan>) : RichSpan
    data class BoldItalic(val children: List<RichSpan>) : RichSpan
    data class Strike(val children: List<RichSpan>) : RichSpan
    data class Code(val value: String) : RichSpan
    data class Link(val label: String, val url: String) : RichSpan
}

/**
 * Merender teks bergaya Markdown ringan secara offline tanpa library eksternal dan tanpa HTML/skrip.
 * Mendukung heading (`#`–`###`), tebal, miring, coret, kode inline, blok kode, daftar poin/bernomor,
 * kutipan (`>`), serta tautan `http://`/`https://` aman.
 */
@Composable
internal fun RichChatText(
    text: String,
    style: TextStyle,
    color: Color,
    codeBg: Color,
    codeColor: Color,
    quoteBarColor: Color,
    linkColor: Color,
    modifier: Modifier = Modifier,
) {
    val blocks = remember(text) { parseRichBlocks(text) }
    if (blocks.isEmpty()) return

    val linkStyles = remember(linkColor) {
        TextLinkStyles(SpanStyle(color = linkColor, textDecoration = TextDecoration.Underline))
    }

    val renderSingle: @Composable (RichBlock, Modifier) -> Unit = { block, itemMod ->
        when (block) {
            is RichBlock.Heading -> {
                val (sizeDelta, lineDelta) = when (block.level) {
                    1 -> 3.sp to 4.sp
                    2 -> 1.5.sp to 2.sp
                    else -> 0.5.sp to 1.sp
                }
                Text(
                    text = remember(block.spans, codeBg, codeColor, linkStyles) {
                        buildRichAnnotatedString(block.spans, codeBg, codeColor, linkStyles)
                    },
                    modifier = itemMod,
                    style = style.copy(
                        fontSize = (style.fontSize.value + sizeDelta.value).sp,
                        lineHeight = (style.lineHeight.value + lineDelta.value).sp,
                        fontWeight = FontWeight.SemiBold,
                    ),
                    color = color,
                )
            }

            is RichBlock.Paragraph -> Text(
                text = remember(block.spans, codeBg, codeColor, linkStyles) {
                    buildRichAnnotatedString(block.spans, codeBg, codeColor, linkStyles)
                },
                modifier = itemMod,
                style = style,
                color = color,
            )

            is RichBlock.BulletItem -> Row(
                modifier = itemMod,
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
                verticalAlignment = Alignment.Top,
            ) {
                Box(
                    Modifier
                        .padding(top = Spacing.sm)
                        .size(BULLET_DOT_SIZE)
                        .background(color.copy(alpha = 0.65f), CircleShape),
                )
                Text(
                    text = remember(block.spans, codeBg, codeColor, linkStyles) {
                        buildRichAnnotatedString(block.spans, codeBg, codeColor, linkStyles)
                    },
                    style = style,
                    color = color,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            is RichBlock.NumberedItem -> Row(
                modifier = itemMod,
                horizontalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs),
                verticalAlignment = Alignment.Top,
            ) {
                Text(
                    text = "${block.number}.",
                    style = style.copy(fontFeatureSettings = if (style.fontFeatureSettings.isNullOrEmpty()) "tnum" else style.fontFeatureSettings),
                    color = color.copy(alpha = 0.8f),
                    modifier = Modifier.widthIn(min = NUMBER_LABEL_MIN_WIDTH),
                )
                Text(
                    text = remember(block.spans, codeBg, codeColor, linkStyles) {
                        buildRichAnnotatedString(block.spans, codeBg, codeColor, linkStyles)
                    },
                    style = style,
                    color = color,
                    modifier = Modifier.weight(1f, fill = false),
                )
            }

            is RichBlock.Quote -> Row(
                modifier = itemMod.height(IntrinsicSize.Min),
                horizontalArrangement = Arrangement.spacedBy(Spacing.sm),
            ) {
                Box(
                    Modifier
                        .width(Sizes.selectionBorder)
                        .fillMaxHeight()
                        .background(quoteBarColor, CircleShape),
                )
                Text(
                    text = remember(block.spans, codeBg, codeColor, linkStyles) {
                        buildRichAnnotatedString(block.spans, codeBg, codeColor, linkStyles)
                    },
                    style = style,
                    color = color.copy(alpha = 0.88f),
                )
            }

            is RichBlock.CodeBlock -> Box(
                modifier = itemMod
                    .fillMaxWidth()
                    .background(codeBg, MaterialTheme.shapes.small)
                    .horizontalScroll(rememberScrollState())
                    .padding(Spacing.md),
            ) {
                Text(
                    text = block.code,
                    style = MaterialTheme.typography.bodySmall.copy(fontFamily = FontFamily.Monospace),
                    color = codeColor,
                )
            }
        }
    }

    if (blocks.size == 1) {
        renderSingle(blocks[0], modifier)
    } else {
        Column(modifier = modifier, verticalArrangement = Arrangement.spacedBy(Spacing.xs + Spacing.xxs)) {
            blocks.forEach { renderSingle(it, Modifier) }
        }
    }
}

private fun buildRichAnnotatedString(
    spans: List<RichSpan>,
    codeBg: Color,
    codeColor: Color,
    linkStyles: TextLinkStyles,
): AnnotatedString = buildAnnotatedString {
    fun appendSpans(items: List<RichSpan>) {
        for (span in items) {
            when (span) {
                is RichSpan.Text -> append(span.value)
                is RichSpan.Bold -> {
                    val start = length
                    appendSpans(span.children)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold), start, length)
                }
                is RichSpan.Italic -> {
                    val start = length
                    appendSpans(span.children)
                    addStyle(SpanStyle(fontStyle = FontStyle.Italic), start, length)
                }
                is RichSpan.BoldItalic -> {
                    val start = length
                    appendSpans(span.children)
                    addStyle(SpanStyle(fontWeight = FontWeight.Bold, fontStyle = FontStyle.Italic), start, length)
                }
                is RichSpan.Strike -> {
                    val start = length
                    appendSpans(span.children)
                    addStyle(SpanStyle(textDecoration = TextDecoration.LineThrough), start, length)
                }
                is RichSpan.Code -> {
                    val start = length
                    append(span.value)
                    addStyle(
                        SpanStyle(fontFamily = FontFamily.Monospace, background = codeBg, color = codeColor),
                        start,
                        length,
                    )
                }
                is RichSpan.Link -> {
                    val start = length
                    append(span.label)
                    addLink(LinkAnnotation.Url(url = span.url, styles = linkStyles), start, length)
                }
            }
        }
    }
    appendSpans(spans)
}

internal fun parseRichBlocks(raw: String): List<RichBlock> {
    if (raw.isEmpty()) return emptyList()
    val lines = raw.replace("\r\n", "\n").replace('\r', '\n').split('\n')
    val blocks = mutableListOf<RichBlock>()
    val paragraph = mutableListOf<String>()
    val quote = mutableListOf<String>()

    fun flushParagraph() {
        if (paragraph.isNotEmpty()) {
            blocks += RichBlock.Paragraph(parseRichSpans(paragraph.joinToString("\n")))
            paragraph.clear()
        }
    }

    fun flushQuote() {
        if (quote.isNotEmpty()) {
            blocks += RichBlock.Quote(parseRichSpans(quote.joinToString("\n")))
            quote.clear()
        }
    }

    var i = 0
    while (i < lines.size) {
        val line = lines[i]
        val trimmedStart = line.trimStart()

        if (trimmedStart.startsWith("```")) {
            flushParagraph()
            flushQuote()
            val language = trimmedStart.removePrefix("```").trim().takeIf { it.isNotEmpty() }
            val codeLines = mutableListOf<String>()
            i++
            while (i < lines.size && !lines[i].trimStart().startsWith("```")) {
                codeLines += lines[i]
                i++
            }
            if (i < lines.size) i++ // lewati penutup ```
            blocks += RichBlock.CodeBlock(codeLines.joinToString("\n"), language)
            continue
        }

        if (line.isBlank()) {
            flushParagraph()
            flushQuote()
            i++
            continue
        }

        val heading = HEADING_REGEX.matchEntire(trimmedStart)
        if (heading != null) {
            flushParagraph()
            flushQuote()
            blocks += RichBlock.Heading(heading.groupValues[1].length, parseRichSpans(heading.groupValues[2].trim()))
            i++
            continue
        }

        val quoteMatch = QUOTE_REGEX.matchEntire(trimmedStart)
        if (quoteMatch != null) {
            flushParagraph()
            quote += quoteMatch.groupValues[1]
            i++
            continue
        }

        val bullet = BULLET_REGEX.matchEntire(trimmedStart)
        if (bullet != null) {
            flushParagraph()
            flushQuote()
            blocks += RichBlock.BulletItem(parseRichSpans(bullet.groupValues[1]))
            i++
            continue
        }

        val numbered = NUMBERED_REGEX.matchEntire(trimmedStart)
        if (numbered != null) {
            flushParagraph()
            flushQuote()
            blocks += RichBlock.NumberedItem(numbered.groupValues[1], parseRichSpans(numbered.groupValues[2]))
            i++
            continue
        }

        flushQuote()
        paragraph += line
        i++
    }

    flushParagraph()
    flushQuote()
    return blocks
}

internal fun parseRichSpans(text: String, depth: Int = 0): List<RichSpan> {
    if (text.isEmpty()) return emptyList()
    if (depth >= MAX_SPAN_DEPTH) return listOf(RichSpan.Text(text))

    val out = mutableListOf<RichSpan>()
    val literal = StringBuilder()

    fun flushLiteral() {
        if (literal.isNotEmpty()) {
            out += RichSpan.Text(literal.toString())
            literal.clear()
        }
    }

    var i = 0
    while (i < text.length) {
        val ch = text[i]

        // Escape sederhana untuk karakter Markdown agar tetap bisa ditulis apa adanya.
        if (ch == '\\' && i + 1 < text.length && text[i + 1] in ESCAPABLE_CHARS) {
            literal.append(text[i + 1])
            i += 2
            continue
        }

        // Kode inline: isi dianggap literal tanpa parsing lanjutan.
        if (ch == '`') {
            val end = text.indexOf('`', i + 1)
            if (end > i + 1) {
                flushLiteral()
                out += RichSpan.Code(text.substring(i + 1, end))
                i = end + 1
                continue
            }
        }

        // Tautan Markdown [label](url) — hanya http/https.
        if (ch == '[') {
            val labelEnd = text.indexOf("](", i + 1)
            if (labelEnd > i + 1) {
                val urlEnd = text.indexOf(')', labelEnd + 2)
                if (urlEnd > labelEnd + 2) {
                    val label = text.substring(i + 1, labelEnd)
                    val url = text.substring(labelEnd + 2, urlEnd).trim()
                    if (isSafeHttpUrl(url)) {
                        flushLiteral()
                        out += RichSpan.Link(label, url)
                        i = urlEnd + 1
                        continue
                    }
                }
            }
        }

        // Tautan polos http:// atau https://
        if ((ch == 'h' || ch == 'H') && (text.startsWith("https://", i, ignoreCase = true) || text.startsWith("http://", i, ignoreCase = true))) {
            val prev = if (i > 0) text[i - 1] else ' '
            if (prev.isWhitespace() || prev in "([<\"'") {
                var end = i
                while (end < text.length && !text[end].isWhitespace()) end++
                val rawUrl = text.substring(i, end)
                val trimmed = rawUrl.trimEnd('.', ',', ';', ':', '!', '?', ')')
                if (isSafeHttpUrl(trimmed)) {
                    flushLiteral()
                    out += RichSpan.Link(trimmed, trimmed)
                    i += trimmed.length
                    continue
                }
            }
        }

        // Coret ~~teks~~
        if (ch == '~' && text.startsWith("~~", i)) {
            val end = findClosingDelimiter(text, "~~", i + 2, requireWordBoundary = false)
            if (end != -1) {
                flushLiteral()
                out += RichSpan.Strike(parseRichSpans(text.substring(i + 2, end), depth + 1))
                i = end + 2
                continue
            }
        }

        // Tebal + miring (*** / ___), tebal (** / __), miring (* / _)
        if (ch == '*' || ch == '_') {
            val requireWordBoundary = ch == '_'
            val marker = when {
                text.startsWith("$ch$ch$ch", i) -> "$ch$ch$ch"
                text.startsWith("$ch$ch", i) -> "$ch$ch"
                else -> "$ch"
            }
            val openOk = i + marker.length < text.length &&
                !text[i + marker.length].isWhitespace() &&
                (!requireWordBoundary || i == 0 || !isWordChar(text[i - 1]))
            if (openOk) {
                val end = findClosingDelimiter(text, marker, i + marker.length, requireWordBoundary)
                if (end != -1) {
                    val inner = text.substring(i + marker.length, end)
                    flushLiteral()
                    val children = parseRichSpans(inner, depth + 1)
                    out += when (marker.length) {
                        3 -> RichSpan.BoldItalic(children)
                        2 -> RichSpan.Bold(children)
                        else -> RichSpan.Italic(children)
                    }
                    i = end + marker.length
                    continue
                }
            }
        }

        literal.append(ch)
        i++
    }

    flushLiteral()
    return out
}

private fun findClosingDelimiter(text: String, marker: String, start: Int, requireWordBoundary: Boolean): Int {
    var search = start
    while (search <= text.length - marker.length) {
        val idx = text.indexOf(marker, search)
        if (idx == -1) return -1
        val prev = text[idx - 1]
        val afterIdx = idx + marker.length
        val validPrev = !prev.isWhitespace() && prev != '\\'
        val validAfter = !requireWordBoundary || afterIdx >= text.length || !isWordChar(text[afterIdx])
        // Hindari salah cocok saat ada 3 bintang tapi sedang mencari 2, atau sebaliknya.
        val exactRun = (idx == start || text[idx - 1] != marker[0]) &&
            (afterIdx >= text.length || text[afterIdx] != marker[0])
        if (validPrev && validAfter && exactRun && idx > start) return idx
        search = idx + 1
    }
    return -1
}

internal fun isSafeHttpUrl(url: String): Boolean {
    if (url.isBlank() || url.any { it.isWhitespace() || it.code < 0x20 || it.code == 0x7F }) return false
    if (!url.startsWith("https://", ignoreCase = true)) return false
    val uri = runCatching { java.net.URI(url) }.getOrNull() ?: return false
    if (!uri.scheme.equals("https", ignoreCase = true)) return false
    if (uri.rawUserInfo != null) return false
    val host = uri.host ?: return false
    return host.isNotBlank() && host.none { it.isWhitespace() || it == '@' }
}

private fun isWordChar(c: Char): Boolean = c.isLetterOrDigit() || c == '_'

private const val MAX_SPAN_DEPTH = 4
private const val ESCAPABLE_CHARS = "\\*_`~[]()"
private val HEADING_REGEX = Regex("""^(#{1,3})\s+(.+)$""")
private val BULLET_REGEX = Regex("""^[-*+]\s+(.+)$""")
private val NUMBERED_REGEX = Regex("""^(\d+)\.\s+(.+)$""")
private val QUOTE_REGEX = Regex("""^>\s?(.*)$""")
private val BULLET_DOT_SIZE = 5.dp
private val NUMBER_LABEL_MIN_WIDTH = 20.dp
