package com.anmol.echofy.services.auth

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

sealed interface AuthSessionState {
    /** Full local playback, library, and guest persistence without an account. */
    data object Guest : AuthSessionState
    data class Authenticated(val userId: String, val displayName: String?) : AuthSessionState
    /** Soft sign-out after refresh failure; local guest/cached data is preserved. */
    data class SessionExpired(val message: String) : AuthSessionState
}

interface AuthProvider {
    suspend fun signIn(): Result<Pair<AuthSessionState.Authenticated, AuthTokens>>
    suspend fun refresh(refreshToken: String): Result<AuthTokens>
    suspend fun signOut(tokens: AuthTokens?)
}

interface AuthService {
    val session: StateFlow<AuthSessionState>
    suspend fun restoreSession(): AuthSessionState
    suspend fun signIn(): Result<AuthSessionState.Authenticated>
    suspend fun signOut()
    suspend fun getValidAccessToken(): String?
    suspend fun handleUnauthorized(): String?
}

/**
 * Provider-agnostic authentication service with silent refresh,
 * single-retry 401 handling, and guest-mode fallback.
 *
 * // TODO(integrate): Wire YouTube Music cookie/OAuth provider and AccountViewModel.
 */
class DefaultAuthService(
    private val tokenStore: TokenStore,
    private val provider: AuthProvider,
    private val onScopeChanged: suspend (userId: String?) -> Unit = {},
) : AuthService {

    private val refreshMutex = Mutex()
    private val _session = MutableStateFlow<AuthSessionState>(AuthSessionState.Guest)
    override val session: StateFlow<AuthSessionState> = _session.asStateFlow()

    override suspend fun restoreSession(): AuthSessionState {
        val tokens = tokenStore.load() ?: run {
            _session.value = AuthSessionState.Guest
            onScopeChanged(null)
            return AuthSessionState.Guest
        }

        if (tokens.isExpiringSoon()) {
            val refreshed = refreshLocked(tokens)
            if (refreshed == null) {
                return _session.value
            }
        }

        // TODO(integrate): Restore cached user profile (userId, displayName) from PersistenceAdapter.
        val restored = AuthSessionState.Authenticated(userId = "restored-user", displayName = null)
        _session.value = restored
        onScopeChanged(restored.userId)
        return restored
    }

    override suspend fun signIn(): Result<AuthSessionState.Authenticated> =
        provider.signIn().onSuccess { (user, tokens) ->
            tokenStore.save(tokens)
            _session.value = user
            onScopeChanged(user.userId)
        }.map { it.first }

    override suspend fun signOut() {
        val existing = tokenStore.load()
        runCatching { provider.signOut(existing) }
        tokenStore.clear()
        _session.value = AuthSessionState.Guest
        onScopeChanged(null)
    }

    override suspend fun getValidAccessToken(): String? {
        val tokens = tokenStore.load() ?: return null
        if (!tokens.isExpiringSoon()) return tokens.accessToken
        return refreshLocked(tokens)?.accessToken
    }

    /**
     * 401 interceptor: attempts one token refresh; on failure, performs soft sign-out
     * (preserving local data) and notifies UI via [AuthSessionState.SessionExpired].
     */
    override suspend fun handleUnauthorized(): String? {
        val tokens = tokenStore.load() ?: return null
        return refreshLocked(tokens)?.accessToken
    }

    private suspend fun refreshLocked(tokens: AuthTokens): AuthTokens? = refreshMutex.withLock {
        val latest = tokenStore.load()
        if (latest != null && !latest.isExpiringSoon()) {
            return@withLock latest
        }

        val refreshToken = tokens.refreshToken
        if (refreshToken.isNullOrBlank()) {
            softSignOut("Session expired. Sign in again to sync.")
            return@withLock null
        }

        return@withLock provider.refresh(refreshToken)
            .onSuccess { updated -> tokenStore.save(updated) }
            .onFailure {
                softSignOut("Session expired. Your local library is preserved.")
            }
            .getOrNull()
    }

    private suspend fun softSignOut(message: String) {
        tokenStore.clear()
        _session.value = AuthSessionState.SessionExpired(message)
        onScopeChanged(null)
    }
}
