package it.fast4x.riplay.extensions.musicbrainz.utils

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotEquals

class IdentityUtilsTest {

    @Test
    fun `different artists in the same non-Latin alphabet are not the same artist`() {
        val names = listOf(
            "宇多田ヒカル", "米津玄師", "Кино", "Земфира", "아이유", "방탄소년단",
            "فيروز", "أم كلثوم", "עומר אדם", "Χάρις Αλεξίου", "राम", "रमा", "คาราบาว", "!!!", "†††"
        )

        assertEquals(names.size, names.map { IdentityUtils.normalizeArtistName(it) }.toSet().size)
    }

    @Test
    fun `different albums with non-Latin or symbol titles are not the same album`() {
        val titles = listOf(
            "初恋", "無限大", "Группа крови", "Звезда по имени Солнце",
            "ベスト Ⅰ", "ベスト Ⅱ", "÷ (Deluxe)", "x (Deluxe Edition)", "+", "="
        )

        assertEquals(titles.size, titles.map { IdentityUtils.normalizeAlbumTitle(it) }.toSet().size)
    }

    @Test
    fun `case, punctuation, articles and editions are still ignored`() {
        assertEquals("beatles", IdentityUtils.normalizeArtistName("The Beatles"))
        assertEquals("acdc", IdentityUtils.normalizeArtistName(" AC/DC "))
        assertEquals("abbeyroad", IdentityUtils.normalizeAlbumTitle("Abbey Road (Super Deluxe Edition)"))
        assertEquals(
            IdentityUtils.normalizeAlbumTitle("Звезда по имени Солнце"),
            IdentityUtils.normalizeAlbumTitle("ЗВЕЗДА ПО ИМЕНИ «СОЛНЦЕ» (Remastered)")
        )
        assertEquals(
            IdentityUtils.normalizeAlbumTitle("÷"),
            IdentityUtils.normalizeAlbumTitle("÷ (Deluxe)")
        )
    }

    @Test
    fun `the way a letter or an emoji is encoded does not matter`() {
        assertEquals(
            IdentityUtils.normalizeArtistName("Beyonc\u00E9"),
            IdentityUtils.normalizeArtistName("Beyonce\u0301")
        )
        assertEquals(
            IdentityUtils.normalizeArtistName("Israel Kamakawiwo'ole"),
            IdentityUtils.normalizeArtistName("Israel Kamakawiwo\u02BBole")
        )
        assertEquals("love", IdentityUtils.normalizeAlbumTitle("Love \u2764\uFE0F"))
        assertEquals("", IdentityUtils.normalizeArtistName("  "))
    }

    @Test
    fun `non-Latin names can be compared`() {
        assertEquals(1f, IdentityUtils.nameSimilarity("米津玄師", "米津玄師"))
        assertNotEquals(1f, IdentityUtils.nameSimilarity("Кино", "Земфира"))
    }
}
