package it.fast4x.riplay.musicvault

import android.net.Uri
import it.fast4x.riplay.data.models.Song

/**
 * Stub del flavor foss: Music Vault non è disponibile (nessun plugin/Python),
 * quindi ogni risoluzione ritorna null/"" e le funzioni di download non fanno
 * nulla. Le firme devono combaciare con la variante full perché il source set
 * `main` le richiama (MediaItemUtils, PlayerService, BridgeIntegration).
 */
object MusicVaultRepository {
    fun getOutputDir(): String = ""

    fun resolveAudioFile(song: Song): Any? = null

    fun resolveMusicVaultUri(song: Song): Uri? = null

    fun resolveMusicVaultUri(fileName: String?): Uri? = null

    fun resolveThumbnailUri(song: Song): Uri? = null

    fun fileExists(song: Song): Boolean = false

    fun deleteFile(fileName: String?) = Unit

    fun deleteFiles(song: Song) = Unit
}