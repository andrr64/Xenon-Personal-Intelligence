package com.andreas.smartmoney.data.update

import com.andreas.smartmoney.domain.model.ReleaseInfo
import com.andreas.smartmoney.domain.repository.UpdateRepository
import com.andreas.smartmoney.domain.usecase.UpdateRules
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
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
    private val repo: String = "andrr64/smart-money-releases",
    private val baseUrl: String = "https://api.github.com",
) : UpdateRepository {
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun latestRelease(): ReleaseInfo = withContext(Dispatchers.IO) {
        val request = Request.Builder()
            .url("$baseUrl/repos/$repo/releases/latest")
            .header("Accept", "application/vnd.github+json")
            .get()
            .build()
        http.newCall(request).execute().use { response ->
            // Tanpa login, GitHub menjawab 404 untuk repositori privat juga. Jadi 404 tidak boleh dianggap "tidak ada pembaruan".
            if (!response.isSuccessful) throw IOException("GitHub menjawab ${response.code}")
            val release = try {
                json.decodeFromString<GitHubRelease>(response.body.string())
            } catch (e: SerializationException) {
                throw IOException("Balasan GitHub tidak bisa dibaca", e)
            }
            val apk = release.assets.firstOrNull { it.name.endsWith(".apk", ignoreCase = true) }
            ReleaseInfo(
                version = UpdateRules.versionOf(release.tagName),
                notes = release.body.orEmpty(),
                pageUrl = release.htmlUrl,
                apkUrl = apk?.downloadUrl,
            )
        }
    }
}
