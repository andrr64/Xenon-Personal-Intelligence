package com.andreas.smartmoney.domain.usecase

/** Aturan versi pembaruan: membandingkan nomor versi dan membaca tag rilis. Murni, tanpa Android. */
object UpdateRules {
    /** Versi dari tag rilis, mis. "v1.4.0" menjadi "1.4.0". */
    fun versionOf(tag: String): String = tag.trim().removePrefix("v")

    /**
     * Apakah [remote] lebih baru dari [installed]. Dibandingkan per angka, jadi 1.10.0 lebih baru dari 1.9.0.
     * Versi yang tidak bisa dibaca dianggap tidak lebih baru, supaya tidak menawarkan pembaruan yang keliru.
     */
    fun isNewer(remote: String, installed: String): Boolean {
        val r = parts(remote) ?: return false
        val i = parts(installed) ?: return false
        for (k in 0 until maxOf(r.size, i.size)) {
            val a = r.getOrElse(k) { 0 }
            val b = i.getOrElse(k) { 0 }
            if (a != b) return a > b
        }
        return false
    }

    private fun parts(version: String): List<Int>? =
        versionOf(version).split('.').map { it.toIntOrNull() ?: return null }
}
