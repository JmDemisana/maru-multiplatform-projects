package io.maru.lastnotif

import com.google.gson.Gson
import com.google.gson.annotations.SerializedName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.URLEncoder
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

object ItunesClient {
    private const val MIN_REQUEST_INTERVAL_MS = 260L // Rate-limit safety: <= 4 reqs/sec
    private const val DISK_CACHE_TTL_MS = 30L * 24L * 60L * 60L * 1000L // 30 days

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()
    private val memoryCache = ConcurrentHashMap<String, ItunesSongMatch>()
    private val rateLimitLock = Mutex()
    private var lastRequestTime = 0L

    data class ItunesSongMatch(
        val trackId: Long,
        val trackName: String,
        val artistName: String,
        val collectionName: String,
        val artworkUrl: String?,
        val appleMusicUrl: String?,
        val previewUrl: String?,
        val primaryGenreName: String? = null,
        val releaseDate: String? = null
    )

    data class StreamingUrls(
        val appleMusic: String,
        val cider: String,
        val spotify: String,
        val youtubeMusic: String,
        val tidal: String
    )

    private data class ItunesSearchResponse(
        @SerializedName("resultCount") val resultCount: Int,
        @SerializedName("results") val results: List<ItunesTrackEntry>?
    )

    private data class ItunesTrackEntry(
        @SerializedName("trackId") val trackId: Long?,
        @SerializedName("trackName") val trackName: String?,
        @SerializedName("artistName") val artistName: String?,
        @SerializedName("collectionName") val collectionName: String?,
        @SerializedName("artworkUrl100") val artworkUrl100: String?,
        @SerializedName("trackViewUrl") val trackViewUrl: String?,
        @SerializedName("previewUrl") val previewUrl: String?,
        @SerializedName("primaryGenreName") val primaryGenreName: String?,
        @SerializedName("releaseDate") val releaseDate: String?
    )

    private data class ItunesArtistEntry(
        @SerializedName("artistId") val artistId: Long?,
        @SerializedName("artistName") val artistName: String?,
        @SerializedName("primaryGenreName") val primaryGenreName: String?,
        @SerializedName("artistLinkUrl") val artistLinkUrl: String?
    )

    private data class ItunesArtistSearchResponse(
        @SerializedName("resultCount") val resultCount: Int,
        @SerializedName("results") val results: List<ItunesArtistEntry>?
    )

    fun clearMemoryCache() {
        memoryCache.clear()
    }

    fun getStreamingUrls(
        trackName: String,
        artistName: String,
        appleMusicUrl: String? = null
    ): StreamingUrls {
        val rawQuery = listOf(artistName.trim(), trackName.trim()).filter { it.isNotEmpty() }.joinToString(" ")
        val encoded = URLEncoder.encode(rawQuery, "UTF-8")
        val apple = appleMusicUrl?.takeIf { it.isNotBlank() } ?: "https://music.apple.com/search?term=$encoded"
        return StreamingUrls(
            appleMusic = apple,
            cider = apple,
            spotify = "https://open.spotify.com/search/$encoded",
            youtubeMusic = "https://music.youtube.com/search?q=$encoded",
            tidal = "https://listen.tidal.com/search?q=$encoded"
        )
    }

    private suspend fun throttle() {
        rateLimitLock.withLock {
            val now = System.currentTimeMillis()
            val elapsed = now - lastRequestTime
            if (elapsed < MIN_REQUEST_INTERVAL_MS) {
                delay(MIN_REQUEST_INTERVAL_MS - elapsed)
            }
            lastRequestTime = System.currentTimeMillis()
        }
    }

    private fun upgradeArtwork(url: String?): String? = url?.let { art ->
        art.replace("100x100bb.jpg", "600x600bb.jpg")
            .replace("100x100bb.png", "600x600bb.png")
    }

