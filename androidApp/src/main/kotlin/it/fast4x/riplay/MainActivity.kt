package it.fast4x.riplay

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.content.ComponentName
import android.app.PendingIntent
import android.content.Intent
import android.content.ServiceConnection
import android.content.pm.ActivityInfo
import android.content.pm.PackageManager
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.hardware.Sensor
import android.hardware.SensorEvent
import android.hardware.SensorEventListener
import android.hardware.SensorManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.os.IBinder
import android.view.ViewGroup
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.WindowManager
import android.widget.FrameLayout
import androidx.activity.OnBackPressedCallback
import androidx.activity.SystemBarStyle
import androidx.activity.compose.PredictiveBackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.appcompat.app.AppCompatDelegate
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.SharedTransitionLayout
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.add
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBars
import androidx.compose.material.ExperimentalMaterialApi
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.LocalRippleConfiguration
import androidx.compose.material3.RippleConfiguration
import androidx.compose.material3.Surface
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.focus.onFocusEvent
import androidx.compose.ui.platform.LocalFocusManager
import it.fast4x.riplay.ui.components.tv.LocalIsTv
import it.fast4x.riplay.ui.components.tv.LocalTvNavFocusSignal
import it.fast4x.riplay.ui.components.tv.tvMiniPlayerEnabled
import it.fast4x.riplay.ui.components.tv.tvQueueToggleRequest
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.toMutableStateList
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.coerceIn
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.os.LocaleListCompat
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import coil.imageLoader
import coil.request.ImageRequest
import com.google.accompanist.permissions.ExperimentalPermissionsApi
import com.kieronquinn.monetcompat.core.MonetCompat
import com.kieronquinn.monetcompat.interfaces.MonetColorsChangedListener
import it.fast4x.androidyoutubeplayer.core.player.views.YouTubePlayerView
import com.valentinilk.shimmer.LocalShimmerTheme
import com.valentinilk.shimmer.defaultShimmerTheme
import it.fast4x.environment.Environment
import it.fast4x.environment.models.bodies.BrowseBody
import it.fast4x.environment.requests.playlistPage
import it.fast4x.environment.requests.song
import it.fast4x.environment.utils.EnvironmentLocale
import it.fast4x.environment.utils.LocalePreferenceItem
import it.fast4x.environment.utils.LocalePreferences
import it.fast4x.environment.utils.ProxyPreferenceItem
import it.fast4x.environment.utils.ProxyPreferences
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.enums.ColorPaletteMode
import it.fast4x.riplay.enums.ColorPaletteName
import it.fast4x.riplay.enums.DnsOverHttpsType
import it.fast4x.riplay.enums.HomeScreenTabs
import it.fast4x.riplay.enums.Languages
import it.fast4x.riplay.enums.NavRoutes
import it.fast4x.riplay.enums.PipModule
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.extensions.pip.PipModuleContainer
import it.fast4x.riplay.extensions.appupdate.AppUpdateTracker
import it.fast4x.riplay.extensions.pip.PipModuleCover
import it.fast4x.riplay.extensions.pip.PipModuleLyrics
import it.fast4x.riplay.extensions.pip.PipRemoteActions
import it.fast4x.riplay.extensions.pip.isInPip
import it.fast4x.riplay.extensions.pip.maybeEnterPip
import it.fast4x.riplay.extensions.pip.maybeExitPip
import it.fast4x.riplay.extensions.rescuecenter.RescueScreen
import it.fast4x.riplay.data.models.Queues
import it.fast4x.riplay.data.models.defaultQueue
import it.fast4x.riplay.extensions.audiotag.AudioTagViewModel
import it.fast4x.riplay.navigation.AppNavigation
import it.fast4x.riplay.services.lyricsoverlay.LyricsOverlayManager
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.session.SessionManager
import it.fast4x.riplay.ui.components.BottomSheet
import it.fast4x.riplay.ui.components.BottomSheetState
import it.fast4x.riplay.ui.components.CustomModalBottomSheet
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.rememberBottomSheetState
import it.fast4x.riplay.ui.components.themed.CrossfadeContainer
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.ui.screens.player.unified.components.rememberPlayerSheetState
import it.fast4x.riplay.ui.screens.settings.isYtLoggedIn
import it.fast4x.riplay.ui.styling.Appearance
import it.fast4x.riplay.ui.styling.Dimensions
import it.fast4x.riplay.ui.styling.LocalAppearance
import it.fast4x.riplay.ui.styling.LocalReduceMotion
import it.fast4x.riplay.ui.styling.Motion
import it.fast4x.riplay.ui.styling.rememberReduceMotion
import it.fast4x.riplay.ui.styling.applyPitchBlack
import it.fast4x.riplay.ui.styling.colorPaletteOf
import it.fast4x.riplay.ui.styling.customColorPalette
import it.fast4x.riplay.ui.styling.dynamicColorPaletteOf
import it.fast4x.riplay.ui.styling.typographyOf
import it.fast4x.riplay.utils.asMediaItem
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.invokeOnReady
import it.fast4x.riplay.utils.isAtLeastAndroid12
import it.fast4x.riplay.utils.isAtLeastAndroid6
import it.fast4x.riplay.utils.isAtLeastAndroid8
import it.fast4x.riplay.utils.isValidHttpUrl
import it.fast4x.riplay.utils.isValidIP
import it.fast4x.riplay.utils.applyWebViewProxy
import it.fast4x.riplay.utils.AuxiliaryWebViewRegistry
import it.fast4x.riplay.utils.playNext
import it.fast4x.riplay.utils.playPrevious
import it.fast4x.riplay.utils.setDefaultPalette
import it.fast4x.riplay.commonutils.toThumbnail
import it.fast4x.riplay.extensions.crashreporter.CrashReporter
import it.fast4x.riplay.extensions.crashreporter.CrashReporterActivity
import it.fast4x.riplay.extensions.databasebackup.BackupFormat
import it.fast4x.riplay.extensions.databasebackup.BackupViewModel
import it.fast4x.riplay.extensions.databasebackup.DatabaseBackupManager
import it.fast4x.riplay.extensions.ondevice.OnDeviceViewModel
import it.fast4x.riplay.cast.ritune.models.toRiTuneDevice
import it.fast4x.riplay.cast.ritune.RiTuneCastSelector
import it.fast4x.riplay.cast.upnp.UpnpCastSelector
import it.fast4x.riplay.enums.CastType
import it.fast4x.riplay.enums.SeasonEffectMode
import it.fast4x.riplay.extensions.storagewarning.StorageWarningChecker
import it.fast4x.riplay.services.playback.common.PlayerState
import it.fast4x.riplay.ui.components.SeasonalEffect
import it.fast4x.riplay.ui.components.currentSeason
import it.fast4x.riplay.ui.screens.player.unified.components.view.UnifiedPlayerView
import it.fast4x.riplay.ui.screens.player.unified.UnifiedMiniPlayer
import it.fast4x.riplay.ui.screens.player.unified.UnifiedPlayer
import it.fast4x.riplay.utils.GlobalSharedData
import it.fast4x.riplay.utils.WebViewInfo
import it.fast4x.riplay.utils.cleanTempAudioCache
import it.fast4x.riplay.utils.colorPalette
import it.fast4x.riplay.utils.getWebViewInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.ExperimentalSerializationApi
import timber.log.Timber
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Objects
import kotlin.math.sqrt
import androidx.compose.ui.platform.LocalLocale
import androidx.core.content.ContextCompat
import androidx.core.splashscreen.SplashScreen.Companion.installSplashScreen
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import androidx.navigation.NavController
import dev.kdrag0n.monet.theme.ColorScheme
import it.fast4x.riplay.enums.Countries
import it.fast4x.riplay.enums.DurationInMinutes
import it.fast4x.riplay.extensions.appviewmodel.AppViewModelProvider
import it.fast4x.riplay.extensions.appearancesettings.AppearanceSettingsManager
import it.fast4x.riplay.extensions.appsettings.AppSettingsManager
import it.fast4x.riplay.extensions.appsettings.models.AppSettings
import it.fast4x.riplay.extensions.webdavlibrary.WebDavLibraryViewModel
import it.fast4x.riplay.extensions.shazam.handleShazamShare
import it.fast4x.riplay.extensions.qrcodeanalyzer.isThemeLink
import it.fast4x.riplay.extensions.qrcodeanalyzer.qrCodeToAction
import it.fast4x.riplay.extensions.qrcodeanalyzer.themeLinkToAction
import it.fast4x.riplay.extensions.musicbrainz.viewmodels.AlbumInsightsViewModel
import it.fast4x.riplay.extensions.musicbrainz.viewmodels.ArtistInsightsViewModel
import it.fast4x.riplay.extensions.nsd.NsdDiscoveryManager
import it.fast4x.riplay.extensions.preferences.cleanUpUnusedPreferences
import it.fast4x.riplay.ui.components.themed.RiPlayScreenLoader
import it.fast4x.riplay.ui.screens.player.unified.TvUnifiedPlayer
import it.fast4x.riplay.ui.screens.player.unified.components.LocalSharedTransitionScope
import it.fast4x.riplay.utils.OrientationLock
import it.fast4x.riplay.utils.VideoParkingLot
import it.fast4x.riplay.utils.isTVDevice
import it.fast4x.riplay.utils.isTvMode
import it.fast4x.spotifymeta.SpotifyAlbumMeta
import it.fast4x.spotifymeta.SpotifyArtistMeta
import it.fast4x.spotifymeta.SpotifyMeta
import it.fast4x.spotifymeta.SpotifyTrackMeta
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlin.coroutines.cancellation.CancellationException
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds


@UnstableApi
class MainActivity : AppCompatActivity() {

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            if (service is PlayerService.Binder) {
                this@MainActivity.binder = service
                service.cancelAutoCloseTimer() // cancel timer when service is connected, before app was closed

                // FIX DESYNC avvio non da UI (bluetooth auto / media button /
                // widget / coda persistente dopo process death): alla
                // (ri)connessione chiediamo al servizio di riallineare i flow
                // esposti (_playerState / currentSong) allo stato REALE del
                // player. Cosi' la UI parte sempre sincronizzata, qualunque
                // sia il percorso che ha avviato la riproduzione. Chiamata
                // idempotente e sul Main thread (onServiceConnected lo e').
                runCatching { service.reconcileState("MainActivity.onServiceConnected") }
                    .onFailure {
                        Timber.e("MainActivity.onServiceConnected reconcileState ${it.stackTraceToString()}")
                    }
            }

        }

        override fun onServiceDisconnected(name: ComponentName?) {
            binder = null
        }

    }

    private var binder by mutableStateOf<PlayerService.Binder?>(null)
    private var settingsReady by mutableStateOf(false)

    // ── Navigazione TV (telecomando / D-pad) ──────────────────────────
    /** true se l'app sta girando con l'interfaccia TV (sincronizzato dalla composizione) */
    @Volatile
    private var isTvInterface: Boolean = false

    /** true quando il player TV (bottom sheet) è espanso */
    @Volatile
    private var tvPlayerExpanded: Boolean = false

    /** true se QUALSIASI nodo della composizione ha il focus (aggiornato via onFocusEvent) */
    @Volatile
    private var tvAnyNodeFocused: Boolean = false

    /**
     * Segnale incrementale per il "focus recovery": quando il D-pad viene
     * premuto senza alcun nodo in focus, l'Activity incrementa questo
     * contatore e la navbar riprende il focus sulla prima voce.
     */
    private val tvNavFocusSignal = mutableIntStateOf(0)

    /**
     * Riferimento allo stato dello sheet del player TV, aggiornato dalla
     * composizione (SideEffect). Serve ai tasti globali del telecomando
     * (MENU / INFO / PROG_RED / PROG_GREEN) per aprire e chiudere il player
     * da dispatchKeyEvent, dove non e' possibile leggere lo stato Compose.
     */
    private var tvPlayerSheetRef: BottomSheetState? = null
    private var intentUriData by mutableStateOf<Uri?>(null)

    private var sensorManager: SensorManager? = null
    private var acceleration = 0f
    private var currentAcceleration = 0f
    private var lastAcceleration = 0f
    private var shakeCounter = 0

    private var _monet: MonetCompat? = null
    private val localMonet: MonetCompat? get() = _monet

    private val pipState: MutableState<Boolean> = mutableStateOf(false)

    var playerState: PlayerState = PlayerState()

    private var videoPlayerView: YouTubePlayerView? = null

    private var isclosebackgroundPlayerEnabled = false


    /*
    private var mediaRouter: MediaRouter? = null
    private var presentation: MiracastPresentation? = null
    private val mediaRouteSelector = MediaRouteSelector.Builder()
        .addControlCategory(MediaControlIntent.CATEGORY_LIVE_VIDEO) // Per Miracast
        .addControlCategory(MediaControlIntent.CATEGORY_REMOTE_PLAYBACK) // Per Google Cast
        .build()
    // Stato del contenuto attualmente in casting
    private val currentCastContent = mutableStateOf<CastContent?>(null)
    */

    private val audioTaggerViewModel: AudioTagViewModel by viewModels {
        AudioTagViewModel()
    }

    private val backupManagerViewModel: BackupViewModel by viewModels {
        BackupViewModel(DatabaseBackupManager(this, Database), this)
    }

