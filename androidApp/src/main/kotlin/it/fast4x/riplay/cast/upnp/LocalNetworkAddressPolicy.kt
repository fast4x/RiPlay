package it.fast4x.riplay.cast.upnp

import java.net.URI

/**
 * Policy "solo rete locale" per gli URL della discovery UPnP/DLNA.
 *
 * Perche' esiste: il Network Security Config dell'app permette il cleartext a
 * livello base (vedi res/xml/network_security_config.xml) perche' non supporta
 * range CIDR e i renderer scoperti via SSDP hanno IP dinamici. Le risposte SSDP
 * pero' non sono autenticate: un device malevolo sulla rete potrebbe indicare
 * una LOCATION esterna. Qui imponiamo che gli URL http delle descrizioni siano
 * raggiungibili solo su indirizzi privati/loopback/link-local o nomi `.local`,
 * lasciando sempre passare https (dove TLS resta la garanzia).
 *
 * Oggetto puro (nessuna dipendenza Android): testabile su JVM.
 */
object LocalNetworkAddressPolicy {

    /**
     * True se l'URL puo' essere recuperato: `https` sempre, `http` solo verso la
     * rete locale. Altri schemi sono rifiutati.
     */
    fun isAllowedLocation(location: String): Boolean {
        val uri = runCatching { URI(location.trim()) }.getOrNull() ?: return false
        return when (uri.scheme?.lowercase()) {
            "https" -> uri.host?.isNotBlank() == true
            "http" -> isLocalNetworkHost(uri.host ?: return false)
            else -> false
        }
    }

    /**
     * True se l'host e' un indirizzo della rete locale o un nome risolvibile solo
     * localmente: IPv4 privato/loopback/link-local/CGNAT, IPv6 ULA/link-local/
     * loopback (inclusi gli IPv4-mapped), `*.local`, `localhost` e nomi a singola
     * etichetta. IP pubblici e hostname DNS generici sono considerati remoti.
     */
    fun isLocalNetworkHost(host: String): Boolean {
        val normalized = host.trim()
            .removeSurrounding("[", "]")
            .removeSuffix(".")
            .lowercase()
        if (normalized.isEmpty()) return false
        if (normalized.contains(':')) return isLocalIpv6(normalized)
        val octets = parseIpv4(normalized)
        return if (octets != null) isLocalIpv4(octets) else isLocalHostname(normalized)
    }

    // ─────────────────────────── IPv4 ───────────────────────────

    private fun parseIpv4(host: String): IntArray? {
        val parts = host.split('.')
        if (parts.size != 4) return null
        val octets = IntArray(4)
        for ((index, part) in parts.withIndex()) {
            if (part.isEmpty() || part.length > 3 || part.any { it !in '0'..'9' }) return null
            val value = part.toInt()
            if (value > 255) return null
            octets[index] = value
        }
        return octets
    }

    private fun isLocalIpv4(octets: IntArray): Boolean {
        val (a, b) = octets[0] to octets[1]
        return when {
            a == 10 -> true                                   // 10.0.0.0/8
            a == 127 -> true                                  // 127.0.0.0/8 (loopback)
            a == 172 && b in 16..31 -> true                   // 172.16.0.0/12
            a == 192 && b == 168 -> true                      // 192.168.0.0/16
            a == 169 && b == 254 -> true                      // 169.254.0.0/16 (link-local)
            a == 100 && b in 64..127 -> true                  // 100.64.0.0/10 (CGNAT, es. Tailscale)
            else -> false
        }
    }

    // ─────────────────────────── IPv6 ───────────────────────────

    private fun isLocalIpv6(host: String): Boolean {
        if (host == "::1") return true
        // IPv4-mapped/embedded (es. ::ffff:192.168.1.5): vale la parte IPv4 finale
        if (host.contains('.')) {
            val octets = parseIpv4(host.substringAfterLast(':')) ?: return false
            return isLocalIpv4(octets)
        }
        val firstHextet = host.substringBefore(':').ifEmpty { "0" }
        val value = firstHextet.toIntOrNull(16) ?: return false
        return (value and 0xfe00) == 0xfc00 ||               // fc00::/7 (ULA)
            (value and 0xffc0) == 0xfe80                      // fe80::/10 (link-local)
    }

    // ─────────────────────────── Hostname ───────────────────────────

    private fun isLocalHostname(host: String): Boolean =
        host == "localhost" || host.endsWith(".local") || !host.contains('.')
}
