package com.andreas.smartmoney.domain.speech

/**
 * Pengenal suara. Implementasinya wajib berjalan di perangkat (ADR-012): audio dan transkrip
 * keuangan tidak boleh dikirim ke layanan cloud. Bila tidak tersedia, [isAvailable] false dan
 * pengguna tetap bisa mengetik perintah.
 */
interface SpeechToText {
    /** True bila pengenal on-device untuk Bahasa Indonesia bisa dipakai. */
    fun isAvailable(): Boolean

    /** Mulai mendengarkan. Hasil dikirim ke [listener] di thread utama. Izin mikrofon harus sudah diberikan. */
    fun start(listener: Listener)

    /** Berhenti mendengarkan dan meminta hasil akhir. */
    fun stop()

    /** Membatalkan tanpa hasil. */
    fun cancel()

    /** Melepas sumber daya. Setelah ini objek tidak dipakai lagi. */
    fun release()

    interface Listener {
        fun onListening()
        fun onPartial(text: String)
        fun onFinal(text: String)
        fun onError(error: SpeechError)
    }
}

enum class SpeechError {
    /** Tidak ada ucapan yang dikenali atau waktu habis. */
    NO_SPEECH,
    PERMISSION_DENIED,
    BUSY,

    /** Paket bahasa Indonesia belum terpasang untuk pengenal on-device. */
    LANGUAGE_UNAVAILABLE,
    UNAVAILABLE,
    OTHER,
}