//    private val globalQueueViewModel: GlobalQueueViewModel by lazy {
//        ViewModelProvider(AppSharedScope)[GlobalQueueViewModel::class.java]
//    }

    private val onDeviceViewModel: OnDeviceViewModel by viewModels {
        OnDeviceViewModel(application)
    }

    private val artistInsightsViewModel: ArtistInsightsViewModel by viewModels {
        ArtistInsightsViewModel(application)
    }
    private val albumInsightsViewModel: AlbumInsightsViewModel by viewModels {
        AlbumInsightsViewModel(application)
    }

    private val webDavLibraryViewModel: WebDavLibraryViewModel by viewModels {
        WebDavLibraryViewModel()
    }

    private val appearanceSettingsManager by lazy {
        (application as MainApplication).appearanceSettingsManager
    }

    private val appSettingsManager by lazy {
        (application as MainApplication).appSettingsManager
    }

    private var showAutostartPermissionDialog = false

    var unplayableTracks: Set<String> = emptySet()

    var confirmCount = 0

    private fun startAndBindPlayerService() {
        val intent = Intent(this, PlayerService::class.java)

        // APP UPDATE: se AppUpdatedReceiver non è riuscito ad avviare il
        // PlayerService subito dopo l'installazione della nuova versione
        // (ROM restrittiva), il flag pendente impostato dal receiver viene
        // qui convertito nell'azione APP_UPDATED: l'app è in foreground,
        // quindi l'avvio del servizio è sempre consentito. Il flag viene
        // consumato SOLO dal servizio quando gestisce l'azione (lettura
        // non distruttiva qui): se il servizio crasha prima, la prossima
        // apertura riprova. Il riavvio 'normale' resta quello esistente:
        // qui si aggiunge solo il contesto post-update.
        if (AppUpdateTracker.isServiceRestartPending(this)) {
            Timber.i("MainActivity.onStart: riavvio post-update pendente, uso azione APP_UPDATED")
            intent.action = AppUpdateTracker.ACTION_APP_UPDATED
        }

        // Chiamo startForegroundService SOLO se il servizio non è già pronto in memoria!
        if (!PlayerService.isServiceReady.value) {
            try {
                Timber.d("MainActivity.onStart - Servizio non pronto, avvio in foreground")
                startService(intent)
            } catch (e: Exception) {
                Timber.e("MainActivity.onStart startService PlayerService Exception: $e")
            }
        } else {
            Timber.d("MainActivity.onStart - Il servizio è già attivo in background/foreground. Salto startForegroundService.")
        }

        // Infine il binding del service alla activity va fatto SEMPRE, sia al primo start che al resume
        bindService(intent, serviceConnection, BIND_AUTO_CREATE)
    }


    @ExperimentalSerializationApi
    @OptIn(ExperimentalCoroutinesApi::class, FlowPreview::class)
    @ExperimentalMaterialApi
    @ExperimentalTextApi
    @UnstableApi
    @ExperimentalComposeUiApi
    @ExperimentalPermissionsApi
    override fun onCreate(savedInstanceState: Bundle?) {
        val splashScreen = installSplashScreen()
        splashScreen.setKeepOnScreenCondition { false }
        super.onCreate(savedInstanceState)

        // Anti "lampeggio" su Android TV: se l'avvio precedente è terminato
        // con un crash, mostra SUBITO il report con lo stack trace reale
        // invece di ripartire in loop senza spiegazioni. Il report appare
        // una sola volta e solo se il crash è avvenuto negli ultimi 5 minuti.
        showLastCrashIfNeeded()

//        if (BuildConfig.DEBUG) {
//            StrictMode.setThreadPolicy(
//                StrictMode.ThreadPolicy.Builder()
//                    .detectAll()
//                    .build()
//            )
//            StrictMode.setVmPolicy(
//                StrictMode.VmPolicy.Builder()
//                    .detectAll()
//                    .build()
//            )
//        }

        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(
                scrim = Color.Transparent.toArgb(),
            ),
            navigationBarStyle = SystemBarStyle.light(
                scrim = Color.Transparent.toArgb(),
                darkScrim = Color.Transparent.toArgb()
            )
        )

        WindowCompat.setDecorFitsSystemWindows(window, false)
        window.statusBarColor = android.graphics.Color.TRANSPARENT
        window.navigationBarColor = android.graphics.Color.TRANSPARENT
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            window.isNavigationBarContrastEnforced = false
        }

        enableFullscreenMode()

        // Refactoring dell'avvio dell'app in modo da usare una schermata iniziale personalizzata
        // 1. Stati della UI
        var isLoading by mutableStateOf(true)
        var playerServiceIsReady by mutableStateOf(false)
        val delayToStart = 4.seconds

        // 2. setContent viene chiamato UNA VOLTA e osserva lo stato
        setContent {
            if (isLoading || !settingsReady) {
                // Mostra il loader finché isLoading è true
                RiPlayScreenLoader()
            } else {
                // Quando isLoading diventa false, mostra l'app
                StartApp()
            }
        }

        // 3. La logica di monitoraggio della creazione e disponibilità del service
        // 2-bis. Watchdog di avvio: il loader NON deve mai restare a schermo
        // per sempre. Su alcuni Android TV box il PlayerService può non
        // diventare mai "ready" (HAL audio assenti, sensori mancanti, prima
        // creazione del DB lenta...): dopo 20 s forza comunque l'ingresso
        // nell'app — UI degradata ma funzionante, niente app bloccata che
        // "lampeggia". (Il PlayerService ora isola comunque ogni sua
        // inizializzazione: questo watchdog è l'ultima rete di sicurezza.)
        lifecycleScope.launch {
            delay(20.seconds)
            if (isLoading) {
                Timber.w("Startup watchdog: loader ancora attivo dopo 20s (PlayerService non ready?), forzo l'ingresso nell'app")
                isLoading = false
            }
        }

        // Le impostazioni vengono caricate su IO da MainApplication. Aspettiamo
        // qui, senza bloccare il main thread, prima di avviare il PlayerService:
        // il suo onCreate legge le impostazioni e non deve attendere Room sul
        // looper principale.
        lifecycleScope.launch {
            repeatOnLifecycle(Lifecycle.State.STARTED) {
                (application as MainApplication).awaitSettingsStartupCompleted()
                settingsReady = true
                startAndBindPlayerService()
            }
        }


        lifecycleScope.launch {
            lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
                PlayerService.isServiceReady.collect { isReady ->
                    if (isReady && !playerServiceIsReady) {
                        playerServiceIsReady = true // Evita che venga rieseguito ad ogni emissione
                        Timber.d("MainActivity - PlayerService pronto! Sblocco la UI.")

                        val isTv = isTVDevice()
                        if (isTv) {
                            Timber.d("MainActivity.onCreate - Rilevata Android TV: Skip MonetCompat")
                            cleanTempAudioCache(this@MainActivity)

                            // Spostiamo il delay qui, prima di nascondere il loader
                            delay(delayToStart)
                            isLoading = false

                        } else {
                            // Flusso originale per smartphone/tablet
                            Timber.d("MainActivity.onCreate - Dispositivo standard: Inizializzazione MonetCompat")
                            MonetCompat.enablePaletteCompat()
                            MonetCompat.setup(this@MainActivity)
                            _monet = MonetCompat.getInstance()
                            localMonet?.setDefaultPalette()

                            localMonet?.addMonetColorsChangedListener(
                                listener = object : MonetColorsChangedListener {
                                    override fun onMonetColorsChanged(
                                        monet: MonetCompat,
                                        monetColors: ColorScheme,
                                        isInitialChange: Boolean
                                    ) {
                                        Timber.d("MainActivity.onCreate MonetColorsChangedListener colors changed")
                                    }
                                },
                                notifySelf = false
                            )

                            localMonet?.updateMonetColors()
                            Timber.d("MainActivity.onCreate Before localMonet.invokeOnReady")

                            localMonet?.invokeOnReady(this@MainActivity) {
                                Timber.d("MainActivity.onCreate Inside localMonet.invokeOnReady")
                                // invokeOnReady usa una callback, quindi dobbiamo lanciare
                                // una coroutine al suo interno per usare il delay
                                lifecycleScope.launch {
                                    // La cache può contenere molti file: la scansione
                                    // ricorsiva non deve mai girare sul main thread.
                                    cleanTempAudioCache(this@MainActivity)
                                    delay(delayToStart)
                                    isLoading = false // Ora Compose nasconderà il loader e mostrerà l'app!
                                }
                            }
                        }
                    } else if (!isReady) {
                        Timber.d("MainActivity - In attesa del PlayerService...")
                    }
                }
            }
        }

        checkIfAppIsRunningInBackground()

        //checkAndRequestStandardPermissions()

        //mediaRouter = MediaRouter.getInstance(this)

        lifecycleScope.launch {
            // Esegue in background la pulizia delle preferenze non utilizzate
            cleanUpUnusedPreferences(applicationContext)
        }

        // Registriamo un callback che verrà invocato quando l'utente preme il pulsante di indietro
        onBackPressedDispatcher.addCallback(this, object : OnBackPressedCallback(true) {
            // Il parametro 'true' significa che il callback è abilitato e *blocca* gli eventi di fallback.

            override fun handleOnBackPressed() {
                val closeWithBackButton = appSettingsManager.activeSettings.value.closeWithBackButton
                if (closeWithBackButton) {

                    if (confirmCount == 0) {
                        SmartMessage(
                            resources.getString(R.string.press_once_again_to_exit),
                            context = this@MainActivity
                        )
                        confirmCount++

                        // Reset confirmCount after 5s
                        CoroutineScope(Dispatchers.Default).launch {
                            delay(5000L.milliseconds)
                            confirmCount = 0
                        }

                        return
                    }

                    finishAndRemoveTask()
                }
            }
        })

    }


    private fun enableFullscreenMode() {

        // Prepare the Activity to go in immersive mode
        WindowCompat.setDecorFitsSystemWindows(window, false)

        // Old method to hide status bar
        // requestWindowFeature(Window.FEATURE_NO_TITLE)
        // this.window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN, WindowManager.LayoutParams.FLAG_FULLSCREEN)

        // New method to hide system bars
        val windowInsetsController =
            WindowCompat.getInsetsController(window, window.decorView)
        if (appSettingsManager.activeSettings.value.isEnabledFullScreen) {
            // Configure the behavior of the hidden system bars.
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            windowInsetsController.hide(WindowInsetsCompat.Type.systemBars())
//          windowInsetsController.hide(WindowInsetsCompat.Type.statusBars())
//          windowInsetsController.hide(WindowInsetsCompat.Type.navigationBars())
        } else {
            windowInsetsController.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_DEFAULT
            windowInsetsController.show(WindowInsetsCompat.Type.systemBars())
        }

        //Other method
//        if (Build.VERSION.SDK_INT < 16) {
//            window.setFlags(WindowManager.LayoutParams.FLAG_FULLSCREEN,
//                WindowManager.LayoutParams.FLAG_FULLSCREEN)
//        }
//        if (Build.VERSION.SDK_INT > 15) {
//            window.decorView.systemUiVisibility = View.SYSTEM_UI_FLAG_FULLSCREEN
//            actionBar?.hide()
//        }

    }

    /**
     * Anti crash-loop (il "lampeggio" di MainActivity su Android TV):
     * il CrashReporter, a ogni crash, salva in SharedPreferences lo stack
     * trace e un contatore. Al prossimo avvio, se il crash è recente
     * (ultimi 5 minuti), il report viene mostrato UNA sola volta tramite
     * CrashReporterActivity: così l'errore reale è leggibile direttamente
     * sul TV anche senza collegare adb.
     */
    private fun showLastCrashIfNeeded() {
        try {
            val prefs = getSharedPreferences(CrashReporter.PREF_STARTUP_GUARD, MODE_PRIVATE)
            val count = prefs.getInt(CrashReporter.KEY_CRASH_COUNT, 0)
            val stack = prefs.getString(CrashReporter.KEY_LAST_STACK, null)
            val ts = prefs.getLong(CrashReporter.KEY_LAST_CRASH_TS, 0L)
            val isRecent = ts > 0L && (System.currentTimeMillis() - ts) < 5 * 60_000L
            if (count > 0 && isRecent && !stack.isNullOrBlank()) {
                // Reset immediato: il report appare una sola volta per crash
                prefs.edit()
                    .putInt(CrashReporter.KEY_CRASH_COUNT, 0)
                    .putString(CrashReporter.KEY_LAST_STACK, null)
                    .apply()
                CrashReporterActivity.start(this, stack)
            }
        } catch (e: Throwable) {
            Timber.e("showLastCrashIfNeeded failed: $e")
        }
    }

    private fun checkIfAppIsRunningInBackground() {
        val runningAppProcessInfo = ActivityManager.RunningAppProcessInfo()
        ActivityManager.getMyMemoryState(runningAppProcessInfo)
        appRunningInBackground =
            runningAppProcessInfo.importance != ActivityManager.RunningAppProcessInfo.IMPORTANCE_FOREGROUND

    }

    override fun onPictureInPictureModeChanged(
        isInPictureInPictureMode: Boolean,
        newConfig: Configuration
    ) {
        pipState.value = isInPictureInPictureMode

        super.onPictureInPictureModeChanged(isInPictureInPictureMode, newConfig)

    }

    override fun onLowMemory() {
        super.onLowMemory()
        Timber.d("MainActivity.onLowMemory")
    }

