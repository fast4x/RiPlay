package vlcj

import com.sun.jna.NativeLibrary.addSearchPath
import exception.catch
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import player.PlayerController
import player.PlayerState
import uk.co.caprica.vlcj.binding.support.runtime.RuntimeUtil
import uk.co.caprica.vlcj.factory.MediaPlayerFactory
import uk.co.caprica.vlcj.factory.discovery.NativeDiscovery
import uk.co.caprica.vlcj.player.base.Equalizer
import uk.co.caprica.vlcj.player.base.MediaPlayer
import uk.co.caprica.vlcj.player.base.MediaPlayerEventAdapter
import uk.co.caprica.vlcj.player.embedded.EmbeddedMediaPlayer
import java.nio.file.Paths
import kotlin.io.path.pathString

class VlcjController : PlayerController {

    /**
     * STEP 3i: callback di FINE BRANO naturale (evento finished di libVLC,
     * che arriva SOLO al termine naturale del media, non su stop/pausa).
     * Gancio dell'avanzamento automatico della coda di riproduzione anche
     * per i brani locali (motore VLCJ).
     */
    var onEnded: (() -> Unit)? = null

    init {
        // Ricerca libvlc multipiattaforma: Windows (libvlc.dll), Linux (libvlc.so), macOS (libvlc.dylib)
        val libName = when {
            RuntimeUtil.isWindows() -> "libvlc.dll"
            RuntimeUtil.isMac() -> "libvlc.dylib"
            else -> "libvlc.so"
        }
        addSearchPath(
            RuntimeUtil.getLibVlcLibraryName(),
            Paths.get(System.getProperty("user.dir"), "lib", libName).pathString
        )
        NativeDiscovery().discover()
    }

    internal val factory by lazy { MediaPlayerFactory() }

    internal var player: EmbeddedMediaPlayer? = null
        private set

    // ── Equalizer VLC (10 bande, -20..+20 dB): null = spento ────────────
    @Volatile
    private var equalizerAmps: FloatArray? = null
    @Volatile
    private var equalizerPreamp: Float = 0f

    /**
     * Imposta (o azzera, con amps=null) l'equalizzatore: viene applicato
     * subito al player corrente e a OGNI nuovo load (il player viene
     * ricreato a ogni brano).
     */
    fun setEqualizer(amps: FloatArray?, preamp: Float = 0f) {
        equalizerAmps = amps?.copyOf()
        equalizerPreamp = preamp
        applyEqualizerTo(player)
    }

    private fun applyEqualizerTo(target: MediaPlayer?) {
        target ?: return
        catch {
            val amps = equalizerAmps
            if (amps == null) {
                target.audio().setEqualizer(null)
            } else {
                val eq = Equalizer(amps.size)
                eq.setPreamp(equalizerPreamp)
                eq.setAmps(amps)
                target.audio().setEqualizer(eq)
            }
        }
    }

    private val stateListener = object : MediaPlayerEventAdapter() {
        override fun mediaPlayerReady(mediaPlayer: MediaPlayer) {
            catch { mediaPlayer.audio().setVolume(50) }
            _state.update { it.copy(duration = mediaPlayer.status().length()) }
        }

        override fun playing(mediaPlayer: MediaPlayer) {
            _state.update { it.copy(isPlaying = true) }
        }

        override fun paused(mediaPlayer: MediaPlayer) {
            _state.update { it.copy(isPlaying = false) }
        }

        override fun stopped(mediaPlayer: MediaPlayer) {
            _state.update { it.copy(isPlaying = false) }
        }

        override fun finished(mediaPlayer: MediaPlayer) {
            _state.update { it.copy(isPlaying = false) }
            // STEP 3i: fine naturale del media -> avanza la coda
            onEnded?.invoke()
        }

        override fun muted(mediaPlayer: MediaPlayer, muted: Boolean) {
            _state.update { it.copy(isMuted = muted) }
        }

        override fun volumeChanged(mediaPlayer: MediaPlayer, volume: Float) {
            _state.update { it.copy(volume = volume) }
        }

        override fun timeChanged(mediaPlayer: MediaPlayer, newTime: Long) {
            _state.update { it.copy(timestamp = newTime) }
        }
    }

    private val _state = MutableStateFlow(PlayerState())

    override val state: StateFlow<PlayerState>
        get() = _state.asStateFlow()

    override fun load(url: String) = catch {
        // STEP 3: ogni load crea un NUOVO EmbeddedMediaPlayer: il precedente
        // va fermato e rilasciato, altrimenti resta attivo in memoria
        // (perdita di risorse + audio potenzialmente ancora attivo)
        player?.run {
            runCatching { controls().stop() }
            runCatching { events()?.removeMediaPlayerEventListener(stateListener) }
            runCatching { release() }
        }
        // STEP 3ao: credenziali HTTP Basic PENDENTI (impostate dal routing
        // per i brani WebDAV prima del load): passate come opzioni VLC al
        // modulo di accesso http/https. Null = nessuna opzione.
        val authOptions: Array<String> = pendingHttpAuth?.let { (user, pass) ->
            arrayOf(":http-user=$user", ":http-password=$pass")
        } ?: arrayOf()
        player = factory.mediaPlayers()?.newEmbeddedMediaPlayer()?.apply {
            events()?.addMediaPlayerEventListener(stateListener)
            media()?.prepare(url, *authOptions)
            // riapplica l'equalizzatore al nuovo player (se attivo)
            applyEqualizerTo(this)
        }
    }

    /**
     * STEP 3ao: credenziali HTTP Basic da usare SOLO per il PROSSIMO load
     * (brani WebDAV: server con autenticazione). Consumato da load().
     */
    @Volatile
    var pendingHttpAuth: Pair<String, String>? = null

    override fun play() = catch {
        player?.controls()?.play()
    }

    override fun pause() = catch {
        player?.controls()?.setPause(true)
    }

    override fun stop() = catch {
        player?.controls()?.stop()
    }

    override fun dispose() = catch {
        player?.run {
            controls().stop()
            events().removeMediaPlayerEventListener(stateListener)
            release()
        }
    }

    override fun seekTo(timestamp: Long) = catch {
        player?.controls()?.setTime(timestamp)
    }

    override fun setVolume(value: Float) = catch {
        player?.audio()?.setVolume((value * 100).toInt().coerceIn(0..100))
    }

    override fun toggleSound() = catch {
        player?.audio()?.mute()
    }
}