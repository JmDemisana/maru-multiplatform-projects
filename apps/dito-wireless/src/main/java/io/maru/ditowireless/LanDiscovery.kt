package io.maru.ditowireless

import android.content.Context
import android.net.wifi.WifiManager
import android.os.Build
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.DatagramPacket
import java.net.DatagramSocket
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.NetworkInterface
import java.util.concurrent.TimeUnit

data class DiscoveredDeviceInfo(
    val ip: String,
    val friendlyName: String,
    val model: String,
    val category: String,
)

data class InferredDevice(
    val friendlyName: String?,
    val model: String?,
    val category: String,
)

fun cameraSlotName(mac: String, cameraOrder: List<String>): String = when (mac.uppercase()) {
    "C8:47:8C:A4:05:12" -> "Camera 1"
    "C8:47:8C:A9:75:3E" -> "Camera 2"
    else -> {
        val idx = cameraOrder.indexOfFirst { it.equals(mac, ignoreCase = true) }
        "Camera ${if (idx >= 0) idx + 1 else 1}"
    }
}

fun isPlaceholderName(name: String, mac: String): Boolean {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return true
    val upper = trimmed.uppercase()
    val macUpper = mac.trim().uppercase()
    val macCompact = macUpper.replace(":", "")
    if (upper == macUpper || upper.replace('-', ':') == macUpper || upper == macCompact) {
        return true
    }
    if (upper.length == 17 && (upper.count { it == ':' } == 5 || upper.count { it == '-' } == 5)) {
        return true
    }
    if (upper.startsWith("DEV_") && upper.length == 10 &&
        upper.substring(4).all { it in '0'..'9' || it in 'A'..'F' }
    ) {
        return true
    }
    if (upper.startsWith("UNKNOWN DEVICE ")) {
        val rest = upper.removePrefix("UNKNOWN DEVICE ")
        if (rest.isNotEmpty() && rest.all { it.isDigit() }) return true
    }
    if (upper.startsWith("BLOCKED DEVICE ")) {
        val rest = upper.removePrefix("BLOCKED DEVICE ")
        if (rest.isNotEmpty() && rest.all { it.isDigit() }) return true
    }
    return false
}

fun ipv4SortKey(ip: String): Long {
    val parts = ip.trim().split('.')
    if (parts.size == 4) {
        val octets = parts.map { it.toIntOrNull() }
        if (octets.all { it != null && it in 0..255 }) {
            return (octets[0]!!.toLong() shl 24) or
                (octets[1]!!.toLong() shl 16) or
                (octets[2]!!.toLong() shl 8) or
                octets[3]!!.toLong()
        }
    }
    return Long.MAX_VALUE
}

private fun hasWordToken(upper: String, token: String): Boolean =
    upper.split(Regex("[^A-Z0-9]+")).any { it == token }

fun inferFromHostnameAndMac(hostname: String, mac: String): InferredDevice {
    val h = hostname.trim()
    val hu = h.uppercase()
    val mu = mac.trim().uppercase()

    if (hu == "RTTHREAD" || mu.startsWith("C8:47:8C:")) {
        return InferredDevice(null, "Linklemo WiFi Camera", "camera")
    }
    if (hu == "SLG-W09" || hu.startsWith("SLG-W")) {
        return InferredDevice("Huawei MatePad 11.5S", h, "tablet")
    }
    if (hu == "Z2577") {
        return InferredDevice("ZTE Blade V80 Max", h, "phone")
    }
    if (hu.startsWith("BRW") && hu.length >= 12) {
        return InferredDevice("Brother Printer", h, "printer")
    }
    if (hu.contains("IPCAM") || hu.contains("CCTV") || hasWordToken(hu, "CAM") || hasWordToken(hu, "CAMERA")) {
        return InferredDevice(humanizeHostname(h), "IP Camera", "camera")
    }
    if (hu.contains("MATEPAD") || hu.startsWith("BAH") || hu.startsWith("DBY") || hu.startsWith("BTK")) {
        return InferredDevice(humanizeHostname(h), "Huawei Tablet", "tablet")
    }
    if (hasWordToken(hu, "TAB") || hu.contains("IPAD") || hu.contains("TABLET")) {
        return InferredDevice(humanizeHostname(h), "Tablet", "tablet")
    }
    if (hu.contains("BRAVIA") || hu.contains("CHROMECAST") || hu.contains("ANDROIDTV") || hasWordToken(hu, "TV")) {
        return InferredDevice(humanizeHostname(h), "Smart TV", "tv")
    }
    if (hu.contains("REDMI") || hu.contains("POCO") || hu.contains("XIAOMI")) {
        return InferredDevice(humanizeHostname(h), "Xiaomi / Redmi", "phone")
    }
    if (hu.contains("IPHONE") ||
        hasWordToken(hu, "PHONE") ||
        hu.startsWith("SM-") ||
        hu.contains("GALAXY") ||
        hu.contains("OPPO") ||
        hu.contains("VIVO") ||
        hu.contains("REALME") ||
        hu.contains("PIXEL") ||
        hu.contains("ONEPLUS") ||
        hu.contains("TECNO") ||
        hu.contains("INFINIX")
    ) {
        return InferredDevice(humanizeHostname(h), "Smartphone", "phone")
    }
    if (hu.contains("DESKTOP") ||
        hu.contains("LAPTOP") ||
        hu.contains("MACBOOK") ||
        hu.startsWith("WIN-") ||
        hasWordToken(hu, "PC")
    ) {
        return InferredDevice(humanizeHostname(h), "Computer", "pc")
    }

    if (!isPlaceholderName(h, mu)) {
        return InferredDevice(humanizeHostname(h), null, "device")
    }

    return InferredDevice(null, lookupOuiVendor(mu), "device")
}

