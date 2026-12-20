package io.maru.ditowireless

import com.google.gson.Gson
import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.Cookie
import okhttp3.CookieJar
import okhttp3.HttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.util.Base64
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit
import javax.crypto.Mac
import javax.crypto.spec.SecretKeySpec

private const val CHARSET = "ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789"
private val LOGIN_HMAC_KEY = "0123456789".toByteArray(Charsets.UTF_8)
private val MG_MEDIA_TYPE = "application/x-mgdata".toMediaType()
const val MAX_WIFI_BLACKLIST = 8
const val MAX_INTERNET_BLACKLIST = 64

data class DitoHost(
    val hostname: String,
    val mac: String,
    val ip: String,
    val connType: String,
    val ssid: String,
    val uptime: Long,
    val onlineTime: String,
)

data class InternetBlockEntry(
    val id: Int,
    val hostname: String,
    val mac: String,
    val enabled: Boolean,
)

data class DitoRouterState(
    val connected: Boolean,
    val routerUrl: String,
    val hosts: List<DitoHost>,
    val wifiMode: String,
    val wifiBlacklist: List<String>,
    val wifiMaxSlots: Int = MAX_WIFI_BLACKLIST,
    val internetMode: String,
    val internetBlacklist: List<InternetBlockEntry>,
    val internetMaxSlots: Int = MAX_INTERNET_BLACKLIST,
)

private class InMemoryCookieJar : CookieJar {
    private val store = ConcurrentHashMap<String, MutableList<Cookie>>()

    override fun saveFromResponse(url: HttpUrl, cookies: List<Cookie>) {
        if (cookies.isEmpty()) return
        val host = url.host
        val list = store.getOrPut(host) { mutableListOf() }
        synchronized(list) {
            for (cookie in cookies) {
                list.removeAll { it.name == cookie.name && it.path == cookie.path }
                if (cookie.expiresAt > System.currentTimeMillis()) {
                    list.add(cookie)
                }
            }
        }
    }

    override fun loadForRequest(url: HttpUrl): List<Cookie> {
        val list = store[url.host] ?: return emptyList()
        val now = System.currentTimeMillis()
        synchronized(list) {
            list.removeAll { it.expiresAt <= now }
            return list.filter { it.matches(url) }
        }
    }

    fun clear() {
        store.clear()
    }
}

class DitoClient(initialUrl: String = "http://192.168.8.1") {
    private val gson = Gson()
    private val cookieJar = InMemoryCookieJar()
    private val mutex = Mutex()

    private var http: OkHttpClient = buildClient()
    @Volatile
    var baseUrl: String = initialUrl.trim().trimEnd('/')
        private set

    private var username: String = ""
    private var password: String = ""
    private var prikeyHex: String = ""
    private var tsHex: String = ""
    private var tsStart: Long = 0L
    private var loggedIn: Boolean = false

    private fun buildClient(): OkHttpClient = OkHttpClient.Builder()
        .cookieJar(cookieJar)
        .connectTimeout(8, TimeUnit.SECONDS)
        .readTimeout(8, TimeUnit.SECONDS)
        .writeTimeout(8, TimeUnit.SECONDS)
        .build()

    private fun nowSecs(): Long = System.currentTimeMillis() / 1000L

    private fun updatePrikey(header: String) {
        val parts = header.split('x')
        val key = parts.getOrNull(0)?.trim().orEmpty()
        val ts = parts.getOrNull(1)?.trim().orEmpty()
        if (key.isEmpty() || ts.isEmpty()) {
            throw IllegalStateException("Malformed X-MG-Private header: $header")
        }
        prikeyHex = key
        tsHex = ts
        tsStart = nowSecs()
    }

    private fun syncPrikey() {
        val req = Request.Builder()
            .url("$baseUrl/goform/sync")
            .post(ByteArray(0).toRequestBody(MG_MEDIA_TYPE))
            .build()
        val resp = try {
            http.newCall(req).execute()
        } catch (e: Exception) {
            throw IllegalStateException("Cannot reach DITO router at $baseUrl: ${e.message ?: e.javaClass.simpleName}")
        }
        resp.use {
            val hdr = it.header("X-MG-Private")
                ?: throw IllegalStateException("Router did not return X-MG-Private header")
            updatePrikey(hdr)
        }
    }

