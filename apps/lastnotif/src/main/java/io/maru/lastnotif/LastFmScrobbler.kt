package io.maru.lastnotif

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import okhttp3.FormBody
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

object LastFmScrobbler {
    const val API_KEY = "5b573acce360566bf0ca66ab4a020e77"
    const val SECRET = "e4c8eca5ba52e4f1fa25c5a95d48b486"
    private const val BASE_URL = "https://ws.audioscrobbler.com/2.0/"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
    private val gson = Gson()
    private val queueLock = Any()

    @Volatile
    private var queueFile: File? = null

    data class SessionInfo(val key: String, val username: String)

    data class PendingScrobble(
        val artist: String,
        val track: String,
        val album: String?,
        val timestamp: Long
    )

    fun initQueueStorage(dir: File) {
        runCatching { dir.mkdirs() }
        queueFile = File(dir, "pending_scrobbles.json")
    }

    fun pendingCount(): Int = synchronized(queueLock) { readQueueLocked().size }

    fun getMobileSession(token: String): SessionInfo? {
        val cleanToken = token.trim()
        if (cleanToken.isEmpty()) return null
        val params = linkedMapOf(
            "api_key" to API_KEY,
            "method" to "auth.getSession",
            "token" to cleanToken
        )
        val sig = generateSignature(params)
        val url = BASE_URL.toHttpUrl().newBuilder().apply {
            params.forEach { (k, v) -> addQueryParameter(k, v) }
            addQueryParameter("api_sig", sig)
            addQueryParameter("format", "json")
        }.build()

        return try {
            val request = Request.Builder().url(url).build()
            client.newCall(request).execute().use { response ->
                val body = response.body?.string() ?: return null
                val root = gson.fromJson(body, Map::class.java)
                val session = root["session"] as? Map<*, *>
                val key = session?.get("key") as? String
                val name = session?.get("name") as? String
                if (!key.isNullOrBlank() && !name.isNullOrBlank()) {
                    SessionInfo(key.trim(), name.trim())
                } else {
                    null
                }
            }
        } catch (e: Exception) {
            System.err.println("[LastFmScrobbler] getMobileSession error: ${e.message}")
            null
        }
    }

    fun updateNowPlaying(artist: String, track: String, album: String?, sessionKey: String): Boolean {
        if (artist.isBlank() || track.isBlank() || sessionKey.isBlank()) return false
        val params = linkedMapOf(
            "api_key" to API_KEY,
            "method" to "track.updateNowPlaying",
            "artist" to artist.trim(),
            "track" to track.trim(),
            "sk" to sessionKey.trim()
        )
        if (!album.isNullOrBlank()) {
            params["album"] = album.trim()
        }
        val sig = generateSignature(params)
        val formBody = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, v) }
            add("api_sig", sig)
            add("format", "json")
        }.build()

        val request = Request.Builder().url(BASE_URL).post(formBody).build()
        return try {
            client.newCall(request).execute().use { response ->
                response.isSuccessful
            }
        } catch (e: Exception) {
            System.err.println("[LastFmScrobbler] updateNowPlaying error: ${e.message}")
            false
        }
    }

    fun scrobble(
        artist: String,
        track: String,
        album: String?,
        timestamp: Long,
        sessionKey: String,
        queueOnFailure: Boolean = true
    ): Boolean {
        if (artist.isBlank() || track.isBlank() || sessionKey.isBlank()) return false
        val sent = sendScrobbleDirect(artist, track, album, timestamp, sessionKey)
        if (sent) {
            flushPendingScrobbles(sessionKey)
            return true
        }
        if (queueOnFailure) {
            enqueuePending(PendingScrobble(artist.trim(), track.trim(), album?.trim()?.takeIf { it.isNotEmpty() }, timestamp))
        }
        return false
    }

    fun flushPendingScrobbles(sessionKey: String): Int {
        if (sessionKey.isBlank()) return 0
        val pending = synchronized(queueLock) { readQueueLocked() }
        if (pending.isEmpty()) return 0

        val remaining = mutableListOf<PendingScrobble>()
        var flushed = 0
        var stopped = false
        for (item in pending) {
            if (stopped) {
                remaining.add(item)
                continue
            }
            if (sendScrobbleDirect(item.artist, item.track, item.album, item.timestamp, sessionKey)) {
                flushed++
            } else {
                remaining.add(item)
                stopped = true
            }
        }
        synchronized(queueLock) {
            writeQueueLocked(remaining.takeLast(200))
        }
        return flushed
    }

    private fun sendScrobbleDirect(
        artist: String,
        track: String,
        album: String?,
        timestamp: Long,
        sessionKey: String
    ): Boolean {
        val params = linkedMapOf(
            "api_key" to API_KEY,
            "method" to "track.scrobble",
            "artist" to artist.trim(),
            "track" to track.trim(),
            "timestamp" to timestamp.toString(),
            "sk" to sessionKey.trim()
        )
        if (!album.isNullOrBlank()) {
            params["album"] = album.trim()
        }
        val sig = generateSignature(params)
        val formBody = FormBody.Builder().apply {
            params.forEach { (k, v) -> add(k, v) }
            add("api_sig", sig)
            add("format", "json")
        }.build()

        val request = Request.Builder().url(BASE_URL).post(formBody).build()
        return try {
            client.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return false
                val body = response.body?.string().orEmpty()
                !body.contains("\"error\"")
            }
        } catch (e: Exception) {
            System.err.println("[LastFmScrobbler] scrobble error: ${e.message}")
            false
        }
    }

    private fun enqueuePending(item: PendingScrobble) {
        synchronized(queueLock) {
            val current = readQueueLocked().toMutableList()
            val duplicate = current.any {
                it.artist.equals(item.artist, ignoreCase = true) &&
                    it.track.equals(item.track, ignoreCase = true) &&
                    kotlin.math.abs(it.timestamp - item.timestamp) < 15
            }
            if (!duplicate) {
                current.add(item)
                writeQueueLocked(current.takeLast(200))
            }
        }
    }

    private fun readQueueLocked(): List<PendingScrobble> {
        val file = queueFile ?: return emptyList()
        if (!file.isFile) return emptyList()
        return runCatching {
            val type = object : TypeToken<List<PendingScrobble>>() {}.type
            gson.fromJson<List<PendingScrobble>>(file.readText(Charsets.UTF_8), type) ?: emptyList()
        }.getOrElse { emptyList() }
    }

    private fun writeQueueLocked(items: List<PendingScrobble>) {
        val file = queueFile ?: return
        runCatching {
            file.parentFile?.mkdirs()
            if (items.isEmpty()) {
                file.delete()
            } else {
                file.writeText(gson.toJson(items), Charsets.UTF_8)
            }
        }
    }

    internal fun generateSignature(params: Map<String, String>): String {
        val sortedKeys = params.keys
            .filter { it != "format" && it != "api_sig" }
            .sorted()
        val signature = StringBuilder()
        for (key in sortedKeys) {
            signature.append(key).append(params[key])
        }
        signature.append(SECRET)
        return md5(signature.toString())
    }

    private fun md5(s: String): String {
        val md = MessageDigest.getInstance("MD5")
        val digest = md.digest(s.toByteArray(Charsets.UTF_8))
        return digest.joinToString("") { "%02x".format(it) }
    }
}
