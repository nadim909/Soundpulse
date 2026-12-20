package com.example.data.remote

import android.util.Log
import com.example.model.RecognizedSongMatch
import com.example.model.Track
import com.example.model.TrackLyricsResult
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "SongRecognitionRepo"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class SongRecognitionRepository(
    private val lyricsRepo: LyricsRepository
) {

    private val recognitionSchema = Schema.obj(
        properties = mapOf(
            "found" to Schema.boolean(description = "True if a real song could be identified from the audio clip"),
            "title" to Schema.string(description = "Identified song title, or empty if unknown"),
            "artist" to Schema.string(description = "Primary artist name, or empty if unknown"),
            "album" to Schema.string(description = "Album name if known, else empty"),
            "lyricSnippet" to Schema.string(description = "Any clear lyric words heard in the audio clip"),
            "confidence" to Schema.enumeration(
                values = listOf("high", "medium", "low", "none"),
                description = "Confidence level of song match"
            ),
            "reason" to Schema.string(description = "Short explanation if song could not be identified")
        )
    )

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = recognitionSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW)
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL)
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary recognizer timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary recognizer hit transient failure; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun identifySongAndFetchLyrics(audioBytes: ByteArray): RecognizedSongMatch {
        val prompt = content {
            inlineData(audioBytes, "audio/mp4")
            text(
                """
                Listen carefully to this short microphone recording of a song playing nearby (or someone singing/humming lyrics).
                1. Identify the exact song title, artist, and album if you recognize the melody, vocals, or lyrics.
                2. Transcribe any clear lyric phrase heard into lyricSnippet (in the original language).
                3. If the audio is mostly silence, background noise, or too unclear to identify, set found=false and give a short helpful reason.
                Never guess a random unrelated song.
                """.trimIndent()
            )
        }

        val rawJson = runWithFallback { model ->
            val buffer = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Song recognition returned an empty response.")
        }

        val json = JSONObject(rawJson)
        val found = json.optBoolean("found", false)
        var title = json.optString("title").trim()
        var artist = json.optString("artist").trim()
        val album = json.optString("album").trim().takeIf { it.isNotEmpty() }
        val lyricSnippet = json.optString("lyricSnippet").trim()
        val confidence = json.optString("confidence", if (found) "medium" else "none").trim()
        val reason = json.optString("reason").trim()

        if ((!found || title.isBlank()) && lyricSnippet.isBlank()) {
            val friendly = reason.ifBlank {
                "Could not identify the song clearly. Hold your phone closer to the speaker and try again."
            }
            throw NoSuchElementException(friendly)
        }

        // Immediately look up real synced LRC lyrics via LRCLIB / Lyrics.ovh
        val syntheticTrack = Track(
            id = "shazam_${(title + artist + lyricSnippet).hashCode()}",
            title = title.ifBlank { lyricSnippet.take(36) },
            artist = artist,
            album = album.orEmpty(),
            genre = "",
            mood = "",
            durationSec = 210,
            streamUrl = "",
            coverKey = ""
        )

        val lyricsResult: TrackLyricsResult? = fetchBestLyrics(
            syntheticTrack = syntheticTrack,
            title = title,
            artist = artist,
            lyricSnippet = lyricSnippet
        )

        if (title.isBlank() && lyricsResult != null) {
            title = lyricsResult.identifiedTitle
            artist = lyricsResult.identifiedArtist
        }

        if (title.isBlank()) {
            throw NoSuchElementException(
                if (lyricSnippet.isNotBlank()) "Heard \"$lyricSnippet\", but no matching song was found."
                else "Could not recognize the song. Please try again."
            )
        }

        return RecognizedSongMatch(
            title = title,
            artist = artist.ifBlank { lyricsResult?.identifiedArtist.orEmpty().ifBlank { "Unknown Artist" } },
            album = album ?: lyricsResult?.identifiedAlbum,
            lyricSnippet = lyricSnippet,
            confidence = confidence,
            lyrics = lyricsResult
        )
    }

    private suspend fun fetchBestLyrics(
        syntheticTrack: Track,
        title: String,
        artist: String,
        lyricSnippet: String
    ): TrackLyricsResult? {
        if (title.isNotBlank()) {
            lyricsRepo.getLyricsForTrack(syntheticTrack, forceRefresh = true)
                .getOrNull()
                ?.let { return it }
            val query = listOf(artist, title).filter { it.isNotBlank() }.joinToString(" ")
            if (query.isNotBlank()) {
                lyricsRepo.identifyAndSearchLyrics(syntheticTrack, query)
                    .getOrNull()
                    ?.let { return it }
            }
            lyricsRepo.identifyAndSearchLyrics(syntheticTrack, title)
                .getOrNull()
                ?.let { return it }
        }
        if (lyricSnippet.isNotBlank()) {
            lyricsRepo.identifyAndSearchLyrics(syntheticTrack, lyricSnippet)
                .getOrNull()
                ?.let { return it }
        }
        return null
    }

    suspend fun lookupLyricsByQuery(rawQuery: String): RecognizedSongMatch {
        val query = rawQuery.trim()
        if (query.isBlank()) {
            throw NoSuchElementException("Enter a song title or lyric phrase first.")
        }
        val syntheticTrack = Track(
            id = "lookup_${query.hashCode()}",
            title = query,
            artist = "",
            album = "",
            genre = "",
            mood = "",
            durationSec = 210,
            streamUrl = "",
            coverKey = ""
        )
        val lyricsResult = lyricsRepo.identifyAndSearchLyrics(syntheticTrack, query).getOrNull()
        val resolvedTitle = lyricsResult?.identifiedTitle?.takeIf { it.isNotBlank() } ?: query
        val resolvedArtist = lyricsResult?.identifiedArtist?.takeIf { it.isNotBlank() } ?: "Search Result"
        return RecognizedSongMatch(
            title = resolvedTitle,
            artist = resolvedArtist,
            album = lyricsResult?.identifiedAlbum,
            lyricSnippet = if (lyricsResult != null) "" else query,
            confidence = if (lyricsResult != null) "high" else "medium",
            lyrics = lyricsResult
        )
    }
}
