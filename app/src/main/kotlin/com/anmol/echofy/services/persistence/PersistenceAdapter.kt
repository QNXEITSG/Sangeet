package com.anmol.echofy.services.persistence

enum class DataScope {
    GUEST,
    USER,
}

data class SchemaMigration(
    val fromVersion: Int,
    val toVersion: Int,
    val migrate: suspend (PersistenceAdapter) -> Unit,
)

/**
 * Unified persistence contract for queue (track IDs only), last track + position,
 * settings, recents, likes, and playlists.
 * MUST NEVER persist ephemeral stream URLs.
 *
 * // TODO(integrate): Implement Room + DataStore backed adapter (Android) and DesktopStore adapter (Windows).
 */
interface PersistenceAdapter {
    suspend fun getString(scope: DataScope, key: String): String?
    suspend fun putString(scope: DataScope, key: String, value: String)
    suspend fun remove(scope: DataScope, key: String)
    suspend fun clearScope(scope: DataScope)
    suspend fun <T> transaction(block: suspend () -> T): T
}

class MigrationRunner(
    private val adapter: PersistenceAdapter,
    private val migrations: List<SchemaMigration>,
    private val versionKey: String = "__schema_version",
) {
    suspend fun migrateTo(targetVersion: Int) {
        val current = adapter.getString(DataScope.GUEST, versionKey)?.toIntOrNull() ?: 1
        if (current >= targetVersion) return

        var version = current
        val ordered = migrations.sortedBy { it.fromVersion }
        for (migration in ordered) {
            if (migration.fromVersion == version && migration.toVersion <= targetVersion) {
                adapter.transaction {
                    migration.migrate(adapter)
                    adapter.putString(DataScope.GUEST, versionKey, migration.toVersion.toString())
                }
                version = migration.toVersion
            }
        }
    }
}