//    override fun onTrimMemory(level: Int) {
//        super.onTrimMemory(level)
//        if (level == TRIM_MEMORY_UI_HIDDEN) {
//            Timber.d("MainActivity.onTrimMemory TRIM_MEMORY_UI_HIDDEN")
//        }
//        if (level == TRIM_MEMORY_BACKGROUND) {
//            Timber.d("MainActivity.onTrimMemory TRIM_MEMORY_BACKGROUND")
//        }
//    }


    override fun onUserLeaveHint() {
        super.onUserLeaveHint()
        // Su Android 12+ la transizione e' gestita da setAutoEnterEnabled
        if (isAtLeastAndroid12) return

        if (
            appSettingsManager.activeSettings.value.enablePictureInPicture &&
            appSettingsManager.activeSettings.value.enablePictureInPictureAuto && binder?.hybridPlayer?.isPlaying == true
        ) maybeEnterPip()
    }

    @Composable
    @SuppressLint("UnusedBoxWithConstraintsScope")
    @OptIn(
        ExperimentalTextApi::class,
        ExperimentalFoundationApi::class, ExperimentalAnimationApi::class,
        ExperimentalMaterial3Api::class, FlowPreview::class, ExperimentalComposeUiApi::class
    )
    @ExperimentalSerializationApi
    @ExperimentalPermissionsApi
    fun StartApp() {

        val launchedFromNotification: Boolean =
            intent?.extras?.let {
                it.getBoolean("fromNotification") || it.getBoolean("fromWidget")
            } ?: false

        Timber.d("MainActivity.onCreate launchedFromNotification: $launchedFromNotification intent $intent.action")

        intentUriData = intent.data ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.toUri()

        AppViewModelProvider {

            StorageWarningChecker()

            // VIDEO HOST DI BASE MANTIENE LA WEBVIEW VIDEO IN MEMORIA
            val videoHost = remember { FrameLayout(this) }

            DisposableEffect(Unit) {
                VideoParkingLot.host = videoHost
                val content = window.decorView
                    .findViewById<ViewGroup>(android.R.id.content)
                content.addView(videoHost, 0, ViewGroup.LayoutParams(MATCH_PARENT, MATCH_PARENT))
                onDispose {
                    (videoHost.parent as? ViewGroup)?.removeView(videoHost)
                    VideoParkingLot.host = null
                }
            }

            val selectedQueue by remember {
                Database.selectedQueue()
            }.collectAsStateWithLifecycle(initialValue = defaultQueue())

            ////////////////////////////////////////////////////////////


            val appearanceSettings = appearanceSettingsManager.activeSettings.collectAsStateWithLifecycle()
            val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle()

            //Timber.d("MainActivity onCreate appSettings: ${appSettings.lockOrientation}")

            OrientationLock(if (appSettings.value.lockOrientation) ActivityInfo.SCREEN_ORIENTATION_SENSOR_PORTRAIT else null)

            if (appSettings.value.keepScreenEnabled) {
                window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
            }

            if (appSettings.value.proxyEnabled ) {
                val hostName = appSettings.value.proxyHostname
                val proxyPort = appSettings.value.proxyPort
                val proxyMode = appSettings.value.proxyMode
                if (isValidIP(hostName)) {
                    if (hostName.isNotBlank() && proxyPort != 0)
                        ProxyPreferences.preference =
                            ProxyPreferenceItem(hostName, proxyPort, proxyMode)
                    // Il client della AMLL TTML DB (modulo amlldb) ha un proprio
                    // client HTTP: riceve lo stesso proxy dell'app.
                    if (hostName.isNotBlank() && proxyPort != 0)
                        it.fast4x.amlldb.AmllTtmlDb.proxy =
                            if (proxyMode == java.net.Proxy.Type.DIRECT) java.net.Proxy.NO_PROXY
                            else java.net.Proxy(
                                proxyMode,
                                java.net.InetSocketAddress(hostName, proxyPort)
                            )
                } else {
                    SmartMessage(
                        "Your Proxy Hostname is invalid, please check it",
                        PopupType.Warning,
                        context = this@MainActivity
                    )
                }
            }

            // Proxy per le WebView (Login YouTube, player AYP, Discord, LastFM).
            // L'override di androidx.webkit e' process-wide e non gestisce il DNS/DoH:
            // replica solo il proxy (HTTP/HTTPS/SOCKS) impostato nelle preferenze.
            LaunchedEffect(
                appSettings.value.proxyEnabled,
                appSettings.value.proxyHostname,
                appSettings.value.proxyPort,
                appSettings.value.proxyMode
            ) {
                applyWebViewProxy(
                    proxyEnabled = appSettings.value.proxyEnabled,
                    host = appSettings.value.proxyHostname,
                    port = appSettings.value.proxyPort,
                    mode = appSettings.value.proxyMode
                )
                // Applica subito il nuovo proxy alle WebView ausiliarie ancora aperte
                // (login/Discord/LastFM). La WebView del player e' esclusa per design:
                // ricaricarla interromperebbe la riproduzione.
                AuxiliaryWebViewRegistry.reloadAll()
            }

            // Istanzia il manager NSD
            val nsdDiscoveryManager = remember { NsdDiscoveryManager(this) }
            val scope = rememberCoroutineScope()

            // Costante per il permesso di Android 17 (Usa la stringa esplicita per retrocompatibilità)
            val localNetworkPermission = "android.permission.ACCESS_LOCAL_NETWORK"

            // Funzione helper isolata che avvia la raccolta dati dal Flow
            fun startNsdCollection() {
                scope.launch {
                    nsdDiscoveryManager.discoverServices("_RiPlayLinkApp._tcp.")
                        .collect { devicesList ->
                            GlobalSharedData.riTuneDevices.value = devicesList
                                .map { device -> device.toRiTuneDevice() }
                                .toMutableStateList()
                        }
                }
            }

            // Launcher per la richiesta del permesso di runtime (Android 17+).
            // Usato da entrambi i tipi di cast che accedono alla LAN (NSD per RiTune,
            // SSDP/socket per UPnP/DLNA).
            val permissionLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.RequestPermission()
            ) { isGranted ->
                if (isGranted) {
                    // Permesso concesso: solo RiTune deve avviare subito la raccolta
                    // NSD, per UPnP la discovery parte all'apertura del selettore
                    if (appSettings.value.castType == CastType.RITUNECAST) {
                        startNsdCollection()
                    }
                } else {
                    // Permesso negato, resetta lo stato della UI per evitare loop o disattiva il cast
                    when (appSettings.value.castType) {
                        CastType.RITUNECAST -> GlobalSharedData.riTuneDevices.value = mutableListOf()
                        CastType.UPNP -> GlobalSharedData.upnpDevices.value = emptyList()
                        else -> Unit
                    }
                    // Opzionale: rimetti appSettings.castType a CastType.NONE o mostra un avviso
                }
            }

            // Gestione del ciclo di vita reattivo condizionale
            LaunchedEffect(appSettings.value.castType) {
                when (appSettings.value.castType) {
                    CastType.RITUNECAST -> {
                        // Verifica se siamo su Android 17+ (API 37) o versioni successive
                        if (Build.VERSION.SDK_INT >= 37) {
                            val isGranted = ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                localNetworkPermission
                            ) == PackageManager.PERMISSION_GRANTED

                            if (isGranted) {
                                // Abbiamo già il permesso, partiamo direttamente in silenzio
                                startNsdCollection()
                            } else {
                                // Primo avvio o permesso revocato: chiedi il consenso all'utente
                                permissionLauncher.launch(localNetworkPermission)
                            }
                        } else {
                            // Versioni precedenti ad Android 17: mDNS è libero, partiamo subito senza prompt!
                            startNsdCollection()
                        }
                    }

                    CastType.UPNP -> {
                        // Android 17+: anche SSDP e i socket verso la LAN richiedono il
                        // permesso runtime. Lo chiediamo in anticipo: la discovery parte
                        // quando l'utente apre il selettore UPnP/DLNA.
                        val needsLocalNetworkPermission = Build.VERSION.SDK_INT >= 37 &&
                            ContextCompat.checkSelfPermission(
                                this@MainActivity,
                                localNetworkPermission
                            ) != PackageManager.PERMISSION_GRANTED
                        if (needsLocalNetworkPermission) {
                            permissionLauncher.launch(localNetworkPermission)
                        }
                    }

                    else -> {
                        // Se l'utente cambia tipo di cast, svuota la lista in modo pulito
                        GlobalSharedData.riTuneDevices.value = mutableListOf()
                    }
                }
            }

            // Android 17+: anche il server di streaming locale e la Sessione di
            // gruppo richiedono ACCESS_LOCAL_NETWORK per essere raggiungibili
            // dalla LAN (senza permesso il sistema lascia passare solo il
            // loopback). Se il relay e' gia' attivo nelle impostazioni,
            // chiediamo il permesso all'avvio dell'app.
            LaunchedEffect(appSettings.value.streamRelayEnabled) {
                if (Build.VERSION.SDK_INT >= 37 &&
                    appSettings.value.streamRelayEnabled &&
                    ContextCompat.checkSelfPermission(
                        this@MainActivity,
                        localNetworkPermission
                    ) != PackageManager.PERMISSION_GRANTED
                ) {
                    permissionLauncher.launch(localNetworkPermission)
                }
            }

            // Sessione di gruppo: avvisa l'host con una notifica quando arrivano
            // nuove richieste in attesa (non deve restare nella tab Rete locale
            // per accorgersene). Il tap riapre RiPlay.
            LaunchedEffect(Unit) {
                var lastPendingIds = emptySet<String>()
                SessionManager.state.collect { snapshot ->
                    val pending = snapshot?.pending.orEmpty()
                    val ids = pending.map { it.id }.toSet()
                    val newOnes = ids - lastPendingIds
                    if (newOnes.isNotEmpty()) {
                        val first = pending.firstOrNull { it.id in newOnes }
                        val title = first?.track?.title.orEmpty()
                        runCatching {
                            val intent = Intent(this@MainActivity, MainActivity::class.java).apply {
                                addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP)
                            }
                            val pendingIntent = PendingIntent.getActivity(
                                this@MainActivity,
                                1004,
                                intent,
                                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
                            )
                            val notification = NotificationCompat.Builder(
                                this@MainActivity,
                                getString(R.string.player_notification_channel_id)
                            )
                                .setSmallIcon(R.drawable.app_icon)
                                .setContentTitle(getString(R.string.group_session_title))
                                .setContentText(getString(R.string.group_session_new_request, title))
                                .setAutoCancel(true)
                                .setContentIntent(pendingIntent)
                                .build()
                            NotificationManagerCompat.from(this@MainActivity).notify(1004, notification)
                        }
                    }
                    lastPendingIds = ids
                }
            }

            if (appSettings.value.shakeEventEnabled) {
                sensorManager = getSystemService(SENSOR_SERVICE) as SensorManager
                Objects.requireNonNull(sensorManager)
                    ?.registerListener(
                        sensorListener,
                        sensorManager
                            ?.getDefaultSensor(Sensor.TYPE_ACCELEROMETER),
                        SensorManager.SENSOR_DELAY_NORMAL
                    )
            }


            isclosebackgroundPlayerEnabled = appSettings.value.closeBackgroundPlayerAfterMinutes != DurationInMinutes.Disabled

            showAutostartPermissionDialog = appSettings.value.showAutostartPermissionDialog



            val playerState = binder?.playerState?.collectAsStateWithLifecycle(initialValue = PlayerState())?.value
                ?: PlayerState()
            Timber.d("MainActivity onCreate playerState: $playerState")

            //Check if webview component exists
            var webViewInfo by remember { mutableStateOf<WebViewInfo>(WebViewInfo()) }
            LaunchedEffect(Unit) {
                webViewInfo = getWebViewInfo(this@MainActivity)
                if (!webViewInfo.isWebViewAvailable)
                    SmartMessage(
                        "Android WebView not available, please install or update system",
                        PopupType.Error,
                        durationLong = true,
                        context = this@MainActivity
                    )
            }

            val backupLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.CreateDocument(BackupFormat.MIME_TYPE)
            ) { uri ->
                backupManagerViewModel.performBackup(uri)
            }

            val restoreLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocument()
            ) { uri ->
                backupManagerViewModel.performRestore(uri)
            }

            // Picker della cartella di auto backup: registrato qui (livello
            // Activity) perche' la sheet degli Events puo' essere ricreata
            // mentre il picker SAF e' aperto.
            val autoBackupFolderLauncher = rememberLauncherForActivityResult(
                contract = ActivityResultContracts.OpenDocumentTree()
            ) { uri ->
                if (uri != null) {
                    runCatching {
                        contentResolver.takePersistableUriPermission(
                            uri,
                            Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                        )
                    }.onFailure {
                        Timber.w(it, "MainActivity: unable to take persistable uri permission")
                    }

                    (application as MainApplication).appScopeIO.launch {
                        runCatching {
                            appSettingsManager.updateSettings { settings ->
                                settings.copy(autoBackupFolder = uri.toString())
                            }
                        }.onFailure {
                            Timber.e(it, "MainActivity: unable to save the auto backup folder")
                        }
                    }
                }
            }

