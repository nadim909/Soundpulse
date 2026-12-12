package com.example.data.local

import android.content.Context
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.RawResourceDataSource
import com.example.R
import com.example.model.Track

@OptIn(UnstableApi::class)
object BuiltInCatalog {
    fun builtInTracks(context: Context): List<Track> {
        val pkg = context.packageName
        return listOf(
            Track(
                id = "builtin_midnight_pulse",
                title = "Midnight Pulse",
                artist = "SoundPulse Studio",
                album = "Studio Originals",
                genre = "Ambient Synth",
                mood = "Chill",
                durationSec = 24,
                streamUrl = "",
                coverKey = "midnight_synth",
                bpm = 96,
                sampleRateKhz = 44.1,
                hiResAvailable = false,
                localImportedUri = RawResourceDataSource.buildRawResourceUri(R.raw.builtin_midnight_pulse).toString(),
                albumArtUri = "android.resource://$pkg/${R.drawable.img_cover_midnight_synth}",
                folderPath = "Built-in Songs",
                dateAddedSec = 2L
            ),
            Track(
                id = "builtin_velvet_horizon",
                title = "Velvet Horizon",
                artist = "SoundPulse Studio",
                album = "Studio Originals",
                genre = "Lo-Fi Acoustic",
                mood = "Dreamy",
                durationSec = 24,
                streamUrl = "",
                coverKey = "velvet_echoes",
                bpm = 88,
                sampleRateKhz = 44.1,
                hiResAvailable = false,
                localImportedUri = RawResourceDataSource.buildRawResourceUri(R.raw.builtin_velvet_horizon).toString(),
                albumArtUri = "android.resource://$pkg/${R.drawable.img_cover_velvet_echoes}",
                folderPath = "Built-in Songs",
                dateAddedSec = 1L
            )
        )
    }
}
