package com.andreas.xenon.data.fx

import com.andreas.xenon.core.json.SafeJson
import com.andreas.xenon.data.net.readUtf8Limited
import com.andreas.xenon.domain.model.Currency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate
import java.time.format.DateTimeParseException

/**
 * Penyedia kurs Frankfurter (kurs referensi ECB, gratis, tanpa kunci). Hanya mengirim pasangan mata uang dan tanggal,
 * tidak ada data pengguna. Mengembalikan null bila gagal; keputusan memakai cache ada di repositori.
 */
class FrankfurterClient(private val http: OkHttpClient) {

    /** Rupiah untuk satu satuan [from] pada [date], beserta tanggal kurs yang dipakai penyedia. */
    suspend fun rateFor(from: Currency, date: LocalDate): Pair<LocalDate, BigDecimal>? = withContext(Dispatchers.IO) {
        val url = "$BASE/$date".toHttpUrl().newBuilder()
            .addQueryParameter("base", from.name)
            .addQueryParameter("symbols", Currency.IDR.name)
            .build()
        val request = Request.Builder().url(url).get().build()
        try {
            http.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use null
                val body = response.body.readUtf8Limited(MAX_RESPONSE_BYTES)
                SafeJson.checkDepth(body)
                val json = Json.parseToJsonElement(body).jsonObject
                val sourceDate = LocalDate.parse(json["date"]?.jsonPrimitive?.content ?: return@use null)
                val rate = json["rates"]?.jsonObject?.get(Currency.IDR.name)?.jsonPrimitive?.content ?: return@use null
                sourceDate to BigDecimal(rate)
            }
        } catch (_: IOException) {
            null
        } catch (_: SerializationException) {
            null
        } catch (_: IllegalStateException) {
            null
        } catch (_: DateTimeParseException) {
            null
        } catch (_: IllegalArgumentException) {
            // Tanggal atau angka tidak valid dari penyedia. Diperlakukan seperti gagal dihubungi.
            null
        }
    }

    private companion object {
        const val BASE = "https://api.frankfurter.dev/v1"
        const val MAX_RESPONSE_BYTES = 64L * 1024L
    }
}
