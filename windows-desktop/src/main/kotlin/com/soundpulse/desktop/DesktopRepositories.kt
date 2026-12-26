package com.soundpulse.desktop

import java.awt.Desktop
import java.io.File
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.Properties
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject

object DesktopHttp {
    val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .build()
    }
}

object DesktopConfig {
    private val appDir: File by lazy {
        File(System.getProperty("user.home"), ".soundpulse").apply { mkdirs() }
    }
    private val settingsFile: File get() = File(appDir, "settings.properties")
    val playlistsFile: File get() = File(appDir, "playlists.json")

    private val bundledProps: Properties by lazy {
        Properties().apply {
            DesktopConfig::class.java.classLoader
                ?.getResourceAsStream("soundpulse.properties")
                ?.use { load(it) }
        }
    }

    val appVersion: String
        get() = bundledProps.getProperty("app.version", "2.6.0")

    fun loadUserSettings(): Properties {
        return Properties().apply {
            if (settingsFile.exists()) {
                settingsFile.inputStream().use { load(it) }
            }
        }
    }

    fun saveUserSettings(youtubeApiKey: String, musicFolderPath: String) {
        val props = loadUserSettings()
        props.setProperty("youtube.api.key", youtubeApiKey.trim())
        props.setProperty("music.folder", musicFolderPath.trim())
        settingsFile.outputStream().use {
            props.store(it, "SoundPulse Desktop user settings")
        }
    }

    fun resolveYouTubeApiKey(userOverride: String = ""): String {
        return userOverride.trim()
            .ifEmpty { loadUserSettings().getProperty("youtube.api.key", "").trim() }
            .ifEmpty { System.getenv("YOUTUBE_API_KEY")?.trim().orEmpty() }
            .ifEmpty { bundledProps.getProperty("youtube.api.key", "").trim() }
    }

    fun resolveMusicFolder(): String {
        val saved = loadUserSettings().getProperty("music.folder", "").trim()
        if (saved.isNotEmpty() && File(saved).isDirectory) return saved
        val defaultMusic = File(System.getProperty("user.home"), "Music")
        return if (defaultMusic.isDirectory) defaultMusic.absolutePath else ""
    }
}

class DesktopYouTubeRepository {
    private val baseUrl = "https://www.googleapis.com/youtube/v3"

