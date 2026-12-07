package it.fast4x.riplay.utils

import it.fast4x.riplay.data.models.Song
import it.fast4x.riplay.data.models.SongEntity

/**
 * Origine/sorgente di un brano all'interno della lista unificata di HomeSongs.
 *
 *  - [Online]      brani da YouTube/YouTube Music (richiedono rete per il playback).
 *  - [MusicVault]  brani scaricati/sincronizzati localmente tramite MusicVault (riproducibili offline).
 *  - [OnDevice]    brani della libreria locale del dispositivo (MediaStore, id `local:`).
 *  - [WebDav]      brani remoti su account WebDAV (richiedono rete).
 */
enum class SongOrigin {
    Online,
    MusicVault,
    OnDevice,
    WebDav;

    /**
     * `true` se il playback richiede una connessione dati.
     * MusicVault e OnDevice sono brani locali e restano riproducibili offline.
     */
    val requiresNetwork: Boolean
        get() = this == Online || this == WebDav

    /**
     * `true` se il brano è sempre riproducibile anche senza rete.
     */
    val isOfflineCapable: Boolean
        get() = this == MusicVault || this == OnDevice
}

/** Origine di un [Song] derivata dai prefissi/id e dallo stato MusicVault. */
val Song.origin: SongOrigin
    get() = when {
        isMusicVault -> SongOrigin.MusicVault
        isLocal -> SongOrigin.OnDevice
        isWebDav -> SongOrigin.WebDav
        else -> SongOrigin.Online
    }

/** Origine di un [SongEntity] (delega a [Song.origin]). */
val SongEntity.origin: SongOrigin
    get() = song.origin