    private fun performLogin() {
        if (username.isEmpty() || password.isEmpty()) {
            throw IllegalStateException("Enter your DITO router username and password first")
        }
        syncPrikey()
        val payload = JsonObject().apply {
            addProperty("username", hmacMd5Hex(LOGIN_HMAC_KEY, username.toByteArray(Charsets.UTF_8)))
            addProperty("password", hmacMd5Hex(LOGIN_HMAC_KEY, password.toByteArray(Charsets.UTF_8)))
        }
        val resp = callRaw("/goform/login", payload)
        val ret = resp.intOrDefault("retcode", -1)
        if (ret == 0) {
            loggedIn = true
        } else {
            loggedIn = false
            val rem = resp.get("remain_times")?.takeIf { it.isJsonPrimitive }?.asInt
            if (rem != null) {
                throw IllegalStateException("Invalid DITO router login ($rem attempts remaining)")
            } else {
                throw IllegalStateException("DITO router login failed (retcode=$ret)")
            }
        }
    }

    private fun callRaw(path: String, payload: JsonObject): JsonObject {
        val encoded = mgEncode(gson.toJson(payload), prikeyHex, tsHex, tsStart, nowSecs())
        val req = Request.Builder()
            .url("$baseUrl$path")
            .post(encoded.toRequestBody(MG_MEDIA_TYPE))
            .build()
        val resp = try {
            http.newCall(req).execute()
        } catch (e: Exception) {
            throw IllegalStateException("Router request $path failed: ${e.message ?: e.javaClass.simpleName}")
        }
        resp.use {
            val status = it.code
            val nextHdr = it.header("X-MG-Private")
            val body = it.body?.string().orEmpty()
            if (nextHdr != null) {
                runCatching { updatePrikey(nextHdr) }
            }
            if (!it.isSuccessful) {
                throw IllegalStateException("Router HTTP $status on $path")
            }
            val trimmed = body.trim()
            if (trimmed.isEmpty()) {
                throw IllegalStateException("Empty response from $path")
            }
            if (trimmed.startsWith("{")) {
                return JsonParser.parseString(trimmed).asJsonObject
            }
            val decoded = mgDecode(trimmed, prikeyHex)
            val start = decoded.indexOf('{')
            if (start < 0) {
                throw IllegalStateException("Router session expired or returned non-JSON payload")
            }
            return try {
                JsonParser.parseString(decoded.substring(start)).asJsonObject
            } catch (e: Exception) {
                throw IllegalStateException("JSON parse error: ${e.message}")
            }
        }
    }

    private fun callAuthed(path: String, payload: JsonObject): JsonObject {
        if (!loggedIn) {
            performLogin()
        }
        val first = runCatching { callRaw(path, payload) }.getOrNull()
        if (first != null && first.intOrDefault("retcode", -1) == 0) {
            return first
        }
        performLogin()
        return callRaw(path, payload)
    }

