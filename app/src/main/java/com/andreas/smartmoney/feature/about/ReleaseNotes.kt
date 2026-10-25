package com.andreas.smartmoney.feature.about

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.withStyle

private val INLINE = Regex("\\*\\*(.+?)\\*\\*|`([^`]*)`|\\[([^\\]]+)]\\([^)]*\\)")

/**
 * Catatan rilis dari GitHub dirender jadi teks berformat. Yang dikenali hanya yang biasa dipakai di catatan rilis:
 * judul (#), tebal (**), kode (`), tautan ([teks](url), hanya teksnya yang tampil), dan daftar (- atau *).
 * Tanpa library Markdown, supaya tidak menambah dependensi.
 */
fun releaseNotesText(markdown: String): AnnotatedString = buildAnnotatedString {
    markdown.lines().forEachIndexed { index, raw ->
        if (index > 0) append("\n")
        val line = raw.trim()
        when {
            line.startsWith("#") -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) {
                appendInline(line.trimStart('#').trim())
            }
            line.startsWith("- ") || line.startsWith("* ") -> {
                append("•  ")
                appendInline(line.drop(2))
            }
            else -> appendInline(line)
        }
    }
}

private fun AnnotatedString.Builder.appendInline(text: String) {
    var last = 0
    for (match in INLINE.findAll(text)) {
        append(text.substring(last, match.range.first))
        val bold = match.groups[1]?.value
        val code = match.groups[2]?.value
        val linkText = match.groups[3]?.value
        when {
            bold != null -> withStyle(SpanStyle(fontWeight = FontWeight.Bold)) { append(bold) }
            code != null -> withStyle(SpanStyle(fontFamily = FontFamily.Monospace)) { append(code) }
            linkText != null -> append(linkText)
        }
        last = match.range.last + 1
    }
    append(text.substring(last))
}
