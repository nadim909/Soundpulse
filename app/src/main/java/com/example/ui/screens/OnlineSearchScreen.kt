package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.example.data.remote.OnlineMusicRepository
import com.example.media.PlaybackUiState
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.example.model.YouTubePlaylistSummary
import com.example.ui.components.TrackRow
import com.example.ui.components.YouTubePlaylistCard

private enum class SearchSourceFilter(val label: String) {
    ALL("All"),
    ONLINE("Songs"),
    PLAYLISTS("Playlists"),
    LOCAL("Local")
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
    savedPlaylists: List<SyncedPlaylist>,
    savedYouTubePlaylists: List<YouTubePlaylistSummary>,
    trendingOnlineTracks: List<Track>,
    playbackState: PlaybackUiState,
    likedTrackIds: Set<String>,
    onlineSearchResults: List<Track>,
    isSearchingOnline: Boolean,
    onlineSearchError: String?,
    onlinePlaylistResults: List<YouTubePlaylistSummary>,
    isSearchingPlaylists: Boolean,
    onlinePlaylistError: String?,
    isYouTubeApiKeyConfigured: Boolean,
    isSignedIn: Boolean = false,
    isYouTubeSignedIn: Boolean = false,
    onGoogleSignInClick: () -> Unit = {},
    onYouTubeSignInClick: () -> Unit = {},
    onVoiceSearchClick: () -> Unit = {},
    onPlayYouTubeLink: (String) -> Unit = {},
    onImportYouTubePlaylist: (String) -> Unit = {},
    onSearchOnline: (String) -> Unit,
    onSearchPlaylists: (String) -> Unit,
    onOpenYouTubePlaylist: (YouTubePlaylistSummary) -> Unit,
    onToggleSaveYouTubePlaylist: (YouTubePlaylistSummary) -> Unit,
    onClearOnlineSearch: () -> Unit,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onOpenSettings: () -> Unit
) {
    val keyboardController = LocalSoftwareKeyboardController.current
    val clipboardManager = LocalClipboardManager.current
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var selectedFilter by rememberSaveable { mutableStateOf(SearchSourceFilter.ALL) }
    var showYouTubeLinkDialog by remember { mutableStateOf(false) }
    var linkDraft by rememberSaveable { mutableStateOf("") }
    val detectedPlaylistId = remember(searchQuery) {
        if (searchQuery.contains("youtu", ignoreCase = true) || searchQuery.contains("list=", ignoreCase = true)) {
            OnlineMusicRepository.extractYouTubePlaylistId(searchQuery)
        } else {
            null
        }
    }
    val detectedLinkVideoId = remember(searchQuery, detectedPlaylistId) {
        if (detectedPlaylistId == null && searchQuery.contains("youtu", ignoreCase = true)) {
            OnlineMusicRepository.extractYouTubeVideoId(searchQuery)
        } else {
            null
        }
    }

    val submitSearch: (String) -> Unit = { query ->
        val trimmed = query.trim()
        keyboardController?.hide()
        if (trimmed.isNotEmpty()) {
            when (selectedFilter) {
                SearchSourceFilter.PLAYLISTS -> onSearchPlaylists(trimmed)
                SearchSourceFilter.ONLINE -> onSearchOnline(trimmed)
                SearchSourceFilter.ALL -> {
                    onSearchOnline(trimmed)
                    onSearchPlaylists(trimmed)
                }
                SearchSourceFilter.LOCAL -> Unit
            }
        } else {
            onClearOnlineSearch()
        }
    }

    val clearAllSearch: () -> Unit = {
        searchQuery = ""
        onClearOnlineSearch()
    }

    val savedYouTubeIds = remember(savedYouTubePlaylists) {
        savedYouTubePlaylists.map { it.playlistId }.toSet()
    }

    val matchingLocalPlaylists = remember(savedPlaylists, searchQuery) {
        val trimmed = searchQuery.trim()
        if (trimmed.isEmpty()) savedPlaylists
        else savedPlaylists.filter {
            it.name.contains(trimmed, ignoreCase = true) ||
                it.description.contains(trimmed, ignoreCase = true)
        }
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

    val showOnlineSection = selectedFilter == SearchSourceFilter.ALL || selectedFilter == SearchSourceFilter.ONLINE
    val showPlaylistsSection = selectedFilter == SearchSourceFilter.ALL || selectedFilter == SearchSourceFilter.PLAYLISTS
    val showLocalSection = selectedFilter == SearchSourceFilter.ALL || selectedFilter == SearchSourceFilter.LOCAL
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
                    text = "Search songs, YouTube playlists, or local phone music",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(modifier = Modifier.height(10.dp))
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
                    contentPadding = PaddingValues(horizontal = 14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("search_yt_signin_button")
                ) {
                    Icon(
                        imageVector = if (isYouTubeSignedIn) Icons.Rounded.CheckCircle else Icons.Rounded.PlayCircle,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = if (isYouTubeSignedIn) "YouTube Signed In" else "YouTube Login",
                        maxLines = 1,
                        softWrap = false
                    )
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
                    placeholder = { Text("Search songs, playlists, or link...") },
                    leadingIcon = {
                        Icon(Icons.Rounded.Search, contentDescription = "Search music")
                    },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (searchQuery.isNotEmpty()) {
                                IconButton(onClick = clearAllSearch) {
                                    Icon(Icons.Rounded.Clear, contentDescription = "Clear search")
                                }
                            }
                            IconButton(
                                onClick = onVoiceSearchClick,
                                modifier = Modifier
                                    .minimumInteractiveComponentSize()
                                    .testTag("search_voice_mic_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Voice search with Google",
                                    tint = MaterialTheme.colorScheme.primary
                                )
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
                    enabled = searchQuery.isNotBlank() && !(isSearchingOnline || isSearchingPlaylists),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(54.dp)
                        .testTag("unified_search_button")
                ) {
                    if (isSearchingOnline || isSearchingPlaylists) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(18.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Text("Search")
                    }
                }
            }

            AnimatedVisibility(
                visible = detectedPlaylistId != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.primary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = "YouTube playlist detected",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = {
                                keyboardController?.hide()
                                onImportYouTubePlaylist(searchQuery)
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Text("Open & Save")
                        }
                    }
                }
            }

            AnimatedVisibility(
                visible = detectedLinkVideoId != null,
                enter = expandVertically() + fadeIn(),
                exit = shrinkVertically() + fadeOut()
            ) {
                Surface(
                    color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Link,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Text(
                                text = "YouTube link detected",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Button(
                            onClick = {
                                keyboardController?.hide()
                                onPlayYouTubeLink(searchQuery)
                            },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 12.dp),
                            modifier = Modifier.heightIn(min = 48.dp)
                        ) {
                            Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Play Link")
                        }
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))
            OutlinedButton(
                onClick = {
                    val clip = clipboardManager.getText()?.text.orEmpty().trim()
                    if (OnlineMusicRepository.extractYouTubeVideoId(clip) != null) {
                        linkDraft = clip
                    }
                    showYouTubeLinkDialog = true
                },
                shape = RoundedCornerShape(14.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag("search_youtube_link_pill")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Link,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(modifier = Modifier.width(8.dp))
                Text("Paste & Play YouTube Link", maxLines = 1, softWrap = false)
            }
        }

        // Source Filter Chips (All / Songs / Playlists / Local)
        item {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                items(SearchSourceFilter.entries) { filter ->
                    val icon = when (filter) {
                        SearchSourceFilter.ALL -> Icons.Rounded.Search
                        SearchSourceFilter.ONLINE -> Icons.Rounded.Public
                        SearchSourceFilter.PLAYLISTS -> Icons.AutoMirrored.Rounded.PlaylistPlay
                        SearchSourceFilter.LOCAL -> Icons.Rounded.PhoneAndroid
                    }
                    FilterChip(
                        selected = selectedFilter == filter,
                        onClick = {
                            selectedFilter = filter
                            if (filter == SearchSourceFilter.PLAYLISTS &&
                                searchQuery.isNotBlank() &&
                                onlinePlaylistResults.isEmpty()
                            ) {
                                onSearchPlaylists(searchQuery.trim())
                            }
                        },
                        label = { Text(filter.label, maxLines = 1, softWrap = false) },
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
                            onPlayClick = { onPlayTrack(track, onlineSearchResults) },
                            onLikeClick = { onToggleLike(track) },
                            onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                            modifier = Modifier.animateItem()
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
                        onPlayClick = { onPlayTrack(track, trendingOnlineTracks) },
                        onLikeClick = { onToggleLike(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }

        // Playlist Results (YouTube Playlists + Matching Saved Playlists)
        if (showPlaylistsSection && (hasActiveQuery || selectedFilter == SearchSourceFilter.PLAYLISTS || onlinePlaylistResults.isNotEmpty())) {
            if (!onlinePlaylistError.isNullOrBlank()) {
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
                                text = onlinePlaylistError,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.weight(1f)
                            )
                            TextButton(onClick = { onSearchPlaylists(searchQuery.trim()) }) {
                                Text("Retry")
                            }
                        }
                    }
                }
            }

            if (isSearchingPlaylists || onlinePlaylistResults.isNotEmpty() || selectedFilter == SearchSourceFilter.PLAYLISTS) {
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
                                imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp)
                            )
                            Text(
                                text = "YouTube Playlists",
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onBackground
                            )
                        }
                        if (onlinePlaylistResults.isNotEmpty()) {
                            Text(
                                text = "${onlinePlaylistResults.size} lists",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    }
                }

                if (isSearchingPlaylists && onlinePlaylistResults.isEmpty()) {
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
                                text = "Searching YouTube playlists...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                } else if (onlinePlaylistResults.isEmpty() && selectedFilter == SearchSourceFilter.PLAYLISTS) {
                    item {
                        EmptySearchSectionCard(
                            title = if (hasActiveQuery) "No YouTube playlists loaded yet" else "Search for YouTube playlists",
                            subtitle = if (hasActiveQuery) {
                                "Tap Search to find YouTube playlists for \"$searchQuery\"."
                            } else {
                                "Type a mood, artist, or paste a playlist link above."
                            }
                        )
                    }
                } else {
                    items(onlinePlaylistResults, key = { "search_yt_pl_${it.playlistId}" }) { ytPlaylist ->
                        YouTubePlaylistCard(
                            playlist = ytPlaylist,
                            isSaved = savedYouTubeIds.contains(ytPlaylist.playlistId),
                            onClick = { onOpenYouTubePlaylist(ytPlaylist) },
                            onToggleSave = { onToggleSaveYouTubePlaylist(ytPlaylist) },
                            modifier = Modifier.animateItem()
                        )
                    }
                }
            }

            if (matchingLocalPlaylists.isNotEmpty() && selectedFilter == SearchSourceFilter.PLAYLISTS) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.QueueMusic,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(18.dp)
                        )
                        Text(
                            text = "Your Saved Playlists (${matchingLocalPlaylists.size})",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }
                }
                items(matchingLocalPlaylists, key = { "search_local_pl_${it.id}" }) { playlist ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp),
                            modifier = Modifier.padding(14.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.QueueMusic,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = playlist.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "${playlist.trackIds.size} tracks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = {
                                    val tracks = playlist.trackIds.mapNotNull { id ->
                                        allTracks.firstOrNull { it.id == id }
                                    }
                                    if (tracks.isNotEmpty()) {
                                        onPlayTrack(tracks.first(), tracks)
                                    }
                                },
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
                        onPlayClick = { onPlayTrack(track, localMatches) },
                        onLikeClick = { onToggleLike(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
    }

    if (showYouTubeLinkDialog) {
        AlertDialog(
            onDismissRequest = { showYouTubeLinkDialog = false },
            title = { Text("Play YouTube Link") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = "Paste any youtube.com, youtu.be, music.youtube.com, or Shorts URL to stream it directly in SoundPulse.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = linkDraft,
                        onValueChange = { linkDraft = it },
                        placeholder = { Text("https://youtu.be/... or youtube.com/watch?v=...") },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                    TextButton(
                        onClick = {
                            val clip = clipboardManager.getText()?.text.orEmpty().trim()
                            if (clip.isNotBlank()) linkDraft = clip
                        },
                        modifier = Modifier.heightIn(min = 48.dp)
                    ) {
                        Icon(Icons.Rounded.ContentPaste, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Paste from Clipboard")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showYouTubeLinkDialog = false
                        searchQuery = linkDraft.trim()
                        onPlayYouTubeLink(linkDraft)
                    },
                    enabled = OnlineMusicRepository.extractYouTubeVideoId(linkDraft) != null,
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Play Now")
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showYouTubeLinkDialog = false },
                    modifier = Modifier.heightIn(min = 48.dp)
                ) {
                    Text("Cancel")
                }
            }
        )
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
