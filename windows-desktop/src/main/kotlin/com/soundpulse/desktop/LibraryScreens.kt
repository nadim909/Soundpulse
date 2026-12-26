package com.soundpulse.desktop

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun LocalLibraryScreen(
    musicFolder: String,
    tracks: List<DesktopTrack>,
    isScanning: Boolean,
    filterQuery: String,
    onFilterChange: (String) -> Unit,
    onPickFolder: () -> Unit,
    onRescan: () -> Unit,
    onOpenTrack: (DesktopTrack) -> Unit,
    onLookupLyrics: (DesktopTrack) -> Unit,
) {
    val filtered = if (filterQuery.isBlank()) {
        tracks
    } else {
        val q = filterQuery.trim().lowercase()
        tracks.filter {
            it.title.lowercase().contains(q) ||
                it.artist.lowercase().contains(q) ||
                it.album.lowercase().contains(q)
        }
    }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("Local Music Library", style = MaterialTheme.typography.headlineMedium)
                Spacer(Modifier.height(4.dp))
                Text(
                    text = if (musicFolder.isBlank()) {
                        "Choose a music folder on your PC to index audio files."
                    } else {
                        "$musicFolder • ${tracks.size} tracks"
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Spacer(Modifier.width(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(onClick = onRescan, enabled = musicFolder.isNotBlank() && !isScanning) {
                    Icon(Icons.Filled.Refresh, contentDescription = "Rescan", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Rescan")
                }
                Button(onClick = onPickFolder) {
                    Icon(Icons.Filled.FolderOpen, contentDescription = "Choose folder", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Choose Folder")
                }
            }
        }

        Spacer(Modifier.height(16.dp))
        OutlinedTextField(
            value = filterQuery,
            onValueChange = onFilterChange,
            modifier = Modifier.fillMaxWidth(),
            singleLine = true,
            label = { Text("Filter tracks, artists, or folders") },
        )
        Spacer(Modifier.height(16.dp))

        when {
            isScanning -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            filtered.isEmpty() -> {
                EmptyStateCard(
                    icon = Icons.Filled.MusicNote,
                    title = if (tracks.isEmpty()) "No local audio files found" else "No matching tracks",
                    subtitle = if (tracks.isEmpty()) {
                        "Pick a folder containing MP3, FLAC, WAV, M4A, or OGG files to start listening."
                    } else {
                        "Try clearing your filter query."
                    },
                )
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(filtered, key = { it.id }) { track ->
                        TrackRowCard(
                            track = track,
                            onPlay = { onOpenTrack(track) },
                            onLyrics = { onLookupLyrics(track) },
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun ArtistsScreen(
    artists: List<ArtistGroup>,
    selectedArtistName: String?,
    onSelectArtist: (String?) -> Unit,
    onOpenTrack: (DesktopTrack) -> Unit,
    onLookupLyrics: (DesktopTrack) -> Unit,
) {
    val selectedArtist = artists.firstOrNull { it.name == selectedArtistName }

    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        if (selectedArtist != null) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = { onSelectArtist(null) }) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to artists")
                }
                Spacer(Modifier.width(8.dp))
                Column {
                    Text(selectedArtist.name, style = MaterialTheme.typography.headlineMedium)
                    Text(
                        "${selectedArtist.tracks.size} local tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Spacer(Modifier.height(16.dp))
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(bottom = 24.dp),
            ) {
                items(selectedArtist.tracks, key = { it.id }) { track ->
                    TrackRowCard(
                        track = track,
                        onPlay = { onOpenTrack(track) },
                        onLyrics = { onLookupLyrics(track) },
                    )
                }
            }
        } else {
            Text("Artists", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "${artists.size} artists grouped from your local library",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            if (artists.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.Person,
                    title = "No artists yet",
                    subtitle = "Choose a music folder in the Library tab to populate your artists view.",
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(artists, key = { it.name }) { group ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onSelectArtist(group.name) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Text(
                                        text = group.name.take(1).uppercase(),
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        group.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        "${group.tracks.size} track${if (group.tracks.size == 1) "" else "s"}",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun PlaylistsScreen(
    playlists: List<DesktopPlaylist>,
    importInput: String,
    isBusy: Boolean,
    selectedPlaylist: DesktopPlaylist?,
    playlistTracks: List<DesktopTrack>,
    isLoadingTracks: Boolean,
    onImportInputChange: (String) -> Unit,
    onImportPlaylist: () -> Unit,
    onOpenPlaylist: (DesktopPlaylist) -> Unit,
    onBackFromPlaylist: () -> Unit,
    onRemovePlaylist: (DesktopPlaylist) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onOpenTrack: (DesktopTrack) -> Unit,
    onLookupLyrics: (DesktopTrack) -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        if (selectedPlaylist != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                IconButton(onClick = onBackFromPlaylist) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to playlists")
                }
                Spacer(Modifier.width(8.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        selectedPlaylist.title,
                        style = MaterialTheme.typography.headlineMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        "${selectedPlaylist.channelTitle} • ${playlistTracks.size} loaded tracks",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                OutlinedButton(onClick = { onOpenInBrowser(selectedPlaylist.youtubeUrl) }) {
                    Icon(Icons.Filled.OpenInNew, contentDescription = "Open in browser", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Open on YouTube")
                }
            }
            Spacer(Modifier.height(16.dp))

            when {
                isLoadingTracks -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                playlistTracks.isEmpty() -> {
                    EmptyStateCard(
                        icon = Icons.Filled.QueueMusic,
                        title = "No tracks loaded",
                        subtitle = "Make sure your YouTube API key is configured in Settings, or open the playlist directly on YouTube.",
                    )
                }
                else -> {
                    LazyColumn(
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        contentPadding = PaddingValues(bottom = 24.dp),
                    ) {
                        items(playlistTracks, key = { it.id }) { track ->
                            TrackRowCard(
                                track = track,
                                onPlay = { onOpenTrack(track) },
                                onLyrics = { onLookupLyrics(track) },
                            )
                        }
                    }
                }
            }
        } else {
            Text("YouTube Playlists", style = MaterialTheme.typography.headlineMedium)
            Spacer(Modifier.height(4.dp))
            Text(
                "Import playlists by URL or ID, or save them directly from Search.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                OutlinedTextField(
                    value = importInput,
                    onValueChange = onImportInputChange,
                    modifier = Modifier.weight(1f),
                    singleLine = true,
                    label = { Text("Paste YouTube playlist URL or ID") },
                )
                Button(
                    onClick = onImportPlaylist,
                    enabled = importInput.isNotBlank() && !isBusy,
                    modifier = Modifier.height(54.dp),
                ) {
                    Icon(Icons.Filled.Add, contentDescription = "Import playlist", modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text(if (isBusy) "Importing..." else "Import")
                }
            }
            Spacer(Modifier.height(18.dp))

            if (playlists.isEmpty()) {
                EmptyStateCard(
                    icon = Icons.Filled.PlaylistPlay,
                    title = "No saved playlists",
                    subtitle = "Paste a YouTube playlist URL above or switch Search to Playlists mode.",
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        Card(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { onOpenPlaylist(playlist) },
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            shape = RoundedCornerShape(14.dp),
                        ) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(MaterialTheme.colorScheme.secondaryContainer),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    Icon(
                                        Icons.Filled.PlaylistPlay,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                                    )
                                }
                                Spacer(Modifier.width(14.dp))
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        playlist.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                    Text(
                                        buildString {
                                            append(playlist.channelTitle)
                                            if (playlist.itemCount > 0) append(" • ${playlist.itemCount} videos")
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onOpenInBrowser(playlist.youtubeUrl) }) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = "Open on YouTube")
                                }
                                IconButton(onClick = { onRemovePlaylist(playlist) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Remove playlist",
                                        tint = MaterialTheme.colorScheme.error,
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun TrackRowCard(
    track: DesktopTrack,
    onPlay: () -> Unit,
    onLyrics: () -> Unit,
) {
    Card(
        modifier = Modifier.fillMaxWidth().clickable(onClick = onPlay),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        shape = RoundedCornerShape(14.dp),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(
                modifier = Modifier
                    .size(42.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(MaterialTheme.colorScheme.surfaceVariant),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    Icons.Filled.MusicNote,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    track.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Medium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    "${track.artist} • ${track.source}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            IconButton(onClick = onLyrics) {
                Icon(Icons.Filled.Lyrics, contentDescription = "Find lyrics")
            }
            IconButton(onClick = onPlay) {
                Icon(
                    if (track.isLocal) Icons.Filled.PlayArrow else Icons.Filled.OpenInNew,
                    contentDescription = if (track.isLocal) "Play track" else "Open track",
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}

@Composable
fun EmptyStateCard(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(16.dp),
    ) {
        Column(
            modifier = Modifier.padding(32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(44.dp),
                tint = MaterialTheme.colorScheme.primary,
            )
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleLarge)
            Spacer(Modifier.height(6.dp))
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
}
