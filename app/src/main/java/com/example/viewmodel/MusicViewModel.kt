package com.example.viewmodel

import android.content.Context
import android.content.IntentSender
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.BuildConfig
import com.example.data.CreatorIdentity
import com.example.data.local.AudioPreferencesDataStore
import com.example.data.local.BuiltInCatalog
import com.example.data.local.DeviceAudioScanner
import com.example.data.local.LocalGuestLibraryRepository
import com.example.data.local.OfflineDownloadManager
import com.example.data.local.OfflineTrackEntity
import com.example.data.local.PhoneDeleteResult
import com.example.data.remote.AppTelemetryRepository
import com.example.data.remote.LyricsRepository
import com.example.data.remote.OnlineMusicRepository
import com.example.data.remote.SyncedLibraryRepository
import com.example.media.AudioOutputManager
import com.example.media.AudioOutputState
import com.example.media.FloatingLyricsBridge
import com.example.media.FloatingLyricsCommand
import com.example.media.PlaybackController
import com.example.media.PlaybackUiState
import com.example.media.YouTubeBackgroundService
import com.example.media.YouTubeEmbedState
import com.example.media.YouTubePlaybackBridge
import com.example.media.YouTubePlayerController
import com.example.media.YouTubeServiceCommand
import com.example.model.AppInstallRecord
import com.example.model.AppLanguage
import com.example.model.AppMetricsSummary
import com.example.model.AppReleaseInfo
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.LikedTrack
import com.example.model.ListeningHistoryEntry
import com.example.model.LyricsCandidate
import com.example.model.LyricsUiState
import com.example.model.RecognizedSongMatch
import com.example.model.RepeatModeOption
import com.example.model.SleepTimerState
import com.example.model.SongRecognitionUiState
import com.example.model.StreamQuality
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.example.model.UserProfile
import com.example.model.YouTubePlaylistSummary
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.ArtworkPaletteExtractor
import com.example.ui.theme.DynamicArtworkColors
import com.example.widget.SoundPulseWidgetProvider
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