fun humanizeHostname(raw: String): String {
    var s = raw.trim().replace("-s-", "'s ")
    if (!s.contains(' ') && s.count { it == '-' } >= 2) {
        s = s.replace('-', ' ')
    }
    return s.replace('_', ' ')
}

fun lookupOuiVendor(macUpper: String): String? {
    if (macUpper.length < 8) return null
    return when (macUpper.substring(0, 8)) {
        "C8:47:8C" -> "Linklemo Camera"
        "30:03:C8", "20:2B:20" -> "Cloud Network / Smart Device"
        "00:1B:A9", "B4:22:00", "3C:2A:F4" -> "Brother Printer"
        "B4:62:2E" -> "DITO Router"
        "DC:A6:32", "E4:5F:01", "B8:27:EB" -> "Raspberry Pi"
        "FC:F5:C4", "24:6F:28", "30:AE:A4" -> "Espressif IoT"
        else -> {
            val firstByte = macUpper.substring(0, 2).toIntOrNull(16)
            if (firstByte != null && (firstByte and 0x02) != 0) {
                "Phone / Tablet (Private MAC)"
            } else {
                null
            }
        }
    }
}

fun extractXmlTag(xml: String, tag: String): String? {
    val lower = xml.lowercase()
    val open = "<${tag.lowercase()}>"
    val close = "</${tag.lowercase()}>"
    val startIdx = lower.indexOf(open)
    if (startIdx < 0) return null
    val contentStart = startIdx + open.length
    val endIdx = lower.indexOf(close, contentStart)
    if (endIdx < 0) return null
    return xml.substring(contentStart, endIdx).trim().ifEmpty { null }
}

fun detectLocalIp(routerUrl: String = "http://192.168.8.1"): String {
    val routerHost = extractRouterHost(routerUrl)
    for (target in listOf(routerHost, "192.168.8.1", "8.8.8.8").distinct()) {
        try {
            DatagramSocket().use { sock ->
                sock.connect(InetSocketAddress(target, 80))
                val addr = sock.localAddress
                if (addr is Inet4Address && !addr.isLoopbackAddress && !addr.isAnyLocalAddress) {
                    return addr.hostAddress.orEmpty()
                }
            }
        } catch (_: Exception) {
        }
    }
    return try {
        val interfaces = NetworkInterface.getNetworkInterfaces() ?: return ""
        for (ni in interfaces) {
            if (!ni.isUp || ni.isLoopback) continue
            for (addr in ni.inetAddresses) {
                if (addr is Inet4Address && !addr.isLoopbackAddress && addr.isSiteLocalAddress) {
                    return addr.hostAddress.orEmpty()
                }
            }
        }
        ""
    } catch (_: Exception) {
        ""
    }
}

