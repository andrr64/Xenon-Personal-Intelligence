package com.andreas.smartmoney.data.ai

import com.andreas.smartmoney.core.result.MsgKey
import com.andreas.smartmoney.core.result.UserMessageException
import com.andreas.smartmoney.core.result.userMsg
import com.andreas.smartmoney.data.db.AiCredentialEntity
import com.andreas.smartmoney.data.db.AiDao
import com.andreas.smartmoney.domain.model.AiProviderId
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlin.random.Random

/**
 * Failover antar key AI (dokumen 05 §8): memilih key yang masih tersedia, mencatat keberhasilan dan kegagalan, serta
 * menentukan lamanya cooldown tiap key. Dipakai AiRepositoryImpl dan hanya memegang DAO, mutex, dan jam.
 */
internal class AiFailover(
    private val dao: AiDao,
    private val mutex: Mutex,
    private val clock: () -> Long,
) {
    /**
     * Failover (dokumen 05 §8): maksimal MAX_ATTEMPTS key dan MAX_TOTAL_MS per permintaan.
     * Error milik permintaan (jaringan, 400, model) tidak memindahkan key.
     */
    internal suspend fun <T> execute(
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

    internal suspend fun markSuccess(id: Long) {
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

    internal suspend fun applyFailure(id: Long, failure: AiFailure) {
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

    internal fun resolveBaseUrl(provider: AiProviderId, url: String?): String =
        url ?: ProviderEndpoints.defaultBaseUrl(provider) ?: throw UserMessageException(userMsg(MsgKey.AI_BASE_URL_REQUIRED))

    internal sealed interface Outcome<out T> {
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
