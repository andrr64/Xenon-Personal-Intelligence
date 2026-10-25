package com.andreas.smartmoney.core.ui.labels

import com.andreas.smartmoney.R
import com.andreas.smartmoney.domain.speech.SpeechError

/** Teks galat pengenal suara. Dipakai juga oleh form transaksi. */
internal fun SpeechError.messageRes(): Int = when (this) {
    SpeechError.NO_SPEECH -> R.string.voice_error_no_speech
    SpeechError.BUSY -> R.string.voice_error_busy
    SpeechError.LANGUAGE_UNAVAILABLE -> R.string.voice_error_language
    SpeechError.UNAVAILABLE -> R.string.voice_unavailable
    SpeechError.PERMISSION_DENIED, SpeechError.OTHER -> R.string.voice_error_other
}
