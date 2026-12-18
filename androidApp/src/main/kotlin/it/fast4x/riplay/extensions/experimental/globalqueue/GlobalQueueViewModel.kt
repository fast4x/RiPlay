package it.fast4x.riplay.extensions.experimental.globalqueue

import it.fast4x.riplay.data.mediaItemCompat
import it.fast4x.riplay.data.toMediaItemBytes
import android.content.Context
import android.os.Bundle
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.util.UnstableApi
import it.fast4x.riplay.MainApplication
import it.fast4x.riplay.R
import it.fast4x.riplay.commonutils.cleanPrefix
import it.fast4x.riplay.commonutils.durationTextToMillis
import it.fast4x.riplay.data.Database
import it.fast4x.riplay.data.models.QueuedMediaItem
import it.fast4x.riplay.data.models.Queues
import it.fast4x.riplay.data.models.defaultQueueId
import it.fast4x.riplay.enums.DurationInMinutes
import it.fast4x.riplay.enums.MusicVaultState
import it.fast4x.riplay.enums.PopupType
import it.fast4x.riplay.enums.VideoContentMode
import it.fast4x.riplay.musicvault.MusicVaultRepository
import it.fast4x.riplay.services.playback.PlayerService
import it.fast4x.riplay.ui.components.themed.SmartMessage
import it.fast4x.riplay.utils.LOCAL_KEY_PREFIX
import it.fast4x.riplay.utils.appContext
import it.fast4x.riplay.utils.forcePlay
import it.fast4x.riplay.utils.globalContext
import it.fast4x.riplay.utils.isPersistentQueueEnabled
import it.fast4x.riplay.utils.isPodcast
import it.fast4x.riplay.utils.isVideo
import it.fast4x.riplay.utils.localMediaStoreUriOrNull
import it.fast4x.riplay.utils.musicVaultCacheKey
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import timber.log.Timber

@UnstableApi
class GlobalQueueViewModel() : ViewModel(), ViewModelProvider.Factory {

    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        if (modelClass.isAssignableFrom(GlobalQueueViewModel::class.java)) {
            return GlobalQueueViewModel() as T
        }

