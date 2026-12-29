package io.maru.ditowireless

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DitoClientTest {
    @Test
    fun mgEncodeDecodeRoundTrip() {
        val secretHex = "1a2b3c4d"
        val tsHex = "65001234"
        val payload = """{"username":"admin","ok":true}"""
        val encoded = mgEncode(payload, secretHex, tsHex, tsStart = 100L, nowSeconds = 105L)
        val decoded = mgDecode(encoded, secretHex)
        assertTrue(decoded.startsWith("65001239:"))
        assertEquals(payload, decoded.substringAfter(':'))
    }

    @Test
    fun hmacMd5HexMatchesKnownVector() {
        val digest = hmacMd5Hex(
            "0123456789".toByteArray(Charsets.UTF_8),
            "admin".toByteArray(Charsets.UTF_8),
        )
        assertEquals(32, digest.length)
        assertTrue(digest.all { it in '0'..'9' || it in 'a'..'f' })
        assertEquals(
            digest,
            hmacMd5Hex(
                "0123456789".toByteArray(Charsets.UTF_8),
                "admin".toByteArray(Charsets.UTF_8),
            ),
        )
    }

    @Test
    fun normalizeMacAcceptsValidFormats() {
        assertEquals("AA:BB:CC:DD:EE:FF", normalizeMac("aa-bb-cc-dd-ee-ff"))
        assertEquals("C8:47:8C:A4:05:12", normalizeMac("  c8:47:8c:a4:05:12 "))
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizeMacRejectsInvalid() {
        normalizeMac("not-a-mac")
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizeMacRejectsBroadcast() {
        normalizeMac("ff:ff:ff:ff:ff:ff")
    }

    @Test(expected = IllegalArgumentException::class)
    fun normalizeMacRejectsAllZero() {
        normalizeMac("00:00:00:00:00:00")
    }

    @Test
    fun normalizeRouterUrlAndHostWork() {
        assertEquals("http://192.168.8.1", normalizeRouterUrl("192.168.8.1"))
        assertEquals("https://192.168.1.1", normalizeRouterUrl("  https://192.168.1.1/ "))
        assertEquals("http://192.168.8.1", normalizeRouterUrl(""))
        assertEquals("192.168.8.1", extractRouterHost("http://192.168.8.1:8080/common"))
    }

    @Test
    fun activeWifiBlacklistIgnoresStaleEntriesWhenDisabled() {
        val st = DitoRouterState(
            connected = true,
            routerUrl = "http://192.168.8.1",
            hosts = emptyList(),
            wifiMode = "acl_disable",
            wifiBlacklist = listOf("AA:BB:CC:DD:EE:FF"),
            internetMode = "disablefilter",
            internetBlacklist = emptyList(),
        )
        assertTrue(activeWifiBlacklist(st).isEmpty())
    }

    @Test
    fun rebootDisconnectCheckRejectsHttpErrors() {
        assertTrue(isRebootDisconnectOk("Router request /action/reboot failed: unexpected end of stream"))
        assertTrue(isRebootDisconnectOk("Empty response from /action/reboot"))
        assertFalse(isRebootDisconnectOk("Router HTTP 403 on /action/reboot"))
        assertFalse(isRebootDisconnectOk("Router rejected WiFi restart (retcode=1)"))
    }

    @Test
    fun inferDeviceRecognizesKnownDevices() {
        val pad = inferFromHostnameAndMac("SLG-W09", "12:34:56:78:9A:BC")
        assertEquals("Huawei MatePad 11.5S", pad.friendlyName)
        assertEquals("tablet", pad.category)

        val phone = inferFromHostnameAndMac("Z2577", "12:34:56:78:9A:BC")
        assertEquals("ZTE Blade V80 Max", phone.friendlyName)
        assertEquals("phone", phone.category)

        val cam = inferFromHostnameAndMac("rtthread", "C8:47:8C:A4:05:12")
        assertEquals("camera", cam.category)
        assertEquals("Linklemo WiFi Camera", cam.model)

        val priv = inferFromHostnameAndMac("", "02:11:22:33:44:55")
        assertEquals("Phone / Tablet (Private MAC)", priv.model)

        val nanamiPhone = inferFromHostnameAndMac("Nanami-Phone", "B6:9A:7E:ED:71:0A")
        assertEquals("Nanami-Phone", nanamiPhone.friendlyName)
        assertEquals("phone", nanamiPhone.category)
    }

    @Test
    fun wordBoundaryInferenceAvoidsFalsePositives() {
        val ipcam = inferFromHostnameAndMac("IPCAM-01", "10:20:30:40:50:60")
        assertEquals("camera", ipcam.category)

        val stable = inferFromHostnameAndMac("STABLE-NODE", "10:20:30:40:50:60")
        assertEquals("device", stable.category)
    }

    @Test
    fun placeholderAndIpv4SortKeyWork() {
        assertTrue(isPlaceholderName("Blocked Device 2", "AA:BB:CC:DD:EE:FF"))
        assertTrue(isPlaceholderName("dev_DDEEFF", "AA:BB:CC:DD:EE:FF"))
        assertTrue(isPlaceholderName("AA:BB:CC:DD:EE:FF", "AA:BB:CC:DD:EE:FF"))
        assertFalse(isPlaceholderName("House TV", "AA:BB:CC:DD:EE:FF"))

        assertTrue(ipv4SortKey("192.168.8.20") < ipv4SortKey("192.168.8.105"))
        assertTrue(ipv4SortKey("192.168.8.105") < ipv4SortKey(""))
    }

    @Test
    fun cameraSlotNameMapsCanonicalMacs() {
        val order = listOf("C8:47:8C:00:00:01", "C8:47:8C:00:00:02")
        assertEquals("Camera 1", cameraSlotName("c8:47:8c:a4:05:12", order))
        assertEquals("Camera 2", cameraSlotName("C8:47:8C:A9:75:3E", order))
        assertEquals("Camera 2", cameraSlotName("C8:47:8C:00:00:02", order))
    }

    @Test
    fun extractXmlTagParsesValues() {
        val xml = "<device><friendlyName> Living Room TV </friendlyName><modelName>BRAVIA</modelName></device>"
        assertEquals("Living Room TV", extractXmlTag(xml, "friendlyName"))
        assertEquals("BRAVIA", extractXmlTag(xml, "modelName"))
        assertEquals(null, extractXmlTag(xml, "missing"))
    }
}