    suspend fun searchSong(
        trackName: String,
        artistName: String = "",
        country: String = "US",
        lang: String = "en_us"
    ): ItunesSongMatch? = withContext(Dispatchers.IO) {
        val cacheKey = "itunes:song::${artistName.trim().lowercase()}::${trackName.trim().lowercase()}"
        memoryCache[cacheKey]?.let { return@withContext it }
        MaruAudioDiskCache.readFresh(cacheKey, DISK_CACHE_TTL_MS)?.let { cachedJson ->
            runCatching { gson.fromJson(cachedJson, ItunesSongMatch::class.java) }.getOrNull()?.let {
                memoryCache[cacheKey] = it
                return@withContext it
            }
        }

        try {
            throttle()
            val query = if (artistName.isNotEmpty()) "$artistName $trackName" else trackName
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedQuery&entity=song&limit=1&country=$country&lang=$lang&explicit=Yes"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val searchRes = gson.fromJson(body, ItunesSearchResponse::class.java)
                val entry = searchRes.results?.firstOrNull() ?: return@withContext null

                val match = ItunesSongMatch(
                    trackId = entry.trackId ?: 0L,
                    trackName = entry.trackName ?: trackName,
                    artistName = entry.artistName ?: artistName,
                    collectionName = entry.collectionName ?: "",
                    artworkUrl = upgradeArtwork(entry.artworkUrl100),
                    appleMusicUrl = entry.trackViewUrl,
                    previewUrl = entry.previewUrl,
                    primaryGenreName = entry.primaryGenreName,
                    releaseDate = entry.releaseDate
                )
                memoryCache[cacheKey] = match
                MaruAudioDiskCache.write(cacheKey, gson.toJson(match))
                match
            }
        } catch (e: Exception) {
            System.err.println("[ItunesClient] searchSong failed: ${e.message}")
            null
        }
    }

    suspend fun searchAlbum(
        albumName: String,
        artistName: String = "",
        country: String = "PH",
        lang: String = "en_us"
    ): ItunesSongMatch? = withContext(Dispatchers.IO) {
        val cacheKey = "itunes:album::${artistName.trim().lowercase()}::${albumName.trim().lowercase()}"
        memoryCache[cacheKey]?.let { return@withContext it }
        MaruAudioDiskCache.readFresh(cacheKey, DISK_CACHE_TTL_MS)?.let { cachedJson ->
            runCatching { gson.fromJson(cachedJson, ItunesSongMatch::class.java) }.getOrNull()?.let {
                memoryCache[cacheKey] = it
                return@withContext it
            }
        }

        try {
            throttle()
            val query = if (artistName.isNotEmpty()) "$artistName $albumName" else albumName
            val encodedQuery = URLEncoder.encode(query, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedQuery&entity=album&limit=1&country=$country&lang=$lang&explicit=Yes"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext null
                val body = response.body?.string() ?: return@withContext null
                val searchRes = gson.fromJson(body, ItunesSearchResponse::class.java)
                val entry = searchRes.results?.firstOrNull() ?: return@withContext null

                val match = ItunesSongMatch(
                    trackId = entry.trackId ?: 0L,
                    trackName = entry.collectionName ?: albumName,
                    artistName = entry.artistName ?: artistName,
                    collectionName = entry.collectionName ?: albumName,
                    artworkUrl = upgradeArtwork(entry.artworkUrl100),
                    appleMusicUrl = entry.trackViewUrl,
                    previewUrl = null,
                    primaryGenreName = entry.primaryGenreName,
                    releaseDate = entry.releaseDate
                )
                memoryCache[cacheKey] = match
                MaruAudioDiskCache.write(cacheKey, gson.toJson(match))
                match
            }
        } catch (e: Exception) {
            System.err.println("[ItunesClient] searchAlbum failed: ${e.message}")
            null
        }
    }

    suspend fun searchArtist(
        artistName: String,
        country: String = "PH",
        lang: String = "en_us"
    ): ItunesSongMatch? = withContext(Dispatchers.IO) {
        val cacheKey = "itunes:artist::${artistName.trim().lowercase()}"
        memoryCache[cacheKey]?.let { return@withContext it }
        MaruAudioDiskCache.readFresh(cacheKey, DISK_CACHE_TTL_MS)?.let { cachedJson ->
            runCatching { gson.fromJson(cachedJson, ItunesSongMatch::class.java) }.getOrNull()?.let {
                memoryCache[cacheKey] = it
                return@withContext it
            }
        }

        try {
            val albumArtMatch = searchAlbum(artistName, "") ?: searchSong("", artistName)
            throttle()
            val encodedQuery = URLEncoder.encode(artistName, "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedQuery&entity=musicArtist&limit=1&country=$country&lang=$lang"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@withContext albumArtMatch
                val body = response.body?.string() ?: return@withContext albumArtMatch
                val artistRes = gson.fromJson(body, ItunesArtistSearchResponse::class.java)
                val entry = artistRes.results?.firstOrNull()

                val match = ItunesSongMatch(
                    trackId = entry?.artistId ?: (albumArtMatch?.trackId ?: 0L),
                    trackName = entry?.artistName ?: artistName,
                    artistName = entry?.artistName ?: artistName,
                    collectionName = entry?.primaryGenreName ?: (albumArtMatch?.collectionName ?: "Artist"),
                    artworkUrl = albumArtMatch?.artworkUrl,
                    appleMusicUrl = entry?.artistLinkUrl ?: albumArtMatch?.appleMusicUrl,
                    previewUrl = null,
                    primaryGenreName = entry?.primaryGenreName
                )
                memoryCache[cacheKey] = match
                MaruAudioDiskCache.write(cacheKey, gson.toJson(match))
                match
            }
        } catch (e: Exception) {
            System.err.println("[ItunesClient] searchArtist failed: ${e.message}")
            null
        }
    }

    suspend fun searchInstant(
        query: String,
        country: String = "US",
        lang: String = "en_us",
        limit: Int = 15
    ): List<ItunesSongMatch> = withContext(Dispatchers.IO) {
        if (query.isBlank()) return@withContext emptyList()
        try {
            throttle()
            val encodedQuery = URLEncoder.encode(query.trim(), "UTF-8")
            val url = "https://itunes.apple.com/search?term=$encodedQuery&media=music&limit=$limit&country=$country&lang=$lang&explicit=Yes"

            val request = Request.Builder()
                .url(url)
                .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                .header("Accept", "application/json")
                .get()
                .build()

            var results: List<ItunesSongMatch> = emptyList()
            httpClient.newCall(request).execute().use { response ->
                if (response.isSuccessful) {
                    val body = response.body?.string()
                    if (body != null) {
                        val searchRes = gson.fromJson(body, ItunesSearchResponse::class.java)
                        val items = searchRes.results ?: emptyList()
                        results = items.map { entry ->
                            ItunesSongMatch(
                                trackId = entry.trackId ?: 0L,
                                trackName = entry.trackName ?: query,
                                artistName = entry.artistName ?: "",
                                collectionName = entry.collectionName ?: "",
                                artworkUrl = upgradeArtwork(entry.artworkUrl100),
                                appleMusicUrl = entry.trackViewUrl,
                                previewUrl = entry.previewUrl,
                                primaryGenreName = entry.primaryGenreName,
                                releaseDate = entry.releaseDate
                            )
                        }
                    }
                }
            }

            if (results.size < 4) {
                val lastFmTracks = LastNotifApiClient.searchTracks(query)
                val supplementary = lastFmTracks.filter { (title, artist) ->
                    results.none { it.trackName.equals(title, ignoreCase = true) && it.artistName.equals(artist, ignoreCase = true) }
                }.map { (title, artist) ->
                    ItunesSongMatch(
                        trackId = 0L,
                        trackName = title,
                        artistName = artist,
                        collectionName = "",
                        artworkUrl = null,
                        appleMusicUrl = null,
                        previewUrl = null
                    )
                }
                results = (results + supplementary).take(limit)
            }
            results
        } catch (e: Exception) {
            System.err.println("[ItunesClient] searchInstant failed: ${e.message}")
            emptyList()
        }
    }

    suspend fun resolveAlbumFirstTrack(
        albumName: String,
        artistName: String
    ): ItunesSongMatch? = withContext(Dispatchers.IO) {
        val trackQuery = if (artistName.isNotEmpty()) "$artistName $albumName" else albumName
        searchSong(trackName = albumName, artistName = artistName)
            ?: searchInstant(trackQuery, limit = 1).firstOrNull()
    }
}
