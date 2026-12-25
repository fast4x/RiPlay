package it.fast4x.riplay

import it.fast4x.riplay.utils.appContext
import android.app.Application
import android.content.ComponentName
import android.content.pm.PackageManager
import androidx.annotation.OptIn
import androidx.core.content.pm.PackageInfoCompat
import androidx.media3.common.util.UnstableApi
import androidx.work.Constraints
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.NetworkType
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import coil.ImageLoader
import coil.ImageLoaderFactory
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.CachePolicy
import it.fast4x.environment.Environment
import it.fast4x.riplay.data.registerAndroidDatabase
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.CoilDiskCacheMaxSize
import it.fast4x.riplay.enums.DnsOverHttpsType
import it.fast4x.riplay.extensions.appforegroundtracker.AppForegroundTracker
import it.fast4x.riplay.extensions.appviewmodel.AppViewModel
import it.fast4x.riplay.extensions.appviewmodel.models.NetworkConnectivity
import it.fast4x.riplay.extensions.appviewmodel.observeNetworkType
import it.fast4x.riplay.utils.FileLoggingTree
import it.fast4x.riplay.extensions.crashreporter.CrashReporter
import it.fast4x.riplay.extensions.appsettings.AppSettingsManager
import it.fast4x.riplay.extensions.appupdate.AppUpdateTracker
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.service.RecommendationService
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.repository.UserProfileRepository
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.builders.UserProfileBuilder
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.DeepCutsStrategy
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.EraExplorerStrategy
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.ForgottenGemsStrategy
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.MBGraphWalkStrategy
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.NewReleasesStrategy
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.strategies.QualityCuratorStrategy
import it.fast4x.riplay.extensions.webdavlibrary.WebDavCredentialsProvider
import it.fast4x.riplay.extensions.musicbrainz.MusicBrainz
import it.fast4x.riplay.extensions.musicbrainz.workers.WorkScheduler
import it.fast4x.riplay.extensions.musicbrainz.workers.WorkerDependencies
import it.fast4x.riplay.musicvault.initializeMusicVault
import it.fast4x.riplay.plugins.isMusicVaultFeatureAvailable
import it.fast4x.riplay.server.installAndroidMusicAssistantBridge
import it.fast4x.riplay.server.installAndroidRelayServer
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.extensions.scheduled.workers.YouTubeSyncWorker
import it.fast4x.riplay.extensions.songmetadata.recoverMissingSongMetadata
import it.fast4x.riplay.utils.CustomHttpClient
import it.fast4x.riplay.utils.InitializeEnvironment
import it.fast4x.riplay.utils.YouTubeSyncQueue
import it.fast4x.riplay.utils.isTVDevice
import it.fast4x.riplay.utils.isValidHttpUrl
import it.fast4x.riplay.utils.applyWebViewProxy
import kotlinx.coroutines.CoroutineExceptionHandler
import kotlinx.coroutines.CoroutineName
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.OkHttp
import timber.log.Timber
import java.io.File
import java.util.concurrent.TimeUnit

class MainApplication : Application(), ImageLoaderFactory {

    // Stato condiviso accessibile ovunque, anche dai Service
    val networkConnectivity: StateFlow<NetworkConnectivity>
        field = MutableStateFlow<NetworkConnectivity>(
            NetworkConnectivity.Disconnected
        )

    private val appExceptionHandler = CoroutineExceptionHandler { _, throwable ->
        // Rete di sicurezza: un errore (tipicamente di rete) in un launch "fire and forget"
        // di questi scope non deve arrivare al CrashReporter e uccidere il processo.
        Timber.e(throwable, "MainApplication: eccezione non gestita in una coroutine di applicazione")
    }

    private val appScopeMain = CoroutineScope(
        SupervisorJob() + Dispatchers.Main + CoroutineName("AppScopeMain") + appExceptionHandler
    )
    val appScopeIO = CoroutineScope(
        SupervisorJob() + Dispatchers.IO + CoroutineName("AppScopeIO") + appExceptionHandler
    )

    val appViewModelFactory by lazy {
        AppViewModel.factory(this)
    }

    val appSettingsManager by lazy {
        AppSettingsManager()
    }