        throw IllegalArgumentException("Unknown ViewModel class")
    }

    private var playerController: PlayerService.Binder? = null

    val queue: MutableList<MediaItem> = mutableListOf() //= initialQueue

    private val _currentIndex = MutableStateFlow(0)
    val currentIndex: StateFlow<Int> = _currentIndex.asStateFlow()

    fun linkController(controller: PlayerService.Binder) {
        this.playerController = controller
        if (queue.isNotEmpty()) {
            loadCurrentMedia()
        }
    }

    fun add(mediaItem: MediaItem, index: Int) {
        queue.add(index, mediaItem)
    }

    fun add(mediaItem: MediaItem) {
        queue.add(mediaItem)
    }

    fun add(mediaItems: List<MediaItem>, index: Int) {
        queue.addAll(index, mediaItems)
    }

    fun add(mediaItems: List<MediaItem>) {
        queue.addAll(mediaItems)
    }

    fun remove(index: Int) {
        queue.removeAt(index)
    }

    fun remove(mediaItem: MediaItem) {
        queue.remove(mediaItem)
    }

    fun remove(mediaItems: List<MediaItem>) {
        queue.removeAll(mediaItems)
    }

    fun remove(from: Int, to: Int) {
        queue.subList(from, to).clear()
    }

    fun remove(range: IntRange) {
        remove(range.first, range.last)
    }

    fun exclude(mediaItem: MediaItem, context: Context): Boolean {
        runCatching {
            val appSettingsManager = (appContext() as MainApplication).appSettingsManager
            val excludeIfIsVideo = appSettingsManager.activeSettings.value.videoContentMode.excluded
            if (excludeIfIsVideo && mediaItem.isVideo) {
                CoroutineScope(Dispatchers.Main).launch {
                    SmartMessage(context.resources.getString(R.string.message_excluded_videos).format(1), context = context)
                }
                return true
            }

            val excludeSongWithDurationLimit = appSettingsManager.activeSettings.value.excludeSongWithDurationLimit

            if (excludeSongWithDurationLimit != DurationInMinutes.Disabled) {
                val excludedSong = (mediaItem.mediaMetadata.extras?.getString("durationText")?.let { it1 ->
                    durationTextToMillis(it1)
                } ?: 0) <= excludeSongWithDurationLimit.milliSeconds

                if (excludedSong)
                    CoroutineScope(Dispatchers.Main).launch {
                        SmartMessage(context.resources.getString(R.string.message_excluded_s_songs).format(1), context = context)
                    }

                return excludedSong
            }
        }.onFailure {
            Timber.e(it.message)
            return false
        }

        return false

    }

    fun exclude(mediaItems: List<MediaItem>, context: Context): List<MediaItem> {
        var filteredMediaItems = mediaItems
        runCatching {
            val appSettingsManager = (appContext() as MainApplication).appSettingsManager
            val excludeIfIsVideo = appSettingsManager.activeSettings.value.videoContentMode.excluded
            if (excludeIfIsVideo) {
                filteredMediaItems = mediaItems.filter { !it.isVideo }
            }
            val excludedVideos = mediaItems.size - filteredMediaItems.size

            if (excludedVideos > 0)
                CoroutineScope(Dispatchers.Main).launch {
                    SmartMessage(context.resources.getString(R.string.message_excluded_videos).format(excludedVideos), context = context)
                }

            val excludeSongWithDurationLimit = appSettingsManager.activeSettings.value.excludeSongWithDurationLimit
                //preferences.getEnum(EXCLUDE_SONGS_WITH_DURATION_LIMIT.key, DurationInMinutes.Disabled)

            if (excludeSongWithDurationLimit != DurationInMinutes.Disabled) {
                filteredMediaItems = mediaItems.filter {
                    (it.mediaMetadata.extras?.getString("durationText")?.let { it1 ->
                        durationTextToMillis(it1)
                    } ?: 0) < excludeSongWithDurationLimit.milliSeconds
                }

                val excludedSongs = mediaItems.size - filteredMediaItems.size
                if (excludedSongs > 0)
                    CoroutineScope(Dispatchers.Main).launch {
                        SmartMessage(context.resources.getString(R.string.message_excluded_s_songs).format(excludedSongs), context = context)
                    }
            }
        }.onFailure {
            Timber.e(it.message)
        }

        return filteredMediaItems
    }

    fun count(): Int {
        return queue.size
    }

    fun clear() {
        queue.clear()
    }

    fun save() {
        if (!isPersistentQueueEnabled()) return

        CoroutineScope(Dispatchers.Main).launch {

            if (queue.isEmpty()) return@launch

            withContext(Dispatchers.IO) {

                queue.mapIndexed { index, mediaItem ->
                    QueuedMediaItem(
                        mediaItemBytes = mediaItem.toMediaItemBytes() ?: ByteArray(0),
                        mediaId = mediaItem.mediaId,
                        //position = if (index == mediaItemIndex) mediaItemPosition else null,
                        position = if (index == _currentIndex.value) _currentIndex.value.toLong() else -1,
                        idQueue = mediaItem.mediaMetadata.extras?.getLong("idQueue", defaultQueueId())
                    )
                }.let { queuedMediaItems ->
                    if (queuedMediaItems.isEmpty()) return@let

                    Database.asyncTransaction {
                        clearQueuedMediaItems()
                        insert(queuedMediaItems)
                        Timber.d("SaveMasterQueue QueuePersistentEnabled Saved mediaItems ${queuedMediaItems.size}")
                    }

                }
            }
        }
    }

    fun load() {
        Timber.d("LoadMasterQueue loadPersistentQueue is enabled, called")
        if (!isPersistentQueueEnabled()) return

        println("LoadMasterQueue loadPersistentQueue is enabled, processing")
        Database.asyncQuery {
            clearOldEmptyQueuedMediaItems()
            val queuedSong = try { queuedMediaItems() } catch (e: Exception) { emptyList() }

            if (queuedSong.isEmpty()) return@asyncQuery

            val index = queuedSong.indexOfFirst { (it.position ?: -1) >= 0L }.coerceAtLeast(0)

            // Ricostruisce gli URI dai dati reali: i brani Music Vault vanno
            // risolti sul file locale (con chiave cache dedicata), non con la
            // pseudo-URI del mediaId che romperebbe la riproduzione offline.
            val restored = queuedSong.map { queued ->
                val original = queued.mediaItemCompat ?: MediaItem.EMPTY
                val mediaId = original.mediaId
                val storedExtras = original.mediaMetadata.extras
                val dbSong = runCatching { getSong(cleanPrefix(mediaId)) }.getOrNull()
                val dbVaultSong = dbSong?.takeIf {
                    it.musicVaultState == MusicVaultState.COMPLETED &&
                        MusicVaultRepository.resolveMusicVaultUri(it) != null
                }
                val storedIsVault = storedExtras
                    ?.getString("musicVaultState") == MusicVaultState.COMPLETED.name
                val vaultFileName = dbVaultSong?.musicVaultFileName
                    ?: storedExtras?.getString("musicVaultFileName")
                val isVault = dbVaultSong != null || storedIsVault
                val vaultUri = if (isVault) {
                    MusicVaultRepository.resolveMusicVaultUri(vaultFileName)
                } else {
                    null
                }
                val uri = when {
                    isVault -> vaultUri ?: mediaId.toUri()
                    mediaId.startsWith(LOCAL_KEY_PREFIX) ->
                        localMediaStoreUriOrNull(mediaId) ?: mediaId.toUri()
                    else -> mediaId.toUri()
                }
                val cacheKey = if (isVault) musicVaultCacheKey(mediaId) else mediaId
                val builder = original.buildUpon()
                    .setUri(uri)
                    .setCustomCacheKey(cacheKey)
                if (dbVaultSong != null) {
                    val updatedExtras = Bundle(storedExtras ?: Bundle()).apply {
                        putString("musicVaultState", MusicVaultState.COMPLETED.name)
                        putString("musicVaultFileName", dbVaultSong.musicVaultFileName)
                        putString("musicVaultThumbnailFileName", dbVaultSong.musicVaultThumbnailFileName)
                    }
                    builder.setMediaMetadata(
                        original.mediaMetadata.buildUpon()
                            .setExtras(updatedExtras)
                            .setArtworkUri(
                                MusicVaultRepository.resolveMusicVaultUri(dbVaultSong.musicVaultThumbnailFileName)
                                    ?: original.mediaMetadata.artworkUri
                            )
                            .build()
                    )
                }
                builder.build() to queued.idQueue
            }

            queue.clear()
            runBlocking(Dispatchers.Main) {
                add(
                    restored.map { (mediaItem, idQueue) ->
                        mediaItem.apply {
                            mediaMetadata.extras?.putBoolean("isFromPersistentQueue", true)
                            mediaMetadata.extras?.putLong("idQueue", idQueue ?: defaultQueueId())
                        }
                    },
                    index
                )

            }
        }
    }

    fun canAddedToQueue(mediaItem: MediaItem, queue: Queues): Boolean {
        if (mediaItem.isVideo && !queue.acceptVideo) {
            SmartMessage(appContext().resources.getString(R.string.queue_queue_not_accept_video), type = PopupType.Warning, context = globalContext())
            return false
        }
        if (!mediaItem.isVideo && !queue.acceptSong) {
            SmartMessage("Queue not accept song", type = PopupType.Warning, context = globalContext())
            return false
        }
        if (mediaItem.isPodcast && !queue.acceptPodcast) {
            SmartMessage("Queue not accept podcast", type = PopupType.Warning, context = globalContext())
            return false
        }

        return true
    }

    fun enqueue(
        mediaItems: List<MediaItem>,
        context: Context? = null,
    ) {
        val filteredMediaItems = if (context != null) exclude(mediaItems, context)
        else mediaItems

        add(filteredMediaItems)
        SmartMessage(globalContext().resources.getString(R.string.done), context = globalContext())
    }

    fun enqueue(mediaItem: MediaItem, context: Context? = null, queue: Queues) {
        if (context != null && exclude(mediaItem, context)) return

        if (!canAddedToQueue(mediaItem, queue)) return

        mediaItem.mediaMetadata.extras?.putLong("idQueue", queue.id)
        println("mediaItem-enqueue extras: ${mediaItem.mediaMetadata.extras}")

        add(mediaItem)
        SmartMessage(globalContext().resources.getString(R.string.done), context = globalContext())

    }

    fun addNext(mediaItems: List<MediaItem>, context: Context? = null, queue: Queues) {
        val filteredMediaItems = if (context != null) exclude(mediaItems, context)
        else mediaItems

        filteredMediaItems.forEach { mediaItem ->
            val itemIndex = findMediaItemIndexById(mediaItem.mediaId)
            if (itemIndex >= 0) remove(itemIndex)

            if (canAddedToQueue(mediaItem, queue)) {
                mediaItem.mediaMetadata.extras?.putLong("idQueue", queue.id)
                println("mediaItems-addNext extras: ${mediaItem.mediaMetadata.extras}")
            }
        }

        add(filteredMediaItems, _currentIndex.value + 1)
        SmartMessage(globalContext().resources.getString(R.string.done), context = globalContext())
    }

    fun addNext(mediaItem: MediaItem, context: Context? = null, queue: Queues) {
        if (context != null && exclude(mediaItem, context)) return

        val itemIndex = findMediaItemIndexById(mediaItem.mediaId)
        if (itemIndex >= 0) remove(itemIndex)

        if (!canAddedToQueue(mediaItem, queue)) return

        mediaItem.mediaMetadata.extras?.putLong("idQueue", queue.id)
        println("mediaItem-addNext extras: ${mediaItem.mediaMetadata.extras}")

        add(mediaItem, _currentIndex.value + 1)
        SmartMessage(globalContext().resources.getString(R.string.done), context = globalContext())
    }

    private fun findMediaItemIndexById(mediaId: String): Int {
        for (i in _currentIndex.value until count()) {
            if (queue[_currentIndex.value].mediaId == mediaId) {
                return i
            }
        }
        return -1
    }

    private fun loadCurrentMedia() {
        val controller = playerController ?: return
        if (queue.isNotEmpty()) {
            val currentMediaItem = queue[_currentIndex.value]
            controller.hybridPlayer.forcePlay(currentMediaItem)
        }
    }

    fun currentMediaItem(): MediaItem? =
         queue.getOrNull(_currentIndex.value)

    fun playNext() {
        if (hasNext()) {
            _currentIndex.value += 1
            loadCurrentMedia()
        }
    }

    fun playPrevious() {
        if (hasPrevious()) {
            _currentIndex.value -= 1
            loadCurrentMedia()
        }
    }

    fun playTo(indice: Int) {
        if (indice in queue.indices) {
            _currentIndex.value = indice
            loadCurrentMedia()

        }
    }

    fun setMediaItem(mediaItem: MediaItem) {
        clear()
        add(mediaItem)
    }

    fun replaceMediaItem(index: Int, mediaItem: MediaItem) {
        queue[index] = mediaItem
    }

    fun forcePlay(mediaItem: MediaItem, replace: Boolean = false) {
        if (exclude(mediaItem, globalContext())) return
        if (!replace)
            setMediaItem(mediaItem)
        else
            replaceMediaItem(_currentIndex.value, mediaItem)

        loadCurrentMedia()
    }

    fun forcePlayAtIndex(mediaItems: List<MediaItem>, mediaItemIndex: Int) {
        queue.clear()
        queue.addAll(mediaItems)
        _currentIndex.value = mediaItemIndex
        loadCurrentMedia()
    }

    fun isNowPlaying(mediaId: String): Boolean {
        return mediaId == queue[_currentIndex.value].mediaId
    }

    fun seamlessPlay(mediaItem: MediaItem) {
        if (mediaItem.mediaId == queue[_currentIndex.value].mediaId) {
            if (_currentIndex.value > 0) remove(0 until _currentIndex.value)
            if (_currentIndex.value < queue.size - 1)
                remove(_currentIndex.value + 1 until queue.size)
        } else forcePlay(mediaItem)
    }

    fun seamlessQueue(mediaItem: MediaItem) {
        if (mediaItem.mediaId == queue[_currentIndex.value].mediaId) {
            if (_currentIndex.value > 0) remove(0 until _currentIndex.value)
            if (_currentIndex.value < queue.size - 1)
                remove(_currentIndex.value + 1 until queue.size)
        }
    }

    fun shuffleQueue() {
        queue.shuffle()
    }

    fun hasNext(): Boolean {
        return _currentIndex.value < queue.size - 1

    }

    fun hasPrevious(): Boolean {
        return _currentIndex.value > 0
    }

}