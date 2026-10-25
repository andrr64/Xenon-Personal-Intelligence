package com.andreas.smartmoney.feature.about

import androidx.compose.ui.text.font.FontWeight
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseNotesTest {
    @Test
    fun `markdown catatan rilis dirender jadi teks dengan daftar dan tebal`() {
        val markdown = "## Yang baru\n**Catatan instalasi**\n- Sertifikat `b6ff` sama\n- Lihat [halaman](https://x)"

        val rendered = releaseNotesText(markdown)

        assertEquals("Yang baru\nCatatan instalasi\n•  Sertifikat b6ff sama\n•  Lihat halaman", rendered.text)
        assertTrue(rendered.spanStyles.any { it.item.fontWeight == FontWeight.Bold })
    }
}
