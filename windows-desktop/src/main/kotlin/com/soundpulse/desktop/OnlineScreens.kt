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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.OpenInNew
import androidx.compose.material.icons.filled.PlaylistPlay
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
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
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

@Composable
fun SearchScreen(
    query: String,
    mode: SearchMode,
    isSearching: Boolean,
    songResults: List<DesktopTrack>,
    playlistResults: List<DesktopPlaylist>,
    savedPlaylistIds: Set<String>,
    apiKeyConfigured: Boolean,
    onQueryChange: (String) -> Unit,
    onModeChange: (SearchMode) -> Unit,
    onSearch: () -> Unit,
    onOpenTrack: (DesktopTrack) -> Unit,
    onLookupLyrics: (DesktopTrack) -> Unit,
    onSavePlaylist: (DesktopPlaylist) -> Unit,
    onOpenPlaylist: (DesktopPlaylist) -> Unit,
    onOpenInBrowser: (String) -> Unit,
    onGoToSettings: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("YouTube Search", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Search YouTube songs and playlists right from Windows.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(14.dp))

        if (!apiKeyConfigured) {
            Surface(
                modifier = Modifier.fillMaxWidth(),
                color = MaterialTheme.colorScheme.primaryContainer,
                shape = RoundedCornerShape(12.dp),
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        "YouTube API key is not set yet. Add YOUTUBE_API_KEY in GitHub Secrets or Settings.",
                        modifier = Modifier.weight(1f),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        style = MaterialTheme.typography.bodyMedium,
                    )
                    Spacer(Modifier.width(12.dp))
                    OutlinedButton(onClick = onGoToSettings) {
                        Text("Open Settings")
                    }
                }
            }
            Spacer(Modifier.height(14.dp))
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            OutlinedTextField(
                value = query,
                onValueChange = onQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = {
                    Text(
                        if (mode == SearchMode.SONGS) "Search songs or artists"
                        else "Search playlists or paste a YouTube playlist URL"
                    )
                },
            )
            Button(
                onClick = onSearch,
                enabled = query.isNotBlank() && !isSearching,
                modifier = Modifier.height(54.dp),
            ) {
                Icon(Icons.Filled.Search, contentDescription = "Search", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isSearching) "Searching..." else "Search")
            }
        }

        Spacer(Modifier.height(12.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SearchMode.entries.forEach { option ->
                FilterChip(
                    selected = mode == option,
                    onClick = { onModeChange(option) },
                    label = { Text(option.label) },
                )
            }
        }
        Spacer(Modifier.height(16.dp))

        when {
            isSearching -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            mode == SearchMode.SONGS && songResults.isEmpty() -> {
                EmptyStateCard(
                    icon = Icons.Filled.Search,
                    title = "Search for music on YouTube",
                    subtitle = "Results let you open the track or jump straight into synced lyrics.",
                )
            }
            mode == SearchMode.PLAYLISTS && playlistResults.isEmpty() -> {
                EmptyStateCard(
                    icon = Icons.Filled.PlaylistPlay,
                    title = "Search or paste a YouTube playlist",
                    subtitle = "Save any playlist to your library or browse its tracks right inside SoundPulse.",
                )
            }
            mode == SearchMode.SONGS -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(songResults, key = { it.id }) { track ->
                        TrackRowCard(
                            track = track,
                            onPlay = { onOpenTrack(track) },
                            onLyrics = { onLookupLyrics(track) },
                        )
                    }
                }
            }
            else -> {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                    contentPadding = PaddingValues(bottom = 24.dp),
                ) {
                    items(playlistResults, key = { it.id }) { playlist ->
                        val isSaved = playlist.id in savedPlaylistIds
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
                                        playlist.channelTitle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                IconButton(onClick = { onOpenInBrowser(playlist.youtubeUrl) }) {
                                    Icon(Icons.Filled.OpenInNew, contentDescription = "Open on YouTube")
                                }
                                OutlinedButton(onClick = { onSavePlaylist(playlist) }) {
                                    Icon(
                                        if (isSaved) Icons.Filled.Check else Icons.Filled.Add,
                                        contentDescription = null,
                                        modifier = Modifier.size(18.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(if (isSaved) "Saved" else "Save")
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
fun LyricsScreen(
    trackQuery: String,
    artistQuery: String,
    isLoading: Boolean,
    result: DesktopLyricsResult?,
    onTrackQueryChange: (String) -> Unit,
    onArtistQueryChange: (String) -> Unit,
    onSearch: () -> Unit,
) {
    Column(modifier = Modifier.fillMaxSize().padding(24.dp)) {
        Text("Lyrics Lookup", style = MaterialTheme.typography.headlineMedium)
        Spacer(Modifier.height(4.dp))
        Text(
            "Powered by LRCLIB with synced timestamps when available.",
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
                value = trackQuery,
                onValueChange = onTrackQueryChange,
                modifier = Modifier.weight(1f),
                singleLine = true,
                label = { Text("Song title") },
            )
            OutlinedTextField(
                value = artistQuery,
                onValueChange = onArtistQueryChange,
                modifier = Modifier.weight(0.8f),
                singleLine = true,
                label = { Text("Artist (optional)") },
            )
            Button(
                onClick = onSearch,
                enabled = trackQuery.isNotBlank() && !isLoading,
                modifier = Modifier.height(54.dp),
            ) {
                Icon(Icons.Filled.Lyrics, contentDescription = "Find lyrics", modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text(if (isLoading) "Loading..." else "Find Lyrics")
            }
        }

        Spacer(Modifier.height(18.dp))

        when {
            isLoading -> {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            }
            result == null -> {
                EmptyStateCard(
                    icon = Icons.Filled.Lyrics,
                    title = "No lyrics loaded",
                    subtitle = "Enter a song title above or click the lyrics icon on any track.",
                )
            }
            else -> {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(16.dp),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Text(result.trackName, style = MaterialTheme.typography.titleLarge)
                        Text(
                            "${result.artistName} • ${result.source}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(14.dp))

                        if (result.syncedLines.isNotEmpty()) {
                            LazyColumn(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                items(result.syncedLines) { line ->
                                    Row(verticalAlignment = Alignment.Top) {
                                        Text(
                                            line.formattedTime,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontFamily = FontFamily.Monospace,
                                            color = MaterialTheme.colorScheme.secondary,
                                            modifier = Modifier.width(56.dp),
                                        )
                                        Text(
                                            line.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                        )
                                    }
                                }
                            }
                        } else {
                            LazyColumn {
                                item {
                                    Text(
                                        result.plainLyrics,
                                        style = MaterialTheme.typography.bodyMedium,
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
fun SettingsScreen(
    apiKeyInput: String,
    musicFolderInput: String,
    hasBundledKey: Boolean,
    onApiKeyChange: (String) -> Unit,
    onMusicFolderChange: (String) -> Unit,
    onPickFolder: () -> Unit,
    onSave: () -> Unit,
) {
    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        Text("Settings", style = MaterialTheme.typography.headlineMedium)
        Text(
            "SoundPulse Desktop v${DesktopConfig.appVersion} • Settings are stored in ~/.soundpulse/",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )

        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(16.dp),
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Text("YouTube Data API v3 Key", style = MaterialTheme.typography.titleMedium)
                Text(
                    if (hasBundledKey) {
                        "A build-time key is already bundled. Entering a key below overrides it locally."
                    } else {
                        "Optional: set YOUTUBE_API_KEY in GitHub Secrets when building, or enter your key here."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedTextField(
                    value = apiKeyInput,
                    onValueChange = onApiKeyChange,
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    visualTransformation = PasswordVisualTransformation(),
                    label = { Text("YouTube API key") },
                )

                Text("Local Music Folder", style = MaterialTheme.typography.titleMedium)
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    OutlinedTextField(
                        value = musicFolderInput,
                        onValueChange = onMusicFolderChange,
                        modifier = Modifier.weight(1f),
                        singleLine = true,
                        label = { Text("Music folder path") },
                    )
                    OutlinedButton(onClick = onPickFolder, modifier = Modifier.height(54.dp)) {
                        Icon(Icons.Filled.FolderOpen, contentDescription = "Browse", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Browse")
                    }
                }

                Button(onClick = onSave) {
                    Text("Save Settings")
                }
            }
        }
    }
}
