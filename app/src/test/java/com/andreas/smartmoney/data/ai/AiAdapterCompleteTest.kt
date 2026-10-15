package com.andreas.smartmoney.data.ai

import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class AiAdapterCompleteTest {
    private lateinit var server: MockWebServer
    private val http = OkHttpClient()
    private val clock = { System.currentTimeMillis() }
    private lateinit var base: String

    @Before
    fun setUp() {
        server = MockWebServer().also { it.start() }
        base = server.url("/").toString().trimEnd('/')
    }

    @After
    fun tearDown() = server.shutdown()

    private fun ok(adapter: AiAdapter, model: String = "m"): String {
        val result = runBlocking { adapter.complete("RAHASIA", base, model, "SISTEM", "PENGGUNA", 256) }
        return (result as AiCallResult.Ok).value
    }

    @Test
    fun openai_format() {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"role":"assistant","content":"{\"tool\":null}"}}]}"""))
        assertEquals("""{"tool":null}""", ok(OpenAiCompatibleAdapter(http, useMaxCompletionTokens = true, clock = clock), "gpt"))
        val request = server.takeRequest()
        assertEquals("/chat/completions", request.path)
        assertEquals("Bearer RAHASIA", request.getHeader("Authorization"))
        val body = kotlinx.serialization.json.Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("gpt", body["model"]!!.jsonPrimitive.content)
        assertEquals(256, body["max_completion_tokens"]!!.jsonPrimitive.content.toInt())
        val messages = body["messages"]!!.jsonArray
        assertEquals("system", messages[0].jsonObject["role"]!!.jsonPrimitive.content)
        assertEquals("SISTEM", messages[0].jsonObject["content"]!!.jsonPrimitive.content)
        assertEquals("PENGGUNA", messages[1].jsonObject["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun openai_compatible_non_openai_uses_max_tokens() {
        server.enqueue(MockResponse().setBody("""{"choices":[{"message":{"content":"x"}}]}"""))
        ok(OpenAiCompatibleAdapter(http, useMaxCompletionTokens = false, clock = clock))
        val body = server.takeRequest().body.readUtf8()
        assertTrue(body.contains("\"max_tokens\":256") && !body.contains("max_completion_tokens"))
    }

    @Test
    fun anthropic_format() {
        server.enqueue(MockResponse().setBody("""{"content":[{"type":"text","text":"ha"},{"type":"text","text":"lo"}]}"""))
        assertEquals("halo", ok(AnthropicAdapter(http, clock), "claude"))
        val request = server.takeRequest()
        assertEquals("/v1/messages", request.path)
        assertEquals("RAHASIA", request.getHeader("x-api-key"))
        assertEquals("2023-06-01", request.getHeader("anthropic-version"))
        val body = kotlinx.serialization.json.Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("SISTEM", body["system"]!!.jsonPrimitive.content)
        assertEquals(256, body["max_tokens"]!!.jsonPrimitive.content.toInt())
        assertEquals("PENGGUNA", body["messages"]!!.jsonArray[0].jsonObject["content"]!!.jsonPrimitive.content)
    }

    @Test
    fun gemini_format_keeps_the_key_out_of_the_url() {
        server.enqueue(MockResponse().setBody("""{"candidates":[{"content":{"parts":[{"text":"{\"tool\":null}"}]}}]}"""))
        assertEquals("""{"tool":null}""", ok(GeminiAdapter(http, clock), "gemini-x"))
        val request = server.takeRequest()
        assertEquals("/v1beta/models/gemini-x:generateContent", request.path)
        assertFalse(request.path!!.contains("RAHASIA"))
        assertEquals("RAHASIA", request.getHeader("x-goog-api-key"))
        val body = kotlinx.serialization.json.Json.parseToJsonElement(request.body.readUtf8()).jsonObject
        assertEquals("application/json", body["generationConfig"]!!.jsonObject["responseMimeType"]!!.jsonPrimitive.content)
        assertEquals(
            "SISTEM",
            body["systemInstruction"]!!.jsonObject["parts"]!!.jsonArray[0].jsonObject["text"]!!.jsonPrimitive.content,
        )
    }

    @Test
    fun http_errors_are_classified_and_never_echo_the_key() {
        server.enqueue(MockResponse().setResponseCode(429).setBody("rate limit RAHASIA"))
        val result = runBlocking {
            OpenAiCompatibleAdapter(http, true, clock).complete("RAHASIA", base, "m", "s", "u", 16)
        } as AiCallResult.Failed
        assertEquals(AiErrorKind.RATE_LIMITED, result.failure.kind)
        assertFalse(result.failure.toString().contains("RAHASIA"))
    }
}
