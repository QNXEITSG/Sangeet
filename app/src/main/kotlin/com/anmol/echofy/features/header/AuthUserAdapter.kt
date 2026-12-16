package com.anmol.echofy.features.header

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import com.anmol.echofy.services.auth.AuthService
import com.anmol.echofy.services.auth.AuthSessionState

/**
 * Read-only UI projection of [AuthSessionState].
 * Never touches token storage, refresh logic, or sign-in internals.
 */
data class CurrentUser(
    val isSignedIn: Boolean = false,
    val isGuest: Boolean = true,
    val isSessionExpired: Boolean = false,
    val displayName: String? = null,
    val givenName: String? = null,
    val photoUrl: String? = null,
    val email: String? = null,
)

/**
 * Maps existing [AuthSessionState] to [CurrentUser].
 * On [AuthSessionState.SessionExpired] or offline, preserves [cachedProfile] so the header never blanks out.
 */
fun mapAuthSessionToCurrentUser(
    session: AuthSessionState,
    cachedProfile: CurrentUser? = null,
): CurrentUser = when (session) {
    is AuthSessionState.Authenticated -> {
        val name = session.displayName ?: cachedProfile?.displayName
        val given = name?.trim()?.substringBefore(" ")?.takeIf { it.isNotBlank() }
        CurrentUser(
            isSignedIn = true,
            isGuest = false,
            isSessionExpired = false,
            displayName = name,
            givenName = given,
            photoUrl = cachedProfile?.photoUrl,
            email = cachedProfile?.email,
        )
    }
    is AuthSessionState.SessionExpired -> {
        (cachedProfile ?: CurrentUser()).copy(
            isSignedIn = false,
            isGuest = false,
            isSessionExpired = true,
        )
    }
    AuthSessionState.Guest -> CurrentUser(
        isSignedIn = false,
        isGuest = true,
        isSessionExpired = false,
    )
}

@Composable
fun useCurrentUser(
    authService: AuthService,
    cachedProfile: CurrentUser? = null,
): CurrentUser {
    val session by authService.session.collectAsState()
    return mapAuthSessionToCurrentUser(session, cachedProfile)
}
