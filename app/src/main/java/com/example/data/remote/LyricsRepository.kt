package com.example.data.remote

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.util.Log
import com.example.model.LrcParser
import com.example.model.LyricsCandidate
import com.example.model.Track
import com.example.model.TrackLyricsResult
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.URLEncoder
import java.util.concurrent.TimeUnit
import kotlin.math.abs

class LyricsRepository(context: Context) {
    private val appContext = context.applicationContext
    private val cacheDir = File(appContext.filesDir, "lyrics_cache").apply { mkdirs() }

    private val httpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    suspend fun getLyricsForTrack(
        track: Track,
        forceRefresh: Boolean = false
    ): Result<TrackLyricsResult> = withContext(Dispatchers.IO) {
        try {
            val cached = loadFromCache(track.id)
            if (!forceRefresh && cached != null) {
                return@withContext Result.success(cached)
            }
            val existingOffset = cached?.offsetMs ?: 0L

            val identified = extractCleanIdentity(track)
            val candidates = mutableListOf<LyricsCandidate>()

            // 1. Direct LRCLIB lookup if artist + title are known
            if (identified.cleanArtist.isNotBlank() && identified.cleanTitle.isNotBlank()) {
                fetchLrcLibExact(
                    artist = identified.cleanArtist,
                    title = identified.cleanTitle,
                    durationSec = identified.durationSec
                )?.let { candidates.add(it) }
            }

            // 2. Search LRCLIB with artist + title, then title-only fallback
            val combinedQuery = listOf(identified.cleanArtist, identified.cleanTitle)
                .filter { it.isNotBlank() }
                .joinToString(" ")
            if (combinedQuery.isNotBlank()) {
                candidates.addAll(searchLrcLib(combinedQuery))
            }
            if (candidates.none { it.hasSyncedLyrics } && identified.cleanTitle.isNotBlank()) {
                candidates.addAll(searchLrcLib(identified.cleanTitle))
            }

            val ranked = rankCandidates(
                candidates = candidates.distinctBy { it.id },
                targetTitle = identified.cleanTitle,
                targetArtist = identified.cleanArtist,
                targetDurationSec = identified.durationSec
            )
            val best = ranked.firstOrNull()

            if (best != null) {
                val result = buildResultFromCandidate(
                    track = track,
                    candidate = best,
                    allCandidates = ranked,
                    offsetMs = existingOffset,
                    source = "LRCLIB"
                )
                if (result.lines.isNotEmpty()) {
                    saveToCache(result)
                    return@withContext Result.success(result)
                }
            }

            // 3. Fallback plain lyrics via lyrics.ovh if LRCLIB had no match
            if (identified.cleanArtist.isNotBlank() && identified.cleanTitle.isNotBlank()) {
                val plain = fetchLyricsOvhPlain(identified.cleanArtist, identified.cleanTitle)
                if (!plain.isNullOrBlank()) {
                    val lines = LrcParser.buildEstimatedTimedLines(plain, identified.durationSec)
                    if (lines.isNotEmpty()) {
                        val fallbackResult = TrackLyricsResult(
                            trackId = track.id,
                            identifiedTitle = identified.cleanTitle,
                            identifiedArtist = identified.cleanArtist,
                            identifiedAlbum = track.album.takeIf { it.isNotBlank() },
                            durationSec = identified.durationSec,
                            isSynced = false,
                            lines = lines,
                            source = "Lyrics.ovh (Auto-Timed)",
                            offsetMs = 0L
                        )
                        saveToCache(fallbackResult)
                        return@withContext Result.success(fallbackResult)
                    }
                }
            }

            Result.failure(NoSuchElementException("No lyrics matched \"${identified.suggestedQuery}\""))
        } catch (ce: CancellationException) {
            throw ce
        } catch (e: Exception) {
            Log.w(TAG, "Lyrics lookup failed for ${track.title}", e)
            Result.failure(e)
        }
    }