    val appearanceSettingsManager by lazy {
        it.fast4x.riplay.extensions.appearancesettings.AppearanceSettingsManager()
    }

    // Completa solo dopo che le impostazioni e le dipendenze d'avvio sono pronte.
    // Activity e PlayerService devono aspettare questo gate, non solo le query Room.
    private val settingsStartupCompleted = CompletableDeferred<Unit>()
    val isSettingsStartupCompleted: Boolean
        get() = settingsStartupCompleted.isCompleted

    suspend fun awaitSettingsStartupCompleted() = settingsStartupCompleted.await()

    // Prepara Profile Builder
    val profileBuilder = UserProfileBuilder()
    // Repository
    val profileRepository = UserProfileRepository(
        builder = profileBuilder,
    )
    //Si inizializza recommendationService senza strategie, in attesa che il db venga inizializzato in onCreate
    lateinit var recommendationService: RecommendationService


    @OptIn(UnstableApi::class)
    override fun onCreate() {
        super.onCreate()

        // AndroidX Startup (InitializationProvider) gira solo nel processo principale:
        // questo Application viene creato anche in :crash_reporter. Senza il Context,
        // DnsOverHttps di OkHttp 5.5 non riesce a leggere PublicSuffixDatabase.list
        // (usata per isPrivateHost) e lancia IllegalStateException sul lookup.
        // Inizializzare qui copre tutti i processi; nel main e' un no-op.
        OkHttp.initialize(this)

        appScopeMain.launch {
            observeNetworkType(this@MainApplication).collect {
                networkConnectivity.value = it
            }
        }

        val receiver = ComponentName(this, PlayerService::class.java)
        val pm = packageManager

        pm.setComponentEnabledSetting(
            receiver,
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED,
            PackageManager.DONT_KILL_APP
        )

        Dependencies.init(this)

        // === AMLL TTML DB (lyrics parola per parola) =========================
        // Cache su disco del modulo condiviso con il desktop: indici di
        // piattaforma (ncm/qq/am/spotify) e file TTML gia' scaricati. Nessuna
        // rete all'avvio: il modulo tocca la rete solo alla prima richiesta.
        it.fast4x.amlldb.AmllTtmlDb.cacheDir = cacheDir.resolve("amlldb")
        it.fast4x.amlldb.AmllTtmlDb.logger = { Timber.d(it) }

        // === Ottimizzazione avvio Android TV =========================================
        // Rileva il device una sola volta (isTVDevice usa globalContext(), cioè
        // Dependencies.application, disponibile da questo punto in poi).
        // Su TV la pipeline MusicBrainz (worker periodici, rebuild profilo,
        // raccomandazioni) resta disattivata: è funzionalità sperimentale destinata
        // a sviluppi futuri
        // Vantaggi su hardware TV: avvio più rapido, meno CPU/RAM/rete in background.
        val isTvDevice = isTVDevice()
        if (isTvDevice) {
            Timber.i("MainApplication: modalità TV attiva — pipeline MusicBrainz/raccomandazioni disattivata")
        }
        // Registro il builder del database v68 condiviso (KMP) per il target Android
        registerAndroidDatabase {
            androidx.room.Room.databaseBuilder(
                appContext(),
                it.fast4x.riplay.data.DatabaseInitializer::class.java,
                it.fast4x.riplay.data.DatabaseInitializer.DB_NAME
            )
        }
        AppForegroundTracker.init(this)

        // Il primo accesso a Room (comprese eventuali migrazioni) può superare
        // il timeout di input. Non attenderlo sul thread main: Activity e
        // PlayerService aspettano il gate di avvio senza bloccare il looper.
        appScopeIO.launch {
            try {
                appSettingsManager.initialize()
                appearanceSettingsManager.initialize()
                withContext(Dispatchers.Main) {
                    startAfterSettingsLoaded(isTvDevice)
                }
                // Il preriscaldamento del Vault parte con startAfterSettingsLoaded.
                // Attenderlo per un breve intervallo evita che il primo frame di
                // HomeSongs usi un URI provvisorio per i brani locali già presenti.
                // Se il provider è lento, il resolver main-safe gestisce comunque
                // il miss senza bloccare il thread UI.
                if (isMusicVaultFeatureAvailable()) {
                    withTimeoutOrNull(3_000L) {
                        it.fast4x.riplay.musicvault.MusicVaultRepository.awaitInitialResolution()
                    }
                }
            } finally {
                // Anche in caso di errore i componenti non devono restare in attesa
                // per sempre: le initialize() hanno già fallback sui valori di default.
                settingsStartupCompleted.complete(Unit)
            }
        }
    }

