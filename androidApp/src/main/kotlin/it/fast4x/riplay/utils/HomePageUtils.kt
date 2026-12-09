package it.fast4x.riplay.utils

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import it.fast4x.environment.Environment
import it.fast4x.environment.requests.HomePage
import it.fast4x.riplay.LocalAppSettingsManager
import it.fast4x.riplay.R
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.enums.MenuStyle
import it.fast4x.riplay.enums.PlayEventsType
import it.fast4x.riplay.enums.TopPlaylistPeriod
import it.fast4x.riplay.extensions.experimental.recommendationstrategy.utils.RecommendationConstants
import it.fast4x.riplay.ui.components.LocalGlobalSheetState
import it.fast4x.riplay.ui.components.GlobalSheetState
import it.fast4x.riplay.ui.components.themed.PeriodMenu
import it.fast4x.riplay.ui.components.tab.toolbar.Descriptive
import it.fast4x.riplay.ui.components.tab.toolbar.DualIcon
import it.fast4x.riplay.ui.components.tab.toolbar.DynamicColor
import it.fast4x.riplay.ui.components.tab.toolbar.Menu
import it.fast4x.riplay.ui.components.tab.toolbar.MenuIcon
import it.fast4x.riplay.utils.asSongItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import timber.log.Timber
import kotlinx.serialization.Serializable
import kotlinx.serialization.decodeFromString
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class HiddenSongs private constructor(
    private val showHiddenState: MutableState<Boolean>
): MenuIcon, DualIcon, Descriptive {

    companion object {
        @JvmStatic
        @Composable
        fun init() = HiddenSongs(
            rememberSaveable { mutableStateOf( false ) }
        )
    }

    override val iconId: Int = R.drawable.eye
    override val secondIconId: Int = R.drawable.eye_off
    override val messageId: Int = R.string.info_show_hide_hidden_songs
    override val menuIconTitle: String
        @Composable
        get() = stringResource( messageId )

    override var isFirstIcon: Boolean = showHiddenState.value
        set(value) {
            showHiddenState.value = value
            field = value
        }

    fun isShown() = if( isFirstIcon ) 0 else 1

    override fun onShortClick() { isFirstIcon = !isFirstIcon }
}

@Composable
fun randomSort(): MenuIcon = object: MenuIcon, DynamicColor, Descriptive {
    val appSettingsManager = LocalAppSettingsManager.current
    val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value
    override var isFirstColor: Boolean = appSettings.autoShuffle
    override val iconId: Int = R.drawable.random
    override val messageId: Int = R.string.random_sorting
    override val menuIconTitle: String
        @Composable
        get() = stringResource( messageId )

    override fun onShortClick() { isFirstColor = !isFirstColor }
}

class PeriodSelector private constructor(
    private val periodState: MutableState<TopPlaylistPeriod>,
    override val globalSheetState: GlobalSheetState,
    override val styleState: MutableState<MenuStyle>
):  MenuIcon, Descriptive, Menu {

    companion object {
        @JvmStatic
        @Composable
        fun init(): PeriodSelector {
            val appSettingsManager = LocalAppSettingsManager.current
            val appSettings = appSettingsManager.activeSettings.collectAsStateWithLifecycle().value

            return PeriodSelector(
                remember { mutableStateOf(appSettings.topPlaylistPeriod) },
                LocalGlobalSheetState.current,
                remember { mutableStateOf(appSettings.menuStyle) }
            )
        }
    }

    var period: TopPlaylistPeriod = periodState.value
        set(value) {
            periodState.value = value
            field = value
        }

    override val iconId: Int = period.iconId
    override val messageId: Int = R.string.statistics
    override val menuIconTitle: String
        @Composable
        get() = stringResource( messageId )

    fun onDismiss( period: TopPlaylistPeriod ) {
        this.period = period
        globalSheetState.hide()
    }

    @Composable
    override fun ListMenu() { /* Does nothing */ }

    @Composable
    override fun GridMenu() { /* Does nothing */ }

    @Composable
    override fun MenuComponent() = PeriodMenu(::onDismiss)

    override fun onShortClick() = super.onShortClick()
}

