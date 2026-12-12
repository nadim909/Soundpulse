package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeveloperMode
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Policy
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Widgets
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.data.CreatorCertificateInfo
import com.example.data.local.OfflineTrackEntity
import com.example.media.AudioOutputState
import com.example.model.AppLanguage
import com.example.model.AppMetricsSummary
import com.example.model.AppReleaseInfo
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.SleepTimerState
import com.example.model.StreamQuality
import com.example.model.UserProfile
import com.example.ui.theme.AppStrings
import com.example.ui.theme.AppThemeStyle
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.UiState

private enum class SettingsTopic(
    val icon: ImageVector,
    val searchKeywords: String
) {
    ACCOUNT(
        icon = Icons.Rounded.AccountCircle,
        searchKeywords = "account google sign in login sync profile backup cloud"
    ),
    LANGUAGE(
        icon = Icons.Rounded.Language,
        searchKeywords = "language bangla english locale bhasha"
    ),
    INTERFACE(
        icon = Icons.Rounded.Palette,
        searchKeywords = "theme dark light acid ember frost crimson studio appearance glow ambient auto song cover color"
    ),
    AUDIO(
        icon = Icons.Rounded.GraphicEq,
        searchKeywords = "equalizer eq bass boost virtualizer gapless background youtube playback speed crossfade sleep timer"
    ),
    STREAMING_QUALITY(
        icon = Icons.Rounded.HighQuality,
        searchKeywords = "wifi cellular quality bitrate streaming"
    ),
    LIBRARY_SCAN(
        icon = Icons.Rounded.LibraryMusic,
        searchKeywords = "scan phone memory import mp3 local storage cache clear offline folders"
    ),
    HEADSET_BLUETOOTH(
        icon = Icons.Rounded.Headphones,
        searchKeywords = "bluetooth battery headset speaker output routing auto pause"
    ),
    WIDGETS(
        icon = Icons.Rounded.Widgets,
        searchKeywords = "homescreen widget mini player launcher controls pin"
    ),
    DEVELOPER(
        icon = Icons.Rounded.DeveloperMode,
        searchKeywords = "developer console creator analytics publish release update password passcode"
    ),
    PRIVACY_POLICY(
        icon = Icons.Rounded.Policy,
        searchKeywords = "privacy policy data permissions security youtube cookies নিরাপত্তা প্রাইভেসি"
    ),
    ABOUT(
        icon = Icons.Rounded.Info,
        searchKeywords = "version build update changelog copyright developer unlock"
    );

    fun title(strings: AppStrings): String = when (this) {
        ACCOUNT -> strings.topicAccount
        LANGUAGE -> strings.topicLanguage
        INTERFACE -> strings.topicInterface
        AUDIO -> strings.topicAudio
        STREAMING_QUALITY -> strings.topicQuality
        LIBRARY_SCAN -> strings.topicLibrary
        HEADSET_BLUETOOTH -> strings.topicHeadset
        WIDGETS -> strings.topicWidgets
        DEVELOPER -> strings.topicDeveloper
        PRIVACY_POLICY -> strings.topicPrivacyPolicy
        ABOUT -> strings.topicAbout
    }
}

