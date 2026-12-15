package com.anmol.echofy.services.auth

data class AuthTokens(
    val accessToken: String,
    val refreshToken: String? = null,
    val expiresAtEpochMs: Long? = null,
    val providerId: String = "ytmusic",
) {
    fun isExpiringSoon(nowMs: Long = System.currentTimeMillis(), skewMs: Long = 60_000L): Boolean =
        expiresAtEpochMs != null && (expiresAtEpochMs - skewMs) <= nowMs
}

/**
 * Platform-backed secure credential storage:
 * - Android: Android Keystore + EncryptedSharedPreferences / DataStore crypto
 * - Windows Desktop: Windows Credential Locker / DPAPI
 */
interface TokenStore {
    suspend fun save(tokens: AuthTokens)
    suspend fun load(): AuthTokens?
    suspend fun clear()
}

/**
 * In-memory fallback [TokenStore] for tests and guest/ephemeral sessions.
 *
 * // TODO(integrate): Provide KeystoreTokenStore (Android) and DpapiTokenStore (Desktop) in DI.
 */
class InMemoryTokenStore : TokenStore {
    @Volatile
    private var current: AuthTokens? = null

    override suspend fun save(tokens: AuthTokens) {
        current = tokens
    }

    override suspend fun load(): AuthTokens? = current

    override suspend fun clear() {
        current = null
    }
}
