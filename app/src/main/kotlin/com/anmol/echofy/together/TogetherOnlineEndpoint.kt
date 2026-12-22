/*
 * Echofy - by Vidya-Inc
 * Vidya-Inc
 * Licensed Under GPL-3.0
 */

package com.anmol.echofy.together

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import com.anmol.echofy.constants.TogetherOnlineEndpointCacheKey
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

object TogetherOnlineEndpoint {
    private const val DEFAULT_HTTP_URL = "https://sangeet-app.vercel.app"

    fun baseUrlOrNull(
        dataStore: DataStore<Preferences>,
    ): String {
        val cached = runCatching {
            runBlocking { dataStore.data.first()[TogetherOnlineEndpointCacheKey] }
        }.getOrNull()?.trim()
        return if (!cached.isNullOrBlank() && (cached.startsWith("http://") || cached.startsWith("https://"))) {
            cached.trimEnd('/')
        } else {
            DEFAULT_HTTP_URL
        }
    }

    fun onlineWebSocketUrlOrNull(
        rawWsUrl: String,
        baseUrl: String,
    ): String? {
        val trimmed = rawWsUrl.trim()
        if (trimmed.isNotBlank() && (trimmed.startsWith("ws://") || trimmed.startsWith("wss://"))) {
            return trimmed
        }
        return baseUrl
            .trimEnd('/')
            .replace("https://", "wss://")
            .replace("http://", "ws://")
    }
}
