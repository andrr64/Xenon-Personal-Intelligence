package com.andreas.smartmoney.data.fx

import com.andreas.smartmoney.domain.model.Currency
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException
import java.math.BigDecimal
import java.time.LocalDate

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
                val json = Json.parseToJsonElement(response.body.string()).jsonObject
                val sourceDate = LocalDate.parse(json["date"]?.jsonPrimitive?.content ?: return@use null)
                val rate = json["rates"]?.jsonObject?.get(Currency.IDR.name)?.jsonPrimitive?.content ?: return@use null
                sourceDate to BigDecimal(rate)
            }
        } catch (e: IOException) {
            null
        } catch (e: IllegalArgumentException) {
            // Tanggal atau angka tidak valid dari penyedia. Diperlakukan seperti gagal dihubungi.
            null
        }
    }

    private companion object {
        const val BASE = "https://api.frankfurter.dev/v1"
    }
}