//            try {
//                internetConnectivityObserver.unregister()
//            } catch (e: Exception) {
//                // isn't registered, can be registered without issue
//            }
//            internetConnectivityObserver = InternetConnectivityObserver(this@MainActivity)
//            val isInternetAvailable by internetConnectivityObserver.internetNetworkStatus.collectAsState(true)

            // Observe preference so theme mode updates immediately when changed from Settings
//                val colorPaletteMode by rememberPreference(
//                    COLOR_PALETTE_MODE.key,
//                    ColorPaletteMode.Dark
//                )
            val colorPaletteMode = appearanceSettings.value.colorPaletteMode

            val coroutineScope = rememberCoroutineScope()
            val isSystemInDarkTheme = isSystemInDarkTheme()
            var navController: NavController? = null

            val customColor = appearanceSettings.value.customColor
            val lightTheme =
                colorPaletteMode == ColorPaletteMode.Light || (colorPaletteMode == ColorPaletteMode.System && (!isSystemInDarkTheme()))

            val locale = LocalLocale.current.platformLocale
            //val languageTag = locale.toLanguageTag().replace("-Hant", "")
            val languageApp = appSettings.value.languageApp
            val contentCountry = appSettings.value.contentCountry
            LocalePreferences.preference =
                LocalePreferenceItem(
                    hl = languageApp.takeIf { it != Languages.System }?.code
                        ?: locale.language.takeIf { it.isNotEmpty() }
                        ?: "en",
                    gl = contentCountry.takeIf { it != Countries.XX }?.code
                        ?: locale.country.takeIf { it.isNotEmpty() }
                        ?: "US"
                )
            Environment.locale = EnvironmentLocale(
                hl = LocalePreferences.preference?.hl,
                gl = LocalePreferences.preference?.gl
            )

            LaunchedEffect(Unit, languageApp) {
                if (languageApp == Languages.System) {
                    // Resetta il codice della lingua forzando il caricamento della lingua di sistema
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.getEmptyLocaleList())
                } else {
                    // Applica direttamente il codice completo (es: "it-IT")
                    AppCompatDelegate.setApplicationLocales(LocaleListCompat.forLanguageTags(languageApp.tag))
                }
            }

            Timber.d("MainActivity onCreate language = ${locale.language} country = ${locale.country} languageTag = ${locale.toLanguageTag()} languageApp = $languageApp")

            LaunchedEffect(appSettingsManager.isInitialized, appSettings.value.ytVisitorData, appSettings.value.ytCookie) {
                if (!appSettingsManager.isInitialized) return@LaunchedEffect
                bootstrapEnvironment(appSettings.value)
            }

            val dataSyncId = appSettings.value.ytDataSyncId
            Environment.dataSyncId = dataSyncId.let {
                it.takeIf { !it.contains("||") }
                    ?: it.takeIf { it.endsWith("||") }?.substringBefore("||")
                    ?: it.substringAfter("||")
            }

            Timber.d("MainActivity.setContent Environment variables cookie: ${Environment.cookie} visitorData: ${Environment.visitorData} dataSyncId: ${Environment.dataSyncId}")
            val dnsOverHttpsType = appSettings.value.dnsOverHttpsType
            val customDnsOverHttpsServer = appSettings.value.customDnsOverHttpsServer

            LaunchedEffect(dnsOverHttpsType, customDnsOverHttpsServer) {
                val customDnsIsOk = isValidHttpUrl(customDnsOverHttpsServer)
                if (!customDnsIsOk && dnsOverHttpsType == DnsOverHttpsType.Custom) {
                    SmartMessage(
                        getString(R.string.custom_dns_is_invalid),
                        PopupType.Error,
                        context = this@MainActivity
                    )
                }

                val customDnsUrl = if (customDnsIsOk) customDnsOverHttpsServer else null
                Environment.customDnsToUse = customDnsUrl
                Environment.dnsToUse = dnsOverHttpsType.type
            }

            val pageId = appSettings.value.ytPageId

            val authUser = appSettings.value.ytAuthUser
            Environment.pageId = pageId
            Environment.authUser = authUser

            // Recreate appearance whenever theme mode or light/dark flag changes
            var appearance by rememberSaveable(
                colorPaletteMode,
                !lightTheme, appSettings.value, appearanceSettings.value,
                stateSaver = Appearance
            ) {
                //with(preferences) {
                    val colorPaletteName =
                        appearanceSettings.value.colorPaletteName
                        //getEnum(COLOR_PALETTE_NAME.key, ColorPaletteName.Dynamic)
                    val thumbnailRoundness =
                        appearanceSettings.value.thumbnailRoundness
                        //getEnum(THUMBNAIL_ROUNDNESS.key, ThumbnailRoundness.Light)
                    val useSystemFont = appSettings.value.useSystemFont
                    val applyFontPadding = appSettings.value.applyFontPadding

                    var colorPalette =
                        colorPaletteOf(colorPaletteName, colorPaletteMode, !lightTheme)

                    val fontType = appSettings.value.fontType

                    if (colorPaletteName == ColorPaletteName.MaterialYou) {
                        localMonet?.let {
                            colorPalette = dynamicColorPaletteOf(
                                Color(it.getAccentColor(this@MainActivity)),
                            !lightTheme
                            )
                        }

                    }
                    if (colorPaletteName == ColorPaletteName.CustomColor) {
                        Timber.d("MainActivity.startApp SetContent with(preferences) customColor PRE colorPalette: $colorPalette")
                        colorPalette = dynamicColorPaletteOf(
                            Color(customColor),
                            !lightTheme
                        )
                        Timber.d("MainActivity.startApp SetContent with(preferences) customColor POST colorPalette: $colorPalette")
                    }
                    if (colorPaletteName == ColorPaletteName.Customized) {
                        colorPalette = customColorPalette(
                            colorPalette,
                            this@MainActivity,
                            isSystemInDarkTheme,
                            appearanceSettings.value.colorPaletteMode
                        )
                    }

                    setSystemBarAppearance(colorPalette.isDark)

                    mutableStateOf(
                        Appearance(
                            colorPalette = colorPalette,
                            typography = typographyOf(
                                colorPalette.text,
                                useSystemFont,
                                applyFontPadding,
                                fontType
                            ),
                            thumbnailRoundness = thumbnailRoundness
                        )
                    )
                //}


            }

            fun setDynamicPalette(url: String) {

                val colorPaletteName =
                    appearanceSettings.value.colorPaletteName
                    //preferences.getEnum(COLOR_PALETTE_NAME.key, ColorPaletteName.Dynamic)
                val isDynamicPalette = colorPaletteName == ColorPaletteName.Dynamic

                if (!isDynamicPalette) return


                coroutineScope.launch(Dispatchers.IO) {
                    try {
                        val result = imageLoader.execute(
                            ImageRequest.Builder(this@MainActivity)
                                .data(url)
                                // Required to get work getPixels
                                //.bitmapConfig(if (isAtLeastAndroid8) Bitmap.Config.RGBA_F16 else Bitmap.Config.ARGB_8888)
                                .bitmapConfig(Bitmap.Config.ARGB_8888)
                                .allowHardware(false)
                                .build()
                        )
                        val isPicthBlack = colorPaletteMode == ColorPaletteMode.PitchBlack
                        val isDark =
                            colorPaletteMode == ColorPaletteMode.Dark || isPicthBlack || (colorPaletteMode == ColorPaletteMode.System && isSystemInDarkTheme)

                        val bitmap = (result.drawable as? BitmapDrawable)?.bitmap
                        if (bitmap != null && result !is coil.request.ErrorResult) {
                            dynamicColorPaletteOf(bitmap, isDark)?.let {
                                withContext(Dispatchers.Main) {
                                    setSystemBarAppearance(it.isDark)
                                }
                                appearance = appearance.copy(
                                    colorPalette = if (!isPicthBlack) it else it.copy(
                                        background0 = Color.Black,
                                        background1 = Color.Black,
                                        background2 = Color.Black,
                                        background3 = Color.Black,
                                        background4 = Color.Black,
                                        // text = Color.White
                                    ),
                                    typography = appearance.typography.copy(color = it.text)
                                )
                            }

                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        // Un errore di rete (es. immagine non scaricabile) non deve mai
                        // arrivare al crash reporter: si resta con la palette corrente.
                        Timber.w(e, "MainActivity setDynamicPalette failed for %s", url)
                    }
                }
            }

            val rippleConfiguration =
                remember(appearance.colorPalette.text, appearance.colorPalette.isDark) {
                    RippleConfiguration(color = appearance.colorPalette.text)
                }

            val shimmerTheme = remember {
                defaultShimmerTheme.copy(
                    animationSpec = infiniteRepeatable(
                        animation = tween(
                            durationMillis = 800,
                            easing = LinearEasing,
                            delayMillis = 250,
                        ),
                        repeatMode = RepeatMode.Restart
                    ),
                    shaderColors = listOf(
                        Color.Unspecified.copy(alpha = 0.25f),
                        Color.White.copy(alpha = 0.50f),
                        Color.Unspecified.copy(alpha = 0.25f),
                    ),
                )
            }

            LaunchedEffect(Unit, appSettings) {
                if (appSettings.value.isEnabledFullScreen) enableFullscreenMode()


            }

            // Imposta tema, colore, font e shape della thumbnail
            LaunchedEffect(Unit, appearanceSettings, appSettings, lightTheme) {
                // Imposta la scala di forma globale
                appearance = appearance.copy(
                    thumbnailRoundness = appearanceSettings.value.thumbnailRoundness
                )
                // Imposta appearance in base al tema selezionato
                val colorPaletteName =
                    appearanceSettings.value.colorPaletteName

                if (colorPaletteName == ColorPaletteName.Customized) {
                    appearance = appearance.copy(
                        colorPalette = customColorPalette(
                            appearance.colorPalette,
                            this@MainActivity,
                            isSystemInDarkTheme,
                            appearanceSettings.value.colorPaletteMode
                        )
                    )
                }
                if (colorPaletteName == ColorPaletteName.Dynamic) {
                    setDynamicPalette(
                        (binder?.hybridPlayer?.currentMediaItem?.mediaMetadata?.artworkUri.toString()
                            .toThumbnail(
                                1200
                            )
                            ?: "")
                    )
                }
                if (colorPaletteMode == ColorPaletteMode.PitchBlack)
                    appearance = appearance.copy(
                        colorPalette = appearance.colorPalette.applyPitchBlack,
                        typography = appearance.typography.copy(color = appearance.colorPalette.text)
                    )


                val useSystemFont = appSettings.value.useSystemFont
                val applyFontPadding = appSettings.value.applyFontPadding
                val fontType = appSettings.value.fontType

                appearance = appearance.copy(
                    typography = typographyOf(
                        appearance.colorPalette.text,
                        useSystemFont,
                        applyFontPadding,
                        fontType
                    ),
                )


            }




            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxSize()
                    .background(appearance.colorPalette.background0)
            ) {


                val density = LocalDensity.current
                val windowsInsets = WindowInsets.systemBars
                val bottomDp = with(density) { windowsInsets.getBottom(density).toDp() }

                val localPlayerSheetState = rememberBottomSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = 5.dp, //Dimensions.collapsedPlayer,
                    expandedBound = maxHeight
                )

                // TODO remove in the future
                val playerSheetState = rememberPlayerSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = Dimensions.collapsedPlayer + bottomDp,
                    expandedBound = maxHeight,
                )


                val playerAwareWindowInsets by remember(
                    bottomDp,
                    playerSheetState.value
                ) {
                    derivedStateOf {
                        val bottom = playerSheetState.value.coerceIn(
                            bottomDp,
                            playerSheetState.collapsedBound
                        )

                        windowsInsets
                            .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
                            .add(WindowInsets(bottom = bottom))
                    }
                }

                // Gestiamo la nuova implementazione del PlayerSheet
                val isPlayerExpanded = remember { mutableStateOf(false) }
                // Usato nel predictive back handler
                val backProgress = remember { Animatable(0f) }  // Il dito che scorre passa da 0 a 1

                // Rispetta la scelta di sistema "riduci animazioni"
                val reduceMotion = rememberReduceMotion()

                var openTabFromShortcut = remember { -1 }
                if (intent.action in arrayOf(
                        action_songs,
                        action_albums,
                        action_library,
                        action_search,
                        action_musicidentifier
                    )
                ) {
                    openTabFromShortcut =
                        when (intent?.action) {
                            action_songs -> HomeScreenTabs.Songs.index
                            action_albums -> HomeScreenTabs.Albums.index
                            action_library -> HomeScreenTabs.Playlists.index
                            action_search -> -2
                            action_musicidentifier -> -3
                            else -> -1
                        }
                    intent.action = null
                }

                val isPlaying = playerState.isPlaying
                val playerView = binder?.youtubePlayerView?.collectAsState()
                videoPlayerView = playerView?.value

                unplayableTracks = binder?.unplayableTracks?.collectAsState()?.value ?: emptySet()

                val castSheetState = rememberBottomSheetState(
                    dismissedBound = 0.dp,
                    collapsedBound = 5.dp,
                    expandedBound = maxHeight
                )

                val pip = isInPip(
                    onChange = {
                        if (!it || !isPlaying)
                            return@isInPip

                        localPlayerSheetState.expandSoft()
                        isPlayerExpanded.value = true
                    }
                )

                // Con l'overlay testi attivo il PiP mostra la copertina:
                // il testo e' gia' sulla finestra fluttuante sopra le altre app
                val pipModule =
                    if (LyricsOverlayManager.active) PipModule.Cover else appSettings.value.pipModule

                // Parametri della finestra PiP sempre allineati allo stato del player:
                // tasti come azioni remote, rapporto d'aspetto per modulo e auto-enter
                // su Android 12+ durante la riproduzione
                PipRemoteActions(
                    module = pipModule,
                    isPlaying = isPlaying,
                    enabled = appSettings.value.enablePictureInPicture,
                    autoEnter = appSettings.value.enablePictureInPictureAuto,
                    onPlayPause = {
                        binder?.hybridPlayer?.let { player ->
                            if (player.isPlaying) player.pause() else player.play()
                        }
                    },
                    onPrevious = { binder?.hybridPlayer?.seekToPrevious() },
                    onNext = { binder?.hybridPlayer?.seekToNext() }
                )

                CrossfadeContainer(
                    state = pip
                ) { isCurrentInPip ->
                    if (isCurrentInPip) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(Color.Transparent)
                        ) {
                            // Il ramo PiP resta fuori dal provider globale del tema: forniamo qui LocalAppearance
                            CompositionLocalProvider(LocalAppearance provides appearance) {
                                when (pipModule) {
                                    PipModule.Cover -> {
                                        PipModuleContainer {
                                            PipModuleCover(
                                                url = binder?.hybridPlayer?.currentMediaItem?.mediaMetadata?.artworkUri.toString()
                                                    .toThumbnail(1200).toString()
                                            )
                                        }
                                    }
                                    PipModule.Lyrics -> {
                                        PipModuleContainer {
                                            PipModuleLyrics(
                                                mediaId = binder?.hybridPlayer?.currentMediaItem?.mediaId,
                                                binder = binder,
                                                isShowingSynchronizedLyrics = appearanceSettings.value.isShowingSynchronizedLyrics,
                                                isShowingWordByWord = appearanceSettings.value.isShowingSynchronizedWordByWordLyrics
                                            )
                                        }
                                    }
                                }
                            }

                        }

                    } else

                            SharedTransitionLayout(modifier = Modifier.fillMaxSize()) {
                                val playerTransitionsEnabled = appearanceSettings.value.playerTransitionsEnabled
                                // Se l'animazione non è attiva, la mostriamo in modalità swipe down
                                val sts = if (playerTransitionsEnabled) this else null

                                // ── Rilevamento TV: calcolato UNA volta e fornito a tutta la UI ──
                                val useTvInterface = isTvMode()
                                SideEffect { isTvInterface = useTvInterface }

                                // TV: aggiorna il riferimento allo sheet del player per i
                                // tasti globali del telecomando (MENU / INFO / PROG_RED / GREEN)
                                SideEffect { tvPlayerSheetRef = localPlayerSheetState }

                                CompositionLocalProvider(
                                    LocalSharedTransitionScope provides this,
                                    LocalAppearance provides appearance,
                                    LocalReduceMotion provides reduceMotion,
                                    LocalIndication provides ripple(bounded = true),
                                    LocalRippleConfiguration provides rippleConfiguration,
                                    LocalShimmerTheme provides shimmerTheme,
                                    LocalPlayerServiceBinder provides binder,
                                    LocalPlayerServiceState provides playerState,
                                    LocalPlayerAwareWindowInsets provides playerAwareWindowInsets,
                                    LocalLayoutDirection provides LayoutDirection.Ltr,
                                    LocalIsTv provides useTvInterface,
                                    LocalTvNavFocusSignal provides tvNavFocusSignal,
                                    LocalPlayerSheetState provides localPlayerSheetState,
                                    //LocalMonetCompat provides localMonet,
                                    LocalSelectedQueue provides selectedQueue,
                                    LocalAudioTagger provides audioTaggerViewModel,
                                    LocalBackupManager provides backupManagerViewModel,
                                    LocalAutoBackupFolderPicker provides { initialFolderUri ->
                                        autoBackupFolderLauncher.launch(
                                            initialFolderUri
                                                ?.takeIf { it.isNotBlank() }
                                                ?.toUri()
                                        )
                                    },
                                    LocalOnDeviceViewModel provides onDeviceViewModel,
                                    //LocalCastSheetState provides castSheetState,
                                    LocalRiTuneSheetState provides castSheetState,
                                    LocalArtistInsights provides artistInsightsViewModel,
                                    LocalAlbumInsights provides albumInsightsViewModel,
                                    LocalWebDavLibrary provides webDavLibraryViewModel,
                                    LocalAppearanceSettingsManager provides appearanceSettingsManager,
                                    LocalAppSettingsManager provides appSettingsManager,
                                    LocalUnplayableTracks provides unplayableTracks,
                                    //LocalGlobalQueue provides globalQueueViewModel,
                                    //LocalInternetAvailable provides isInternetAvailable
                                ) {

                                    Box(
                                        modifier = Modifier
                                            .fillMaxSize()
                                            // Traccia se QUALSIASI nodo ha il focus: su TV permette
                                            // a dispatchKeyEvent di rilevare lo stato "morto" del D-pad
                                            .onFocusEvent { tvAnyNodeFocused = it.hasFocus }
                                    ) {

                                        if (intent.action == action_rescuecenter) {
                                            RescueScreen(
                                                onBackup = {
                                                    @SuppressLint("SimpleDateFormat")
                                                    val dateFormat =
                                                        SimpleDateFormat("yyyyMMddHHmmss")
                                                    backupLauncher.launch(
                                                        "riplay_${
                                                            dateFormat.format(
                                                                Date()
                                                            )
                                                        }${BackupFormat.FILE_EXTENSION}"
                                                    )
                                                },
                                                onRestore = {
                                                    // Nuovo .riplaybak e vecchio .db: il formato
                                                    // viene riconosciuto dal contenuto.
                                                    restoreLauncher.launch(arrayOf("*/*"))
                                                }
                                            )
                                        } else {
                                            // useTvInterface è calcolato sopra e fornito via LocalIsTv

                                            AppNavigation(
                                                onNavControllerInit = { navController = it },
                                                miniPlayer = { artworkKey: String ->
                                                    if (useTvInterface) {
                                                        // ── TV: miniplayer DISATTIVATO ──────────────
                                                        // Su TV il miniplayer ha poco senso e risultava
                                                        // disallineato rispetto alla bottom bar (riceveva
                                                        // per errore anche il padding extra da 80 dp
                                                        // riservato alle liste). Il player si apre ora
                                                        // direttamente col telecomando:
                                                        //   MENU / INFO → apre il player
                                                        //   PROG_GREEN  → apre/chiude la coda
                                                        //   PROG_RED    → apre/chiude il player
                                                        // Per riattivare il miniplayer su TV basta
                                                        // impostare tvMiniPlayerEnabled = true in
                                                        // ui/components/tv/TvFocus.kt.
                                                        if (tvMiniPlayerEnabled) {
                                                            UnifiedMiniPlayer(
                                                                showPlayer = { localPlayerSheetState.expandSoft() },
                                                                hidePlayer = { localPlayerSheetState.collapseSoft() },
                                                                navController = navController,
                                                                artworkKeySuffix = artworkKey,
                                                            )
                                                        }
                                                    } else {
                                                        val hasCurrentMedia =
                                                            LocalPlayerServiceState.current.mediaInfo?.mediaItem != null

                                                        AnimatedVisibility(
                                                            visible = hasCurrentMedia && !isPlayerExpanded.value,
                                                            enter = fadeIn(Motion.enterTween()),
                                                            exit = fadeOut(Motion.exitTween()),
                                                        ) {
                                                            UnifiedMiniPlayer(
                                                                showPlayer = { isPlayerExpanded.value = true },
                                                                hidePlayer = { isPlayerExpanded.value = false },
                                                                navController = navController,
                                                                sharedTransitionScope = sts,
                                                                animatedVisibilityScope = this,
                                                                artworkKeySuffix = artworkKey,
                                                            )
                                                        }
                                                    }

                                                },
                                                openTabFromShortcut = openTabFromShortcut
                                            )

                                            val seasonEffect = appSettings.value.seasonEffect
                                            if (seasonEffect.enabled) {
                                                val activeSeason = when (seasonEffect.mode) {
                                                    SeasonEffectMode.Auto -> currentSeason(
                                                        hemisphere = seasonEffect.hemisphere
                                                    )
                                                    SeasonEffectMode.Manual -> seasonEffect.manualSeason
                                                }
                                                Box(modifier = Modifier.fillMaxSize()) {
                                                    SeasonalEffect(
                                                        season = activeSeason,
                                                        isDarkTheme = colorPalette().isDark,
                                                        intensity = seasonEffect.intensity
                                                    )
                                                }
                                            }

                                            checkIfAppIsRunningInBackground()
                                            if (appRunningInBackground) localPlayerSheetState.collapseSoft()

                                            val thumbnailRoundness =
                                                appearanceSettings.value.thumbnailRoundness



                                            if (!useTvInterface) {

                                                AnimatedVisibility(
                                                    visible = isPlayerExpanded.value,
                                                    enter = fadeIn(Motion.enterTween()),
                                                    exit = fadeOut(Motion.exitTween()),
                                                ) {
                                                    navController?.let {
                                                        UnifiedPlayer(
                                                            navController = it,
                                                            videoPlayerView = {
                                                                binder?.hybridPlayer?.currentMediaItem?.let { item ->
                                                                    UnifiedPlayerView(
                                                                        videoPlayerView = videoPlayerView,
                                                                        mediaItem = item,
                                                                    )
                                                                }
                                                            },
                                                            onDismiss = { isPlayerExpanded.value = false },
                                                            sharedTransitionScope = sts,
                                                            animatedVisibilityScope = this,
                                                            backProgressFraction = backProgress::value
                                                        )
                                                    }
                                                }
                                            } else {
                                                // TV
                                                val tvFocusManager = LocalFocusManager.current

                                                // Sincronizza lo stato "player espanso" verso l'Activity
                                                // (usato da dispatchKeyEvent) e libera il focus quando il
                                                // player si richiude: evita che il D-pad navighi dentro il
                                                // player nascosto e riattiva il "focus recovery" della navbar.
                                                LaunchedEffect(Unit) {
                                                    snapshotFlow { localPlayerSheetState.isExpanded }
                                                        .collect { isExpanded ->
                                                            tvPlayerExpanded = isExpanded
                                                            if (!isExpanded) tvFocusManager.clearFocus()
                                                        }
                                                }

                                                BottomSheet(
                                                    state = localPlayerSheetState,
                                                    collapsedContent = { Box(Modifier.fillMaxSize()) },
                                                    contentAlwaysAvailable = true,
                                                ) {
                                                    navController?.let {
                                                        TvUnifiedPlayer(
                                                            navController = it,
                                                            videoPlayerView = {
                                                                binder?.hybridPlayer?.currentMediaItem?.let { item ->
                                                                    UnifiedPlayerView(
                                                                        videoPlayerView = videoPlayerView,
                                                                        mediaItem = item,
                                                                    )
                                                                }
                                                            },
                                                            onDismiss = {
                                                                localPlayerSheetState.collapseSoft()
                                                            },
                                                        )
                                                    }
                                                }
                                            }

                                            //val isAndroidAutoConnected by GlobalSharedData.androidAutoConnected

                                            //if (!isAndroidAutoConnected)
                                            /*
                                            BottomSheet(
                                                state = localPlayerSheetState,
                                                collapsedContent = {
                                                    Box(modifier = Modifier.fillMaxSize()) {
                                                        //Text(text = "BottomSheet", modifier = Modifier.align(Alignment.Center))
                                                    }
                                                },
                                                contentAlwaysAvailable = true
                                            ) {
                                                navController?.let {
                                                    if (useTvInterface) {
                                                        TvUnifiedPlayer(
                                                            navController = it,
                                                            videoPlayerView = {
                                                                binder?.hybridPlayer?.currentMediaItem?.let { item ->
                                                                    UnifiedPlayerView(
                                                                        videoPlayerView = videoPlayerView,
                                                                        mediaItem = item,
                                                                    )
                                                                }
                                                            },
                                                            onDismiss = {
                                                                localPlayerSheetState.collapseSoft()
                                                            },
                                                        )
                                                    } else {
                                                        UnifiedPlayer(
                                                            navController = it,
                                                            videoPlayerView = {
                                                                binder?.hybridPlayer?.currentMediaItem?.let { item ->
                                                                    UnifiedPlayerView(
                                                                        videoPlayerView = videoPlayerView,
                                                                        mediaItem = item,
                                                                    )
                                                                }
                                                            },
                                                            playerSheetState = localPlayerSheetState,
                                                            onDismiss = {
                                                                localPlayerSheetState.collapseSoft()
                                                            },
                                                        )
                                                    }
                                                }

                                            }
                                            */
//                                    else {
//                                        SmartMessage(
//                                            "Android Auto is connected",
//                                            context = this@MainActivity
//                                        )
//
//                                    }

                                            val menuState = LocalGlobalSheetState.current
                                            CustomModalBottomSheet(
                                                showSheet = menuState.isDisplayed,
                                                onDismissRequest = menuState::hide,
                                                containerColor = colorPalette().background1,
                                                dragHandle = {
                                                    Surface(
                                                        modifier = Modifier.padding(vertical = 0.dp),
                                                        color = colorPalette().background1,
                                                        //shape = thumbnailShape
                                                    ) {}
                                                },
                                                shape = thumbnailRoundness.shape(),
                                            ) {
                                                menuState.content()
                                            }

                                            /* todo work in progress with cast
                            BottomSheet(
                                state = castSheetState,
                                collapsedContent = {
                                    Box(modifier = Modifier.fillMaxSize()) {
                                        //Text(text = "BottomSheet", modifier = Modifier.align(Alignment.Center))
                                    }
                                },
                                contentAlwaysAvailable = true
                            ) {
                                CastScreen(
                                    onCastVideo = {
                                        currentCastContent.value = CastContent.Video(
                                            "https://www.learningcontainer.com/wp-content/uploads/2020/05/sample-mp4-file.mp4"
                                        )
                                        updatePresentation()
                                    },
                                    onCastYouTube = { videoId ->
                                        currentCastContent.value = CastContent.GenericView(
                                            viewFactory = { context -> onlinePlayerView as View }
                                        )
                                        updatePresentation()
                                    },
                                    onDisconnect = {
                                        currentCastContent.value = null
                                        presentation?.dismiss()
                                        presentation = null
                                    }
                                )
                            }
                             */

                                            CustomModalBottomSheet(
                                                showSheet = castSheetState.isExpanded,
                                                onDismissRequest = castSheetState::collapseSoft,
                                                containerColor = Color.Transparent,
                                                dragHandle = {
                                                    Surface(
                                                        modifier = Modifier.padding(vertical = 0.dp),
                                                        color = Color.Transparent,
                                                        //shape = thumbnailShape
                                                    ) {}
                                                },
                                                shape = thumbnailRoundness.shape()
                                            ) {
                                                // Il contenuto dipende dal tipo di cast selezionato:
                                                // UPNP -> selettore UPnP/DLNA (Sonos...), altrimenti RiTune
                                                val currentCastType = LocalAppSettingsManager.current
                                                    .activeSettings.collectAsStateWithLifecycle().value.castType
                                                if (currentCastType == CastType.UPNP) {
                                                    UpnpCastSelector() {
                                                        //castSheetState.collapseSoft()
                                                    }
                                                } else {
                                                    RiTuneCastSelector() {
                                                        //castSheetState.collapseSoft()
                                                    }
                                                }
                                            }

                                        }

                                        // DEVE ESSERE L'ULTIMO ELEMENTO DEL LAYOUT
                                        // PER ESSERE REGISTRATO SOPRA TUTTI GLI ALTRI VECCHI BACKHANDLER:
                                        PredictiveBackHandler(
                                            enabled = isPlayerExpanded.value
                                        ) { progress ->
                                            //Timber.d("MainActivity PREDICTIVE flow STARTED")
                                            try {
                                                progress.collect { event ->
                                                    //Timber.d("MainActivity PREDICTIVE progress=${event.progress}")
                                                    backProgress.snapTo(event.progress)  // il player segue il dito
                                                }
                                                // gesto COMPLETATO → commit
                                                //Timber.d("MainActivity PREDICTIVE COMMIT")
                                                backProgress.snapTo(0f)
                                                isPlayerExpanded.value = false
                                            } catch (e: CancellationException) {
                                                // gesto ANNULLATO → spring back morbido
                                                //Timber.d("MainActivity PREDICTIVE CANCELLED")
                                                backProgress.animateTo(0f, spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow))
                                                throw e   // se avviene un errore si rilancia per dire al sistema "annullato"
                                            }
                                        }

                                    }
                                }
                            }


                }
                DisposableEffect(binder?.hybridPlayer) {
                    val player = binder?.hybridPlayer ?: return@DisposableEffect onDispose { }

                    //Timber.d("MainActivity DisposableEffecty mediaItemAsSong ${binder!!.currentMediaItemAsSong}")

                    if (player.currentMediaItem == null) {
                        if (localPlayerSheetState.isExpanded) {
                            localPlayerSheetState.collapseSoft()
                            isPlayerExpanded.value = false
                        }
                    } else {
                        Timber.d("MainActivity DisposableEffect launchedFromNotification keepPlayerMinimized = ${appSettings.value.keepPlayerMinimized}")
                        if (launchedFromNotification) {
                            intent.replaceExtras(Bundle())
                            if (appSettings.value.keepPlayerMinimized) {
                                localPlayerSheetState.collapseSoft()
                                isPlayerExpanded.value = false
                            } else {
                                if (!isPlayerExpanded.value){
                                    isPlayerExpanded.value = true
                                    localPlayerSheetState.expandSoft()
                                }
                            }
                        }
                    }

                    val listener = object : Player.Listener {

                        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                            //Timber.d("MainActivity Player.Listener onMediaItemTransition mediaItem ${mediaItem?.mediaId} reason $reason foreground $appRunningInBackground")

                            if (mediaItem == null) {
                                maybeExitPip()
                                localPlayerSheetState.collapseSoft()
                                isPlayerExpanded.value = false
                                return
                            } else {
                                if (appSettings.value.keepPlayerMinimized) {
                                    localPlayerSheetState.collapseSoft()
                                    isPlayerExpanded.value = false
                                } else {
                                    if (!isPlayerExpanded.value) {
                                        isPlayerExpanded.value = true
                                        localPlayerSheetState.expandSoft()
                                    }
                                }
                            }

                            setDynamicPalette(
                                mediaItem.mediaMetadata.artworkUri.toString().toThumbnail(
                                    1200
                                ).toString()
                            )

                        }

                    }

                    player.addListener(listener)

                    onDispose { player.removeListener(listener) }
                }


            }

            LaunchedEffect(intentUriData) {
                var uri = intentUriData ?: return@LaunchedEffect

                Timber.d("MainActivity LaunchedEffect intentUriData uri = $uri scheme = ${uri.scheme}")

                if (isThemeLink(uri.toString())) {
                    themeLinkToAction(uri.toString())
                    return@LaunchedEffect
                }

                if (uri.scheme == "riplay") {
                    val binder = snapshotFlow { binder }.filterNotNull().first()
                    navController?.let {
                        qrCodeToAction(uri.toString(), binder, it)
                    }

                    return@LaunchedEffect
                }

                if (uri.scheme == "glance-action") {
                    // Il famoso callback dovuto al click sul widget di RiPlay
                    return@LaunchedEffect
                }


                Timber.d("MainActivity LaunchedEffect intentUriData $uri path ${uri.pathSegments.firstOrNull()} host ${uri.host}")

                SmartMessage(
                    message = "${"RiPlay "}${getString(R.string.opening_url)}",
                    durationLong = true,
                    context = this@MainActivity
                )


                lifecycleScope.launch(Dispatchers.Main) {
                    when (val path = uri.pathSegments.firstOrNull()) {
                        "playlist" -> uri.getQueryParameter("list")?.let { playlistId ->
                            val browseId = "VL$playlistId"

                            if (playlistId.startsWith("OLAK5uy_")) {
                                Environment.playlistPage(BrowseBody(browseId = browseId))
                                    ?.getOrNull()?.let {
                                        it.songsPage?.items?.firstOrNull()?.album?.endpoint?.browseId?.let { browseId ->
                                            navController?.navigate(route = "${NavRoutes.album.name}/$browseId")

                                        }
                                    }
                            } else {
                                navController?.navigate(route = "${NavRoutes.playlist.name}/$browseId")
                            }
                        }

                        "channel", "c" -> uri.lastPathSegment?.let { channelId ->
                            Timber.d("MainActivity LaunchedEffect intentUriData channelId $channelId")
                            try {
                                navController?.navigate(route = "${NavRoutes.artist.name}/$channelId")
                            } catch (e: Exception) {
                                Timber.e("MainActivity.setContent intentUriData ${e.stackTraceToString()}")
                            }
                        }

                        "search" -> uri.getQueryParameter("q")?.let { query ->
                            //val encodedQuery = URLEncoder.encode(query, "UTF-8")
                            navController?.navigate(route = "${NavRoutes.search.name}?text=$query")
                        }

                        else -> when {
                            path?.startsWith("@") == true -> {
                                SmartMessage("Channel is work in progress, wait new version please.", context = this@MainActivity)
                                //EnvironmentExt.getUserChannelProfilePage(path)
                                /*
                                val cleanProfile = path.substringAfter("@").substringBefore("?")
                                val cleanUrl = "https://www.youtube.com/@$cleanProfile"
                                Timber.d("MainActivity LaunchedEffect intentUriData profile $cleanUrl")
                                val userInfo = Environment.rawResolveUrl(cleanUrl).getOrNull()?.endpoint?.browseEndpoint ?: return@launch
                                Timber.d("MainActivity LaunchedEffect intentUriData profile $cleanUrl browseId = ${userInfo.browseId}")
                                val userPage = Environment.rawBrowse(userInfo.browseId, params="EghmZWF0dXJlZPIGBAoCMgA%3D")
                                saveFileToInternalStorage(appContext(),"userPage.json", userPage.toString() )
                                */
//                                    try {
//                                        navController?.navigate(route = "${NavRoutes.artist.name}/${userInfo.browseId}")
//                                    } catch (e: Exception) {
//                                        Timber.e("MainActivity.setContent intentUriData ${e.stackTraceToString()}")
//                                    }
                                return@launch
                            }
                            path == "watch" -> uri.getQueryParameter("v")
                            uri.host == "youtu.be" -> path
                            path != "watch" && uri.host == null -> {
                                path?.let { query ->
                                    //val encodedQuery = URLEncoder.encode(query, "UTF-8")
                                    navController?.navigate(route = "${NavRoutes.search.name}?text=$query")
                                }
                                null
                            }

                            uri.host == "www.shazam.com" && (path == "track" || path == "song") -> {
                                Timber.d("MainActivity LaunchedEffect intentUriData uri.host shazam uri $uri")
                                handleShazamShare(uri.toString()) { artist, title, error ->
                                    Timber.d("MainActivity handleShazamShare result artist $artist title $title error $error")
                                    if (title.isNotEmpty() || artist.isNotEmpty()) {
                                        val query = "$title $artist"
                                        navController?.navigate(route = "${NavRoutes.search.name}?text=$query")
                                    }
                                }
                                null
                            }

                            uri.host == "open.spotify.com" &&  (path == "track" || path == "album" || path == "artist") -> {
                                Timber.d("MainActivity intentUriData uri.host spotify uri = $uri path = $path")
                                //Timber.d("${SpotifyMeta.dumpSource(uri.toString())}")
                                when(val entity = SpotifyMeta.fetch(uri.toString())) {
                                    is SpotifyTrackMeta -> {
                                        val query = Uri.encode("${entity.name} ${entity.album} ${entity.artist}")
                                        Timber.d("MainActivity intentUriData spotify track query = $query")
                                        navController?.navigate(route = "${NavRoutes.searchOnlineEntity.name}?type=song&text=$query")
                                    }
                                    is SpotifyAlbumMeta -> {
                                        val query = Uri.encode("${entity.name}")
                                        Timber.d("MainActivity intentUriData spotify album query = $query")
                                        navController?.navigate(route = "${NavRoutes.searchOnlineEntity.name}?type=album&text=$query")
                                    }
                                    is SpotifyArtistMeta -> {
                                        val query = Uri.encode("${entity.name}")
                                        Timber.d("MainActivity intentUriData spotify artist query = $query")
                                        navController?.navigate(route = "${NavRoutes.searchOnlineEntity.name}?type=artist&text=$query")
                                    }
                                    else -> {
                                        Timber.d("MainActivity intentUriData spotify entity = $entity")
                                    }
                                }
                                //Timber.d("MainActivity intentUriData spotify entity = $entity")
                                null
                            }

                            else -> null
                        }?.let { videoId ->
                            Environment.song(videoId)?.getOrNull()?.let { song ->
                                val binder = snapshotFlow { binder }.filterNotNull().first()
                                withContext(Dispatchers.Main) {
                                    if (!song.explicit && !appSettings.value.parentalControlEnabled)
                                        binder.hybridPlayer.forcePlay(song.asMediaItem)
                                    else
                                        SmartMessage(
                                            "Parental control is enabled",
                                            PopupType.Warning,
                                            context = this@MainActivity
                                        )
                                }
                            }
                        }
                    }
                }
                intentUriData = null
            }

        }



    }


    suspend fun bootstrapEnvironment(settings: AppSettings) {
        val cookie = if (isYtLoggedIn()) settings.ytCookie else ""
        Environment.cookie = cookie

        var visitorData = settings.ytVisitorData
        if (visitorData.isEmpty() || visitorData == "null") {
            visitorData = Environment.getInitialVisitorData()
                .onFailure { Timber.e(it, "MainActivity bootstrapEnvironment: getInitialVisitorData failed") }
                .getOrNull()
                ?.takeIf { it != "null" } ?: ""

            if (visitorData.isNotEmpty()) {
                appSettingsManager.updateSettings(settings.copy(ytVisitorData = visitorData))
            }
        }
        Environment.visitorData = visitorData

        Timber.d("MainActivity bootstrapEnvironment: cookie=${cookie.isNotEmpty()} visitorData=${visitorData.isNotEmpty()}")
        Timber.d("MainActivity bootstrapEnvironment: cookie=$cookie visitorData=$visitorData")
    }

    /*
    private fun updatePresentation() {

        val display = mediaRouter?.getSelectedRoute()?.presentationDisplay

        if (display != null && currentCastContent.value != null) {
            presentation?.dismiss()
            presentation = MiracastPresentation(this, display, currentCastContent.value!!)
            presentation?.show()
        } else {

            val dialog = MediaRouteChooserDialog(this)
            dialog.routeSelector = mediaRouteSelector
            dialog.show()
//            presentation?.dismiss()
//            presentation = null
        }


    }
     */

    // ════════════════════════════════════════════════════════════════
    // Navigazione TV (telecomando / D-pad) — RIATTIVATA (fix 3ª sessione)
    // ════════════════════════════════════════════════════════════════

    /**
     * Intercettazione globale dei tasti del telecomando, ATTIVA SOLO su TV:
     *
     * 1. Tasti multimediali (play/pausa/skip/ff/rew): instradati al player
     *    anche FUORI dal player TV (home, ricerca, menu), per un'esperienza
     *    "couch friendly" completa. Quando il player TV è espanso l'evento
     *    viene lasciato passare: lo gestisce già l'onPreviewKeyEvent del
     *    TvUnifiedPlayer (evita il doppio handling).
     *
     * 2. D-pad senza nessun nodo in focus (stato "morto", tipico dopo
     *    chiusure di sheet/dialog): emette il segnale di rifocus che porta
     *    il focus sulla prima voce della navbar.
     *
     * NB: i tasti volume e BACK non vengono toccati.
     */
    override fun dispatchKeyEvent(event: android.view.KeyEvent): Boolean {
        if (isTvInterface && event.action == android.view.KeyEvent.ACTION_DOWN) {
            when (event.keyCode) {
                // ── Tasti multimediali ──
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY,
                android.view.KeyEvent.KEYCODE_MEDIA_PAUSE,
                android.view.KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                android.view.KeyEvent.KEYCODE_MEDIA_STOP,
                -> {
                    if (!tvPlayerExpanded && event.repeatCount == 0) {
                        handleTvMediaKey(event.keyCode)
                        return true
                    }
                }

                android.view.KeyEvent.KEYCODE_MEDIA_NEXT -> {
                    if (!tvPlayerExpanded && event.repeatCount == 0) {
                        binder?.hybridPlayer?.playNext()
                        return true
                    }
                }

                android.view.KeyEvent.KEYCODE_MEDIA_PREVIOUS -> {
                    if (!tvPlayerExpanded && event.repeatCount == 0) {
                        binder?.hybridPlayer?.playPrevious()
                        return true
                    }
                }

                android.view.KeyEvent.KEYCODE_MEDIA_FAST_FORWARD -> {
                    if (!tvPlayerExpanded && event.repeatCount == 0) {
                        binder?.hybridPlayer?.seekTo(tvRelativeSeek(10_000L))
                        return true
                    }
                }

                android.view.KeyEvent.KEYCODE_MEDIA_REWIND -> {
                    if (!tvPlayerExpanded && event.repeatCount == 0) {
                        binder?.hybridPlayer?.seekTo(tvRelativeSeek(-10_000L))
                        return true
                    }
                }

                // ── Tasti "funzione" del telecomando ─────────────────────
                // MENU / INFO: con player CHIUSO APRONO il player; con player
                // aperto:
                //  - MENU non viene consumato qui: lo gestisce il TvUnifiedPlayer
                //    (apre la coda; se il focus e' su una riga della coda, la riga
                //    stessa apre il proprio menu contestuale);
                //  - INFO commuta l'overlay della coda (segnale tvQueueToggleRequest).
                android.view.KeyEvent.KEYCODE_MENU,
                android.view.KeyEvent.KEYCODE_INFO,
                -> {
                    if (event.repeatCount == 0) {
                        if (!tvPlayerExpanded) {
                            tvPlayerSheetRef?.expandSoft()
                            return true
                        }
                        if (event.keyCode == android.view.KeyEvent.KEYCODE_INFO) {
                            tvQueueToggleRequest.intValue++
                            return true
                        }
                        // MENU con player aperto: prosegue verso la composizione
                    }
                }

                // PROG_RED (tasto rosso): apre/chiude il player
                android.view.KeyEvent.KEYCODE_PROG_RED -> {
                    if (event.repeatCount == 0) {
                        if (tvPlayerExpanded) tvPlayerSheetRef?.collapseSoft()
                        else tvPlayerSheetRef?.expandSoft()
                        return true
                    }
                }

                // PROG_GREEN (tasto verde): apre/chiude la CODA.
                // Da player chiuso apre prima il player: la coda compare
                // appena il player diventa visibile.
                android.view.KeyEvent.KEYCODE_PROG_GREEN -> {
                    if (event.repeatCount == 0) {
                        if (!tvPlayerExpanded) tvPlayerSheetRef?.expandSoft()
                        tvQueueToggleRequest.intValue++
                        return true
                    }
                }

                // ── D-pad "morto": nessun elemento ha il focus ──
                android.view.KeyEvent.KEYCODE_DPAD_UP,
                android.view.KeyEvent.KEYCODE_DPAD_DOWN,
                android.view.KeyEvent.KEYCODE_DPAD_LEFT,
                android.view.KeyEvent.KEYCODE_DPAD_RIGHT,
                android.view.KeyEvent.KEYCODE_DPAD_CENTER,
                android.view.KeyEvent.KEYCODE_ENTER,
                -> {
                    if (!tvAnyNodeFocused && event.repeatCount == 0) {
                        tvNavFocusSignal.intValue++
                        return true
                    }
                }
            }
        }
        return super.dispatchKeyEvent(event)
    }

    /** Seek relativo: posizione corrente del player (già corretta per YouTube/locale) + delta */
    private fun tvRelativeSeek(deltaMs: Long): Long {
        val player = binder?.hybridPlayer ?: return 0L
        return (player.currentPosition + deltaMs).coerceAtLeast(0L)
    }

    private fun handleTvMediaKey(keyCode: Int) {
        val player = binder?.hybridPlayer ?: return
        when (keyCode) {
            android.view.KeyEvent.KEYCODE_MEDIA_PLAY -> player.play()
            android.view.KeyEvent.KEYCODE_MEDIA_PAUSE -> player.pause()
            android.view.KeyEvent.KEYCODE_MEDIA_STOP -> player.pause()
            else -> if (player.isPlaying) player.pause() else player.play()
        }
    }

    /*
    private val mediaRouterCallback = object : MediaRouter.Callback() {
        override fun onRouteSelected(
            router: MediaRouter,
            route: MediaRouter.RouteInfo,
            reason: Int
        ) {
            updatePresentation()
        }

        override fun onRouteUnselected(router: MediaRouter, route: MediaRouter.RouteInfo) {
            updatePresentation()
        }

        override fun onRoutePresentationDisplayChanged(
            router: MediaRouter,
            route: MediaRouter.RouteInfo
        ) {
            updatePresentation()
        }
    }
     */


    private val sensorListener: SensorEventListener = object : SensorEventListener {
        override fun onSensorChanged(event: SensorEvent) {
            // Fetching x,y,z values
            val x = event.values[0]
            val y = event.values[1]
            val z = event.values[2]
            lastAcceleration = currentAcceleration

            // Getting current accelerations
            // with the help of fetched x,y,z values
            currentAcceleration = sqrt((x * x + y * y + z * z).toDouble()).toFloat()
            val delta: Float = currentAcceleration - lastAcceleration
            acceleration = acceleration * 0.9f + delta

            // Display a Toast message if
            // acceleration value is over 12
            if (acceleration > 12) {
                shakeCounter++
                //Toast.makeText(applicationContext, "Shake event detected", Toast.LENGTH_SHORT).show()
            }
            if (shakeCounter >= 1) {
                //Toast.makeText(applicationContext, "Shaked $shakeCounter times", Toast.LENGTH_SHORT).show()
                shakeCounter = 0
                binder?.hybridPlayer?.playNext()
            }
        }

        override fun onAccuracyChanged(sensor: Sensor, accuracy: Int) {}
    }

    override fun onResume() {
        super.onResume()

        // In teoria non serve, lasciamo la gestione al sistema operativo
        //binder?.restoreDefaultVolume()

        runCatching {
            sensorManager?.registerListener(
                sensorListener, sensorManager!!.getDefaultSensor(
                    Sensor.TYPE_ACCELEROMETER
                ), SensorManager.SENSOR_DELAY_NORMAL
            )
        }.onFailure {
            Timber.e("MainActivity.onResume registerListener sensorManager ${it.stackTraceToString()}")
        }
        appRunningInBackground = false

        Timber.d("MainActivity.onResume $appRunningInBackground")

    }

    override fun onPause() {
        super.onPause()

        //preferences.edit(commit = true) { putBoolean(APP_IS_RUNNING.key, false) }

        runCatching {
            sensorListener.let { sensorManager?.unregisterListener(it) }
        }.onFailure {
            Timber.e("MainActivity.onPause unregisterListener sensorListener ${it.stackTraceToString()}")
        }
        appRunningInBackground = true

        //mediaRouter?.removeCallback(mediaRouterCallback)

        Timber.d("MainActivity.onPause $appRunningInBackground")
    }

    @UnstableApi
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        intentUriData = intent.data ?: intent.getStringExtra(Intent.EXTRA_TEXT)?.toUri()
    }

    override fun onStop() {
        super.onStop()

        Timber.d("MainActivity.onStop")
        runCatching {
            unbindService(serviceConnection)
        }.onFailure {
            Timber.e("MainActivity.onStop unbindService ${it.stackTraceToString()}")
        }
        binder = null

    }

    @UnstableApi
    override fun onDestroy() {
        super.onDestroy()

        Timber.d("MainActivity.onDestroy")
    }

    private fun setSystemBarAppearance(isDark: Boolean) {
        with(WindowCompat.getInsetsController(window, window.decorView.rootView)) {
            isAppearanceLightStatusBars = !isDark
            isAppearanceLightNavigationBars = !isDark
        }

        if (!isAtLeastAndroid6) {
            window.statusBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }

        if (!isAtLeastAndroid8) {
            window.navigationBarColor =
                (if (isDark) Color.Transparent else Color.Black.copy(alpha = 0.2f)).toArgb()
        }
    }

    companion object {
        const val action_search = "it.fast4x.riplay.action.search"
        const val action_songs = "it.fast4x.riplay.action.songs"
        const val action_albums = "it.fast4x.riplay.action.albums"
        const val action_library = "it.fast4x.riplay.action.library"
        const val action_rescuecenter = "it.fast4x.riplay.action.rescuecenter"
        const val action_musicidentifier = "it.fast4x.riplay.action.musicidentifier"
    }

}

