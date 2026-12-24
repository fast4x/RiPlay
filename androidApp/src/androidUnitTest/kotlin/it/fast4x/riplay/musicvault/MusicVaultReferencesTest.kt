package it.fast4x.riplay.musicvault

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class MusicVaultReferencesTest {

    private val songId = "abcDEF12345"

    @Test
    fun keepsPlainFileName() {
        assertEquals("song_abcDEF12345.mp3", vaultFileNameFromReference("song_abcDEF12345.mp3"))
        assertEquals("song.mp3", vaultFileNameFromReference("  song.mp3  "))
        assertEquals("", vaultFileNameFromReference("   "))
    }

    @Test
    fun extractsNameFromAbsolutePath() {
        assertEquals(
            "song_abcDEF12345.mp3",
            vaultFileNameFromReference(
                "/storage/emulated/0/Android/data/it.fast4x.riplay/files/MusicVault/song_abcDEF12345.mp3"
            )
        )
    }

    @Test
    fun extractsNameFromFileUri() {
        assertEquals(
            "My Song.mp3",
            vaultFileNameFromReference(
                "file:///data/user/0/it.fast4x.riplay/files/MusicVault/My%20Song.mp3"
            )
        )
    }

    @Test
    fun extractsNameFromSafTreeDocumentUri() {
        assertEquals(
            "song_abcDEF12345.mp3",
            vaultFileNameFromReference(
                "content://com.android.externalstorage.documents/tree/primary%3AMusicVault/" +
                    "document/primary%3AMusicVault%2Fsong_abcDEF12345.mp3"
            )
        )
    }

    @Test
    fun extractsNameFromSafSingleDocumentUriAndDecodesIt() {
        assertEquals(
            "My Song: demo.mp3",
            vaultFileNameFromReference(
                "content://com.android.externalstorage.documents/document/" +
                    "primary%3AMusic%2FMy%20Song%3A%20demo.mp3"
            )
        )
    }

    @Test
    fun matchesCurrentNamingForAudioOnly() {
        val audio = "Titolo canzone_abcDEF12345.mp3"
        assertTrue(vaultFileNameMatchesSongId(audio, songId, forThumbnail = false))
        assertFalse(vaultFileNameMatchesSongId(audio, songId, forThumbnail = true))
    }

    @Test
    fun matchesThumbnailNaming() {
        val thumb = "Titolo canzone_abcDEF12345_thumb.jpg"
        assertTrue(vaultFileNameMatchesSongId(thumb, songId, forThumbnail = true))
        assertFalse(vaultFileNameMatchesSongId(thumb, songId, forThumbnail = false))
    }

    @Test
    fun matchesLegacyYtDlpNaming() {
        assertTrue(vaultFileNameMatchesSongId("Titolo canzone [abcDEF12345].webm", songId, false))
        assertTrue(vaultFileNameMatchesSongId("Titolo canzone [abcDEF12345].jpg", songId, true))
    }

    @Test
    fun matchesBackupRestoreDeduplicationSuffix() {
        assertTrue(vaultFileNameMatchesSongId("Titolo_abcDEF12345_1.mp3", songId, false))
        assertTrue(vaultFileNameMatchesSongId("Titolo_abcDEF12345_thumb_2.jpg", songId, true))
    }

    @Test
    fun doesNotMatchOtherSongOrPrefixOfAnotherId() {
        assertFalse(vaultFileNameMatchesSongId("Titolo_dQw4w9WgXcQ.mp3", songId, false))
        assertFalse(vaultFileNameMatchesSongId("Titolo_abcDEF123456.mp3", songId, false))
        assertFalse(vaultFileNameMatchesSongId("Titolo.mp3", songId, false))
        assertFalse(vaultFileNameMatchesSongId("Titolo_abcDEF12345.mp3", "", false))
    }

    @Test
    fun matchesSanitizedSongId() {
        val rawId = "yt:abc/123"
        assertEquals("yt_abc_123", sanitizeVaultSongId(rawId))
        assertTrue(vaultFileNameMatchesSongId("Titolo_yt_abc_123.mp3", rawId, false))
    }

    @Test
    fun detectsThumbnailExtensions() {
        assertTrue(isVaultThumbnailFileName("cover.JPG"))
        assertTrue(isVaultThumbnailFileName("cover.webp"))
        assertFalse(isVaultThumbnailFileName("track.mp3"))
        assertFalse(isVaultThumbnailFileName("track"))
    }
}