    /** Prosegue l'avvio dell'Application dopo il caricamento delle impostazioni. */
    private fun startAfterSettingsLoaded(isTvDevice: Boolean) {
        Environment.onDnsFallback = { previousDns, hostname, cause ->
            Timber.w(
                cause,
                "MainApplication DoH ($previousDns) failed for $hostname; falling back to system DNS"
            )
            appScopeIO.launch {
                runCatching {
                    val currentSettings = appSettingsManager.activeSettings.value
                    if (currentSettings.dnsOverHttpsType != DnsOverHttpsType.None) {
                        appSettingsManager.updateSettings(
                            currentSettings.copy(dnsOverHttpsType = DnsOverHttpsType.None)
                        )
                    }
                }.onFailure {
                    Timber.e(it, "MainApplication failed to persist DNS fallback to None")
                }
            }
        }
        val initialSettings = appSettingsManager.activeSettings.value
        val initialCustomDns = initialSettings.customDnsOverHttpsServer
            .takeIf { isValidHttpUrl(it) }
        Environment.customDnsToUse = initialCustomDns
        Environment.dnsToUse = initialSettings.dnsOverHttpsType.type

        // Proxy per le WebView impostato il prima possibile (process-wide, via androidx.webkit).
        // Le WebView (player AYP, login YouTube, ecc.) vengono create piu' tardi: applicarlo
        // qui garantisce che il proxy sia gia' attivo al primo caricamento.
        runCatching {
            applyWebViewProxy(
                proxyEnabled = initialSettings.proxyEnabled,
                host = initialSettings.proxyHostname,
                port = initialSettings.proxyPort,
                mode = initialSettings.proxyMode
            )
        }.onFailure {
            Timber.e(it, "MainApplication applyWebViewProxy failed")
        }

        /***** CRASH LOG ALWAYS ENABLED *****/
        val logDir = getLogDir()
        Thread.setDefaultUncaughtExceptionHandler(CrashReporter(logDir.absolutePath))

        /**** LOG *********/
        val logEnabled = appSettingsManager.activeSettings.value.logDebugEnabled
        initializeLog(logEnabled)

        // Server di streaming locale (Relay, modulo condiviso relayserver):
        // wiring Android (sorgente file/content, token SharedPreferences, log
        // verso Timber) PRIMA di qualunque uso di RelayManager da parte di
        // PlayerService o delle impostazioni Cast. L'avvio vero resta governato
        // dal setting streamRelayEnabled (PlayerService.startObservingSettings).
        installAndroidRelayServer(this)

        // Music Assistant (riplay-bridge): wiring Android del bridge libreria.
        // Il modulo Ktor /api/v1 viene montato NELLO STESSO application del
        // relay quando il setting maBridgeEnabled e' attivo (il toggle lo mostra
        // GeneralSettings sotto "RiPlay streaming server"). Nessuna porta in
        // piu': stessa porta e stesso token del relay. La parte Python sta nel
        // repo esterno riplay-music-assistant (provider Music Assistant).
        installAndroidMusicAssistantBridge(
            context = this,
            enabled = appSettingsManager.activeSettings.value.maBridgeEnabled,
        )

        /***** APP UPDATE *****/
        // 1) Registra il provider della versione installata per la funzione
        //    KMP condivisa installedVersionCode() (composeApp, stesso pattern
        //    di registrazione di AndroidDbRegistry per il database).
        AndroidAppVersionRegistry.provider = {
            runCatching {
                PackageInfoCompat.getLongVersionCode(
                    packageManager.getPackageInfo(packageName, 0)
                )
            }.getOrDefault(0L)
        }
        // 2) Rileva se questo processo sta partendo dopo l'applicazione di un
        //    aggiornamento (confronto lastSeenVersionCode <-> installato, log
        //    e allineamento dello stato). Sync e leggero, indipendente dal DB.
        //    Se è stato applicato un update, l'ordine è: Application.onCreate
        //    (rilevamento) -> AppUpdatedReceiver (riavvio PlayerService).
        runCatching { AppUpdateTracker.onProcessStart(this) }
            .onFailure { Timber.e("MainApplication AppUpdateTracker.onProcessStart failed: $it") }

        if (isMusicVaultFeatureAvailable()) {
            initializeMusicVault(appScopeIO, this@MainApplication)
        }

        // Carica gli accounts webdav se è abilitato
        appScopeIO.launch {
            if (!appSettingsManager.activeSettings.value.isWebDavEnabled) return@launch
            val accounts = Database.webDavAccountDao().getAll()
            WebDavCredentialsProvider.updateCredentials(accounts)
        }

        // === Coda sincronizzazione YouTube Music =============================
        // Le operazioni (like, follow, like album, playlist) che non riescono a
        // raggiungere YT vengono salvate su DB e riproposte qui: all'avvio, al
        // ritorno della connessione e periodicamente in background.
        scheduleYouTubeSyncWorker()
        appScopeIO.launch {
            runCatching { YouTubeSyncQueue.process() }
                .onFailure { Timber.e(it, "MainApplication YouTubeSyncQueue.process on start failed") }
        }
        appScopeMain.launch {
            networkConnectivity.collect { connectivity ->
                if (connectivity is NetworkConnectivity.Connected) {
                    YouTubeSyncQueue.processAsync()
                    // Recupero automatico dei metadati mancanti (artista, durata,
                    // copertina): parte all'avvio se la rete e' gia' disponibile e
                    // viene ritentato quando la connessione torna.
                    appScopeIO.launch {
                        try {
                            recoverMissingSongMetadata()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Throwable) {
                            Timber.e(e, "MainApplication: recupero metadati canzoni fallito")
                        }
                    }
                }
            }
        }

        // Strategie, viene chiamato dopo l'inizializzazione  del database
        val strategies = listOf(
            ForgottenGemsStrategy(),
            QualityCuratorStrategy(),
            DeepCutsStrategy(),
            EraExplorerStrategy(),
            MBGraphWalkStrategy(),
            NewReleasesStrategy()
        )

        // Inizializza Service con le strategie

        recommendationService = RecommendationService(
            profileRepo = profileRepository,
            strategies = strategies,
        )

        // Inizializza WorkerDependencies
        WorkerDependencies.initialize(
            database = Database,
            mbClient = MusicBrainz(),
            profileRepository = profileRepository
        )

        // Schedula job periodici (pipeline MusicBrainz/profilo).
        // Su TV non si schedula nulla e si annullano i job eventualmente
        // persistiti da versioni precedenti (WorkManager li conserva
        // anche tra riavvii e aggiornamenti dell'app).
        // Stesso comportamento quando l'utente disattiva MusicBrainz
        // dall'impostazione in GeneralSettings: nessuna chiamata di rete
        // né lavoro periodico della pipeline.
        val musicBrainzEnabled = initialSettings.isEnabledMusicBrainz
        if (isTvDevice) {
            try {
                WorkScheduler.cancelAllForTv(this)
            } catch (e: Exception) {
                Timber.e("MainApplication WorkScheduler.cancelAllForTv error...")
            }
        } else if (musicBrainzEnabled) {
            try {
                WorkScheduler.scheduleAll(this)
            } catch (e: Exception) {
                Timber.e("MainApplication WorkScheduler.scheduleAll error...")
            }
        } else {
            Timber.i("MainApplication: MusicBrainz disattivato — pipeline/worker non schedulati")
            try {
                WorkScheduler.cancelAll(this, reason = "MusicBrainz disattivato")
            } catch (e: Exception) {
                Timber.e("MainApplication WorkScheduler.cancelAll error...")
            }
        }

        // Reagisce ai cambi dell'impostazione senza riavvio: quando si
        // abilita MusicBrainz si rischedula la pipeline, quando si disabilita
        // si annullano i job persistenti. `drop(1)` salta il valore iniziale
        // già gestito sopra; su TV la pipeline resta sempre spenta.
        appScopeMain.launch {
            appSettingsManager.activeSettings
                .map { it.isEnabledMusicBrainz }
                .distinctUntilChanged()
                .drop(1)
                .collect { enabled ->
                    if (isTvDevice) return@collect
                    try {
                        if (enabled) {
                            WorkScheduler.scheduleAll(this@MainApplication)
                        } else {
                            WorkScheduler.cancelAll(
                                this@MainApplication,
                                reason = "MusicBrainz disattivato"
                            )
                        }
                    } catch (e: Exception) {
                        Timber.e(e, "MainApplication: aggiornamento worker MusicBrainz fallito")
                    }
                }
        }

        // Avvia caricamento profilo + refresh UI
        // Su TV questo blocco è saltato: loadFromDb/rebuildFull/refreshAll
        // lavorano per le raccomandazioni (non renderizzate su TV) e il
        // rebuild è tra le operazioni più pesanti dell'avvio.
        if (!isTvDevice) {
            appScopeIO.launch {
                profileRepository.loadFromDb()

                // Se il profilo è vecchio (>24h) o non c'è, forza rebuild
                val lastRefresh = profileRepository.profile.value?.lastRefreshedAt ?: 0L
                val now = System.currentTimeMillis()
                val oneDayMs = 24L * 3600 * 1000

                if (now - lastRefresh > oneDayMs) {
                    profileRepository.rebuildFull()
                }

                recommendationService.refreshAll()


                //NewReleasesFetcher().fetch()
                //profileRepository.rebuildFull()

            }
        }


        /*
        appScopeIO.launch {
            val backfiller = NatureBackfiller()
            val result = backfiller.backfillAll()
            Timber.tag("REC_DEBUG").d("Nature backfill: $result")

            // Verifica artisti riclassificati
            val humanCount = Database.artistDao().getArtistsByNature(ArtistNature.HUMAN).size
            val aiCount = Database.artistDao().getArtistsByNature(ArtistNature.AI_GENERATED).size
            Timber.tag("REC_DEBUG").d("After reclassify: HUMAN=$humanCount, AI=$aiCount")

            // Refresh recommendations
            recommendationService.refreshAll()
            delay(500)

            // Verifica nature nei suggerimenti
            val sections = recommendationService.sections.value
            sections.forEach { section ->
                Timber.tag("REC_DEBUG").d("=== ${section.id} ===")
                section.items.take(3).forEach { item ->
                    Timber.tag("REC_DEBUG").d("  • ${item.primaryTitle}")
                    Timber.tag("REC_DEBUG")
                        .d("    artist=${item.artist?.name}, nature=${item.artist?.nature}")
                    Timber.tag("REC_DEBUG")
                        .d("    album=${item.album?.title}, nature=${item.album?.nature}")
                }
            }
        }

         */

        // Reload profilo + refresh UI successivo (su TV saltato)
        if (!isTvDevice) {
            appScopeIO.launch {
                profileRepository.loadFromDb()
                recommendationService.refreshAll()
            }
        }


        /*
        appScopeIO.launch {
            recommendationService.refreshAll()
            delay(500)

            val sections = recommendationService.sections.value
            sections.forEach { section ->
                Timber.tag("REC_DEBUG").d("=== ${section.id} ===")
                section.items.take(3).forEach { item ->
                    val artistNature = item.artist?.nature
                    val albumNature = item.album?.nature
                    Timber.tag("REC_DEBUG").d("  • ${item.primaryTitle}")
                    Timber.tag("REC_DEBUG")
                        .d("    artist=${item.artist?.name}, nature=$artistNature")
                    Timber.tag("REC_DEBUG").d("    album=${item.album?.title}, nature=$albumNature")
                }
            }
        }
        */

        /*
        appScopeIO.launch {
            Timber.tag("REC_DEBUG").d("=== NATURE DATA CHECK ===")

            // Artisti con nature != UNKNOWN
            val aiArtists = Database.artistDao().getArtistsByNature(ArtistNature.AI_GENERATED)
            val humanArtists = Database.artistDao().getArtistsByNature(ArtistNature.HUMAN)
            val compilationArtists = Database.artistDao().getArtistsByNature(ArtistNature.COMPILATION)
            Timber.tag("REC_DEBUG")
                .d("Artists: AI=${aiArtists.size}, HUMAN=${humanArtists.size}, COMPILATION=${compilationArtists.size}")

            // Album con nature != UNKNOWN
            val albumStats = Database.getInstance.openHelper.readableDatabase.query("""
        SELECT nature, COUNT(*) FROM Album WHERE nature != 'UNKNOWN' GROUP BY nature
    """.trimIndent()).use { cursor ->
                val map = mutableMapOf<String, Int>()
                while (cursor.moveToNext()) {
                    map[cursor.getString(0)] = cursor.getInt(1)
                }
                map
            }
            Timber.tag("REC_DEBUG").d("Album natures: $albumStats")

            // MBAlbum con nature
            val mbStats = Database.getInstance.openHelper.readableDatabase.query("""
        SELECT nature, COUNT(*) FROM mb_album WHERE nature != 'UNKNOWN' GROUP BY nature
    """.trimIndent()).use { cursor ->
                val map = mutableMapOf<String, Int>()
                while (cursor.moveToNext()) {
                    map[cursor.getString(0)] = cursor.getInt(1)
                }
                map
            }
            Timber.tag("REC_DEBUG").d("MBAlbum natures: $mbStats")
        }

         */

        /*
        appScopeIO.launch {
            Timber.tag("REC_DEBUG").d("=== NATURE BACKFILL START ===")

            val backfiller = NatureBackfiller()
            val result = backfiller.backfillAll()

            Timber.tag("REC_DEBUG").d("=== NATURE BACKFILL DONE ===")
            Timber.tag("REC_DEBUG").d("Artists classified: ${result.artistsClassified}")
            Timber.tag("REC_DEBUG").d("Albums classified: ${result.albumsClassified}")
            Timber.tag("REC_DEBUG").d("MBAlbums classified: ${result.mbAlbumsClassified}")

            // Verifica campionamento AI artists
            val aiArtists = Database.artistDao().getArtistsByNature(ArtistNature.AI_GENERATED)
            Timber.tag("REC_DEBUG").d("=== AI ARTISTS FOUND: ${aiArtists.size} ===")
            aiArtists.take(5).forEach {
                Timber.tag("REC_DEBUG").d("  🤖 ${it.name} (genres: ${it.genres?.take(3)})")
            }

            // Verifica campionamento Human artists
            val humanArtists = Database.artistDao().getArtistsByNature(ArtistNature.HUMAN)
            Timber.tag("REC_DEBUG").d("=== HUMAN ARTISTS SAMPLE ===")
            humanArtists.take(3).forEach {
                Timber.tag("REC_DEBUG").d("  🎸 ${it.name}")
            }
        }
        */

        /*
        // Genera struttura db
        appScopeIO.launch {
            val db = Database.getInstance.openHelper.readableDatabase

            // 1. Versione DB
            val versionCursor = db.query("PRAGMA user_version")
            versionCursor.use {
                if (it.moveToFirst()) Timber.tag("DB_DEBUG").d("DB version: ${it.getInt(0)}")
            }

            // 2. Tutte le tabelle
            val tablesCursor = db.query(
                "SELECT name FROM sqlite_master WHERE type='table' ORDER BY name"
            )
            Timber.tag("DB_DEBUG").d("=== TABELLE ===")
            tablesCursor.use {
                while (it.moveToNext()) Log.d("DB_DEBUG", "  - '${it.getString(0)}'")
            }

            // 3. Verifica song_artist_cross_ref esiste
            val crossRefCursor = db.query("PRAGMA table_info(song_artist_cross_ref)")
            val cols = mutableListOf<String>()
            crossRefCursor.use {
                while (it.moveToNext()) cols.add(it.getString(1))
            }
            Timber.tag("DB_DEBUG").d("song_artist_cross_ref columns: $cols")

            // 4. Verifica count righe
            try {
                val countCursor = db.query("SELECT COUNT(*) FROM song_artist_cross_ref")
                countCursor.use {
                    if (it.moveToFirst()) Timber.tag("DB_DEBUG")
                        .d("cross_ref rows: ${it.getInt(0)}")
                }
            } catch (e: Exception) {
                Timber.tag("DB_DEBUG").d("cross_ref table MISSING: ${e.message}")
            }

            // 5. Verifica campi nuovi su Artist
            val artistCursor = db.query("PRAGMA table_info(Artist)")
            val artistCols = mutableListOf<String>()
            artistCursor.use {
                while (it.moveToNext()) artistCols.add(it.getString(1))
            }
            Timber.tag("DB_DEBUG").d("Artist has mbId: ${"mbId" in artistCols}")
            Timber.tag("DB_DEBUG")
                .d("Artist has youtubeChannelId: ${"youtubeChannelId" in artistCols}")
            Timber.tag("DB_DEBUG").d("Artist has nature: ${"nature" in artistCols}")
        }

         */

        /*
        // Verifica tutte le strategie e le sezioni create
        appScopeIO.launch {
            profileRepository.loadFromDb()
            recommendationService.refreshAll()
            delay(500)

            val sections = recommendationService.sections.value
            sections.forEach { section ->
                Timber.tag("REC_DEBUG").d("Strategy ${section.id}: ${section.items.size} items")
                section.items.take(3).forEach { item ->
                    // ★ Verifica che artist non sia null per ForgottenGems
                    Timber.tag("REC_DEBUG")
                        .d( "  • ${item.primaryTitle} by ${item.primarySubtitle.ifBlank { "?" }} — score=${item.score}")
                    item.reasons.firstOrNull()?.let { Timber.tag("REC_DEBUG").d("      - $it") }
                }
            }
        }

         */

        /*
        appScopeIO.launch {
            Timber.tag("REC_DEBUG").d("=== ROBUST SEQUENCE ===")
            // Step 1: Carica profilo esistente
            profileRepository.loadFromDb()
            Timber.tag("REC_DEBUG")
                .d("Step 1: Profile loaded: ${profileRepository.profile.value != null}")

            // Step 2: Popola mbId per top artisti del profilo ATTUALE
            val mbIdBackfiller = ArtistMbIdBackfiller()
            val mbIdResult = mbIdBackfiller.backfill(limit = 50)
            Timber.tag("REC_DEBUG").d("Step 2: mbId backfill: $mbIdResult")
            Timber.tag("REC_DEBUG").d("Artists with mbId: ${Database.artistDao().countWithMbId()}")

            // Step 3: Rebuild profilo (ora include artisti con mbId)
            profileRepository.rebuildFull()
            Timber.tag("REC_DEBUG").d("Step 3: Rebuild done")
            Timber.tag("REC_DEBUG")
                .d("Top artists: ${profileRepository.profile.value?.topArtists?.size}")
            Timber.tag("REC_DEBUG").d(
                "Top 5 with mbId: ${
                profileRepository.profile.value?.topArtists?.take(10)
                    ?.count { !it.artistId.startsWith("virtual::") }
            }")

            // Step 4: Fetch relations SOLO per artisti con mbId
            val relFetcher = ArtistRelationFetcher()
            val relResult = relFetcher.fetch(topArtistsCount = 20)
            Log.d("REC_DEBUG", "Step 4: Relations: $relResult")

            // Step 5: Refresh strategies
            recommendationService.refreshAll()
            delay(500)

            val sections = recommendationService.sections.value
            sections.forEach { section ->
                Timber.tag("REC_DEBUG").d("Strategy ${section.id}: ${section.items.size} items")
                section.items.take(3).forEach { item ->
                    Timber.tag("REC_DEBUG")
                        .d("  • ${item.primaryTitle} by ${item.artist?.name} — score=${item.score}")
                    item.reasons.take(2).forEach { r ->
                        Timber.tag("REC_DEBUG").d("      - $r")
                    }
                }
            }
        }

         */



//        val backfillRequest = OneTimeWorkRequestBuilder<MBMetadataBackfillWorker>()
//            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
//            .build()
//        WorkManager.getInstance(this).enqueueUniqueWork(
//            "mb_backfill",
//            ExistingWorkPolicy.KEEP,
//            backfillRequest
//        )

    }