var appRunningInBackground: Boolean = false

val LocalPlayerServiceBinder = staticCompositionLocalOf<PlayerService.Binder?> { null }
val LocalPlayerServiceState = staticCompositionLocalOf<PlayerState> { PlayerState() }

val LocalPlayerAwareWindowInsets = staticCompositionLocalOf<WindowInsets> { error("No window insets provided") }

val LocalPlayerSheetState =
    staticCompositionLocalOf<BottomSheetState> { error("No sheet state provided") }

val LocalSelectedQueue = staticCompositionLocalOf<Queues?> { error("No selected queue provided") }

val LocalAudioTagger = staticCompositionLocalOf<AudioTagViewModel> { error("No audio tagger provided") }

val LocalBackupManager = staticCompositionLocalOf<BackupViewModel> { error("No backup manager provided") }

/**
 * Apre il picker SAF per scegliere la cartella dell'auto backup, opzionalmente
 * partendo dalla cartella già selezionata (parametro: URI/path salvato o null).
 *
 * Registrato a livello di Activity (e non dentro la sheet degli Events): il
 * picker porta l'app in background e la sheet puo' essere ricreata, facendo
 * perdere il risultato se il launcher vive nella composizione della sheet.
 */
val LocalAutoBackupFolderPicker = staticCompositionLocalOf<(String?) -> Unit> {
    { _ ->
        Timber.e("LocalAutoBackupFolderPicker non fornito: picker cartella non disponibile")
    }
}

