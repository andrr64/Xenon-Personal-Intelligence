package com.andreas.smartmoney.domain.usecase

import com.andreas.smartmoney.core.money.Money
import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.domain.model.AttachmentFile
import com.andreas.smartmoney.domain.model.TransactionDraft
import com.andreas.smartmoney.domain.model.TxType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneId

class TransactionAttachmentRulesTest {
    private val zone = ZoneId.of("Asia/Jakarta")

    private fun local(millis: Long) = Instant.ofEpochMilli(millis).atZone(zone).toLocalDateTime()

    private fun millisOf(date: String, time: String): Long =
        LocalDateTime.parse("${date}T$time").atZone(zone).toInstant().toEpochMilli()

    private fun file(size: Int) = AttachmentFile("struk.pdf", "application/pdf", ByteArray(size))

    private fun draft(newFiles: List<AttachmentFile> = emptyList(), removed: Set<Long> = emptySet()) = TransactionDraft(
        type = TxType.EXPENSE,
        amount = Money(10_000L),
        walletId = 1L,
        toWalletId = null,
        categoryId = 10L,
        note = "",
        occurredAt = 0L,
        newAttachments = newFiles,
        removedAttachmentIds = removed,
    )

    @Test
    fun `shortcut jam mengganti jam dan menit dan tanggalnya tetap`() {
        val afternoon = TransactionRules.withTimeOfDay(millisOf("2026-10-17", "16:42:30"), zone, 13, 0)
        assertEquals(LocalDateTime.parse("2026-10-17T13:00"), local(afternoon))

        val morning = TransactionRules.withTimeOfDay(millisOf("2026-10-17", "23:59"), zone, 9, 0)
        assertEquals(LocalDateTime.parse("2026-10-17T09:00"), local(morning))

        val evening = TransactionRules.withTimeOfDay(millisOf("2026-10-17", "07:05"), zone, 19, 0)
        assertEquals(LocalDateTime.parse("2026-10-17T19:00"), local(evening))
    }

    @Test
    fun `shortcut pagi siang malam memakai jam yang diminta`() {
        assertEquals(9 to 0, TransactionRules.MORNING)
        assertEquals(13 to 0, TransactionRules.AFTERNOON)
        assertEquals(19 to 0, TransactionRules.EVENING)
    }

    @Test
    fun `berkas kosong dan berkas di atas batas ditolak`() {
        assertEquals(MsgKey.ATTACHMENT_EMPTY, TransactionRules.attachmentSizeIssue(0L)?.key)
        assertEquals(MsgKey.ATTACHMENT_TOO_LARGE, TransactionRules.attachmentSizeIssue(TransactionRules.MAX_ATTACHMENT_BYTES + 1)?.key)
        assertNull(TransactionRules.attachmentSizeIssue(TransactionRules.MAX_ATTACHMENT_BYTES))
    }

    @Test
    fun `jumlah lampiran setelah simpan tidak boleh melebihi batas`() {
        val existing = (1L..TransactionRules.MAX_ATTACHMENTS.toLong()).toList()
        assertEquals(MsgKey.ATTACHMENT_TOO_MANY, TransactionRules.validateAttachments(draft(listOf(file(1))), existing)?.key)
        // Satu yang dihapus memberi ruang untuk satu yang baru.
        assertNull(TransactionRules.validateAttachments(draft(listOf(file(1)), removed = setOf(1L)), existing))
    }

    @Test
    fun `nama berkas dibersihkan dan dipotong, dan nama kosong diberi nama bawaan`() {
        assertEquals("laporan.pdf", TransactionRules.cleanAttachmentName(AttachmentFile("  laporan.pdf  ", "application/pdf", ByteArray(1))))
        assertEquals("lampiran", TransactionRules.cleanAttachmentName(AttachmentFile("   ", "application/pdf", ByteArray(1))))
        val long = "a".repeat(200)
        assertEquals(TransactionRules.MAX_ATTACHMENT_NAME, TransactionRules.cleanAttachmentName(AttachmentFile(long, "text/plain", ByteArray(1))).length)
    }
}
