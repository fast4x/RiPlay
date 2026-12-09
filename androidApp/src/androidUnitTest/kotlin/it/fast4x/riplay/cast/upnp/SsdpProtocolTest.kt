package it.fast4x.riplay.cast.upnp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Protocollo SSDP: costruzione dell'M-SEARCH ed estrazione della LOCATION. */
class SsdpProtocolTest {

    @Test
    fun mSearchContainsMandatoryHeaders() {
        val request = SsdpProtocol.buildMSearch("urn:schemas-upnp-org:device:MediaRenderer:1", mx = 3)

        assertTrue(request.startsWith("M-SEARCH * HTTP/1.1\r\n"))
        assertTrue(request.contains("HOST: 239.255.255.250:1900\r\n"))
        assertTrue(request.contains("MAN: \"ssdp:discover\"\r\n"))
        assertTrue(request.contains("MX: 3\r\n"))
        assertTrue(request.contains("ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n"))
        assertTrue(request.endsWith("\r\n\r\n"))
    }

    @Test
    fun locationIsExtractedCaseInsensitively() {
        val response = "HTTP/1.1 200 OK\r\n" +
            "CACHE-CONTROL: max-age=1800\r\n" +
            "ST: urn:schemas-upnp-org:device:MediaRenderer:1\r\n" +
            "location: http://192.168.0.5:1400/xml/device_description.xml\r\n" +
            "\r\n"

        assertEquals(
            "http://192.168.0.5:1400/xml/device_description.xml",
            SsdpProtocol.extractLocation(response),
        )
    }

    @Test
    fun responseWithoutLocationIsIgnored() {
        assertNull(SsdpProtocol.extractLocation("HTTP/1.1 200 OK\r\nST: upnp:rootdevice\r\n\r\n"))
        assertNull(SsdpProtocol.extractLocation(""))
    }
}