@Composable
fun AudioSettingsScreen(
    profileState: UiState<UserProfile?>,
    audioOutputState: AudioOutputState,
    equalizerState: EqualizerState,
    offlineTracks: List<OfflineTrackEntity>,
    scannedTrackCount: Int,
    hiddenTrackCount: Int = 0,
    hasAudioPermission: Boolean,
    isScanningDevice: Boolean,
    darkThemeEnabled: Boolean,
    selectedTheme: AppThemeStyle = AppThemeStyle.CRIMSON_PULSE,
    playerGlowEnabled: Boolean = true,
    backgroundPlayEnabled: Boolean = true,
    playbackSpeed: Float = 1.0f,
    crossfadeSec: Int = 0,
    sleepTimerState: SleepTimerState = SleepTimerState(),
    selectedLanguage: AppLanguage = AppLanguage.ENGLISH,
    developerModeUnlocked: Boolean,
    certificateInfo: CreatorCertificateInfo,
    appMetrics: AppMetricsSummary,
    availableUpdate: AppReleaseInfo?,
    isSignedIn: Boolean = false,
    signedInDisplayName: String? = null,
    isOwnerSigningIn: Boolean = false,
    ownerSignInError: String? = null,
    onBackClick: () -> Unit,
    onVersionTap: () -> Unit,
    onToggleDeveloperMode: (Boolean) -> Unit,
    onOpenCreatorProof: () -> Unit,
    onRequestOwnerUnlock: () -> Unit = {},
    onConnectOwnerGoogleClick: () -> Unit = {},
    onOwnerSignOutClick: () -> Unit = {},
    onCopyMessage: (String) -> Unit = {},
    onDownloadUpdate: (AppReleaseInfo) -> Unit,
    onScanPhoneMusic: () -> Unit,
    onImportLocalAudioClick: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenSleepTimer: () -> Unit = {},
    onWifiQualitySelected: (StreamQuality) -> Unit,
    onCellularQualitySelected: (StreamQuality) -> Unit,
    onEqPresetSelected: (EqualizerPreset) -> Unit,
    onGaplessChanged: (Boolean) -> Unit,
    onDarkThemeChanged: (Boolean) -> Unit,
    onThemeStyleSelected: (AppThemeStyle) -> Unit = {},
    onAutoArtworkThemeChanged: (Boolean) -> Unit = {},
    onPlayerGlowChanged: (Boolean) -> Unit = {},
    onBackgroundPlayChanged: (Boolean) -> Unit = {},
    onPlaybackSpeedSelected: (Float) -> Unit = {},
    onCrossfadeSelected: (Int) -> Unit = {},
    onLanguageSelected: (AppLanguage) -> Unit = {},
    onPinWidgetClick: () -> Unit = {},
    onClearDownloads: () -> Unit,
    onRestoreHiddenTracks: () -> Unit = {}
) {
    val strings = LocalAppStrings.current

    var activeTopic by rememberSaveable { mutableStateOf<SettingsTopic?>(null) }
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    var searchQuery by rememberSaveable { mutableStateOf("") }

    val profile = (profileState as? UiState.Success)?.data
    val wifiQuality = StreamQuality.fromRaw(profile?.streamingQualityWifi)
    val cellularQuality = StreamQuality.fromRaw(profile?.streamingQualityCellular)
    val eqPreset = equalizerState.preset
    val gapless = profile?.gaplessPlayback ?: true

    val visibleTopics = remember(developerModeUnlocked, searchQuery, strings) {
        val base = SettingsTopic.entries.filter { topic ->
            topic != SettingsTopic.DEVELOPER || developerModeUnlocked
        }
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            base
        } else {
            base.filter {
                it.title(strings).contains(trimmed, ignoreCase = true) ||
                    it.searchKeywords.contains(trimmed, ignoreCase = true)
            }
        }
    }

    BackHandler(enabled = activeTopic != null || isSearchExpanded) {
        when {
            activeTopic != null -> activeTopic = null
            isSearchExpanded -> {
                isSearchExpanded = false
                searchQuery = ""
            }
        }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        // Top Header Bar (Musicolet-style Back + Title + Search)
        Surface(color = MaterialTheme.colorScheme.surface.copy(alpha = 0.72f)) {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 8.dp, vertical = 8.dp)
                ) {
                    IconButton(
                        onClick = {
                            if (activeTopic != null) {
                                activeTopic = null
                            } else {
                                onBackClick()
                            }
                        },
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("settings_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back",
                            tint = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = activeTopic?.title(strings) ?: strings.settingsTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
                    if (activeTopic == null) {
                        IconButton(
                            onClick = {
                                if (isSearchExpanded) {
                                    isSearchExpanded = false
                                    searchQuery = ""
                                } else {
                                    isSearchExpanded = true
                                }
                            },
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("settings_search_button")
                        ) {
                            Icon(
                                imageVector = if (isSearchExpanded) Icons.Rounded.Clear else Icons.Rounded.Search,
                                contentDescription = "Search settings",
                                tint = MaterialTheme.colorScheme.onBackground
                            )
                        }
                    }
                }

                AnimatedVisibility(visible = activeTopic == null && isSearchExpanded) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(strings.searchSettingsHint) },
                        singleLine = true,
                        leadingIcon = {
                            Icon(Icons.Rounded.Search, contentDescription = null)
                        },
                        trailingIcon = {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = { searchQuery = "" }) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                        },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp)
                            .padding(bottom = 12.dp)
                            .testTag("settings_search_input")
                    )
                }

                HorizontalDivider(
                    color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.35f)
                )
            }
        }

        AnimatedContent(
            targetState = activeTopic,
            transitionSpec = { fadeIn() togetherWith fadeOut() },
            label = "settings_topic_nav",
            modifier = Modifier.fillMaxSize()
        ) { topic ->
            if (topic == null) {
                LazyColumn(
                    contentPadding = PaddingValues(top = 6.dp, bottom = 148.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    if (visibleTopics.isEmpty()) {
                        item {
                            Text(
                                text = "No settings match \"$searchQuery\"",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(horizontal = 24.dp, vertical = 28.dp)
                            )
                        }
                    } else {
                        items(visibleTopics, key = { it.name }) { item ->
                            SettingsTopicRow(
                                topic = item,
                                title = item.title(strings),
                                onClick = { activeTopic = item }
                            )
                        }
                    }
                }
            } else {
                LazyColumn(
                    contentPadding = PaddingValues(
                        start = 16.dp,
                        end = 16.dp,
                        top = 16.dp,
                        bottom = 148.dp
                    ),
                    verticalArrangement = Arrangement.spacedBy(16.dp),
                    modifier = Modifier.fillMaxSize()
                ) {
                    item {
                        when (topic) {
                            SettingsTopic.ACCOUNT -> {
                                AccountTopicPage(
                                    isSignedIn = isSignedIn,
                                    displayName = signedInDisplayName,
                                    email = certificateInfo.signedInEmail,
                                    isFirebaseConfigured = certificateInfo.isFirebaseConfigured,
                                    isSigningIn = isOwnerSigningIn,
                                    signInError = ownerSignInError,
                                    onGoogleSignInClick = onConnectOwnerGoogleClick,
                                    onSignOutClick = onOwnerSignOutClick
                                )
                            }
                            SettingsTopic.LANGUAGE -> {
                                LanguageTopicPage(
                                    selectedLanguage = selectedLanguage,
                                    onLanguageSelected = onLanguageSelected
                                )
                            }
                            SettingsTopic.INTERFACE -> {
                                InterfaceTopicPage(
                                    selectedTheme = selectedTheme,
                                    darkThemeEnabled = darkThemeEnabled,
                                    playerGlowEnabled = playerGlowEnabled,
                                    onThemeStyleSelected = onThemeStyleSelected,
                                    onAutoArtworkThemeChanged = onAutoArtworkThemeChanged,
                                    onPlayerGlowChanged = onPlayerGlowChanged,
                                    onDarkThemeChanged = onDarkThemeChanged
                                )
                            }
                            SettingsTopic.AUDIO -> {
                                AudioTopicPage(
                                    eqPreset = eqPreset,
                                    gapless = gapless,
                                    backgroundPlayEnabled = backgroundPlayEnabled,
                                    playbackSpeed = playbackSpeed,
                                    crossfadeSec = crossfadeSec,
                                    sleepTimerState = sleepTimerState,
                                    onEqPresetSelected = onEqPresetSelected,
                                    onOpenEqualizer = onOpenEqualizer,
                                    onGaplessChanged = onGaplessChanged,
                                    onBackgroundPlayChanged = onBackgroundPlayChanged,
                                    onPlaybackSpeedSelected = onPlaybackSpeedSelected,
                                    onCrossfadeSelected = onCrossfadeSelected,
                                    onOpenSleepTimer = onOpenSleepTimer
                                )
                            }
                            SettingsTopic.STREAMING_QUALITY -> {
                                StreamingQualityTopicPage(
                                    wifiQuality = wifiQuality,
                                    cellularQuality = cellularQuality,
                                    onWifiQualitySelected = onWifiQualitySelected,
                                    onCellularQualitySelected = onCellularQualitySelected
                                )
                            }
                            SettingsTopic.LIBRARY_SCAN -> {
                                SongLibraryTopicPage(
                                    scannedTrackCount = scannedTrackCount,
                                    hasAudioPermission = hasAudioPermission,
                                    isScanningDevice = isScanningDevice,
                                    offlineTracks = offlineTracks,
                                    hiddenTrackCount = hiddenTrackCount,
                                    onScanPhoneMusic = onScanPhoneMusic,
                                    onImportLocalAudioClick = onImportLocalAudioClick,
                                    onClearDownloads = onClearDownloads,
                                    onRestoreHiddenTracks = onRestoreHiddenTracks
                                )
                            }
                            SettingsTopic.HEADSET_BLUETOOTH -> {
                                HeadsetBluetoothTopicPage(
                                    audioOutputState = audioOutputState,
                                    onOpenAudioOutput = onOpenAudioOutput
                                )
                            }
                            SettingsTopic.WIDGETS -> {
                                WidgetsTopicPage(
                                    onPinWidgetClick = onPinWidgetClick
                                )
                            }
                            SettingsTopic.DEVELOPER -> {
                                DeveloperTopicPage(
                                    certificateInfo = certificateInfo,
                                    appMetrics = appMetrics,
                                    isOwnerSigningIn = isOwnerSigningIn,
                                    ownerSignInError = ownerSignInError,
                                    onToggleDeveloperMode = { enabled ->
                                        onToggleDeveloperMode(enabled)
                                        if (!enabled) {
                                            activeTopic = null
                                        }
                                    },
                                    onOpenCreatorProof = onOpenCreatorProof,
                                    onRequestOwnerUnlock = onRequestOwnerUnlock,
                                    onConnectOwnerGoogleClick = onConnectOwnerGoogleClick,
                                    onOwnerSignOutClick = onOwnerSignOutClick,
                                    onCopyMessage = onCopyMessage
                                )
                            }
                            SettingsTopic.PRIVACY_POLICY -> {
                                PrivacyPolicyTopicPage(
                                    certificateInfo = certificateInfo
                                )
                            }
                            SettingsTopic.ABOUT -> {
                                AboutVersionTopicPage(
                                    certificateInfo = certificateInfo,
                                    availableUpdate = availableUpdate,
                                    onDownloadUpdate = onDownloadUpdate,
                                    onVersionTap = onVersionTap,
                                    onOpenPrivacyPolicy = {
                                        activeTopic = SettingsTopic.PRIVACY_POLICY
                                    }
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SettingsTopicRow(
    topic: SettingsTopic,
    title: String,
    onClick: () -> Unit
) {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = Modifier
            .fillMaxWidth()
            .minimumInteractiveComponentSize()
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 18.dp)
            .testTag("settings_topic_${topic.name.lowercase()}")
    ) {
        Icon(
            imageVector = topic.icon,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.size(24.dp)
        )
        Spacer(modifier = Modifier.width(24.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onBackground
        )
    }
}
