package com.andreas.xenon.data.ai

import com.andreas.xenon.core.json.SafeJson
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMsg
import com.andreas.xenon.core.result.orFailMsg
import com.andreas.xenon.core.result.requireMsg
import com.andreas.xenon.core.result.userMsg
import com.andreas.xenon.data.net.readUtf8Limited
import com.andreas.xenon.domain.model.AiProviderId
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.Dns
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.net.InetAddress
import java.net.UnknownHostException
import java.time.ZonedDateTime
import java.time.format.DateTimeFormatter

enum class AiErrorKind { RATE_LIMITED, QUOTA_EXHAUSTED, AUTH_INVALID, TRANSIENT, MODEL_NOT_FOUND, NETWORK, CLIENT_ERROR }

/** Galat yang sudah diseragamkan. Pesan aman: tidak memuat API key atau isi respons. */
data class AiFailure(
    val kind: AiErrorKind,
    val httpStatus: Int?,
    val retryAfterMillis: Long?,
    val message: UserMsg,
)

sealed interface AiCallResult<out T> {
    data class Ok<T>(val value: T, val latencyMs: Long) : AiCallResult<T>
    data class Failed(val failure: AiFailure) : AiCallResult<Nothing>
}

/** Kontrak satu format API. Adapter tidak melakukan retry; kebijakan ada di FailoverExecutor. */
interface AiAdapter {
    suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>>
    suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit>

    /** Satu giliran tanya-jawab. Mengembalikan teks jawaban model. Tanpa retry (kebijakan ada di failover). */
    suspend fun complete(apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int): AiCallResult<String>
}

/** Alamat dasar resmi tiap penyedia. Detail jaringan, jadi milik lapisan data. */
object ProviderEndpoints {
    fun defaultBaseUrl(provider: AiProviderId): String? = when (provider) {
        AiProviderId.OPENAI -> "https://api.openai.com/v1"
        AiProviderId.GEMINI -> "https://generativelanguage.googleapis.com"
        AiProviderId.CLAUDE -> "https://api.anthropic.com"
        AiProviderId.OPENROUTER -> "https://openrouter.ai/api/v1"
        AiProviderId.CUSTOM_OPENAI -> null
    }
}

/** Validasi base URL (dokumen 05 §5): hanya https, tanpa userinfo, query, atau fragment. */
object UrlRules {
    private const val MAX_LENGTH = 200

    fun normalize(raw: String?): String? {
        val trimmed = raw?.trim().orEmpty()
        if (trimmed.isEmpty()) return null
        requireMsg(trimmed.length <= MAX_LENGTH, MsgKey.AI_BASE_URL_TOO_LONG, MAX_LENGTH)
        val url = trimmed.toHttpUrlOrNull().orFailMsg(MsgKey.AI_BASE_URL_INVALID)
        requireMsg(url.scheme == "https", MsgKey.AI_BASE_URL_NOT_HTTPS)
        requireMsg(url.username.isEmpty() && url.password.isEmpty(), MsgKey.AI_BASE_URL_HAS_USERINFO)
        requireMsg(url.query == null && url.fragment == null, MsgKey.AI_BASE_URL_HAS_QUERY)
        requireMsg(!isDisallowedHost(url.host), MsgKey.AI_BASE_URL_INVALID)
        return trimmed.trimEnd('/')
    }

    /** Menolak host lokal, loopback, private RFC-1918, link-local/metadata, dan ULA IPv6 (mitigasi SSRF). */
    private fun isDisallowedHost(rawHost: String): Boolean {
        val host = rawHost.lowercase().trimEnd('.')
        if (host.isEmpty() || host == "localhost" || host.endsWith(".localhost") || host.endsWith(".local")) {
            return true
        }
        val literal = parseIpLiteralOrNull(host) ?: return false
        return isDisallowedAddress(literal)
    }

    /** Memeriksa apakah [address] termasuk alamat non-publik (loopback, RFC-1918, link-local, CGNAT, ULA, multicast). */
    internal fun isDisallowedAddress(address: InetAddress): Boolean {
        if (address.isAnyLocalAddress || address.isLoopbackAddress || address.isLinkLocalAddress ||
            address.isSiteLocalAddress || address.isMulticastAddress
        ) {
            return true
        }
        val bytes = address.address
        // IPv6 ULA (fc00::/7)
        if (bytes.size == 16 && (bytes[0].toInt() and 0xFE) == 0xFC) return true
        // IPv4 CGNAT (100.64.0.0/10) dan IPv4 benchmark/reserved (0.0.0.0/8, 240.0.0.0/4)
        if (bytes.size == 4) {
            val b0 = bytes[0].toInt() and 0xFF
            val b1 = bytes[1].toInt() and 0xFF
            if (b0 == 0 || b0 >= 240 || (b0 == 100 && (b1 and 0xC0) == 64)) return true
        }
        return false
    }

