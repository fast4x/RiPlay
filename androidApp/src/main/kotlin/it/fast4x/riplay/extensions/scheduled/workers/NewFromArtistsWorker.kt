package it.fast4x.riplay.extensions.scheduled.workers

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import it.fast4x.environment.Environment
import it.fast4x.environment.EnvironmentExt
import it.fast4x.environment.utils.ArtistDiscographyType
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.ArtistDiscography
import it.fast4x.riplay.utils.asAlbum
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withTimeoutOrNull
import timber.log.Timber

/**
 * Controlla le nuove uscite (album e singoli) degli artisti preferiti e mostra
 * una notifica di riepilogo.
 *
 * Ottimizzazioni rispetto alla versione precedente:
 *  - le due chiamate di rete per artista (album/singoli) girano in parallelo e
 *    gli artisti sono processati con un limite di concorrenza;
 *  - il confronto con i dati locali avviene per ID e non per uguaglianza del
 *    data class Album (un cambio di thumbnail non genera piu' un falso "nuovo");
 *  - il primo controllo di un artista e' solo una "baseline": salva la
 *    discografia senza notificare, evitando notifiche con tutto lo storico;
 *  - i dati scaricati vengono uniti (merge) a quelli locali invece di
 *    sostituirli: una pagina di risultati parziale non provoca piu' falsi
 *    positivi ai controlli successivi;
 *  - se una chiamata fallisce o restituisce una lista vuota i dati locali non
 *    vengono cancellati;
 *  - un errore non genera piu' un retry infinito.
 */
class NewFromArtistsWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    companion object {
        const val CHANNEL_ID = "checkNewFromArtists"
        const val NOTIFICATION_ID = 1

