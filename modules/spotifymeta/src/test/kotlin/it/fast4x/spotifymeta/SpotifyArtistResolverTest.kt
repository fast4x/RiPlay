package it.fast4x.spotifymeta

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull

/**
 * Test offline di [SpotifyArtistResolver] (nessuna rete).
 *
 * Il caso `searchUrl` e' anche un test di regressione: un crash in produzione
 * su Android 11 era causato dall'overload `URLEncoder.encode(String, Charset)`
 * (disponibile solo da Android 13). Il test gira sulla JVM, dove quel metodo
 * esiste, quindi qui si verifica solo che l'URL sia encodato correttamente
 * (niente '+', spazio come %20): il vincolo "non usare API livello 33" e'
 * documentato nel KDoc della funzione.
 */
class SpotifyArtistResolverTest {

    @Test
    fun `searchUrl encoda il nome come path segment`() {
        assertEquals(
            "https://open.spotify.com/search/Taylor%20Swift",
            SpotifyArtistResolver.searchUrl("Taylor Swift")
        )
        // nessun '+' (encoding form) nell'URL
        assertEquals(
            "https://open.spotify.com/search/AC%2FDC",
            SpotifyArtistResolver.searchUrl("AC/DC")
        )
        // caratteri riservati e unicode: nessuno spazio/'?' grezzo nell'output
        val url = SpotifyArtistResolver.searchUrl("Chi? Cosa & Perché")
        assertEquals(false, url.contains(' '))
        assertEquals(false, url.contains('?'))
        assertEquals(false, url.contains('&'))
    }

    @Test
    fun `searchUrl con nome vuoto resta un url valido`() {
        assertEquals("https://open.spotify.com/search/", SpotifyArtistResolver.searchUrl(""))
    }

    @Test
    fun `parseArtistId estrae l id da url uri e id nudo`() {
        val id = "06HL4z0CvFAxyc27GXpf02"
        assertEquals(id, SpotifyArtistResolver.parseArtistId("https://open.spotify.com/artist/$id"))
        assertEquals(
            id,
            SpotifyArtistResolver.parseArtistId("https://open.spotify.com/intl-it/artist/$id?si=abc")
        )
        assertEquals(id, SpotifyArtistResolver.parseArtistId("spotify:artist:$id"))
        assertEquals(id, SpotifyArtistResolver.parseArtistId("  $id  "))
    }

    @Test
    fun `parseArtistId rifiuta input non validi`() {
        assertNull(SpotifyArtistResolver.parseArtistId(null))
        assertNull(SpotifyArtistResolver.parseArtistId(""))
        assertNull(SpotifyArtistResolver.parseArtistId("Taylor Swift"))
        assertNull(SpotifyArtistResolver.parseArtistId("https://open.spotify.com/track/06HL4z0CvFAxyc27GXpf02"))
    }
}
