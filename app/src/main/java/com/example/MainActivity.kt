package com.example

import android.Manifest
import android.app.Activity
import android.app.SearchManager
import android.appwidget.AppWidgetManager
import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioManager
import android.net.Uri
import android.os.Build
import android.os.Bundle
import android.provider.MediaStore
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.LibraryMusic
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.example.data.AppUpdateHelper
import com.example.data.CreatorIdentity
import com.example.data.local.AudioPreferencesDataStore
import com.example.data.local.DeviceAudioScanner
import com.example.data.local.LocalGuestLibraryRepository
import com.example.data.local.OfflineDownloadManager
import com.example.data.local.SoundPulseDatabase
import com.example.data.remote.AppTelemetryRepository
import com.example.data.remote.LyricsRepository
import com.example.data.remote.OnlineMusicRepository
import com.example.data.remote.SyncedLibraryRepository
import androidx.credentials.CredentialManager
import com.example.firebase.SoundPulseAnalytics
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.isFirebaseInitialized
import com.example.firebase.onGoogleSignInClicked
import com.example.firebase.safeFirebaseAuth
import com.example.firebase.safeFirebaseFirestore
import com.example.firebase.signOut
import com.example.media.AudioOutputManager
import com.example.media.FloatingLyricsBridge
import com.example.media.FloatingLyricsService
import com.example.media.GoogleSongSearchHelper
import com.example.media.GoogleSongSearchLaunchResult
import com.example.media.PlaybackController
import com.example.media.YouTubeEmbeddedPlayerHolder
import com.example.model.AppReleaseInfo
import com.example.model.LrcParser
import com.example.model.LyricsUiState
import com.example.model.Track
import com.example.ui.components.AddToPlaylistSheet
import com.example.ui.components.AppUpdateDialog
import com.example.ui.components.AudioOutputSheet
import com.example.ui.components.CreatePlaylistDialog
import com.example.ui.components.CreatorProofSheet
import com.example.ui.components.DeleteTrackDialog
import com.example.ui.components.FullPlayerSheet
import com.example.ui.components.MiniPlayerBar
import com.example.ui.components.QueueManagerSheet
import com.example.ui.components.SleepTimerSheet
import com.example.ui.components.SongRecognizerSheet
import com.example.ui.components.StudioEqualizerSheet
import com.example.ui.components.ThemeStudioSheet
import com.example.ui.components.YouTubePlaylistDetailSheet
import com.example.ui.components.YouTubeSignInDialog
import com.example.ui.screens.AudioSettingsScreen
import com.example.ui.screens.DeveloperPasscodeDialog
import com.example.ui.screens.ExploreScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.LibraryScreen
import com.example.ui.screens.OnlineSearchScreen
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPlayerGlowEnabled
import com.example.ui.theme.LocalPulseGlowColors
import com.example.ui.theme.SoundPulseTheme
import com.example.ui.theme.resolveAppStrings
import com.example.viewmodel.MusicViewModel
import com.example.viewmodel.UiState
import com.example.widget.SoundPulseWidgetProvider
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestore

private const val ROUTE_SETTINGS = "settings"

private enum class AppTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", R.string.nav_home, Icons.Rounded.Home, Icons.Outlined.Home),
    EXPLORE("explore", R.string.nav_explore, Icons.Rounded.Explore, Icons.Outlined.Explore),
    SEARCH("search", R.string.nav_search, Icons.Rounded.Search, Icons.Outlined.Search),
    LIBRARY("library", R.string.nav_library, Icons.Rounded.LibraryMusic, Icons.Outlined.LibraryMusic)
}

class MainActivity : ComponentActivity() {
    private val pendingExternalIntent = kotlinx.coroutines.flow.MutableStateFlow<Intent?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        volumeControlStream = AudioManager.STREAM_MUSIC
        pendingExternalIntent.value = intent

        setContent {
            val externalIntent by pendingExternalIntent.collectAsStateWithLifecycle()
            SoundPulseRoot(
                externalIntent = externalIntent,
                onExternalIntentConsumed = { pendingExternalIntent.value = null }
            )
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        pendingExternalIntent.value = intent
    }
}

@Composable
private fun SoundPulseRoot(
    externalIntent: Intent?,
    onExternalIntentConsumed: () -> Unit
) {
    val context = LocalContext.current
    val auth = remember(context) { safeFirebaseAuth(context) }
    if (auth != null) {
        val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
        key(currentUser?.uid ?: "guest") {
            SoundPulseApp(
                user = currentUser,
                externalIntent = externalIntent,
                onExternalIntentConsumed = onExternalIntentConsumed
            )
        }
    } else {
        SoundPulseApp(
            user = null,
            externalIntent = externalIntent,
            onExternalIntentConsumed = onExternalIntentConsumed
        )
    }
}

