package com.andreas.smartmoney.core.result

/**
 * Galat yang aman ditampilkan ke pengguna: tidak memuat detail teknis,
 * PIN, kunci, API key, atau isi catatan keuangan (dokumen 01 §8).
 */
class UserMessageException(message: String) : Exception(message)
