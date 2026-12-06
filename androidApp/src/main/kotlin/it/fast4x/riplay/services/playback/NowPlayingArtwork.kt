package it.fast4x.riplay.services.playback

import android.content.Context
import android.content.Intent
import android.graphics.BitmapFactory
import android.net.Uri
import android.os.SystemClock
import androidx.core.content.FileProvider
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import timber.log.Timber
import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import it.fast4x.riplay.commonutils.mediaSessionArtworkUrl

/** Separate non-exported provider, with only the dedicated public artwork cache in its paths. */
class NowPlayingArtworkProvider : FileProvider()

/** Main-thread state; disk/network work runs on IO, independently of audio playback. */
internal class NowPlayingArtwork(
    context: Context,
    private val scope: CoroutineScope,
    private val onReady: (NowPlayingArtworkPolicy.Key, Uri) -> Unit
) {
    private val app = context.applicationContext
    private var requested: NowPlayingArtworkPolicy.Key? = null
    private var published: Uri? = null
    private var job: Job? = null

    fun uriFor(mediaId: String?, source: String?): Uri? {
        val key = requested ?: return null
        return published.takeIf { key.mediaId == mediaId && key.source == source }
    }

    fun request(mediaId: String?, source: String?) {
        val key = NowPlayingArtworkPolicy.key(mediaId, source)
        if (key == requested) return
        job?.cancel()
        requested = key
        published = null
        if (key == null) return
        job = scope.launch(Dispatchers.Main) {
            try {
                val uri = withContext(Dispatchers.IO) { prepare(key) }
                if (requested != key) return@launch
                published = uri
                onReady(key, uri)
            } catch (cancelled: CancellationException) {
                throw cancelled
            } catch (e: Exception) {
                // Leave original metadata/BitmapLoader path intact on any failure.
                Timber.w("NOW-PLAYING-HD fallback: %s", e.javaClass.simpleName)
            }
        }
    }

    private fun localUri(file: File): Uri =
        FileProvider.getUriForFile(app, "${app.packageName}.nowplaying.artwork", file)

    private fun prepare(key: NowPlayingArtworkPolicy.Key): Uri = synchronized(cacheLock) {
        val dir = File(app.cacheDir, "now_playing_hd_v1")
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Artwork cache unavailable")
        val hash = MessageDigest.getInstance("SHA-256").digest(key.target.toByteArray(Charsets.UTF_8))
            .joinToString("") { "%02x".format(it.toInt() and 255) }
        // The fallback is not cached under the HD key: retry HD on another track selection.
        val existing = listOf("jpg", "png", "webp").map { File(dir, "$hash.$it") }
            .firstOrNull { it.isFile && imageInfo(it) != null }
        val file = existing ?: try {
            download(dir, hash, key.target)
        } catch (_: IOException) {
            download(dir, "${hash}_fallback", key.target.mediaSessionArtworkUrl(512))
        }
        file.setLastModified(System.currentTimeMillis())
        val info = imageInfo(file) ?: throw IOException("Invalid artwork")
        val uri = localUri(file)
        // Do not export the provider. Only known car hosts and System UI receive read grants.
        for (pkg in READERS) {
            try {
                app.grantUriPermission(pkg, uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
                Timber.d("NOW-PLAYING-HD grant package=%s", pkg)
            } catch (_: Exception) {
                // Host may not exist on this device. The legacy bitmap remains available.
            }
        }
        prune(dir, file)
        Timber.d("NOW-PLAYING-HD ready actual=%dx%d bytes=%d cacheHit=%s",
            info.outWidth, info.outHeight, file.length(), existing != null)
        uri
    }

    private fun imageInfo(file: File): BitmapFactory.Options? {
        if (!file.isFile || file.length() !in 1..NowPlayingArtworkPolicy.MAX_BYTES) return null
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(file.path, options)
        return options.takeIf { it.outWidth in 1..4096 && it.outHeight in 1..4096 &&
            it.outMimeType in MIME_EXTENSIONS.keys }
    }

    private fun download(dir: File, hash: String, target: String): File {
        val tmp = File.createTempFile("cover-", ".part", dir)
        try {
            val connection = URL(target).openConnection() as HttpURLConnection
            try {
                connection.instanceFollowRedirects = false
                connection.connectTimeout = 5000
                connection.readTimeout = 5000
                connection.useCaches = false
                connection.setRequestProperty("Accept", "image/jpeg,image/png,image/webp")
                // No auth, cookies, or app-specific headers are copied from the playback client.
                val deadline = SystemClock.elapsedRealtime() + 15000L
                if (connection.responseCode != HttpURLConnection.HTTP_OK) throw IOException("Artwork HTTP error")
                val declared = connection.getHeaderField("Content-Length")?.toLongOrNull() ?: -1L
                if (declared > NowPlayingArtworkPolicy.MAX_BYTES) throw IOException("Artwork too large")
                connection.inputStream.use { input ->
                    tmp.outputStream().use { output ->
                        val buffer = ByteArray(16384)
                        var total = 0L
                        while (true) {
                            val count = input.read(buffer)
                            if (count < 0) break
                            total += count
                            if (total > NowPlayingArtworkPolicy.MAX_BYTES || SystemClock.elapsedRealtime() > deadline)
                                throw IOException("Artwork download limit")
                            output.write(buffer, 0, count)
                        }
                    }
                }
            } finally { connection.disconnect() }
            val info = imageInfo(tmp) ?: throw IOException("Unsupported artwork")
            val file = File(dir, "$hash.${MIME_EXTENSIONS.getValue(info.outMimeType!!)}")
            if (file.exists() && !file.delete()) throw IOException("Artwork replacement failed")
            if (!tmp.renameTo(file)) throw IOException("Artwork cache commit failed")
            return file
        } finally { tmp.delete() }
    }

    private fun prune(dir: File, keep: File) {
        val files = dir.listFiles()?.filter { it.isFile && it != keep }?.sortedByDescending { it.lastModified() }.orEmpty()
        var bytes = keep.length()
        var count = 1
        for (file in files) {
            if (file.extension !in MIME_EXTENSIONS.values || count >= NowPlayingArtworkPolicy.CACHE_FILES ||
                bytes + file.length() > NowPlayingArtworkPolicy.CACHE_BYTES) {
                runCatching { app.revokeUriPermission(localUri(file), Intent.FLAG_GRANT_READ_URI_PERMISSION) }
                file.delete()
            } else {
                bytes += file.length()
                count++
            }
        }
    }

    private companion object {
        val cacheLock = Any()
        val MIME_EXTENSIONS = mapOf("image/jpeg" to "jpg", "image/png" to "png", "image/webp" to "webp")
        val READERS = listOf("com.google.android.projection.gearhead", "com.android.car.media",
            "com.google.android.car.media", "com.android.systemui")
    }
}