@Composable
private fun SoundPulseApp(
    user: FirebaseUser?,
    externalIntent: Intent?,
    onExternalIntentConsumed: () -> Unit
) {
    val context = LocalContext.current
    val sessionKey = user?.uid ?: "guest"
    val isSignedIn = user != null

    val viewModel: MusicViewModel = viewModel(
        key = sessionKey,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val db = safeFirebaseFirestore(app)
                val auth = safeFirebaseAuth(app)
                val roomDb = SoundPulseDatabase.getInstance(app)
                val downloadManager = OfflineDownloadManager(app, roomDb.offlineDao())
                val localGuestRepo = LocalGuestLibraryRepository(roomDb.offlineDao())
                val deviceAudioScanner = DeviceAudioScanner(app)
                val prefsDataStore = AudioPreferencesDataStore(app)
                val audioOutputManager = AudioOutputManager(app)
                lateinit var vmRef: MusicViewModel
                val playbackController = PlaybackController(app) { startedTrack ->
                    vmRef.onTrackStartedPlayback(startedTrack)
                }
                vmRef = MusicViewModel(
                    context = app,
                    currentUserId = user?.uid,
                    displayName = user?.displayName ?: "Local Listener",
                    email = user?.email,
                    photoUrl = user?.photoUrl?.toString(),
                    syncedRepo = SyncedLibraryRepository(db, auth),
                    telemetryRepo = AppTelemetryRepository(db, prefsDataStore, auth),
                    localGuestRepo = localGuestRepo,
                    deviceAudioScanner = deviceAudioScanner,
                    onlineMusicRepo = OnlineMusicRepository(),
                    lyricsRepo = LyricsRepository(app),
                    downloadManager = downloadManager,
                    prefsDataStore = prefsDataStore,
                    playbackController = playbackController,
                    audioOutputManager = audioOutputManager
                )
                vmRef
            }
        }
    )

    val darkTheme by viewModel.darkThemeEnabled.collectAsStateWithLifecycle()
    val appThemeStyle by viewModel.appThemeStyle.collectAsStateWithLifecycle()
    val playerGlowEnabled by viewModel.playerGlowEnabled.collectAsStateWithLifecycle()
    val dynamicArtworkColors by viewModel.dynamicArtworkColors.collectAsStateWithLifecycle()
    val backgroundPlayEnabled by viewModel.backgroundPlayEnabled.collectAsStateWithLifecycle()
    val playbackSpeed by viewModel.playbackSpeed.collectAsStateWithLifecycle()
    val crossfadeSec by viewModel.crossfadeSec.collectAsStateWithLifecycle()
    val sleepTimerState by viewModel.sleepTimerState.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val offlineOnlyMode by viewModel.offlineOnlyMode.collectAsStateWithLifecycle()
    val hasAudioPermission by viewModel.hasAudioPermission.collectAsStateWithLifecycle()
    val isScanningDevice by viewModel.isScanningDevice.collectAsStateWithLifecycle()
    val playbackState by viewModel.playbackState.collectAsStateWithLifecycle()
    val audioOutputState by viewModel.audioOutputState.collectAsStateWithLifecycle()
    val offlineTracks by viewModel.offlineTracks.collectAsStateWithLifecycle()
    val userProfileState by viewModel.userProfileState.collectAsStateWithLifecycle()
    val playlistsState by viewModel.playlistsState.collectAsStateWithLifecycle()
    val likedTracksState by viewModel.likedTracksState.collectAsStateWithLifecycle()
    val historyState by viewModel.historyState.collectAsStateWithLifecycle()
    val allTracks by viewModel.allPlayableTracks.collectAsStateWithLifecycle()
    val hiddenTrackIds by viewModel.hiddenTrackIds.collectAsStateWithLifecycle()
    val pendingPhoneDelete by viewModel.pendingPhoneDeleteConsent.collectAsStateWithLifecycle()
    val onlineSearchResults by viewModel.onlineSearchResults.collectAsStateWithLifecycle()
    val trendingOnlineTracks by viewModel.trendingOnlineTracks.collectAsStateWithLifecycle()
    val isSearchingOnline by viewModel.isSearchingOnline.collectAsStateWithLifecycle()
    val onlineSearchError by viewModel.onlineSearchError.collectAsStateWithLifecycle()
    val savedYouTubePlaylists by viewModel.savedYouTubePlaylists.collectAsStateWithLifecycle()
    val onlinePlaylistResults by viewModel.onlinePlaylistResults.collectAsStateWithLifecycle()
    val isSearchingPlaylists by viewModel.isSearchingPlaylists.collectAsStateWithLifecycle()
    val onlinePlaylistError by viewModel.onlinePlaylistError.collectAsStateWithLifecycle()
    val activeYouTubePlaylist by viewModel.activeYouTubePlaylist.collectAsStateWithLifecycle()
    val activeYouTubePlaylistTracks by viewModel.activeYouTubePlaylistTracks.collectAsStateWithLifecycle()
    val isLoadingPlaylistTracks by viewModel.isLoadingPlaylistTracks.collectAsStateWithLifecycle()
    val playlistDetailError by viewModel.playlistDetailError.collectAsStateWithLifecycle()
    val lyricsState by viewModel.lyricsState.collectAsStateWithLifecycle()
    val songRecognitionState by viewModel.songRecognitionState.collectAsStateWithLifecycle()
    var showSongRecognizerSheet by remember { mutableStateOf(false) }
    val isFloatingLyricsActive by FloatingLyricsBridge.isRunning.collectAsStateWithLifecycle()
    var showOverlayPermissionDialog by remember { mutableStateOf(false) }
    var pendingStartOverlayAfterPerm by remember { mutableStateOf(false) }
    var pendingOverlayPayload by remember { mutableStateOf<Triple<String, String, String>?>(null) }
    val appMetrics by viewModel.appMetrics.collectAsStateWithLifecycle()
    val creatorInstallRecords by viewModel.creatorInstallRecords.collectAsStateWithLifecycle()
    val installId by viewModel.installId.collectAsStateWithLifecycle()
    val developerModeUnlocked by viewModel.developerModeUnlocked.collectAsStateWithLifecycle()
    val ownerUnlocked by viewModel.ownerUnlocked.collectAsStateWithLifecycle()
    val showDeveloperPasscodePrompt by viewModel.showDeveloperPasscodePrompt.collectAsStateWithLifecycle()
    val latestRelease by viewModel.latestRelease.collectAsStateWithLifecycle()
    val availableUpdate by viewModel.availableUpdate.collectAsStateWithLifecycle()
    val isPublishingRelease by viewModel.isPublishingRelease.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val certificateInfo = remember(context, installId, user?.email, user?.isEmailVerified, ownerUnlocked) {
        CreatorIdentity.loadCertificateInfo(
            context = context,
            installId = installId,
            signedInEmail = user?.email,
            isEmailVerified = user?.isEmailVerified == true,
            ownerUnlockedByPasscode = ownerUnlocked
        )
    }

    val likedIds = remember(likedTracksState) {
        (likedTracksState as? UiState.Success)?.data?.map { it.trackId }?.toSet() ?: emptySet()
    }
    val offlineIds = remember(offlineTracks) {
        offlineTracks.map { it.trackId }.toSet()
    }
    val playlists = remember(playlistsState) {
        (playlistsState as? UiState.Success)?.data ?: emptyList()
    }

    val snackbarHostState = remember { SnackbarHostState() }
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val coroutineScope = rememberCoroutineScope()
    var isOwnerSigningIn by remember { mutableStateOf(false) }
    var ownerSignInError by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (isFirebaseInitialized(context)) {
            SoundPulseAnalytics.logAppOpen()
        }
    }
    LaunchedEffect(user?.uid) {
        if (isFirebaseInitialized(context)) {
            SoundPulseAnalytics.setSignedInUser(user?.uid)
        }
    }

    val onConnectOwnerGoogleClick: () -> Unit = {
        ownerSignInError = null
        isOwnerSigningIn = true
        onGoogleSignInClicked(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                isOwnerSigningIn = false
                ownerSignInError = null
                SoundPulseAnalytics.logGoogleSignIn("google")
                viewModel.showMessage("Signed in with Google")
            },
            onAuthError = { err ->
                isOwnerSigningIn = false
                ownerSignInError = err
                viewModel.showMessage(err)
            },
            scope = coroutineScope,
            onAuthCancelled = {
                isOwnerSigningIn = false
            }
        )
    }

    val onOwnerSignOutClick: () -> Unit = {
        ownerSignInError = null
        signOut(
            credentialManager = credentialManager,
            scope = coroutineScope,
            onSignOutComplete = {
                viewModel.showMessage("Signed out")
            }
        )
    }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }
    LaunchedEffect(playbackState.errorMessage) {
        val err = playbackState.errorMessage
        if (err != null) {
            snackbarHostState.showSnackbar(err)
            viewModel.clearPlaybackError()
        }
    }

    var showFullPlayer by remember { mutableStateOf(false) }
    var openPlayerInLyricsMode by remember { mutableStateOf(false) }
    var showYouTubeSignInDialog by remember { mutableStateOf(false) }

    val youTubePlayerHolder = remember(context) {
        YouTubeEmbeddedPlayerHolder(
            context = context,
            onVideoEnded = { viewModel.onYouTubeVideoEnded() },
            onSignInRequested = { showYouTubeSignInDialog = true }
        )
    }

    val youtubeEmbedState by youTubePlayerHolder.embedState.collectAsStateWithLifecycle()

    DisposableEffect(youTubePlayerHolder) {
        viewModel.attachYouTubeController(youTubePlayerHolder)
        onDispose {
            youTubePlayerHolder.release()
        }
    }

    LaunchedEffect(youTubePlayerHolder, backgroundPlayEnabled) {
        youTubePlayerHolder.setBackgroundPlaybackEnabled(backgroundPlayEnabled)
    }

    LaunchedEffect(youTubePlayerHolder, viewModel) {
        youTubePlayerHolder.embedState.collect { embedState ->
            viewModel.updateYouTubeEmbedState(embedState)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.openFullPlayerEvents.collect {
            openPlayerInLyricsMode = false
            showFullPlayer = true
        }
    }

    var updateDialogDismissed by remember(availableUpdate?.versionCode) { mutableStateOf(false) }

    LaunchedEffect(availableUpdate?.versionCode) {
        val update = availableUpdate ?: return@LaunchedEffect
        if (viewModel.shouldNotifyNewRelease(update.versionCode)) {
            AppUpdateHelper.showUpdateNotification(context, update)
        }
    }

    val handleDownloadUpdate: (AppReleaseInfo) -> Unit = { release ->
        AppUpdateHelper.startUpdateDownload(context, release)
            .onSuccess { msg -> viewModel.showMessage(msg) }
            .onFailure { err -> viewModel.showMessage(err.localizedMessage ?: "Failed to start update download") }
    }

    val handleOpenReleaseInBrowser: (AppReleaseInfo) -> Unit = { release ->
        AppUpdateHelper.openReleaseInBrowser(context, release.downloadUrl)
            .onSuccess { msg -> viewModel.showMessage(msg) }
            .onFailure { err -> viewModel.showMessage(err.localizedMessage ?: "Could not open update link") }
    }

    val audioScanPerm = remember { DeviceAudioScanner.requiredPermission() }

    val startupPermissionsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { results ->
        val audioGranted = results[audioScanPerm] == true ||
            ContextCompat.checkSelfPermission(context, audioScanPerm) == PackageManager.PERMISSION_GRANTED
        if (audioGranted) {
            viewModel.refreshAudioPermissionAndScan(showToast = true)
        }
        viewModel.refreshAudioDevices()
    }

    val audioScanLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            viewModel.refreshAudioPermissionAndScan(showToast = true)
        } else {
            viewModel.refreshAudioPermissionAndScan(showToast = false)
        }
    }

    val bluetoothPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) {
        viewModel.refreshAudioDevices()
    }

    val openSongRecognizer: () -> Unit = {
        showSongRecognizerSheet = true
    }

    val launchGoogleSongSearch: () -> Unit = {
        viewModel.pausePlaybackIfPlaying()
        viewModel.cancelSongRecognition()
        showSongRecognizerSheet = false
        when (val result = GoogleSongSearchHelper.launchGoogleSongSearch(context)) {
            GoogleSongSearchLaunchResult.LaunchedSongSearch -> Unit
            GoogleSongSearchLaunchResult.LaunchedVoiceFallback -> {
                viewModel.showMessage("Tap the song icon or say \"What's this song?\"")
            }
            is GoogleSongSearchLaunchResult.Unavailable -> {
                viewModel.showMessage(result.reason)
                showSongRecognizerSheet = true
            }
        }
    }

    LaunchedEffect(Unit) {
        val toRequest = buildList {
            if (ContextCompat.checkSelfPermission(context, audioScanPerm) != PackageManager.PERMISSION_GRANTED) {
                add(audioScanPerm)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.POST_NOTIFICATIONS)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S &&
                ContextCompat.checkSelfPermission(context, Manifest.permission.BLUETOOTH_CONNECT) != PackageManager.PERMISSION_GRANTED
            ) {
                add(Manifest.permission.BLUETOOTH_CONNECT)
            }
        }
        if (toRequest.isNotEmpty()) {
            startupPermissionsLauncher.launch(toRequest.toTypedArray())
        } else {
            viewModel.refreshAudioPermissionAndScan(showToast = false)
            viewModel.refreshAudioDevices()
        }
    }

    // Automatically re-scan phone memory and Bluetooth battery whenever user returns to SoundPulse
    val lifecycleOwner = LocalLifecycleOwner.current
    DisposableEffect(lifecycleOwner, youTubePlayerHolder) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    viewModel.refreshAudioPermissionAndScan(showToast = false)
                    viewModel.refreshAudioDevices()
                    youTubePlayerHolder.onHostResume()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    youTubePlayerHolder.onHostPause()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val onScanPhoneMusic: () -> Unit = {
        if (ContextCompat.checkSelfPermission(context, audioScanPerm) == PackageManager.PERMISSION_GRANTED) {
            viewModel.scanDeviceMusic(showToast = true)
        } else {
            audioScanLauncher.launch(audioScanPerm)
        }
    }

    // Zero-permission SAF audio importer
    val audioImportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument()
    ) { uri ->
        uri?.let { viewModel.importLocalAudioUri(it) }
    }

    var showAudioOutputSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showThemeStudioSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showCreatorProofSheet by remember { mutableStateOf(false) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var trackForPlaylistSheet by remember { mutableStateOf<Track?>(null) }
    var trackPendingDeleteConfirm by remember { mutableStateOf<Track?>(null) }
    var activePhoneDeleteTrack by remember { mutableStateOf<Track?>(null) }

    val phoneDeleteLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        val track = activePhoneDeleteTrack
        activePhoneDeleteTrack = null
        if (track != null) {
            viewModel.onPhoneDeleteConsentResult(track, result.resultCode == Activity.RESULT_OK)
        }
    }

    LaunchedEffect(pendingPhoneDelete) {
        val pending = pendingPhoneDelete ?: return@LaunchedEffect
        activePhoneDeleteTrack = pending.first
        viewModel.consumePendingPhoneDeleteConsent()
        phoneDeleteLauncher.launch(IntentSenderRequest.Builder(pending.second).build())
    }

    BackHandler(
        enabled = showSongRecognizerSheet || showFullPlayer || showAudioOutputSheet || showEqualizerSheet || showThemeStudioSheet ||
            showSleepTimerSheet || showQueueSheet || showCreatorProofSheet || trackForPlaylistSheet != null
    ) {
        when {
            showSongRecognizerSheet -> {
                showSongRecognizerSheet = false
                viewModel.cancelSongRecognition()
            }
            showSleepTimerSheet -> showSleepTimerSheet = false
            showQueueSheet -> showQueueSheet = false
            showEqualizerSheet -> showEqualizerSheet = false
            showThemeStudioSheet -> showThemeStudioSheet = false
            showAudioOutputSheet -> showAudioOutputSheet = false
            showCreatorProofSheet -> showCreatorProofSheet = false
            trackForPlaylistSheet != null -> trackForPlaylistSheet = null
            showFullPlayer -> showFullPlayer = false
        }
    }

    val navController = rememberNavController()
    val backStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = backStackEntry?.destination?.route ?: AppTab.HOME.route
    val isSettingsRoute = currentRoute == ROUTE_SETTINGS
    val openSettings: () -> Unit = {
        navController.navigate(ROUTE_SETTINGS) {
            launchSingleTop = true
        }
    }

    val voiceSearchLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK) {
            val spoken = result.data
                ?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)
                ?.firstOrNull()
                ?.trim()
            if (!spoken.isNullOrBlank()) {
                viewModel.playFromVoiceQuery(spoken)
            } else {
                viewModel.showMessage("Could not hear a song name. Please try again.")
            }
        }
    }

    val launchGoogleVoiceSearch: () -> Unit = {
        val voiceIntent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, "Say a song name, artist, or Bangla/English title")
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            voiceSearchLauncher.launch(voiceIntent)
        } catch (_: ActivityNotFoundException) {
            viewModel.showMessage("Google Voice search unavailable — use Search tab instead.")
            navController.navigate(AppTab.SEARCH.route) { launchSingleTop = true }
        }
    }

    LaunchedEffect(externalIntent) {
        val incoming = externalIntent ?: return@LaunchedEffect
        val action = incoming.action.orEmpty()
        var handled = false
        when (action) {
            MediaStore.INTENT_ACTION_MEDIA_PLAY_FROM_SEARCH -> {
                val query = incoming.getStringExtra(SearchManager.QUERY)?.trim()
                    ?: incoming.getStringExtra(MediaStore.EXTRA_MEDIA_TITLE)?.trim()
                    ?: incoming.getStringExtra(MediaStore.EXTRA_MEDIA_ARTIST)?.trim()
                if (!query.isNullOrBlank()) {
                    viewModel.playFromVoiceQuery(query)
                    handled = true
                }
            }
            Intent.ACTION_SEND -> {
                val shared = incoming.getStringExtra(Intent.EXTRA_TEXT)?.trim().orEmpty()
                if (shared.isNotBlank()) {
                    if (OnlineMusicRepository.extractYouTubeVideoId(shared) != null) {
                        viewModel.playYouTubeLink(shared)
                    } else {
                        viewModel.playFromVoiceQuery(shared)
                    }
                    handled = true
                }
            }
            Intent.ACTION_VIEW -> {
                val viewUrl = incoming.dataString?.trim().orEmpty()
                if (viewUrl.isNotBlank() && OnlineMusicRepository.extractYouTubeVideoId(viewUrl) != null) {
                    viewModel.playYouTubeLink(viewUrl)
                    handled = true
                }
            }
        }
        if (handled || action.isNotBlank()) {
            onExternalIntentConsumed()
        }
    }

    val appStrings = remember(appLanguage) { resolveAppStrings(appLanguage) }
    val cyclePlaybackSpeed: () -> Unit = {
        val speeds = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val currentIdx = speeds.indexOfFirst { kotlin.math.abs(it - playbackSpeed) < 0.05f }
        val next = speeds[(currentIdx + 1) % speeds.size]
        viewModel.setPlaybackSpeed(next)
        viewModel.showMessage("Playback speed: ${next}x")
    }
    val pinWidgetToHome: () -> Unit = {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val awm = AppWidgetManager.getInstance(context)
            val provider = ComponentName(context, SoundPulseWidgetProvider::class.java)
            if (awm.isRequestPinAppWidgetSupported) {
                awm.requestPinAppWidget(provider, null, null)
            } else {
                viewModel.showMessage("Long-press your Home Screen -> Widgets -> SoundPulse")
            }
        } else {
            viewModel.showMessage("Long-press your Home Screen -> Widgets -> SoundPulse")
        }
    }

    CompositionLocalProvider(LocalAppStrings provides appStrings) {
    SoundPulseTheme(
        themeStyle = appThemeStyle,
        darkBaseForAuto = darkTheme,
        dynamicArtworkColors = dynamicArtworkColors,
        playerGlowEnabled = playerGlowEnabled
    ) {
        val (glowStart, glowEnd) = LocalPulseGlowColors.current
        val glowEnabled = LocalPlayerGlowEnabled.current
        val floatingAccentArgb = MaterialTheme.colorScheme.primary.toArgb()

        val resolveFloatingLines: () -> Pair<String, String> = {
            val activeTrack = playbackState.currentTrack
            val loaded = (lyricsState as? LyricsUiState.Loaded)?.result
            if (loaded != null && loaded.lines.isNotEmpty()) {
                val idx = LrcParser.activeLineIndex(
                    lines = loaded.lines,
                    positionMs = playbackState.positionMs,
                    offsetMs = loaded.offsetMs
                )
                val safeIdx = if (idx >= 0) idx else 0
                val primaryText = loaded.lines.getOrNull(safeIdx)?.text
                    ?: activeTrack?.title
                    ?: "SoundPulse"
                primaryText to ""
            } else {
                val title = activeTrack?.title ?: "SoundPulse"
                val artist = activeTrack?.artist.orEmpty()
                title to artist
            }
        }

        val toggleFloatingLyrics: () -> Unit = {
            if (isFloatingLyricsActive) {
                FloatingLyricsService.stop(context)
                viewModel.showMessage("Floating lyrics turned off")
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                showOverlayPermissionDialog = true
            } else {
                val (primaryText, secondaryText) = resolveFloatingLines()
                FloatingLyricsService.start(
                    context = context,
                    title = playbackState.currentTrack?.title ?: "SoundPulse",
                    primaryLine = primaryText,
                    secondaryLine = secondaryText,
                    isPlaying = playbackState.playing,
                    accentColorArgb = floatingAccentArgb
                )
                viewModel.showMessage("Floating lyrics active")
            }
        }

        val overlayLifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(overlayLifecycleOwner, pendingStartOverlayAfterPerm) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_RESUME && pendingStartOverlayAfterPerm) {
                    pendingStartOverlayAfterPerm = false
                    if (Build.VERSION.SDK_INT < Build.VERSION_CODES.M || Settings.canDrawOverlays(context)) {
                        val customPayload = pendingOverlayPayload
                        pendingOverlayPayload = null
                        if (customPayload != null) {
                            FloatingLyricsService.start(
                                context = context,
                                title = customPayload.first,
                                primaryLine = customPayload.second,
                                secondaryLine = customPayload.third,
                                isPlaying = playbackState.playing,
                                accentColorArgb = floatingAccentArgb
                            )
                        } else {
                            val (primaryText, secondaryText) = resolveFloatingLines()
                            FloatingLyricsService.start(
                                context = context,
                                title = playbackState.currentTrack?.title ?: "SoundPulse",
                                primaryLine = primaryText,
                                secondaryLine = secondaryText,
                                isPlaying = playbackState.playing,
                                accentColorArgb = floatingAccentArgb
                            )
                        }
                        viewModel.showMessage("Floating lyrics active")
                    } else {
                        pendingOverlayPayload = null
                    }
                }
            }
            overlayLifecycleOwner.lifecycle.addObserver(observer)
            onDispose { overlayLifecycleOwner.lifecycle.removeObserver(observer) }
        }

        LaunchedEffect(
            isFloatingLyricsActive,
            playbackState.currentTrack?.id,
            playbackState.playing,
            playbackState.positionMs / 400L,
            lyricsState,
            floatingAccentArgb
        ) {
            if (isFloatingLyricsActive) {
                val (primaryText, secondaryText) = resolveFloatingLines()
                FloatingLyricsService.update(
                    context = context,
                    title = playbackState.currentTrack?.title ?: "SoundPulse",
                    primaryLine = primaryText,
                    secondaryLine = secondaryText,
                    isPlaying = playbackState.playing,
                    accentColorArgb = floatingAccentArgb
                )
            }
        }

        val bgGlowFactor by animateFloatAsState(
            targetValue = if (glowEnabled) 1f else 0.35f,
            animationSpec = tween(420),
            label = "bgGlowFactor"
        )
        val isDarkActive = if (appThemeStyle == com.example.ui.theme.AppThemeStyle.AUTO_ARTWORK) darkTheme else appThemeStyle.isDark
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .background(
                    Brush.verticalGradient(
                        colors = listOf(
                            glowStart.copy(alpha = (if (isDarkActive) 0.16f else 0.18f) * bgGlowFactor),
                            Color.Transparent,
                            glowEnd.copy(alpha = (if (isDarkActive) 0.12f else 0.14f) * bgGlowFactor)
                        )
                    )
                )
        ) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpandedWidth = maxWidth >= 700.dp

                Scaffold(
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets.safeDrawing,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                    bottomBar = {
                        if (!isExpandedWidth && !isSettingsRoute) {
                            Column(modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)) {
                                AnimatedVisibility(
                                    visible = playbackState.currentTrack != null,
                                    enter = slideInVertically(
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioNoBouncy,
                                            stiffness = Spring.StiffnessMediumLow
                                        )
                                    ) { it / 2 } + fadeIn(tween(220)),
                                    exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(160))
                                ) {
                                    MiniPlayerBar(
                                        playbackState = playbackState,
                                        audioOutputState = audioOutputState,
                                        youTubePlayerHolder = youTubePlayerHolder,
                                        isFullPlayerVisible = showFullPlayer,
                                        onBarClick = {
                                            openPlayerInLyricsMode = false
                                            showFullPlayer = true
                                        },
                                        onPlayPauseClick = { viewModel.togglePlayPause() },
                                        onNextClick = { viewModel.skipNext() },
                                        onPreviousClick = { viewModel.skipPrevious() },
                                        onAudioOutputClick = { showAudioOutputSheet = true }
                                    )
                                }
                            NavigationBar(
                                containerColor = MaterialTheme.colorScheme.surface,
                                windowInsets = WindowInsets(0, 0, 0, 0)
                            ) {
                                AppTab.entries.forEach { tab ->
                                    val selected = currentRoute == tab.route
                                    val iconScale by animateFloatAsState(
                                        targetValue = if (selected) 1.14f else 1.0f,
                                        animationSpec = spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        ),
                                        label = "navIconScale_${tab.route}"
                                    )
                                    val tabLabel = when (tab) {
                                        AppTab.HOME -> appStrings.navHome
                                        AppTab.EXPLORE -> appStrings.navExplore
                                        AppTab.SEARCH -> appStrings.navSearch
                                        AppTab.LIBRARY -> appStrings.navLibrary
                                    }
                                    NavigationBarItem(
                                        selected = selected,
                                        modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                        onClick = {
                                            navController.navigate(tab.route) {
                                                popUpTo(navController.graph.startDestinationId) {
                                                    saveState = true
                                                }
                                                launchSingleTop = true
                                                restoreState = true
                                            }
                                        },
                                        icon = {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel,
                                                modifier = Modifier.scale(iconScale)
                                            )
                                        },
                                        label = {
                                            Text(
                                                text = tabLabel,
                                                maxLines = 1
                                            )
                                        },
                                        colors = NavigationBarItemDefaults.colors(
                                            selectedIconColor = MaterialTheme.colorScheme.primary,
                                            selectedTextColor = MaterialTheme.colorScheme.primary,
                                            indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                        )
                                    )
                                }
                            }
                        }
                    }
                }
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    if (isExpandedWidth && !isSettingsRoute) {
                        NavigationRail(
                            containerColor = MaterialTheme.colorScheme.surface,
                            modifier = Modifier.fillMaxHeight()
                        ) {
                            AppTab.entries.forEach { tab ->
                                val selected = currentRoute == tab.route
                                val tabLabel = when (tab) {
                                    AppTab.HOME -> appStrings.navHome
                                    AppTab.EXPLORE -> appStrings.navExplore
                                    AppTab.SEARCH -> appStrings.navSearch
                                    AppTab.LIBRARY -> appStrings.navLibrary
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = {
                                        navController.navigate(tab.route) {
                                            popUpTo(navController.graph.startDestinationId) {
                                                saveState = true
                                            }
                                            launchSingleTop = true
                                            restoreState = true
                                        }
                                    },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel
                                        )
                                    },
                                    label = { Text(tabLabel) },
                                    colors = NavigationRailItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f)
                                    )
                                )
                            }
                        }
                    }

                    Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                        NavHost(
                            navController = navController,
                            startDestination = AppTab.HOME.route,
                            enterTransition = {
                                fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { it / 14 }
                            },
                            exitTransition = {
                                fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { -it / 16 }
                            },
                            popEnterTransition = {
                                fadeIn(tween(260, easing = FastOutSlowInEasing)) +
                                    slideInHorizontally(tween(260, easing = FastOutSlowInEasing)) { -it / 14 }
                            },
                            popExitTransition = {
                                fadeOut(tween(180, easing = FastOutLinearInEasing)) +
                                    slideOutHorizontally(tween(220, easing = FastOutSlowInEasing)) { it / 14 }
                            }
                        ) {
                            composable(AppTab.HOME.route) {
                                HomeScreen(
                                    isSignedIn = isSignedIn,
                                    isYouTubeSignedIn = youtubeEmbedState.isYouTubeSignedIn,
                                    displayName = user?.displayName ?: "Listener",
                                    offlineOnlyMode = offlineOnlyMode,
                                    playbackState = playbackState,
                                    audioOutputState = audioOutputState,
                                    lyricsState = lyricsState,
                                    historyState = historyState,
                                    likedTrackIds = likedIds,
                                    allTracks = allTracks,
                                    availableUpdate = availableUpdate,
                                    onDownloadUpdate = handleDownloadUpdate,
                                    onGoogleSignInClick = onConnectOwnerGoogleClick,
                                    onYouTubeSignInClick = { showYouTubeSignInDialog = true },
                                    onToggleOfflineMode = viewModel::setOfflineOnlyMode,
                                    onOpenAudioOutput = {
                                        viewModel.refreshAudioDevices()
                                        showAudioOutputSheet = true
                                    },
                                    onOpenEqualizer = { showEqualizerSheet = true },
                                    onOpenFullPlayer = {
                                        openPlayerInLyricsMode = false
                                        showFullPlayer = true
                                    },
                                    onOpenLyrics = {
                                        openPlayerInLyricsMode = true
                                        showFullPlayer = true
                                    },
                                    onPlayPause = viewModel::togglePlayPause,
                                    onSkipNext = viewModel::skipNext,
                                    onOpenThemeStudio = { showThemeStudioSheet = true },
                                    onOpenSettings = openSettings,
                                    onOpenSongRecognizer = openSongRecognizer,
                                    onPlayTrack = viewModel::playTrack,
                                    onToggleLike = viewModel::toggleLike,
                                    onAddToPlaylistClick = { trackForPlaylistSheet = it },
                                    onPlayNextClick = viewModel::playNext,
                                    onAddToQueueClick = viewModel::addToQueue,
                                    onDeleteTrackClick = { trackPendingDeleteConfirm = it }
                                )
                            }
                            composable(AppTab.EXPLORE.route) {
                                ExploreScreen(
                                    allTracks = allTracks,
                                    playbackState = playbackState,
                                    likedTrackIds = likedIds,
                                    onPlayTrack = viewModel::playTrack,
                                    onToggleLike = viewModel::toggleLike,
                                    onAddToPlaylistClick = { trackForPlaylistSheet = it },
                                    onPlayNextClick = viewModel::playNext,
                                    onAddToQueueClick = viewModel::addToQueue,
                                    onDeleteTrackClick = { trackPendingDeleteConfirm = it },
                                    onOpenSettings = openSettings
                                )
                            }
                            composable(AppTab.SEARCH.route) {
                                OnlineSearchScreen(
                                    allTracks = allTracks,
                                    savedPlaylists = playlists,
                                    savedYouTubePlaylists = savedYouTubePlaylists,
                                    trendingOnlineTracks = trendingOnlineTracks,
                                    playbackState = playbackState,
                                    likedTrackIds = likedIds,
                                    onlineSearchResults = onlineSearchResults,
                                    isSearchingOnline = isSearchingOnline,
                                    onlineSearchError = onlineSearchError,
                                    onlinePlaylistResults = onlinePlaylistResults,
                                    isSearchingPlaylists = isSearchingPlaylists,
                                    onlinePlaylistError = onlinePlaylistError,
                                    isYouTubeApiKeyConfigured = viewModel.isYouTubeApiKeyConfigured,
                                    isSignedIn = isSignedIn,
                                    isYouTubeSignedIn = youtubeEmbedState.isYouTubeSignedIn,
                                    onGoogleSignInClick = onConnectOwnerGoogleClick,
                                    onYouTubeSignInClick = { showYouTubeSignInDialog = true },
                                    onVoiceSearchClick = launchGoogleVoiceSearch,
                                    onPlayYouTubeLink = viewModel::playYouTubeLink,
                                    onImportYouTubePlaylist = viewModel::importYouTubePlaylist,
                                    onSearchOnline = viewModel::searchOnlineMusic,
                                    onSearchPlaylists = viewModel::searchOnlinePlaylists,
                                    onOpenYouTubePlaylist = viewModel::openYouTubePlaylist,
                                    onToggleSaveYouTubePlaylist = viewModel::toggleSaveYouTubePlaylist,
                                    onClearOnlineSearch = viewModel::clearOnlineSearch,
                                    onPlayTrack = viewModel::playTrack,
                                    onToggleLike = viewModel::toggleLike,
                                    onAddToPlaylistClick = { trackForPlaylistSheet = it },
                                    onOpenSettings = openSettings
                                )
                            }
                            composable(AppTab.LIBRARY.route) {
                                LibraryScreen(
                                    isSignedIn = isSignedIn,
                                    allTracks = allTracks,
                                    playbackState = playbackState,
                                    playlistsState = playlistsState,
                                    savedYouTubePlaylists = savedYouTubePlaylists,
                                    likedTracksState = likedTracksState,
                                    historyState = historyState,
                                    onCreatePlaylistClick = { showCreatePlaylistDialog = true },
                                    onImportYouTubePlaylist = viewModel::importYouTubePlaylist,
                                    onOpenYouTubePlaylist = viewModel::openYouTubePlaylist,
                                    onToggleSaveYouTubePlaylist = viewModel::toggleSaveYouTubePlaylist,
                                    onDeletePlaylist = viewModel::deletePlaylist,
                                    onRemoveTrackFromPlaylist = viewModel::removeTrackFromPlaylist,
                                    onPlayTrack = viewModel::playTrack,
                                    onToggleLike = viewModel::toggleLike,
                                    onAddToPlaylistClick = { trackForPlaylistSheet = it },
                                    onDeleteTrackClick = { trackPendingDeleteConfirm = it },
                                    onOpenSettings = openSettings
                                )
                            }
                            composable(ROUTE_SETTINGS) {
                                AudioSettingsScreen(
                                    profileState = userProfileState,
                                    audioOutputState = audioOutputState,
                                    equalizerState = playbackState.equalizerState,
                                    offlineTracks = offlineTracks,
                                    scannedTrackCount = allTracks.size,
                                    hiddenTrackCount = hiddenTrackIds.size,
                                    hasAudioPermission = hasAudioPermission,
                                    isScanningDevice = isScanningDevice,
                                    darkThemeEnabled = darkTheme,
                                    selectedTheme = appThemeStyle,
                                    playerGlowEnabled = playerGlowEnabled,
                                    backgroundPlayEnabled = backgroundPlayEnabled,
                                    playbackSpeed = playbackSpeed,
                                    crossfadeSec = crossfadeSec,
                                    sleepTimerState = sleepTimerState,
                                    selectedLanguage = appLanguage,
                                    developerModeUnlocked = developerModeUnlocked,
                                    certificateInfo = certificateInfo,
                                    appMetrics = appMetrics,
                                    availableUpdate = availableUpdate,
                                    isSignedIn = isSignedIn,
                                    signedInDisplayName = user?.displayName,
                                    isOwnerSigningIn = isOwnerSigningIn,
                                    ownerSignInError = ownerSignInError,
                                    onBackClick = { navController.popBackStack() },
                                    onVersionTap = viewModel::onVersionRowTapped,
                                    onToggleDeveloperMode = viewModel::setDeveloperModeEnabled,
                                    onOpenCreatorProof = {
                                        if (certificateInfo.isOwnerVerified) {
                                            showCreatorProofSheet = true
                                        } else {
                                            viewModel.requestDeveloperPasscodePrompt()
                                        }
                                    },
                                    onRequestOwnerUnlock = viewModel::requestDeveloperPasscodePrompt,
                                    onConnectOwnerGoogleClick = onConnectOwnerGoogleClick,
                                    onOwnerSignOutClick = onOwnerSignOutClick,
                                    onCopyMessage = viewModel::showMessage,
                                    onDownloadUpdate = handleDownloadUpdate,
                                    onScanPhoneMusic = onScanPhoneMusic,
                                    onImportLocalAudioClick = {
                                        audioImportLauncher.launch(arrayOf("audio/*"))
                                    },
                                    onOpenAudioOutput = {
                                        viewModel.refreshAudioDevices()
                                        showAudioOutputSheet = true
                                    },
                                    onOpenEqualizer = { showEqualizerSheet = true },
                                    onOpenSleepTimer = { showSleepTimerSheet = true },
                                    onWifiQualitySelected = viewModel::setWifiQuality,
                                    onCellularQualitySelected = viewModel::setCellularQuality,
                                    onEqPresetSelected = viewModel::setEqualizerPreset,
                                    onGaplessChanged = viewModel::setGaplessPlayback,
                                    onDarkThemeChanged = viewModel::setDarkThemeEnabled,
                                    onThemeStyleSelected = viewModel::setAppThemeStyle,
                                    onAutoArtworkThemeChanged = viewModel::setAutoArtworkThemeEnabled,
                                    onPlayerGlowChanged = viewModel::setPlayerGlowEnabled,
                                    onBackgroundPlayChanged = viewModel::setBackgroundPlayEnabled,
                                    onPlaybackSpeedSelected = viewModel::setPlaybackSpeed,
                                    onCrossfadeSelected = viewModel::setCrossfadeSec,
                                    onLanguageSelected = viewModel::setAppLanguage,
                                    onPinWidgetClick = pinWidgetToHome,
                                    onClearDownloads = viewModel::clearImportedAudio,
                                    onRestoreHiddenTracks = viewModel::restoreHiddenSongs
                                )
                            }
                        }

                        if (isExpandedWidth && !isSettingsRoute) {
                            androidx.compose.animation.AnimatedVisibility(
                                visible = playbackState.currentTrack != null,
                                enter = slideInVertically(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioNoBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ) { it / 2 } + fadeIn(tween(220)),
                                exit = slideOutVertically(tween(180)) { it / 2 } + fadeOut(tween(160)),
                                modifier = Modifier.align(Alignment.BottomCenter)
                            ) {
                                MiniPlayerBar(
                                    playbackState = playbackState,
                                    audioOutputState = audioOutputState,
                                    youTubePlayerHolder = youTubePlayerHolder,
                                    isFullPlayerVisible = showFullPlayer,
                                    onBarClick = {
                                        openPlayerInLyricsMode = false
                                        showFullPlayer = true
                                    },
                                    onPlayPauseClick = { viewModel.togglePlayPause() },
                                    onNextClick = { viewModel.skipNext() },
                                    onPreviousClick = { viewModel.skipPrevious() },
                                    onAudioOutputClick = { showAudioOutputSheet = true }
                                )
                            }
                        }
                    }
                }
            }
            }

            androidx.compose.animation.AnimatedVisibility(
                visible = showFullPlayer && playbackState.currentTrack != null,
                enter = slideInVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    ),
                    initialOffsetY = { it }
                ) + fadeIn(tween(240)) + scaleIn(initialScale = 0.96f, animationSpec = tween(260)),
                exit = slideOutVertically(
                    animationSpec = tween(240, easing = FastOutLinearInEasing),
                    targetOffsetY = { it }
                ) + fadeOut(tween(190)) + scaleOut(targetScale = 0.96f, animationSpec = tween(200)),
                modifier = Modifier.fillMaxSize()
            ) {
                val activeTrack = playbackState.currentTrack
                FullPlayerSheet(
                    playbackState = playbackState,
                    audioOutputState = audioOutputState,
                    lyricsState = lyricsState,
                    isFloatingLyricsActive = isFloatingLyricsActive,
                    onToggleFloatingLyrics = toggleFloatingLyrics,
                    onOpenSongRecognizer = openSongRecognizer,
                    sleepTimerState = sleepTimerState,
                    youTubePlayerHolder = youTubePlayerHolder,
                    isVisible = showFullPlayer,
                    initialShowLyrics = openPlayerInLyricsMode,
                    isLiked = activeTrack != null && likedIds.contains(activeTrack.id),
                    isYouTubeSignedIn = youtubeEmbedState.isYouTubeSignedIn,
                    onYouTubeSignInClick = { showYouTubeSignInDialog = true },
                    onDismiss = {
                        showFullPlayer = false
                        openPlayerInLyricsMode = false
                    },
                    onPlayPause = viewModel::togglePlayPause,
                    onSeek = viewModel::seekTo,
                    onNext = viewModel::skipNext,
                    onPrevious = viewModel::skipPrevious,
                    onToggleShuffle = viewModel::toggleShuffle,
                    onCycleRepeat = viewModel::cycleRepeatMode,
                    onToggleLike = { activeTrack?.let(viewModel::toggleLike) },
                    onAddToPlaylistClick = {
                        activeTrack?.let { trackForPlaylistSheet = it }
                    },
                    onOpenAudioOutput = {
                        viewModel.refreshAudioDevices()
                        showAudioOutputSheet = true
                    },
                    onOpenEqualizer = { showEqualizerSheet = true },
                    onOpenQueue = { showQueueSheet = true },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onCyclePlaybackSpeed = cyclePlaybackSpeed,
                    onIdentifyLyrics = viewModel::identifyAndSearchLyrics,
                    onSelectLyricsCandidate = viewModel::selectLyricsCandidate,
                    onAdjustLyricsOffset = viewModel::adjustLyricsOffset,
                    onResetLyricsOffset = viewModel::resetLyricsOffset,
                    onRetryAutoIdentify = {
                        activeTrack?.let { viewModel.loadLyricsForTrack(it, forceRefresh = true) }
                    }
                )
            }
        }

        if (showSongRecognizerSheet) {
            SongRecognizerSheet(
                state = songRecognitionState,
                onLaunchGoogleSongSearch = launchGoogleSongSearch,
                onLaunchGoogleVoiceSearch = {
                    showSongRecognizerSheet = false
                    viewModel.cancelSongRecognition()
                    launchGoogleVoiceSearch()
                },
                onLookupByText = viewModel::lookupSongAndLyricsByText,
                onResetToIdle = viewModel::cancelSongRecognition,
                onSearchAndPlay = { match ->
                    showSongRecognizerSheet = false
                    viewModel.cancelSongRecognition()
                    viewModel.searchAndPlayRecognizedSong(match)
                },
                onFloatLyrics = { match ->
                    val primaryLine = match.lyrics?.lines?.firstOrNull()?.text ?: match.title
                    val secondaryLine = match.artist
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                        pendingOverlayPayload = Triple(match.title, primaryLine, secondaryLine)
                        showSongRecognizerSheet = false
                        viewModel.cancelSongRecognition()
                        showOverlayPermissionDialog = true
                    } else {
                        FloatingLyricsService.start(
                            context = context,
                            title = match.title,
                            primaryLine = primaryLine,
                            secondaryLine = secondaryLine,
                            isPlaying = true,
                            accentColorArgb = floatingAccentArgb
                        )
                        showSongRecognizerSheet = false
                        viewModel.cancelSongRecognition()
                        viewModel.showMessage("Floating lyrics active")
                    }
                },
                onDismiss = {
                    showSongRecognizerSheet = false
                    viewModel.cancelSongRecognition()
                }
            )
        }

        val currentYtPlaylist = activeYouTubePlaylist
        if (currentYtPlaylist != null) {
            val isSaved = savedYouTubePlaylists.any { it.playlistId == currentYtPlaylist.playlistId }
            YouTubePlaylistDetailSheet(
                playlist = currentYtPlaylist,
                tracks = activeYouTubePlaylistTracks,
                isLoading = isLoadingPlaylistTracks,
                errorMessage = playlistDetailError,
                isSaved = isSaved,
                playbackState = playbackState,
                likedIds = likedIds,
                onToggleSave = { viewModel.toggleSaveYouTubePlaylist(currentYtPlaylist) },
                onRetry = viewModel::retryLoadActiveYouTubePlaylist,
                onPlayTrack = viewModel::playTrack,
                onToggleLike = viewModel::toggleLike,
                onAddToPlaylistClick = { trackForPlaylistSheet = it },
                onDismiss = viewModel::closeYouTubePlaylist
            )
        }

        if (showSleepTimerSheet) {
            SleepTimerSheet(
                sleepTimerState = sleepTimerState,
                onStartTimerMinutes = viewModel::startSleepTimer,
                onStartAfterCurrentTrack = viewModel::startSleepAfterCurrentTrack,
                onCancelTimer = { viewModel.cancelSleepTimer(silent = false) },
                onDismiss = { showSleepTimerSheet = false }
            )
        }

        if (showQueueSheet) {
            QueueManagerSheet(
                playbackState = playbackState,
                onJumpToIndex = viewModel::jumpToQueueIndex,
                onMoveItem = viewModel::moveQueueItem,
                onRemoveItem = viewModel::removeFromQueue,
                onClearUpcoming = viewModel::clearUpcomingQueue,
                onDismiss = { showQueueSheet = false }
            )
        }

        if (showEqualizerSheet) {
            StudioEqualizerSheet(
                equalizerState = playbackState.equalizerState,
                onDismiss = { showEqualizerSheet = false },
                onToggleEnabled = viewModel::setEqualizerEnabled,
                onSelectPreset = viewModel::setEqualizerPreset,
                onBandLevelChanged = viewModel::setEqualizerBand,
                onBassBoostChanged = viewModel::setBassBoost,
                onVirtualizerChanged = viewModel::setVirtualizer
            )
        }

        if (showThemeStudioSheet) {
            ThemeStudioSheet(
                selectedTheme = appThemeStyle,
                playerGlowEnabled = playerGlowEnabled,
                onSelectTheme = viewModel::setAppThemeStyle,
                onPlayerGlowChanged = viewModel::setPlayerGlowEnabled,
                onDismiss = { showThemeStudioSheet = false }
            )
        }

        if (showAudioOutputSheet) {
            AudioOutputSheet(
                audioOutputState = audioOutputState,
                onDismiss = { showAudioOutputSheet = false },
                onRefreshDevices = viewModel::refreshAudioDevices,
                onRequestBluetoothPermission = {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        bluetoothPermLauncher.launch(Manifest.permission.BLUETOOTH_CONNECT)
                    }
                },
                onOpenSystemOutputSwitcher = { viewModel.openMediaOutputSwitcher(context) },
                onOpenBluetoothSettings = { viewModel.openBluetoothSettings(context) }
            )
        }

        val targetTrack = trackForPlaylistSheet
        if (targetTrack != null) {
            AddToPlaylistSheet(
                track = targetTrack,
                playlists = playlists,
                onDismiss = { trackForPlaylistSheet = null },
                onSelectPlaylist = { playlist ->
                    viewModel.addTrackToPlaylist(playlist, targetTrack)
                    trackForPlaylistSheet = null
                },
                onCreateNewPlaylistClick = {
                    showCreatePlaylistDialog = true
                }
            )
        }

        if (showDeveloperPasscodePrompt) {
            DeveloperPasscodeDialog(
                onVerifyPasscode = viewModel::submitDeveloperPasscode,
                onDismiss = viewModel::dismissDeveloperPasscodePrompt
            )
        }

        if (showCreatorProofSheet && certificateInfo.isOwnerVerified) {
            CreatorProofSheet(
                certificateInfo = certificateInfo,
                appMetrics = appMetrics,
                installRecords = creatorInstallRecords,
                latestRelease = latestRelease,
                isPublishingRelease = isPublishingRelease,
                isOwnerSigningIn = isOwnerSigningIn,
                ownerSignInError = ownerSignInError,
                onConnectOwnerGoogleClick = onConnectOwnerGoogleClick,
                onOwnerSignOutClick = onOwnerSignOutClick,
                onPublishRelease = viewModel::publishAppRelease,
                onCopyProof = { msg -> viewModel.showMessage(msg) },
                onDismiss = { showCreatorProofSheet = false }
            )
        }

        if (showCreatePlaylistDialog) {
            CreatePlaylistDialog(
                onDismiss = { showCreatePlaylistDialog = false },
                onCreate = { name, desc, coverKey ->
                    val initial = trackForPlaylistSheet?.let { listOf(it.id) } ?: emptyList()
                    viewModel.createPlaylist(name, desc, coverKey, initial)
                    showCreatePlaylistDialog = false
                    trackForPlaylistSheet = null
                }
            )
        }

        val pendingUpdate = availableUpdate
        if (pendingUpdate != null && !updateDialogDismissed) {
            AppUpdateDialog(
                release = pendingUpdate,
                onDownloadClick = { release ->
                    handleDownloadUpdate(release)
                    if (!release.forceUpdate) {
                        updateDialogDismissed = true
                    }
                },
                onOpenInBrowserClick = { release ->
                    handleOpenReleaseInBrowser(release)
                    if (!release.forceUpdate) {
                        updateDialogDismissed = true
                    }
                },
                onDismiss = {
                    if (!pendingUpdate.forceUpdate) {
                        updateDialogDismissed = true
                    }
                }
            )
        }

        if (showYouTubeSignInDialog) {
            YouTubeSignInDialog(
                onSignInCompleted = {
                    showYouTubeSignInDialog = false
                    val signedIn = youTubePlayerHolder.refreshYouTubeAuthStatus()
                    youTubePlayerHolder.reloadCurrentVideo()
                    viewModel.showMessage(
                        if (signedIn) {
                            "YouTube signed in — reloading player"
                        } else {
                            "YouTube player refreshed"
                        }
                    )
                },
                onDismiss = {
                    showYouTubeSignInDialog = false
                    youTubePlayerHolder.refreshYouTubeAuthStatus()
                }
            )
        }

        val deleteTarget = trackPendingDeleteConfirm
        if (deleteTarget != null) {
            DeleteTrackDialog(
                track = deleteTarget,
                onDeleteFromApp = {
                    viewModel.deleteTrackFromApp(deleteTarget)
                    trackPendingDeleteConfirm = null
                },
                onDeleteFromPhone = {
                    viewModel.deleteTrackFromPhoneStorage(deleteTarget)
                    trackPendingDeleteConfirm = null
                },
                onDismiss = { trackPendingDeleteConfirm = null }
            )
        }

        if (showOverlayPermissionDialog) {
            AlertDialog(
                onDismissRequest = { showOverlayPermissionDialog = false },
                title = { Text("Enable Floating Lyrics") },
                text = {
                    Text("Allow SoundPulse to display over other apps so live synced lyrics can float on screen while you use other apps.")
                },
                confirmButton = {
                    TextButton(
                        onClick = {
                            showOverlayPermissionDialog = false
                            pendingStartOverlayAfterPerm = true
                            val overlayIntent = Intent(
                                Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                                Uri.parse("package:${context.packageName}")
                            )
                            try {
                                context.startActivity(overlayIntent)
                            } catch (_: ActivityNotFoundException) {
                                pendingStartOverlayAfterPerm = false
                                viewModel.showMessage("Overlay settings unavailable on this device")
                            }
                        }
                    ) {
                        Text("Allow")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showOverlayPermissionDialog = false }) {
                        Text("Cancel")
                    }
                }
            )
        }
    }
    }
}