    fun extractPlaylistId(input: String): String? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null
        val listParam = Regex("[?&]list=([a-zA-Z0-9_-]{10,})").find(trimmed)
        if (listParam != null) return listParam.groupValues[1]
        if (Regex("^(PL|UU|OL|RD|FL)[a-zA-Z0-9_-]{10,}$").matches(trimmed)) {
            return trimmed
        }
        return null
    }

    suspend fun searchSongs(query: String, apiKey: String): Result<List<DesktopTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add a YouTube API key in Settings or via GitHub Secrets." }
                val encoded = encode(query)
                val url = "$baseUrl/search?part=snippet&type=video&videoCategoryId=10&maxResults=25&q=$encoded&key=${encode(apiKey)}"
                val json = fetchJson(url)
                val items = json.optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        val videoId = item.optJSONObject("id")?.optString("videoId").orEmpty()
                        val snippet = item.optJSONObject("snippet") ?: continue
                        if (videoId.isBlank()) continue
                        add(
                            DesktopTrack(
                                id = videoId,
                                title = decodeHtml(snippet.optString("title", "Untitled")),
                                artist = decodeHtml(snippet.optString("channelTitle", "YouTube")),
                                source = "YouTube",
                                url = "https://www.youtube.com/watch?v=$videoId",
                            )
                        )
                    }
                }
            }
        }

    suspend fun searchPlaylists(query: String, apiKey: String): Result<List<DesktopPlaylist>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add a YouTube API key in Settings or via GitHub Secrets." }
                val encoded = encode(query)
                val url = "$baseUrl/search?part=snippet&type=playlist&maxResults=20&q=$encoded&key=${encode(apiKey)}"
                val json = fetchJson(url)
                val items = json.optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val item = items.getJSONObject(i)
                        val playlistId = item.optJSONObject("id")?.optString("playlistId").orEmpty()
                        val snippet = item.optJSONObject("snippet") ?: continue
                        if (playlistId.isBlank()) continue
                        val thumbs = snippet.optJSONObject("thumbnails")
                        val thumb = thumbs?.optJSONObject("medium")?.optString("url")
                            ?: thumbs?.optJSONObject("default")?.optString("url")
                            ?: ""
                        add(
                            DesktopPlaylist(
                                id = playlistId,
                                title = decodeHtml(snippet.optString("title", "Untitled Playlist")),
                                channelTitle = decodeHtml(snippet.optString("channelTitle", "YouTube")),
                                description = decodeHtml(snippet.optString("description", "")),
                                thumbnailUrl = thumb,
                            )
                        )
                    }
                }
            }
        }

    suspend fun fetchPlaylistDetails(idOrUrl: String, apiKey: String): Result<DesktopPlaylist> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add a YouTube API key in Settings or via GitHub Secrets." }
                val playlistId = extractPlaylistId(idOrUrl)
                    ?: error("Enter a valid YouTube playlist URL or playlist ID.")
                val url = "$baseUrl/playlists?part=snippet,contentDetails&id=${encode(playlistId)}&key=${encode(apiKey)}"
                val json = fetchJson(url)
                val items = json.optJSONArray("items") ?: JSONArray()
                if (items.length() == 0) error("Playlist not found or it is private.")
                val item = items.getJSONObject(0)
                val snippet = item.optJSONObject("snippet") ?: JSONObject()
                val contentDetails = item.optJSONObject("contentDetails") ?: JSONObject()
                val thumbs = snippet.optJSONObject("thumbnails")
                val thumb = thumbs?.optJSONObject("medium")?.optString("url")
                    ?: thumbs?.optJSONObject("default")?.optString("url")
                    ?: ""
                DesktopPlaylist(
                    id = item.optString("id", playlistId),
                    title = decodeHtml(snippet.optString("title", "YouTube Playlist")),
                    channelTitle = decodeHtml(snippet.optString("channelTitle", "YouTube")),
                    itemCount = contentDetails.optInt("itemCount", 0),
                    description = decodeHtml(snippet.optString("description", "")),
                    thumbnailUrl = thumb,
                )
            }
        }

    suspend fun fetchPlaylistTracks(playlistId: String, apiKey: String): Result<List<DesktopTrack>> =
        withContext(Dispatchers.IO) {
            runCatching {
                require(apiKey.isNotBlank()) { "Add a YouTube API key in Settings or via GitHub Secrets." }
                val url = "$baseUrl/playlistItems?part=snippet&maxResults=50&playlistId=${encode(playlistId)}&key=${encode(apiKey)}"
                val json = fetchJson(url)
                val items = json.optJSONArray("items") ?: JSONArray()
                buildList {
                    for (i in 0 until items.length()) {
                        val snippet = items.getJSONObject(i).optJSONObject("snippet") ?: continue
                        val videoId = snippet.optJSONObject("resourceId")?.optString("videoId").orEmpty()
                        val title = decodeHtml(snippet.optString("title", ""))
                        if (videoId.isBlank() || title == "Deleted video" || title == "Private video") continue
                        val artist = decodeHtml(
                            snippet.optString("videoOwnerChannelTitle")
                                .ifBlank { snippet.optString("channelTitle", "YouTube") }
                        )
                        add(
                            DesktopTrack(
                                id = videoId,
                                title = title.ifBlank { "Untitled" },
                                artist = artist,
                                source = "YouTube Playlist",
                                url = "https://www.youtube.com/watch?v=$videoId&list=$playlistId",
                            )
                        )
                    }
                }
            }
        }

    private fun fetchJson(url: String): JSONObject {
        val request = Request.Builder()
            .url(url)
            .header("User-Agent", "SoundPulseDesktop/${DesktopConfig.appVersion}")
            .build()
        DesktopHttp.client.newCall(request).execute().use { response ->
            val body = response.body?.string().orEmpty()
            if (!response.isSuccessful) {
                val apiError = runCatching {
                    JSONObject(body).optJSONObject("error")?.optString("message").orEmpty()
                }.getOrDefault("")
                error(apiError.ifBlank { "YouTube API request failed (HTTP ${response.code})." })
            }
            return JSONObject(body)
        }
    }

    private fun encode(value: String): String =
        URLEncoder.encode(value.trim(), StandardCharsets.UTF_8.toString())

    private fun decodeHtml(raw: String): String {
        return raw
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
    }
}

class DesktopLyricsRepository {
    suspend fun searchLyrics(trackQuery: String, artistQuery: String = ""): Result<DesktopLyricsResult?> =
        withContext(Dispatchers.IO) {
            runCatching {
                val q = listOf(trackQuery.trim(), artistQuery.trim()).filter { it.isNotEmpty() }.joinToString(" ")
                require(q.isNotBlank()) { "Enter a song title to search lyrics." }
                val encoded = URLEncoder.encode(q, StandardCharsets.UTF_8.toString())
                val request = Request.Builder()
                    .url("https://lrclib.net/api/search?q=$encoded")
                    .header("User-Agent", "SoundPulseDesktop/${DesktopConfig.appVersion} (https://github.com)")
                    .build()
                DesktopHttp.client.newCall(request).execute().use { response ->
                    val body = response.body?.string().orEmpty()
                    if (!response.isSuccessful) error("LRCLIB returned HTTP ${response.code}.")
                    val array = JSONArray(body)
                    if (array.length() == 0) return@use null

                    var best: JSONObject = array.getJSONObject(0)
                    for (i in 0 until array.length()) {
                        val candidate = array.getJSONObject(i)
                        if (candidate.optString("syncedLyrics").isNotBlank()) {
                            best = candidate
                            break
                        }
                    }

                    val syncedRaw = best.optString("syncedLyrics", "")
                    val plainRaw = best.optString("plainLyrics", "")
                    DesktopLyricsResult(
                        trackName = best.optString("trackName", trackQuery),
                        artistName = best.optString("artistName", artistQuery),
                        syncedLines = parseLrc(syncedRaw),
                        plainLyrics = plainRaw.ifBlank { syncedRaw },
                    )
                }
            }
        }