    override fun onTerminate() {
        super.onTerminate()
        appScopeMain.cancel()
    }

    override fun newImageLoader(): ImageLoader {
        val coilCustomDiskCache = appSettingsManager.activeSettings.value.coilCustomDiskCache * 1000 * 1000L //preferences.getInt(COIL_CUSTOM_DISK_CACHE.key, 128) * 1000 * 1000L
        val coilDiskCacheMaxSize = appSettingsManager.activeSettings.value.coilDiskCacheMaxSize //preferences.getEnum(COIL_DISK_CACHE_MAX_SIZE.key,CoilDiskCacheMaxSize.`128MB`)
        val usePlaceholder = appSettingsManager.activeSettings.value.usePlaceholderInImageLoader //preferences.getBoolean(USE_PLACEHOLDER_IN_IMAGE_LOADER.key, true)
        val coilCacheSize = when (coilDiskCacheMaxSize) {
            CoilDiskCacheMaxSize.Custom -> coilCustomDiskCache
            else -> coilDiskCacheMaxSize.bytes
        }

        return ImageLoader.Builder(this)
            // Usa il client OkHttp condiviso dell'app: stessi timeout, proxy, DoH e logging.
            // La variante senza HTTP cache evita il doppio caching (Coil ha già la sua DiskCache).
            // Si usa l'overload lazy di callFactory: è quello raccomandato da Coil perché
            // il client viene creato alla prima richiesta di rete (background thread) e non
            // durante il primo accesso al loader sul main thread.
            .callFactory { CustomHttpClient.okHttpClientWithoutCache }
            .crossfade(true)
            //.allowHardware(if (isAtLeastAndroid8) true else false)
            //.bitmapConfig(if (isAtLeastAndroid8) Bitmap.Config.HARDWARE else Bitmap.Config.ARGB_8888)
            //.networkCachePolicy(CachePolicy.ENABLED)
            .respectCacheHeaders(false)
            .error(R.drawable.noimage)
            .fallback(R.drawable.noimage)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .memoryCache(
                MemoryCache.Builder(this)
                    .maxSizePercent(0.25)
                    .build()
            )
            .diskCachePolicy(CachePolicy.ENABLED)
            .diskCache(
                DiskCache.Builder()
                    .directory(cacheDir.resolve("coil"))
                    .maxSizeBytes(
                        if (coilCacheSize == 0L) CoilDiskCacheMaxSize.`128MB`.bytes
                        else coilCacheSize
                    )
                    .build()
            )
            .apply {
                if (usePlaceholder) {
                    placeholder(R.drawable.loader)
                }
            }
            .build()
    }