suspend fun discoverLanNames(
    context: Context,
    ips: List<String>,
    localIp: String,
): Map<String, DiscoveredDeviceInfo> = withContext(Dispatchers.IO) {
    val results = mutableMapOf<String, DiscoveredDeviceInfo>()

    if (localIp.isNotEmpty()) {
        val mfg = Build.MANUFACTURER?.trim()?.takeIf { it.isNotBlank() }
            ?.replaceFirstChar { it.uppercaseChar() }
        val mdl = Build.MODEL?.trim()?.takeIf { it.isNotBlank() }
        val phoneModel = when {
            mfg != null && mdl != null && !mdl.startsWith(mfg, ignoreCase = true) -> "$mfg $mdl"
            mdl != null -> mdl
            mfg != null -> mfg
            else -> "This Phone"
        }
        results[localIp] = DiscoveredDeviceInfo(
            ip = localIp,
            friendlyName = phoneModel,
            model = phoneModel,
            category = "phone",
        )
    }

    val wifiManager = context.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    val multicastLock = runCatching {
        wifiManager?.createMulticastLock("DitoWirelessDiscovery")?.apply {
            setReferenceCounted(false)
            acquire()
        }
    }.getOrNull()

    try {
        val ssdpLocs = probeSsdpLocations().filter { (ip, _) -> ip != localIp }
        val nbNames = probeNetbios(ips, localIp)
        val linklemoIps = probeLinklemoIps(ips)

        val http = OkHttpClient.Builder()
            .connectTimeout(1200, TimeUnit.MILLISECONDS)
            .readTimeout(1200, TimeUnit.MILLISECONDS)
            .build()

        val httpInfos = coroutineScope {
            val ssdpTasks = ssdpLocs.map { (ip, loc) ->
                async { fetchSsdpXml(http, ip, loc) }
            }
            val directTasks = ips.filter { it.isNotEmpty() && it != localIp }.map { ip ->
                async { probeHttpIdentity(http, ip) }
            }
            (ssdpTasks + directTasks).awaitAll().filterNotNull()
        }

        for (info in httpInfos) {
            if (info.ip == localIp) continue
            val prev = results[info.ip]
            if (prev == null || prev.friendlyName.isEmpty() || info.model.length > prev.model.length) {
                results[info.ip] = info
            }
        }

        for ((ip, name) in nbNames) {
            if (ip == localIp) continue
            results.putIfAbsent(
                ip,
                DiscoveredDeviceInfo(ip, name, "Windows / SMB", "pc")
            )
        }

        for (ip in linklemoIps) {
            results[ip] = DiscoveredDeviceInfo(
                ip = ip,
                friendlyName = "",
                model = "Linklemo WiFi Camera",
                category = "camera",
            )
        }
    } finally {
        runCatching {
            if (multicastLock?.isHeld == true) multicastLock.release()
        }
    }

    results
}