    suspend fun identifyAndSearchLyrics(track: Track, query: String): Result<TrackLyricsResult> =
        withContext(Dispatchers.IO) {
            try {
                val cleanQuery = query.trim()
                if (cleanQuery.isBlank()) {
                    return@withContext Result.failure(IllegalArgumentException("Enter song name or a lyric line"))
                }
                val candidates = rankCandidates(
                    candidates = searchLrcLib(cleanQuery),
                    targetTitle = cleanQuery,
                    targetArtist = "",
                    targetDurationSec = track.durationSec
                )
                val best = candidates.firstOrNull()
                    ?: return@withContext Result.failure(NoSuchElementException("No songs or lyrics matched \"$cleanQuery\""))

                val existingOffset = loadFromCache(track.id)?.offsetMs ?: 0L
                val result = buildResultFromCandidate(
                    track = track,
                    candidate = best,
                    allCandidates = candidates,
                    offsetMs = existingOffset,
                    source = "LRCLIB Identified"
                )
                saveToCache(result)
                Result.success(result)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: Exception) {
                Log.w(TAG, "Manual lyrics search failed", e)
                Result.failure(e)
            }
        }

    suspend fun applyCandidateForTrack(
        track: Track,
        candidate: LyricsCandidate,
        allCandidates: List<LyricsCandidate>
    ): TrackLyricsResult = withContext(Dispatchers.IO) {
        val existingOffset = loadFromCache(track.id)?.offsetMs ?: 0L
        val result = buildResultFromCandidate(
            track = track,
            candidate = candidate,
            allCandidates = allCandidates,
            offsetMs = existingOffset,
            source = "LRCLIB Identified"
        )
        saveToCache(result)
        result
    }

    suspend fun updateOffsetForTrack(trackId: String, offsetMs: Long): TrackLyricsResult? =
        withContext(Dispatchers.IO) {
            val cached = loadFromCache(trackId) ?: return@withContext null
            val updated = cached.copy(offsetMs = offsetMs.coerceIn(-15_000L, 15_000L))
            saveToCache(updated)
            updated
        }

    fun buildSuggestedQuery(track: Track): String = extractCleanIdentity(track).suggestedQuery

    private data class CleanSongIdentity(
        val cleanTitle: String,
        val cleanArtist: String,
        val durationSec: Int,
        val suggestedQuery: String
    )

