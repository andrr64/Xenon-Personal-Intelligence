package com.andreas.xenon.core.result

/**
 * Pesan untuk pengguna dalam bentuk kunci dan argumen, bukan teks. Kalimat Bahasa Indonesia ada di
 * res/values/strings.xml, dan dipetakan ke resource di lapisan UI (core/ui/text). Dengan begitu domain
 * dan data tidak memuat kalimat untuk pengguna (dokumen 01 §8).
 */
data class UserMsg(val key: MsgKey, val args: List<Any> = emptyList())

fun userMsg(key: MsgKey, vararg args: Any): UserMsg = UserMsg(key, args.toList())

/** Galat bisnis yang aman ditampilkan. Pesan Exception hanya berisi nama kunci, bukan kalimat. */
class UserMessageException(val msg: UserMsg) : Exception(msg.key.name)

fun failMsg(key: MsgKey, vararg args: Any): Nothing = throw UserMessageException(userMsg(key, *args))

fun requireMsg(condition: Boolean, key: MsgKey, vararg args: Any) {
    if (!condition) failMsg(key, *args)
}

fun <T> T?.orFailMsg(key: MsgKey, vararg args: Any): T = this ?: failMsg(key, *args)

fun UserMsg?.throwIfPresent() {
    if (this != null) throw UserMessageException(this)
}