private fun probeSsdpLocations(): List<Pair<String, String>> {
    val found = mutableMapOf<String, String>()
    try {
        DatagramSocket().use { sock ->
            sock.soTimeout = 260
            val req = (
                "M-SEARCH * HTTP/1.1\r\n" +
                    "HOST: 239.255.255.250:1900\r\n" +
                    "MAN: \"ssdp:discover\"\r\n" +
                    "MX: 1\r\n" +
                    "ST: ssdp:all\r\n\r\n"
                ).toByteArray(Charsets.UTF_8)
            val mcast = InetAddress.getByName("239.255.255.250")
            sock.send(DatagramPacket(req, req.size, mcast, 1900))

            val buf = ByteArray(4096)
            val deadline = System.currentTimeMillis() + 900L
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    sock.receive(pkt)
                    val text = String(pkt.data, 0, pkt.length, Charsets.UTF_8)
                    val ip = pkt.address?.hostAddress ?: continue
                    for (line in text.lineSequence()) {
                        if (line.lowercase().startsWith("location:")) {
                            val url = line.substring(9).trim()
                            if (url.startsWith("http://")) {
                                found[ip] = url
                            }
                        }
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
    } catch (_: Exception) {
    }
    return found.entries.map { it.key to it.value }
}

private fun probeNetbios(ips: List<String>, localIp: String): Map<String, String> {
    val out = mutableMapOf<String, String>()
    val query = byteArrayOf(
        0xAB.toByte(), 0xCD.toByte(), 0x00, 0x00, 0x00, 0x01, 0x00, 0x00,
        0x00, 0x00, 0x00, 0x00, 0x20,
        0x43, 0x4B,
        *ByteArray(30) { 0x41 },
        0x00, 0x00, 0x21, 0x00, 0x01,
    )
    try {
        DatagramSocket().use { sock ->
            sock.soTimeout = 160
            for (ip in ips) {
                if (ip.isEmpty() || ip == localIp) continue
                runCatching {
                    sock.send(DatagramPacket(query, query.size, InetAddress.getByName(ip), 137))
                }
            }
            val buf = ByteArray(1024)
            val deadline = System.currentTimeMillis() + 550L
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    sock.receive(pkt)
                    if (pkt.length > 57) {
                        val count = pkt.data[56].toInt() and 0xFF
                        if (count > 0 && 57 + 15 <= pkt.length) {
                            val raw = String(pkt.data, 57, 15, Charsets.US_ASCII).trim()
                            val ip = pkt.address?.hostAddress
                            if (ip != null && raw.isNotEmpty() && raw.all { it.code in 32..126 }) {
                                out[ip] = raw
                            }
                        }
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
    } catch (_: Exception) {
    }
    return out
}

private fun probeLinklemoIps(ips: List<String>): List<String> {
    val out = mutableListOf<String>()
    val ping = byteArrayOf(0x51, 0x70, 0x48, 0x04, 0x01, 0xA8.toByte(), 0x14, 0x0C)
    try {
        DatagramSocket().use { sock ->
            sock.broadcast = true
            sock.soTimeout = 180
            runCatching {
                sock.send(DatagramPacket(ping, ping.size, InetAddress.getByName("255.255.255.255"), 20190))
            }
            for (ip in ips) {
                if (ip.isEmpty()) continue
                runCatching {
                    sock.send(DatagramPacket(ping, ping.size, InetAddress.getByName(ip), 20190))
                }
            }
            val buf = ByteArray(2048)
            val deadline = System.currentTimeMillis() + 650L
            while (System.currentTimeMillis() < deadline) {
                val pkt = DatagramPacket(buf, buf.size)
                try {
                    sock.receive(pkt)
                    if (pkt.length >= 6 && pkt.data[0] == 0x51.toByte() && pkt.data[1] == 0x70.toByte()) {
                        val ip = pkt.address?.hostAddress
                        if (ip != null && ip !in out) {
                            out.add(ip)
                        }
                    }
                } catch (_: Exception) {
                    break
                }
            }
        }
    } catch (_: Exception) {
    }
    return out
}

private fun fetchSsdpXml(http: OkHttpClient, ip: String, url: String): DiscoveredDeviceInfo? {
    val xml = try {
        http.newCall(Request.Builder().url(url).build()).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string() ?: return null
        }
    } catch (_: Exception) {
        return null
    }
    val friendly = extractXmlTag(xml, "friendlyName").orEmpty()
    val model = extractXmlTag(xml, "modelName").orEmpty()
    if (friendly.isEmpty() && model.isEmpty()) return null
    val combined = "$friendly $model".lowercase()
    val category = when {
        combined.contains("tv") || combined.contains("bravia") || combined.contains("chromecast") || combined.contains("cast") -> "tv"
        combined.contains("printer") || combined.contains("mfc") || combined.contains("brother") || combined.contains("epson") || combined.contains("canon") -> "printer"
        else -> "device"
    }
    return DiscoveredDeviceInfo(
        ip = ip,
        friendlyName = friendly.ifEmpty { model },
        model = model,
        category = category,
    )
}

private fun probeHttpIdentity(http: OkHttpClient, ip: String): DiscoveredDeviceInfo? {
    fetchSsdpXml(http, ip, "http://$ip:8008/ssdp/device-desc.xml")?.let { return it }
    val body = try {
        http.newCall(Request.Builder().url("http://$ip/").build()).execute().use { resp ->
            if (!resp.isSuccessful) return null
            resp.body?.string() ?: return null
        }
    } catch (_: Exception) {
        return null
    }
    val title = extractXmlTag(body, "title")?.trim().orEmpty()
    if (title.isEmpty() || title.length > 64) return null
    val lower = title.lowercase()
    val cat = if (lower.contains("brother") || lower.contains("mfc") || lower.contains("printer") ||
        lower.contains("epson") || lower.contains("hp ")
    ) {
        "printer"
    } else {
        "device"
    }
    return DiscoveredDeviceInfo(
        ip = ip,
        friendlyName = title,
        model = title,
        category = cat,
    )
}