val LocalOnDeviceViewModel = staticCompositionLocalOf<OnDeviceViewModel> { error("No on device view model provided") }

//val LocalCastSheetState = staticCompositionLocalOf<BottomSheetState> { error("No cast screen provided") }


//val LocalGlobalQueue = staticCompositionLocalOf<GlobalQueueViewModel> { error("No player service queue provided") }

//val LocalOnlinePlayerPlayingState =
//    staticCompositionLocalOf<Boolean> { error("No player sheet state provided") }

val LocalRiTuneSheetState = staticCompositionLocalOf<BottomSheetState> { error("No RiTune sheet provided") }
val LocalArtistInsights = staticCompositionLocalOf<ArtistInsightsViewModel> { error("No artist insights provided")}
val LocalAlbumInsights = staticCompositionLocalOf<AlbumInsightsViewModel> { error("No album insights provided")}
val LocalWebDavLibrary = staticCompositionLocalOf<WebDavLibraryViewModel> { error("No webdav library provided")}

val LocalAppearanceSettingsManager = staticCompositionLocalOf<AppearanceSettingsManager> { error("No appearance settings provided")}

val LocalAppSettingsManager = staticCompositionLocalOf<AppSettingsManager> { error("No app settings provided") }
val LocalUnplayableTracks = staticCompositionLocalOf<Set<String>> { emptySet() }