    suspend fun login(url: String, user: String, pass: String): DitoRouterState =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val cleanUrl = url.trim().trimEnd('/')
                if (cleanUrl != baseUrl) {
                    cookieJar.clear()
                    http = buildClient()
                    baseUrl = cleanUrl
                }
                username = user.trim()
                password = pass.trim()
                performLogin()
                getStateUnlocked()
            }
        }

    suspend fun getState(): DitoRouterState = withContext(Dispatchers.IO) {
        mutex.withLock { getStateUnlocked() }
    }

    private fun getStateUnlocked(): DitoRouterState {
        val hostsResp = callAuthed("/action/router_get_hosts_info", JsonObject())
        val hosts = mutableListOf<DitoHost>()
        val hostsArr = hostsResp
            .getAsJsonObject("data")
            ?.getAsJsonArray("rt_hosts_list")

        if (hostsArr != null) {
            for (el in hostsArr) {
                if (!el.isJsonObject) continue
                val item = el.asJsonObject
                val mac = item.strOrEmpty("rt_hosts_mac").trim().uppercase()
                if (mac.isEmpty()) continue
                hosts.add(
                    DitoHost(
                        hostname = item.strOrEmpty("rt_hosts_hostname").trim(),
                        mac = mac,
                        ip = item.strOrEmpty("rt_hosts_ip").trim(),
                        connType = item.strOrEmpty("rt_hosts_type").ifBlank { "wifi" },
                        ssid = item.strOrEmpty("rt_hosts_ssid"),
                        uptime = item.longOrDefault("rt_hosts_uptime", 0L),
                        onlineTime = item.strOrEmpty("rt_hosts_online_time").trim(),
                    )
                )
            }
        }
        hosts.sortBy { it.ip }

        val keys = JsonArray().apply {
            add("wifi_macfilter_mode")
            add("wifi_macfilter_deny_list")
            add("rt_macfilter_type")
            for (i in 0 until MAX_INTERNET_BLACKLIST) {
                add("rt_macfilter_black_$i")
            }
        }
        val mgdb = callAuthed("/action/get_mgdb_params", JsonObject().apply { add("keys", keys) })
        val data = mgdb.getAsJsonObject("data") ?: JsonObject()

        val wifiMode = data.strOrEmpty("wifi_macfilter_mode").ifBlank { "acl_disable" }
        val wifiBlacklist = data.strOrEmpty("wifi_macfilter_deny_list")
            .split(';')
            .map { it.trim().uppercase() }
            .filter { it.isNotEmpty() }

        val internetMode = data.strOrEmpty("rt_macfilter_type").ifBlank { "disablefilter" }
        val internetBlacklist = mutableListOf<InternetBlockEntry>()
        for (i in 0 until MAX_INTERNET_BLACKLIST) {
            val raw = data.strOrEmpty("rt_macfilter_black_$i").trim()
            if (raw.isEmpty()) continue
            val parts = raw.split(',')
            if (parts.size >= 4) {
                val id = parts[0].trim().toIntOrNull() ?: i
                val status = parts[parts.size - 1].trim()
                val mac = parts[parts.size - 2].trim().uppercase()
                val host = parts.subList(1, parts.size - 2)
                    .joinToString(",")
                    .replace("&#39;", ",")
                    .replace("&amp;", "&")
                internetBlacklist.add(
                    InternetBlockEntry(
                        id = id,
                        hostname = host,
                        mac = mac,
                        enabled = status.equals("enable", ignoreCase = true),
                    )
                )
            }
        }

        return DitoRouterState(
            connected = true,
            routerUrl = baseUrl,
            hosts = hosts,
            wifiMode = wifiMode,
            wifiBlacklist = wifiBlacklist,
            wifiMaxSlots = MAX_WIFI_BLACKLIST,
            internetMode = internetMode,
            internetBlacklist = internetBlacklist,
            internetMaxSlots = MAX_INTERNET_BLACKLIST,
        )
    }

    suspend fun setWifiBlocks(changes: List<Pair<String, Boolean>>): DitoRouterState =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                val state = getStateUnlocked()
                val deny = state.wifiBlacklist.toMutableList()

                for ((rawMac, block) in changes) {
                    val mac = normalizeMac(rawMac)
                    if (block) {
                        if (deny.none { it.equals(mac, ignoreCase = true) }) {
                            if (deny.size >= MAX_WIFI_BLACKLIST) {
                                throw IllegalStateException(
                                    "WiFi Access Blacklist is full ($MAX_WIFI_BLACKLIST/$MAX_WIFI_BLACKLIST slots). Remove a MAC or use Block from Internet Access (64 slots)."
                                )
                            }
                            deny.add(mac)
                        }
                    } else {
                        deny.removeAll { it.equals(mac, ignoreCase = true) }
                    }
                }

                val payload = if (deny.isEmpty()) {
                    JsonObject().apply {
                        addProperty("wifi_macfilter_mode", "acl_disable")
                    }
                } else {
                    JsonObject().apply {
                        addProperty("wifi_macfilter_mode", "deny")
                        addProperty("wifi_macfilter_deny_list", deny.joinToString(";"))
                    }
                }

                val resp = callAuthed("/action/wifi_set_macfilter_params", payload)
                val ret = resp.intOrDefault("retcode", -1)
                if (ret != 0) {
                    throw IllegalStateException("Router rejected WiFi blacklist update (retcode=$ret)")
                }
                getStateUnlocked()
            }
        }

    suspend fun setInternetBlocks(changes: List<Triple<String, String, Boolean>>): DitoRouterState =
        withContext(Dispatchers.IO) {
            mutex.withLock {
                var state = getStateUnlocked()
                val addingAny = changes.any { it.third }
                if (addingAny && state.internetMode != "blacklist") {
                    val sw = callAuthed(
                        "/action/router_set_macfilter_params",
                        JsonObject().apply {
                            addProperty("rt_obj_opt_type", "switch")
                            addProperty("rt_macfilter_type", "blacklist")
                        }
                    )
                    val ret = sw.intOrDefault("retcode", -1)
                    if (ret != 0) {
                        throw IllegalStateException("Could not enable Internet Blacklist mode (retcode=$ret)")
                    }
                    state = getStateUnlocked()
                }

                val usedIds = state.internetBlacklist.map { it.id }.toMutableList()
                val existing = state.internetBlacklist.toMutableList()

                for ((rawMac, rawHost, block) in changes) {
                    val mac = normalizeMac(rawMac)
                    val cleanHost = sanitizeHostname(rawHost, mac)
                    if (block) {
                        val found = existing.find { it.mac.equals(mac, ignoreCase = true) }
                        if (found != null) {
                            if (!found.enabled) {
                                val info = "${found.id},$cleanHost,$mac,enable"
                                callAuthed(
                                    "/action/router_set_macfilter_params",
                                    JsonObject().apply {
                                        addProperty("rt_obj_opt_type", "modify")
                                        addProperty("rt_obj_value_info", info)
                                    }
                                )
                            }
                        } else {
                            val slot = (0 until MAX_INTERNET_BLACKLIST).firstOrNull { it !in usedIds }
                                ?: throw IllegalStateException("Internet Access Blacklist is full (64/64 slots)")
                            usedIds.add(slot)
                            val info = "$slot,$cleanHost,$mac,enable"
                            val r = callAuthed(
                                "/action/router_set_macfilter_params",
                                JsonObject().apply {
                                    addProperty("rt_obj_opt_type", "add")
                                    addProperty("rt_obj_value_info", info)
                                }
                            )
                            val ret = r.intOrDefault("retcode", -1)
                            if (ret != 0) {
                                throw IllegalStateException("Failed to add $mac to Internet Blacklist (retcode=$ret)")
                            }
                            existing.add(InternetBlockEntry(slot, cleanHost, mac, true))
                        }
                    } else {
                        val idx = existing.indexOfFirst { it.mac.equals(mac, ignoreCase = true) }
                        if (idx >= 0) {
                            val entry = existing.removeAt(idx)
                            usedIds.remove(entry.id)
                            val r = callAuthed(
                                "/action/router_set_macfilter_params",
                                JsonObject().apply {
                                    addProperty("rt_obj_opt_type", "del")
                                    addProperty("rt_obj_value_info", entry.id.toString())
                                }
                            )
                            val ret = r.intOrDefault("retcode", -1)
                            if (ret != 0) {
                                throw IllegalStateException("Failed to remove $mac from Internet Blacklist (retcode=$ret)")
                            }
                        }
                    }
                }

                getStateUnlocked()
            }
        }

    suspend fun rebootRouter() = withContext(Dispatchers.IO) {
        mutex.withLock {
            performLogin()
            try {
                val resp = callRaw("/action/reboot", JsonObject())
                val ret = resp.intOrDefault("retcode", -1)
                if (ret == 0) {
                    loggedIn = false
                } else {
                    throw IllegalStateException("Router rejected WiFi restart (retcode=$ret)")
                }
            } catch (e: IllegalStateException) {
                val msg = e.message.orEmpty()
                if (isRebootDisconnectOk(msg)) {
                    loggedIn = false
                } else {
                    throw e
                }
            }
        }
    }
}

