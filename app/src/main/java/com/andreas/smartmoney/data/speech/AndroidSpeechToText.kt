package com.andreas.smartmoney.data.speech

import android.content.Context
import android.content.Intent
import android.os.Build
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import com.andreas.smartmoney.domain.speech.SpeechError
import com.andreas.smartmoney.domain.speech.SpeechToText

/**
 * Pengenal suara Android yang hanya memakai mesin on-device ([SpeechRecognizer.createOnDeviceSpeechRecognizer],
 * API 31+). Pengenal bawaan sistem sengaja tidak dipakai karena bisa mengirim audio ke server (ADR-012).
 * Semua pemanggilan harus dari thread utama.
 */
class AndroidSpeechToText(context: Context) : SpeechToText {
    private val appContext = context.applicationContext
    private var recognizer: SpeechRecognizer? = null

    override fun isAvailable(): Boolean =
        Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && SpeechRecognizer.isOnDeviceRecognitionAvailable(appContext)

    override fun start(listener: SpeechToText.Listener) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || !isAvailable()) {
            listener.onError(SpeechError.UNAVAILABLE)
            return
        }
        cancel()
        val created = SpeechRecognizer.createOnDeviceSpeechRecognizer(appContext)
        recognizer = created
        // Pengenal bisa memanggil onReadyForSpeech SETELAH onError (terlihat di perangkat saat paket bahasa belum
        // ada). Callback susulan diabaikan supaya UI tidak terjebak di "mendengarkan".
        var finished = false
        created.setRecognitionListener(object : RecognitionListener {
            override fun onReadyForSpeech(params: Bundle?) {
                if (!finished) listener.onListening()
            }
            override fun onBeginningOfSpeech() = Unit
            override fun onRmsChanged(rmsdB: Float) = Unit
            override fun onBufferReceived(buffer: ByteArray?) = Unit
            override fun onEndOfSpeech() = Unit
            override fun onEvent(eventType: Int, params: Bundle?) = Unit

            override fun onPartialResults(partialResults: Bundle?) {
                if (!finished) bestText(partialResults)?.let(listener::onPartial)
            }

            override fun onResults(results: Bundle?) {
                if (finished) return
                finished = true
                releaseSoon(created)
                val text = bestText(results)
                if (text == null) listener.onError(SpeechError.NO_SPEECH) else listener.onFinal(text)
            }

            override fun onError(error: Int) {
                if (finished) return
                finished = true
                releaseSoon(created)
                listener.onError(map(error))
            }
        })
        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, LANGUAGE_TAG)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            putExtra(RecognizerIntent.EXTRA_PREFER_OFFLINE, true)
        }
        created.startListening(intent)
    }

    /** Melepas recognizer yang sudah selesai agar koneksi ke layanan suara tidak tertahan. Ditunda keluar dari callback. */
    private fun releaseSoon(target: SpeechRecognizer) {
        Handler(Looper.getMainLooper()).post {
            if (recognizer === target) recognizer = null
            target.destroy()
        }
    }

    override fun stop() {
        recognizer?.stopListening()
    }

    override fun cancel() {
        recognizer?.let {
            it.cancel()
            it.destroy()
        }
        recognizer = null
    }

    override fun release() = cancel()

    private fun bestText(bundle: Bundle?): String? =
        bundle?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull()?.trim()?.takeIf { it.isNotEmpty() }

    private fun map(code: Int): SpeechError = when (code) {
        SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> SpeechError.NO_SPEECH
        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> SpeechError.PERMISSION_DENIED
        SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> SpeechError.BUSY
        SpeechRecognizer.ERROR_LANGUAGE_NOT_SUPPORTED, SpeechRecognizer.ERROR_LANGUAGE_UNAVAILABLE -> SpeechError.LANGUAGE_UNAVAILABLE
        SpeechRecognizer.ERROR_CLIENT -> SpeechError.OTHER
        else -> SpeechError.OTHER
    }

    private companion object {
        const val LANGUAGE_TAG = "id-ID"
    }
}
