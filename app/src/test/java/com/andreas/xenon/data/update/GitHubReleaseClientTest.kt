package com.andreas.xenon.data.update

import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Before
import org.junit.Test
import java.io.IOException

class GitHubReleaseClientTest {
    private val server = MockWebServer()

    @Before
    fun up() {
        server.start()
    }

    @After
    fun down() {
        server.shutdown()
    }

    private fun client() = GitHubReleaseClient(
        http = OkHttpClient(),
        repo = "andrr64/Xenon-Personal-Intelligence",
        baseUrl = server.url("/").toString().trimEnd('/'),
    )

    @Test
    fun `rilis terbaru dibaca dengan tag, catatan, dan APK`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """
                {
                  "tag_name": "v1.4.0",
                  "html_url": "https://github.com/andrr64/xenon/releases/tag/v1.4.0",
                  "body": "Perbaikan bug",
                  "assets": [
                    {"name": "catatan.txt", "browser_download_url": "https://objects.githubusercontent.com/catatan.txt"},
                    {"name": "xenon-1.4.0.apk", "browser_download_url": "https://objects.githubusercontent.com/xenon-1.4.0.apk"}
                  ]
                }
                """.trimIndent(),
            ),
        )

        val release = client().latestRelease()!!

        assertEquals("/repos/andrr64/Xenon-Personal-Intelligence/releases/latest", server.takeRequest().path)
        assertEquals("1.4.0", release.version)
        assertEquals("Perbaikan bug", release.notes)
        assertEquals("https://objects.githubusercontent.com/xenon-1.4.0.apk", release.downloadUrl)
    }

    @Test
    fun `tanpa APK, unduhan memakai halaman rilis`() = runBlocking {
        server.enqueue(
            MockResponse().setBody(
                """{"tag_name": "v1.4.0", "html_url": "https://github.com/x/releases/tag/v1.4.0", "assets": []}""",
            ),
        )

        val release = client().latestRelease()!!

        assertNull(release.apkUrl)
        assertEquals("https://github.com/x/releases/tag/v1.4.0", release.downloadUrl)
        assertEquals("", release.notes)
    }

    @Test
    fun `404 dilaporkan sebagai galat dan tidak dianggap tidak ada pembaruan`() {
        server.enqueue(MockResponse().setResponseCode(404))
        assertThrows(IOException::class.java) { runBlocking { client().latestRelease() } }
    }

    @Test
    fun `host rilis atau apk di luar github ditolak`() {
        server.enqueue(
            MockResponse().setBody(
                """{"tag_name": "v1.4.0", "html_url": "https://evil.example/release", "assets": []}""",
            ),
        )
        assertThrows(IOException::class.java) { runBlocking { client().latestRelease() } }

        runBlocking {
            server.enqueue(
                MockResponse().setBody(
                    """
                    {
                      "tag_name": "v1.4.0",
                      "html_url": "https://github.com/andrr64/xenon/releases/tag/v1.4.0",
                      "assets": [{"name": "xenon.apk", "browser_download_url": "https://evil.example/xenon.apk"}]
                    }
                    """.trimIndent(),
                ),
            )
            val release = client().latestRelease()!!
            assertNull(release.apkUrl)
            assertEquals("https://github.com/andrr64/xenon/releases/tag/v1.4.0", release.downloadUrl)
        }
    }

    @Test
    fun `galat server dan balasan rusak melempar IOException`() {
        server.enqueue(MockResponse().setResponseCode(500))
        assertThrows(IOException::class.java) { runBlocking { client().latestRelease() } }

        server.enqueue(MockResponse().setBody("bukan json"))
        assertThrows(IOException::class.java) { runBlocking { client().latestRelease() } }
    }
}