private data class YouTubePlaybackSession(
    val activeTrack: Track? = null,
    val queue: List<Track> = emptyList(),
    val shuffleEnabled: Boolean = false,
    val repeatMode: RepeatModeOption = RepeatModeOption.OFF,
    val embedState: YouTubeEmbedState = YouTubeEmbedState()
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

class MusicViewModel(
    context: Context,
    currentUserId: String?,
    private val displayName: String,
    private val email: String?,
    private val photoUrl: String?,
    private val syncedRepo: SyncedLibraryRepository,
    private val telemetryRepo: AppTelemetryRepository,
    private val localGuestRepo: LocalGuestLibraryRepository,
    private val deviceAudioScanner: DeviceAudioScanner,
    private val onlineMusicRepo: OnlineMusicRepository,
    private val lyricsRepo: LyricsRepository,
    private val downloadManager: OfflineDownloadManager,
    private val prefsDataStore: AudioPreferencesDataStore,
    private val playbackController: PlaybackController,
    private val audioOutputManager: AudioOutputManager
) : ViewModel() {

    private val appContext = context.applicationContext
    private val uid: String? = currentUserId?.takeIf { it.isNotBlank() }

    private var youtubeController: YouTubePlayerController? = null
    private val _youtubeSession = MutableStateFlow(YouTubePlaybackSession())

    private val _openFullPlayerEvents = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val openFullPlayerEvents: SharedFlow<Unit> = _openFullPlayerEvents.asSharedFlow()

    val isYouTubeApiKeyConfigured: Boolean = onlineMusicRepo.isApiKeyConfigured()

    val playbackState: StateFlow<PlaybackUiState> = combine(
        playbackController.uiState,
        _youtubeSession
    ) { localState, yt ->
        val ytTrack = yt.activeTrack
        if (ytTrack != null) {
            PlaybackUiState(
                currentTrack = ytTrack,
                queue = yt.queue,
                playing = yt.embedState.playing,
                buffering = yt.embedState.buffering,
                positionMs = yt.embedState.positionMs,
                durationMs = yt.embedState.durationMs.coerceAtLeast(ytTrack.durationSec * 1000L),
                shuffleEnabled = yt.shuffleEnabled,
                repeatMode = yt.repeatMode,
                activeQuality = localState.activeQuality,
                activeEqPreset = localState.activeEqPreset,
                equalizerState = localState.equalizerState,
                playingFromOfflineCache = false,
                errorMessage = yt.embedState.errorMessage,
                playbackSpeed = localState.playbackSpeed,
                crossfadeSec = localState.crossfadeSec
            )
        } else {
            localState
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), playbackController.uiState.value)

    val audioOutputState: StateFlow<AudioOutputState> = audioOutputManager.outputState

    val appMetrics: StateFlow<AppMetricsSummary> = telemetryRepo.observeGlobalMetrics()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppMetricsSummary())

    val creatorInstallRecords: StateFlow<List<AppInstallRecord>> = telemetryRepo.observeCreatorInstallRecords()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    val installId: StateFlow<String> = prefsDataStore.installIdFlow
        .map { it.orEmpty() }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    val developerModeUnlocked: StateFlow<Boolean> = prefsDataStore.developerModeUnlocked
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val ownerUnlocked: StateFlow<Boolean> = prefsDataStore.ownerUnlocked
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    private val _showDeveloperPasscodePrompt = MutableStateFlow(false)
    val showDeveloperPasscodePrompt: StateFlow<Boolean> = _showDeveloperPasscodePrompt.asStateFlow()

    val latestRelease: StateFlow<AppReleaseInfo?> = telemetryRepo.observeLatestRelease()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    val availableUpdate: StateFlow<AppReleaseInfo?> = latestRelease
        .map { release ->
            if (release != null &&
                release.versionCode > BuildConfig.VERSION_CODE.toLong() &&
                release.downloadUrl.isNotBlank()
            ) {
                release
            } else {
                null
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), null)

    private val _isPublishingRelease = MutableStateFlow(false)
    val isPublishingRelease: StateFlow<Boolean> = _isPublishingRelease.asStateFlow()

    private var versionTapCount = 0

    val offlineOnlyMode: StateFlow<Boolean> = prefsDataStore.offlineOnlyMode
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), false)

    val darkThemeEnabled: StateFlow<Boolean> = prefsDataStore.darkThemeEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val appThemeStyle: StateFlow<AppThemeStyle> = prefsDataStore.appThemeStyle
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppThemeStyle.CRIMSON_PULSE)

    val playerGlowEnabled: StateFlow<Boolean> = prefsDataStore.playerGlowEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    private val _dynamicArtworkColors = MutableStateFlow<DynamicArtworkColors?>(null)
    val dynamicArtworkColors: StateFlow<DynamicArtworkColors?> = _dynamicArtworkColors.asStateFlow()

    val backgroundPlayEnabled: StateFlow<Boolean> = prefsDataStore.backgroundPlayEnabled
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), true)

    val playbackSpeed: StateFlow<Float> = prefsDataStore.playbackSpeed
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 1.0f)

    val crossfadeSec: StateFlow<Int> = prefsDataStore.crossfadeSec
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), 0)

    val appLanguage: StateFlow<AppLanguage> = prefsDataStore.appLanguage
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), AppLanguage.ENGLISH)

    private val _sleepTimerState = MutableStateFlow(SleepTimerState())
    val sleepTimerState: StateFlow<SleepTimerState> = _sleepTimerState.asStateFlow()
    private var sleepTimerJob: Job? = null

    val offlineTracks: StateFlow<List<OfflineTrackEntity>> = downloadManager.offlineTracks
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _deviceTracks = MutableStateFlow<List<Track>>(emptyList())
    val deviceTracks: StateFlow<List<Track>> = _deviceTracks.asStateFlow()

    private val _isScanningDevice = MutableStateFlow(false)
    val isScanningDevice: StateFlow<Boolean> = _isScanningDevice.asStateFlow()

    private val _hasAudioPermission = MutableStateFlow(deviceAudioScanner.hasAudioScanPermission())
    val hasAudioPermission: StateFlow<Boolean> = _hasAudioPermission.asStateFlow()

    private val _onlineSearchResults = MutableStateFlow<List<Track>>(emptyList())
    val onlineSearchResults: StateFlow<List<Track>> = _onlineSearchResults.asStateFlow()

    private val _trendingOnlineTracks = MutableStateFlow<List<Track>>(emptyList())
    val trendingOnlineTracks: StateFlow<List<Track>> = _trendingOnlineTracks.asStateFlow()

    private val _isSearchingOnline = MutableStateFlow(false)
    val isSearchingOnline: StateFlow<Boolean> = _isSearchingOnline.asStateFlow()

    private val _onlineSearchError = MutableStateFlow<String?>(null)
    val onlineSearchError: StateFlow<String?> = _onlineSearchError.asStateFlow()

    val savedYouTubePlaylists: StateFlow<List<YouTubePlaylistSummary>> =
        prefsDataStore.savedYouTubePlaylists
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _onlinePlaylistResults = MutableStateFlow<List<YouTubePlaylistSummary>>(emptyList())
    val onlinePlaylistResults: StateFlow<List<YouTubePlaylistSummary>> = _onlinePlaylistResults.asStateFlow()

    private val _isSearchingPlaylists = MutableStateFlow(false)
    val isSearchingPlaylists: StateFlow<Boolean> = _isSearchingPlaylists.asStateFlow()

    private val _onlinePlaylistError = MutableStateFlow<String?>(null)
    val onlinePlaylistError: StateFlow<String?> = _onlinePlaylistError.asStateFlow()

    private val _activeYouTubePlaylist = MutableStateFlow<YouTubePlaylistSummary?>(null)
    val activeYouTubePlaylist: StateFlow<YouTubePlaylistSummary?> = _activeYouTubePlaylist.asStateFlow()

    private val _activeYouTubePlaylistTracks = MutableStateFlow<List<Track>>(emptyList())
    val activeYouTubePlaylistTracks: StateFlow<List<Track>> = _activeYouTubePlaylistTracks.asStateFlow()

    private val _isLoadingPlaylistTracks = MutableStateFlow(false)
    val isLoadingPlaylistTracks: StateFlow<Boolean> = _isLoadingPlaylistTracks.asStateFlow()

    private val _playlistDetailError = MutableStateFlow<String?>(null)
    val playlistDetailError: StateFlow<String?> = _playlistDetailError.asStateFlow()

    val userProfileState: StateFlow<UiState<UserProfile?>> = if (uid != null) {
        syncedRepo.observeUserProfile(uid)
            .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing profile", root)
                emit(UiState.Error(root.message ?: "Failed to sync profile"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        prefsDataStore.guestProfile
            .map<UserProfile, UiState<UserProfile?>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val playlistsState: StateFlow<UiState<List<SyncedPlaylist>>> = if (uid != null) {
        syncedRepo.observePlaylists(uid)
            .map<List<SyncedPlaylist>, UiState<List<SyncedPlaylist>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing playlists", root)
                emit(UiState.Error(root.message ?: "Failed to sync playlists"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        localGuestRepo.observePlaylists()
            .map<List<SyncedPlaylist>, UiState<List<SyncedPlaylist>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val likedTracksState: StateFlow<UiState<List<LikedTrack>>> = if (uid != null) {
        syncedRepo.observeLikedTracks(uid)
            .map<List<LikedTrack>, UiState<List<LikedTrack>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing liked tracks", root)
                emit(UiState.Error(root.message ?: "Failed to sync liked songs"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        localGuestRepo.observeLikedTracks()
            .map<List<LikedTrack>, UiState<List<LikedTrack>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    val historyState: StateFlow<UiState<List<ListeningHistoryEntry>>> = if (uid != null) {
        syncedRepo.observeListeningHistory(uid)
            .map<List<ListeningHistoryEntry>, UiState<List<ListeningHistoryEntry>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = unwrapFirestoreError(error)
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                Log.w(TAG, "Error observing history", root)
                emit(UiState.Error(root.message ?: "Failed to sync listening history"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    } else {
        localGuestRepo.observeListeningHistory()
            .map<List<ListeningHistoryEntry>, UiState<List<ListeningHistoryEntry>>> { UiState.Success(it) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)
    }

    private val builtInTracks: List<Track> = BuiltInCatalog.builtInTracks(appContext)

    val hiddenTrackIds: StateFlow<Set<String>> = prefsDataStore.hiddenTrackIds
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptySet())

    // Combined scanned phone audio + imported local files + built-in studio songs (minus user-deleted tracks)
    val allPlayableTracks: StateFlow<List<Track>> = combine(
        offlineTracks,
        _deviceTracks,
        hiddenTrackIds
    ) { offline, scanned, hidden ->
        val savedOffline = offline.map { entity ->
            Track(
                id = entity.trackId,
                title = entity.title,
                artist = entity.artist,
                album = entity.album,
                genre = entity.genre,
                mood = "Offline",
                durationSec = entity.durationSec,
                streamUrl = "",
                coverKey = entity.coverKey,
                hiResAvailable = false,
                localImportedUri = "file://${entity.localFilePath}",
                folderPath = "SoundPulse Imported"
            )
        }
        (scanned + savedOffline + builtInTracks)
            .distinctBy { it.id }
            .filterNot { hidden.contains(it.id) }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), builtInTracks)

    private val _pendingPhoneDeleteConsent = MutableStateFlow<Pair<Track, IntentSender>?>(null)
    val pendingPhoneDeleteConsent: StateFlow<Pair<Track, IntentSender>?> = _pendingPhoneDeleteConsent.asStateFlow()

    private val _lyricsState = MutableStateFlow<LyricsUiState>(LyricsUiState.Idle)
    val lyricsState: StateFlow<LyricsUiState> = _lyricsState.asStateFlow()

    private val _songRecognitionState = MutableStateFlow<SongRecognitionUiState>(SongRecognitionUiState.Idle)
    val songRecognitionState: StateFlow<SongRecognitionUiState> = _songRecognitionState.asStateFlow()

    private var lyricsJob: Job? = null
    private var recognitionJob: Job? = null

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    init {
        playbackController.updateKnownTracks(builtInTracks)
        viewModelScope.launch {
            telemetryRepo.registerOrHeartbeatInstall(isSignedIn = uid != null)
            if (uid != null) {
                syncedRepo.ensureUserProfile(uid, displayName, email, photoUrl)
                    .onSuccess { createdNew ->
                        if (createdNew) {
                            telemetryRepo.incrementSignedInUsersCounter()
                        }
                    }
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Profile sync failed"
                    }
            }
        }

        // Keep PlaybackController synced with offline files and scanned tracks
        viewModelScope.launch {
            offlineTracks.collect { list ->
                playbackController.updateOfflineIndex(list.associate { it.trackId to it.localFilePath })
            }
        }
        viewModelScope.launch {
            allPlayableTracks.collect { tracks ->
                playbackController.updateKnownTracks(tracks)
            }
        }

        // Sync saved custom 5-band Equalizer + BassBoost + Virtualizer state
        viewModelScope.launch {
            prefsDataStore.equalizerState.collect { eqState ->
                playbackController.applyEqualizerState(eqState)
            }
        }

        // Sync saved Playback Speed & Crossfade duration
        viewModelScope.launch {
            prefsDataStore.playbackSpeed.collect { speed ->
                playbackController.setPlaybackSpeed(speed)
                youtubeController?.setPlaybackSpeed(speed)
            }
        }
        viewModelScope.launch {
            prefsDataStore.crossfadeSec.collect { sec ->
                playbackController.setCrossfadeSec(sec)
            }
        }

        // Keep Home Screen Widget synced with active playback state
        viewModelScope.launch {
            playbackState
                .map { Triple(it.currentTrack?.title, it.currentTrack?.artist, it.playing) }
                .distinctUntilChanged()
                .collect { (title, artist, isPlaying) ->
                    SoundPulseWidgetProvider.updateWidgets(
                        context = appContext,
                        title = title,
                        artist = artist,
                        isPlaying = isPlaying
                    )
                }
        }

        // Listen to Play/Pause commands sent from the Floating Lyrics Overlay
        viewModelScope.launch {
            FloatingLyricsBridge.commands.collect { cmd ->
                when (cmd) {
                    FloatingLyricsCommand.TogglePlayPause -> togglePlayPause()
                }
            }
        }

        // Sync audio settings from active profile into PlaybackController
        viewModelScope.launch {
            userProfileState.collect { state ->
                if (state is UiState.Success && state.data != null) {
                    val profile = state.data
                    playbackController.setStreamQuality(StreamQuality.fromRaw(profile.streamingQualityWifi))
                    if (uid != null) {
                        val cloudPreset = EqualizerPreset.fromRaw(profile.equalizerPreset)
                        if (cloudPreset != EqualizerPreset.CUSTOM &&
                            cloudPreset != playbackController.uiState.value.equalizerState.preset
                        ) {
                            playbackController.setEqualizerPreset(cloudPreset)
                        }
                        prefsDataStore.setDarkThemeEnabled(profile.darkThemeEnabled)
                    }
                }
            }
        }

        // Automatically extract dominant song-cover theme colors whenever active track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { a, b ->
                    a?.id == b?.id &&
                        a?.albumArtUri == b?.albumArtUri &&
                        a?.localImportedUri == b?.localImportedUri &&
                        a?.coverKey == b?.coverKey
                }
                .collect { track ->
                    if (track == null) {
                        _dynamicArtworkColors.value = null
                    } else {
                        _dynamicArtworkColors.value = ArtworkPaletteExtractor.extractFromTrack(appContext, track)
                    }
                }
        }

        // Automatically identify song & fetch synced LRC lyrics when track changes
        viewModelScope.launch {
            playbackState
                .map { it.currentTrack }
                .distinctUntilChanged { a, b -> a?.id == b?.id }
                .collect { track ->
                    if (track == null) {
                        _lyricsState.value = LyricsUiState.Idle
                    } else {
                        loadLyricsForTrack(track)
                    }
                }
        }

        // Automatically scan phone memory on launch if permission is already granted
        if (deviceAudioScanner.hasAudioScanPermission()) {
            scanDeviceMusic(showToast = false)
        }

        // Load full-length trending online tracks with zero login required
        loadTrendingOnlineTracks()

        // Handle lock-screen & notification actions for YouTube background playback
        viewModelScope.launch {
            YouTubePlaybackBridge.commands.collect { cmd ->
                when (cmd) {
                    YouTubeServiceCommand.Play -> youtubeController?.play()
                    YouTubeServiceCommand.Pause -> youtubeController?.pause()
                    YouTubeServiceCommand.TogglePlayPause -> togglePlayPause()
                    YouTubeServiceCommand.Next -> skipNext()
                    YouTubeServiceCommand.Previous -> skipPrevious()
                    is YouTubeServiceCommand.SeekTo -> seekTo(cmd.positionMs)
                    YouTubeServiceCommand.Stop -> stopYouTubePlayback()
                }
            }
        }

        // Keep YouTubeBackgroundService foreground notification synced while playing
        viewModelScope.launch {
            var lastServiceRunning = false
            var lastTrackId: String? = null
            var lastPlayingState: Boolean? = null
            var lastPositionSentMs = -10_000L

            combine(_youtubeSession, backgroundPlayEnabled) { session, bgEnabled ->
                session to bgEnabled
            }.collect { (session, bgEnabled) ->
                val track = session.activeTrack
                val shouldKeepService = track != null && bgEnabled &&
                    (session.embedState.playing || session.embedState.buffering || lastServiceRunning)

                if (shouldKeepService) {
                    val activeTrack = checkNotNull(track)
                    val posMs = session.embedState.positionMs
                    val durMs = session.embedState.durationMs.coerceAtLeast(activeTrack.durationSec * 1000L)
                    val trackChanged = activeTrack.id != lastTrackId
                    val playStateChanged = session.embedState.playing != lastPlayingState
                    val positionAdvancedEnough = kotlin.math.abs(posMs - lastPositionSentMs) >= 4000L

                    if (!lastServiceRunning || trackChanged || playStateChanged || positionAdvancedEnough) {
                        lastServiceRunning = true
                        lastTrackId = activeTrack.id
                        lastPlayingState = session.embedState.playing
                        lastPositionSentMs = posMs
                        YouTubeBackgroundService.startOrUpdate(
                            context = appContext,
                            title = activeTrack.title,
                            artist = activeTrack.artist,
                            isPlaying = session.embedState.playing || session.embedState.buffering,
                            positionMs = posMs,
                            durationMs = durMs
                        )
                    }
                } else if (lastServiceRunning) {
                    lastServiceRunning = false
                    lastTrackId = null
                    lastPlayingState = null
                    lastPositionSentMs = -10_000L
                    YouTubeBackgroundService.stop(appContext)
                }
            }
        }
    }

    fun loadLyricsForTrack(track: Track, forceRefresh: Boolean = false) {
        lyricsJob?.cancel()
        val queryLabel = lyricsRepo.buildSuggestedQuery(track)
        _lyricsState.value = LyricsUiState.Loading(trackId = track.id, queryLabel = queryLabel)
        lyricsJob = viewModelScope.launch {
            lyricsRepo.getLyricsForTrack(track, forceRefresh = forceRefresh)
                .onSuccess { result ->
                    _lyricsState.value = LyricsUiState.Loaded(result)
                    if (forceRefresh) {
                        _snackbarMessage.value = "Matched & synced: ${result.identifiedTitle}"
                    }
                }
                .onFailure { err ->
                    _lyricsState.value = LyricsUiState.NotFound(
                        trackId = track.id,
                        suggestedQuery = queryLabel,
                        message = err.localizedMessage ?: "No synced lyrics found yet"
                    )
                }
        }
    }

    fun identifyAndSearchLyrics(query: String) {
        val track = playbackState.value.currentTrack ?: return
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        lyricsJob?.cancel()
        _lyricsState.value = LyricsUiState.Loading(trackId = track.id, queryLabel = trimmed)
        lyricsJob = viewModelScope.launch {
            lyricsRepo.identifyAndSearchLyrics(track, trimmed)
                .onSuccess { result ->
                    _lyricsState.value = LyricsUiState.Loaded(result)
                }
                .onFailure { err ->
                    _lyricsState.value = LyricsUiState.NotFound(
                        trackId = track.id,
                        suggestedQuery = trimmed,
                        message = err.localizedMessage ?: "No lyrics matched \"$trimmed\""
                    )
                }
        }
    }

    fun selectLyricsCandidate(candidate: LyricsCandidate) {
        val track = playbackState.value.currentTrack ?: return
        val currentCandidates = (_lyricsState.value as? LyricsUiState.Loaded)?.result?.candidates.orEmpty()
        viewModelScope.launch {
            val updated = lyricsRepo.applyCandidateForTrack(track, candidate, currentCandidates)
            _lyricsState.value = LyricsUiState.Loaded(updated)
            _snackbarMessage.value = "Synced lyrics: ${updated.identifiedTitle}"
        }
    }

    fun lookupSongAndLyricsByText(query: String) {
        val trimmed = query.trim()
        if (trimmed.isBlank()) return
        recognitionJob?.cancel()
        recognitionJob = viewModelScope.launch {
            _songRecognitionState.value = SongRecognitionUiState.Identifying
            try {
                val syntheticTrack = Track(
                    id = "lookup_${trimmed.hashCode()}",
                    title = trimmed,
                    artist = "",
                    album = "",
                    genre = "",
                    mood = "",
                    durationSec = 210,
                    streamUrl = "",
                    coverKey = ""
                )
                val lyricsResult = lyricsRepo.identifyAndSearchLyrics(syntheticTrack, trimmed).getOrNull()
                val resolvedTitle = lyricsResult?.identifiedTitle?.takeIf { it.isNotBlank() } ?: trimmed
                val resolvedArtist = lyricsResult?.identifiedArtist?.takeIf { it.isNotBlank() } ?: "Search Result"
                _songRecognitionState.value = SongRecognitionUiState.Found(
                    RecognizedSongMatch(
                        title = resolvedTitle,
                        artist = resolvedArtist,
                        album = lyricsResult?.identifiedAlbum,
                        lyricSnippet = if (lyricsResult != null) "" else trimmed,
                        confidence = if (lyricsResult != null) "high" else "medium",
                        lyrics = lyricsResult
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _songRecognitionState.value = SongRecognitionUiState.Error(
                    e.message ?: "Could not find lyrics for \"$trimmed\"."
                )
            }
        }
    }

    fun pausePlaybackIfPlaying() {
        if (playbackState.value.playing) {
            togglePlayPause()
        }
    }

    fun cancelSongRecognition() {
        recognitionJob?.cancel()
        recognitionJob = null
        _songRecognitionState.value = SongRecognitionUiState.Idle
    }

    fun searchAndPlayRecognizedSong(match: RecognizedSongMatch) {
        val query = listOf(match.title, match.artist)
            .filter {
                it.isNotBlank() &&
                    !it.equals("Unknown Artist", ignoreCase = true) &&
                    !it.equals("Search Result", ignoreCase = true)
            }
            .joinToString(" ")
        if (query.isNotBlank()) {
            playFromVoiceQuery(query)
        }
    }

    fun adjustLyricsOffset(deltaMs: Long) {
        val current = (_lyricsState.value as? LyricsUiState.Loaded)?.result ?: return
        val nextOffset = (current.offsetMs + deltaMs).coerceIn(-15_000L, 15_000L)
        viewModelScope.launch {
            val updated = lyricsRepo.updateOffsetForTrack(current.trackId, nextOffset)
                ?: current.copy(offsetMs = nextOffset)
            _lyricsState.value = LyricsUiState.Loaded(updated)
        }
    }

    fun resetLyricsOffset() {
        val current = (_lyricsState.value as? LyricsUiState.Loaded)?.result ?: return
        viewModelScope.launch {
            val updated = lyricsRepo.updateOffsetForTrack(current.trackId, 0L)
                ?: current.copy(offsetMs = 0L)
            _lyricsState.value = LyricsUiState.Loaded(updated)
        }
    }

    fun refreshAudioPermissionAndScan(showToast: Boolean = false) {
        val granted = deviceAudioScanner.hasAudioScanPermission()
        _hasAudioPermission.value = granted
        if (granted) {
            scanDeviceMusic(showToast = showToast)
        }
    }

    fun scanDeviceMusic(showToast: Boolean = true) {
        viewModelScope.launch {
            _hasAudioPermission.value = deviceAudioScanner.hasAudioScanPermission()
            if (!_hasAudioPermission.value) {
                if (showToast) {
                    _snackbarMessage.value = "Allow audio storage access in Settings to scan phone music"
                }
                return@launch
            }
            _isScanningDevice.value = true
            try {
                val scanned = deviceAudioScanner.scanPhoneAudio()
                _deviceTracks.value = scanned
                if (showToast) {
                    _snackbarMessage.value = if (scanned.isNotEmpty()) {
                        "Found ${scanned.size} songs in phone memory"
                    } else {
                        "No music files found in phone memory"
                    }
                }
            } finally {
                _isScanningDevice.value = false
            }
        }
    }

    fun loadTrendingOnlineTracks() {
        viewModelScope.launch {
            onlineMusicRepo.fetchTrendingTracks()
                .onSuccess { tracks ->
                    _trendingOnlineTracks.value = tracks
                    playbackController.updateKnownTracks(tracks)
                }
        }
    }

    fun searchOnlineMusic(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            clearOnlineSearch()
            return
        }
        val directVideoId = OnlineMusicRepository.extractYouTubeVideoId(trimmed)
        if (directVideoId != null && (trimmed.contains("youtu", ignoreCase = true) || trimmed.length == 11)) {
            viewModelScope.launch {
                _isSearchingOnline.value = true
                _onlineSearchError.value = null
                onlineMusicRepo.resolveYouTubeTrackFromUrl(trimmed)
                    .onSuccess { track ->
                        _onlineSearchResults.value = listOf(track)
                        playbackController.updateKnownTracks(listOf(track))
                    }
                    .onFailure { err ->
                        _onlineSearchError.value = err.localizedMessage ?: "Failed to load YouTube link"
                    }
                _isSearchingOnline.value = false
            }
            return
        }
        viewModelScope.launch {
            _isSearchingOnline.value = true
            _onlineSearchError.value = null
            onlineMusicRepo.searchOnlineSongs(trimmed)
                .onSuccess { tracks ->
                    _onlineSearchResults.value = tracks
                    playbackController.updateKnownTracks(tracks)
                }
                .onFailure { err ->
                    _onlineSearchError.value = err.localizedMessage ?: "Online music search failed"
                }
            _isSearchingOnline.value = false
        }
    }

    fun searchOnlinePlaylists(query: String) {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) {
            _onlinePlaylistResults.value = emptyList()
            _onlinePlaylistError.value = null
            _isSearchingPlaylists.value = false
            return
        }
        val directPlaylistId = OnlineMusicRepository.extractYouTubePlaylistId(trimmed)
        if (directPlaylistId != null && (trimmed.contains("youtu", ignoreCase = true) || trimmed.length >= 12)) {
            viewModelScope.launch {
                _isSearchingPlaylists.value = true
                _onlinePlaylistError.value = null
                onlineMusicRepo.fetchYouTubePlaylistMetadata(directPlaylistId)
                    .onSuccess { summary ->
                        _onlinePlaylistResults.value = listOf(summary)
                    }
                    .onFailure { err ->
                        _onlinePlaylistError.value = err.localizedMessage ?: "Failed to load YouTube playlist"
                    }
                _isSearchingPlaylists.value = false
            }
            return
        }
        viewModelScope.launch {
            _isSearchingPlaylists.value = true
            _onlinePlaylistError.value = null
            onlineMusicRepo.searchYouTubePlaylists(trimmed)
                .onSuccess { list ->
                    _onlinePlaylistResults.value = list
                }
                .onFailure { err ->
                    _onlinePlaylistError.value = err.localizedMessage ?: "YouTube playlist search failed"
                }
            _isSearchingPlaylists.value = false
        }
    }

    fun importYouTubePlaylist(rawInput: String) {
        val trimmed = rawInput.trim()
        val playlistId = OnlineMusicRepository.extractYouTubePlaylistId(trimmed)
        if (playlistId == null) {
            _snackbarMessage.value = "Paste a valid YouTube playlist link or ID"
            return
        }
        viewModelScope.launch {
            onlineMusicRepo.fetchYouTubePlaylistMetadata(playlistId)
                .onSuccess { summary ->
                    prefsDataStore.saveYouTubePlaylist(summary)
                    _snackbarMessage.value = "Saved playlist: ${summary.title}"
                    openYouTubePlaylist(summary)
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Could not import YouTube playlist"
                }
        }
    }

    fun toggleSaveYouTubePlaylist(playlist: YouTubePlaylistSummary) {
        val alreadySaved = savedYouTubePlaylists.value.any { it.playlistId == playlist.playlistId }
        viewModelScope.launch {
            if (alreadySaved) {
                prefsDataStore.removeYouTubePlaylist(playlist.playlistId)
                _snackbarMessage.value = "Removed \"${playlist.title}\" from Library"
            } else {
                prefsDataStore.saveYouTubePlaylist(playlist)
                _snackbarMessage.value = "Saved \"${playlist.title}\" to Library"
            }
        }
    }

    fun openYouTubePlaylist(playlist: YouTubePlaylistSummary) {
        _activeYouTubePlaylist.value = playlist
        _activeYouTubePlaylistTracks.value = emptyList()
        _playlistDetailError.value = null
        viewModelScope.launch {
            _isLoadingPlaylistTracks.value = true
            onlineMusicRepo.fetchYouTubePlaylistTracks(playlist.playlistId)
                .onSuccess { tracks ->
                    _activeYouTubePlaylistTracks.value = tracks
                    playbackController.updateKnownTracks(tracks)
                }
                .onFailure { err ->
                    _playlistDetailError.value = err.localizedMessage ?: "Failed to load playlist tracks"
                }
            _isLoadingPlaylistTracks.value = false
        }
    }

    fun retryLoadActiveYouTubePlaylist() {
        val current = _activeYouTubePlaylist.value ?: return
        openYouTubePlaylist(current)
    }

    fun closeYouTubePlaylist() {
        _activeYouTubePlaylist.value = null
        _activeYouTubePlaylistTracks.value = emptyList()
        _playlistDetailError.value = null
        _isLoadingPlaylistTracks.value = false
    }

    fun playYouTubeLink(rawInput: String) {
        val trimmed = rawInput.trim()
        if (trimmed.isEmpty()) {
            _snackbarMessage.value = "Paste a valid YouTube or YouTube Music link first"
            return
        }
        viewModelScope.launch {
            _isSearchingOnline.value = true
            _onlineSearchError.value = null
            onlineMusicRepo.resolveYouTubeTrackFromUrl(trimmed)
                .onSuccess { track ->
                    val mergedQueue = (listOf(track) + _trendingOnlineTracks.value).distinctBy { it.id }
                    _onlineSearchResults.value = listOf(track)
                    playbackController.updateKnownTracks(listOf(track))
                    playTrack(track, mergedQueue)
                    _snackbarMessage.value = "Playing YouTube link: ${track.title}"
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Unsupported YouTube link"
                    _onlineSearchError.value = msg
                    _snackbarMessage.value = msg
                }
            _isSearchingOnline.value = false
        }
    }

    fun playFromVoiceQuery(rawQuery: String) {
        val trimmed = rawQuery.trim()
        if (trimmed.isEmpty()) {
            _snackbarMessage.value = "No voice song query detected"
            return
        }
        if (OnlineMusicRepository.extractYouTubeVideoId(trimmed) != null &&
            trimmed.contains("youtu", ignoreCase = true)
        ) {
            playYouTubeLink(trimmed)
            return
        }

        val cleanQuery = cleanVoiceSongQuery(trimmed).ifBlank { trimmed }
        val localTracks = allPlayableTracks.value
        val localMatches = findBestLocalVoiceMatches(cleanQuery, localTracks)

        viewModelScope.launch {
            if (offlineOnlyMode.value) {
                val bestLocal = localMatches.firstOrNull()
                if (bestLocal != null) {
                    playTrack(bestLocal, localMatches + localTracks.filterNot { it in localMatches })
                    _snackbarMessage.value = "Voice playing offline: ${bestLocal.title}"
                } else {
                    _snackbarMessage.value = "No offline song found for \"$cleanQuery\""
                }
                return@launch
            }

            // If a local track has a strong exact/prefix title match, play it immediately
            val topLocal = localMatches.firstOrNull()
            val hasStrongLocalMatch = topLocal != null && (
                topLocal.title.equals(cleanQuery, ignoreCase = true) ||
                    topLocal.title.contains(cleanQuery, ignoreCase = true)
                )
            if (hasStrongLocalMatch && topLocal != null && !isYouTubeApiKeyConfigured) {
                playTrack(topLocal, localMatches + localTracks.filterNot { it in localMatches })
                _snackbarMessage.value = "Voice playing: ${topLocal.title}"
                return@launch
            }

            _isSearchingOnline.value = true
            _onlineSearchError.value = null
            val onlineResult = onlineMusicRepo.searchOnlineSongs(cleanQuery)
            _isSearchingOnline.value = false

            onlineResult.onSuccess { tracks ->
                if (tracks.isNotEmpty()) {
                    _onlineSearchResults.value = tracks
                    playbackController.updateKnownTracks(tracks)
                    val first = tracks.first()
                    playTrack(first, tracks)
                    _snackbarMessage.value = "Voice playing: ${first.title}"
                    return@launch
                }
            }

            if (topLocal != null) {
                playTrack(topLocal, localMatches + localTracks.filterNot { it in localMatches })
                _snackbarMessage.value = "Voice playing phone song: ${topLocal.title}"
            } else {
                val errMsg = onlineResult.exceptionOrNull()?.localizedMessage
                    ?: "No song matched \"$cleanQuery\""
                _onlineSearchError.value = errMsg
                _snackbarMessage.value = errMsg
            }
        }
    }

    private fun cleanVoiceSongQuery(raw: String): String {
        var text = raw.trim()
        val prefixes = listOf(
            "play the song ",
            "play song ",
            "listen to ",
            "search for ",
            "search ",
            "play ",
            "গান শোনাও ",
            "গান প্লে করো ",
            "গান বাজাও ",
            "প্লে করো ",
            "প্লে ",
            "শোনাও ",
            "বাজাও "
        )
        var changed = true
        while (changed) {
            changed = false
            for (prefix in prefixes) {
                if (text.startsWith(prefix, ignoreCase = true)) {
                    text = text.substring(prefix.length).trim()
                    changed = true
                }
            }
        }
        val suffixes = listOf(
            " on soundpulse",
            " in soundpulse",
            " song",
            " music",
            " গান",
            " শোনাও",
            " বাজাও",
            " প্লে করো"
        )
        for (suffix in suffixes) {
            if (text.endsWith(suffix, ignoreCase = true) && text.length > suffix.length + 1) {
                text = text.substring(0, text.length - suffix.length).trim()
            }
        }
        return text
    }

    private fun findBestLocalVoiceMatches(query: String, tracks: List<Track>): List<Track> {
        if (tracks.isEmpty() || query.isBlank()) return emptyList()
        val tokens = query.lowercase().split(Regex("\\s+")).filter { it.length >= 2 }
        return tracks.mapNotNull { track ->
            val title = track.title.lowercase()
            val artist = track.artist.lowercase()
            var score = 0
            if (title == query.lowercase()) score += 100
            if (title.contains(query.lowercase())) score += 45
            if (artist.contains(query.lowercase())) score += 25
            tokens.forEach { token ->
                if (title.contains(token)) score += 12
                if (artist.contains(token)) score += 8
            }
            if (score > 0) track to score else null
        }.sortedByDescending { it.second }.map { it.first }
    }

    fun clearOnlineSearch() {
        _onlineSearchResults.value = emptyList()
        _onlineSearchError.value = null
        _isSearchingOnline.value = false
        _onlinePlaylistResults.value = emptyList()
        _onlinePlaylistError.value = null
        _isSearchingPlaylists.value = false
    }

    fun attachYouTubeController(controller: YouTubePlayerController) {
        youtubeController = controller
        controller.setPlaybackSpeed(playbackSpeed.value)
    }

    fun updateYouTubeEmbedState(embedState: YouTubeEmbedState) {
        _youtubeSession.update { session ->
            if (session.activeTrack == null) session else session.copy(embedState = embedState)
        }
    }

    fun stopYouTubePlayback() {
        _youtubeSession.update {
            it.copy(
                activeTrack = null,
                queue = emptyList(),
                embedState = YouTubeEmbedState()
            )
        }
        youtubeController?.stopAndClear()
        YouTubeBackgroundService.stop(appContext)
    }

    fun onYouTubeVideoEnded() {
        if (_sleepTimerState.value.isActive && _sleepTimerState.value.stopAfterCurrentTrack) {
            cancelSleepTimer(silent = true)
            _youtubeSession.update {
                it.copy(embedState = it.embedState.copy(playing = false))
            }
            _snackbarMessage.value = "Sleep timer finished — playback paused"
            return
        }
        val session = _youtubeSession.value
        val active = session.activeTrack ?: return
        if (session.repeatMode == RepeatModeOption.ONE) {
            val videoId = active.youtubeVideoId ?: return
            youtubeController?.loadAndPlay(videoId, active.durationSec)
            onTrackStartedPlayback(active)
            return
        }
        skipNext(autoAdvance = true)
    }

    fun playTrack(track: Track, queue: List<Track> = allPlayableTracks.value) {
        if (track.isYouTubeStream) {
            val videoId = track.youtubeVideoId ?: return
            val effectiveQueue = if (queue.any { it.id == track.id }) queue else listOf(track) + queue
            playbackController.pauseIfPlaying()
            _youtubeSession.update { current ->
                current.copy(
                    activeTrack = track,
                    queue = effectiveQueue,
                    embedState = YouTubeEmbedState(
                        videoId = videoId,
                        playing = false,
                        buffering = true,
                        positionMs = 0L,
                        durationMs = track.durationSec.toLong().coerceAtLeast(0L) * 1000L,
                        errorMessage = null
                    )
                )
            }
            youtubeController?.loadAndPlay(videoId, track.durationSec)
            youtubeController?.setPlaybackSpeed(playbackSpeed.value)
            onTrackStartedPlayback(track)
            _openFullPlayerEvents.tryEmit(Unit)
        } else {
            if (_youtubeSession.value.activeTrack != null) {
                _youtubeSession.update {
                    it.copy(
                        activeTrack = null,
                        queue = emptyList(),
                        embedState = YouTubeEmbedState()
                    )
                }
                youtubeController?.stopAndClear()
                YouTubeBackgroundService.stop(appContext)
            }
            playbackController.playTrack(track, queue, false)
        }
    }

    fun onTrackStartedPlayback(track: Track) {
        if (_sleepTimerState.value.isActive && _sleepTimerState.value.stopAfterCurrentTrack) {
            if (track.id != lastSleepAnchorTrackId) {
                cancelSleepTimer(silent = true)
                playbackController.pauseIfPlaying()
                youtubeController?.pause()
                _snackbarMessage.value = "Sleep timer finished — playback paused"
            }
        }
        viewModelScope.launch {
            if (uid != null) {
                syncedRepo.recordTrackPlay(uid, track)
            } else {
                localGuestRepo.recordTrackPlay(track)
            }
        }
    }

    fun togglePlayPause() {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            if (yt.embedState.playing) {
                youtubeController?.pause()
            } else {
                youtubeController?.play()
            }
        } else {
            playbackController.togglePlayPause()
        }
    }

    fun seekTo(posMs: Long) {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            youtubeController?.seekTo(posMs)
        } else {
            playbackController.seekTo(posMs)
        }
    }

    fun skipNext(autoAdvance: Boolean = false) {
        val yt = _youtubeSession.value
        val active = yt.activeTrack
        if (active != null) {
            val queue = yt.queue
            if (queue.isEmpty()) return
            val currentIdx = queue.indexOfFirst { it.id == active.id }
            val nextTrack = when {
                yt.shuffleEnabled && queue.size > 1 -> {
                    queue.filter { it.id != active.id }.random()
                }
                currentIdx >= 0 && currentIdx + 1 < queue.size -> queue[currentIdx + 1]
                yt.repeatMode == RepeatModeOption.ALL || !autoAdvance -> queue.first()
                else -> null
            }
            if (nextTrack != null) {
                playTrack(nextTrack, queue)
            }
        } else {
            playbackController.skipNext()
        }
    }

    fun skipPrevious() {
        val yt = _youtubeSession.value
        val active = yt.activeTrack
        if (active != null) {
            if (yt.embedState.positionMs > 4000L) {
                seekTo(0L)
                return
            }
            val queue = yt.queue
            if (queue.isEmpty()) {
                seekTo(0L)
                return
            }
            val currentIdx = queue.indexOfFirst { it.id == active.id }
            val prevTrack = when {
                currentIdx > 0 -> queue[currentIdx - 1]
                yt.repeatMode == RepeatModeOption.ALL -> queue.last()
                else -> null
            }
            if (prevTrack != null) {
                playTrack(prevTrack, queue)
            } else {
                seekTo(0L)
            }
        } else {
            playbackController.skipPrevious()
        }
    }

    fun toggleShuffle() {
        if (_youtubeSession.value.activeTrack != null) {
            _youtubeSession.update { it.copy(shuffleEnabled = !it.shuffleEnabled) }
        } else {
            playbackController.toggleShuffle()
        }
    }

    fun cycleRepeatMode() {
        if (_youtubeSession.value.activeTrack != null) {
            _youtubeSession.update { current ->
                val nextMode = when (current.repeatMode) {
                    RepeatModeOption.OFF -> RepeatModeOption.ALL
                    RepeatModeOption.ALL -> RepeatModeOption.ONE
                    RepeatModeOption.ONE -> RepeatModeOption.OFF
                }
                current.copy(repeatMode = nextMode)
            }
        } else {
            playbackController.cycleRepeatMode()
        }
    }

    fun playNext(track: Track) {
        val yt = _youtubeSession.value
        val currentActive = playbackState.value.currentTrack
        if (currentActive == null) {
            playTrack(track, listOf(track))
            return
        }
        if (yt.activeTrack != null && track.isYouTubeStream) {
            val activeIdx = yt.queue.indexOfFirst { it.id == yt.activeTrack.id }.coerceAtLeast(0)
            val updated = yt.queue.toMutableList().apply {
                add((activeIdx + 1).coerceIn(0, size), track)
            }
            _youtubeSession.update { it.copy(queue = updated) }
            _snackbarMessage.value = "Playing next: ${track.title}"
        } else if (yt.activeTrack != null) {
            // Switching source cleanly or appending local track next via playback
            val activeIdx = yt.queue.indexOfFirst { it.id == yt.activeTrack.id }.coerceAtLeast(0)
            val updated = yt.queue.toMutableList().apply {
                add((activeIdx + 1).coerceIn(0, size), track)
            }
            _youtubeSession.update { it.copy(queue = updated) }
            _snackbarMessage.value = "Playing next: ${track.title}"
        } else if (!track.isYouTubeStream) {
            playbackController.playNext(track)
            _snackbarMessage.value = "Playing next: ${track.title}"
        } else {
            playTrack(track, listOf(track) + playbackState.value.queue)
        }
    }

    fun addToQueue(track: Track) {
        val yt = _youtubeSession.value
        val currentActive = playbackState.value.currentTrack
        if (currentActive == null) {
            playTrack(track, listOf(track))
            return
        }
        if (yt.activeTrack != null) {
            _youtubeSession.update { it.copy(queue = it.queue + track) }
            _snackbarMessage.value = "Added to queue: ${track.title}"
        } else if (!track.isYouTubeStream) {
            playbackController.addToQueue(track)
            _snackbarMessage.value = "Added to queue: ${track.title}"
        } else {
            playTrack(track, playbackState.value.queue + track)
        }
    }

    fun moveQueueItem(fromIndex: Int, toIndex: Int) {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            val queue = yt.queue
            if (fromIndex !in queue.indices || toIndex !in queue.indices || fromIndex == toIndex) return
            val mutable = queue.toMutableList()
            val item = mutable.removeAt(fromIndex)
            mutable.add(toIndex, item)
            _youtubeSession.update { it.copy(queue = mutable) }
        } else {
            playbackController.moveQueueItem(fromIndex, toIndex)
        }
    }

    fun removeFromQueue(index: Int) {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            val queue = yt.queue
            if (index !in queue.indices) return
            val activeIdx = queue.indexOfFirst { it.id == yt.activeTrack.id }
            if (index == activeIdx && queue.size == 1) return
            val mutable = queue.toMutableList().apply { removeAt(index) }
            _youtubeSession.update { it.copy(queue = mutable) }
        } else {
            playbackController.removeQueueItem(index)
        }
    }

    fun jumpToQueueIndex(index: Int) {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            val track = yt.queue.getOrNull(index) ?: return
            playTrack(track, yt.queue)
        } else {
            playbackController.jumpToQueueIndex(index)
        }
    }

    fun clearUpcomingQueue() {
        val yt = _youtubeSession.value
        if (yt.activeTrack != null) {
            val active = yt.activeTrack
            _youtubeSession.update { it.copy(queue = listOf(active)) }
        } else {
            playbackController.clearUpcomingQueue()
        }
        _snackbarMessage.value = "Cleared upcoming queue"
    }

    fun startSleepTimer(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        sleepTimerJob?.cancel()
        lastSleepAnchorTrackId = null
        val totalMs = clamped * 60_000L
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMs = totalMs,
            stopAfterCurrentTrack = false,
            totalMinutes = clamped
        )
        _snackbarMessage.value = "Sleep timer set for $clamped min"
        sleepTimerJob = viewModelScope.launch {
            var remaining = totalMs
            while (remaining > 0L) {
                delay(1000L)
                remaining = (remaining - 1000L).coerceAtLeast(0L)
                _sleepTimerState.update {
                    if (!it.isActive || it.stopAfterCurrentTrack) it else it.copy(remainingMs = remaining)
                }
            }
            _sleepTimerState.value = SleepTimerState()
            playbackController.pauseIfPlaying()
            youtubeController?.pause()
            _snackbarMessage.value = "Sleep timer finished — playback paused"
        }
    }

    fun startSleepAfterCurrentTrack() {
        sleepTimerJob?.cancel()
        lastSleepAnchorTrackId = playbackState.value.currentTrack?.id
        _sleepTimerState.value = SleepTimerState(
            isActive = true,
            remainingMs = 0L,
            stopAfterCurrentTrack = true,
            totalMinutes = 0
        )
        _snackbarMessage.value = "Playback will pause after this song"
    }

    fun cancelSleepTimer(silent: Boolean = false) {
        sleepTimerJob?.cancel()
        sleepTimerJob = null
        lastSleepAnchorTrackId = null
        _sleepTimerState.value = SleepTimerState()
        if (!silent) {
            _snackbarMessage.value = "Sleep timer turned off"
        }
    }

    fun setPlaybackSpeed(speed: Float) {
        val clamped = speed.coerceIn(0.5f, 2.0f)
        playbackController.setPlaybackSpeed(clamped)
        youtubeController?.setPlaybackSpeed(clamped)
        viewModelScope.launch {
            prefsDataStore.setPlaybackSpeed(clamped)
        }
    }

    fun setCrossfadeSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        playbackController.setCrossfadeSec(clamped)
        viewModelScope.launch {
            prefsDataStore.setCrossfadeSec(clamped)
        }
    }

    fun setAppLanguage(language: AppLanguage) {
        viewModelScope.launch {
            prefsDataStore.setAppLanguage(language)
            _snackbarMessage.value = when (language) {
                AppLanguage.BANGLA -> "ভাষা বাংলা সেট করা হয়েছে"
                AppLanguage.ENGLISH -> "Language set to English"
                AppLanguage.SYSTEM -> "Following system language"
            }
        }
    }

    fun clearPlaybackError() {
        _youtubeSession.update { it.copy(embedState = it.embedState.copy(errorMessage = null)) }
        playbackController.clearError()
    }

    fun toggleLike(track: Track) {
        viewModelScope.launch {
            val likes = (likedTracksState.value as? UiState.Success)?.data.orEmpty()
            val isCurrentlyLiked = likes.any { it.trackId == track.id }
            val result = if (uid != null) {
                syncedRepo.toggleLikeTrack(uid, track, isCurrentlyLiked)
            } else {
                localGuestRepo.toggleLikeTrack(track, isCurrentlyLiked)
            }
            result
                .onSuccess {
                    _snackbarMessage.value = if (isCurrentlyLiked) {
                        "Removed from Liked Songs"
                    } else {
                        "Added to Liked Songs"
                    }
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to update liked songs"
                }
        }
    }

    fun createPlaylist(name: String, description: String, coverKey: String, initialTracks: List<String> = emptyList()) {
        viewModelScope.launch {
            val result = if (uid != null) {
                syncedRepo.createPlaylist(uid, name, description, coverKey, initialTracks)
            } else {
                localGuestRepo.createPlaylist(name, description, coverKey, initialTracks)
            }
            result
                .onSuccess { _snackbarMessage.value = "Created playlist \"$name\"" }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "Failed to create playlist" }
        }
    }

    fun addTrackToPlaylist(playlist: SyncedPlaylist, track: Track) {
        viewModelScope.launch {
            if (playlist.trackIds.contains(track.id)) {
                _snackbarMessage.value = "Already in \"${playlist.name}\""
                return@launch
            }
            val updated = playlist.trackIds + track.id
            val result = if (uid != null) {
                syncedRepo.updatePlaylistTracks(uid, playlist.id, updated)
            } else {
                localGuestRepo.updatePlaylistTracks(playlist.id, updated)
            }
            result
                .onSuccess {
                    _snackbarMessage.value = "Added \"${track.title}\" to ${playlist.name}"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to update playlist"
                }
        }
    }

    fun removeTrackFromPlaylist(playlist: SyncedPlaylist, trackId: String) {
        viewModelScope.launch {
            val updated = playlist.trackIds.filterNot { it == trackId }
            val result = if (uid != null) {
                syncedRepo.updatePlaylistTracks(uid, playlist.id, updated)
            } else {
                localGuestRepo.updatePlaylistTracks(playlist.id, updated)
            }
            result.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Failed to remove track"
            }
        }
    }

    fun deletePlaylist(playlist: SyncedPlaylist) {
        viewModelScope.launch {
            val result = if (uid != null) {
                syncedRepo.deletePlaylist(uid, playlist.id)
            } else {
                localGuestRepo.deletePlaylist(playlist.id)
            }
            result
                .onSuccess { _snackbarMessage.value = "Deleted \"${playlist.name}\"" }
                .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "Failed to delete playlist" }
        }
    }

    fun removeOfflineTrack(trackId: String) {
        viewModelScope.launch {
            playbackController.removeTrackById(trackId)
            downloadManager.removeOfflineTrack(trackId)
            _snackbarMessage.value = "Removed imported audio from SoundPulse"
        }
    }

    fun deleteTrackFromApp(track: Track) {
        viewModelScope.launch {
            playbackController.removeTrackById(track.id)
            if (track.isImportedLocalTrack) {
                downloadManager.removeOfflineTrack(track.id)
            } else {
                prefsDataStore.hideTrackId(track.id)
            }
            _snackbarMessage.value = "Removed \"${track.title}\" from SoundPulse"
        }
    }

    fun deleteTrackFromPhoneStorage(track: Track) {
        if (!track.isPhoneMediaStoreTrack) {
            deleteTrackFromApp(track)
            return
        }
        viewModelScope.launch {
            when (val result = deviceAudioScanner.deletePhoneAudioFile(track)) {
                is PhoneDeleteResult.Deleted -> {
                    finalizePhoneTrackRemoval(track)
                }
                is PhoneDeleteResult.RequiresUserConsent -> {
                    _pendingPhoneDeleteConsent.value = track to result.intentSender
                }
                is PhoneDeleteResult.Failed -> {
                    _snackbarMessage.value = result.reason
                }
            }
        }
    }

    fun consumePendingPhoneDeleteConsent() {
        _pendingPhoneDeleteConsent.value = null
    }

    fun onPhoneDeleteConsentResult(track: Track, approved: Boolean) {
        _pendingPhoneDeleteConsent.value = null
        if (!approved) {
            _snackbarMessage.value = "Phone file deletion cancelled"
            return
        }
        viewModelScope.launch {
            deviceAudioScanner.finalizeQDeleteIfNeeded(track)
            finalizePhoneTrackRemoval(track)
        }
    }

    private fun finalizePhoneTrackRemoval(track: Track) {
        playbackController.removeTrackById(track.id)
        _deviceTracks.update { current -> current.filterNot { it.id == track.id } }
        _snackbarMessage.value = "Deleted \"${track.title}\" from phone storage"
    }

    fun restoreHiddenSongs() {
        viewModelScope.launch {
            prefsDataStore.restoreHiddenTracks()
            _snackbarMessage.value = "Restored built-in & hidden songs"
        }
    }

    fun importLocalAudioUri(uri: Uri) {
        viewModelScope.launch {
            downloadManager.importLocalAudio(uri)
                .onSuccess { entity ->
                    _snackbarMessage.value = "Imported \"${entity.title}\" to your library"
                }
                .onFailure { err ->
                    _snackbarMessage.value = err.localizedMessage ?: "Failed to import audio file"
                }
        }
    }

    fun clearImportedAudio() {
        viewModelScope.launch {
            downloadManager.clearAllDownloads()
            _snackbarMessage.value = "Cleared imported audio cache"
        }
    }

    fun setOfflineOnlyMode(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.setOfflineOnlyMode(enabled)
            _snackbarMessage.value = if (enabled) {
                "Offline Mode enabled — playing device & imported tracks only"
            } else {
                "All audio sources enabled"
            }
        }
    }

    fun setWifiQuality(quality: StreamQuality) {
        playbackController.setStreamQuality(quality)
        viewModelScope.launch {
            prefsDataStore.updateGuestAudioSettings(wifiQuality = quality)
            if (uid != null) {
                syncedRepo.updateAudioSettings(uid, wifiQuality = quality)
            }
        }
    }

    fun setCellularQuality(quality: StreamQuality) {
        viewModelScope.launch {
            prefsDataStore.updateGuestAudioSettings(cellularQuality = quality)
            if (uid != null) {
                syncedRepo.updateAudioSettings(uid, cellularQuality = quality)
            }
        }
    }

    fun setEqualizerPreset(preset: EqualizerPreset) {
        val current = playbackController.uiState.value.equalizerState
        val updated = if (preset == EqualizerPreset.CUSTOM) {
            current.copy(preset = preset)
        } else {
            current.copy(
                enabled = true,
                preset = preset,
                bandLevelsMb = preset.bandOffsetsMb,
                bassBoostStrength = preset.bassBoostStrength,
                virtualizerStrength = preset.virtualizerStrength
            )
        }
        playbackController.applyEqualizerState(updated)
        viewModelScope.launch {
            prefsDataStore.saveEqualizerState(updated)
            if (uid != null) {
                syncedRepo.updateAudioSettings(uid, equalizerPreset = preset)
            }
        }
    }

    fun setEqualizerEnabled(enabled: Boolean) {
        val updated = playbackController.uiState.value.equalizerState.copy(enabled = enabled)
        playbackController.applyEqualizerState(updated)
        viewModelScope.launch {
            prefsDataStore.saveEqualizerState(updated)
        }
    }

    fun setEqualizerBand(bandIndex: Int, levelMb: Int) {
        val current = playbackController.uiState.value.equalizerState
        val clamped = levelMb.coerceIn(current.minLevelMb, current.maxLevelMb)
        val updatedBands = current.bandLevelsMb.toMutableList().apply {
            while (size <= bandIndex) add(0)
            this[bandIndex] = clamped
        }
        val updated = current.copy(
            enabled = true,
            preset = EqualizerPreset.CUSTOM,
            bandLevelsMb = updatedBands
        )
        playbackController.applyEqualizerState(updated)
        viewModelScope.launch {
            prefsDataStore.saveEqualizerState(updated)
        }
    }

    fun setBassBoost(strength: Int) {
        val current = playbackController.uiState.value.equalizerState
        val updated = current.copy(
            enabled = true,
            preset = EqualizerPreset.CUSTOM,
            bassBoostStrength = strength.coerceIn(0, 1000)
        )
        playbackController.applyEqualizerState(updated)
        viewModelScope.launch {
            prefsDataStore.saveEqualizerState(updated)
        }
    }

    fun setVirtualizer(strength: Int) {
        val current = playbackController.uiState.value.equalizerState
        val updated = current.copy(
            enabled = true,
            preset = EqualizerPreset.CUSTOM,
            virtualizerStrength = strength.coerceIn(0, 1000)
        )
        playbackController.applyEqualizerState(updated)
        viewModelScope.launch {
            prefsDataStore.saveEqualizerState(updated)
        }
    }

    fun setGaplessPlayback(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.updateGuestAudioSettings(gaplessPlayback = enabled)
            if (uid != null) {
                syncedRepo.updateAudioSettings(uid, gaplessPlayback = enabled)
            }
        }
    }

    fun setDarkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.setDarkThemeEnabled(enabled)
            if (uid != null) {
                syncedRepo.updateAudioSettings(uid, darkThemeEnabled = enabled)
            }
        }
    }

    fun setAppThemeStyle(style: AppThemeStyle) {
        viewModelScope.launch {
            prefsDataStore.setAppThemeStyle(style)
            if (uid != null && style != AppThemeStyle.AUTO_ARTWORK) {
                syncedRepo.updateAudioSettings(uid, darkThemeEnabled = style.isDark)
            }
            _snackbarMessage.value = "Theme: ${style.displayName}"
        }
    }

    fun setAutoArtworkThemeEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.setAutoArtworkThemeEnabled(enabled)
            _snackbarMessage.value = if (enabled) {
                "Auto Song-Art Theme enabled"
            } else {
                "Manual theme restored"
            }
        }
    }

    fun setPlayerGlowEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.setPlayerGlowEnabled(enabled)
        }
    }

    fun setBackgroundPlayEnabled(enabled: Boolean) {
        viewModelScope.launch {
            prefsDataStore.setBackgroundPlayEnabled(enabled)
            _snackbarMessage.value = if (enabled) {
                "Background video playback enabled"
            } else {
                "Background playback paused when leaving app"
            }
        }
    }

    fun refreshAudioDevices() = audioOutputManager.refreshDevices()
    fun openBluetoothSettings(context: android.content.Context) = audioOutputManager.openBluetoothSettings(context)
    fun openMediaOutputSwitcher(context: android.content.Context) = audioOutputManager.openMediaOutputSwitcher(context)

    fun onVersionRowTapped() {
        if (developerModeUnlocked.value && ownerUnlocked.value) {
            _snackbarMessage.value = "Developer & Owner Mode is already unlocked."
            return
        }
        versionTapCount++
        val remaining = DEV_UNLOCK_TAP_COUNT - versionTapCount
        when {
            remaining <= 0 -> {
                versionTapCount = 0
                _showDeveloperPasscodePrompt.value = true
            }
            remaining <= 4 -> {
                _snackbarMessage.value = "You are now $remaining step${if (remaining == 1) "" else "s"} away from Developer unlock."
            }
        }
    }

    fun requestDeveloperPasscodePrompt() {
        _showDeveloperPasscodePrompt.value = true
    }

    fun dismissDeveloperPasscodePrompt() {
        _showDeveloperPasscodePrompt.value = false
    }

    fun submitDeveloperPasscode(passcode: String): Boolean {
        return if (CreatorIdentity.verifyDeveloperPasscode(passcode)) {
            viewModelScope.launch {
                prefsDataStore.setOwnerUnlocked(true)
                _showDeveloperPasscodePrompt.value = false
                _snackbarMessage.value = "Developer & Owner Mode unlocked!"
            }
            true
        } else {
            false
        }
    }

    fun setDeveloperModeEnabled(enabled: Boolean) {
        versionTapCount = 0
        viewModelScope.launch {
            prefsDataStore.setDeveloperModeUnlocked(enabled)
            _snackbarMessage.value = if (enabled) {
                "Developer Mode enabled"
            } else {
                "Developer Mode hidden & locked"
            }
        }
    }

    fun publishAppRelease(
        versionCode: Long,
        versionName: String,
        changelog: String,
        downloadUrl: String,
        fileSizeMb: Double,
        apkSha256: String?,
        forceUpdate: Boolean,
        onComplete: (Boolean, String?) -> Unit
    ) {
        viewModelScope.launch {
            _isPublishingRelease.value = true
            telemetryRepo.publishAppRelease(
                versionCode = versionCode,
                versionName = versionName,
                changelog = changelog,
                downloadUrl = downloadUrl,
                fileSizeMb = fileSizeMb,
                apkSha256 = apkSha256,
                forceUpdate = forceUpdate
            ).onSuccess {
                _snackbarMessage.value = "Published SoundPulse v$versionName update to all users"
                onComplete(true, null)
            }.onFailure { err ->
                val msg = err.localizedMessage ?: "Failed to publish update"
                _snackbarMessage.value = msg
                onComplete(false, msg)
            }
            _isPublishingRelease.value = false
        }
    }

    suspend fun shouldNotifyNewRelease(versionCode: Long): Boolean {
        val lastNotified = prefsDataStore.getLastNotifiedReleaseCode()
        if (versionCode > lastNotified) {
            prefsDataStore.markReleaseNotified(versionCode)
            return true
        }
        return false
    }

    fun showMessage(message: String) {
        _snackbarMessage.value = message
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun unwrapFirestoreError(error: Throwable): FirebaseFirestoreException? =
        generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()

    private var lastSleepAnchorTrackId: String? = null

    override fun onCleared() {
        super.onCleared()
        sleepTimerJob?.cancel()
        recognitionJob?.cancel()
        YouTubeBackgroundService.stop(appContext)
        playbackController.release()
        audioOutputManager.release()
    }

    private companion object {
        const val TAG = "MusicViewModel"
        const val STOP_TIMEOUT_MS = 5000L
        const val DEV_UNLOCK_TAP_COUNT = 7
    }
}
