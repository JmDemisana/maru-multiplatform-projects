package io.maru.lastnotif

import com.google.gson.Gson
import okhttp3.MediaType.Companion.toMediaTypeOrNull
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object LastNotifApiClient {
    private const val LASTFM_BASE = "https://ws.audioscrobbler.com/2.0/"
    private const val API_KEY = LastFmScrobbler.API_KEY
    private const val FRESH_TTL_MS = 10L * 60L * 1000L // 10 minutes
    private const val STALE_TTL_MS = 7L * 24L * 60L * 60L * 1000L // 7 days

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val namiRecClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(50, TimeUnit.SECONDS)
        .writeTimeout(20, TimeUnit.SECONDS)
        .build()

    private val gson = Gson()

    data class NowPlayingResult(
        val title: String = "",
        val artist: String = "",
        val album: String = "",
        val isPlaying: Boolean = false
    ) {
        fun trackKey() = "$artist - $title"
    }

    data class UserProfile(
        val username: String = "",
        val realName: String = "",
        val playcount: Long = 0L,
        val registeredTime: Long = 0L,
        val avatarUrl: String? = null,
        val url: String = ""
    )

    data class ScrobbleItem(
        val title: String,
        val artist: String,
        val album: String,
        val timestamp: Long?,
        val isNowPlaying: Boolean,
        val artworkUrl: String? = null
    )

    data class TopItem(
        val rank: Int,
        val name: String,
        val subtext: String,
        val playcount: Long = 0L,
        val artworkUrl: String? = null
    )

    data class ArtistDetailInfo(
        val name: String,
        val bioSummary: String = "",
        val listeners: Long = 0L,
        val playcount: Long = 0L,
        val tags: List<String> = emptyList(),
        val artworkUrl: String? = null
    )

    data class NamiRecTrackInput(
        val typed: String,
        val trackName: String?,
        val artistName: String?,
        val collectionName: String?,
        val primaryGenreName: String? = null,
        val releaseDate: String? = null
    )

    data class NamiMonthlyReview(
        val title: String = "",
        val summary: String = "",
        val vibeTags: List<String> = emptyList(),
        val similarGroup: NamiGroupReview? = null,
        val outlierGroup: NamiGroupReview? = null,
        val isFallback: Boolean = false
    )

    data class NamiGroupReview(
        val title: String = "",
        val comment: String = "",
        val songIndexes: List<Int> = emptyList()
    )

    fun cleanLastFmArtwork(url: String?): String? {
        if (url.isNullOrBlank()) return null
        if (url.contains("2a96cbd8b46e442fc41c2b86b821562f", ignoreCase = true)) return null
        if (url.contains("default_album", ignoreCase = true)) return null
        if (url.contains("noimage", ignoreCase = true)) return null
        return url
    }

    /**
     * Queries Last.fm directly for the user's live Now Playing track so Receiver mode
     * never depends on retired web proxy domains.
     */
    fun getNowPlaying(username: String): NowPlayingResult? {
        val cleanUser = username.trim()
        if (cleanUser.isEmpty()) return null
        return try {
            val recent = getRecentTracks(cleanUser, limit = 1)
            val top = recent.firstOrNull() ?: return null
            NowPlayingResult(
                title = top.title,
                artist = top.artist,
                album = top.album,
                isPlaying = top.isNowPlaying
            )
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getNowPlaying error: ${e.message}")
            null
        }
    }

    fun getUserInfo(username: String, forceRefresh: Boolean = false): UserProfile? {
        if (username.isBlank()) return null
        return try {
            val url = "$LASTFM_BASE?method=user.getinfo&user=${encode(username)}&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:userinfo:${username.trim().lowercase()}", url, forceRefresh) ?: return null
            val root = gson.fromJson(json, Map::class.java)
            val userMap = root["user"] as? Map<*, *> ?: return null

            val name = userMap["name"] as? String ?: username
            val realName = userMap["realname"] as? String ?: ""
            val playcount = (userMap["playcount"] as? String)?.toLongOrNull() ?: 0L
            val regObj = userMap["registered"] as? Map<*, *>
            val regTime = (regObj?.get("unixtime") as? String)?.toLongOrNull() ?: 0L
            val images = userMap["image"] as? List<*>
            val avatar = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String
            val urlStr = userMap["url"] as? String ?: ""

            UserProfile(name, realName, playcount, regTime, cleanLastFmArtwork(avatar), urlStr)
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getUserInfo error: ${e.message}")
            null
        }
    }

    fun getRecentTracks(username: String, limit: Int = 20): List<ScrobbleItem> {
        if (username.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=user.getrecenttracks&user=${encode(username)}&api_key=$API_KEY&format=json&limit=$limit"
            val json = fetchJson(url) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val recentObj = root["recenttracks"] as? Map<*, *> ?: return emptyList()
            val trackRaw = recentObj["track"]
            val tracksList = when (trackRaw) {
                is List<*> -> trackRaw.filterIsInstance<Map<*, *>>()
                is Map<*, *> -> listOf(trackRaw)
                else -> emptyList()
            }

            tracksList.mapNotNull { t ->
                val name = t["name"] as? String ?: return@mapNotNull null
                val artistObj = t["artist"] as? Map<*, *>
                val artistName = artistObj?.get("#text") as? String ?: ""
                val albumObj = t["album"] as? Map<*, *>
                val albumName = albumObj?.get("#text") as? String ?: ""
                val attrObj = t["@attr"] as? Map<*, *>
                val isNowPlaying = attrObj?.get("nowplaying") == "true"
                val dateObj = t["date"] as? Map<*, *>
                val uts = (dateObj?.get("uts") as? String)?.toLongOrNull()
                val images = t["image"] as? List<*>
                val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String

                ScrobbleItem(name, artistName, albumName, uts, isNowPlaying, cleanLastFmArtwork(artwork))
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getRecentTracks error: ${e.message}")
            emptyList()
        }
    }

    fun getTopTracks(
        username: String,
        period: String = "1month",
        limit: Int = 10,
        forceRefresh: Boolean = false
    ): List<TopItem> {
        if (username.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=user.gettoptracks&user=${encode(username)}&period=$period&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:toptracks:${username.trim().lowercase()}:$period:$limit", url, forceRefresh) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val topObj = root["toptracks"] as? Map<*, *> ?: return emptyList()
            val trackList = (topObj["track"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            trackList.mapIndexed { idx, t ->
                val name = t["name"] as? String ?: ""
                val artistObj = t["artist"] as? Map<*, *>
                val artistName = artistObj?.get("name") as? String ?: ""
                val playcount = (t["playcount"] as? String)?.toLongOrNull() ?: 0L
                val images = t["image"] as? List<*>
                val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String
                val attrObj = t["@attr"] as? Map<*, *>
                val rank = (attrObj?.get("rank") as? String)?.toIntOrNull() ?: (idx + 1)

                TopItem(rank, name, artistName, playcount, cleanLastFmArtwork(artwork))
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getTopTracks error: ${e.message}")
            emptyList()
        }
    }

    fun getTopArtists(
        username: String,
        period: String = "1month",
        limit: Int = 10,
        forceRefresh: Boolean = false
    ): List<TopItem> {
        if (username.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=user.gettopartists&user=${encode(username)}&period=$period&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:topartists:${username.trim().lowercase()}:$period:$limit", url, forceRefresh) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val topObj = root["topartists"] as? Map<*, *> ?: return emptyList()
            val list = (topObj["artist"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            list.mapIndexed { idx, a ->
                val name = a["name"] as? String ?: ""
                val playcount = (a["playcount"] as? String)?.toLongOrNull() ?: 0L
                val attrObj = a["@attr"] as? Map<*, *>
                val rank = (attrObj?.get("rank") as? String)?.toIntOrNull() ?: (idx + 1)
                TopItem(rank, name, "$playcount scrobbles", playcount, null)
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getTopArtists error: ${e.message}")
            emptyList()
        }
    }

    fun getTopAlbums(
        username: String,
        period: String = "1month",
        limit: Int = 10,
        forceRefresh: Boolean = false
    ): List<TopItem> {
        if (username.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=user.gettopalbums&user=${encode(username)}&period=$period&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:topalbums:${username.trim().lowercase()}:$period:$limit", url, forceRefresh) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val topObj = root["topalbums"] as? Map<*, *> ?: return emptyList()
            val list = (topObj["album"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            list.mapIndexed { idx, alb ->
                val name = alb["name"] as? String ?: ""
                val artistObj = alb["artist"] as? Map<*, *>
                val artistName = artistObj?.get("name") as? String ?: ""
                val playcount = (alb["playcount"] as? String)?.toLongOrNull() ?: 0L
                val images = alb["image"] as? List<*>
                val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String
                val attrObj = alb["@attr"] as? Map<*, *>
                val rank = (attrObj?.get("rank") as? String)?.toIntOrNull() ?: (idx + 1)
                TopItem(rank, name, artistName, playcount, cleanLastFmArtwork(artwork))
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getTopAlbums error: ${e.message}")
            emptyList()
        }
    }

    fun getSimilarTracks(artist: String, track: String, limit: Int = 10): List<Pair<String, String>> {
        if (artist.isBlank() || track.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=track.getsimilar&artist=${encode(artist)}&track=${encode(track)}&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:simtracks:${artist.trim().lowercase()}:${track.trim().lowercase()}:$limit", url, false) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val simObj = root["similartracks"] as? Map<*, *> ?: return emptyList()
            val list = (simObj["track"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            list.mapNotNull { t ->
                val name = t["name"] as? String ?: return@mapNotNull null
                val artistObj = t["artist"] as? Map<*, *>
                val artistName = artistObj?.get("name") as? String ?: ""
                name to artistName
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getSimilarTracks error: ${e.message}")
            emptyList()
        }
    }

    fun getArtistInfo(artist: String, forceRefresh: Boolean = false): ArtistDetailInfo? {
        if (artist.isBlank()) return null
        return try {
            val url = "$LASTFM_BASE?method=artist.getinfo&artist=${encode(artist)}&autocorrect=1&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:artistinfo:${artist.trim().lowercase()}", url, forceRefresh) ?: return null
            val root = gson.fromJson(json, Map::class.java)
            val artistMap = root["artist"] as? Map<*, *> ?: return null

            val name = artistMap["name"] as? String ?: artist
            val statsObj = artistMap["stats"] as? Map<*, *>
            val listeners = (statsObj?.get("listeners") as? String)?.toLongOrNull() ?: 0L
            val playcount = (statsObj?.get("playcount") as? String)?.toLongOrNull() ?: 0L

            val bioObj = artistMap["bio"] as? Map<*, *>
            val bioSummary = (bioObj?.get("summary") as? String)?.substringBefore("<a href")?.trim() ?: ""

            val tagsObj = artistMap["tags"] as? Map<*, *>
            val tagsList = (tagsObj?.get("tag") as? List<*>)?.mapNotNull { (it as? Map<*, *>)?.get("name") as? String } ?: emptyList()

            val images = artistMap["image"] as? List<*>
            val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String

            ArtistDetailInfo(
                name = name,
                bioSummary = bioSummary,
                listeners = listeners,
                playcount = playcount,
                tags = tagsList.take(6),
                artworkUrl = cleanLastFmArtwork(artwork)
            )
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getArtistInfo error: ${e.message}")
            null
        }
    }

    fun getArtistTopTracks(artist: String, limit: Int = 10): List<TopItem> {
        if (artist.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=artist.gettoptracks&artist=${encode(artist)}&autocorrect=1&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:artisttracks:${artist.trim().lowercase()}:$limit", url, false) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val topObj = root["toptracks"] as? Map<*, *> ?: return emptyList()
            val trackList = (topObj["track"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            trackList.mapIndexed { idx, t ->
                val name = t["name"] as? String ?: ""
                val playcount = (t["playcount"] as? String)?.toLongOrNull() ?: 0L
                val images = t["image"] as? List<*>
                val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String
                TopItem(idx + 1, name, artist, playcount, cleanLastFmArtwork(artwork))
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getArtistTopTracks error: ${e.message}")
            emptyList()
        }
    }

    fun getArtistTopAlbums(artist: String, limit: Int = 8): List<TopItem> {
        if (artist.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=artist.gettopalbums&artist=${encode(artist)}&autocorrect=1&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:artistalbums:${artist.trim().lowercase()}:$limit", url, false) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val topObj = root["topalbums"] as? Map<*, *> ?: return emptyList()
            val albumList = (topObj["album"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            albumList.mapIndexed { idx, a ->
                val name = a["name"] as? String ?: ""
                val playcount = (a["playcount"] as? String)?.toLongOrNull() ?: 0L
                val images = a["image"] as? List<*>
                val artwork = (images?.lastOrNull() as? Map<*, *>)?.get("#text") as? String
                TopItem(idx + 1, name, artist, playcount, cleanLastFmArtwork(artwork))
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getArtistTopAlbums error: ${e.message}")
            emptyList()
        }
    }

    fun getSimilarArtists(artist: String, limit: Int = 8): List<String> {
        if (artist.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=artist.getsimilar&artist=${encode(artist)}&autocorrect=1&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJsonCached("lastfm:simartists:${artist.trim().lowercase()}:$limit", url, false) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val simObj = root["similarartists"] as? Map<*, *> ?: return emptyList()
            val list = (simObj["artist"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            list.mapNotNull { a -> a["name"] as? String }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] getSimilarArtists error: ${e.message}")
            emptyList()
        }
    }

    fun searchTracks(query: String, limit: Int = 20): List<Pair<String, String>> {
        if (query.isBlank()) return emptyList()
        return try {
            val url = "$LASTFM_BASE?method=track.search&track=${encode(query)}&limit=$limit&api_key=$API_KEY&format=json"
            val json = fetchJson(url) ?: return emptyList()
            val root = gson.fromJson(json, Map::class.java)
            val resultsObj = root["results"] as? Map<*, *> ?: return emptyList()
            val trackmatches = resultsObj["trackmatches"] as? Map<*, *> ?: return emptyList()
            val list = (trackmatches["track"] as? List<*>)?.filterIsInstance<Map<*, *>>() ?: emptyList()

            list.mapNotNull { t ->
                val name = t["name"] as? String ?: return@mapNotNull null
                val artistName = t["artist"] as? String ?: ""
                name to artistName
            }
        } catch (e: Exception) {
            System.err.println("[LastNotifApiClient] searchTracks error: ${e.message}")
            emptyList()
        }
    }

    /**
     * Native NamiRec recap request hitting the live Vercel API (with Pages fallback).
     * Mirrors api/namitalk-chat.ts monthly-songs contract (1-based songIndexes 1..10).
     */
    fun generateMonthlyRecap(
        displayName: String,
        monthLabel: String,
        tracks: List<NamiRecTrackInput>,
        language: String = "en"
    ): NamiMonthlyReview {
        val isJa = language.equals("ja", ignoreCase = true)
        val cleanMonth = monthLabel.trim().ifEmpty { if (isJa) "今月" else "This month" }
        val bodyMap = mapOf(
            "mode" to "monthly-songs",
            "language" to if (isJa) "ja" else "en",
            "displayName" to displayName.trim(),
            "monthLabel" to cleanMonth,
            "message" to if (isJa) "${cleanMonth}の曲まとめを作って。" else "Create my $cleanMonth songs recap.",
            "monthlySongs" to tracks.take(10)
        )
        val jsonBody = gson.toJson(bodyMap)
        val endpoints = listOf(
            MaruAudioEndpoints.NAMIREC_API_URL,
            MaruAudioEndpoints.NAMIREC_API_FALLBACK_URL
        )

        for (endpoint in endpoints) {
            try {
                val request = Request.Builder()
                    .url(endpoint)
                    .header("Content-Type", "application/json")
                    .header("Accept", "application/json")
                    .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
                    .post(jsonBody.toRequestBody("application/json".toMediaTypeOrNull()))
                    .build()

                namiRecClient.newCall(request).execute().use { response ->
                    if (!response.isSuccessful) {
                        System.err.println("[LastNotifApiClient] NamiRec HTTP ${response.code} from $endpoint")
                        return@use
                    }
                    val respBody = response.body?.string() ?: return@use
                    val parsed = gson.fromJson(respBody, Map::class.java)
                    val reviewMap = parsed["review"] as? Map<*, *> ?: return@use

                    val title = (reviewMap["title"] as? String)?.trim().orEmpty().ifEmpty { "$cleanMonth Recap" }
                    val summary = (reviewMap["summary"] as? String)?.trim().orEmpty()
                    val vibeTags = (reviewMap["vibeTags"] as? List<*>)
                        ?.filterIsInstance<String>()
                        ?.map { it.trim() }
                        ?.filter { it.isNotEmpty() }
                        ?.take(5)
                        ?: emptyList()

                    val similarGroup = parseGroup(reviewMap["similarGroup"] as? Map<*, *>, listOf(1, 2, 3, 4, 5), if (isJa) "似た曲 5選" else "Main Flow")
                    val outlierGroup = parseGroup(reviewMap["outlierGroup"] as? Map<*, *>, listOf(6, 7, 8, 9, 10), if (isJa) "外れ値 5選" else "Wildcard Picks")

                    return NamiMonthlyReview(
                        title = title,
                        summary = summary,
                        vibeTags = vibeTags.ifEmpty { listOf("Replay Loop", "Signature Mix", "Melodic", "Late Night") },
                        similarGroup = similarGroup,
                        outlierGroup = outlierGroup,
                        isFallback = false
                    )
                }
            } catch (e: Exception) {
                System.err.println("[LastNotifApiClient] NamiRec error on $endpoint: ${e.message}")
            }
        }

        return generateFallbackReview(displayName, cleanMonth, tracks, isJa)
    }

    private fun parseGroup(
        obj: Map<*, *>?,
        defaultIndexes: List<Int>,
        defaultTitle: String
    ): NamiGroupReview {
        if (obj == null) {
            return NamiGroupReview(title = defaultTitle, comment = "", songIndexes = defaultIndexes)
        }
        val title = (obj["title"] as? String)?.trim().orEmpty().ifEmpty { defaultTitle }
        val comment = (obj["comment"] as? String)?.trim().orEmpty()
        val rawIndexes = (obj["songIndexes"] as? List<*>)?.mapNotNull { (it as? Number)?.toInt() } ?: defaultIndexes
        val normalized = if (rawIndexes.isNotEmpty() && rawIndexes.all { it in 0..9 } && rawIndexes.contains(0)) {
            rawIndexes.map { it + 1 }
        } else {
            rawIndexes
        }.filter { it in 1..10 }.distinct().ifEmpty { defaultIndexes }
        return NamiGroupReview(title = title, comment = comment, songIndexes = normalized)
    }

    private fun generateFallbackReview(
        displayName: String,
        monthLabel: String,
        tracks: List<NamiRecTrackInput>,
        isJa: Boolean
    ): NamiMonthlyReview {
        val name = displayName.trim().ifEmpty { "Senpai" }
        val topArtist = tracks.firstOrNull()?.artistName?.takeIf { it.isNotBlank() } ?: "your favorite artists"
        val topTrack = tracks.firstOrNull()?.trackName?.takeIf { it.isNotBlank() }
            ?: tracks.firstOrNull()?.typed
            ?: "your top track"
        val count = tracks.size.coerceAtLeast(1)
        val firstHalf = (1..minOf(5, count)).toList()
        val secondHalf = (6..minOf(10, count)).toList()

        return if (isJa) {
            NamiMonthlyReview(
                title = "${monthLabel}のナミまとめ",
                summary = "えっ、${name}の${monthLabel}は「${topTrack}」(${topArtist})を中心にかなり濃いローテーションだね！オフライン簡易まとめだけど、雰囲気はちゃんと伝わったよ。",
                vibeTags = listOf("ヘビロテ", "メロディ重視", "個性派ミックス", "今月の定番"),
                similarGroup = NamiGroupReview(
                    title = "メインローテーション",
                    comment = "この5曲が今月の軸になっていて、気分をぐっと引っ張っているよ。",
                    songIndexes = firstHalf
                ),
                outlierGroup = NamiGroupReview(
                    title = "気分のスパイス枠",
                    comment = "いつもの流れから少し外れて、いいアクセントになっている5曲だね。",
                    songIndexes = secondHalf
                ),
                isFallback = true
            )
        } else {
            NamiMonthlyReview(
                title = "$monthLabel Sonic Tape",
                summary = "Ehh, $name really kept $topTrack by $topArtist spinning this month! The online recap server took a breather, so Nami cut a local tape read for you instead.",
                vibeTags = listOf("Heavy Rotation", "Melodic", "Signature Taste", "Repeat Loop"),
                similarGroup = NamiGroupReview(
                    title = "The Power Rotation",
                    comment = "These five tracks anchor your whole month and keep the momentum locked in.",
                    songIndexes = firstHalf
                ),
                outlierGroup = NamiGroupReview(
                    title = "Surprise Sidequests",
                    comment = "A fun change of pace from your core loop that keeps the tape interesting.",
                    songIndexes = secondHalf
                ),
                isFallback = true
            )
        }
    }

    private fun fetchJsonCached(cacheKey: String, url: String, forceRefresh: Boolean): String? {
        if (!forceRefresh) {
            MaruAudioDiskCache.readFresh(cacheKey, FRESH_TTL_MS)?.let { return it }
        }
        val live = fetchJson(url)
        if (live != null) {
            MaruAudioDiskCache.write(cacheKey, live)
            return live
        }
        return MaruAudioDiskCache.readStale(cacheKey, STALE_TTL_MS)
    }

    private fun fetchJson(url: String): String? {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("Cache-Control", "no-cache")
            .header("User-Agent", MaruAudioEndpoints.BROWSER_USER_AGENT)
            .build()

        client.newCall(request).execute().use { response ->
            if (!response.isSuccessful) {
                System.err.println("[LastNotifApiClient] HTTP ${response.code} from $url")
                return null
            }
            return response.body?.string()
        }
    }

    private fun encode(s: String): String = URLEncoder.encode(s, "UTF-8")
}