    /** Resolver DNS khusus client AI untuk mencegah DNS rebinding / hostname yang mengarah ke IP privat atau lokal. */
    class PublicOnlyDns(private val delegate: Dns = Dns.SYSTEM) : Dns {
        override fun lookup(hostname: String): List<InetAddress> {
            val normalized = hostname.lowercase().trimEnd('.')
            if (normalized.isEmpty() || normalized == "localhost" ||
                normalized.endsWith(".localhost") || normalized.endsWith(".local")
            ) {
                throw UnknownHostException("Host lokal tidak diizinkan")
            }
            val addresses = delegate.lookup(hostname)
            if (addresses.isEmpty() || addresses.any(::isDisallowedAddress)) {
                throw UnknownHostException("Alamat tujuan tidak diizinkan")
            }
            return addresses
        }
    }

    /** Mem-parse literal IPv4/IPv6 tanpa melakukan DNS lookup jaringan. */
    private fun parseIpLiteralOrNull(host: String): InetAddress? {
        val stripped = host.removePrefix("[").removeSuffix("]")
        val isIpv4 = stripped.all { it in '0'..'9' || it == '.' } && stripped.contains('.')
        val isIpv6 = stripped.contains(':') && stripped.all { it in '0'..'9' || it in 'a'..'f' || it == ':' || it == '.' }
        if (!isIpv4 && !isIpv6) return null
        return runCatching { InetAddress.getByName(stripped) }.getOrNull()
    }
}

/** Klasifikasi respons HTTP ke jenis error (dokumen 05 §6). */
object ErrorClassifier {
    fun fromHttp(status: Int, body: String, retryAfterHeader: String?, nowMillis: Long): AiFailure {
        val lowered = body.lowercase()
        val quotaWords = listOf("insufficient_quota", "quota", "billing", "credit", "saldo")
        return when {
            status == 401 || status == 403 -> AiFailure(
                AiErrorKind.AUTH_INVALID, status, null, userMsg(MsgKey.AI_KEY_REJECTED, status),
            )
            status == 402 -> AiFailure(AiErrorKind.QUOTA_EXHAUSTED, status, null, userMsg(MsgKey.AI_QUOTA_EXHAUSTED))
            status == 404 -> AiFailure(
                AiErrorKind.MODEL_NOT_FOUND, status, null, userMsg(MsgKey.AI_MODEL_NOT_FOUND),
            )
            status == 429 && quotaWords.any { lowered.contains(it) } -> AiFailure(
                AiErrorKind.QUOTA_EXHAUSTED, status, null, userMsg(MsgKey.AI_QUOTA_EXHAUSTED),
            )
            status == 429 -> {
                val retryAfter = parseRetryAfter(retryAfterHeader, nowMillis)
                AiFailure(AiErrorKind.RATE_LIMITED, status, retryAfter, userMsg(MsgKey.AI_RATE_LIMITED))
            }
            status == 408 || status in 500..599 -> AiFailure(
                AiErrorKind.TRANSIENT, status, null, userMsg(MsgKey.AI_TRANSIENT),
            )
            else -> AiFailure(AiErrorKind.CLIENT_ERROR, status, null, userMsg(MsgKey.AI_CLIENT_ERROR, status))
        }
    }

    fun network(): AiFailure = AiFailure(AiErrorKind.NETWORK, null, null, userMsg(MsgKey.AI_NETWORK))

    /** Retry-After bisa berupa detik atau tanggal HTTP (RFC 1123). */
    fun parseRetryAfter(header: String?, nowMillis: Long): Long? {
        val value = header?.trim().orEmpty()
        if (value.isEmpty()) return null
        value.toLongOrNull()?.let { return it * 1000L }
        return runCatching {
            ZonedDateTime.parse(value, DateTimeFormatter.RFC_1123_DATE_TIME).toInstant().toEpochMilli() - nowMillis
        }.getOrNull()?.coerceAtLeast(0L)
    }
}

