package it.fast4x.riplay.ui.screens.player.common

import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import java.util.Locale
import kotlin.math.roundToInt

enum class StatsSource {
    ONLINE,
    LOCAL_FILE,
    MUSIC_VAULT,
    WEBDAV,
    DIRECT_URL,
}

enum class StatsField {
    ID,
    SOURCE,
    QUALITY,
    PREFERRED_QUALITY,
    BUFFERED,
    LOUDNESS,
    FORMAT,
    BITRATE,
    SIZE,
    ITAG,
    AUDIO,
    LOCATION,
    VAULT_FILE,
}

data class StatsItem(
    val field: StatsField,
    val value: String,
)

data class StatsContent(
    val source: StatsSource,
    val primaryItems: List<StatsItem>,
    val detailItems: List<StatsItem>,
)

/**
 * I campi che contengono un indirizzo (URI SAF, path, riferimento Vault)
 * possono essere molto lunghi: nella UI vanno a piena larghezza e su più
 * righe, senza essere troncati.
 */
val StatsField.isAddressField: Boolean
    get() = this == StatsField.LOCATION || this == StatsField.VAULT_FILE

/**
 * Raggruppa i campi della griglia dettagli in righe: un campo indirizzo
 * occupa da solo una riga intera, gli altri vengono accoppiati come prima.
 */
fun buildStatsDetailRows(items: List<StatsItem>): List<List<StatsItem>> {
    val rows = mutableListOf<List<StatsItem>>()
    val pending = mutableListOf<StatsItem>()
    for (item in items) {
        if (item.field.isAddressField) {
            if (pending.isNotEmpty()) {
                rows += pending.toList()
                pending.clear()
            }
            rows += listOf(item)
        } else {
            pending += item
            if (pending.size == 2) {
                rows += pending.toList()
                pending.clear()
            }
        }
    }
    if (pending.isNotEmpty()) rows += pending.toList()
    return rows
}

data class StatsInput(
    val mediaId: String,
    val source: StatsSource,
    val youtubeQuality: PlayerConstants.PlaybackQuality = PlayerConstants.PlaybackQuality.UNKNOWN,
    val youtubeBufferedFraction: Float = 0f,
    val preferredQuality: String? = null,
    val mediaMimeType: String? = null,
    val sourceMimeType: String? = null,
    val bitrate: Long? = null,
    val sizeBytes: Long? = null,
    val itag: Int? = null,
    val loudnessDb: Float? = null,
    val sampleRate: Int? = null,
    val channelCount: Int? = null,
    val isHiRes: Boolean = false,
    val location: String? = null,
    val vaultFileReference: String? = null,
)

fun buildStatsContent(
    input: StatsInput,
    unknown: String,
    hiResLabel: String,
    formatFileSize: (Long) -> String,
    formatChannels: (Int) -> String,
): StatsContent {
    val isOnline = input.source == StatsSource.ONLINE

    val sourceItem = StatsItem(StatsField.SOURCE, "")
    val idItem = StatsItem(StatsField.ID, input.mediaId)

    val qualityText = youtubePlaybackQualityLabel(input.youtubeQuality, unknown)
    val bufferedText = "${(input.youtubeBufferedFraction * 100f).roundToInt().coerceIn(0, 100)}%"
    val loudnessText = input.loudnessDb?.let { String.format(Locale.US, "%.2f dB", it) }

    val rawMime = input.sourceMimeType?.takeIf { it.isNotBlank() }
        ?: input.mediaMimeType?.takeIf { it.isNotBlank() }
    val formatText = mimeTypeDisplayName(rawMime) ?: unknown

    val bitrate = input.bitrate?.takeIf { it > 0 }
    val bitrateText = bitrate?.let { "${it / 1000} kbps" } ?: unknown
    val sizeText = input.sizeBytes?.takeIf { it > 0 }?.let(formatFileSize)

    val audioParts = listOfNotNull(
        formatSampleRate(input.sampleRate),
        input.channelCount?.takeIf { it > 0 }?.let(formatChannels),
        hiResLabel.takeIf { input.isHiRes },
    )
    val audioText = audioParts.takeIf { it.isNotEmpty() }?.joinToString(" · ")
    // Per il MusicVault l'indirizzo è la cosa che serve di più quando il brano
    // non parte: mostriamo l'URI completo (anche content:// SAF), non solo il
    // nome del file come per gli altri sorgenti.
    val locationText = if (input.source == StatsSource.MUSIC_VAULT) {
        input.location?.trim()?.takeIf { it.isNotEmpty() }
    } else {
        displayLocation(input.location)
    }

    if (isOnline) {
        val primary = listOf(
            StatsItem(StatsField.QUALITY, qualityText),
            StatsItem(StatsField.BUFFERED, bufferedText),
            StatsItem(StatsField.LOUDNESS, loudnessText ?: unknown),
        )
        val details = buildList {
            add(idItem)
            add(sourceItem)
            add(StatsItem(StatsField.QUALITY, qualityText))
            input.preferredQuality?.let { add(StatsItem(StatsField.PREFERRED_QUALITY, it)) }
            add(StatsItem(StatsField.BUFFERED, bufferedText))
            add(StatsItem(StatsField.LOUDNESS, loudnessText ?: unknown))
        }
        return StatsContent(
            source = input.source,
            primaryItems = primary,
            detailItems = details,
        )
    }

    val compactThird = sizeText?.let { StatsItem(StatsField.SIZE, it) } ?: sourceItem
    val primary = listOf(
        StatsItem(StatsField.FORMAT, formatText),
        StatsItem(StatsField.BITRATE, bitrateText),
        compactThird,
    )
    val details = buildList {
        add(idItem)
        add(sourceItem)
        add(StatsItem(StatsField.FORMAT, formatText))
        add(StatsItem(StatsField.BITRATE, bitrateText))
        sizeText?.let { add(StatsItem(StatsField.SIZE, it)) }
        input.itag?.takeIf { it > 0 }?.let { add(StatsItem(StatsField.ITAG, it.toString())) }
        audioText?.let { add(StatsItem(StatsField.AUDIO, it)) }
        locationText?.let { add(StatsItem(StatsField.LOCATION, it)) }
        if (input.source == StatsSource.MUSIC_VAULT) {
            input.vaultFileReference?.trim()?.takeIf { it.isNotEmpty() }?.let {
                add(StatsItem(StatsField.VAULT_FILE, it))
            }
        }
        loudnessText?.let { add(StatsItem(StatsField.LOUDNESS, it)) }
    }
    return StatsContent(
        source = input.source,
        primaryItems = primary,
        detailItems = details,
    )
}
fun resolveStatsSource(
    isYoutube: Boolean,
    isWebDav: Boolean,
    isMusicVault: Boolean,
    isLocal: Boolean,
    mediaId: String,
    webDavKeyPrefix: String,
    localKeyPrefix: String,
): StatsSource = when {
    isYoutube -> StatsSource.ONLINE
    isWebDav || mediaId.startsWith(webDavKeyPrefix) -> StatsSource.WEBDAV
    isMusicVault -> StatsSource.MUSIC_VAULT
    isLocal || mediaId.startsWith(localKeyPrefix) -> StatsSource.LOCAL_FILE
    else -> StatsSource.DIRECT_URL
}

