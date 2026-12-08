package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.media.AudioOutputState
import com.example.media.PlaybackUiState
import com.example.model.AppReleaseInfo
import com.example.model.ListeningHistoryEntry
import com.example.model.LrcParser
import com.example.model.LyricsUiState
import com.example.model.Track
import com.example.ui.components.BluetoothBatteryBadge
import com.example.ui.components.LiveWaveformStrip
import com.example.ui.components.TrackArtwork
import com.example.ui.components.TrackRow
import com.example.ui.theme.LocalAppStrings
import com.example.viewmodel.UiState

@Composable
fun HomeScreen(
    isSignedIn: Boolean,
    isYouTubeSignedIn: Boolean = false,
    displayName: String,
    offlineOnlyMode: Boolean,
    playbackState: PlaybackUiState,
    audioOutputState: AudioOutputState,
    lyricsState: LyricsUiState,
    historyState: UiState<List<ListeningHistoryEntry>>,
    likedTrackIds: Set<String>,
    offlineTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    allTracks: List<Track>,
    availableUpdate: AppReleaseInfo?,
    onDownloadUpdate: (AppReleaseInfo) -> Unit,
    onGoogleSignInClick: () -> Unit = {},
    onYouTubeSignInClick: () -> Unit = {},
    onToggleOfflineMode: (Boolean) -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenFullPlayer: () -> Unit,
    onOpenLyrics: () -> Unit,
    onPlayPause: () -> Unit,
    onSkipNext: () -> Unit,
    onOpenThemeStudio: () -> Unit = {},
    onOpenSettings: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onPlayNextClick: (Track) -> Unit = {},
    onAddToQueueClick: (Track) -> Unit = {}
) {
    val strings = LocalAppStrings.current
    val displayTracks = allTracks

    LazyColumn(
        contentPadding = PaddingValues(bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Modern Top Studio Header + Bluetooth Battery Pill
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .border(
                                    width = 1.2.dp,
                                    brush = Brush.linearGradient(
                                        listOf(
                                            MaterialTheme.colorScheme.primary.copy(alpha = 0.7f),
                                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.7f)
                                        )
                                    ),
                                    shape = RoundedCornerShape(14.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                painter = painterResource(id = R.drawable.soundpulse_logo_1796628642543),
                                contentDescription = "SoundPulse Logo",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text(
                                text = "SoundPulse",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onBackground,
                                maxLines = 1
                            )
                            Text(
                                text = if (isSignedIn) {
                                    "Welcome back, ${displayName.substringBefore(" ")}"
                                } else {
                                    "Hi-Fi Studio · by Nadim Hawladar"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Row(
                        horizontalArrangement = Arrangement.spacedBy(2.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = if (audioOutputState.bluetoothConnected) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerHigh
                            },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .clip(RoundedCornerShape(14.dp))
                                .clickable(onClick = onOpenAudioOutput)
                                .testTag("audio_output_button")
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp)
                            ) {
                                Icon(
                                    imageVector = if (audioOutputState.bluetoothConnected) {
                                        Icons.Rounded.BluetoothConnected
                                    } else {
                                        Icons.Rounded.Headphones
                                    },
                                    contentDescription = "Audio Output",
                                    tint = if (audioOutputState.bluetoothConnected) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onSurface
                                    },
                                    modifier = Modifier.size(18.dp)
                                )
                                val btBattery = audioOutputState.activeBluetoothBatteryPercent
                                if (audioOutputState.bluetoothConnected && btBattery != null) {
                                    Text(
                                        text = "$btBattery%",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.secondary,
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                }
                            }
                        }

                        IconButton(
                            onClick = onOpenThemeStudio,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("open_theme_studio_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Palette,
                                contentDescription = "Theme Studio",
                                tint = MaterialTheme.colorScheme.primary
                            )
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .testTag("top_settings_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Settings,
                                contentDescription = "Settings",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }
        }

        if (!isSignedIn || !isYouTubeSignedIn) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.28f),
                            shape = RoundedCornerShape(18.dp)
                        )
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                            Text(
                                text = "Sign in to unlock Cloud Sync & YouTube playback",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Log in with YouTube for video playback or Google for cloud library sync.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Button(
                                onClick = onYouTubeSignInClick,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = if (isYouTubeSignedIn) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                                    } else {
                                        MaterialTheme.colorScheme.primary
                                    },
                                    contentColor = if (isYouTubeSignedIn) {
                                        MaterialTheme.colorScheme.secondary
                                    } else {
                                        MaterialTheme.colorScheme.onPrimary
                                    }
                                ),
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("home_yt_signin_button")
                            ) {
                                Icon(
                                    imageVector = if (isYouTubeSignedIn) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircle,
                                    contentDescription = null,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isYouTubeSignedIn) "YouTube Active" else "YouTube Login",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            FilledTonalButton(
                                onClick = if (isSignedIn) onOpenSettings else onGoogleSignInClick,
                                shape = RoundedCornerShape(12.dp),
                                contentPadding = PaddingValues(horizontal = 10.dp),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(44.dp)
                                    .testTag("home_google_signin_button")
                            ) {
                                Icon(
                                    imageVector = if (isSignedIn) Icons.Rounded.CheckCircle else Icons.Rounded.AccountCircle,
                                    contentDescription = null,
                                    tint = if (isSignedIn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (isSignedIn) "Google Synced" else "Google Login",
                                    maxLines = 1,
                                    softWrap = false,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        }

        if (availableUpdate != null) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                        .border(
                            width = 1.dp,
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f),
                            shape = RoundedCornerShape(18.dp)
                        )
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SystemUpdate,
                                contentDescription = "New Update",
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "New Update Available · v${availableUpdate.versionName}",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = availableUpdate.changelog.ifBlank { "Tap Download to install the latest SoundPulse update." },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        FilledTonalButton(
                            onClick = { onDownloadUpdate(availableUpdate) },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.testTag("home_download_update_button")
                        ) {
                            Text("Download", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        // Modern Hero Studio Card (Now Playing Spotlight OR Studio Quick-Mix)
        item {
            val activeTrack = playbackState.currentTrack
            if (activeTrack != null) {
                NowPlayingHeroCard(
                    track = activeTrack,
                    playbackState = playbackState,
                    audioOutputState = audioOutputState,
                    lyricsState = lyricsState,
                    onCardClick = onOpenFullPlayer,
                    onOpenLyrics = onOpenLyrics,
                    onPlayPauseClick = onPlayPause,
                    onNextClick = onSkipNext,
                    onOpenEqualizer = onOpenEqualizer,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            } else if (displayTracks.isNotEmpty()) {
                StudioMixHeroCard(
                    trackCount = displayTracks.size,
                    eqLabel = if (playbackState.equalizerState.enabled) {
                        playbackState.equalizerState.preset.label
                    } else {
                        "EQ Bypassed"
                    },
                    onShufflePlay = {
                        val shuffled = displayTracks.shuffled()
                        onPlayTrack(shuffled.first(), shuffled)
                    },
                    onPlayAll = { onPlayTrack(displayTracks.first(), displayTracks) },
                    onOpenEqualizer = onOpenEqualizer,
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }

        // Studio Quick Control Strip (Equalizer · Bluetooth Battery · Phone Library)
        item {
            val activeDev = audioOutputState.activeDevice
            val btBattery = audioOutputState.activeBluetoothBatteryPercent
            val btSubtitle = when {
                audioOutputState.bluetoothConnected && btBattery != null -> "${activeDev?.name?.take(12) ?: "Bluetooth"} · $btBattery%"
                audioOutputState.bluetoothConnected -> activeDev?.name ?: "BT Connected"
                else -> activeDev?.name ?: "Phone Speaker"
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                StudioQuickTile(
                    icon = Icons.Rounded.Equalizer,
                    title = "Equalizer",
                    subtitle = if (playbackState.equalizerState.enabled) {
                        playbackState.equalizerState.preset.label.substringBefore(" ")
                    } else {
                        "Off"
                    },
                    accent = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenEqualizer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_equalizer_tile")
                )
                StudioQuickTile(
                    icon = if (audioOutputState.bluetoothConnected) {
                        Icons.Rounded.BluetoothConnected
                    } else {
                        Icons.Rounded.Headphones
                    },
                    title = if (audioOutputState.bluetoothConnected) "BT Battery" else "Output",
                    subtitle = btSubtitle,
                    accent = MaterialTheme.colorScheme.secondary,
                    onClick = onOpenAudioOutput,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_bluetooth_tile")
                )
                StudioQuickTile(
                    icon = Icons.Rounded.LibraryMusic,
                    title = "Phone Audio",
                    subtitle = "${allTracks.size} tracks",
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onOpenSettings,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("home_library_tile")
                )
            }
        }

        // Listening History Quick Replay
        if (historyState is UiState.Success && historyState.data.isNotEmpty()) {
            val recentTracks = historyState.data.mapNotNull { entry ->
                val resolved = allTracks.firstOrNull { it.id == entry.trackId }
                    ?: Track.fromSavedYouTubeMetadata(
                        trackId = entry.trackId,
                        title = entry.title,
                        artist = entry.artist,
                        genre = entry.genre
                    )
                resolved?.let { it to entry.playCount }
            }.take(8)
            if (recentTracks.isNotEmpty()) {
                item {
                    Column {
                        Text(
                            text = "Jump Back In",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            modifier = Modifier.padding(horizontal = 16.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = 16.dp),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(recentTracks, key = { it.first.id }) { (track, playCount) ->
                                QuickHistoryCard(
                                    track = track,
                                    playCount = playCount,
                                    isPlaying = playbackState.currentTrack?.id == track.id,
                                    onClick = { onPlayTrack(track, recentTracks.map { it.first }) }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Phone & Offline Music Library Header + Shuffle + Play All buttons
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.musicLibraryTitle,
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${displayTracks.size} songs ready to play",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (displayTracks.isNotEmpty()) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                val shuffled = displayTracks.shuffled()
                                onPlayTrack(shuffled.first(), shuffled)
                            },
                            modifier = Modifier.minimumInteractiveComponentSize()
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Shuffle,
                                contentDescription = "Shuffle play library",
                                tint = MaterialTheme.colorScheme.secondary
                            )
                        }
                        FilledTonalButton(
                            onClick = { onPlayTrack(displayTracks.first(), displayTracks) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("home_play_all_button")
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play All", maxLines = 1, softWrap = false)
                        }
                    }
                }
            }
        }

        if (displayTracks.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(20.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp)
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        modifier = Modifier.padding(24.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.LibraryMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(40.dp)
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Text(
                            text = "No phone songs loaded yet",
                            style = MaterialTheme.typography.titleMedium
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Scan your phone storage or import audio files in Settings, or use the Search tab to find and play online music.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(14.dp))
                        Button(
                            onClick = onOpenSettings,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.primary,
                                contentColor = MaterialTheme.colorScheme.onPrimary
                            ),
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("home_open_settings_button")
                        ) {
                            Icon(Icons.Rounded.Settings, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Open Settings to Scan Phone")
                        }
                    }
                }
            }
        } else {
            items(displayTracks, key = { it.id }) { track ->
                TrackRow(
                    track = track,
                    isPlayingNow = playbackState.currentTrack?.id == track.id,
                    isLiked = likedTrackIds.contains(track.id),
                    isOfflineDownloaded = offlineTrackIds.contains(track.id),
                    downloadProgress = downloadProgress[track.id],
                    onPlayClick = { onPlayTrack(track, displayTracks) },
                    onLikeClick = { onToggleLike(track) },
                    onDownloadClick = { onDownloadClick(track) },
                    onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                    onPlayNextClick = { onPlayNextClick(track) },
                    onAddToQueueClick = { onAddToQueueClick(track) },
                    modifier = Modifier.padding(horizontal = 16.dp)
                )
            }
        }
    }
}

@Composable
private fun NowPlayingHeroCard(
    track: Track,
    playbackState: PlaybackUiState,
    audioOutputState: AudioOutputState,
    lyricsState: LyricsUiState,
    onCardClick: () -> Unit,
    onOpenLyrics: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .clickable(onClick = onCardClick)
            .padding(16.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = if (playbackState.playing) "NOW PLAYING" else "PAUSED",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary,
                            maxLines = 1,
                            softWrap = false,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                        )
                    }
                    if (audioOutputState.bluetoothConnected) {
                        BluetoothBatteryBadge(batteryPercent = audioOutputState.activeBluetoothBatteryPercent)
                    }
                }
                LiveWaveformStrip(
                    isPlaying = playbackState.playing,
                    barCount = 12,
                    modifier = Modifier
                        .width(68.dp)
                        .height(16.dp)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(verticalAlignment = Alignment.CenterVertically) {
                TrackArtwork(
                    track = track,
                    contentDescription = track.title,
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(12.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = track.title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = track.artist,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "EQ: ${if (playbackState.equalizerState.enabled) playbackState.equalizerState.preset.label.substringBefore(" ") else "Off"}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.clickable(onClick = onOpenEqualizer)
                        )
                        Text(
                            text = "· Synced Lyrics",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.clickable(onClick = onOpenLyrics)
                        )
                    }
                }

                FilledIconButton(
                    onClick = onPlayPauseClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(
                        imageVector = if (playbackState.playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                        contentDescription = if (playbackState.playing) "Pause" else "Play"
                    )
                }
                IconButton(
                    onClick = onNextClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SkipNext,
                        contentDescription = "Next track",
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (lyricsState is LyricsUiState.Loaded) {
                val activeIdx = LrcParser.activeLineIndex(
                    lines = lyricsState.result.lines,
                    positionMs = playbackState.positionMs,
                    offsetMs = lyricsState.result.offsetMs
                )
                val activeLine = lyricsState.result.lines.getOrNull(activeIdx)?.text
                    ?: lyricsState.result.lines.firstOrNull()?.text
                if (!activeLine.isNullOrBlank()) {
                    Spacer(modifier = Modifier.height(10.dp))
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLowest.copy(alpha = 0.55f),
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .clickable(onClick = onOpenLyrics)
                    ) {
                        Text(
                            text = "♪ $activeLine",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun StudioMixHeroCard(
    trackCount: Int,
    eqLabel: String,
    onShufflePlay: () -> Unit,
    onPlayAll: () -> Unit,
    onOpenEqualizer: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(24.dp))
            .background(
                Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                        MaterialTheme.colorScheme.surfaceContainerHigh,
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    listOf(
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.4f),
                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.35f)
                    )
                ),
                shape = RoundedCornerShape(24.dp)
            )
            .padding(18.dp)
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text(
                        text = "SOUNDPULSE STUDIO",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.secondary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                Surface(
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .clickable(onClick = onOpenEqualizer)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Equalizer,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.size(14.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = eqLabel,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            Text(
                text = "Your Personal Hi-Fi Deck",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = "$trackCount songs ready · 5-Band DSP Equalizer & Bluetooth Telemetry",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onShufflePlay,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Shuffle Mix", maxLines = 1, softWrap = false)
                }
                FilledTonalButton(
                    onClick = onPlayAll,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(48.dp)
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Play Queue", maxLines = 1, softWrap = false)
                }
            }
        }
    }
}

@Composable
private fun StudioQuickTile(
    icon: ImageVector,
    title: String,
    subtitle: String,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(accent.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = title,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun QuickHistoryCard(
    track: Track,
    playCount: Long,
    isPlaying: Boolean,
    onClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier
            .width(148.dp)
            .clip(RoundedCornerShape(16.dp))
            .clickable(onClick = onClick)
    ) {
        Column(modifier = Modifier.padding(10.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(112.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                TrackArtwork(
                    track = track,
                    contentDescription = track.title,
                    modifier = Modifier.matchParentSize()
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .size(32.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.PlayArrow,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = track.title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = "$playCount plays · ${track.artist}",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
