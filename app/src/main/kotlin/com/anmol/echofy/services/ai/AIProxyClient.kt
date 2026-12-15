package com.anmol.echofy.services.ai

import kotlinx.coroutines.delay

/**
 * Thin client calling the Vercel `/api/ai-intent` proxy (never calls LLM vendors directly).
 * Enforces 6 s timeout, 1 retry, and a circuit breaker (opens after 3 consecutive failures for 60 s).
 *
 * // TODO(integrate): Back transport with Ktor HttpClient + kotlinx.serialization JSON schema validation.
 */
class AIProxyClient(
    private val endpointUrl: String,
    private val timeoutMs: Long = 6_000L,
    private val transport: suspend (url: String, utterance: String, tasteSummary: String?) -> Result<Intent> =
        { _, utterance, _ -> Result.success(Intent.Unknown(utterance)) },
) {
    private var consecutiveFailures: Int = 0
    private var circuitOpenUntilEpochMs: Long = 0L

    suspend fun parseIntent(
        utterance: String,
        tasteSummary: String? = null,
    ): Result<Intent> {
        val now = System.currentTimeMillis()
        if (now < circuitOpenUntilEpochMs) {
            return Result.failure(IllegalStateException("AIProxy circuit breaker open"))
        }

        var lastError: Throwable? = null
        repeat(2) { attempt ->
            val res = runCatching {
                kotlinx.coroutines.withTimeout(timeoutMs) {
                    transport(endpointUrl, utterance, tasteSummary).getOrThrow()
                }
            }
            if (res.isSuccess) {
                consecutiveFailures = 0
                return res
            }
            lastError = res.exceptionOrNull()
            if (attempt == 0) delay(250L)
        }

        consecutiveFailures++
        if (consecutiveFailures >= 3) {
            circuitOpenUntilEpochMs = System.currentTimeMillis() + 60_000L
        }
        return Result.failure(lastError ?: IllegalStateException("AIProxy request failed"))
    }
}
