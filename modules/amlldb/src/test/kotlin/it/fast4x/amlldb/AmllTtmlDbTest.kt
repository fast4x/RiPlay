package it.fast4x.amlldb

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Verifica il parser TTML, le conversioni LRC e il matching dell'indice su un
 * estratto REALE della AMLL TTML DB (brano "祝福" di YOASOBI).
 */
class AmllTtmlDbTest {

    private val sampleTtml = """
        <tt xmlns="http://www.w3.org/ns/ttml" xmlns:ttm="http://www.w3.org/ns/ttml#metadata" xmlns:amll="http://www.example.com/ns/amll">
        <head><metadata xmlns="">
        <ttm:agent type="person" xml:id="v1"/>
        <amll:meta key="ncmMusicId" value="1983292457"/>
        <amll:meta key="musicName" value="祝福"/>
        <amll:meta key="artists" value="YOASOBI"/>
        <amll:meta key="ttmlAuthorGithubLogin" value="Steve-xmh"/>
        </metadata></head>
        <body dur="03:01.128"><div xmlns="" begin="00:00.917" end="03:01.128">
        <p begin="00:00.917" end="00:03.669" ttm:agent="v1" itunes:key="L1">
        <span begin="00:00.917" end="00:01.169">遥</span>
        <span begin="00:01.169" end="00:01.385">か</span>
        <span begin="00:01.385" end="00:01.743">遠</span>
        <span ttm:role="x-translation" xml:lang="zh-CN">将那浮在银河中的遥远星球</span>
        <span ttm:role="x-roman">ha ru ka</span>
        </p>
        <p begin="00:03.669" end="00:06.374" ttm:agent="v1" itunes:key="L2">
        <span begin="00:03.669" end="00:03.985">Hello</span>
        <span begin="00:03.985" end="00:04.242">world</span>
        <span ttm:role="x-bg"><span begin="00:04.242" end="00:05.000">(echo)</span></span>
        </p>
        </div></body></tt>
    """.trimIndent()

    @Test
    fun `parse estrae metadati righe parole e extra`() {
        val lyrics = AmllTtmlParser.parse(sampleTtml)

        assertEquals("祝福", lyrics.musicName)
        assertEquals(listOf("YOASOBI"), lyrics.artists)
        assertEquals("Steve-xmh", lyrics.author)
        assertEquals(2, lyrics.lines.size)
        assertTrue(lyrics.hasWordTimings)

        val first = lyrics.lines[0]
        assertEquals(917L, first.startMs)
        assertEquals(3669L, first.endMs)
        assertEquals("遥か遠", first.text)
        assertEquals(listOf("遥", "か", "遠"), first.words.map { it.text })
        assertEquals(1169L, first.words[1].startMs)
        assertEquals(1385L, first.words[1].endMs)
        assertEquals("v1", first.agent)
        assertEquals("将那浮在银河中的遥远星球", first.translations.firstOrNull()?.text)
        assertEquals("zh-CN", first.translations.firstOrNull()?.lang)
        assertEquals("ha ru ka", first.romanization)

        // il coro (x-bg) non finisce nel testo cantato ma viene conservato
        val second = lyrics.lines[1]
        assertEquals("Hello world", second.text)
        assertEquals(1, second.background.size)
        assertEquals("(echo)", second.background.first().text)
    }

    @Test
    fun `parseTime gestisce tutti i time expression TTML`() {
        assertEquals(917L, AmllTtmlParser.parseTime("00:00.917"))
        assertEquals(181_128L, AmllTtmlParser.parseTime("03:01.128"))
        assertEquals(3_661_128L, AmllTtmlParser.parseTime("01:01:01.128"))
        assertEquals(500L, AmllTtmlParser.parseTime("500ms"))
        assertEquals(1_500L, AmllTtmlParser.parseTime("1.5s"))
        assertEquals(2_000L, AmllTtmlParser.parseTime("2"))
        assertNull(AmllTtmlParser.parseTime(null))
        assertNull(AmllTtmlParser.parseTime(""))
    }

