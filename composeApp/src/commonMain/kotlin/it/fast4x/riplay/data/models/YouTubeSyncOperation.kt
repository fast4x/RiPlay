package it.fast4x.riplay.data.models

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * Tipi di operazione di sincronizzazione verso YouTube Music.
 * Vengono salvati come stringa (name) nella tabella per evitare un
 * TypeConverter dedicato: l'elenco è stabile e serializzato in chiaro.
 */
enum class YouTubeSyncOperationType {
    LIKE_SONG,
    UNLIKE_SONG,
    FOLLOW_ARTIST,
    UNFOLLOW_ARTIST,
    LIKE_ALBUM,
    UNLIKE_ALBUM,
    CREATE_PLAYLIST,
    RENAME_PLAYLIST,
    DELETE_PLAYLIST,
    ADD_SONG_TO_PLAYLIST,
    REMOVE_SONG_FROM_PLAYLIST,
}

/**
 * Coda persistente delle operazioni che non sono riuscite a sincronizzarsi
 * immediatamente con YouTube Music (offline o errore di rete).
 *
 * Il campo [dedupeKey] identifica l'entità logica su cui agisce l'operazione
 * (es. una canzone, un artista, un album o una coppia playlist/brano): quando
 * viene accodata una nuova operazione per la stessa chiave quella precedente
 * viene sostituita, così vale sempre l'ultimo stato scelto dall'utente.
 *
 * [targetId] è l'identificativo principale (videoId / channelId / playlistId
 * remoto / id locale della playlist), mentre [secondaryId] ospita l'eventuale
 * secondo identificativo (ad esempio il brano per le operazioni su playlist).
 */
@Entity(
    tableName = "youtube_sync_operation",
    indices = [
        Index("createdAt"),
        Index("dedupeKey"),
    ]
)
data class YouTubeSyncOperation(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val type: String,
    val targetId: String,
    val secondaryId: String? = null,
    val position: Int? = null,
    val payload: String? = null,
    val dedupeKey: String,
    val createdAt: Long,
    val updatedAt: Long,
    val attempts: Int = 0,
    val lastError: String? = null,
    /**
     * Identificativo dell'account/profilo YouTube a cui appartiene l'operazione.
     * Viene valorizzato all'accodamento e usato dal processore per applicare
     * l'operazione solo al contesto attivo (evita di "inquinare" un altro
     * account/profilo dopo logout o cambio profilo).
     *
     * Null = operazione legacy (creata prima dell'introduzione del campo):
     * viene eseguita una tantum col primo profilo attivo disponibile.
     */
    val ownerKey: String? = null,
) {
    val operationType: YouTubeSyncOperationType?
        get() = runCatching { YouTubeSyncOperationType.valueOf(type) }.getOrNull()
}
