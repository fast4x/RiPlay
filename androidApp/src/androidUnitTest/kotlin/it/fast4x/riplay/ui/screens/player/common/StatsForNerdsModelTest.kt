package it.fast4x.riplay.ui.screens.player.common

import it.fast4x.androidyoutubeplayer.core.player.PlayerConstants
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class StatsForNerdsModelTest {

    private val unknown = "Unknown"

    private fun build(input: StatsInput): StatsContent = buildStatsContent(
        input = input,
        unknown = unknown,
        hiResLabel = "Hi-Res",
        formatFileSize = { bytes -> "${bytes / (1024 * 1024)} MB" },
        formatChannels = { count ->
            when (count) {
                1 -> "Mono"
                2 -> "Stereo"
                else -> "$count ch"
            }
        },
    )

    @Test
    fun youtubeQualityLabelMapsAllKnownValues() {
        assertEquals("144p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.TINY, unknown))
        assertEquals("240p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.SMALL, unknown))
        assertEquals("360p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.MEDIUM, unknown))
        assertEquals("480p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.LARGE, unknown))
        assertEquals("720p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD720, unknown))
        assertEquals("1080p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD1080, unknown))
        assertEquals("1440p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD1440, unknown))
        assertEquals("2160p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD2160, unknown))
        assertEquals("2880p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD2880, unknown))
        assertEquals("4320p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HD4320, unknown))
        assertEquals("> 1080p", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.HIGH_RES, unknown))
        assertEquals("Auto", youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.DEFAULT, unknown))
        assertEquals(unknown, youtubePlaybackQualityLabel(PlayerConstants.PlaybackQuality.UNKNOWN, unknown))
    }

    @Test
    fun onlineContentUsesYoutubeFieldsOnly() {
        val content = build(
            StatsInput(
                mediaId = "abc123",
                source = StatsSource.ONLINE,
                youtubeQuality = PlayerConstants.PlaybackQuality.HD1080,
                youtubeBufferedFraction = 0.5f,
                preferredQuality = "720p",
                loudnessDb = -7f,
                bitrate = 128000,
                sizeBytes = 123456,
                itag = 251,
            )
        )

        assertEquals(StatsSource.ONLINE, content.source)
        assertEquals(
            listOf("1080p", "50%", "-7.00 dB"),
            content.primaryItems.map { it.value }
        )
        assertEquals(
            listOf(
                StatsField.QUALITY,
                StatsField.BUFFERED,
                StatsField.LOUDNESS,
            ),
            content.primaryItems.map { it.field }
        )
        assertEquals(
            listOf(
                StatsField.ID,
                StatsField.SOURCE,
                StatsField.QUALITY,
                StatsField.PREFERRED_QUALITY,
                StatsField.BUFFERED,
                StatsField.LOUDNESS,
            ),
            content.detailItems.map { it.field }
        )
        assertFalse(content.detailItems.any { it.field == StatsField.BITRATE })
        assertFalse(content.detailItems.any { it.field == StatsField.SIZE })
        assertFalse(content.detailItems.any { it.field == StatsField.ITAG })
    }

    @Test
    fun onlineUnknownValuesFallBackToUnknown() {
        val content = build(StatsInput(mediaId = "abc", source = StatsSource.ONLINE))

        assertEquals(listOf(unknown, "0%", unknown), content.primaryItems.map { it.value })
    }

    @Test
    fun localFileContentUsesExoAudioDetails() {
        val content = build(
            StatsInput(
                mediaId = "local:42",
                source = StatsSource.LOCAL_FILE,
                sourceMimeType = "audio/flac",
                bitrate = 1_411_200,
                sizeBytes = 52_428_800,
                itag = 0,
                sampleRate = 48_000,
                channelCount = 2,
                isHiRes = true,
                location = "file:///storage/Music/track.flac",
            )
        )

        assertEquals(
            listOf("FLAC (audio/flac)", "1411 kbps", "50 MB"),
            content.primaryItems.map { it.value }
        )
        val byField = content.detailItems.associateBy { it.field }
        assertEquals("local:42", byField[StatsField.ID]?.value)
        assertEquals("48 kHz · Stereo · Hi-Res", byField[StatsField.AUDIO]?.value)
        assertEquals("track.flac", byField[StatsField.LOCATION]?.value)
        assertFalse(content.detailItems.any { it.field == StatsField.ITAG })
    }

    @Test
    fun webDavContentOmitsSizeAndShowsHostAndFile() {
        val content = build(
            StatsInput(
                mediaId = "webdav:https://nas.local/music/song.mp3",
                source = StatsSource.WEBDAV,
                sourceMimeType = "audio/mpeg",
                bitrate = 320_000,
                sizeBytes = null,
                location = "webdav:https://nas.local/music/song.mp3",
            )
        )

        assertEquals(StatsSource.WEBDAV, content.source)
        assertEquals(StatsField.SOURCE, content.primaryItems.last().field)
        assertFalse(content.detailItems.any { it.field == StatsField.SIZE })
        val byField = content.detailItems.associateBy { it.field }
        assertEquals("nas.local · song.mp3", byField[StatsField.LOCATION]?.value)
    }

    @Test
    fun itagIsShownOnlyWhenPositive() {
        val withItag = build(
            StatsInput(mediaId = "x", source = StatsSource.DIRECT_URL, itag = 251)
        )
        val zeroItag = build(
            StatsInput(mediaId = "x", source = StatsSource.DIRECT_URL, itag = 0)
        )

        assertEquals("251", withItag.detailItems.firstOrNull { it.field == StatsField.ITAG }?.value)
        assertTrue(zeroItag.detailItems.none { it.field == StatsField.ITAG })
    }

    @Test
    fun mimeTypeDisplayNameMapsFriendlyCodecNames() {
        assertEquals("MP3 (audio/mpeg)", mimeTypeDisplayName("audio/mpeg"))
        assertEquals("AAC (audio/mp4a-latm)", mimeTypeDisplayName("audio/mp4a-latm"))
        assertEquals("FLAC (audio/flac)", mimeTypeDisplayName("audio/flac"))
        assertEquals("Opus (audio/opus)", mimeTypeDisplayName("audio/opus"))
        assertEquals("application/octet-stream", mimeTypeDisplayName("application/octet-stream"))
        assertNull(mimeTypeDisplayName("  "))
        assertNull(mimeTypeDisplayName(null))
    }

    @Test
    fun sampleRateFormatting() {
        assertEquals("44.1 kHz", formatSampleRate(44_100))
        assertEquals("48 kHz", formatSampleRate(48_000))
        assertNull(formatSampleRate(0))
        assertNull(formatSampleRate(null))
    }

    @Test
    fun locationFormatting() {
        assertEquals("track.flac", displayLocation("file:///storage/Music/track.flac"))
        assertEquals("example.com · stream.mp3", displayLocation("https://example.com/live/stream.mp3?token=1"))
        assertEquals("nas.local · song.mp3", displayLocation("webdav:https://nas.local/music/song.mp3"))
        assertNull(displayLocation("content://media/external/audio/media/42"))
        assertNull(displayLocation(null))
    }

    @Test
    fun musicVaultShowsFullUriAndStoredReference() {
        val contentUri = "content://com.android.externalstorage.documents/tree/primary%3AMusicVault/" +
            "document/primary%3AMusicVault%2Fsong_abc.mp3"
        val content = build(
            StatsInput(
                mediaId = "abc",
                source = StatsSource.MUSIC_VAULT,
                location = contentUri,
                vaultFileReference = contentUri,
            )
        )

        val byField = content.detailItems.associateBy { it.field }
        assertEquals(contentUri, byField[StatsField.LOCATION]?.value)
        assertEquals(contentUri, byField[StatsField.VAULT_FILE]?.value)
    }

    @Test
    fun vaultFileReferenceIsOnlyShownForMusicVaultSources() {
        val content = build(
            StatsInput(
                mediaId = "local:42",
                source = StatsSource.LOCAL_FILE,
                location = "file:///storage/Music/track.flac",
                vaultFileReference = "should-not-appear.mp3",
            )
        )

        val byField = content.detailItems.associateBy { it.field }
        assertEquals("track.flac", byField[StatsField.LOCATION]?.value)
        assertNull(byField[StatsField.VAULT_FILE])
    }

    @Test
    fun addressFieldsGetAFullWidthRowAndOthersStayPaired() {
        val longUri = "content://com.android.externalstorage.documents/tree/primary%3AMusicVault/" +
            "document/primary%3AMusicVault%2F" + "a".repeat(120) + ".mp3"
        val content = build(
            StatsInput(
                mediaId = "abc",
                source = StatsSource.MUSIC_VAULT,
                sourceMimeType = "audio/mpeg",
                bitrate = 128_000,
                location = longUri,
                vaultFileReference = longUri,
            )
        )

        val rows = buildStatsDetailRows(content.detailItems)

        // Stessi campi e stesso ordine: cambia solo il raggruppamento in righe.
        assertEquals(content.detailItems, rows.flatten())
        assertTrue(rows.all { it.size in 1..2 })

        for (field in listOf(StatsField.LOCATION, StatsField.VAULT_FILE)) {
            val row = rows.single { row -> row.any { it.field == field } }
            assertEquals(listOf(field), row.map { it.field })
            assertTrue(field.isAddressField)
        }

        // I campi normali restano affiancati a coppie.
        assertTrue(rows.filter { it.size == 2 }.all { row -> row.none { it.field.isAddressField } })
        assertFalse(StatsField.ID.isAddressField)
        assertFalse(StatsField.SIZE.isAddressField)
    }

    @Test
    fun addressRowIsAloneAtTheBeginningOrTheEnd() {
        val items = listOf(
            StatsItem(StatsField.LOCATION, "file:///storage/Music/track.flac"),
            StatsItem(StatsField.ID, "x"),
            StatsItem(StatsField.SOURCE, ""),
            StatsItem(StatsField.VAULT_FILE, "track.mp3"),
        )
        assertEquals(
            listOf(
                listOf(StatsField.LOCATION),
                listOf(StatsField.ID, StatsField.SOURCE),
                listOf(StatsField.VAULT_FILE),
            ),
            buildStatsDetailRows(items).map { row -> row.map { it.field } }
        )
    }

    @Test
    fun sourceResolutionHandlesPrefixesAndFlags() {
        assertEquals(
            StatsSource.ONLINE,
            resolveStatsSource(true, false, false, true, "local:1", "webdav:", "local:")
        )
        assertEquals(
            StatsSource.WEBDAV,
            resolveStatsSource(false, false, false, false, "webdav:https://x/y.mp3", "webdav:", "local:")
        )
        assertEquals(
            StatsSource.MUSIC_VAULT,
            resolveStatsSource(false, false, true, true, "local:1", "webdav:", "local:")
        )
        assertEquals(
            StatsSource.LOCAL_FILE,
            resolveStatsSource(false, false, false, false, "local:1", "webdav:", "local:")
        )
        assertEquals(
            StatsSource.DIRECT_URL,
            resolveStatsSource(false, false, false, false, "https://x/y.mp3", "webdav:", "local:")
        )
    }
}

