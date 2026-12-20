package com.example.model

data class LyricLine(
    val timestampMs: Long,
    val text: String
)

data class LyricsCandidate(
    val id: Long,
    val trackName: String,
    val artistName: String,
    val albumName: String?,
    val durationSec: Int,
    val hasSyncedLyrics: Boolean,
    val syncedLyricsRaw: String?,
    val plainLyricsRaw: String?
)

data class TrackLyricsResult(
    val trackId: String,
    val identifiedTitle: String,
    val identifiedArtist: String,
    val identifiedAlbum: String?,
    val durationSec: Int,
    val isSynced: Boolean,
    val lines: List<LyricLine>,
    val source: String,
    val offsetMs: Long = 0L,
    val candidates: List<LyricsCandidate> = emptyList()
)

sealed interface LyricsUiState {
    data object Idle : LyricsUiState
    data class Loading(val trackId: String, val queryLabel: String) : LyricsUiState
    data class Loaded(val result: TrackLyricsResult) : LyricsUiState
    data class NotFound(
        val trackId: String,
        val suggestedQuery: String,
        val message: String
    ) : LyricsUiState
}

data class RecognizedSongMatch(
    val title: String,
    val artist: String,
    val album: String? = null,
    val lyricSnippet: String = "",
    val confidence: String = "medium",
    val lyrics: TrackLyricsResult? = null
)

sealed interface SongRecognitionUiState {
    data object Idle : SongRecognitionUiState
    data class Listening(
        val elapsedSec: Int,
        val totalSec: Int,
        val amplitude: Float
    ) : SongRecognitionUiState
    data object Identifying : SongRecognitionUiState
    data class Found(val match: RecognizedSongMatch) : SongRecognitionUiState
    data class Error(val message: String) : SongRecognitionUiState
}

object LrcParser {
    private val TIME_TAG_REGEX = Regex("""\[(\d{1,3}):(\d{2})(?:[.:](\d{1,3}))?]""")
    private val META_TAG_REGEX = Regex("""^\[(ti|ar|al|au|by|offset|length|re|ve):.*]$""", RegexOption.IGNORE_CASE)

    fun parseSyncedLrc(rawLrc: String): List<LyricLine> {
        if (rawLrc.isBlank()) return emptyList()
        val parsed = mutableListOf<LyricLine>()

        rawLrc.lineSequence().forEach { rawLine ->
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty() || META_TAG_REGEX.matches(trimmed)) return@forEach

            val matches = TIME_TAG_REGEX.findAll(trimmed).toList()
            if (matches.isEmpty()) return@forEach

            val lyricText = TIME_TAG_REGEX.replace(trimmed, "").trim()
            val displayLine = lyricText.ifBlank { "♪" }

            matches.forEach { match ->
                val minutes = match.groupValues[1].toLongOrNull() ?: 0L
                val seconds = match.groupValues[2].toLongOrNull() ?: 0L
                val fracRaw = match.groupValues[3]
                val millis = when (fracRaw.length) {
                    0 -> 0L
                    1 -> (fracRaw.toLongOrNull() ?: 0L) * 100L
                    2 -> (fracRaw.toLongOrNull() ?: 0L) * 10L
                    else -> fracRaw.take(3).toLongOrNull() ?: 0L
                }
                val totalMs = (minutes * 60_000L) + (seconds * 1000L) + millis
                parsed.add(LyricLine(timestampMs = totalMs, text = displayLine))
            }
        }

        return parsed.sortedBy { it.timestampMs }
    }

    fun buildEstimatedTimedLines(plainLyrics: String, durationSec: Int): List<LyricLine> {
        val rawLines = plainLyrics.lineSequence()
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toList()
        if (rawLines.isEmpty()) return emptyList()

        val totalMs = (durationSec.coerceAtLeast(30) * 1000L)
        val usableStartMs = 3000L.coerceAtMost(totalMs / 6L)
        val usableSpanMs = (totalMs - usableStartMs - 4000L).coerceAtLeast(rawLines.size * 1500L)
        val stepMs = usableSpanMs / rawLines.size.coerceAtLeast(1)

        return rawLines.mapIndexed { index, text ->
            LyricLine(
                timestampMs = usableStartMs + (index * stepMs),
                text = text
            )
        }
    }

    fun activeLineIndex(lines: List<LyricLine>, positionMs: Long, offsetMs: Long = 0L): Int {
        if (lines.isEmpty()) return -1
        val effectivePos = (positionMs + offsetMs).coerceAtLeast(0L)
        var activeIdx = -1
        for (i in lines.indices) {
            if (lines[i].timestampMs <= effectivePos) {
                activeIdx = i
            } else {
                break
            }
        }
        return activeIdx
    }
}