    /**
     * Schedula (in modo idempotente) il worker periodico che tenta di svuotare
     * la coda di sincronizzazione YouTube Music quando torna la rete.
     */
    private fun scheduleYouTubeSyncWorker() {
        try {
            val workManager = WorkManager.getInstance(this)
            val request = PeriodicWorkRequestBuilder<YouTubeSyncWorker>(
                1, TimeUnit.HOURS
            )
                .setConstraints(
                    Constraints.Builder()
                        .setRequiredNetworkType(NetworkType.CONNECTED)
                        .build()
                )
                .build()
            workManager.enqueueUniquePeriodicWork(
                "youtube_sync_queue",
                ExistingPeriodicWorkPolicy.KEEP,
                request
            )
        } catch (e: Exception) {
            Timber.e(e, "MainApplication scheduleYouTubeSyncWorker failed")
        }
    }


    private fun getLogDir(): File {
        val logDir = filesDir.resolve("logs")
        if (!logDir.exists()) {
            logDir.mkdirs()
        }

        return logDir
    }

    fun initializeLog(logEnabled: Boolean) {
        android.util.Log.d("MainApplication", "Log enabled setting: $logEnabled")
        if (logEnabled) {
            val logDir = getLogDir()
            val logFile = File(logDir, "RiPlay_log.txt")
            // Pianta l'albero personalizzato
            Timber.plant(FileLoggingTree(logFile))
            Timber.d("MainApplication Log enabled at ${logDir.absolutePath}")
        } else {
            // Rimuove tutti gli alberi precedenti e pianta solo quello di debug (Logcat)
            Timber.uprootAll()
            Timber.plant(Timber.DebugTree())
        }
    }

}

object Dependencies {
    lateinit var application: MainApplication
        private set

    internal fun init(application: MainApplication) {
        this.application = application

        InitializeEnvironment( this.application ) // android initialization

    }
}
