package com.andreas.xenon.core.validation

/** Memastikan teks setelah di-trim tidak melebihi [max] karakter (dan tidak kosong kecuali [allowEmpty]). */
fun isValidText(text: String, max: Int, allowEmpty: Boolean = false): Boolean {
    val trimmed = text.trim()
    return (allowEmpty || trimmed.isNotEmpty()) && trimmed.length <= max
}

/** Parsing nama enum yang aman tanpa melempar exception bila nilai tak dikenal. */
inline fun <reified E : Enum<E>> enumValueOrNull(name: String): E? =
    runCatching { enumValueOf<E>(name) }.getOrNull()

/** True bila seluruh elemen koleksi unik. */
fun <T> Collection<T>.allUnique(): Boolean = toSet().size == size