private fun JsonObject.strOrEmpty(key: String): String {
    val el = get(key) ?: return ""
    return if (el.isJsonPrimitive) el.asString else ""
}

private fun JsonObject.intOrDefault(key: String, default: Int): Int {
    val el = get(key) ?: return default
    return if (el.isJsonPrimitive) runCatching { el.asInt }.getOrDefault(default) else default
}

private fun JsonObject.longOrDefault(key: String, default: Long): Long {
    val el = get(key) ?: return default
    return if (el.isJsonPrimitive) runCatching { el.asLong }.getOrDefault(default) else default
}

fun isRebootDisconnectOk(errorMessage: String): Boolean {
    return !errorMessage.startsWith("Router HTTP ") &&
        !errorMessage.startsWith("Router rejected WiFi restart")
}

fun normalizeMac(raw: String): String {
    val cleaned = raw.trim().replace('-', ':').uppercase()
    val parts = cleaned.split(':')
    if (parts.size != 6 || parts.any { p -> p.length != 2 || p.any { !it.isHexDigit() } }) {
        throw IllegalArgumentException("Invalid MAC address: $raw")
    }
    if (cleaned == "00:00:00:00:00:00" || cleaned == "FF:FF:FF:FF:FF:FF") {
        throw IllegalArgumentException("Reserved MAC address not allowed: $cleaned")
    }
    return cleaned
}

