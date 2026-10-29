package com.andreas.xenon.data.backup

import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.userMsg
import java.io.FilterInputStream
import java.io.FilterOutputStream
import java.io.InputStream
import java.io.OutputStream

/**
 * Menghentikan penulisan begitu melewati [limit] byte. Batasnya dijaga saat menulis, bukan setelah semua
 * tertulis, supaya cadangan yang terlalu besar tidak pernah selesai dibuat (dokumen 04 §3 aturan 1).
 */
internal class LimitedOutputStream(
    out: OutputStream,
    private val limit: Long,
    private val overflow: UserMsg,
) : FilterOutputStream(out) {
    private var written = 0L

    override fun write(b: Int) {
        count(1)
        out.write(b)
    }

    override fun write(b: ByteArray, off: Int, len: Int) {
        count(len.toLong())
        out.write(b, off, len)
    }

    private fun count(bytes: Long) {
        written += bytes
        if (written > limit) throw UserMessageException(overflow)
    }
}

/**
 * Membatasi jumlah byte yang dibaca dari hasil dekompresi. Dipakai agar berkas berbentuk zip bomb tidak
 * menghabiskan memori, dan batasnya dijaga saat JSON sedang dibaca (dokumen 04 §3).
 */
internal class LimitedInputStream(input: InputStream, private val limit: Long) : FilterInputStream(input) {
    private var consumed = 0L

    override fun read(): Int {
        val value = super.read()
        if (value >= 0) count(1)
        return value
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val read = super.read(b, off, len)
        if (read > 0) count(read.toLong())
        return read
    }

    override fun skip(n: Long): Long {
        val skipped = super.skip(n)
        if (skipped > 0) count(skipped)
        return skipped
    }

    private fun count(bytes: Long) {
        consumed += bytes
        if (consumed > limit) throw UserMessageException(userMsg(MsgKey.BACKUP_FILE_TOO_LARGE))
    }
}
