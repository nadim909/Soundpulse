package com.soundpulse.desktop

import java.io.File

enum class DesktopTab(val label: String) {
    HOME("Library"),
    ARTISTS("Artists"),
    SEARCH("Search"),
    PLAYLISTS("Playlists"),
    LYRICS("Lyrics"),
    SETTINGS("Settings"),
}

enum class SearchMode(val label: String) {
    SONGS("Songs"),
    PLAYLISTS("Playlists"),
}

data class DesktopTrack(
    val id: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val source: String,
    val url: String? = null,
    val file: File? = null,
    val isLocal: Boolean = file != null,
)

data class ArtistGroup(
    val name: String,
    val tracks: List<DesktopTrack>,
)

data class DesktopPlaylist(
    val id: String,
    val title: String,
    val channelTitle: String,
    val itemCount: Int = 0,
    val description: String = "",
    val thumbnailUrl: String = "",
) {
    val youtubeUrl: String
        get() = "https://www.youtube.com/playlist?list=$id"
}

data class DesktopLyricLine(
    val timestampMs: Long,
    val text: String,
) {
    val formattedTime: String
        get() {
            val totalSeconds = (timestampMs / 1000L).coerceAtLeast(0L)
            val minutes = totalSeconds / 60L
            val seconds = totalSeconds % 60L
            return "%02d:%02d".format(minutes, seconds)
        }
}

data class DesktopLyricsResult(
    val trackName: String,
    val artistName: String,
    val syncedLines: List<DesktopLyricLine>,
    val plainLyrics: String,
    val source: String = "LRCLIB",
)
