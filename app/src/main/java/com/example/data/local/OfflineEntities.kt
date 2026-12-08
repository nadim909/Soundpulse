package com.example.data.local

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "offline_tracks")
data class OfflineTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val album: String,
    val genre: String,
    val coverKey: String,
    val durationSec: Int,
    val localFilePath: String,
    val fileSizeBytes: Long,
    val qualityLabel: String,
    val downloadedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "offline_playlists")
data class OfflinePlaylistEntity(
    @PrimaryKey val playlistId: String,
    val offlineEnabled: Boolean,
    val lastSyncedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_playlists")
data class LocalPlaylistEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val coverKey: String,
    val trackIdsJson: String,
    val offlineSaved: Boolean,
    val createdAtEpochMs: Long = System.currentTimeMillis(),
    val updatedAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_liked_tracks")
data class LocalLikedTrackEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val genre: String,
    val createdAtEpochMs: Long = System.currentTimeMillis()
)

@Entity(tableName = "local_history")
data class LocalHistoryEntity(
    @PrimaryKey val trackId: String,
    val title: String,
    val artist: String,
    val genre: String,
    val playCount: Long,
    val lastPlayedAtEpochMs: Long = System.currentTimeMillis()
)
