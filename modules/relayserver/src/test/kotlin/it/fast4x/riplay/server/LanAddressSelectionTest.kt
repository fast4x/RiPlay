package it.fast4x.riplay.server

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

/**
 * Selezione dell'indirizzo LAN quando la macchina ha più interfacce.
 * Caso reale (PC Windows con VirtualBox): Java enumera
 * - "ethernet_32776" / "VirtualBox Host-Only Ethernet Adapter" = 192.168.56.1
 * - "wireless_32768" / "Intel(R) Wi-Fi 7 BE211 320MHz"      = 192.168.68.121
 * La vecchia euristica "nome che inizia con eth" sceglieva VirtualBox.
 */
class LanAddressSelectionTest {

    private val virtualBox = LanCandidateInput(
        ip = "192.168.56.1",
        interfaceName = "ethernet_32776",
        displayName = "VirtualBox Host-Only Ethernet Adapter",
    )
    private val wifi = LanCandidateInput(
        ip = "192.168.68.121",
        interfaceName = "wireless_32768",
        displayName = "Intel(R) Wi-Fi 7 BE211 320MHz",
    )
    private val ethernet = LanCandidateInput(
        ip = "192.168.68.130",
        interfaceName = "ethernet_32768",
        displayName = "Realtek USB GbE Family Controller",
    )

    @Test
    fun virtualBoxAdapterIsExcludedAndWifiRecommended() {
        val result = RelayServer.orderLanCandidates(
            raw = listOf(virtualBox, wifi, ethernet),
            defaultRoute = "192.168.68.121",
        )
        assertEquals(listOf("192.168.68.121", "192.168.68.130"), result.map { it.ip })
        assertTrue(result.first().recommended)
        assertEquals("192.168.68.121", result.first().ip)
        assertEquals("wireless_32768", result.first().interfaceName)
    }

    @Test
    fun wifiBeatsEthernetWithoutDefaultRoute() {
        val result = RelayServer.orderLanCandidates(
            raw = listOf(ethernet, wifi),
            defaultRoute = null,
        )
        assertEquals("192.168.68.121", result.first().ip)
        assertTrue(result.first().recommended)
        assertTrue(result.drop(1).none { it.recommended })
    }

    @Test
    fun defaultRouteWinsEvenOnNonWirelessName() {
        val cgnat = LanCandidateInput(
            ip = "100.64.10.2",
            interfaceName = "usb_0",
            displayName = "Remote NDIS Compatible Device",
            isSiteLocal = false,
        )
        val result = RelayServer.orderLanCandidates(
            raw = listOf(wifi, cgnat),
            defaultRoute = "100.64.10.2",
        )
        assertEquals("100.64.10.2", result.first().ip)
        assertTrue(result.first().recommended)
    }

    @Test
    fun vpnTunnelTapAndLinkLocalAreExcluded() {
        val vpn = LanCandidateInput("10.8.0.2", "tun0", "OpenVPN Data Channel Offload", false)
        val tap = LanCandidateInput("192.168.99.5", "iftype53_32768", "TAP-Windows Adapter V9")
        val linkLocal = LanCandidateInput("169.254.10.20", "wireless_32769", "Intel(R) Wi-Fi")
        val result = RelayServer.orderLanCandidates(
            raw = listOf(vpn, tap, linkLocal, wifi),
            defaultRoute = "10.8.0.2",
        )
        assertEquals(listOf("192.168.68.121"), result.map { it.ip })
        assertTrue(result.first().recommended)
    }

    @Test
    fun emptyWhenOnlyVirtualInterfaces() {
        assertTrue(RelayServer.orderLanCandidates(listOf(virtualBox), null).isEmpty())
    }
}