    private fun parseLrc(raw: String): List<DesktopLyricLine> {
        if (raw.isBlank()) return emptyList()
        val lineRegex = Regex("^\\[(\\d{1,2}):(\\d{2})(?:[.:](\\d{1,3}))?]\\s*(.*)$")
        return raw.lineSequence()
            .mapNotNull { line ->
                val match = lineRegex.find(line.trim()) ?: return@mapNotNull null
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fraction = match.groupValues[3]
                val millis = when (fraction.length) {
                    1 -> (fraction.toLongOrNull() ?: 0L) * 100L
                    2 -> (fraction.toLongOrNull() ?: 0L) * 10L
                    3 -> fraction.toLongOrNull() ?: 0L
                    else -> 0L
                }
                val text = match.groupValues[4].trim()
                if (text.isEmpty()) null
                else DesktopLyricLine(timestampMs = minutes * 60_000L + seconds * 1_000L + millis, text = text)
            }
            .sortedBy { it.timestampMs }
            .toList()
    }
}

class DesktopLocalLibrary {
    private val supportedExtensions = setOf("mp3", "wav", "flac", "m4a", "ogg", "aac", "opus")

    suspend fun scanFolder(folderPath: String): List<DesktopTrack> = withContext(Dispatchers.IO) {
        if (folderPath.isBlank()) return@withContext emptyList()
        val root = File(folderPath)
        if (!root.isDirectory) return@withContext emptyList()

        root.walkTopDown()
            .maxDepth(5)
            .filter { it.isFile && it.extension.lowercase() in supportedExtensions }
            .take(1_000)
            .map { file ->
                val baseName = file.nameWithoutExtension
                val parts = baseName.split(" - ", limit = 2)
                val artist = if (parts.size == 2 && parts[0].isNotBlank()) {
                    parts[0].trim()
                } else {
                    file.parentFile?.name?.takeIf { it.isNotBlank() && it != root.name } ?: "Unknown Artist"
                }
                val title = if (parts.size == 2 && parts[1].isNotBlank()) {
                    parts[1].trim()
                } else {
                    baseName.trim()
                }
                DesktopTrack(
                    id = file.absolutePath,
                    title = title,
                    artist = artist,
                    album = file.parentFile?.name.orEmpty(),
                    source = file.extension.uppercase(),
                    file = file,
                    isLocal = true,
                )
            }
            .sortedWith(compareBy({ it.artist.lowercase() }, { it.title.lowercase() }))
            .toList()
    }

    fun loadSavedPlaylists(): List<DesktopPlaylist> {
        val file = DesktopConfig.playlistsFile
        if (!file.exists()) return emptyList()
        return runCatching {
            val array = JSONArray(file.readText(StandardCharsets.UTF_8))
            buildList {
                for (i in 0 until array.length()) {
                    val obj = array.getJSONObject(i)
                    val id = obj.optString("id").trim()
                    if (id.isEmpty()) continue
                    add(
                        DesktopPlaylist(
                            id = id,
                            title = obj.optString("title", "YouTube Playlist"),
                            channelTitle = obj.optString("channelTitle", "YouTube"),
                            itemCount = obj.optInt("itemCount", 0),
                            description = obj.optString("description", ""),
                            thumbnailUrl = obj.optString("thumbnailUrl", ""),
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    fun savePlaylists(playlists: List<DesktopPlaylist>) {
        val array = JSONArray()
        playlists.forEach { playlist ->
            array.put(
                JSONObject().apply {
                    put("id", playlist.id)
                    put("title", playlist.title)
                    put("channelTitle", playlist.channelTitle)
                    put("itemCount", playlist.itemCount)
                    put("description", playlist.description)
                    put("thumbnailUrl", playlist.thumbnailUrl)
                }
            )
        }
        DesktopConfig.playlistsFile.parentFile?.mkdirs()
        DesktopConfig.playlistsFile.writeText(array.toString(2), StandardCharsets.UTF_8)
    }
}

object SystemLauncher {
    fun openTrack(track: DesktopTrack): Result<Unit> = runCatching {
        val file = track.file
        if (file != null && file.exists()) {
            check(Desktop.isDesktopSupported()) { "Desktop file launcher is not available." }
            Desktop.getDesktop().open(file)
            return@runCatching
        }
        val url = track.url ?: error("No file or URL available for this track.")
        openUrl(url).getOrThrow()
    }

    fun openUrl(url: String): Result<Unit> = runCatching {
        val uri = URI(url)
        val scheme = uri.scheme?.lowercase()
        require(scheme == "https" || scheme == "http") { "Unsupported URL scheme." }
        check(Desktop.isDesktopSupported()) { "Desktop browser launcher is not available." }
        Desktop.getDesktop().browse(uri)
    }
}
