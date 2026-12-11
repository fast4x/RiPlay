package it.fast4x.riplay.ui.components.tab

import android.content.ActivityNotFoundException
import android.content.Context
import android.net.Uri
import androidx.activity.compose.ManagedActivityResultLauncher
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.github.doyaaaaaken.kotlincsv.dsl.csvReader
import it.fast4x.riplay.Dependencies
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.R
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.data.models.Album
import it.fast4x.riplay.data.models.Artist
import it.fast4x.riplay.ui.components.tab.toolbar.Descriptive
import it.fast4x.riplay.ui.components.tab.toolbar.MenuIcon
import it.fast4x.riplay.utils.ExternalImportProgress
import it.fast4x.riplay.utils.ExternalImportResult
import it.fast4x.riplay.utils.ExternalTrackMeta
import it.fast4x.riplay.utils.findMatchingSong
import it.fast4x.riplay.utils.formatAsDuration
import it.fast4x.riplay.utils.getFileNameFromUri
import it.fast4x.riplay.utils.toSong
import it.fast4x.spotifymeta.SpotifyMeta
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber

class ImportSongsFromSpotifyCSV private constructor(
    private val launcher: ManagedActivityResultLauncher<Array<String>, Uri?>
) : Descriptive, MenuIcon {

    // Struttura dati per svuotare il CSV in modo sincrono e sicuro
    private data class CsvRowData(
        val rawRowMap: Map<String, String>
    )

    companion object {

        // Colonne minime utilizzate per riconoscere la struttura del file
        private const val COLUMN_TRACK_URI = "Track URI"
        private const val COLUMN_TRACK_NAME = "Track Name"
        private const val COLUMN_TITLE = "Title"

        /**
         * Durata dichiarata dalla riga del CSV esterno (fonte Spotify/Exportify).
         * Exportify scrive la colonna "Track Duration (ms)"; altre fonti usano "Duration (ms)".
         * Prima del fix veniva letta solo "Duration (ms)" e con un CSV Exportify la durata
         * risultava 0:00 per ogni traccia.
         *
         * @return i millisecondi della prima colonna con un numero valido, altrimenti null.
         */
        internal fun spotifyCsvDurationMs(row: Map<String, String>): Long? =
            row["Track Duration (ms)"]?.toLongOrNull()
                ?: row["Duration (ms)"]?.toLongOrNull()

        /**
         * Eccezione interna usata per interrompere l'importazione riportando
         * l'id della stringa da mostrare all'utente tramite SmartMessage.
         */
        private class CsvImportException(val userMessageResId: Int) : Exception()

        /**
         * Verifica che l'intestazione del CSV contenga le colonne minime di
         * uno dei due formati gestiti da questo importer:
         * - formato Spotify (Exportify): "Track URI" + "Track Name"
         * - formato RiPlay generico:     "Title" oppure "Track Name"
         *
         * Se la struttura non è riconosciuta l'importazione viene interrotta
         * prima di toccare il database e l'utente riceve un messaggio di errore.
         */
        private fun isStructureSupported(header: Map<String, String>): Boolean =
            if (header.containsKey(COLUMN_TRACK_URI))
                header.containsKey(COLUMN_TRACK_NAME)
            else
                header.containsKey(COLUMN_TITLE) || header.containsKey(COLUMN_TRACK_NAME)

        /**
         * 1. Fase di lettura e parsing sincrona: il file viene letto per intero
         *    e l'inputStream viene chiuso immediatamente.
         *    Qualunque problema di lettura o di interpretazione del CSV viene
         *    convertito in CsvImportException con un messaggio comprensibile.
         */
        private fun readCsvRows(context: Context, uri: Uri): List<CsvRowData> {
            try {
                val inputStream = context.contentResolver.openInputStream(uri)
                    ?: throw CsvImportException(R.string.error_import_unreadable_file)

                val parsedRows = mutableListOf<CsvRowData>()
                inputStream.use { input ->
                    csvReader().open(input) {
                        readAllWithHeaderAsSequence().forEach { row ->
                            parsedRows.add(CsvRowData(rawRowMap = row))
                        }
                    }
                }
                return parsedRows
            } catch (e: CsvImportException) {
                throw e
            } catch (e: Throwable) {
                // File non leggibile, non testuale o CSV malformato: niente crash,
                // l'errore viene loggato e segnalato all'utente
                Timber.e(e, "ImportSongsFromSpotifyCSV: unable to read or parse the csv file")
                throw CsvImportException(R.string.error_import_unreadable_file)
            }
        }

        /**
         * Esito dell'elaborazione di una singola riga del CSV.
         */
        private enum class RowOutcome { Skipped, Imported, Converted }

        /**
         * 2. Elaborazione di una singola riga del CSV.
         *
         * Quando [autoMatch] e' attivo e la riga proviene da Spotify, il brano viene
         * cercato su YouTube Music: se il match va a buon fine viene salvata la traccia
         * YouTube, altrimenti resta il segnaposto `spotify:track:` (convertibile a mano).
         *
         * @return l'esito reale della riga: scartata, importata o convertita
         * @throws Throwable eventuali errori imprevisti, gestiti riga per riga dal chiamante
         */
        private suspend fun processRow(
            index: Int,
            rowData: CsvRowData,
            fileName: String?,
            autoMatch: Boolean,
            beforeTransaction: suspend (Int, Map<String, String>, String?) -> Unit,
            afterTransaction: (Int, Song, Album, List<Artist>) -> Unit
        ): RowOutcome {
            val row = rowData.rawRowMap

            beforeTransaction(index, row, fileName)

            // Rilevamento del formato: controlliamo se esiste "Track URI" (Spotify)
            val isSpotifyFormat = row.containsKey(COLUMN_TRACK_URI)

            var song: Song? = null
            var album: Album? = null
            var artists: List<Artist> = emptyList()
            var spotifyTrackId: String? = null
            var rawTitle = ""
            var artistsText = ""
            var durationMs: Long? = null
            // Flag "explicit" dichiarato dalla fonte esterna (Spotify/CSV)
            var csvExplicit = false

            if (isSpotifyFormat) {
                csvExplicit = row["Explicit"] == "true"
                val explicitPrefix = if (csvExplicit) "e:" else ""

                val mediaId = row[COLUMN_TRACK_URI]?.trim().orEmpty()
                val title = row[COLUMN_TRACK_NAME]?.trim().orEmpty()

                // Dati essenziali mancanti: la riga viene scartata senza interrompere l'importazione
                if (mediaId.isBlank() || title.isBlank()) return RowOutcome.Skipped

                // Gestione Artisti: Spotify usa "Artist Name(s)"
                artistsText = row["Artist Name(s)"].orEmpty()

                // Gestione Durata: Exportify usa "Track Duration (ms)", altre fonti "Duration (ms)"
                durationMs = spotifyCsvDurationMs(row)
                val durationText = formatAsDuration(durationMs ?: 0L)

                rawTitle = title
                spotifyTrackId = mediaId.split(":").lastOrNull()

                song = Song(
                    id = mediaId,
                    title = explicitPrefix + title,
                    artistsText = artistsText,
                    durationText = durationText,
                    thumbnailUrl = null,
                    totalPlayTimeMs = 1L
                )

                // Album
                album = Album(
                    id = "",
                    title = row["Album Name"]
                )

                // Artisti
                artists = row["Artist Name(s)"]
                    ?.split(",")
                    ?.map { name -> Artist(id = "", name = name.trim()) }
                    ?: emptyList()

            } else {
                val explicitPrefix = if (row["Explicit"] == "true") "e:" else ""
                val pseudoMediaId = (row[COLUMN_TRACK_NAME].orEmpty() + row["Artist Name(s)"].orEmpty())
                    .filter { it.isLetterOrDigit() }
                val title = (row[COLUMN_TITLE] ?: row[COLUMN_TRACK_NAME])?.trim().orEmpty()

                // Titolo assente: la riga viene scartata senza interrompere l'importazione
                if (title.isBlank()) return RowOutcome.Skipped

                val mediaId = row["MediaId"]?.trim()?.takeIf { it.isNotBlank() } ?: pseudoMediaId
                if (mediaId.isBlank()) return RowOutcome.Skipped

                rawTitle = title
                artistsText = row["Artists"] ?: row["Artist Name(s)"] ?: ""

                // Tenta prima la colonna "Duration" (testo), poi "Track Duration (ms)"
                val durationText = row["Duration"]
                    ?: formatAsDuration(row["Track Duration (ms)"]?.toLongOrNull() ?: 0L)

                song = Song(
                    id = mediaId,
                    title = explicitPrefix + title,
                    artistsText = artistsText,
                    durationText = durationText,
                    thumbnailUrl = row["ThumbnailUrl"].orEmpty(),
                    totalPlayTimeMs = 1L
                )

                album = Album(
                    id = row["AlbumId"].orEmpty(),
                    title = row["AlbumTitle"]
                )

                val artistNames = row["Artists"]?.split(",")
                val artistIds = row["ArtistIds"]?.split(",")
                val mutableArtists = mutableListOf<Artist>()
                if (artistIds != null && artistNames != null && artistIds.size == artistNames.size) {
                    for (idx in artistIds.indices) {
                        val artistId = artistIds.getOrNull(idx)?.trim()
                        val artistName = artistNames.getOrNull(idx)?.trim()
                        if (!artistId.isNullOrBlank()) {
                            mutableArtists.add(
                                Artist(
                                    id = artistId,
                                    name = artistName.orEmpty()
                                )
                            )
                        }
                    }
                }
                artists = mutableArtists
            }

            val baseSong = song ?: return RowOutcome.Skipped
            val baseAlbum = album ?: return RowOutcome.Skipped

            // 3. Match automatico su YouTube Music (solo formato Spotify).
            //    Protetto: un problema di rete non deve interrompere l'importazione.
            //    Se il brano non viene trovato resta il segnaposto `spotify:track:`,
            //    convertibile in un secondo momento dall'icona presente in SongItem.
            val match = if (autoMatch && isSpotifyFormat) {
                try {
                    findMatchingSong(
                        ExternalTrackMeta(
                            title = rawTitle,
                            artist = artistsText,
                            durationMs = durationMs
                        )
                    )
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Timber.w(e, "ImportSongsFromSpotifyCSV: match lookup failed for $rawTitle")
                    null
                }
            } else null

            var finalSong = baseSong
            var outcome = RowOutcome.Imported

            if (match != null) {
                // Il flag explicit della playlist viene conservato in OR con quello
                // del video YouTube (vedi MatchedTrack.toSong)
                finalSong = match.toSong(explicit = csvExplicit)
                outcome = RowOutcome.Converted
            } else if (isSpotifyFormat) {
                // 4. Nessun match: recupero della copertina di Spotify per il segnaposto.
                //    Chiamata di rete 'suspend' integrata nel flusso lineare, protetta:
                //    un problema di rete non deve interrompere l'importazione.
                val trackId = spotifyTrackId
                if (!trackId.isNullOrBlank()) {
                    val url = try {
                        SpotifyMeta.oEmbedInfo(trackId).getOrNull()?.thumbnailUrl
                    } catch (e: Exception) {
                        Timber.w(e, "ImportSongsFromSpotifyCSV: cover lookup failed for $trackId")
                        null
                    }
                    if (!url.isNullOrEmpty()) {
                        finalSong = finalSong.copy(thumbnailUrl = url)
                        Timber.d("ImportPlaylist Cover for ${finalSong.title}: $url")
                    }
                }
            }

            // 5. Finalizzazione transazione e scrittura sincrona nel DB.
            //    afterTransaction può lanciare eccezioni (es. DB): sono gestite
            //    dal chiamante, che scarta la singola riga senza crashare.
            afterTransaction(index, finalSong, baseAlbum, artists)

            try {
                Database.upsert(finalSong)
                Timber.d("ImportSongsFromSpotifyCSV saved in the db: ${finalSong.title}")
            } catch (e: Exception) {
                Timber.e(e, "ImportSongsFromSpotifyCSV: db write failed for: ${finalSong.title}")
            }

            return outcome
        }

        private fun openFile(
            uri: Uri,
            externalScope: CoroutineScope, // Sfrutta lo scope persistente a livello applicazione
            autoMatch: Boolean,
            beforeTransaction: suspend (Int, Map<String, String>, String?) -> Unit = { _, _, _ -> },
            afterTransaction: (Int, Song, Album, List<Artist>) -> Unit = { _, _, _, _ -> },
            onProgress: ((ExternalImportProgress) -> Unit)? = null,
            onFinished: ((ExternalImportResult) -> Unit)? = null
        ) {
            externalScope.launch(Dispatchers.IO) {
                val context = appContext().applicationContext

                // Il dialog di avanzamento appare subito, prima del primo brano elaborato
                runCatching {
                    onProgress?.invoke(ExternalImportProgress(current = 0, total = 0))
                }

                var errorResId: Int? = null
                var totalCount = 0      // righe lette dal file
                var importedCount = 0   // righe importate con successo
                var convertedCount = 0  // righe convertite in una traccia YouTube
                var skippedCount = 0    // righe scartate perché prive dei dati essenziali
                var failedCount = 0     // righe interrotte da errori imprevisti

                try {
                    // Nome file: solo informativo, un eventuale errore non deve bloccare l'import
                    val fileName = try {
                        context.getFileNameFromUri(uri)
                    } catch (e: Exception) {
                        Timber.w(e, "ImportSongsFromSpotifyCSV: unable to resolve file name")
                        null
                    }

                    // 1. Fase di parsing sincrona e rapida: chiude l'inputStream immediatamente
                    val parsedRows = readCsvRows(context, uri)
                    totalCount = parsedRows.size

                    if (parsedRows.isEmpty()) {
                        // Il file è vuoto o non contiene alcuna riga di dati
                        throw CsvImportException(R.string.error_import_empty_file)
                    }

                    // 2. Verifica della struttura: senza le colonne minime l'operazione
                    //    viene interrotta subito e segnalata all'utente
                    if (!isStructureSupported(parsedRows.first().rawRowMap)) {
                        throw CsvImportException(R.string.error_import_invalid_structure)
                    }

                    // 3. Fase asincrona e sequenziale sul pool di thread IO globale.
                    //    Ogni riga è protetta: un errore su una riga non blocca
                    //    né le altre né l'applicazione.
                    parsedRows.forEachIndexed { index, rowData ->
                        try {
                            when (processRow(index, rowData, fileName, autoMatch, beforeTransaction, afterTransaction)) {
                                RowOutcome.Converted -> {
                                    importedCount++
                                    convertedCount++
                                }
                                RowOutcome.Imported -> importedCount++
                                RowOutcome.Skipped -> skippedCount++
                            }
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            failedCount++
                            Timber.e(e, "ImportSongsFromSpotifyCSV: row ${index + 1} skipped due to an error")
                        }

                        // 4. Avanzamento: un errore nella ui non deve interrompere l'importazione
                        runCatching {
                            onProgress?.invoke(
                                ExternalImportProgress(
                                    current = index + 1,
                                    total = parsedRows.size,
                                    trackName = rowData.rawRowMap[COLUMN_TRACK_NAME]
                                        ?: rowData.rawRowMap[COLUMN_TITLE]
                                )
                            )
                        }.onFailure {
                            Timber.w(it, "ImportSongsFromSpotifyCSV: progress callback failed")
                        }
                    }

                    // Nessun brano importato: la struttura di fatto non è utilizzabile
                    if (importedCount == 0) {
                        errorResId =
                            if (failedCount > 0) R.string.error_import_failed
                            else R.string.error_import_invalid_structure
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: CsvImportException) {
                    Timber.w("ImportSongsFromSpotifyCSV: import aborted (${e.userMessageResId})")
                    errorResId = e.userMessageResId
                } catch (e: Throwable) {
                    Timber.e(e, "ImportSongsFromSpotifyCSV: unexpected error during import")
                    errorResId = R.string.error_import_failed
                }

                val result = ExternalImportResult(
                    imported = importedCount,
                    converted = convertedCount,
                    toConvert = importedCount - convertedCount,
                    skipped = skippedCount,
                    failed = failedCount,
                    total = totalCount,
                    error = errorResId?.let { resId ->
                        runCatching { context.resources.getString(resId) }.getOrNull()
                    }
                )

                // 5. Feedback all'utente, sempre sul main thread
                withContext(Dispatchers.Main) {
                    if (onFinished != null) {
                        runCatching { onFinished.invoke(result) }
                            .onFailure { Timber.w(it, "ImportSongsFromSpotifyCSV: finish callback failed") }
                    } else {
                        val failureMessage = result.error
                        val message = when {
                            failureMessage != null -> failureMessage
                            importedCount > 0 && (skippedCount + failedCount) > 0 ->
                                context.resources.getString(
                                    R.string.info_import_completed_with_skipped,
                                    importedCount,
                                    skippedCount + failedCount
                                )
                            importedCount > 0 ->
                                context.resources.getString(R.string.info_import_completed, importedCount)
                            else ->
                                context.resources.getString(R.string.error_import_invalid_structure)
                        }
                        SmartMessage(message, type = if (importedCount > 0) PopupType.Success else PopupType.Warning, context = context)
                    }
                }
            }
        }

        @JvmStatic
        @Composable
        fun init(
            beforeTransaction: suspend (Int, Map<String, String>, String?) -> Unit = { _,_,_ -> },
            afterTransaction: ( Int, Song, Album, List<Artist> ) -> Unit = { _,_,_,_ -> },
            autoMatch: Boolean = false,
            onProgress: ((ExternalImportProgress) -> Unit)? = null,
            onFinished: ((ExternalImportResult) -> Unit)? = null
        ) = ImportSongsFromSpotifyCSV(
            rememberLauncherForActivityResult(
                ActivityResultContracts.OpenDocument()
            ) { uri ->
                if (uri == null) return@rememberLauncherForActivityResult

                // Aggancio diretto allo scope globale condiviso a livello di applicazione
                val appScopeIO = Dependencies.application.appScopeIO
                openFile(
                    uri = uri,
                    externalScope = appScopeIO,
                    autoMatch = autoMatch,
                    beforeTransaction = beforeTransaction,
                    afterTransaction = afterTransaction,
                    onProgress = onProgress,
                    onFinished = onFinished
                )
            }
        )
    }

    override val messageId: Int = R.string.import_playlist
    override val iconId: Int = R.drawable.resource_import
    override val menuIconTitle: String
        @Composable
        get() = stringResource(messageId)

    override fun onShortClick() {
        try {
            launcher.launch(arrayOf("text/csv", "text/comma-separated-values"))
        } catch (_: ActivityNotFoundException) {
            SmartMessage(appContext().resources.getString(R.string.info_not_find_app_open_doc),
                type = PopupType.Warning, context = appContext())
        }
    }
}