@Serializable
private data class HomeCacheSnapshot(
    val homePage: HomePage? = null,
    val discoverPage: Environment.DiscoverPage? = null,
    val relatedPage: Environment.RelatedPage? = null,
    val chartsPage: Environment.ChartsPage? = null,
    val trending: Song? = null,
    val lastCountryCode: String? = null,
    val lastPlayEventType: PlayEventsType? = null,
)

object HomeDataCache {
    var homePage: HomePage? = null
    var discoverPage: Environment.DiscoverPage? = null
    var relatedPage: Environment.RelatedPage? = null
    var chartsPage: Environment.ChartsPage? = null
    var trending: Song? = null

    var lastCountryCode: String? = null
    var lastPlayEventType: PlayEventsType? = null

    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; isLenient = true }
    @Volatile private var restored = false

    private fun cacheFile(): File = File(appContext().filesDir, "home_data_cache.json")

    /** `true` se c'è contenuto in cache da poter mostrare (utile offline). */
    fun hasData(): Boolean = homePage != null || discoverPage != null || relatedPage != null || chartsPage != null

    /** Ripristina la cache dal disco una sola volta (Home disponibile all'avvio/offline). */
    fun restoreFromDiskIfNeeded() {
        if (restored) return
        restored = true
        runCatching {
            val f = cacheFile()
            if (!f.exists()) return@runCatching
            val snap = json.decodeFromString<HomeCacheSnapshot>(f.readText())
            if (homePage == null) homePage = snap.homePage
            if (discoverPage == null) discoverPage = snap.discoverPage
            if (relatedPage == null) relatedPage = snap.relatedPage
            if (chartsPage == null) chartsPage = snap.chartsPage
            if (trending == null) trending = snap.trending
            if (lastCountryCode == null) lastCountryCode = snap.lastCountryCode
            if (lastPlayEventType == null) lastPlayEventType = snap.lastPlayEventType
        }.onFailure { Timber.e(it, "HomeDataCache restoreFromDiskIfNeeded failed") }
    }

    /** Salva su disco lo stato corrente (da chiamare dopo un caricamento riuscito). */
    fun persistToDisk() {
        runCatching {
            val snap = HomeCacheSnapshot(homePage, discoverPage, relatedPage, chartsPage, trending, lastCountryCode, lastPlayEventType)
            cacheFile().writeText(json.encodeToString(snap))
        }.onFailure { Timber.e(it, "HomeDataCache persistToDisk failed") }
    }

    fun clear() {
        homePage = null
        discoverPage = null
        relatedPage = null
        chartsPage = null
        trending = null
        lastCountryCode = null
        lastPlayEventType = null
    }
}

suspend fun getForgottenSongs(): Environment.RelatedPage? {
    val now = System.currentTimeMillis()
    val olderThan = now - (RecommendationConstants.FORGOTTEN_GEMS_MIN_AGE_DAYS * 24L * 3_600_000L)
    val forgottenSongs = withContext(Dispatchers.IO) {
        Database.songDao().getForgottenSongs(
            olderThan = olderThan,
            minTotalPlayMs = 60_000L,
            limit = 15
        )
    }
    Timber.d("HomePage getSongs getForgottenSongs: ${forgottenSongs.size}")
    return if (forgottenSongs.isEmpty()) null else Environment.RelatedPage(
        songs = forgottenSongs.map { it.asSongItem },
        artists = emptyList(),
        playlists = emptyList(),
        albums = emptyList()
    )
}

suspend fun getUnplayedSongs(): Environment.RelatedPage? {
    val unplayedSongs = withContext(Dispatchers.IO) { Database.songDao().getUnplayedSongs() }
    Timber.d("HomePage getSongs getUnplayedSongs: ${unplayedSongs.size}")
    return if (unplayedSongs.isEmpty()) null else Environment.RelatedPage(
        songs = unplayedSongs.map { it.asSongItem },
        artists = emptyList(),
        playlists = emptyList(),
        albums = emptyList()
    )
}
