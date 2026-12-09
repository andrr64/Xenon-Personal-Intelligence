package com.andreas.xenon.core.json

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream

/** Dilempar saat kedalaman bersarang JSON melebihi batas aman (mitigasi CVE-2026-135271 / stack exhaustion). */
class JsonDepthLimitExceededException(maxDepth: Int) : IOException("Kedalaman JSON melebihi batas $maxDepth")

/**
 * Pengaman ringan terhadap JSON bersarang terlalu dalam sebelum diserahkan ke parser rekursif kotlinx.serialization.
 * Mengabaikan kurung di dalam string JSON (termasuk urutan escape `\"` dan `\\`).
 */
object SafeJson {
    const val DEFAULT_MAX_DEPTH = 32

    fun checkDepth(raw: CharSequence, maxDepth: Int = DEFAULT_MAX_DEPTH) {
        var depth = 0
        var inString = false
        var escaped = false
        for (i in 0 until raw.length) {
            val c = raw[i]
            if (inString) {
                if (escaped) {
                    escaped = false
                } else if (c == '\\') {
                    escaped = true
                } else if (c == '"') {
                    inString = false
                }
            } else {
                when (c) {
                    '"' -> inString = true
                    '{', '[' -> {
                        depth++
                        if (depth > maxDepth) throw JsonDepthLimitExceededException(maxDepth)
                    }
                    '}', ']' -> if (depth > 0) depth--
                }
            }
        }
    }
}

/**
 * Pembungkus [InputStream] UTF-8 yang memantau kedalaman bersarang JSON secara streaming tanpa menyalin isi berkas.
 * Byte non-ASCII (>= 0x80) hanya muncul di dalam string atau komentar tidak sah, sehingga pemindaian ASCII aman untuk UTF-8.
 */
class DepthLimitingInputStream(
    delegate: InputStream,
    private val maxDepth: Int = SafeJson.DEFAULT_MAX_DEPTH,
) : FilterInputStream(delegate) {
    private var depth = 0
    private var inString = false
    private var escaped = false

    override fun read(): Int {
        val b = super.read()
        if (b != -1) inspect(b)
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            for (i in off until off + count) {
                inspect(b[i].toInt() and 0xFF)
            }
        }
        return count
    }

    private fun inspect(byte: Int) {
        if (inString) {
            if (escaped) {
                escaped = false
            } else if (byte == '\\'.code) {
                escaped = true
            } else if (byte == '"'.code) {
                inString = false
            }
        } else {
            when (byte) {
                '"'.code -> inString = true
                '{'.code, '['.code -> {
                    depth++
                    if (depth > maxDepth) throw JsonDepthLimitExceededException(maxDepth)
                }
                '}'.code, ']'.code -> if (depth > 0) depth--
            }
        }
    }
}
