package com.example.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StreamQuality(
    val label: String,
    val bitrateKbps: Int,
    val maxBitrateBps: Int,
    val codecSummary: String
) {
    LOW("Data Saver", 96, 96_000, "96 kbps · AAC-LC"),
    NORMAL("Standard", 160, 160_000, "160 kbps · AAC"),
    HIGH("High Quality", 256, 256_000, "256 kbps · AAC-HD"),
    HIFI("Studio Hi-Fi", 320, Int.MAX_VALUE, "320+ kbps · Lossless Priority");

    companion object {
        fun fromRaw(raw: String?): StreamQuality =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

enum class DownloadQuality(
    val label: String,
    val bitrateKbps: Int,
    val summary: String
) {
    NORMAL("Standard", 160, "160 kbps · Compact"),
    HIGH("High Quality", 256, "256 kbps · Balanced"),
    HIFI("Studio Hi-Fi", 320, "320 kbps · Archival");

    companion object {
        fun fromRaw(raw: String?): DownloadQuality =
            entries.firstOrNull { it.name == raw } ?: HIGH
    }
}

enum class EqualizerPreset(
    val label: String,
    val summary: String,
    val bandOffsetsMb: List<Int>,
    val bassBoostStrength: Int,
    val virtualizerStrength: Int = 180
) {
    FLAT("Flat Reference", "Uncolored studio master", listOf(0, 0, 0, 0, 0), 0, 0),
    BASS_BOOST("Deep Bass", "Warm sub-bass punch", listOf(450, 300, 0, 100, 200), 650, 250),
    VOCAL("Vocal Clarity", "Crisp mids & presence", listOf(-150, 100, 350, 300, 100), 150, 180),
    STUDIO_HIFI("Studio Hi-Fi", "Sparkling highs & depth", listOf(200, 100, 50, 250, 350), 300, 260),
    LATE_NIGHT("Late Night", "Balanced low-volume warmth", listOf(250, 150, 100, 150, 200), 250, 120),
    CUSTOM("Custom Tune", "Hand-tuned 5-band curve", listOf(0, 0, 0, 0, 0), 0, 0);

    companion object {
        fun fromRaw(raw: String?): EqualizerPreset =
            entries.firstOrNull { it.name == raw } ?: STUDIO_HIFI
    }
}

data class EqualizerState(
    val enabled: Boolean = true,
    val preset: EqualizerPreset = EqualizerPreset.STUDIO_HIFI,
    val bandLevelsMb: List<Int> = EqualizerPreset.STUDIO_HIFI.bandOffsetsMb,
    val bandFreqLabels: List<String> = listOf("60Hz", "230Hz", "910Hz", "3.6kHz", "14kHz"),
    val minLevelMb: Int = -1500,
    val maxLevelMb: Int = 1500,
    val bassBoostStrength: Int = EqualizerPreset.STUDIO_HIFI.bassBoostStrength,
    val virtualizerStrength: Int = EqualizerPreset.STUDIO_HIFI.virtualizerStrength
)

enum class RepeatModeOption(val label: String) {
    OFF("Off"),
    ALL("Repeat All"),
    ONE("Repeat One")
}

enum class TrackSortOption(val label: String, val bnLabel: String) {
    RECENTLY_ADDED("Recently Added", "সাম্প্রতিক"),
    TITLE_AZ("Title (A–Z)", "নাম (A–Z)"),
    ARTIST_AZ("Artist (A–Z)", "শিল্পী (A–Z)"),
    DURATION_DESC("Longest First", "বেশি সময়"),
    DURATION_ASC("Shortest First", "কম সময়")
}

enum class AppLanguage(val label: String, val nativeLabel: String, val subtitle: String) {
    ENGLISH("English", "English", "Clean international interface"),
    BANGLA("Bangla", "বাংলা", "সম্পূর্ণ বাংলা ইন্টারফেস"),
    SYSTEM("System Default", "System", "Follow device language")
}

data class SleepTimerState(
    val isActive: Boolean = false,
    val remainingMs: Long = 0L,
    val stopAfterCurrentTrack: Boolean = false,
    val totalMinutes: Int = 0
)

data class Track(
    val id: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val mood: String,
    val durationSec: Int,
    val streamUrl: String,
    val coverKey: String,
    val bpm: Int = 118,
    val sampleRateKhz: Double = 48.0,
    val hiResAvailable: Boolean = false,
    val localImportedUri: String? = null,
    val albumArtUri: String? = null,
    val youtubeVideoId: String? = null,
    val folderPath: String = "",
    val dateAddedSec: Long = 0L
) {
    val isYouTubeStream: Boolean
        get() = !youtubeVideoId.isNullOrBlank()

    val isBuiltIn: Boolean
        get() = id.startsWith("builtin_")

    val isPhoneMediaStoreTrack: Boolean
        get() = id.startsWith("device_ms_") && !localImportedUri.isNullOrBlank()

    val isImportedLocalTrack: Boolean
        get() = id.startsWith("local_")

    companion object {
        fun fromSavedYouTubeMetadata(
            trackId: String,
            title: String,
            artist: String,
            genre: String
        ): Track? {
            if (!trackId.startsWith("yt_")) return null
            val videoId = trackId.removePrefix("yt_").trim()
            if (videoId.isEmpty()) return null
            return Track(
                id = trackId,
                title = title.ifBlank { "YouTube Track" },
                artist = artist.ifBlank { "YouTube Music" },
                album = "YouTube",
                genre = genre.ifBlank { "YouTube" },
                mood = "Embedded Stream",
                durationSec = 180,
                streamUrl = "",
                coverKey = "midnight_synth",
                albumArtUri = "https://i.ytimg.com/vi/$videoId/hqdefault.jpg",
                youtubeVideoId = videoId
            )
        }
    }
}

@DrawableRes
fun coverDrawableForKey(coverKey: String): Int = when (coverKey) {
    "midnight_synth" -> R.drawable.img_cover_midnight_synth
    "velvet_echoes" -> R.drawable.img_cover_velvet_echoes
    "cyber_drift" -> R.drawable.img_cover_cyber_drift
    "ambient_horizon" -> R.drawable.img_cover_ambient_horizon
    else -> R.drawable.img_cover_midnight_synth
}

// --- Firestore Synced Models (No `is`-prefixed Booleans, @DocumentId excluded on writes) ---

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Listener",
    val email: String? = null,
    val photoUrl: String? = null,
    val streamingQualityWifi: String = StreamQuality.HIFI.name,
    val streamingQualityCellular: String = StreamQuality.NORMAL.name,
    val downloadQuality: String = DownloadQuality.HIGH.name,
    val downloadOverWifiOnly: Boolean = true,
    val equalizerPreset: String = EqualizerPreset.STUDIO_HIFI.name,
    val gaplessPlayback: Boolean = true,
    val darkThemeEnabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SyncedPlaylist(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val description: String = "",
    val coverKey: String = "midnight_synth",
    val trackIds: List<String> = emptyList(),
    val offlineSaved: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LikedTrack(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val genre: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ListeningHistoryEntry(
    @DocumentId val id: String = "",
    val userId: String = "",
    val trackId: String = "",
    val title: String = "",
    val artist: String = "",
    val genre: String = "",
    val playCount: Long = 1L,
    @ServerTimestamp val lastPlayedAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class YouTubePlaylistSummary(
    val playlistId: String,
    val title: String,
    val channelTitle: String,
    val thumbnailUrl: String,
    val itemCount: Int = 0
)
