package it.fast4x.riplay.cast.upnp

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Parser del device description UPnP: usiamo un XML con la stessa forma di
 * quello esposto da un Sonos (porta 1400, servizi AVTransport e
 * RenderingControl) per verificare nome, UDN e risoluzione delle controlURL.
 */
class UpnpDescriptionParserTest {

    private val sonosLocation = "http://192.168.0.5:1400/xml/device_description.xml"

    private val sonosDescription = """
        <?xml version="1.0" encoding="utf-8"?>
        <root xmlns="urn:schemas-upnp-org:device-1-0">
          <specVersion><major>1</major><minor>0</minor></specVersion>
          <device>
            <deviceType>urn:schemas-upnp-org:device:ZonePlayer:1</deviceType>
            <friendlyName>192.168.0.5 - Sonos Play:1</friendlyName>
            <manufacturer>Sonos, Inc.</manufacturer>
            <modelName>Sonos Play:1</modelName>
            <UDN>uuid:RINCON_000E58A1B2C301400</UDN>
            <serviceList>
              <service>
                <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                <serviceId>urn:upnp-org:serviceId:AVTransport</serviceId>
                <controlURL>/MediaRenderer/AVTransport/Control</controlURL>
                <eventSubURL>/MediaRenderer/AVTransport/Event</eventSubURL>
                <SCPDURL>/xml/AVTransport1.xml</SCPDURL>
              </service>
              <service>
                <serviceType>urn:schemas-upnp-org:service:RenderingControl:1</serviceType>
                <serviceId>urn:upnp-org:serviceId:RenderingControl</serviceId>
                <controlURL>/MediaRenderer/RenderingControl/Control</controlURL>
              </service>
            </serviceList>
          </device>
        </root>
    """.trimIndent()

    @Test
    fun sonosDescriptionIsParsed() {
        val device = UpnpDescriptionParser.parseDeviceDescription(sonosDescription, sonosLocation)

        assertTrue("la descrizione Sonos dovrebbe essere un renderer valido", device != null)
        device!!
        assertEquals("192.168.0.5 - Sonos Play:1", device.name)
        assertEquals("192.168.0.5", device.host)
        assertEquals(1400, device.port)
        assertEquals("uuid:RINCON_000E58A1B2C301400", device.udn)
        assertEquals(
            "http://192.168.0.5:1400/MediaRenderer/AVTransport/Control",
            device.avTransportControlUrl,
        )
        assertEquals(
            "http://192.168.0.5:1400/MediaRenderer/RenderingControl/Control",
            device.renderingControlControlUrl,
        )
    }

    @Test
    fun relativeControlUrlsAreResolvedAgainstTheLocation() {
        val xml = """
            <root>
              <device>
                <friendlyName>DLNA speaker</friendlyName>
                <service>
                  <serviceType>urn:schemas-upnp-org:service:AVTransport:2</serviceType>
                  <controlURL>MediaRenderer/AVTransport/Control</controlURL>
                </service>
              </device>
            </root>
        """.trimIndent()

        val device = UpnpDescriptionParser.parseDeviceDescription(
            xml,
            "http://192.168.1.20:8080/xml/device_description.xml",
        )

        device!!
        assertEquals("DLNA speaker", device.name)
        assertEquals(
            "http://192.168.1.20:8080/xml/MediaRenderer/AVTransport/Control",
            device.avTransportControlUrl,
        )
        assertNull("RenderingControl assente: il volume non e' supportato", device.renderingControlControlUrl)
    }

    @Test
    fun defaultPortIsHttpWhenLocationHasNone() {
        val xml = """
            <root>
              <device>
                <friendlyName>TV salotto</friendlyName>
                <service>
                  <serviceType>urn:schemas-upnp-org:service:AVTransport:1</serviceType>
                  <controlURL>/AVTransport/Control</controlURL>
                </service>
              </device>
            </root>
        """.trimIndent()

        val device = UpnpDescriptionParser.parseDeviceDescription(xml, "http://192.168.1.30/description.xml")

        assertEquals(80, device?.port)
        assertEquals("http://192.168.1.30/AVTransport/Control", device?.avTransportControlUrl)
    }

    @Test
    fun deviceWithoutAvTransportIsNotARenderer() {
        val xml = """
            <root>
              <device>
                <friendlyName>Router UPnP</friendlyName>
                <service>
                  <serviceType>urn:schemas-upnp-org:service:WANIPConnection:1</serviceType>
                  <controlURL>/ctl/IPConn</controlURL>
                </service>
              </device>
            </root>
        """.trimIndent()

        assertNull(UpnpDescriptionParser.parseDeviceDescription(xml, "http://192.168.1.1:5000/desc.xml"))
    }

    @Test
    fun serviceVersionIsIgnoredWhenMatchingTheServiceName() {
        val xml = """
            <service>
              <serviceType>urn:schemas-upnp-org:service:AVTransport:3</serviceType>
              <controlURL>/ctl/AVTransport</controlURL>
            </service>
        """.trimIndent()

        assertEquals("/ctl/AVTransport", UpnpDescriptionParser.findControlUrl(xml, "AVTransport"))
    }
}
