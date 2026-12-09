package it.fast4x.riplay.utils

import it.fast4x.androidyoutubeplayer.core.player.YouTubePlayerVideoQuality
import it.fast4x.riplay.extensions.appsettings.models.AppSettings

/**
 * Politica qualità del player YouTube online (motore AYP).
 *
 * La qualità scelta dall'utente è una preferenza; il risparmio dati la limita ulteriormente:
 *  - [AppSettings.youtubeDataSaving]: sempre, su Wi-Fi e rete mobile;
 *  - [AppSettings.youtubeDataSavingOnMobile]: solo su rete a consumo, e solo se l'utente lo abilita
 *    (chi ha un piano dati capiente non deve essere penalizzato).
 *
 * Il cap è [DATA_SAVING_CAP] (360p): riduce molto il track video mantenendo un audio decente.
 * La qualità audio non viene toccata direttamente e YouTube può comunque scegliere diversamente.
 */
object YouTubeQualityPolicy {

    /** Cap del risparmio dati. 360p: risparmio forte sul video, audio ancora adeguato. */
    val DATA_SAVING_CAP: YouTubePlayerVideoQuality.Mode = YouTubePlayerVideoQuality.Mode.P360

    /** True se il risparmio dati deve essere applicato adesso (manuale o automatico su rete mobile). */
    fun isDataSavingActive(settings: AppSettings, metered: Boolean): Boolean =
        settings.youtubeDataSaving ||
            (settings.youtubeDataSavingOnMobile && metered)

    /** Qualità effettiva da scrivere nella memoria qualità di YouTube. */
    fun effectiveMode(settings: AppSettings, metered: Boolean): YouTubePlayerVideoQuality.Mode {
        val preferred = settings.youtubeVideoQuality.toPlayerMode()
        if (!isDataSavingActive(settings, metered)) return preferred

        val capHeight = DATA_SAVING_CAP.height ?: return preferred
        val preferredHeight = preferred.height
        // Se l'utente ha scelto una qualità già più bassa del cap, si rispetta la sua scelta.
        return if (preferredHeight != null && preferredHeight <= capHeight) preferred else DATA_SAVING_CAP
    }
}
