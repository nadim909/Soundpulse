package com.example.data.remote

import android.util.Log
import androidx.core.text.HtmlCompat
import com.example.BuildConfig
import com.example.model.Track
import com.example.model.YouTubePlaylistSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit
import kotlin.math.absoluteValue

class OnlineMusicRepository(
    private val client: OkHttpClient = OkHttpClient.Builder()
        .followRedirects(true)
        .followSslRedirects(true)
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()
) {
    fun isApiKeyConfigured(): Boolean = configuredApiKey() != null

    suspend fun searchOnlineSongs(query: String, limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            val trimmed = query.trim()
            if (trimmed.isEmpty()) {
                return@withContext Result.success(emptyList())
            }
            val apiKey = configuredApiKey()
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        "YouTube API key not configured. Add YOUTUBE_API_KEY in the AI Studio Secrets panel."
                    )
                )

            try {
                val searchUrl = "$YOUTUBE_API_BASE/search".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet")
                    .addQueryParameter("type", "video")
                    .addQueryParameter("videoCategoryId", MUSIC_CATEGORY_ID)
                    .addQueryParameter("videoEmbeddable", "true")
                    .addQueryParameter("videoSyndicated", "true")
                    .addQueryParameter("safeSearch", "moderate")
                    .addQueryParameter("maxResults", limit.coerceIn(1, 25).toString())
                    .addQueryParameter("q", trimmed)
                    .addQueryParameter("key", apiKey)
                    .build()

                val searchJson = executeGetJson(searchUrl.toString())
                val items = searchJson.optJSONArray("items") ?: return@withContext Result.success(emptyList())
                val videoIds = buildList {
                    for (i in 0 until items.length()) {
                        val idObj = items.optJSONObject(i)?.optJSONObject("id")
                        val vid = idObj?.optString("videoId")?.trim().orEmpty()
                        if (vid.isNotEmpty()) add(vid)
                    }
                }
                if (videoIds.isEmpty()) {
                    return@withContext Result.success(emptyList())
                }

                val detailsUrl = "$YOUTUBE_API_BASE/videos".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet,contentDetails,status")
                    .addQueryParameter("id", videoIds.joinToString(","))
                    .addQueryParameter("key", apiKey)
                    .build()

                val detailsJson = executeGetJson(detailsUrl.toString())
                val tracks = prioritizeYouTubeMusicTracks(
                    parseYouTubeVideos(detailsJson.optJSONArray("items") ?: JSONArray())
                )
                Result.success(tracks)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "YouTube Data API search failed", e)
                Result.failure(e)
            }
        }

    suspend fun fetchTrendingTracks(limit: Int = 20): Result<List<Track>> =
        withContext(Dispatchers.IO) {
            val apiKey = configuredApiKey() ?: return@withContext Result.success(emptyList())
            try {
                val trendingUrl = "$YOUTUBE_API_BASE/videos".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet,contentDetails,status")
                    .addQueryParameter("chart", "mostPopular")
                    .addQueryParameter("videoCategoryId", MUSIC_CATEGORY_ID)
                    .addQueryParameter("maxResults", limit.coerceIn(1, 25).toString())
                    .addQueryParameter("key", apiKey)
                    .build()

                val detailsJson = executeGetJson(trendingUrl.toString())
                val chartTracks = prioritizeYouTubeMusicTracks(
                    parseYouTubeVideos(detailsJson.optJSONArray("items") ?: JSONArray())
                )
                if (chartTracks.isNotEmpty()) {
                    return@withContext Result.success(chartTracks)
                }
                // Fallback to YouTube Music official audio search if chart is empty
                searchOnlineSongs("official audio music", limit)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Failed loading trending YouTube music", e)
                Result.failure(e)
            }
        }

    suspend fun searchYouTubePlaylists(
        query: String,
        limit: Int = 15
    ): Result<List<YouTubePlaylistSummary>> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            return@withContext Result.success(emptyList())
        }
        val apiKey = configuredApiKey()
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "YouTube API key not configured. Add YOUTUBE_API_KEY in the AI Studio Secrets panel."
                )
            )
        try {
            val searchUrl = "$YOUTUBE_API_BASE/search".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet")
                .addQueryParameter("type", "playlist")
                .addQueryParameter("maxResults", limit.coerceIn(1, 25).toString())
                .addQueryParameter("q", trimmed)
                .addQueryParameter("key", apiKey)
                .build()
            val searchJson = executeGetJson(searchUrl.toString())
            val items = searchJson.optJSONArray("items") ?: return@withContext Result.success(emptyList())
            val basicList = buildList {
                for (i in 0 until items.length()) {
                    val item = items.optJSONObject(i) ?: continue
                    val pid = item.optJSONObject("id")?.optString("playlistId")?.trim().orEmpty()
                    if (pid.isEmpty()) continue
                    val snippet = item.optJSONObject("snippet") ?: continue
                    add(parsePlaylistSummaryFromSnippet(pid, snippet, itemCount = 0))
                }
            }
            if (basicList.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            // Enrich with accurate item counts from playlists endpoint
            val countMap = runCatching {
                val ids = basicList.map { it.playlistId }.distinct().joinToString(",")
                val detailsUrl = "$YOUTUBE_API_BASE/playlists".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "contentDetails")
                    .addQueryParameter("id", ids)
                    .addQueryParameter("key", apiKey)
                    .build()
                val detailsJson = executeGetJson(detailsUrl.toString())
                val detailItems = detailsJson.optJSONArray("items") ?: JSONArray()
                buildMap {
                    for (i in 0 until detailItems.length()) {
                        val obj = detailItems.optJSONObject(i) ?: continue
                        val id = obj.optString("id").trim()
                        val count = obj.optJSONObject("contentDetails")?.optInt("itemCount", 0) ?: 0
                        if (id.isNotEmpty()) put(id, count)
                    }
                }
            }.getOrDefault(emptyMap())

            Result.success(
                basicList.map { summary ->
                    summary.copy(itemCount = countMap[summary.playlistId] ?: summary.itemCount)
                }
            )
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "YouTube playlist search failed", e)
            Result.failure(e)
        }
    }

    suspend fun fetchYouTubePlaylistMetadata(rawInput: String): Result<YouTubePlaylistSummary> =
        withContext(Dispatchers.IO) {
            val playlistId = extractYouTubePlaylistId(rawInput)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Please enter a valid YouTube playlist link or ID.")
                )
            val apiKey = configuredApiKey()
                ?: return@withContext Result.failure(
                    IllegalStateException(
                        "YouTube API key not configured. Add YOUTUBE_API_KEY in the AI Studio Secrets panel."
                    )
                )
            try {
                val url = "$YOUTUBE_API_BASE/playlists".toHttpUrl().newBuilder()
                    .addQueryParameter("part", "snippet,contentDetails")
                    .addQueryParameter("id", playlistId)
                    .addQueryParameter("key", apiKey)
                    .build()
                val json = executeGetJson(url.toString())
                val item = json.optJSONArray("items")?.optJSONObject(0)
                    ?: return@withContext Result.failure(
                        NoSuchElementException("YouTube playlist not found or is private.")
                    )
                val snippet = item.optJSONObject("snippet")
                    ?: return@withContext Result.failure(
                        NoSuchElementException("Playlist details unavailable.")
                    )
                val itemCount = item.optJSONObject("contentDetails")?.optInt("itemCount", 0) ?: 0
                Result.success(parsePlaylistSummaryFromSnippet(playlistId, snippet, itemCount))
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Failed fetching YouTube playlist metadata", e)
                Result.failure(e)
            }
        }

    suspend fun fetchYouTubePlaylistTracks(
        playlistId: String,
        limit: Int = 35
    ): Result<List<Track>> = withContext(Dispatchers.IO) {
        val cleanId = extractYouTubePlaylistId(playlistId) ?: playlistId.trim()
        if (cleanId.isEmpty()) {
            return@withContext Result.failure(IllegalArgumentException("Invalid YouTube playlist ID."))
        }
        val apiKey = configuredApiKey()
            ?: return@withContext Result.failure(
                IllegalStateException(
                    "YouTube API key not configured. Add YOUTUBE_API_KEY in the AI Studio Secrets panel."
                )
            )
        try {
            val itemsUrl = "$YOUTUBE_API_BASE/playlistItems".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet,contentDetails")
                .addQueryParameter("maxResults", limit.coerceIn(1, 50).toString())
                .addQueryParameter("playlistId", cleanId)
                .addQueryParameter("key", apiKey)
                .build()
            val itemsJson = executeGetJson(itemsUrl.toString())
            val items = itemsJson.optJSONArray("items") ?: return@withContext Result.success(emptyList())
            val videoIds = buildList {
                for (i in 0 until items.length()) {
                    val obj = items.optJSONObject(i) ?: continue
                    val vid = obj.optJSONObject("contentDetails")?.optString("videoId")?.trim().orEmpty()
                        .ifBlank { obj.optJSONObject("snippet")?.optJSONObject("resourceId")?.optString("videoId")?.trim().orEmpty() }
                    if (vid.isNotEmpty()) add(vid)
                }
            }.distinct()

            if (videoIds.isEmpty()) {
                return@withContext Result.success(emptyList())
            }

            // Enrich durations and embeddability via videos endpoint (max 50 per call)
            val detailsUrl = "$YOUTUBE_API_BASE/videos".toHttpUrl().newBuilder()
                .addQueryParameter("part", "snippet,contentDetails,status")
                .addQueryParameter("id", videoIds.take(50).joinToString(","))
                .addQueryParameter("key", apiKey)
                .build()
            val detailsJson = executeGetJson(detailsUrl.toString())
            val parsedMap = parseYouTubeVideos(detailsJson.optJSONArray("items") ?: JSONArray())
                .associateBy { it.youtubeVideoId }
            val ordered = videoIds.mapNotNull { parsedMap[it] }
            Result.success(ordered)
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Failed fetching YouTube playlist tracks", e)
            Result.failure(e)
        }
    }

    private fun parsePlaylistSummaryFromSnippet(
        playlistId: String,
        snippet: JSONObject,
        itemCount: Int
    ): YouTubePlaylistSummary {
        val title = decodeHtml(snippet.optString("title").trim()).ifBlank { "YouTube Playlist" }
        val channel = decodeHtml(snippet.optString("channelTitle").trim()).ifBlank { "YouTube" }
        val thumbs = snippet.optJSONObject("thumbnails")
        val thumbUrl = thumbs?.optJSONObject("high")?.optString("url")?.takeIf { it.isNotBlank() }
            ?: thumbs?.optJSONObject("medium")?.optString("url")?.takeIf { it.isNotBlank() }
            ?: thumbs?.optJSONObject("default")?.optString("url")?.takeIf { it.isNotBlank() }
            .orEmpty()
        return YouTubePlaylistSummary(
            playlistId = playlistId,
            title = title,
            channelTitle = channel,
            thumbnailUrl = thumbUrl,
            itemCount = itemCount
        )
    }

    private fun executeGetJson(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("Accept", "application/json")
            .header("User-Agent", "SoundPulse-Android/${BuildConfig.VERSION_NAME}")
            .get()
            .build()

        client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiErrorMsg = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message")
                }.getOrNull()?.takeIf { it.isNotBlank() }
                error(apiErrorMsg ?: "YouTube Data API unavailable (HTTP ${response.code})")
            }
            if (body.isBlank()) return JSONObject()
            return JSONObject(body)
        }
    }

    suspend fun resolveYouTubeTrackFromUrl(rawInput: String): Result<Track> =
        withContext(Dispatchers.IO) {
            val videoId = extractYouTubeVideoId(rawInput)
                ?: return@withContext Result.failure(
                    IllegalArgumentException("Could not find a valid YouTube video or music link.")
                )
            val coverKeys = listOf("midnight_synth", "velvet_echoes", "cyber_drift", "ambient_horizon")
            val fallbackCoverKey = coverKeys[(videoId.hashCode() and Int.MAX_VALUE) % coverKeys.size]

            // 1) Try official YouTube Data API v3 if API key is configured
            val apiKey = configuredApiKey()
            if (apiKey != null) {
                val apiTrack = runCatching {
                    val detailsUrl = "$YOUTUBE_API_BASE/videos".toHttpUrl().newBuilder()
                        .addQueryParameter("part", "snippet,contentDetails,status")
                        .addQueryParameter("id", videoId)
                        .addQueryParameter("key", apiKey)
                        .build()
                    val detailsJson = executeGetJson(detailsUrl.toString())
                    parseYouTubeVideos(detailsJson.optJSONArray("items") ?: JSONArray()).firstOrNull()
                }.getOrNull()
                if (apiTrack != null) {
                    return@withContext Result.success(apiTrack)
                }
            }

            // 2) Fallback to public YouTube oEmbed metadata (no API key needed)
            val oembedTrack = runCatching {
                val oembedUrl = "https://www.youtube.com/oembed".toHttpUrl().newBuilder()
                    .addQueryParameter("url", "https://www.youtube.com/watch?v=$videoId")
                    .addQueryParameter("format", "json")
                    .build()
                val json = executeGetJson(oembedUrl.toString())
                val title = decodeHtml(json.optString("title").trim()).ifBlank { "YouTube Track ($videoId)" }
                val artist = decodeHtml(json.optString("author_name").trim())
                    .removeSuffix(" - Topic")
                    .trim()
                    .ifBlank { "YouTube" }
                val thumb = json.optString("thumbnail_url").trim()
                    .ifBlank { "https://i.ytimg.com/vi/$videoId/hqdefault.jpg" }
                Track(
                    id = "yt_$videoId",
                    title = title,
                    artist = artist,
                    album = "YouTube Link",
                    genre = "YouTube",
                    mood = "Direct Link",
                    durationSec = 210,
                    streamUrl = "",
                    coverKey = fallbackCoverKey,
                    sampleRateKhz = 48.0,
                    hiResAvailable = false,
                    localImportedUri = null,
                    albumArtUri = thumb,
                    youtubeVideoId = videoId
                )
            }.getOrNull()

            if (oembedTrack != null) {
                return@withContext Result.success(oembedTrack)
            }

            // 3) Guaranteed playable Track fallback even when offline/oEmbed unavailable
            Result.success(
                Track(
                    id = "yt_$videoId",
                    title = "YouTube Video ($videoId)",
                    artist = "YouTube",
                    album = "YouTube Link",
                    genre = "YouTube",
                    mood = "Direct Link",
                    durationSec = 210,
                    streamUrl = "",
                    coverKey = fallbackCoverKey,
                    sampleRateKhz = 48.0,
                    hiResAvailable = false,
                    localImportedUri = null,
                    albumArtUri = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                    youtubeVideoId = videoId
                )
            )
        }

    private fun parseYouTubeVideos(items: JSONArray): List<Track> {
        val coverKeys = listOf("midnight_synth", "velvet_echoes", "cyber_drift", "ambient_horizon")
        return buildList {
            for (i in 0 until items.length()) {
                val item = items.optJSONObject(i) ?: continue
                val status = item.optJSONObject("status")
                if (status != null && !status.optBoolean("embeddable", true)) {
                    continue
                }

                val videoId = item.optString("id").trim()
                if (videoId.isBlank()) continue

                val snippet = item.optJSONObject("snippet") ?: continue
                val contentDetails = item.optJSONObject("contentDetails")
                val durationSec = parseIso8601DurationSeconds(
                    contentDetails?.optString("duration").orEmpty()
                )
                if (durationSec <= 0) continue

                val title = decodeHtml(snippet.optString("title").trim()).ifBlank { "Untitled Video" }
                val rawChannel = decodeHtml(snippet.optString("channelTitle").trim())
                val isTopicArtTrack = rawChannel.endsWith(" - Topic", ignoreCase = true) ||
                    decodeHtml(snippet.optString("description")).contains("Auto-generated by YouTube", ignoreCase = true)
                val artist = rawChannel
                    .removeSuffix(" - Topic")
                    .trim()
                    .ifBlank { "YouTube Music" }

                val thumbnails = snippet.optJSONObject("thumbnails")
                val artworkUrl = thumbnails?.optJSONObject("maxres")?.optString("url")?.takeIf { it.isNotBlank() }
                    ?: thumbnails?.optJSONObject("high")?.optString("url")?.takeIf { it.isNotBlank() }
                    ?: thumbnails?.optJSONObject("medium")?.optString("url")?.takeIf { it.isNotBlank() }
                    ?: thumbnails?.optJSONObject("default")?.optString("url")?.takeIf { it.isNotBlank() }
                    ?: "https://i.ytimg.com/vi/$videoId/hqdefault.jpg"

                val coverKey = coverKeys[(videoId.hashCode() and Int.MAX_VALUE) % coverKeys.size]

                add(
                    Track(
                        id = "yt_$videoId",
                        title = title,
                        artist = artist,
                        album = if (isTopicArtTrack) "YouTube Music" else "YouTube",
                        genre = if (isTopicArtTrack) "YouTube Music" else "YouTube",
                        mood = if (isTopicArtTrack) "Official Art Track" else "Embedded Stream",
                        durationSec = durationSec,
                        streamUrl = "",
                        coverKey = coverKey,
                        sampleRateKhz = 48.0,
                        hiResAvailable = false,
                        localImportedUri = null,
                        albumArtUri = artworkUrl,
                        youtubeVideoId = videoId
                    )
                )
            }
        }
    }

    private fun prioritizeYouTubeMusicTracks(tracks: List<Track>): List<Track> =
        tracks.sortedByDescending { track ->
            var score = 0
            if (track.genre == "YouTube Music") score += 4
            if (track.title.contains("Official Audio", ignoreCase = true)) score += 2
            if (track.title.contains("Audio", ignoreCase = true)) score += 1
            score
        }

    private fun parseIso8601DurationSeconds(iso: String): Int {
        if (iso.isBlank()) return 0
        val regex = Regex("^PT(?:(\\d+)H)?(?:(\\d+)M)?(?:(\\d+)S)?$")
        val match = regex.matchEntire(iso.trim()) ?: return 0
        val hours = match.groupValues[1].toIntOrNull() ?: 0
        val minutes = match.groupValues[2].toIntOrNull() ?: 0
        val seconds = match.groupValues[3].toIntOrNull() ?: 0
        return hours * 3600 + minutes * 60 + seconds
    }

    private fun decodeHtml(text: String): String {
        if (text.isBlank()) return text
        return HtmlCompat.fromHtml(text, HtmlCompat.FROM_HTML_MODE_LEGACY).toString()
    }

    private fun configuredApiKey(): String? {
        val raw = BuildConfig.YOUTUBE_API_KEY.trim()
        if (raw.isEmpty() || raw == "YOUTUBE_API_KEY_DEFAULT_VALUE") {
            return null
        }
        return raw
    }

    companion object {
        private const val TAG = "OnlineMusicRepository"
        private const val YOUTUBE_API_BASE = "https://www.googleapis.com/youtube/v3"
        private const val MUSIC_CATEGORY_ID = "10"

        private val YT_ID_REGEX = Regex("^[A-Za-z0-9_-]{11}$")
        private val YT_URL_PATTERNS = listOf(
            Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtu\\.be/([A-Za-z0-9_-]{11})"),
            Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtube\\.com/watch\\?(?:[^#\\s]*&)?v=([A-Za-z0-9_-]{11})"),
            Regex("(?:https?://)?(?:www\\.|m\\.|music\\.)?youtube\\.com/(?:shorts|embed|live|v)/([A-Za-z0-9_-]{11})")
        )

        private val YT_PLAYLIST_URL_REGEX = Regex("[?&]list=([A-Za-z0-9_-]{10,64})")
        private val YT_PLAYLIST_ID_REGEX = Regex("^(PL|OLAK5uy_|UU|FL|RD|LL)[A-Za-z0-9_-]{8,60}$")

        fun extractYouTubeVideoId(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null
            if (YT_ID_REGEX.matches(trimmed)) return trimmed
            for (pattern in YT_URL_PATTERNS) {
                val match = pattern.find(trimmed)
                val id = match?.groupValues?.getOrNull(1)
                if (!id.isNullOrBlank() && YT_ID_REGEX.matches(id)) {
                    return id
                }
            }
            return null
        }

        fun extractYouTubePlaylistId(rawInput: String): String? {
            val trimmed = rawInput.trim()
            if (trimmed.isEmpty()) return null
            val urlMatch = YT_PLAYLIST_URL_REGEX.find(trimmed)?.groupValues?.getOrNull(1)
            if (!urlMatch.isNullOrBlank()) return urlMatch
            if (YT_PLAYLIST_ID_REGEX.matches(trimmed)) return trimmed
            return null
        }
    }
}
