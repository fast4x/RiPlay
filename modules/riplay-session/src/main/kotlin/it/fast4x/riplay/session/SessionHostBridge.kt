package it.fast4x.riplay.session

/**
 * Ponte verso il player/coda REALI dell'host.
 *
 * Il modulo riplay-session conosce solo lo stato della sessione (codice,
 * regole, ospiti, proposte in attesa, voti) e delega al ponte tutto cio' che
 * tocca l'host: lettura di now playing/coda, ricerca, ingresso in coda e skip.
 *
 * Implementazioni:
 * - PR 2 (questo modulo): [InactiveSessionHostBridge] — nessun player collegato,
 *   coda e ricerca vuote, enqueue/skip rifiutati. Le route e la pagina ospite
 *   funzionano e sono testabili con un ponte finto (vedi test JVM).
 * - PR 3 (androidApp): adapter su PlayerService/HybridPlayer (timeline
 *   ExoPlayer, dispatcher sul Main looper, skip via handlePlayNextRequestedByUser).
 * - PR 4 (desktop): adapter su ThreeColumnsApp/playQueue.
 *
 * Contratto di threading:
 * - [playback] e [queue] sono letti anche SOTTO il lock del motore (durante la
 *   costruzione dello snapshot): devono essere letture immediate di stati gia'
 *   pronti (cached/volatile), MAI dispatch verso il Main thread o chiamate
 *   bloccanti.
 * - [search], [enqueue] e [skip] sono invocati FUORI dal lock del motore (anche
 *   dal Main thread, es. tap su "Approva" nel pannello host): l'implementazione
 *   puo' fare hop sul thread del player, ma non deve mai bloccare il thread
 *   chiamante se questo e' gia' il Main (niente runBlocking+withContext(Main)
 *   sul Main: deadlock/ANR).
 */
interface SessionHostBridge {

    /** Now playing e posizione corrente (lettura cached, non bloccante). */
    fun playback(): SessionPlayback = SessionPlayback()

    /** Coda reale dell'host, nell'ordine di riproduzione (lettura cached). */
    fun queue(): List<SessionTrack> = emptyList()

    /** Ricerca mediata dall'host (libreria locale + provider online). */
    fun search(query: String, limit: Int): List<SessionTrack> = emptyList()

    /**
     * Inserisce un brano approvato nella coda reale.
     * @param playNext true = subito dopo il brano corrente
     * @return true se l'inserimento e' riuscito
     */
    fun enqueue(track: SessionTrack, playNext: Boolean): Boolean = false

    /**
     * Salta il brano corrente (skip votato dagli ospiti o comando host).
     * @return true se lo skip e' stato eseguito
     */
    fun skip(): Boolean = false

    /**
     * Byte dell'immagine cover per brani con cover LOCALE all'host (file,
     * content://, ecc.). Restituire null per lasciare che il server scarichi
     * [SessionTrack.coverUrl] (http/https) o per brani senza cover.
     * Chiamato da thread IO: puo' fare I/O bloccante.
     */
    fun cover(track: SessionTrack): ByteArray? = null
}

/** Ponte inattivo: nessun player collegato (stato di default del modulo). */
object InactiveSessionHostBridge : SessionHostBridge
