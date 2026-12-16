package it.fast4x.riplay.session

/**
 * Pagina web ospite della sessione (single-file, zero risorse esterne).
 *
 * Il file vive in `src/main/resources/web/guest.html` e viene servito da
 * /session/<code>: nessuna dipendenza obbligatoria da font/CDN (la pagina
 * funziona anche in una LAN senza Internet). Le cover dei brani, quando
 * l'host fornisce un URL http(s) in `coverUrl`, sono caricate direttamente
 * dal browser con fallback gradiente+iniziali. Il caricamento avviene una
 * sola volta e resta in memoria.
 */
internal object SessionWeb {

    private const val RESOURCE = "/web/guest.html"

    private val fallback = """
        <!doctype html>
        <html lang="it"><head><meta charset="utf-8">
        <meta name="viewport" content="width=device-width, initial-scale=1, viewport-fit=cover">
        <title>RiPlay</title></head>
        <body style="font-family:-apple-system,BlinkMacSystemFont,'Segoe UI',Roboto,sans-serif;
                     background:#16171d;color:#e1e1e2;padding:24px">
          <h1>RiPlay</h1>
          <p>Pagina ospite non disponibile in questa build.</p>
        </body></html>
    """.trimIndent()

    val guestPage: String by lazy {
        runCatching {
            SessionWeb::class.java.getResourceAsStream(RESOURCE)
                ?.bufferedReader(Charsets.UTF_8)
                ?.use { it.readText() }
        }.getOrNull()?.takeIf { it.isNotBlank() } ?: fallback
    }
}