        private const val MAX_PARALLEL_REQUESTS = 4
        private const val ARTIST_TIMEOUT_MS = 45_000L
        private const val MAX_RELEASE_LINES = 12
        private const val MAX_STORED_ITEMS_PER_TYPE = 300
        private const val MAX_RETRIES = 2
    }

    data class ArtistReleases(
        val artistName: String,
        val albums: List<Album>,
        val singles: List<Album>
    ) {
        val total: Int get() = albums.size + singles.size
    }

    private data class ArtistCheckResult(
        val checked: Boolean,
        val newReleases: ArtistReleases? = null
    )

    override suspend fun doWork(): Result {
        val context = applicationContext

        return try {
            Timber.d("NewFromArtistsWorker: Start...")

            val favoriteArtists = Database.preferitesArtistsByName().first()
            if (favoriteArtists.isEmpty()) {
                Timber.d("NewFromArtistsWorker: No favorites artists, end.")
                return Result.success()
            }

            Timber.d("NewFromArtistsWorker: checking ${favoriteArtists.size} favorite artists")

            val semaphore = Semaphore(MAX_PARALLEL_REQUESTS)
            val results = coroutineScope {
                favoriteArtists.map { artist ->
                    async {
                        semaphore.withPermit {
                            withTimeoutOrNull(ARTIST_TIMEOUT_MS) {
                                checkArtist(
                                    artistId = artist.id,
                                    artistName = artist.name.orEmpty()
                                )
                            }
                        }
                    }
                }.awaitAll()
            }.filterNotNull()

            val checkedCount = results.count { it.checked }
            val newReleasesMap = results
                .mapNotNull { it.newReleases }
                .filter { it.total > 0 }

            Timber.d(
                "NewFromArtistsWorker: checked $checkedCount/${favoriteArtists.size} artists, " +
                    "new releases for ${newReleasesMap.size} artists"
            )

            if (newReleasesMap.isNotEmpty()) {
                showNotification(context, newReleasesMap)
            }

            // Se nessun artista e' stato controllato il problema e' quasi
            // sicuramente di rete: un retry (limitato) ha senso. Altrimenti il
            // lavoro e' da considerarsi concluso anche in caso di errori
            // parziali, per non entrare in un loop di retry.
            if (checkedCount == 0) {
                return if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
            }

            Result.success()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Timber.e(e, "NewFromArtistsWorker: Error generic: ${e.message}")
            if (runAttemptCount < MAX_RETRIES) Result.retry() else Result.failure()
        }
    }


    private suspend fun checkArtist(artistId: String, artistName: String): ArtistCheckResult {
        // Le due chiamate sono indipendenti: eseguirle in parallelo dimezza
        // il tempo totale per artista.
        val (onlineAlbums, onlineSingles) = coroutineScope {
            val albums = async {
                EnvironmentExt.getArtistDiscography(artistId, ArtistDiscographyType.Album).getOrNull()
            }
            val singles = async {
                EnvironmentExt.getArtistDiscography(artistId, ArtistDiscographyType.Single).getOrNull()
            }
            albums.await() to singles.await()
        }

        if (onlineAlbums == null && onlineSingles == null) {
            Timber.w("NewFromArtistsWorker: discography unavailable for artist $artistId ($artistName)")
            return ArtistCheckResult(checked = false)
        }

        val localDiscography = Database.getArtistDiscography(artistId).first()
        val isBaseline = localDiscography == null
        val localAlbums = localDiscography?.albums.orEmpty()
        val localSingles = localDiscography?.singles.orEmpty()

        val fetchedAlbums = onlineAlbums
            ?.items
            ?.filterIsInstance<Environment.AlbumItem>()
            ?.map { it.asAlbum }
            ?.filter { it.id.isNotBlank() }
            .orEmpty()

        val fetchedSingles = onlineSingles
            ?.items
            ?.filterIsInstance<Environment.AlbumItem>()
            ?.map { it.asAlbum }
            ?.filter { it.id.isNotBlank() }
            .orEmpty()

        val localAlbumIds = localAlbums.mapTo(HashSet()) { it.id }
        val localSingleIds = localSingles.mapTo(HashSet()) { it.id }

        val newAlbums = if (isBaseline || onlineAlbums == null) {
            emptyList()
        } else {
            fetchedAlbums
                .filter { it.id !in localAlbumIds }
                // un singolo esposto da YouTube in entrambe le liste non deve
                // comparire due volte nella notifica
                .filter { it.id !in localSingleIds }
        }

        val newSingles = if (isBaseline || onlineSingles == null) {
            emptyList()
        } else {
            fetchedSingles.filter { it.id !in localSingleIds }
        }

        val mergedAlbums = merge(localAlbums, fetchedAlbums)
        val mergedSingles = merge(localSingles, fetchedSingles)

        // Se non e' cambiato nulla evitiamo una scrittura inutile sul DB.
        if (localDiscography == null ||
            mergedAlbums != localAlbums ||
            mergedSingles != localSingles
        ) {
            Database.insert(ArtistDiscography(artistId, mergedAlbums, mergedSingles))
        }

        if (isBaseline) {
            Timber.d(
                "NewFromArtistsWorker: baseline stored for $artistName " +
                    "(${mergedAlbums.size} albums, ${mergedSingles.size} singles)"
            )
            return ArtistCheckResult(checked = true)
        }

        if (newAlbums.isEmpty() && newSingles.isEmpty()) {
            return ArtistCheckResult(checked = true)
        }

        Timber.d(
            "NewFromArtistsWorker: $artistName -> ${newAlbums.size} new albums, " +
                "${newSingles.size} new singles"
        )

        return ArtistCheckResult(
            checked = true,
            newReleases = ArtistReleases(
                artistName = artistName.ifBlank { artistId },
                albums = newAlbums,
                singles = newSingles
            )
        )
    }


    /**
     * Unisce i dati remoti (piu' aggiornati, quindi con priorita') con quelli
     * locali, senza duplicati e con un tetto massimo per non far crescere la
     * riga del database all'infinito.
     */
    private fun merge(local: List<Album>, fetched: List<Album>): List<Album> =
        (fetched + local)
            .filter { it.id.isNotBlank() }
            .distinctBy { it.id }
            .take(MAX_STORED_ITEMS_PER_TYPE)

    private fun canPostNotifications(context: Context): Boolean =
        NotificationManagerCompat.from(context).areNotificationsEnabled()

    private fun showNotification(
        context: Context,
        newReleasesMap: List<ArtistReleases>
    ) {
        if (!canPostNotifications(context)) {
            Timber.w("NewFromArtistsWorker: notifications disabled, skipping.")
            return
        }

        createChannel(context)

        val launchIntent = context.packageManager.getLaunchIntentForPackage(context.packageName)
        // Se l'app non ha una activity di lancio non ha senso notificare
        // qualcosa che non si puo' aprire.
        if (launchIntent == null) {
            Timber.w("NewFromArtistsWorker: launch intent not found, skipping notification.")
            return
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            0,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        val totalReleases = newReleasesMap.sumOf { it.total }
        val totalArtists = newReleasesMap.size

        val (bigText, hiddenReleases) = buildNotificationBody(newReleasesMap)

        var contentText = context.getString(
            R.string.event_total_new_releases_from_artists,
            totalReleases,
            totalArtists
        )
        if (hiddenReleases > 0) {
            contentText += " · " + context.getString(R.string.event_and_more_releases, hiddenReleases)
        }

        val bigTextStyle = NotificationCompat.BigTextStyle()
            .bigText(bigText)
            .setBigContentTitle(context.getString(R.string.event_new_release))
            .setSummaryText(context.getString(R.string.event_from_your_favorites_artists))

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.app_icon)
            .setContentTitle(context.getString(R.string.event_new_release))
            .setContentText(contentText)
            .setStyle(bigTextStyle)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_RECOMMENDATION)
            .setNumber(totalReleases)
            .setContentIntent(pendingIntent)
            .setAutoCancel(true)
            .build()

        runCatching {
            NotificationManagerCompat.from(context).notify(NOTIFICATION_ID, notification)
        }.onFailure {
            Timber.e(it, "NewFromArtistsWorker: unable to post notification")
        }
    }

    /**
     * Costruisce il testo espanso della notifica limitando il numero di righe
     * e restituisce anche quante uscite sono state omesse.
     */
    private fun buildNotificationBody(
        newReleasesMap: List<ArtistReleases>
    ): Pair<String, Int> {
        var lines = 0
        var shown = 0
        val total = newReleasesMap.sumOf { it.total }

        val text = buildString {
            for (releases in newReleasesMap) {
                if (lines >= MAX_RELEASE_LINES) break
                appendLine("🎤 ${releases.artistName}")
                lines++

                for (album in releases.albums) {
                    if (lines >= MAX_RELEASE_LINES) break
                    appendLine("  🎧 ${album.title.orEmpty()}")
                    lines++
                    shown++
                }
                for (single in releases.singles) {
                    if (lines >= MAX_RELEASE_LINES) break
                    appendLine("  🎵 ${single.title.orEmpty()}")
                    lines++
                    shown++
                }
            }
        }.trimEnd()

        return text to (total - shown).coerceAtLeast(0)
    }

    private fun createChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            context.getString(R.string.event_notify_channel_name_favorites_artists_updates),
            NotificationManager.IMPORTANCE_HIGH
        ).apply {
            description = context.getString(
                R.string.event_notify_channel_desc_check_new_releases_from_favorite_artists
            )
        }

        val notificationManager =
            context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        notificationManager.createNotificationChannel(channel)
    }
}

