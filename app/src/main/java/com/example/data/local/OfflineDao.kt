package com.example.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface OfflineDao {
    @Query("SELECT * FROM offline_tracks ORDER BY downloadedAtEpochMs DESC")
    fun observeOfflineTracks(): Flow<List<OfflineTrackEntity>>

    @Query("SELECT * FROM offline_tracks WHERE trackId = :trackId LIMIT 1")
    suspend fun getOfflineTrack(trackId: String): OfflineTrackEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflineTrack(entity: OfflineTrackEntity)

    @Query("DELETE FROM offline_tracks WHERE trackId = :trackId")
    suspend fun deleteOfflineTrack(trackId: String)

    @Query("DELETE FROM offline_tracks")
    suspend fun clearAllOfflineTracks()

    @Query("SELECT * FROM offline_playlists")
    fun observeOfflinePlaylists(): Flow<List<OfflinePlaylistEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertOfflinePlaylist(entity: OfflinePlaylistEntity)

    @Query("DELETE FROM offline_playlists WHERE playlistId = :playlistId")
    suspend fun deleteOfflinePlaylist(playlistId: String)

    // --- Local Guest Library (used when not signed into Google) ---

    @Query("SELECT * FROM local_playlists ORDER BY updatedAtEpochMs DESC")
    fun observeLocalPlaylists(): Flow<List<LocalPlaylistEntity>>

    @Query("SELECT * FROM local_playlists WHERE id = :playlistId LIMIT 1")
    suspend fun getLocalPlaylist(playlistId: String): LocalPlaylistEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalPlaylist(entity: LocalPlaylistEntity)

    @Query("DELETE FROM local_playlists WHERE id = :playlistId")
    suspend fun deleteLocalPlaylist(playlistId: String)

    @Query("SELECT * FROM local_liked_tracks ORDER BY createdAtEpochMs DESC")
    fun observeLocalLikedTracks(): Flow<List<LocalLikedTrackEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalLikedTrack(entity: LocalLikedTrackEntity)

    @Query("DELETE FROM local_liked_tracks WHERE trackId = :trackId")
    suspend fun deleteLocalLikedTrack(trackId: String)

    @Query("SELECT * FROM local_history ORDER BY lastPlayedAtEpochMs DESC")
    fun observeLocalHistory(): Flow<List<LocalHistoryEntity>>

    @Query("SELECT * FROM local_history WHERE trackId = :trackId LIMIT 1")
    suspend fun getLocalHistoryEntry(trackId: String): LocalHistoryEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalHistoryEntry(entity: LocalHistoryEntity)
}
