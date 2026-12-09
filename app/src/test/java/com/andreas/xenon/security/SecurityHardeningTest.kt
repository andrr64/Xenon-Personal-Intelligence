package com.andreas.xenon.security

import com.andreas.xenon.core.json.DepthLimitingInputStream
import com.andreas.xenon.core.json.JsonDepthLimitExceededException
import com.andreas.xenon.core.json.SafeJson
import com.andreas.xenon.core.result.MsgKey
import com.andreas.xenon.core.result.UserMessageException
import com.andreas.xenon.data.ai.AiCallResult
import com.andreas.xenon.data.ai.AiErrorKind
import com.andreas.xenon.data.ai.GeminiAdapter
import com.andreas.xenon.data.ai.OpenAiCompatibleAdapter
import com.andreas.xenon.data.ai.UrlRules
import com.andreas.xenon.data.backup.BackupCodec
import com.andreas.xenon.data.update.GitHubReleaseClient
import com.andreas.xenon.domain.usecase.DebtJsonImport
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.IOException

class SecurityHardeningTest {

    @Test
    fun `SafeJson menolak JSON bersarang melebihi batas dan mengabaikan kurung dalam string`() {
        val deep = "[".repeat(40) + "0" + "]".repeat(40)
        assertThrows(JsonDepthLimitExceededException::class.java) { SafeJson.checkDepth(deep, maxDepth = 32) }

        val bracketsInString = """{"note":"${"[".repeat(60)}\"quoted\"${"]".repeat(60)}"}"""
        SafeJson.checkDepth(bracketsInString, maxDepth = 4)

        val stream = DepthLimitingInputStream(ByteArrayInputStream(deep.toByteArray()), maxDepth = 32)
        assertThrows(JsonDepthLimitExceededException::class.java) { stream.readBytes() }
    }

    @Test
    fun `BackupCodec dan DebtJsonImport menolak JSON bersarang dalam tanpa StackOverflowError`() {
        val deep = "[".repeat(100) + "1" + "]".repeat(100)

        val ex = assertThrows(UserMessageException::class.java) {
            BackupCodec.decode(deep.toByteArray())
        }
        assertEquals(MsgKey.BACKUP_FILE_CORRUPT, ex.msg.key)

        val parsed = DebtJsonImport.parse(deep)
        assertTrue(parsed is DebtJsonImport.ParseResult.Invalid)
    }

    @Test
    fun `UrlRules menolak host lokal, loopback, private IP, dan link-local metadata`() {
        val blocked = listOf(
            "https://localhost/v1",
            "https://sub.localhost/v1",
            "https://127.0.0.1/v1",
            "https://10.0.0.5/v1",
            "https://172.16.0.1/v1",
            "https://192.168.1.10/v1",
            "https://169.254.169.254/latest/meta-data",
            "https://0.0.0.0/v1",
            "https://[::1]/v1",
            "https://[fe80::1]/v1",
            "https://[fc00::1]/v1",
        )
        blocked.forEach { url ->
            val err = assertThrows("Seharusnya ditolak: $url", UserMessageException::class.java) {
                UrlRules.normalize(url)
            }
            assertEquals(MsgKey.AI_BASE_URL_INVALID, err.msg.key)
        }
        assertEquals("https://api.openai.com/v1", UrlRules.normalize("https://api.openai.com/v1/"))
    }

    @Test
    fun `GeminiAdapter menolak nama model dengan path traversal atau injeksi query`() = runBlocking {
        val server = MockWebServer().also { it.start() }
        try {
            val base = server.url("/").toString().trimEnd('/')
            val adapter = GeminiAdapter(OkHttpClient()) { 0L }
            val result = adapter.ping("KEY", base, "../other?x=1")
            assertTrue(result is AiCallResult.Failed)
            assertEquals(AiErrorKind.CLIENT_ERROR, (result as AiCallResult.Failed).failure.kind)
            assertEquals(0, server.requestCount)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `AiAdapter tidak crash saat server mengirim JSON rusak`() = runBlocking {
        val server = MockWebServer().also { it.start() }
        try {
            server.enqueue(MockResponse().setBody("bukan-json"))
            val base = server.url("/").toString().trimEnd('/')
            val result = OpenAiCompatibleAdapter(OkHttpClient(), true) { 0L }
                .complete("KEY", base, "gpt", "sys", "usr", 16)
            assertTrue(result is AiCallResult.Failed)
            assertEquals(AiErrorKind.TRANSIENT, (result as AiCallResult.Failed).failure.kind)
        } finally {
            server.shutdown()
        }
    }

    @Test
    fun `GitHubReleaseClient menolak URL non-HTTPS pada html_url dan mengabaikan apkUrl non-HTTPS`() = runBlocking {
        val server = MockWebServer().also { it.start() }
        try {
            val client = GitHubReleaseClient(
                http = OkHttpClient(),
                baseUrl = server.url("/").toString().trimEnd('/'),
            )

            server.enqueue(
                MockResponse().setBody(
                    """{"tag_name":"v3.1.0","html_url":"http://evil.example/r","assets":[]}""",
                ),
            )
            assertThrows(IOException::class.java) { runBlocking { client.latestRelease() } }

            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "tag_name": "v3.1.0",
                      "html_url": "https://github.com/andrr64/Xenon-Personal-Intelligence/releases/tag/v3.1.0",
                      "assets": [
                        {"name": "xenon-3.1.0.apk", "browser_download_url": "javascript:alert(1)"}
                      ]
                    }
                    """.trimIndent(),
                ),
            )
            val release = client.latestRelease()
            assertNull(release.apkUrl)
            assertEquals("https://github.com/andrr64/Xenon-Personal-Intelligence/releases/tag/v3.1.0", release.downloadUrl)
        } finally {
            server.shutdown()
        }
    }
}