internal const val MAX_AI_RESPONSE_BYTES = 2L * 1024L * 1024L

/** Mengirim permintaan di thread IO dengan batas ukuran respons. Mengembalikan status, badan, dan Retry-After. */
internal suspend fun OkHttpClient.send(request: Request): Triple<Int, String, String?> = withContext(Dispatchers.IO) {
    newCall(request).execute().use { response ->
        val body = response.body?.readUtf8Limited(MAX_AI_RESPONSE_BYTES).orEmpty()
        Triple(response.code, body, response.header("Retry-After"))
    }
}

internal val jsonMedia = "application/json; charset=utf-8".toMediaType()
internal val json = SafeJson.LenientJson
internal const val TEST_PROMPT = "Balas: OK"

private fun buildJsonRequest(
    url: String,
    body: String?,
    vararg headers: Pair<String, String>,
): Request = Request.Builder().url(url).apply {
    for ((name, value) in headers) header(name, value)
    if (body == null) get() else post(body.toRequestBody(jsonMedia))
}.build()

private fun parseModelIds(raw: String, arrayKey: String = "data", idKey: String = "id"): List<String> =
    json.parseToJsonElement(raw).jsonObject[arrayKey]?.jsonArray.orEmpty()
        .mapNotNull { it.jsonObject[idKey]?.jsonPrimitive?.content }

/** Format OpenAI-compatible: OpenAI, OpenRouter, dan kustom. */
class OpenAiCompatibleAdapter(
    private val http: OkHttpClient,
    private val useMaxCompletionTokens: Boolean,
    private val clock: () -> Long,
) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({ buildJsonRequest("$baseUrl/models", null, "Authorization" to "Bearer $apiKey") }, http, clock)
            .parse { parseModelIds(it) }

    override suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit> =
        postCompletion(apiKey, baseUrl, buildBody(model, system = null, user = TEST_PROMPT, maxTokens = 8)) { }

    override suspend fun complete(
        apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int,
    ): AiCallResult<String> = postCompletion(apiKey, baseUrl, buildBody(model, system, user, maxTokens)) { raw ->
        json.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray?.firstOrNull()
            ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
    }

    private fun buildBody(model: String, system: String?, user: String, maxTokens: Int): String = buildJsonObject {
        put("model", model)
        putJsonArray("messages") {
            if (system != null) addJsonObject { put("role", "system"); put("content", system) }
            addJsonObject { put("role", "user"); put("content", user) }
        }
        put(if (useMaxCompletionTokens) "max_completion_tokens" else "max_tokens", maxTokens)
    }.toString()

    private suspend fun <T> postCompletion(
        apiKey: String,
        baseUrl: String,
        body: String,
        transform: (String) -> T,
    ): AiCallResult<T> = RawCall(
        { buildJsonRequest("$baseUrl/chat/completions", body, "Authorization" to "Bearer $apiKey") },
        http,
        clock,
    ).parse(transform)
}

/** Format Anthropic Messages API. */
class AnthropicAdapter(private val http: OkHttpClient, private val clock: () -> Long) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({ request(apiKey, "$baseUrl/v1/models", null) }, http, clock)
            .parse { parseModelIds(it) }

    override suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit> =
        RawCall({ request(apiKey, "$baseUrl/v1/messages", buildBody(model, system = null, user = TEST_PROMPT, maxTokens = 8)) }, http, clock)
            .parse { }

    override suspend fun complete(
        apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int,
    ): AiCallResult<String> =
        RawCall({ request(apiKey, "$baseUrl/v1/messages", buildBody(model, system, user, maxTokens)) }, http, clock)
            .parse { raw ->
                json.parseToJsonElement(raw).jsonObject["content"]?.jsonArray.orEmpty()
                    .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                    .joinToString("")
            }

    private fun buildBody(model: String, system: String?, user: String, maxTokens: Int): String = buildJsonObject {
        put("model", model)
        put("max_tokens", maxTokens)
        if (system != null) put("system", system)
        putJsonArray("messages") {
            addJsonObject { put("role", "user"); put("content", user) }
        }
    }.toString()

    private fun request(apiKey: String, url: String, body: String?): Request =
        buildJsonRequest(url, body, "x-api-key" to apiKey, "anthropic-version" to ANTHROPIC_VERSION)

    private companion object {
        const val ANTHROPIC_VERSION = "2023-06-01"
    }
}

