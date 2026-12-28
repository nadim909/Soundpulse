package com.example.media

import android.content.ComponentName
import android.content.Context
import android.net.Uri
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.RepeatModeOption
import com.example.model.StreamQuality
import com.example.model.Track
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch
import java.io.File

data class PlaybackUiState(
    val currentTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val playing: Boolean = false,
    val buffering: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val activeQuality: StreamQuality = StreamQuality.HIFI,
    val activeEqPreset: EqualizerPreset = EqualizerPreset.STUDIO_HIFI,
    val equalizerState: EqualizerState = EqualizerState(),
    val playingFromOfflineCache: Boolean = false,
    val errorMessage: String? = null,
    val playbackSpeed: Float = 1.0f,
    val crossfadeSec: Int = 0
)

class PlaybackController(
    context: Context,
    private val onTrackStarted: (Track) -> Unit
) {
    private val appContext = context.applicationContext
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var mediaController: MediaController? = null
    private var progressJob: Job? = null

    private var trackLookup: Map<String, Track> = emptyMap()
    private var offlineFilePaths: Map<String, String> = emptyMap()
    private var lastReportedTrackId: String? = null
    private var pendingPlayRequest: Triple<Track, List<Track>, Boolean>? = null

    private val _uiState = MutableStateFlow(PlaybackUiState())
    val uiState: StateFlow<PlaybackUiState> = _uiState.asStateFlow()

    private fun connectToService() {
        if (controllerFuture != null) return
        val token = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, token).buildAsync()
        controllerFuture = future
        future.addListener({
            runCatching {
                val controller = future.get()
                mediaController = controller
                attachPlayerListener(controller)
                syncFromPlayer(controller)
                startProgressTicker()
                // Push latest quality, speed, crossfade and equalizer settings once connected
                setStreamQuality(_uiState.value.activeQuality)
                setPlaybackSpeed(_uiState.value.playbackSpeed)
                setCrossfadeSec(_uiState.value.crossfadeSec)
                applyEqualizerState(_uiState.value.equalizerState)
                val pending = pendingPlayRequest
                if (pending != null) {
                    pendingPlayRequest = null
                    playTrack(pending.first, pending.second, pending.third)
                }
            }.onFailure { err ->
                controllerFuture = null
                mediaController = null
                pendingPlayRequest = null
                _uiState.update {
                    it.copy(
                        playing = false,
                        buffering = false,
                        errorMessage = err.localizedMessage ?: "Unable to connect to audio player service"
                    )
                }
            }
        }, ContextCompat.getMainExecutor(appContext))
    }

    private fun attachPlayerListener(controller: MediaController) {
        controller.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                _uiState.update { it.copy(playing = isPlaying) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                _uiState.update {
                    it.copy(
                        buffering = playbackState == Player.STATE_BUFFERING,
                        durationMs = controller.duration.coerceAtLeast(0L)
                    )
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                syncFromPlayer(controller)
                val trackId = mediaItem?.mediaId
                val track = trackId?.let { trackLookup[it] }
                if (track != null && track.id != lastReportedTrackId) {
                    lastReportedTrackId = track.id
                    onTrackStarted(track)
                }
            }

            override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
                _uiState.update { it.copy(shuffleEnabled = shuffleModeEnabled) }
            }

            override fun onRepeatModeChanged(repeatMode: Int) {
                val mapped = when (repeatMode) {
                    Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
                    Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
                    else -> RepeatModeOption.OFF
                }
                _uiState.update { it.copy(repeatMode = mapped) }
            }

            override fun onPlayerError(error: PlaybackException) {
                _uiState.update {
                    it.copy(
                        playing = false,
                        buffering = false,
                        errorMessage = error.localizedMessage ?: "Audio stream unavailable"
                    )
                }
            }
        })
    }

    private fun syncFromPlayer(controller: MediaController) {
        val currentId = controller.currentMediaItem?.mediaId
        val track = currentId?.let { trackLookup[it] }
        val isOfflineCached = track != null && offlineFilePaths.containsKey(track.id)
        _uiState.update {
            it.copy(
                currentTrack = track,
                playing = controller.isPlaying,
                buffering = controller.playbackState == Player.STATE_BUFFERING,
                positionMs = controller.currentPosition.coerceAtLeast(0L),
                durationMs = controller.duration.coerceAtLeast(track?.durationSec?.times(1000L) ?: 0L),
                playingFromOfflineCache = isOfflineCached
            )
        }
    }

    private fun startProgressTicker() {
        progressJob?.cancel()
        progressJob = scope.launch {
            while (true) {
                val controller = mediaController
                if (controller != null && controller.isPlaying) {
                    _uiState.update {
                        it.copy(
                            positionMs = controller.currentPosition.coerceAtLeast(0L),
                            durationMs = controller.duration.coerceAtLeast(it.durationMs)
                        )
                    }
                }
                delay(150L)
            }
        }
    }

    fun updateOfflineIndex(paths: Map<String, String>) {
        offlineFilePaths = paths
        val activeId = _uiState.value.currentTrack?.id
        if (activeId != null) {
            _uiState.update { it.copy(playingFromOfflineCache = paths.containsKey(activeId)) }
        }
    }

    fun updateKnownTracks(tracks: List<Track>) {
        if (tracks.isNotEmpty()) {
            trackLookup = trackLookup + tracks.associateBy { it.id }
        }
    }

    fun playTrack(track: Track, queue: List<Track>, offlineOnlyMode: Boolean) {
        val controller = mediaController
        if (controller == null) {
            pendingPlayRequest = Triple(track, queue, offlineOnlyMode)
            connectToService()
            return
        }
        val effectiveQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue

        val playableQueue = effectiveQueue.filter { candidate ->
            hasPlayableUri(candidate) && (!offlineOnlyMode || offlineFilePaths.containsKey(candidate.id) || !candidate.localImportedUri.isNullOrBlank())
        }

        if (playableQueue.isEmpty() || playableQueue.none { it.id == track.id }) {
            _uiState.update {
                it.copy(
                    errorMessage = if (offlineOnlyMode) {
                        "Offline Mode is active. Only device or imported tracks can play."
                    } else {
                        "Audio file unavailable for ${track.title}"
                    }
                )
            }
            return
        }

        trackLookup = trackLookup + playableQueue.associateBy { it.id }
        val mediaItems = playableQueue.map { toMediaItem(it) }
        val startIndex = playableQueue.indexOfFirst { it.id == track.id }.coerceAtLeast(0)

        lastReportedTrackId = track.id
        onTrackStarted(track)

        _uiState.update {
            it.copy(
                currentTrack = track,
                queue = playableQueue,
                errorMessage = null,
                playingFromOfflineCache = offlineFilePaths.containsKey(track.id)
            )
        }

        controller.setMediaItems(mediaItems, startIndex, 0L)
        controller.prepare()
        controller.play()
    }

    fun pauseIfPlaying() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        }
    }

    fun togglePlayPause() {
        val controller = mediaController ?: return
        if (controller.isPlaying) {
            controller.pause()
        } else {
            val currentTrack = _uiState.value.currentTrack
            if (controller.mediaItemCount == 0 && currentTrack != null) {
                playTrack(currentTrack, _uiState.value.queue, false)
            } else {
                controller.play()
            }
        }
    }

    fun seekTo(positionMs: Long) {
        mediaController?.seekTo(positionMs.coerceAtLeast(0L))
        _uiState.update { it.copy(positionMs = positionMs.coerceAtLeast(0L)) }
    }

    fun skipNext() {
        val controller = mediaController ?: return
        if (controller.hasNextMediaItem()) {
            controller.seekToNextMediaItem()
        }
    }

    fun skipPrevious() {
        val controller = mediaController ?: return
        if (controller.currentPosition > 4000L) {
            controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
            controller.seekToPreviousMediaItem()
        } else {
            controller.seekTo(0L)
        }
    }

    fun toggleShuffle() {
        val controller = mediaController ?: return
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
    }

    fun cycleRepeatMode() {
        val controller = mediaController ?: return
        controller.repeatMode = when (controller.repeatMode) {
            Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
            Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
            else -> Player.REPEAT_MODE_OFF
        }
    }

    fun setStreamQuality(quality: StreamQuality) {
        _uiState.update { it.copy(activeQuality = quality) }
        val bundle = Bundle().apply {
            putString(PlaybackService.ARG_QUALITY, quality.name)
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_QUALITY, Bundle.EMPTY),
            bundle
        )
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        _uiState.update { it.copy(playbackSpeed = clamped) }
        mediaController?.setPlaybackSpeed(clamped)
    }

    fun setCrossfadeSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        _uiState.update { it.copy(crossfadeSec = clamped) }
        val bundle = Bundle().apply {
            putInt(PlaybackService.ARG_CROSSFADE_SEC, clamped)
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_CROSSFADE, Bundle.EMPTY),
            bundle
        )
    }

    fun playNext(track: Track) {
        if (!hasPlayableUri(track)) return
        trackLookup = trackLookup + (track.id to track)
        val controller = mediaController
        val currentQueue = _uiState.value.queue
        if (controller == null || currentQueue.isEmpty() || _uiState.value.currentTrack == null) {
            playTrack(track, listOf(track), false)
            return
        }
        val currentIndex = controller.currentMediaItemIndex.coerceIn(0, (currentQueue.size - 1).coerceAtLeast(0))
        val insertIndex = (currentIndex + 1).coerceAtMost(controller.mediaItemCount)
        controller.addMediaItem(insertIndex, toMediaItem(track))
        val updated = currentQueue.toMutableList().apply {
            add(insertIndex.coerceIn(0, size), track)
        }
        _uiState.update { it.copy(queue = updated) }
    }

    fun addToQueue(track: Track) {
        if (!hasPlayableUri(track)) return
        trackLookup = trackLookup + (track.id to track)
        val controller = mediaController
        val currentQueue = _uiState.value.queue
        if (controller == null || currentQueue.isEmpty() || _uiState.value.currentTrack == null) {
            playTrack(track, listOf(track), false)
            return
        }
        controller.addMediaItem(toMediaItem(track))
        _uiState.update { it.copy(queue = currentQueue + track) }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val currentQueue = _uiState.value.queue
        if (fromIndex !in currentQueue.indices || toIndex !in currentQueue.indices || fromIndex == toIndex) return
        val mutable = currentQueue.toMutableList()
        val item = mutable.removeAt(fromIndex)
        mutable.add(toIndex, item)
        mediaController?.moveMediaItem(fromIndex, toIndex)
        _uiState.update { it.copy(queue = mutable) }
    }

    fun removeQueueItem(index: Int) {
        val currentQueue = _uiState.value.queue
        if (index !in currentQueue.indices) return
        val activeIdx = mediaController?.currentMediaItemIndex ?: currentQueue.indexOfFirst { it.id == _uiState.value.currentTrack?.id }
        if (index == activeIdx && currentQueue.size == 1) return
        val mutable = currentQueue.toMutableList().apply { removeAt(index) }
        mediaController?.removeMediaItem(index)
        _uiState.update { it.copy(queue = mutable) }
    }

    fun jumpToQueueIndex(index: Int) {
        val currentQueue = _uiState.value.queue
        if (index !in currentQueue.indices) return
        val controller = mediaController
        if (controller != null && index < controller.mediaItemCount) {
            controller.seekToDefaultPosition(index)
            controller.prepare()
            controller.play()
        } else {
            playTrack(currentQueue[index], currentQueue, false)
        }
    }

    fun clearUpcomingQueue() {
        val controller = mediaController ?: return
        val current = _uiState.value.currentTrack ?: return
        val currentIdx = controller.currentMediaItemIndex
        if (currentIdx in 0 until controller.mediaItemCount) {
            if (currentIdx + 1 < controller.mediaItemCount) {
                controller.removeMediaItems(currentIdx + 1, controller.mediaItemCount)
            }
            if (currentIdx > 0) {
                controller.removeMediaItems(0, currentIdx)
            }
            _uiState.update { it.copy(queue = listOf(current)) }
        }
    }

    fun removeTrackById(trackId: String) {
        val currentQueue = _uiState.value.queue
        val controller = mediaController
        val isCurrent = _uiState.value.currentTrack?.id == trackId
        val updatedQueue = currentQueue.filterNot { it.id == trackId }

        if (controller == null) {
            if (isCurrent) {
                _uiState.update {
                    it.copy(
                        currentTrack = updatedQueue.firstOrNull(),
                        queue = updatedQueue,
                        playing = false,
                        positionMs = 0L
                    )
                }
            } else {
                _uiState.update { it.copy(queue = updatedQueue) }
            }
            return
        }

        val indicesToRemove = buildList {
            for (i in 0 until controller.mediaItemCount) {
                if (controller.getMediaItemAt(i).mediaId == trackId) {
                    add(i)
                }
            }
        }
        if (updatedQueue.isEmpty() && isCurrent) {
            controller.stop()
            controller.clearMediaItems()
            _uiState.update {
                it.copy(
                    currentTrack = null,
                    queue = emptyList(),
                    playing = false,
                    buffering = false,
                    positionMs = 0L,
                    durationMs = 0L,
                    playingFromOfflineCache = false
                )
            }
            return
        }

        indicesToRemove.asReversed().forEach { idx ->
            if (idx in 0 until controller.mediaItemCount) {
                controller.removeMediaItem(idx)
            }
        }
        _uiState.update { state ->
            state.copy(
                currentTrack = if (isCurrent) controller.currentMediaItem?.mediaId?.let { trackLookup[it] } ?: updatedQueue.firstOrNull() else state.currentTrack,
                queue = updatedQueue
            )
        }
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        val current = _uiState.value.equalizerState
        val updated = if (preset == EqualizerPreset.CUSTOM) {
            current.copy(preset = preset)
        } else {
            current.copy(
                preset = preset,
                bandLevelsMb = preset.bandOffsetsMb,
                bassBoostStrength = preset.bassBoostStrength,
                virtualizerStrength = preset.virtualizerStrength
            )
        }
        applyEqualizerState(updated)
    }

    fun applyEqualizerState(state: EqualizerState) {
        _uiState.update {
            it.copy(
                activeEqPreset = state.preset,
                equalizerState = state
            )
        }
        val bundle = Bundle().apply {
            putBoolean(PlaybackService.ARG_EQ_ENABLED, state.enabled)
            putString(PlaybackService.ARG_EQ_PRESET, state.preset.name)
            putIntArray(PlaybackService.ARG_EQ_BANDS, state.bandLevelsMb.toIntArray())
            putInt(PlaybackService.ARG_BASS_BOOST, state.bassBoostStrength)
            putInt(PlaybackService.ARG_VIRTUALIZER, state.virtualizerStrength)
        }
        mediaController?.sendCustomCommand(
            SessionCommand(PlaybackService.CMD_SET_CUSTOM_EQ, Bundle.EMPTY),
            bundle
        )
    }

    fun clearError() {
        _uiState.update { it.copy(errorMessage = null) }
    }

    private fun resolvePlayableUri(track: Track): Uri? {
        if (track.isYouTubeStream) return null
        val localPath = offlineFilePaths[track.id]
        if (!localPath.isNullOrBlank() && File(localPath).exists()) {
            return Uri.fromFile(File(localPath))
        }
        val imported = track.localImportedUri?.trim()
        if (!imported.isNullOrEmpty()) {
            val parsed = runCatching { Uri.parse(imported) }.getOrNull()
            if (parsed != null) {
                if (parsed.scheme == "file") {
                    val path = parsed.path
                    if (!path.isNullOrBlank() && File(path).exists()) return parsed
                } else if (parsed != Uri.EMPTY) {
                    return parsed
                }
            }
        }
        val stream = track.streamUrl.trim()
        if (stream.isNotEmpty()) {
            val parsed = runCatching { Uri.parse(stream) }.getOrNull()
            if (parsed != null && parsed != Uri.EMPTY) return parsed
        }
        return null
    }

    private fun hasPlayableUri(track: Track): Boolean = resolvePlayableUri(track) != null

    private fun toMediaItem(track: Track): MediaItem {
        val uri = resolvePlayableUri(track) ?: Uri.EMPTY
        val metadata = MediaMetadata.Builder()
            .setTitle(track.title)
            .setArtist(track.artist)
            .setAlbumTitle(track.album)
            .setGenre(track.genre)
            .build()
        val requestMetadata = MediaItem.RequestMetadata.Builder()
            .setMediaUri(uri)
            .build()

        return MediaItem.Builder()
            .setMediaId(track.id)
            .setUri(uri)
            .setRequestMetadata(requestMetadata)
            .setMediaMetadata(metadata)
            .build()
    }

    fun release() {
        progressJob?.cancel()
        progressJob = null
        pendingPlayRequest = null
        controllerFuture?.let { future ->
            runCatching { MediaController.releaseFuture(future) }
        }
        controllerFuture = null
        mediaController = null
        scope.cancel()
    }
}