    private fun extractCleanIdentity(track: Track): CleanSongIdentity {
        var rawTitle = track.title
        var rawArtist = track.artist
        var durationSec = track.durationSec

        // Check embedded audio tags if local file has missing/unknown metadata
        if (!track.localImportedUri.isNullOrBlank() &&
            (rawArtist.equals("Unknown Artist", ignoreCase = true) ||
                rawArtist.equals("Device Audio", ignoreCase = true) ||
                rawTitle.startsWith("Unknown", ignoreCase = true))
        ) {
            val retriever = MediaMetadataRetriever()
            try {
                val uri = Uri.parse(track.localImportedUri)
                if (uri.scheme == "file" && uri.path != null) {
                    retriever.setDataSource(uri.path)
                } else {
                    retriever.setDataSource(appContext, uri)
                }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                    ?.trim()?.takeIf { it.isNotBlank() }?.let { rawTitle = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                    ?.trim()?.takeIf { it.isNotBlank() && it != "<unknown>" }?.let { rawArtist = it }
                retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                    ?.toLongOrNull()?.let { ms ->
                        if (ms > 1000L) durationSec = (ms / 1000L).toInt()
                    }
            } catch (_: Exception) {
                // Ignore unreadable metadata tags
            } finally {
                runCatching { retriever.release() }
            }
        }

        // Split "Artist - Title" if artist is generic/unknown
        val isGenericArtist = rawArtist.isBlank() ||
            rawArtist.equals("Unknown Artist", ignoreCase = true) ||
            rawArtist.equals("Device Audio", ignoreCase = true) ||
            rawArtist.equals("YouTube", ignoreCase = true) ||
            rawArtist.equals("<unknown>", ignoreCase = true)

        val dashSplit = when {
            rawTitle.contains(" - ") -> rawTitle.split(" - ", limit = 2)
            rawTitle.contains(" — ") -> rawTitle.split(" — ", limit = 2)
            else -> emptyList()
        }
        if (isGenericArtist && dashSplit.size == 2 && dashSplit[0].isNotBlank() && dashSplit[1].isNotBlank()) {
            rawArtist = dashSplit[0].trim()
            rawTitle = dashSplit[1].trim()
        }

        val cleanTitle = cleanSongText(rawTitle)
        val cleanArtist = if (isGenericArtist && rawArtist == track.artist) "" else cleanArtistText(rawArtist)
        val suggested = listOf(cleanArtist, cleanTitle).filter { it.isNotBlank() }.joinToString(" ").ifBlank { track.title }

        return CleanSongIdentity(
            cleanTitle = cleanTitle,
            cleanArtist = cleanArtist,
            durationSec = durationSec.coerceAtLeast(1),
            suggestedQuery = suggested
        )
    }

    private fun cleanSongText(raw: String): String {
        return raw
            .replace(Regex("""\.(mp3|m4a|wav|flac|ogg|aac|opus)$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\[[^\]]*]"""), " ")
            .replace(
                Regex(
                    """\((?:official\s*(?:music\s*)?(?:video|audio)|lyrics?|hd|hq|nightcore|slowed\s*\+?\s*reverb|sped\s*up|320\s*kbps|remix|audio)[^)]*\)""",
                    RegexOption.IGNORE_CASE
                ),
                " "
            )
            .replace(Regex("""\b(official\s*video|official\s*audio|lyric\s*video|nightcore|320kbps|hd|hq)\b""", RegexOption.IGNORE_CASE), " ")
            .replace("_", " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun cleanArtistText(raw: String): String {
        return raw
            .replace(Regex("""\s*-\s*Topic$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""VEVO$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""\b(ft\.|feat\.|featuring)\b.*$""", RegexOption.IGNORE_CASE), "")
            .replace(Regex("""[,&].*$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun fetchLrcLibExact(artist: String, title: String, durationSec: Int): LyricsCandidate? {
        val url = buildString {
            append("$LRCLIB_BASE/get?artist_name=${encode(artist)}&track_name=${encode(title)}")
            if (durationSec > 10) {
                append("&duration=$durationSec")
            }
        }
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return null
            val body = resp.body?.string() ?: return null
            val obj = runCatching { JSONObject(body) }.getOrNull() ?: return null
            return parseCandidateJson(obj)
        }
    }

    private fun searchLrcLib(query: String): List<LyricsCandidate> {
        val url = "$LRCLIB_BASE/search?q=${encode(query)}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        httpClient.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return emptyList()
            val body = resp.body?.string() ?: return emptyList()
            val arr = runCatching { JSONArray(body) }.getOrNull() ?: return emptyList()
            val list = mutableListOf<LyricsCandidate>()
            for (i in 0 until arr.length()) {
                val obj = arr.optJSONObject(i) ?: continue
                parseCandidateJson(obj)?.let { list.add(it) }
            }
            return list
        }
    }

    private fun parseCandidateJson(obj: JSONObject): LyricsCandidate? {
        val synced = obj.optString("syncedLyrics", "").trim().takeIf { it.isNotEmpty() && it != "null" }
        val plain = obj.optString("plainLyrics", "").trim().takeIf { it.isNotEmpty() && it != "null" }
        if (synced == null && plain == null) return null

            val rawDuration = obj.optDouble("duration", 0.0)
            val safeDuration = if (rawDuration.isFinite()) rawDuration.toInt().coerceAtLeast(0) else 0
            return LyricsCandidate(
            id = obj.optLong("id", obj.optString("trackName").hashCode().toLong()),
            trackName = obj.optString("trackName", "Unknown Track").trim(),
            artistName = obj.optString("artistName", "Unknown Artist").trim(),
            albumName = obj.optString("albumName", "").trim().takeIf { it.isNotEmpty() && it != "null" },
            durationSec = safeDuration,
            hasSyncedLyrics = synced != null,
            syncedLyricsRaw = synced,
            plainLyricsRaw = plain
        )
    }

    private fun rankCandidates(
        candidates: List<LyricsCandidate>,
        targetTitle: String,
        targetArtist: String,
        targetDurationSec: Int
    ): List<LyricsCandidate> {
        val normTitle = normalizeForMatch(targetTitle)
        val normArtist = normalizeForMatch(targetArtist)
        val titleTokens = normTitle.split(" ").filter { it.length > 1 }.toSet()
        val artistTokens = normArtist.split(" ").filter { it.length > 1 }.toSet()

        fun scoreCandidate(c: LyricsCandidate): Int {
            var score = 0
            if (c.hasSyncedLyrics) score += 400

            val cTitle = normalizeForMatch(c.trackName)
            val cArtist = normalizeForMatch(c.artistName)

            if (normTitle.isNotEmpty() && cTitle.isNotEmpty()) {
                score += when {
                    cTitle == normTitle -> 320
                    cTitle.contains(normTitle) || normTitle.contains(cTitle) -> 180
                    else -> {
                        val cTokens = cTitle.split(" ").filter { it.length > 1 }.toSet()
                        val overlap = titleTokens.intersect(cTokens).size
                        (overlap * 45).coerceAtMost(140)
                    }
                }
            }

            if (normArtist.isNotEmpty() && cArtist.isNotEmpty()) {
                score += when {
                    cArtist == normArtist -> 280
                    cArtist.contains(normArtist) || normArtist.contains(cArtist) -> 160
                    else -> {
                        val cTokens = cArtist.split(" ").filter { it.length > 1 }.toSet()
                        val overlap = artistTokens.intersect(cTokens).size
                        (overlap * 50).coerceAtMost(120)
                    }
                }
            }

            if (c.durationSec > 0 && targetDurationSec > 10) {
                val diff = abs(c.durationSec - targetDurationSec)
                score += (140 - diff * 4).coerceAtLeast(-60)
            }

            val noiseWords = listOf("karaoke", "instrumental", "nightcore", "sped up", "slowed")
            if (noiseWords.any { w -> cTitle.contains(w) && !normTitle.contains(w) }) {
                score -= 180
            }
            return score
        }

        return candidates.sortedWith(
            compareByDescending<LyricsCandidate> { scoreCandidate(it) }
                .thenByDescending { it.hasSyncedLyrics }
                .thenBy {
                    if (it.durationSec > 0 && targetDurationSec > 10) {
                        abs(it.durationSec - targetDurationSec)
                    } else {
                        500
                    }
                }
        )
    }

    private fun normalizeForMatch(text: String): String {
        return text.lowercase()
            .replace(Regex("""[^a-z0-9\s]"""), " ")
            .replace(Regex("""\s+"""), " ")
            .trim()
    }

    private fun buildResultFromCandidate(
        track: Track,
        candidate: LyricsCandidate,
        allCandidates: List<LyricsCandidate>,
        offsetMs: Long,
        source: String
    ): TrackLyricsResult {
        val syncedLines = candidate.syncedLyricsRaw?.let { LrcParser.parseSyncedLrc(it) }.orEmpty()
        val isTrueSynced = syncedLines.isNotEmpty()
        val lines = if (isTrueSynced) {
            syncedLines
        } else {
            val effectiveDur = candidate.durationSec.takeIf { it > 10 } ?: track.durationSec
            LrcParser.buildEstimatedTimedLines(candidate.plainLyricsRaw.orEmpty(), effectiveDur)
        }

        return TrackLyricsResult(
            trackId = track.id,
            identifiedTitle = candidate.trackName,
            identifiedArtist = candidate.artistName,
            identifiedAlbum = candidate.albumName,
            durationSec = candidate.durationSec.takeIf { it > 0 } ?: track.durationSec,
            isSynced = isTrueSynced,
            lines = lines,
            source = if (isTrueSynced) "$source · Synced LRC" else "$source · Auto-Timed",
            offsetMs = offsetMs,
            candidates = allCandidates.take(8)
        )
    }

    private fun fetchLyricsOvhPlain(artist: String, title: String): String? {
        val url = "https://api.lyrics.ovh/v1/${encodePath(artist)}/${encodePath(title)}"
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .build()
        return runCatching {
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                val json = JSONObject(resp.body?.string() ?: return@use null)
                json.optString("lyrics", "").trim().takeIf { it.isNotBlank() }
            }
        }.getOrNull()
    }

    private fun cacheFileForTrack(trackId: String): File {
        val safeKey = trackId.replace(Regex("[^A-Za-z0-9._-]"), "_")
        return File(cacheDir, "$safeKey.json")
    }

    private fun saveToCache(result: TrackLyricsResult) {
        runCatching {
            val obj = JSONObject().apply {
                put("trackId", result.trackId)
                put("identifiedTitle", result.identifiedTitle)
                put("identifiedArtist", result.identifiedArtist)
                put("identifiedAlbum", result.identifiedAlbum ?: "")
                put("durationSec", result.durationSec)
                put("isSynced", result.isSynced)
                put("source", result.source)
                put("offsetMs", result.offsetMs)
                put("lines", JSONArray().apply {
                    result.lines.forEach { line ->
                        put(JSONObject().apply {
                            put("t", line.timestampMs)
                            put("l", line.text)
                        })
                    }
                })
                put("candidates", JSONArray().apply {
                    result.candidates.forEach { c ->
                        put(JSONObject().apply {
                            put("id", c.id)
                            put("trackName", c.trackName)
                            put("artistName", c.artistName)
                            put("albumName", c.albumName ?: "")
                            put("durationSec", c.durationSec)
                            put("hasSyncedLyrics", c.hasSyncedLyrics)
                            put("syncedLyricsRaw", c.syncedLyricsRaw ?: "")
                            put("plainLyricsRaw", c.plainLyricsRaw ?: "")
                        })
                    }
                })
            }
            cacheFileForTrack(result.trackId).writeText(obj.toString())
        }
    }

    private fun loadFromCache(trackId: String): TrackLyricsResult? {
        val file = cacheFileForTrack(trackId)
        if (!file.exists()) return null
        return runCatching {
            val obj = JSONObject(file.readText())
            val linesArr = obj.getJSONArray("lines")
            val lines = buildList {
                for (i in 0 until linesArr.length()) {
                    val item = linesArr.getJSONObject(i)
                    add(
                        com.example.model.LyricLine(
                            timestampMs = item.getLong("t"),
                            text = item.getString("l")
                        )
                    )
                }
            }
            if (lines.isEmpty()) return null
            val candArr = obj.optJSONArray("candidates")
            val candidates = buildList {
                if (candArr != null) {
                    for (i in 0 until candArr.length()) {
                        val c = candArr.getJSONObject(i)
                        add(
                            LyricsCandidate(
                                id = c.optLong("id"),
                                trackName = c.optString("trackName"),
                                artistName = c.optString("artistName"),
                                albumName = c.optString("albumName").takeIf { it.isNotBlank() },
                                durationSec = c.optInt("durationSec"),
                                hasSyncedLyrics = c.optBoolean("hasSyncedLyrics"),
                                syncedLyricsRaw = c.optString("syncedLyricsRaw").takeIf { it.isNotBlank() },
                                plainLyricsRaw = c.optString("plainLyricsRaw").takeIf { it.isNotBlank() }
                            )
                        )
                    }
                }
            }
            TrackLyricsResult(
                trackId = obj.getString("trackId"),
                identifiedTitle = obj.getString("identifiedTitle"),
                identifiedArtist = obj.getString("identifiedArtist"),
                identifiedAlbum = obj.optString("identifiedAlbum").takeIf { it.isNotBlank() },
                durationSec = obj.optInt("durationSec", 180),
                isSynced = obj.optBoolean("isSynced", false),
                lines = lines,
                source = obj.optString("source", "Cached"),
                offsetMs = obj.optLong("offsetMs", 0L),
                candidates = candidates
            )
        }.getOrNull()
    }

    private fun encode(value: String): String = URLEncoder.encode(value, "UTF-8")
    private fun encodePath(value: String): String = URLEncoder.encode(value, "UTF-8").replace("+", "%20")

    private companion object {
        const val TAG = "LyricsRepository"
        const val LRCLIB_BASE = "https://lrclib.net/api"
        const val USER_AGENT = "SoundPulse-Android/1.0"
    }
}
