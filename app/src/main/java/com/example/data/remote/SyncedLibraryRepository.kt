package com.example.data.remote

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.firebase.isFirebaseInitialized
import com.example.firebase.safeFirebaseAuth
import com.example.model.DownloadQuality
import com.example.model.EqualizerPreset
import com.example.model.LikedTrack
import com.example.model.ListeningHistoryEntry
import com.example.model.StreamQuality
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.example.model.UserProfile
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class SyncedLibraryRepository(
    private val db: FirebaseFirestore?,
    private val auth: FirebaseAuth? = null
) {
    constructor(context: Context) : this(
        db = if (isFirebaseInitialized(context)) {
            runCatching {
                FirebaseFirestore.getInstance(
                    context.applicationContext.getString(R.string.firestore_database_id)
                )
            }.getOrNull()
        } else {
            null
        },
        auth = safeFirebaseAuth(context)
    )

    private fun requireFirestore(): FirebaseFirestore =
        db ?: throw IllegalStateException("Firebase Firestore is unavailable in this build.")

    private fun requireUserId(expectedUid: String): String {
        val uid = auth?.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        check(uid == expectedUid) { "Signed-in user changed; refusing cross-user operation." }
        return uid
    }

    fun observeUserProfile(userId: String): Flow<UserProfile?> = flow {
        val firestore = db
        if (firestore == null) {
            emit(null)
            return@flow
        }
        val uid = requireUserId(userId)
        val path = "users/$uid"
        emitAll(
            firestore.collection("users").document(uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObject(
                        UserProfile::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    fun observePlaylists(userId: String): Flow<List<SyncedPlaylist>> = flow {
        val firestore = db
        if (firestore == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId(userId)
        val path = "users/$uid/playlists"
        emitAll(
            firestore.collection("users").document(uid).collection("playlists")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        SyncedPlaylist::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeLikedTracks(userId: String): Flow<List<LikedTrack>> = flow {
        val firestore = db
        if (firestore == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId(userId)
        val path = "users/$uid/liked_tracks"
        emitAll(
            firestore.collection("users").document(uid).collection("liked_tracks")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LikedTrack::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    fun observeListeningHistory(userId: String): Flow<List<ListeningHistoryEntry>> = flow {
        val firestore = db
        if (firestore == null) {
            emit(emptyList())
            return@flow
        }
        val uid = requireUserId(userId)
        val path = "users/$uid/history"
        emitAll(
            firestore.collection("users").document(uid).collection("history")
                .orderBy("lastPlayedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        ListeningHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureUserProfile(
        userId: String,
        displayName: String,
        email: String?,
        photoUrl: String?
    ): Result<Boolean> {
        val path = "users/$userId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            val docRef = firestore.collection("users").document(uid)
            val existing = docRef.get().await()
            val safeName = displayName.trim().take(100).ifBlank { "SoundPulse Listener" }
            var createdNew = false

            if (!existing.exists()) {
                val payload = mutableMapOf<String, Any>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "streamingQualityWifi" to StreamQuality.HIFI.name,
                    "streamingQualityCellular" to StreamQuality.NORMAL.name,
                    "downloadQuality" to DownloadQuality.HIGH.name,
                    "downloadOverWifiOnly" to true,
                    "equalizerPreset" to EqualizerPreset.STUDIO_HIFI.name,
                    "gaplessPlayback" to true,
                    "darkThemeEnabled" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).apply {
                    email?.trim()?.take(150)?.let { put("email", it) }
                    photoUrl?.trim()?.take(500)?.let { put("photoUrl", it) }
                }
                docRef.set(payload).await()
                createdNew = true
            }
            Result.success(createdNew)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateAudioSettings(
        userId: String,
        wifiQuality: StreamQuality? = null,
        cellularQuality: StreamQuality? = null,
        downloadQuality: DownloadQuality? = null,
        downloadOverWifiOnly: Boolean? = null,
        equalizerPreset: EqualizerPreset? = null,
        gaplessPlayback: Boolean? = null,
        darkThemeEnabled: Boolean? = null
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            val updates = buildMap<String, Any> {
                wifiQuality?.let { put("streamingQualityWifi", it.name) }
                cellularQuality?.let { put("streamingQualityCellular", it.name) }
                downloadQuality?.let { put("downloadQuality", it.name) }
                downloadOverWifiOnly?.let { put("downloadOverWifiOnly", it) }
                equalizerPreset?.let { put("equalizerPreset", it.name) }
                gaplessPlayback?.let { put("gaplessPlayback", it) }
                darkThemeEnabled?.let { put("darkThemeEnabled", it) }
                put("updatedAt", FieldValue.serverTimestamp())
            }
            firestore.collection("users").document(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun createPlaylist(
        userId: String,
        name: String,
        description: String,
        coverKey: String,
        initialTrackIds: List<String> = emptyList()
    ): Result<String> {
        var docPath = "users/$userId/playlists"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Playlist name cannot be empty." }
            val cleanDesc = description.trim().take(240)
            val cleanTracks = initialTrackIds.distinct().take(200)

            val docRef = firestore.collection("users").document(uid).collection("playlists").document()
            docPath = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to cleanName,
                "description" to cleanDesc,
                "coverKey" to coverKey.take(64).ifBlank { "midnight_synth" },
                "trackIds" to cleanTracks,
                "offlineSaved" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updatePlaylistTracks(
        userId: String,
        playlistId: String,
        trackIds: List<String>
    ): Result<Unit> {
        val docPath = "users/$userId/playlists/$playlistId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank()) { "Playlist ID required" }
            val bounded = trackIds.distinct().take(200)
            firestore.collection("users").document(uid).collection("playlists").document(playlistId)
                .update(
                    mapOf(
                        "trackIds" to bounded,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun togglePlaylistOfflineSaved(
        userId: String,
        playlistId: String,
        offlineSaved: Boolean
    ): Result<Unit> {
        val docPath = "users/$userId/playlists/$playlistId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank()) { "Playlist ID required" }
            firestore.collection("users").document(uid).collection("playlists").document(playlistId)
                .update(
                    mapOf(
                        "offlineSaved" to offlineSaved,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePlaylist(userId: String, playlistId: String): Result<Unit> {
        val docPath = "users/$userId/playlists/$playlistId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            require(playlistId.isNotBlank()) { "Playlist ID required" }
            firestore.collection("users").document(uid).collection("playlists").document(playlistId)
                .delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun toggleLikeTrack(
        userId: String,
        track: Track,
        currentlyLiked: Boolean
    ): Result<Unit> {
        val safeTrackId = sanitizeDocId(track.id)
        val docPath = "users/$userId/liked_tracks/$safeTrackId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            val docRef = firestore.collection("users").document(uid)
                .collection("liked_tracks").document(safeTrackId)

            if (currentlyLiked) {
                docRef.delete().await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "trackId" to safeTrackId,
                    "title" to track.title.take(140).ifBlank { "Untitled" },
                    "artist" to track.artist.take(100).ifBlank { "Unknown" },
                    "genre" to track.genre.take(60).ifBlank { "Music" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun recordTrackPlay(userId: String, track: Track): Result<Unit> {
        val safeTrackId = sanitizeDocId(track.id)
        val docPath = "users/$userId/history/$safeTrackId"
        return try {
            val firestore = requireFirestore()
            val uid = requireUserId(userId)
            val docRef = firestore.collection("users").document(uid)
                .collection("history").document(safeTrackId)

            val existing = docRef.get().await()
            if (existing.exists()) {
                docRef.update(
                    mapOf(
                        "title" to track.title.take(140).ifBlank { "Untitled" },
                        "artist" to track.artist.take(100).ifBlank { "Unknown" },
                        "genre" to track.genre.take(60).ifBlank { "Music" },
                        "playCount" to FieldValue.increment(1L),
                        "lastPlayedAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val payload = mapOf(
                    "userId" to uid,
                    "trackId" to safeTrackId,
                    "title" to track.title.take(140).ifBlank { "Untitled" },
                    "artist" to track.artist.take(100).ifBlank { "Unknown" },
                    "genre" to track.genre.take(60).ifBlank { "Music" },
                    "playCount" to 1L,
                    "lastPlayedAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    private fun sanitizeDocId(rawId: String): String {
        val cleaned = rawId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(128)
        return cleaned.ifBlank { "track_${System.currentTimeMillis()}" }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        operationType: OperationType,
        path: String,
        uid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth?.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
