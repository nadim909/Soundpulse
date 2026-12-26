package com.example.ui.screens

import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.PlaybackUiState
import com.example.model.LikedTrack
import com.example.model.ListeningHistoryEntry
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.example.model.YouTubePlaylistSummary
import com.example.model.coverDrawableForKey
import com.example.ui.components.ImportYouTubePlaylistDialog
import com.example.ui.components.TrackRow
import com.example.ui.components.YouTubePlaylistCard
import com.example.viewmodel.UiState

@Composable
fun LibraryScreen(
    isSignedIn: Boolean,
    allTracks: List<Track>,
    playbackState: PlaybackUiState,
    playlistsState: UiState<List<SyncedPlaylist>>,
    savedYouTubePlaylists: List<YouTubePlaylistSummary>,
    likedTracksState: UiState<List<LikedTrack>>,
    historyState: UiState<List<ListeningHistoryEntry>>,
    onCreatePlaylistClick: () -> Unit,
    onImportYouTubePlaylist: (String) -> Unit,
    onOpenYouTubePlaylist: (YouTubePlaylistSummary) -> Unit,
    onToggleSaveYouTubePlaylist: (YouTubePlaylistSummary) -> Unit,
    onDeletePlaylist: (SyncedPlaylist) -> Unit,
    onRemoveTrackFromPlaylist: (SyncedPlaylist, String) -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onDeleteTrackClick: (Track) -> Unit = {},
    onOpenSettings: () -> Unit
) {
    var selectedPlaylist by remember { mutableStateOf<SyncedPlaylist?>(null) }
    var showImportYouTubeDialog by remember { mutableStateOf(false) }

    val likedIds = remember(likedTracksState) {
        (likedTracksState as? UiState.Success)?.data?.map { it.trackId }?.toSet() ?: emptySet()
    }

    LazyColumn(
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 10.dp, bottom = 148.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        item {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Your Library",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Saved locally on this device",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary
                            )
                        }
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

                Spacer(modifier = Modifier.height(14.dp))

                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Button(
                        onClick = onCreatePlaylistClick,
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("create_playlist_button")
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("New Playlist", maxLines = 1, softWrap = false)
                    }
                    FilledTonalButton(
                        onClick = { showImportYouTubeDialog = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("import_yt_playlist_button")
                    ) {
                        Icon(Icons.Rounded.Link, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("YouTube List", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        // YouTube Playlists Section
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(22.dp)
                    )
                    Text(
                        text = "YouTube Playlists",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                }
                if (savedYouTubePlaylists.isNotEmpty()) {
                    Text(
                        text = "${savedYouTubePlaylists.size} saved",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
        }

        if (savedYouTubePlaylists.isEmpty()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(16.dp))
                        .clickable { showImportYouTubeDialog = true }
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        modifier = Modifier.padding(16.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(30.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Add a YouTube Playlist",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Paste a YouTube playlist URL or save one from Search to play anytime.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        } else {
            items(savedYouTubePlaylists, key = { "yt_pl_${it.playlistId}" }) { ytPlaylist ->
                YouTubePlaylistCard(
                    playlist = ytPlaylist,
                    isSaved = true,
                    onClick = { onOpenYouTubePlaylist(ytPlaylist) },
                    onToggleSave = { onToggleSaveYouTubePlaylist(ytPlaylist) },
                    modifier = Modifier.animateItem()
                )
            }
        }

        // Synced Playlists
        item {
            Text(
                text = "Playlists",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        when (playlistsState) {
            is UiState.Loading -> {
                item {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Spacer(modifier = Modifier.width(10.dp))
                        Text("Syncing playlists...", style = MaterialTheme.typography.bodyMedium)
                    }
                }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = playlistsState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val playlists = playlistsState.data
                if (playlists.isEmpty()) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.padding(24.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(34.dp)
                                )
                                Spacer(modifier = Modifier.height(8.dp))
                                Text(
                                    text = "No playlists yet",
                                    style = MaterialTheme.typography.titleMedium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "Create a playlist to organize and play your favorite songs.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                } else {
                    items(playlists, key = { it.id }) { playlist ->
                        PlaylistCard(
                            playlist = playlist,
                            onClick = { selectedPlaylist = playlist },
                            onPlayAll = {
                                val tracks = playlist.trackIds.mapNotNull { id ->
                                    allTracks.firstOrNull { it.id == id }
                                }
                                if (tracks.isNotEmpty()) {
                                    onPlayTrack(tracks.first(), tracks)
                                }
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        // Liked Songs
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.Favorite,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Liked Songs",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        when (likedTracksState) {
            is UiState.Loading -> {
                item { Text("Loading liked songs...", style = MaterialTheme.typography.bodyMedium) }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = likedTracksState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                val likedTracks = likedTracksState.data.mapNotNull { liked ->
                    allTracks.firstOrNull { it.id == liked.trackId }
                        ?: Track.fromSavedYouTubeMetadata(
                            trackId = liked.trackId,
                            title = liked.title,
                            artist = liked.artist,
                            genre = liked.genre
                        )
                }
                if (likedTracks.isEmpty()) {
                    item {
                        Text(
                            text = "Tap the heart on any song to sync it to your Liked Songs.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    items(likedTracks, key = { "liked_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isPlayingNow = playbackState.currentTrack?.id == track.id,
                            isLiked = true,
                            onPlayClick = { onPlayTrack(track, likedTracks) },
                            onLikeClick = { onToggleLike(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                            onDeleteClick = if (!track.isYouTubeStream) {
                                { onDeleteTrackClick(track) }
                            } else {
                                null
                            },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }

        // Listening History
        item {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text(
                    text = "Listening History",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
        }

        when (historyState) {
            is UiState.Loading -> {
                item { Text("Syncing listening history...", style = MaterialTheme.typography.bodyMedium) }
            }
            is UiState.Error -> {
                item {
                    Text(
                        text = historyState.message,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
            is UiState.Success -> {
                if (historyState.data.isEmpty()) {
                    item {
                        Text(
                            text = "Tracks you play appear here for quick replay.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                } else {
                    val historyTracks = historyState.data.mapNotNull { entry ->
                        val resolved = allTracks.firstOrNull { it.id == entry.trackId }
                            ?: Track.fromSavedYouTubeMetadata(
                                trackId = entry.trackId,
                                title = entry.title,
                                artist = entry.artist,
                                genre = entry.genre
                            )
                        resolved?.let { it to entry.playCount }
                    }
                    items(historyTracks, key = { "hist_${it.first.id}" }) { (track, playCount) ->
                        TrackRow(
                            track = track,
                            isPlayingNow = playbackState.currentTrack?.id == track.id,
                            isLiked = likedIds.contains(track.id),
                            onPlayClick = { onPlayTrack(track, historyTracks.map { it.first }) },
                            onLikeClick = { onToggleLike(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                            onDeleteClick = if (!track.isYouTubeStream) {
                                { onDeleteTrackClick(track) }
                            } else {
                                null
                            },
                            subtitleOverride = "$playCount plays · ${track.artist} · ${track.genre}",
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }

    // Playlist Detail Modal Sheet
    val currentPlaylist = selectedPlaylist?.let { sel ->
        (playlistsState as? UiState.Success)?.data?.firstOrNull { it.id == sel.id }
    }
    if (currentPlaylist != null) {
        PlaylistDetailSheet(
            isSignedIn = isSignedIn,
            playlist = currentPlaylist,
            tracks = currentPlaylist.trackIds.mapNotNull { id -> allTracks.firstOrNull { it.id == id } },
            playbackState = playbackState,
            likedIds = likedIds,
            onDismiss = { selectedPlaylist = null },
            onDeletePlaylist = {
                onDeletePlaylist(currentPlaylist)
                selectedPlaylist = null
            },
            onPlayTrack = { track, queue -> onPlayTrack(track, queue) },
            onToggleLike = onToggleLike,
            onRemoveTrack = { trackId -> onRemoveTrackFromPlaylist(currentPlaylist, trackId) }
        )
    }

    if (showImportYouTubeDialog) {
        ImportYouTubePlaylistDialog(
            onImport = onImportYouTubePlaylist,
            onDismiss = { showImportYouTubeDialog = false }
        )
    }
}

@Composable
private fun PlaylistCard(
    playlist: SyncedPlaylist,
    onClick: () -> Unit,
    onPlayAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val cardInteraction = remember { MutableInteractionSource() }
    val isPressed by cardInteraction.collectIsPressedAsState()
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "playlistCardScale"
    )
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainer,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = cardInteraction,
                indication = LocalIndication.current,
                onClick = onClick
            )
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(12.dp)
        ) {
            Image(
                painter = painterResource(id = coverDrawableForKey(playlist.coverKey)),
                contentDescription = playlist.name,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(64.dp)
                    .clip(RoundedCornerShape(12.dp))
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlist.trackIds.size} tracks",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (playlist.description.isNotBlank()) {
                    Text(
                        text = playlist.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            IconButton(
                onClick = onPlayAll,
                enabled = playlist.trackIds.isNotEmpty(),
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Play playlist",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PlaylistDetailSheet(
    isSignedIn: Boolean,
    playlist: SyncedPlaylist,
    tracks: List<Track>,
    playbackState: PlaybackUiState,
    likedIds: Set<String>,
    onDismiss: () -> Unit,
    onDeletePlaylist: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onRemoveTrack: (String) -> Unit
) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(id = coverDrawableForKey(playlist.coverKey)),
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(72.dp)
                        .clip(RoundedCornerShape(14.dp))
                )
                Spacer(modifier = Modifier.width(14.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = playlist.name,
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${tracks.size} songs · Saved locally",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                IconButton(onClick = onDeletePlaylist) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete playlist",
                        tint = MaterialTheme.colorScheme.error
                    )
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.End,
                modifier = Modifier.fillMaxWidth()
            ) {
                FilledTonalButton(
                    onClick = { if (tracks.isNotEmpty()) onPlayTrack(tracks.first(), tracks) },
                    enabled = tracks.isNotEmpty()
                ) {
                    Icon(Icons.Rounded.PlayArrow, contentDescription = null)
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Play All")
                }
            }

            Spacer(modifier = Modifier.height(14.dp))

            if (tracks.isEmpty()) {
                Text(
                    text = "This playlist is empty. Tap the '+' playlist button on any track to add songs.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 18.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(tracks, key = { it.id }) { track ->
                        TrackRow(
                            track = track,
                            isPlayingNow = playbackState.currentTrack?.id == track.id,
                            isLiked = likedIds.contains(track.id),
                            onPlayClick = { onPlayTrack(track, tracks) },
                            onLikeClick = { onToggleLike(track) },
                            onAddToPlaylistClick = { onRemoveTrack(track.id) },
                            subtitleOverride = "${track.artist} · Tap + icon to remove",
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }
        }
    }
}
