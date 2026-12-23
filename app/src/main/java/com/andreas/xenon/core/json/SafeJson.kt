package com.andreas.xenon.core.json

import java.io.FilterInputStream
import java.io.IOException
import java.io.InputStream
import kotlinx.serialization.json.Json

/** Dilempar saat kedalaman bersarang JSON melebihi batas aman (mitigasi CVE-2026-135271 / stack exhaustion). */
class JsonDepthLimitExceededException(maxDepth: Int) : IOException("Kedalaman JSON melebihi batas $maxDepth")

/** Pelacak state kurung JSON bersama untuk pemindaian string maupun streaming UTF-8. */
private class JsonDepthTracker(private val maxDepth: Int) {
    private var depth = 0
    private var inString = false
    private var escaped = false

    fun feed(code: Int) {
        if (inString) {
            if (escaped) {
                escaped = false
            } else if (code == '\\'.code) {
                escaped = true
            } else if (code == '"'.code) {
                inString = false
            }
        } else {
            when (code) {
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

/**
 * Pengaman ringan terhadap JSON bersarang terlalu dalam sebelum diserahkan ke parser rekursif kotlinx.serialization.
 * Mengabaikan kurung di dalam string JSON (termasuk urutan escape `\"` dan `\\`).
 */
object SafeJson {
    const val DEFAULT_MAX_DEPTH = 32

    /** Instance JSON bersama yang mengabaikan field tak dikenal. */
    val LenientJson: Json = Json { ignoreUnknownKeys = true }

    fun checkDepth(raw: CharSequence, maxDepth: Int = DEFAULT_MAX_DEPTH) {
        val tracker = JsonDepthTracker(maxDepth)
        for (i in 0 until raw.length) {
            tracker.feed(raw[i].code)
        }
    }
}

/**
 * Pembungkus [InputStream] UTF-8 yang memantau kedalaman bersarang JSON secara streaming tanpa menyalin isi berkas.
 * Byte non-ASCII (>= 0x80) hanya muncul di dalam string atau komentar tidak sah, sehingga pemindaian ASCII aman untuk UTF-8.
 */
class DepthLimitingInputStream(
    delegate: InputStream,
    maxDepth: Int = SafeJson.DEFAULT_MAX_DEPTH,
) : FilterInputStream(delegate) {
    private val tracker = JsonDepthTracker(maxDepth)

    override fun read(): Int {
        val b = super.read()
        if (b != -1) tracker.feed(b)
        return b
    }

    override fun read(b: ByteArray, off: Int, len: Int): Int {
        val count = super.read(b, off, len)
        if (count > 0) {
            for (i in off until off + count) {
                tracker.feed(b[i].toInt() and 0xFF)
            }
        }
        return count
    }
}
