package com.andreas.smartmoney.data.ai

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.db.AiCredentialEntity
import com.andreas.smartmoney.data.db.AiProviderConfigEntity
import com.andreas.smartmoney.data.db.AppDatabase
import com.andreas.smartmoney.data.prefs.AppPreferences
import com.andreas.smartmoney.domain.model.AiConfig
import com.andreas.smartmoney.domain.model.AiCredential
import com.andreas.smartmoney.domain.model.AiProviderId
import com.andreas.smartmoney.domain.model.AiTestResult
import com.andreas.smartmoney.domain.model.CredentialStatus
import com.andreas.smartmoney.domain.repository.AiRepository
import com.andreas.smartmoney.domain.usecase.AiCredentialRules
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import okhttp3.OkHttpClient
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import kotlin.random.Random

/**
 * Pool API key per penyedia dengan failover (dokumen 05 §7–§8).
 * Tombol Tes memeriksa satu key saja; tombol Uji pool memakai failover.
 */
class AiRepositoryImpl(
    private val db: AppDatabase,
    private val prefs: AppPreferences,
    private val http: OkHttpClient,
    private val clock: () -> Long = System::currentTimeMillis,
) : AiRepository {
    private val dao = db.aiDao()
    private val mutex = Mutex()

    override fun observeConfig(): Flow<AiConfig> =
        prefs.activeProviderFlow.flatMapLatest { provider ->
            dao.observeConfig(provider.name).map { AiConfig(provider, it?.model) }
        }

    override fun observeCredentials(provider: AiProviderId): Flow<List<AiCredential>> =
        dao.observeByProvider(provider.name).map { list -> list.map { it.toDomain() } }

    override suspend fun setActiveProvider(provider: AiProviderId) {
        prefs.setActiveProvider(provider)
    }

    override suspend fun setModel(provider: AiProviderId, model: String?) {
        dao.upsertConfig(AiProviderConfigEntity(provider.name, model?.trim()?.ifEmpty { null }))
    }

    override suspend fun saveCredential(
        id: Long?,
        provider: AiProviderId,
        label: String,
        apiKey: String,
        baseUrl: String?,
        enabled: Boolean,
    ): Long {
        val cleanLabel = label.trim()
        val key = apiKey.trim()
        val url = UrlRules.normalize(baseUrl)
        AiCredentialRules.firstError(provider, cleanLabel, key, url)?.let { throw UserMessageException(it) }
        val now = clock()
        return mutex.withLock {
            if (id == null) {
                val priority = (dao.maxPriority(provider.name) ?: 0) + 1
                dao.insert(
                    AiCredentialEntity(
                        provider = provider.name,
                        label = cleanLabel,
                        apiKey = key,
                        baseUrl = url,
                        priority = priority,
                        enabled = enabled,
                        createdAt = now,
                    ),
                )
            } else {
                val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.AI_KEY_NOT_FOUND))
                // Mengganti key atau alamat mengulang status dari awal (dokumen 05 §7).
                val resetStatus = existing.apiKey != key || existing.baseUrl != url
                dao.update(
                    existing.copy(
                        label = cleanLabel,
                        apiKey = key,
                        baseUrl = url,
                        enabled = enabled,
                        status = if (resetStatus) "ACTIVE" else existing.status,
                        cooldownUntil = if (resetStatus) null else existing.cooldownUntil,
                        failCount = if (resetStatus) 0 else existing.failCount,
                        lastError = if (resetStatus) null else existing.lastError,
                    ),
                )
                id
            }
        }
    }

    override suspend fun deleteCredential(id: Long) {
        mutex.withLock { dao.delete(id) }
    }

    override suspend fun setEnabled(id: Long, enabled: Boolean) {
        mutex.withLock {
            val existing = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.AI_KEY_NOT_FOUND))
            dao.update(existing.copy(enabled = enabled))
        }
    }

    override suspend fun move(id: Long, up: Boolean) {
        mutex.withLock {
            val current = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.AI_KEY_NOT_FOUND))
            val list = dao.byProvider(current.provider).toMutableList()
            val index = list.indexOfFirst { it.id == id }
            val target = if (up) index - 1 else index + 1
            if (target !in list.indices) return@withLock
            val moved = list[index]
            list[index] = list[target]
            list[target] = moved
            list.forEachIndexed { position, entity ->
                if (entity.priority != position + 1) dao.update(entity.copy(priority = position + 1))
            }
        }
    }

    override suspend fun listModels(provider: AiProviderId, apiKey: String, baseUrl: String?): List<String> {
        val base = resolveBaseUrl(provider, UrlRules.normalize(baseUrl))
        return when (val result = AdapterFactory.forProvider(provider, http, clock).listModels(apiKey.trim(), base)) {
            is AiCallResult.Ok -> result.value
            is AiCallResult.Failed -> throw UserMessageException(result.failure.message)
        }
    }

    override suspend fun testCredential(id: Long): AiTestResult {
        val cred = dao.byId(id) ?: throw UserMessageException(userMsg(MsgKey.AI_KEY_NOT_FOUND))
        val provider = AiProviderId.valueOf(cred.provider)
        val base = resolveBaseUrl(provider, cred.baseUrl)
        val adapter = AdapterFactory.forProvider(provider, http, clock)
        val configuredModel = dao.config(provider.name)?.model

        val listed = adapter.listModels(cred.apiKey, base)
        if (listed is AiCallResult.Failed) {
            applyFailure(cred.id, listed.failure)
            return AiTestResult(false, listed.failure.message, configuredModel, null)
        }
        val available = (listed as AiCallResult.Ok).value
        val model = configuredModel ?: available.firstOrNull()
            ?: return AiTestResult(false, userMsg(MsgKey.AI_MODELS_EMPTY), null, null)
        if (configuredModel == null) dao.upsertConfig(AiProviderConfigEntity(provider.name, model))

        return when (val ping = adapter.ping(cred.apiKey, base, model)) {
            is AiCallResult.Ok -> {
                markSuccess(cred.id)
                AiTestResult(true, userMsg(MsgKey.AI_TEST_OK, ping.latencyMs), model, ping.latencyMs)
            }
            is AiCallResult.Failed -> {
                applyFailure(cred.id, ping.failure)
                AiTestResult(false, ping.failure.message, model, null)
            }
        }
    }

    override suspend fun poolCheck(): AiTestResult {
        val provider = prefs.activeProviderFlow.first()
        val model = dao.config(provider.name)?.model
            ?: return AiTestResult(false, userMsg(MsgKey.AI_MODEL_NOT_SELECTED), null, null)
        val adapter = AdapterFactory.forProvider(provider, http, clock)
        return when (val outcome = execute(provider) { cred, base -> adapter.ping(cred.apiKey, base, model) }) {
            is Outcome.Success -> AiTestResult(
                true, userMsg(MsgKey.AI_POOL_OK, outcome.label, outcome.latencyMs), model, outcome.latencyMs,
            )
            is Outcome.NoKey -> AiTestResult(
                false,
                outcome.retryAt?.let { userMsg(MsgKey.AI_POOL_COOLDOWN, formatTime(it)) }
                    ?: userMsg(MsgKey.AI_POOL_NO_KEY),
                model,
                null,
            )
            is Outcome.Stopped -> AiTestResult(false, outcome.failure.message, model, null)
            is Outcome.AllFailed -> AiTestResult(
                false, userMsg(MsgKey.AI_POOL_ALL_FAILED, outcome.tried), model, null,
            )
        }
    }

    override suspend fun completeText(system: String, user: String, maxTokens: Int): String {
        val provider = prefs.activeProviderFlow.first()
        val model = dao.config(provider.name)?.model ?: throw UserMessageException(userMsg(MsgKey.AI_MODEL_NOT_SELECTED))
        val adapter = AdapterFactory.forProvider(provider, http, clock)
        return when (val outcome = execute(provider) { cred, base ->
            adapter.complete(cred.apiKey, base, model, system, user, maxTokens)
        }) {
            is Outcome.Success -> outcome.value
            is Outcome.NoKey -> throw UserMessageException(
                outcome.retryAt?.let { userMsg(MsgKey.AI_POOL_COOLDOWN, formatTime(it)) } ?: userMsg(MsgKey.AI_POOL_NO_KEY),
            )
            is Outcome.Stopped -> throw UserMessageException(outcome.failure.message)
            is Outcome.AllFailed -> throw UserMessageException(userMsg(MsgKey.AI_POOL_ALL_FAILED, outcome.tried))
        }
    }

    /**
     * Failover (dokumen 05 §8): maksimal MAX_ATTEMPTS key dan MAX_TOTAL_MS per permintaan.
     * Error milik permintaan (jaringan, 400, model) tidak memindahkan key.
     */
    private suspend fun <T> execute(
        provider: AiProviderId,
        block: suspend (AiCredentialEntity, String) -> AiCallResult<T>,
    ): Outcome<T> {
        val deadline = clock() + MAX_TOTAL_MS
        val tried = mutableSetOf<Long>()
        for (attempt in 0 until MAX_ATTEMPTS) {
            val cred = mutex.withLock { pickAvailable(provider, tried, clock()) }
                ?: return Outcome.NoKey(earliestRetry(provider))
            tried += cred.id
            val base = resolveBaseUrl(provider, cred.baseUrl)

            var result = block(cred, base)
            if (result is AiCallResult.Failed && result.failure.kind == AiErrorKind.TRANSIENT) {
                delay(RETRY_DELAY_MS + Random.nextLong(0, RETRY_JITTER_MS))
                result = block(cred, base)
            }
            when (result) {
                is AiCallResult.Ok -> {
                    markSuccess(cred.id)
                    return Outcome.Success(result.value, result.latencyMs, cred.label)
                }
                is AiCallResult.Failed -> when (result.failure.kind) {
                    AiErrorKind.NETWORK, AiErrorKind.CLIENT_ERROR, AiErrorKind.MODEL_NOT_FOUND ->
                        return Outcome.Stopped(result.failure)
                    else -> applyFailure(cred.id, result.failure)
                }
            }
            if (clock() > deadline) break
        }
        return Outcome.AllFailed(tried.size)
    }

    private suspend fun pickAvailable(provider: AiProviderId, tried: Set<Long>, now: Long): AiCredentialEntity? =
        dao.byProvider(provider.name).firstOrNull { it.id !in tried && isAvailable(it, now) }

    private suspend fun earliestRetry(provider: AiProviderId): Long? =
        dao.byProvider(provider.name)
            .filter { it.enabled && it.status != "INVALID" }
            .mapNotNull { it.cooldownUntil }
            .minOrNull()

    private fun isAvailable(entity: AiCredentialEntity, now: Long): Boolean =
        entity.enabled &&
            entity.status != "INVALID" &&
            (entity.cooldownUntil == null || entity.cooldownUntil <= now)

    private suspend fun markSuccess(id: Long) {
        mutex.withLock {
            val row = dao.byId(id) ?: return
            dao.update(
                row.copy(
                    status = "ACTIVE",
                    failCount = 0,
                    cooldownUntil = null,
                    lastError = null,
                    lastUsedAt = clock(),
                ),
            )
        }
    }

    private suspend fun applyFailure(id: Long, failure: AiFailure) {
        mutex.withLock {
            val row = dao.byId(id) ?: return
            val now = clock()
            val updated = when (failure.kind) {
                AiErrorKind.RATE_LIMITED -> row.copy(
                    status = "COOLING_DOWN",
                    cooldownUntil = now + (failure.retryAfterMillis ?: cooldownLadder(row.failCount)),
                    failCount = row.failCount + 1,
                    lastError = failure.kind.name,
                )
                AiErrorKind.QUOTA_EXHAUSTED -> row.copy(
                    status = "EXHAUSTED",
                    cooldownUntil = now + QUOTA_COOLDOWN_MS,
                    failCount = row.failCount + 1,
                    lastError = failure.kind.name,
                )
                AiErrorKind.AUTH_INVALID -> row.copy(
                    status = "INVALID",
                    cooldownUntil = null,
                    failCount = row.failCount + 1,
                    lastError = failure.kind.name,
                )
                AiErrorKind.TRANSIENT -> row.copy(
                    status = "COOLING_DOWN",
                    cooldownUntil = now + TRANSIENT_COOLDOWN_MS,
                    failCount = row.failCount + 1,
                    lastError = failure.kind.name,
                )
                AiErrorKind.NETWORK, AiErrorKind.CLIENT_ERROR, AiErrorKind.MODEL_NOT_FOUND ->
                    row.copy(lastError = failure.kind.name)
            }
            dao.update(updated)
        }
    }

    private fun resolveBaseUrl(provider: AiProviderId, url: String?): String =
        url ?: ProviderEndpoints.defaultBaseUrl(provider) ?: throw UserMessageException(userMsg(MsgKey.AI_BASE_URL_REQUIRED))

    private fun formatTime(millis: Long): String =
        DateTimeFormatter.ofPattern("HH:mm").format(Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()))

    private sealed interface Outcome<out T> {
        data class Success<T>(val value: T, val latencyMs: Long, val label: String) : Outcome<T>
        data class NoKey(val retryAt: Long?) : Outcome<Nothing>
        data class Stopped(val failure: AiFailure) : Outcome<Nothing>
        data class AllFailed(val tried: Int) : Outcome<Nothing>
    }

    companion object {
        const val MAX_ATTEMPTS = 4
        const val MAX_TOTAL_MS = 60_000L
        const val RETRY_DELAY_MS = 500L
        const val RETRY_JITTER_MS = 250L
        const val TRANSIENT_COOLDOWN_MS = 30_000L
        const val QUOTA_COOLDOWN_MS = 6L * 60 * 60 * 1000

        /** Tangga cooldown RATE_LIMITED tanpa Retry-After: 30 detik, 2 menit, 10 menit, lalu 1 jam. */
        fun cooldownLadder(failCount: Int): Long = when (failCount) {
            0 -> 30_000L
            1 -> 2 * 60_000L
            2 -> 10 * 60_000L
            else -> 60 * 60_000L
        }
    }
}

private fun AiCredentialEntity.toDomain(): AiCredential = AiCredential(
    id = id,
    provider = AiProviderId.valueOf(provider),
    label = label,
    apiKey = apiKey,
    baseUrl = baseUrl,
    priority = priority,
    enabled = enabled,
    status = CredentialStatus.valueOf(status),
    cooldownUntil = cooldownUntil,
    failCount = failCount,
    lastError = lastError,
)
