package com.andreas.xenon.data.update

import com.andreas.xenon.core.json.SafeJson
import com.andreas.xenon.data.net.readUtf8Limited
import com.andreas.xenon.domain.model.ReleaseInfo
import com.andreas.xenon.domain.repository.UpdateRepository
import com.andreas.xenon.domain.usecase.UpdateRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.IOException

@Serializable
private data class GitHubRelease(
    @SerialName("tag_name") val tagName: String,
    @SerialName("html_url") val htmlUrl: String,
    val body: String? = null,
    val assets: List<GitHubAsset> = emptyList(),
)

@Serializable
private data class GitHubAsset(
    val name: String,
    @SerialName("browser_download_url") val downloadUrl: String,
)

/**
 * Rilis stabil terbaru dari repositori publik rilis. Source code ada di repositori privat, jadi rilisnya dipisah dan
 * dipublikasikan di [repo]. Hanya GET ke endpoint publik, tanpa data pengguna. [baseUrl] bisa diganti untuk tes.
 * Rilis pra-rilis dan draf tidak dihitung, karena endpoint "latest" hanya memberi rilis stabil.
 */
class GitHubReleaseClient(
    private val http: OkHttpClient,
    private val repo: String = "andrr64/Xenon-Personal-Intelligence",
    private val baseUrl: String = "https://api.github.com",
) : UpdateRepository {
    private val json = SafeJson.LenientJson

    override suspend fun latestRelease(): ReleaseInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            // Tanpa login, GitHub menjawab 404 untuk repositori privat juga. Jadi 404 tidak boleh dianggap "tidak ada pembaruan".
            if (!response.isSuccessful) throw IOException("GitHub menjawab ${response.code}")
            val body = response.body.readUtf8Limited(MAX_RESPONSE_BYTES)
            SafeJson.checkDepth(body)
            val release = try {
                json.decodeFromString<GitHubRelease>(body)
            } catch (e: SerializationException) {
                throw IOException("Balasan GitHub tidak bisa dibaca", e)
            }
            val safePageUrl = requireHttpsUrl(release.htmlUrl)
                ?: throw IOException("URL halaman rilis tidak valid")
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            val safeApkUrl = apk?.downloadUrl?.let(::requireHttpsUrl)
            ReleaseInfo(
                version = UpdateRules.versionOf(release.tagName),
                notes = release.body.orEmpty(),
                pageUrl = safePageUrl,
                apkUrl = safeApkUrl,
            )
        }
    }

    private fun requireHttpsUrl(raw: String): String? {
        val parsed = raw.trim().toHttpUrlOrNull() ?: return null
        if (parsed.scheme != "https" || parsed.username.isNotEmpty() || parsed.password.isNotEmpty()) return null
        val host = parsed.host.lowercase().trimEnd('.')
        val trustedHost = host in TRUSTED_HOSTS ||
            host.endsWith(".githubusercontent.com") ||
            host.endsWith(".github.com")
        return if (trustedHost) parsed.toString() else null
    }

    private companion object {
        const val MAX_RESPONSE_BYTES = 512L * 1024L
        val TRUSTED_HOSTS = setOf("github.com", "objects.githubusercontent.com", "release-assets.githubusercontent.com")
    }
}
