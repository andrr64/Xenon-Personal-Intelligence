package com.andreas.xenon.core.ui.components

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ChatRichTextTest {
    @Test
    fun parses_headings_lists_quote_paragraph_and_code_block() {
        val raw = """
            # Ringkasan
            Paragraf pertama
            baris kedua

            - Item satu
            - Item dua
            1. Langkah satu
            > Catatan penting
            ```kotlin
            val x = 1
            ```
        """.trimIndent()

        val blocks = parseRichBlocks(raw)
        assertEquals(7, blocks.size)
        assertEquals(RichBlock.Heading(1, listOf(RichSpan.Text("Ringkasan"))), blocks[0])
        assertEquals(RichBlock.Paragraph(listOf(RichSpan.Text("Paragraf pertama\nbaris kedua"))), blocks[1])
        assertEquals(RichBlock.BulletItem(listOf(RichSpan.Text("Item satu"))), blocks[2])
        assertEquals(RichBlock.BulletItem(listOf(RichSpan.Text("Item dua"))), blocks[3])
        assertEquals(RichBlock.NumberedItem("1", listOf(RichSpan.Text("Langkah satu"))), blocks[4])
        assertEquals(RichBlock.Quote(listOf(RichSpan.Text("Catatan penting"))), blocks[5])
        assertEquals(RichBlock.CodeBlock("val x = 1", "kotlin"), blocks[6])
    }

    @Test
    fun parses_inline_formatting_and_nested_code() {
        val spans = parseRichSpans("**tebal `kode`** dan *miring* serta ***keduanya*** dan ~~coret~~")
        assertEquals(
            listOf(
                RichSpan.Bold(listOf(RichSpan.Text("tebal "), RichSpan.Code("kode"))),
                RichSpan.Text(" dan "),
                RichSpan.Italic(listOf(RichSpan.Text("miring"))),
                RichSpan.Text(" serta "),
                RichSpan.BoldItalic(listOf(RichSpan.Text("keduanya"))),
                RichSpan.Text(" dan "),
                RichSpan.Strike(listOf(RichSpan.Text("coret"))),
            ),
            spans,
        )
    }

    @Test
    fun preserves_snake_case_math_and_unclosed_markers() {
        assertEquals(listOf(RichSpan.Text("snake_case_var")), parseRichSpans("snake_case_var"))
        assertEquals(listOf(RichSpan.Text("2 * 3 * 4")), parseRichSpans("2 * 3 * 4"))
        assertEquals(listOf(RichSpan.Text("**belum ditutup")), parseRichSpans("**belum ditutup"))
        assertEquals(listOf(RichSpan.Text("`kode terbuka")), parseRichSpans("`kode terbuka"))
    }

    @Test
    fun inline_code_does_not_parse_inner_markdown() {
        assertEquals(listOf(RichSpan.Code("**bukan tebal**")), parseRichSpans("`**bukan tebal**`"))
    }

    @Test
    fun parses_only_safe_http_links() {
        assertTrue(isSafeHttpUrl("https://example.com"))
        assertTrue(isSafeHttpUrl("https://example.com/a"))
        assertFalse(isSafeHttpUrl("http://example.com/a"))
        assertFalse(isSafeHttpUrl("https://bank.example@evil.example"))
        assertFalse(isSafeHttpUrl("javascript:alert(1)"))
        assertFalse(isSafeHttpUrl("file:///etc/passwd"))
        assertFalse(isSafeHttpUrl("https://"))

        val safe = parseRichSpans("Lihat [Docs](https://example.com) dan https://example.org.")
        assertEquals(
            listOf(
                RichSpan.Text("Lihat "),
                RichSpan.Link("Docs", "https://example.com"),
                RichSpan.Text(" dan "),
                RichSpan.Link("https://example.org", "https://example.org"),
                RichSpan.Text("."),
            ),
            safe,
        )

        val unsafe = parseRichSpans("[Klik](javascript:alert(1)) dan [Bank](https://bank.example@evil.example)")
        assertEquals(listOf(RichSpan.Text("[Klik](javascript:alert(1)) dan [Bank](https://bank.example@evil.example)")), unsafe)
    }

    @Test
    fun handles_escaped_markdown_and_unclosed_code_fence() {
        assertEquals(listOf(RichSpan.Text("*bintang*")), parseRichSpans("\\*bintang\\*"))
        assertEquals(
            listOf(RichBlock.CodeBlock("baris 1\nbaris 2", null)),
            parseRichBlocks("```\nbaris 1\nbaris 2"),
        )
    }
}