fun youtubePlaybackQualityLabel(
    quality: PlayerConstants.PlaybackQuality,
    unknown: String,
): String = when (quality) {
    PlayerConstants.PlaybackQuality.TINY -> "144p"
    PlayerConstants.PlaybackQuality.SMALL -> "240p"
    PlayerConstants.PlaybackQuality.MEDIUM -> "360p"
    PlayerConstants.PlaybackQuality.LARGE -> "480p"
    PlayerConstants.PlaybackQuality.HD720 -> "720p"
    PlayerConstants.PlaybackQuality.HD1080 -> "1080p"
    PlayerConstants.PlaybackQuality.HD1440 -> "1440p"
    PlayerConstants.PlaybackQuality.HD2160 -> "2160p"
    PlayerConstants.PlaybackQuality.HD2880 -> "2880p"
    PlayerConstants.PlaybackQuality.HD4320 -> "4320p"
    PlayerConstants.PlaybackQuality.HIGH_RES -> "> 1080p"
    PlayerConstants.PlaybackQuality.DEFAULT -> "Auto"
    PlayerConstants.PlaybackQuality.UNKNOWN -> unknown
}

fun mimeTypeDisplayName(mimeType: String?): String? {
    val raw = mimeType?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val normalized = raw.substringBefore(';').trim().lowercase(Locale.US)
    val friendly = when (normalized) {
        "audio/mpeg", "audio/mp3" -> "MP3"
        "audio/mp4", "audio/mp4a-latm", "audio/aac", "audio/x-aac" -> "AAC"
        "audio/flac", "audio/x-flac" -> "FLAC"
        "audio/ogg", "application/ogg" -> "OGG"
        "audio/opus" -> "Opus"
        "audio/wav", "audio/x-wav", "audio/wave" -> "WAV"
        "audio/webm" -> "WebM Audio"
        "video/mp4" -> "MP4"
        "video/webm" -> "WebM"
        else -> null
    }
    return if (friendly == null) raw else "$friendly ($raw)"
}

fun formatSampleRate(sampleRate: Int?): String? {
    if (sampleRate == null || sampleRate <= 0) return null
    return if (sampleRate % 1000 == 0) {
        "${sampleRate / 1000} kHz"
    } else {
        String.format(Locale.US, "%.1f kHz", sampleRate / 1000f)
    }
}

fun displayLocation(uri: String?): String? {
    val raw = uri?.trim()?.takeIf { it.isNotEmpty() } ?: return null
    val normalized = raw.removePrefix("webdav:")
    return try {
        val parsed = java.net.URI(normalized)
        when (parsed.scheme?.lowercase(Locale.US)) {
            "http", "https" -> {
                val host = parsed.host ?: return null
                val fileName = parsed.path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
                if (fileName != null) "$host · $fileName" else host
            }
            "file" -> parsed.path?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
            "content" -> null
            else -> parsed.schemeSpecificPart?.substringAfterLast('/')?.takeIf { it.isNotBlank() }
        }
    } catch (e: Exception) {
        null
    }
}

