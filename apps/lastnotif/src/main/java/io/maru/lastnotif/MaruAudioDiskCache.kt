package io.maru.lastnotif

import java.io.File
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Lightweight persistent JSON disk cache shared across Android and KMP Desktop.
 * Supports fresh TTL reads and stale-if-error fallback for Last.fm and iTunes lookups.
 */
object MaruAudioDiskCache {
    @Volatile
    private var rootDir: File? = null
    private val memory = ConcurrentHashMap<String, CacheEntry>()

    private data class CacheEntry(
        val savedAtMs: Long,
        val payload: String
    )

    fun init(cacheBaseDir: File) {
        val dir = File(cacheBaseDir, "maru-audio-cache")
        runCatching { dir.mkdirs() }
        rootDir = dir
    }

    fun clear() {
        memory.clear()
        rootDir?.listFiles()?.forEach { runCatching { it.delete() } }
    }

    fun readFresh(key: String, ttlMs: Long): String? {
        val entry = loadEntry(key) ?: return null
        return if (System.currentTimeMillis() - entry.savedAtMs <= ttlMs) entry.payload else null
    }

    fun readStale(key: String, maxAgeMs: Long): String? {
        val entry = loadEntry(key) ?: return null
        return if (System.currentTimeMillis() - entry.savedAtMs <= maxAgeMs) entry.payload else null
    }

    fun write(key: String, payload: String) {
        val now = System.currentTimeMillis()
        memory[key] = CacheEntry(now, payload)
        val dir = rootDir ?: return
        runCatching {
            if (!dir.exists()) dir.mkdirs()
            val file = File(dir, hashKey(key) + ".cache")
            file.writeText("$now\n$payload", Charsets.UTF_8)
        }
    }

    private fun loadEntry(key: String): CacheEntry? {
        memory[key]?.let { return it }
        val dir = rootDir ?: return null
        val file = File(dir, hashKey(key) + ".cache")
        if (!file.isFile) return null
        return runCatching {
            val raw = file.readText(Charsets.UTF_8)
            val nl = raw.indexOf('\n')
            if (nl <= 0) return@runCatching null
            val savedAt = raw.substring(0, nl).trim().toLongOrNull() ?: return@runCatching null
            val payload = raw.substring(nl + 1)
            CacheEntry(savedAt, payload).also { memory[key] = it }
        }.getOrNull()
    }

    private fun hashKey(key: String): String {
        val md = MessageDigest.getInstance("SHA-256")
        return md.digest(key.toByteArray(Charsets.UTF_8)).joinToString("") { "%02x".format(it) }.take(32)
    }
}
