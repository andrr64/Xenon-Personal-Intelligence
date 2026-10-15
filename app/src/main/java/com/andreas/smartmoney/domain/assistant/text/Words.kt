package com.andreas.smartmoney.domain.assistant.text

/** Alat teks kecil untuk pencocokan aturan. */
object Words {
    private val separators = Regex("""[^\p{L}\p{Nd}]+""")

    /** Huruf kecil, tanpa tanda baca, kata dipisah satu spasi. */
    fun words(text: String): List<String> = text.lowercase().split(separators).filter { it.isNotEmpty() }

    fun normalize(text: String): String = words(text).joinToString(" ")

    /** Indeks awal urutan [needle] di dalam [haystack], atau -1. */
    fun indexOfSequence(haystack: List<String>, needle: List<String>): Int {
        if (needle.isEmpty() || needle.size > haystack.size) return -1
        for (i in 0..haystack.size - needle.size) {
            if (needle.indices.all { haystack[i + it] == needle[it] }) return i
        }
        return -1
    }

    /** Item dengan nama terpanjang yang disebut utuh (per kata) di [textWords]. */
    fun <T> longestMention(textWords: List<String>, items: List<T>, nameOf: (T) -> String): T? =
        items.filter { indexOfSequence(textWords, words(nameOf(it))) >= 0 }
            .maxByOrNull { words(nameOf(it)).joinToString(" ").length }

    fun containsAny(textWords: List<String>, keywords: Set<String>): Boolean = textWords.any { it in keywords }
}
