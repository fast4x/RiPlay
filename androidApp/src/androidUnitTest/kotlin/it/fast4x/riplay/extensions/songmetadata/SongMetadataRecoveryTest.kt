package it.fast4x.riplay.extensions.songmetadata

import it.fast4x.riplay.data.models.Song
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class SongMetadataRecoveryTest {

    private fun song(
        id: String = "dQw4w9WgXcQ",
        title: String = "Never Gonna Give You Up",
        artistsText: String? = "Rick Astley",
        durationText: String? = "3:33",
        thumbnailUrl: String? = "https://example.com/cover.jpg",
        isPodcast: Int = 0,
    ) = Song(
        id = id,
        title = title,
        artistsText = artistsText,
        durationText = durationText,
        thumbnailUrl = thumbnailUrl,
        isPodcast = isPodcast,
    )

    @Test
    fun completeSongHasNothingToRecover() {
        val song = song()

        assertFalse(song.hasIncompleteMetadata())
        assertFalse(song.isEligibleForMetadataRecovery())
    }

    @Test
    fun missingArtistDurationOrThumbnailMakesSongIncomplete() {
        assertTrue(song(artistsText = null).isEligibleForMetadataRecovery())
        assertTrue(song(artistsText = "   ").isEligibleForMetadataRecovery())
        assertTrue(song(durationText = null).isEligibleForMetadataRecovery())
        assertTrue(song(durationText = "").isEligibleForMetadataRecovery())
        assertTrue(song(durationText = "0:00").isEligibleForMetadataRecovery())
        assertTrue(song(thumbnailUrl = null).isEligibleForMetadataRecovery())
        assertTrue(song(thumbnailUrl = "").isEligibleForMetadataRecovery())
        assertTrue(song(title = "   ").isEligibleForMetadataRecovery())
    }

    @Test
    fun onlyYouTubeMusicSongsAreEligible() {
        // locali, WebDAV, Spotify/Deezer e podcast non si possono risolvere con il videoId.
        assertFalse(song(id = "local:123").isEligibleForMetadataRecovery())
        assertFalse(song(id = "webdav:abc").isEligibleForMetadataRecovery())
        assertFalse(song(id = "spotify:track:abc").isEligibleForMetadataRecovery())
        assertFalse(song(id = "deezer:track:abc").isEligibleForMetadataRecovery())
        assertFalse(song(id = "").isEligibleForMetadataRecovery())
        assertFalse(song(isPodcast = 1).isEligibleForMetadataRecovery())
    }

    @Test
    fun recoveredMetadataFillsOnlyMissingFields() {
        val incomplete = song(artistsText = null, durationText = null, thumbnailUrl = null)
        val updated = incomplete.withRecoveredMetadata(
            RecoveredSongMetadata(
                artistsText = "Rick Astley",
                durationText = "3:33",
                thumbnailUrl = "https://example.com/cover.jpg",
            )
        )

        assertEquals("Rick Astley", updated.artistsText)
        assertEquals("3:33", updated.durationText)
        assertEquals("https://example.com/cover.jpg", updated.thumbnailUrl)
        assertEquals(incomplete.id, updated.id)
        assertEquals(incomplete.title, updated.title)
        assertFalse(updated.hasIncompleteMetadata())
    }

    @Test
    fun zeroDurationIsTreatedAsMissingAndReplaced() {
        val updated = song(durationText = "0:00").withRecoveredMetadata(
            RecoveredSongMetadata(durationText = "3:33")
        )

        assertEquals("3:33", updated.durationText)
    }

    @Test
    fun existingValuesAreNeverOverwritten() {
        val original = song(
            title = "Titolo personale",
            artistsText = "Artista personale",
            durationText = "4:01",
            thumbnailUrl = "https://example.com/personale.jpg",
        )
        val updated = original.withRecoveredMetadata(
            RecoveredSongMetadata(
                title = "Titolo online",
                artistsText = "Artista online",
                durationText = "4:05",
                thumbnailUrl = "https://example.com/online.jpg",
            )
        )

        assertEquals(original, updated)
    }

    @Test
    fun onlyTheAvailableRecoveredFieldsAreApplied() {
        val incomplete = song(artistsText = null, durationText = null, thumbnailUrl = null)
        val updated = incomplete.withRecoveredMetadata(
            RecoveredSongMetadata(artistsText = "Rick Astley")
        )

        assertEquals("Rick Astley", updated.artistsText)
        assertEquals(null, updated.durationText)
        assertEquals(null, updated.thumbnailUrl)
    }

    @Test
    fun blankRecoveredValuesAreIgnored() {
        val incomplete = song(artistsText = null, durationText = null, thumbnailUrl = null)
        val updated = incomplete.withRecoveredMetadata(
            RecoveredSongMetadata(
                artistsText = "   ",
                durationText = "0:00",
                thumbnailUrl = "",
            )
        )

        assertEquals(incomplete, updated)
    }
}
