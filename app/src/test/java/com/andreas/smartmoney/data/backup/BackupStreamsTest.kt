package com.andreas.smartmoney.data.backup

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream

class BackupStreamsTest {
    private fun keyOf(block: () -> Unit): MsgKey? = try {
        block()
        null
    } catch (e: UserMessageException) {
        e.msg.key
    }

    @Test
    fun `keluaran di bawah batas ditulis utuh`() {
        val buffer = ByteArrayOutputStream()
        LimitedOutputStream(buffer, 10L, userMsg(MsgKey.BACKUP_EXPORT_TOO_LARGE, 1)).use { it.write(ByteArray(10) { 7 }) }

        assertEquals(10, buffer.size())
    }

    @Test
    fun `keluaran yang melewati batas dihentikan dengan galat ukuran ekspor`() {
        val out = LimitedOutputStream(ByteArrayOutputStream(), 10L, userMsg(MsgKey.BACKUP_EXPORT_TOO_LARGE, 1))

        assertEquals(MsgKey.BACKUP_EXPORT_TOO_LARGE, keyOf { out.write(ByteArray(11)) })
    }

    @Test
    fun `penulisan byte demi byte juga dihitung terhadap batas`() {
        val out = LimitedOutputStream(ByteArrayOutputStream(), 2L, userMsg(MsgKey.BACKUP_EXPORT_TOO_LARGE, 1))
        out.write(1)
        out.write(2)

        assertEquals(MsgKey.BACKUP_EXPORT_TOO_LARGE, keyOf { out.write(3) })
    }

    @Test
    fun `masukan yang dibaca melewati batas dihentikan dengan galat berkas terlalu besar`() {
        val input = LimitedInputStream(ByteArrayInputStream(ByteArray(20)), 16L)

        assertEquals(MsgKey.BACKUP_FILE_TOO_LARGE, keyOf { input.readBytes() })
    }

    @Test
    fun `masukan tepat sebesar batas dibaca utuh`() {
        val data = ByteArray(16) { it.toByte() }

        assertArrayEquals(data, LimitedInputStream(ByteArrayInputStream(data), 16L).readBytes())
    }
}
