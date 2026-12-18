package it.fast4x.riplay.extensions.databasebackup

import android.content.Context

/**
 * Coda persistente di invalidazione cache MusicVault dopo un ripristino.
 *
 * Il ripristino avviene mentre il PlayerService è fermo e l'app viene
 * riavviata subito dopo: il SimpleCache potrebbe non essere più disponibile
 * nello stesso processo. Gli ID vengono quindi salvati qui e consumati dal
 * PlayerService al primo avvio, prima di ripristinare la coda.
 */
object MusicVaultCacheInvalidation {
    private const val PREFS_NAME = "music_vault_cache_invalidation"
    private const val KEY_SONG_IDS = "song_ids"

    fun mark(context: Context, songIds: Collection<String>) {
        if (songIds.isEmpty()) return
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val current = prefs.getStringSet(KEY_SONG_IDS, emptySet()).orEmpty().toMutableSet()
        if (!current.addAll(songIds)) return
        prefs.edit().putStringSet(KEY_SONG_IDS, current).commit()
    }

    fun consume(context: Context): Set<String> {
        val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
        val ids = prefs.getStringSet(KEY_SONG_IDS, emptySet()).orEmpty().toSet()
        if (ids.isNotEmpty()) {
            prefs.edit().remove(KEY_SONG_IDS).apply()
        }
        return ids
    }
}
