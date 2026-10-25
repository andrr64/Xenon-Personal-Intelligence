package com.andreas.smartmoney.data.ai

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.domain.model.AiProviderId
import kotlinx.serialization.json.addJsonObject
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException

/** Format OpenAI-compatible: OpenAI, OpenRouter, dan kustom. */
class OpenAiCompatibleAdapter(
    private val http: OkHttpClient,
    private val useMaxCompletionTokens: Boolean,
    private val clock: () -> Long,
) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({
            Request.Builder().url("$baseUrl/models").header("Authorization", "Bearer $apiKey").get().build()
        }, http, clock).parse { body ->
            json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }
        }

    override suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit> {
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject { put("role", "user"); put("content", TEST_PROMPT) }
            }
            if (useMaxCompletionTokens) put("max_completion_tokens", 8) else put("max_tokens", 8)
        }.toString()
        return RawCall({
            Request.Builder()
                .url("$baseUrl/chat/completions")
                .header("Authorization", "Bearer $apiKey")
                .post(body.toRequestBody(jsonMedia))
                .build()
        }, http, clock).parse { }
    }

    override suspend fun complete(
        apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int,
    ): AiCallResult<String> {
        val body = buildJsonObject {
            put("model", model)
            putJsonArray("messages") {
                addJsonObject { put("role", "system"); put("content", system) }
                addJsonObject { put("role", "user"); put("content", user) }
            }
            if (useMaxCompletionTokens) put("max_completion_tokens", maxTokens) else put("max_tokens", maxTokens)
        }.toString()
        return RawCall({
            Request.Builder()
                .url("$baseUrl/chat/completions")
                .header("Authorization", "Bearer $apiKey")
                .post(body.toRequestBody(jsonMedia))
                .build()
        }, http, clock).parse { raw ->
            json.parseToJsonElement(raw).jsonObject["choices"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("message")?.jsonObject?.get("content")?.jsonPrimitive?.content.orEmpty()
        }
    }
}

/** Format Anthropic Messages API. */
class AnthropicAdapter(private val http: OkHttpClient, private val clock: () -> Long) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({
            Request.Builder().url("$baseUrl/v1/models")
                .header("x-api-key", apiKey).header("anthropic-version", ANTHROPIC_VERSION).get().build()
        }, http, clock).parse { body ->
            json.parseToJsonElement(body).jsonObject["data"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["id"]?.jsonPrimitive?.content }
        }

    override suspend fun ping(apiKey: String, baseUrl: String, model: String): AiCallResult<Unit> {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", 8)
            putJsonArray("messages") {
                addJsonObject { put("role", "user"); put("content", TEST_PROMPT) }
            }
        }.toString()
        return RawCall({
            Request.Builder().url("$baseUrl/v1/messages")
                .header("x-api-key", apiKey).header("anthropic-version", ANTHROPIC_VERSION)
                .post(body.toRequestBody(jsonMedia)).build()
        }, http, clock).parse { }
    }

    override suspend fun complete(
        apiKey: String, baseUrl: String, model: String, system: String, user: String, maxTokens: Int,
    ): AiCallResult<String> {
        val body = buildJsonObject {
            put("model", model)
            put("max_tokens", maxTokens)
            put("system", system)
            putJsonArray("messages") {
                addJsonObject { put("role", "user"); put("content", user) }
            }
        }.toString()
        return RawCall({
            Request.Builder().url("$baseUrl/v1/messages")
                .header("x-api-key", apiKey).header("anthropic-version", ANTHROPIC_VERSION)
                .post(body.toRequestBody(jsonMedia)).build()
        }, http, clock).parse { raw ->
            json.parseToJsonElement(raw).jsonObject["content"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                .joinToString("")
        }
    }

    private companion object {
        const val ANTHROPIC_VERSION = "2023-06-01"
    }
}

/** Format Google Gemini (generateContent). Kunci dikirim lewat header, bukan query. */
class GeminiAdapter(private val http: OkHttpClient, private val clock: () -> Long) : AiAdapter {
    override suspend fun listModels(apiKey: String, baseUrl: String): AiCallResult<List<String>> =
        RawCall({
            Request.Builder().url("$baseUrl/v1beta/models").header("x-goog-api-key", apiKey).get().build()
        }, http, clock).parse { body ->
            json.parseToJsonElement(body).jsonObject["models"]?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["name"]?.jsonPrimitive?.content?.removePrefix("models/") }
        }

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
            Request.Builder().url("$baseUrl/v1beta/models/$model:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(body.toRequestBody(jsonMedia)).build()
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
            Request.Builder().url("$baseUrl/v1beta/models/$model:generateContent")
                .header("x-goog-api-key", apiKey)
                .post(body.toRequestBody(jsonMedia)).build()
        }, http, clock).parse { raw ->
            json.parseToJsonElement(raw).jsonObject["candidates"]?.jsonArray?.firstOrNull()
                ?.jsonObject?.get("content")?.jsonObject?.get("parts")?.jsonArray.orEmpty()
                .mapNotNull { it.jsonObject["text"]?.jsonPrimitive?.content }
                .joinToString("")
        }
    }
}

/** Satu panggilan HTTP yang hasilnya sudah dibungkus AiCallResult. */
internal class RawCall(
    private val build: () -> Request,
    private val http: OkHttpClient,
    private val clock: () -> Long,
) {
    suspend fun <T> parse(transform: (String) -> T): AiCallResult<T> {
        val started = clock()
        return try {
            val request = build()
            val (status, body, retryAfter) = http.send(request)
            val latency = clock() - started
            if (status in 200..299) {
                AiCallResult.Ok(transform(body), latency)
            } else {
                AiCallResult.Failed(ErrorClassifier.fromHttp(status, body, retryAfter, clock()))
            }
        } catch (e: IOException) {
            AiCallResult.Failed(ErrorClassifier.network())
        } catch (e: IllegalArgumentException) {
            AiCallResult.Failed(AiFailure(AiErrorKind.CLIENT_ERROR, null, null, userMsg(MsgKey.AI_ADDRESS_INVALID)))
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
