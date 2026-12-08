package com.example.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.media.PlaybackUiState
import com.example.model.Track
import com.example.ui.components.TrackRow

private enum class SearchSourceFilter(val label: String) {
    ALL("All"),
    ONLINE("Online"),
    LOCAL("Local Phone")
}

private val QuickSearchTopics = listOf(
    "Arijit Singh",
    "Bangla Song",
    "Lo-Fi Beats",
    "Pop Hits",
    "Hip-Hop",
    "Acoustic",
    "Synthwave",
    "Chill"
)

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun OnlineSearchScreen(
    allTracks: List<Track>,
    trendingOnlineTracks: List<Track>,
    playbackState: PlaybackUiState,
    likedTrackIds: Set<String>,
    offlineTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onlineSearchResults: List<Track>,
    isSearchingOnline: Boolean,
    onlineSearchError: String?,
    isYouTubeApiKeyConfigured: Boolean,
    isSignedIn: Boolean = false,
    isYouTubeSignedIn: Boolean = false,
    onGoogleSignInClick: () -> Unit = {},
    onYouTubeSignInClick: () -> Unit = {},
    onSearchOnline: (String) -> Unit,
    onClearOnlineSearch: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onOpenSettings: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(SearchSourceFilter.ALL) }

    val submitSearch: (String) -> Unit = { query ->
        val trimmed = query.trim()
        keyboardController?.hide()
        if (trimmed.isNotEmpty()) {
            onSearchOnline(trimmed)
        } else {
            onClearOnlineSearch()
        }
    }

    val clearAllSearch: () -> Unit = {
        searchQuery = ""
        onClearOnlineSearch()
    }

    val localMatches = remember(allTracks, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) {
            allTracks
        } else {
            allTracks.filter { track ->
                track.title.contains(trimmed, ignoreCase = true) ||
                    track.artist.contains(trimmed, ignoreCase = true) ||
                    track.album.contains(trimmed, ignoreCase = true) ||
                    track.genre.contains(trimmed, ignoreCase = true)
            }
        }
    }

    val showOnlineSection = selectedFilter != SearchSourceFilter.LOCAL
    val showLocalSection = selectedFilter != SearchSourceFilter.ONLINE
    val hasActiveQuery = searchQuery.isNotBlank()

    LazyColumn(
        contentPadding = PaddingValues(
            start = 16.dp,
            end = 16.dp,
            top = 12.dp,
            bottom = 148.dp
        ),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        modifier = Modifier.fillMaxSize()
    ) {
        // Header
        item {
            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = "Search Music",
                        style = MaterialTheme.typography.headlineMedium,
                        color = MaterialTheme.colorScheme.onBackground,
                        modifier = Modifier.weight(1f)
                    )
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
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Search & play YouTube Music official tracks or filter local phone music",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                            .height(42.dp)
                            .testTag("search_yt_signin_button")
                    ) {
                        Icon(
                            imageVector = if (isYouTubeSignedIn) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircle,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(
                            text = if (isYouTubeSignedIn) "YouTube Signed In" else "YouTube Login",
                            maxLines = 1,
                            softWrap = false
                        )
                    }

                    FilledTonalButton(
                        onClick = if (isSignedIn) onOpenSettings else onGoogleSignInClick,
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .height(42.dp)
                            .testTag("search_google_signin_button")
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
                            softWrap = false
                        )
                    }
                }
            }
        }

        if (!isYouTubeApiKeyConfigured && showOnlineSection) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        verticalArrangement = Arrangement.spacedBy(4.dp),
                        modifier = Modifier.padding(14.dp)
                    ) {
                        Text(
                            text = "YouTube Data API Key Needed",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                        Text(
                            text = "Add YOUTUBE_API_KEY in the AI Studio Secrets panel so SoundPulse can search and play full YouTube songs in the official embedded player.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Unified Search Input + Search Button
        item {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { updated ->
                        searchQuery = updated
                        if (updated.isBlank()) {
                            onClearOnlineSearch()
                        }
                    },
                    placeholder = { Text("Search YouTube & local songs...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search music")
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = clearAllSearch) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                            }
                        }
                    },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(
                        onSearch = { submitSearch(searchQuery) }
                    ),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("unified_search_input")
                )

                FilledTonalButton(
                    onClick = { submitSearch(searchQuery) },
                    enabled = searchQuery.isNotBlank() && !isSearchingOnline,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("unified_search_button")
                ) {
                    if (isSearchingOnline) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Search")
                    }
                }
            }
        }

        // Source Filter Chips (All / Online / Local Phone)
        item {
            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                SearchSourceFilter.entries.forEach { filter ->
                    val icon = when (filter) {
                        SearchSourceFilter.ALL -> Icons.Rounded.Search
                        SearchSourceFilter.ONLINE -> Icons.Rounded.Public
                        SearchSourceFilter.LOCAL -> Icons.Rounded.PhoneAndroid
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = { selectedFilter = filter },
                        label = { Text(filter.label) },
                        leadingIcon = {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = if (filter == SearchSourceFilter.LOCAL) {
                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f)
                            } else {
                                MaterialTheme.colorScheme.primary.copy(alpha = 0.22f)
                            },
                            selectedLabelColor = if (filter == SearchSourceFilter.LOCAL) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            },
                            selectedLeadingIconColor = if (filter == SearchSourceFilter.LOCAL) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.primary
                            }
                        ),
                        modifier = Modifier.testTag("search_filter_${filter.name.lowercase()}")
                    )
                }
            }
        }

        // Quick search genre chips
        if (!hasActiveQuery && onlineSearchResults.isEmpty()) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Quick Genres",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        QuickSearchTopics.forEach { topic ->
                            AssistChip(
                                onClick = {
                                    searchQuery = topic
                                    submitSearch(topic)
                                },
                                label = { Text(topic) }
                            )
                        }
                    }
                }
            }
        }

        // Online Search Error
        if (showOnlineSection && !onlineSearchError.isNullOrBlank()) {
            item {
                Surface(
                    color = MaterialTheme.colorScheme.errorContainer,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                    ) {
                        Text(
                            text = onlineSearchError,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onErrorContainer,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = { submitSearch(searchQuery) }) {
                            Text("Retry")
                        }
                    }
                }
            }
        }

        // Online Music Results (Search or Trending Full-Length Tracks)
        if (showOnlineSection) {
            if (isSearchingOnline || onlineSearchResults.isNotEmpty() || hasActiveQuery) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Public,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "YouTube Music Results",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (onlineSearchResults.isNotEmpty()) {
                            Text(
                                text = "${onlineSearchResults.size} songs",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (isSearchingOnline && onlineSearchResults.isEmpty()) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp)
                        ) {
                            CircularProgressIndicator(
                                color = MaterialTheme.colorScheme.primary,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "Searching YouTube music...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (onlineSearchResults.isEmpty() && hasActiveQuery && onlineSearchError.isNullOrBlank()) {
                    item {
                        EmptySearchSectionCard(
                            title = "Tap Search to query YouTube Music",
                            subtitle = "Press Search to find playable YouTube tracks for \"$searchQuery\"."
                        )
                    }
                } else {
                    items(onlineSearchResults, key = { "online_${it.id}" }) { track ->
                        TrackRow(
                            track = track,
                            isPlayingNow = playbackState.currentTrack?.id == track.id,
                            isLiked = likedTrackIds.contains(track.id),
                            isOfflineDownloaded = offlineTrackIds.contains(track.id),
                            downloadProgress = downloadProgress[track.id],
                            onPlayClick = { onPlayTrack(track, onlineSearchResults) },
                            onLikeClick = { onToggleLike(track) },
                            onDownloadClick = { onDownloadClick(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) }
                        )
                    }
                }
            } else if (trendingOnlineTracks.isNotEmpty()) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.LocalFireDepartment,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Text(
                                text = "Trending on YouTube",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        Text(
                            text = "${trendingOnlineTracks.size} songs",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
                items(trendingOnlineTracks, key = { "trending_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isPlayingNow = playbackState.currentTrack?.id == track.id,
                        isLiked = likedTrackIds.contains(track.id),
                        isOfflineDownloaded = offlineTrackIds.contains(track.id),
                        downloadProgress = downloadProgress[track.id],
                        onPlayClick = { onPlayTrack(track, trendingOnlineTracks) },
                        onLikeClick = { onToggleLike(track) },
                        onDownloadClick = { onDownloadClick(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) }
                    )
                }
            }
        }

        // Local Phone Music Results
        if (showLocalSection && (hasActiveQuery || selectedFilter == SearchSourceFilter.LOCAL)) {
            item {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Local Phone Music",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                    Text(
                        text = "${localMatches.size} songs",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
            }

            if (localMatches.isEmpty()) {
                item {
                    EmptySearchSectionCard(
                        title = if (allTracks.isEmpty()) {
                            "No local phone songs scanned yet"
                        } else {
                            "No local songs match \"$searchQuery\""
                        },
                        subtitle = if (allTracks.isEmpty()) {
                            "Scan your phone memory in Settings to include local songs in search."
                        } else {
                            "Try another title, artist, or genre."
                        }
                    )
                }
            } else {
                items(localMatches, key = { "local_search_${it.id}" }) { track ->
                    TrackRow(
                        track = track,
                        isPlayingNow = playbackState.currentTrack?.id == track.id,
                        isLiked = likedTrackIds.contains(track.id),
                        isOfflineDownloaded = offlineTrackIds.contains(track.id),
                        downloadProgress = downloadProgress[track.id],
                        onPlayClick = { onPlayTrack(track, localMatches) },
                        onLikeClick = { onToggleLike(track) },
                        onDownloadClick = { onDownloadClick(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun EmptySearchSectionCard(
    title: String,
    subtitle: String
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        shape = RoundedCornerShape(16.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            verticalArrangement = Arrangement.spacedBy(4.dp),
            modifier = Modifier.padding(16.dp)
        ) {
            Text(text = title, style = MaterialTheme.typography.titleSmall)
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}