    @Test
    fun `conversione LRC compatibile con i parser di RiPlay`() {
        val lyrics = AmllTtmlParser.parse(sampleTtml)
        val enhanced = lyrics.toEnhancedLrc()
        val lrc = lyrics.toLrc()

        // regex del parser karaoke Android (LRCLyricsKaraokeParser)
        val androidLine = Regex("""^\[(\d{2}):(\d{2})\.(\d{2,3})]""")
        val androidWord = Regex("""<(\d{2}):(\d{2})\.(\d{2,3})>([^<]*)""")
        // regex del parser rich sync desktop (parseRichSyncLyrics)
        val desktopLine = Regex("""^\[(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?]""")
        val desktopWord = Regex("""<(\d{1,2}):(\d{2})(?:[.,](\d{1,3}))?>([^<\n]*)""")

        enhanced.lines().forEach { line ->
            assertTrue(androidLine.containsMatchIn(line), "linea non valida: $line")
            assertTrue(desktopLine.containsMatchIn(line), "linea non valida: $line")
        }
        val firstLine = enhanced.lines().first()
        assertEquals(3, androidWord.findAll(firstLine).count())
        assertEquals(3, desktopWord.findAll(firstLine).count())
        assertTrue(firstLine.startsWith("[00:00.91]<00:00.91>遥"))

        assertEquals(
            listOf("[00:00.91]遥か遠", "[00:03.66]Hello world"),
            lrc.lines()
        )
        assertEquals("遥か遠\nHello world", lyrics.toPlainLyrics())
    }

    private val sampleIndex = """
        {"id":"000zi9gH0OEMMu","metadata":[["album",["祝福","THE BOOK 3"]],["artists",["YOASOBI"]],["musicName",["祝福"]],["ncmMusicId",["1983292457"]],["qqMusicId",["001KEjQl07j8DG","000zi9gH0OEMMu"]],["ttmlAuthorGithubLogin",["Steve-xmh"]]],"rawLyricFile":"1707033916660-39523898-506d891b.ttml"}
        {"id":"001KEjQl07j8DG","metadata":[["artists",["YOASOBI"]],["musicName",["祝福"]],["ncmMusicId",["1983292457"]]],"rawLyricFile":"1707033916660-39523898-506d891b.ttml"}
        {"id":"003odiGe2oJQ8L","metadata":[["album",["動く、動く"]],["artists",["水瀬いのり","久保ユリカ"]],["musicName",["Endless Journey"]]],"rawLyricFile":"1707061595242-72502111-9f828f6a.ttml"}
    """.trimIndent()

