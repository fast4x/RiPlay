package it.fast4x.riplay.cast.upnp

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Verifica il vincolo "solo rete locale" applicato agli URL in chiaro della
 * discovery UPnP: con il cleartext abilitato nel network security config, gli
 * endpoint http devono restare confinati alla LAN.
 */
class LocalNetworkAddressPolicyTest {

    @Test
    fun privateIpv4AddressesAreLocal() {
        listOf(
            "192.168.0.5",      // /16 tipico delle reti domestiche (Sonos)
            "10.1.2.3",         // 10/8
            "172.16.0.1",       // 172.16/12 (estremo inferiore)
            "172.31.255.254",   // 172.16/12 (estremo superiore)
            "169.254.1.1",      // link-local
            "127.0.0.1",        // loopback
            "100.64.0.1",       // CGNAT (es. Tailscale)
            "100.127.255.254",  // CGNAT (estremo superiore)
        ).forEach { host ->
            assertTrue("$host dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
    }

    @Test
    fun publicIpv4AddressesAreNotLocal() {
        listOf(
            "8.8.8.8",
            "1.1.1.1",
            "172.15.0.1",       // appena fuori da 172.16/12
            "172.32.0.1",       // appena fuori da 172.16/12
            "100.128.0.1",      // appena fuori da 100.64/10
            "192.169.0.1",
            "0.0.0.0",
        ).forEach { host ->
            assertFalse("$host non dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
    }

    @Test
    fun malformedIpv4IsNotTreatedAsLocal() {
        listOf("192.168.0", "192.168.0.256", "192.168.0.1.2", "192.168..1").forEach { host ->
            assertFalse(
                "$host non e' un IPv4 valido ne' una LAN",
                LocalNetworkAddressPolicy.isLocalNetworkHost(host),
            )
        }
    }

    @Test
    fun ipv6LocalRangesAreRecognized() {
        listOf(
            "::1",                          // loopback
            "fe80::1",                      // link-local
            "fd00::1234",                   // ULA
            "fc00::1",                      // ULA
            "[fd00::1]",                    // stessa cosa, con parentesi (URL)
            "::ffff:192.168.1.5",           // IPv4-mapped privato
        ).forEach { host ->
            assertTrue("$host dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
        listOf("2001:4860:4860::8888", "::ffff:8.8.8.8").forEach { host ->
            assertFalse("$host non dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
    }

    @Test
    fun localHostnamesAreRecognized() {
        listOf("localhost", "sonos-abc.local", "SONOS.local", "speaker").forEach { host ->
            assertTrue("$host dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
        listOf("example.com", "sonos.example.com").forEach { host ->
            assertFalse("$host non dovrebbe essere locale", LocalNetworkAddressPolicy.isLocalNetworkHost(host))
        }
    }

    @Test
    fun cleartextIsAllowedOnlyForLocalHosts() {
        // LOCATION tipica di un Sonos scoperto via SSDP
        assertTrue(
            LocalNetworkAddressPolicy.isAllowedLocation(
                "http://192.168.0.5:1400/xml/device_description.xml"
            )
        )
        assertTrue(
            LocalNetworkAddressPolicy.isAllowedLocation("http://[fd00::1]:1400/description.xml")
        )
        // https sempre ammesso (TLS resta la garanzia)
        assertTrue(LocalNetworkAddressPolicy.isAllowedLocation("https://example.com/description.xml"))
        // http verso Internet e schemi diversi: rifiutati
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation("http://example.com/description.xml"))
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation("http://8.8.8.8/description.xml"))
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation("ftp://192.168.0.5/description.xml"))
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation("192.168.0.5:1400"))
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation("not a url"))
        assertFalse(LocalNetworkAddressPolicy.isAllowedLocation(""))
    }
}
