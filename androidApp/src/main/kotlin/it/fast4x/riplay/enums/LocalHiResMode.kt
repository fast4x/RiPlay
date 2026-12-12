package it.fast4x.riplay.enums

/**
 * Modalità di uscita audio per la riproduzione con ExoPlayer dei contenuti
 * LOCALI (file su device, Music Vault e WebDAV/Hi-Res).
 *
 * Contesto: in media3 il path PCM float (Hi-Res, 24/32 bit) e la catena
 * [androidx.media3.common.audio.SonicAudioProcessor] +
 * [androidx.media3.exoplayer.audio.SilenceSkippingAudioProcessor]
 * (velocità/pitch e skip del silenzio) si escludono: quando il sink scrive
 * float non inserisce la catena nel pipeline (Sonic esce solo a 16 bit).
 * Questa impostazione decide quale dei due comportamenti privilegiare.
 *
 * La scelta viene applicata alla creazione del player (PlayerService): un
 * cambio richiede il riavvio del servizio.
 */
enum class LocalHiResMode {
    /**
     * Automatica: output float (Hi-Res) se all'avvio del player velocità e
     * pitch sono 1x e lo skip del silenzio è disattivato; altrimenti 16 bit
     * con la catena di processing attiva. In questo modo chi usa velocità e
     * skip silenzio non li perde, chi ascolta bit-perfect ottiene l'Hi-Res.
     */
    Auto,

    /**
     * Hi-Res: output float sempre abilitato (media3 lo usa comunque solo per
     * PCM 24/32 bit o float). Sui brani Hi-Res velocità e skip del silenzio
     * non vengono applicati: priorità alla qualità massima.
     */
    HiRes,

    /**
     * Compatibilità: output sempre a 16 bit, velocità e skip del silenzio
     * sempre attivi. I file Hi-Res vengono ridotti a 16 bit (comportamento
     * storico del player).
     */
    Compatibility,
}