    @Test
    fun `indice JSONL e matching per titolo e artista`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_QQ, sampleIndex)
        assertEquals(3, entries.size)

        val match = AmllMatcher.best(
            title = "祝福 (Official Video)",
            artist = "YOASOBI",
            entries = entries
        )
        assertNotNull(match)
        assertEquals("祝福", match.entry.title)
        assertTrue(match.score > 0.9)

        val japanese = AmllMatcher.best("Endless Journey", "水瀬いのり", null, entries)
        assertNotNull(japanese)
        assertEquals("003odiGe2oJQ8L", japanese.entry.id)

        // artista completamente diverso: nessun match attendibile
        assertNull(AmllMatcher.best("Completely Different Song", "Someone Else", null, entries))
    }

    @Test
    fun `titolo nella forma Artista - Titolo viene agganciato`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_QQ, sampleIndex)

        // forma frequentissima nei titoli YouTube: artista, separatore, titolo
        val match = AmllMatcher.best(
            title = "YOASOBI - 祝福 (Official Music Video)",
            artist = "YOASOBI",
            entries = entries
        )
        assertNotNull(match)
        assertEquals("祝福", match.entry.title)

        // e con un separatore diverso (due punti)
        val colon = AmllMatcher.best(
            title = "YOASOBI: 祝福",
            artist = "YOASOBI",
            entries = entries
        )
        assertNotNull(colon)
        assertEquals("祝福", colon.entry.title)
    }

    @Test
    fun `rank espone i candidati piu' vicini per la diagnostica`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_QQ, sampleIndex)

        // nessun match accettabile...
        assertTrue(
            AmllMatcher.rank(
                title = "Endless Journey (Live at Budokan)",
                artist = "Qualcun Altro",
                entries = entries
            ).isEmpty()
        )
        // ...ma abbassando le soglie il candidato giusto emerge (serve ai log)
        val near = AmllMatcher.rank(
            title = "Endless Journey (Live at Budokan)",
            artist = "Qualcun Altro",
            entries = entries,
            minTitleScore = 0.35,
            minScore = 0.35
        )
        assertTrue(near.isNotEmpty())
        assertEquals("Endless Journey", near.first().entry.title)
    }

    /**
     * Indice ridotto per i casi "difficili": stesso artista con piu' versioni,
     * titoli che condividono parole e un titolo con refuso.
     */
    private val trickyIndex = """
        {"id":"v1","metadata":[["artists",["Artist"]],["musicName",["Song"]]],"rawLyricFile":null}
        {"id":"v2","metadata":[["artists",["Artist"]],["musicName",["Song (Live)"]]],"rawLyricFile":null}
        {"id":"v3","metadata":[["artists",["Artist"]],["musicName",["Song A"]]],"rawLyricFile":null}
        {"id":"v4","metadata":[["artists",["Artist"]],["musicName",["Song B"]]],"rawLyricFile":null}
        {"id":"v5","metadata":[["artists",["IU","Guest"]],["musicName",["Blueming"]]],"rawLyricFile":null}
    """.trimIndent()

    @Test
    fun `la versione giusta vince tra studio e live`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_NCM, trickyIndex)

        val live = AmllMatcher.best("Song (Live)", "Artist", null, entries)
        assertNotNull(live)
        assertEquals("Song (Live)", live.entry.title)
        assertTrue(live.versionPenalty == 0.0)

        // per il video studio la versione studio resta davanti al live
        val studio = AmllMatcher.best("Song", "Artist", null, entries)
        assertNotNull(studio)
        assertEquals("Song", studio.entry.title)
    }

    @Test
    fun `un refuso nel titolo non impedisce il match`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_NCM, trickyIndex)

        val match = AmllMatcher.best("Blumming", "IU", null, entries)
        assertNotNull(match)
        assertEquals("Blueming", match.entry.title)
    }

    @Test
    fun `titoli che condividono parole restano distinti`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_NCM, trickyIndex)

        assertEquals("Song A", AmllMatcher.best("Song A", "Artist", null, entries)?.entry?.title)
        assertEquals("Song B", AmllMatcher.best("Song B", "Artist", null, entries)?.entry?.title)
    }

    @Test
    fun `l'artista in featuring pesa meno del primo artista`() {
        val entries = AmllIndexParser.parse(AmllTtmlDb.PLATFORM_NCM, trickyIndex)

        val primary = AmllMatcher.best("Blueming", "IU", null, entries)
        assertNotNull(primary)
        assertEquals(1.0, primary.artistScore)

        val featured = AmllMatcher.best("Blueming", "Guest", null, entries)
        assertNotNull(featured)
        assertEquals(0.85, featured.artistScore)
    }

    @Test
    fun `normalizzazione NFKC e marcatori di versione`() {
        // forme a larghezza piena e spazio ideografico
        assertEquals("love song", AmllMatcher.normalize("ＬＯＶＥ　ＳＯＮＧ"))
        // accenti e apici tipografici (l'apostrofo viene rimosso dal confronto)
        assertEquals("cafe damour", AmllMatcher.normalize("Café d\u2019Amour"))
        assertEquals("dont stop", AmllMatcher.normalize("Don't Stop"))
        // marcatori di versione riconosciuti
        assertEquals(setOf("live"), AmllMatcher.versionTags("song live"))
        assertEquals(setOf("remastered"), AmllMatcher.versionTags("song remastered 2011"))
        assertTrue(AmllMatcher.versionTags("song official video").isEmpty())
    }
}