/** Format Google Gemini (generateContent). Kunci dikirim lewat header, bukan query. */
class GeminiAdapter(private val http: OkHttpClient, private val clock: () -> Long) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({ buildJsonRequest("$baseUrl/v1beta/models", null, "x-goog-api-key" to apiKey) }, http, clock)
            .parse { raw -> parseModelIds(raw, arrayKey = "models", idKey = "name").map { it.removePrefix("models/") } }

    override suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit> {
        val body = buildJsonObject {
            putJsonArray("contents") {
                addJsonObject {
                    putJsonArray("parts") { addJsonObject { put("text", TEST_PROMPT) } }
                }
            }
            putJsonObject("generationConfig") { put("maxOutputTokens", 8) }
        }.toString()
        return RawCall({
            buildJsonRequest(geminiGenerateUrl(baseUrl, model), body, "x-goog-api-key" to apiKey)
        }, http, clock).parse { }
    }

    override suspend fun complete(
        apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int,
    ): AiCallResult<String> {
        val body = buildJsonObject {
            putJsonObject("systemInstruction") {
                putJsonArray("parts") { addJsonObject { put("text", system) } }
            }
            putJsonArray("contents") {
                addJsonObject {
                    put("role", "user")
                    putJsonArray("parts") { addJsonObject { put("text", user) } }
                }
            }
            putJsonObject("generationConfig") {
                put("maxOutputTokens", maxTokens)
                put("responseMimeType", "application/json")
            }
        }.toString()
        return RawCall({
            buildJsonRequest(geminiGenerateUrl(baseUrl, model), body, "x-goog-api-key" to apiKey)
        }, http, clock).parse { raw ->
            json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                .joinToString("")
        }
    }

    private fun geminiGenerateUrl(baseUrl: String, model: String): String {
        require(model.isNotBlank() && !model.contains("..") && model.none { it in "/\\?#\r\n" || it.isISOControl() }) {
            "Nama model tidak sah"
        }
        return baseUrl.toHttpUrl().newBuilder()
            .addPathSegments("v1beta/models")
            .addPathSegment("$model:generateContent")
            .build()
            .toString()
    }
}

/** Satu panggilan HTTP yang hasilnya sudah dibungkus AiCallResult. */
private class RawCall(
    private val build: () -> Request,
    private val http: OkHttpClient,
    private val clock: () -> Long,
) {
    suspend fun <T> parse(transform: (String) -> T): AiCallResult<T> {
        val started = clock()
        val request = try {
            build()
        } catch (_: IllegalArgumentException) {
            return AiCallResult.Failed(AiFailure(AiErrorKind.CLIENT_ERROR, null, null, userMsg(MsgKey.AI_ADDRESS_INVALID)))
        }
        return try {
            val (status, body, retryAfter) = http.send(request)
            val latency = clock() - started
            if (status in 200..299) {
                SafeJson.checkDepth(body)
                AiCallResult.Ok(transform(body), latency)
            } else {
                AiCallResult.Failed(ErrorClassifier.fromHttp(status, body, retryAfter, clock()))
            }
        } catch (_: IOException) {
            AiCallResult.Failed(ErrorClassifier.network())
        } catch (_: SerializationException) {
            AiCallResult.Failed(AiFailure(AiErrorKind.TRANSIENT, null, null, userMsg(MsgKey.AI_TRANSIENT)))
        } catch (_: IllegalStateException) {
            AiCallResult.Failed(AiFailure(AiErrorKind.TRANSIENT, null, null, userMsg(MsgKey.AI_TRANSIENT)))
        } catch (_: IllegalArgumentException) {
            AiCallResult.Failed(AiFailure(AiErrorKind.TRANSIENT, null, null, userMsg(MsgKey.AI_TRANSIENT)))
        }
    }
}

object AdapterFactory {
    fun forProvider(provider: AiProviderId, http: OkHttpClient, clock: () -> Long): AiAdapter = when (provider) {
        AiProviderId.OPENAI -> OpenAiCompatibleAdapter(http, useMaxCompletionTokens = true, clock = clock)
        AiProviderId.OPENROUTER, AiProviderId.CUSTOM_OPENAI ->
            OpenAiCompatibleAdapter(http, useMaxCompletionTokens = false, clock = clock)
        AiProviderId.CLAUDE -> AnthropicAdapter(http, clock)
        AiProviderId.GEMINI -> GeminiAdapter(http, clock)
    }
}
