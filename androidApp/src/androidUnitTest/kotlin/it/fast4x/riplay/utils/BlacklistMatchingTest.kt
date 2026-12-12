package it.fast4x.riplay.utils

import it.fast4x.riplay.data.models.Blacklist
import it.fast4x.riplay.enums.BlacklistType
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class BlacklistMatchingTest {

    private fun entry(type: BlacklistType, path: String) =
        Blacklist(type = type.name, path = path)

    @Test
    fun normalizesSeparatorsAndTrailingSlashes() {
        assertEquals("Music/Rock", normalizeBlacklistPath("Music/Rock/"))
        assertEquals("Music/Rock", normalizeBlacklistPath("/Music/Rock/"))
        assertEquals("Music/Rock", normalizeBlacklistPath("  Music\\Rock  "))
        assertEquals("", normalizeBlacklistPath(null))
        assertEquals("", normalizeBlacklistPath("/"))
    }

    @Test
    fun folderEntryMatchesFolderAndSubfolders() {
        val entry = entry(BlacklistType.Folder, "/Music/Rock/")

        assertTrue(isBlacklistedPath(entry.type, entry.path, "Music/Rock/"))
        assertTrue(isBlacklistedPath(entry.type, entry.path, "Music/Rock/Live/"))
        assertTrue(isBlacklistedPath(entry.type, entry.path, "/Music/Rock/Live/track.mp3"))
    }

    @Test
    fun folderEntryDoesNotMatchSiblingWithSamePrefix() {
        val entry = entry(BlacklistType.Folder, "Music/Rock")

        // "Rock2" non è una sottocartella di "Rock": il vecchio startsWith
        // senza separatore lo avrebbe nascosto per errore.
        assertFalse(isBlacklistedPath(entry.type, entry.path, "Music/Rock2/"))
        assertTrue(isBlacklistedPath(entry.type, entry.path, "Music/Rock"))
    }

    @Test
    fun songAndVideoEntriesMatchOnlyExactIds() {
        val song = entry(BlacklistType.Song, "dQw4w9WgXcQ")
        val video = entry(BlacklistType.Video, "abc123")

        assertTrue(isBlacklistedPath(song.type, song.path, "dQw4w9WgXcQ"))
        assertFalse(isBlacklistedPath(song.type, song.path, "dQw4w9WgXcQ2"))
        assertTrue(isBlacklistedPath(video.type, video.path, "abc123"))
        assertFalse(isBlacklistedPath(video.type, video.path, "abc123/extra"))
    }

    @Test
    fun isBlacklistedSongChecksIdAndFolder() {
        val entries = listOf(
            entry(BlacklistType.Song, "song-id"),
            entry(BlacklistType.Folder, "Music/Rock/")
        )

        assertTrue(entries.isBlacklistedSong("song-id"))
        assertTrue(entries.isBlacklistedSong("other", "Music/Rock/Live/"))
        assertFalse(entries.isBlacklistedSong("other", "Music/Pop/"))
        assertFalse(entries.isBlacklistedSong(null, null))
    }

    @Test
    fun playlistAndAlbumOnlyMatchOwnType() {
        val entries = listOf(entry(BlacklistType.Playlist, "42"))

        assertTrue(entries.isBlacklisted(BlacklistType.Playlist, "42"))
        assertFalse(entries.isBlacklisted(BlacklistType.Album, "42"))
        assertFalse(entries.isBlacklisted(BlacklistType.Song, "42"))
    }

    @Test
    fun playlistBrowseIdIgnoresVlPrefix() {
        // Le sezioni Home espongono il browseId con prefisso "VL", mentre le
        // playlist salvate nel DB lo memorizzano senza: il match deve funzionare
        // in entrambe le direzioni.
        assertTrue(isBlacklistedPath(BlacklistType.Playlist.name, "PLabc123", "VLPLabc123"))
        assertTrue(isBlacklistedPath(BlacklistType.Playlist.name, "VLPLabc123", "PLabc123"))
        assertFalse(isBlacklistedPath(BlacklistType.Playlist.name, "PLabc123", "PLother"))
    }

    @Test
    fun numericLocalPlaylistMatchesById() {
        assertTrue(isBlacklistedPath(BlacklistType.Playlist.name, "42", "42"))
        assertFalse(isBlacklistedPath(BlacklistType.Playlist.name, "42", "43"))
    }
}