private fun Char.isHexDigit(): Boolean = this in '0'..'9' || this in 'a'..'f' || this in 'A'..'F'

fun sanitizeHostname(raw: String, fallbackMac: String): String {
    val filtered = raw.trim()
        .filter { it.isLetterOrDigit() && it.code < 128 || it == '_' || it == '-' || it == ' ' }
        .take(28)
        .trim()
    return if (filtered.isEmpty()) {
        "dev_${fallbackMac.replace(":", "").drop(6)}"
    } else {
        filtered
    }
}

fun hmacMd5Hex(key: ByteArray, msg: ByteArray): String {
    val mac = Mac.getInstance("HmacMD5")
    mac.init(SecretKeySpec(key, "HmacMD5"))
    val digest = mac.doFinal(msg)
    return digest.joinToString("") { "%02x".format(it) }
}

fun mgEncode(
    text: String,
    secretHex: String,
    tsHex: String,
    tsStart: Long,
    nowSeconds: Long = System.currentTimeMillis() / 1000L,
): String {
    val tsBase = tsHex.toLong(16)
    val elapsed = (nowSeconds - tsStart).coerceAtLeast(0L)
    val tsNow = java.lang.Long.toHexString(tsBase + elapsed)
    val message = "$tsNow:$text".toByteArray(Charsets.UTF_8)
    val b64 = Base64.getEncoder().encodeToString(message)
    val p16 = secretHex.toLong(16)

    val first = CHARSET[b64.length % CHARSET.length]
    val buf = CharArray(4 + b64.length)
    for (i in 0 until 4) {
        val idx = ((p16 ushr (i * 8)) and 0xFFL).toInt() % CHARSET.length
        buf[i] = CHARSET[idx]
    }
    b64.toCharArray(buf, 4)
    val len = buf.size
    for (i in 0 until 4) {
        val num = ((p16 ushr (i * 8)) and 0xFFL).toInt() % len
        val j = i % len
        val tmp = buf[num]
        buf[num] = buf[j]
        buf[j] = tmp
    }
    return buildString(1 + len) {
        append(first)
        append(buf)
    }
}

fun mgDecode(encoded: String, secretHex: String): String {
    if (encoded.length < 6) {
        throw IllegalArgumentException("Encrypted payload too short")
    }
    val p16 = secretHex.toLong(16)
    val buf = encoded.substring(1).toCharArray()
    val len = buf.size
    for (i in 3 downTo 0) {
        val num = ((p16 ushr (i * 8)) and 0xFFL).toInt() % len
        val j = i % len
        val tmp = buf[num]
        buf[num] = buf[j]
        buf[j] = tmp
    }
    val b64 = String(buf, 4, len - 4)
    val raw = Base64.getDecoder().decode(b64)
    return String(raw, Charsets.UTF_8)
}
