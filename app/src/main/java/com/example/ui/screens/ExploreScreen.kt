package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.media.PlaybackUiState
import com.example.model.Track
import com.example.model.TrackSortOption
import com.example.ui.components.TrackRow
import com.example.ui.components.formatDuration
import com.example.ui.theme.LocalAppStrings

private data class FolderGroup(
    val name: String,
    val tracks: List<Track>,
    val totalDurationSec: Int
)

@Composable
fun ExploreScreen(
    allTracks: List<Track>,
    playbackState: PlaybackUiState,
    likedTrackIds: Set<String>,
    offlineTrackIds: Set<String>,
    downloadProgress: Map<String, Float>,
    onPlayTrack: (Track, List<Track>) -> Unit,
    onToggleLike: (Track) -> Unit,
    onDownloadClick: (Track) -> Unit,
    onAddToPlaylistClick: (Track) -> Unit,
    onPlayNextClick: (Track) -> Unit = {},
    onAddToQueueClick: (Track) -> Unit = {},
    onOpenSettings: () -> Unit
) {
    val strings = LocalAppStrings.current
    var searchQuery by remember { mutableStateOf("") }
    var selectedGenre by remember { mutableStateOf("All") }
    var offlineFilterOnly by remember { mutableStateOf(false) }
    var folderViewMode by rememberSaveable { mutableStateOf(false) }
    var selectedFolderName by rememberSaveable { mutableStateOf<String?>(null) }
    var sortOption by rememberSaveable { mutableStateOf(TrackSortOption.RECENTLY_ADDED) }
    var showSortMenu by remember { mutableStateOf(false) }

    BackHandler(enabled = folderViewMode && selectedFolderName != null) {
        selectedFolderName = null
    }

    val availableGenres = remember(allTracks) {
        listOf("All") + allTracks.map { it.genre }.filter { it.isNotBlank() }.distinct().sorted()
    }

    val filteredSortedTracks = remember(
        allTracks,
        searchQuery,
        selectedGenre,
        offlineFilterOnly,
        offlineTrackIds,
        sortOption,
        folderViewMode,
        selectedFolderName
    ) {
        val base = allTracks.filter { track ->
            val matchesQuery = searchQuery.isBlank() ||
                track.title.contains(searchQuery, ignoreCase = true) ||
                track.artist.contains(searchQuery, ignoreCase = true) ||
                track.album.contains(searchQuery, ignoreCase = true) ||
                track.genre.contains(searchQuery, ignoreCase = true) ||
                track.folderPath.contains(searchQuery, ignoreCase = true)
            val matchesGenre = selectedGenre == "All" || track.genre.equals(selectedGenre, ignoreCase = true)
            val matchesOffline = !offlineFilterOnly || offlineTrackIds.contains(track.id) || track.localImportedUri != null
            val matchesFolder = !folderViewMode || selectedFolderName == null ||
                (track.folderPath.ifBlank { "Phone Music" } == selectedFolderName)
            matchesQuery && matchesGenre && matchesOffline && matchesFolder
        }
        when (sortOption) {
            TrackSortOption.RECENTLY_ADDED -> base.sortedByDescending { it.dateAddedSec }
            TrackSortOption.TITLE_AZ -> base.sortedBy { it.title.lowercase() }
            TrackSortOption.ARTIST_AZ -> base.sortedBy { it.artist.lowercase() }
            TrackSortOption.DURATION_DESC -> base.sortedByDescending { it.durationSec }
            TrackSortOption.DURATION_ASC -> base.sortedBy { it.durationSec }
        }
    }

    val folderGroups = remember(filteredSortedTracks) {
        filteredSortedTracks
            .groupBy { it.folderPath.ifBlank { "Phone Music" } }
            .entries
            .map { (name, tracks) ->
                FolderGroup(
                    name = name,
                    tracks = tracks,
                    totalDurationSec = tracks.sumOf { it.durationSec }
                )
            }
            .sortedBy { it.name.lowercase() }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = strings.exploreTitle,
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
                        contentDescription = strings.settingsTitle,
                        tint = MaterialTheme.colorScheme.onSurface
                    )
                }
            }
            Spacer(modifier = Modifier.height(10.dp))

            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = {
                    Text(
                        if (strings.isBangla) {
                            "ফোন বা সেভ করা গান খুঁজুন..."
                        } else {
                            "Filter local & saved songs..."
                        }
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = "Filter library")
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Clear, contentDescription = "Clear filter")
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("explore_search_input")
            )
        }

        // View Mode (All Songs vs Folders) + Sort Menu + Filters
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            modifier = Modifier.padding(vertical = 4.dp)
        ) {
            item {
                FilterChip(
                    selected = !folderViewMode,
                    onClick = {
                        folderViewMode = false
                        selectedFolderName = null
                    },
                    label = { Text(strings.allSongsTab) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.MusicNote,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.testTag("explore_mode_songs")
                )
            }
            item {
                FilterChip(
                    selected = folderViewMode,
                    onClick = { folderViewMode = true },
                    label = { Text(strings.foldersTab) },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.22f),
                        selectedLabelColor = MaterialTheme.colorScheme.tertiary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.tertiary
                    ),
                    modifier = Modifier.testTag("explore_mode_folders")
                )
            }
            item {
                Box {
                    FilterChip(
                        selected = true,
                        onClick = { showSortMenu = true },
                        label = {
                            Text(
                                "${strings.sortLabel}: ${if (strings.isBangla) sortOption.bnLabel else sortOption.label}"
                            )
                        },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            selectedLabelColor = MaterialTheme.colorScheme.onSurface
                        ),
                        modifier = Modifier.testTag("explore_sort_button")
                    )
                    DropdownMenu(
                        expanded = showSortMenu,
                        onDismissRequest = { showSortMenu = false }
                    ) {
                        TrackSortOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (strings.isBangla) option.bnLabel else option.label,
                                        fontWeight = if (option == sortOption) FontWeight.Bold else FontWeight.Normal
                                    )
                                },
                                onClick = {
                                    sortOption = option
                                    showSortMenu = false
                                }
                            )
                        }
                    }
                }
            }
            item {
                FilterChip(
                    selected = offlineFilterOnly,
                    onClick = { offlineFilterOnly = !offlineFilterOnly },
                    label = { Text(if (strings.isBangla) "ফোন মেমরি" else "On Device") },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.DownloadDone,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                        selectedLabelColor = MaterialTheme.colorScheme.secondary,
                        selectedLeadingIconColor = MaterialTheme.colorScheme.secondary
                    )
                )
            }
            items(availableGenres) { genre ->
                FilterChip(
                    selected = selectedGenre == genre,
                    onClick = { selectedGenre = genre },
                    label = { Text(genre) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                        selectedLabelColor = MaterialTheme.colorScheme.primary
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        val exploreViewKey = when {
            filteredSortedTracks.isEmpty() -> "empty"
            folderViewMode && selectedFolderName == null -> "folders"
            else -> "tracks_${selectedFolderName.orEmpty()}"
        }

        AnimatedContent(
            targetState = exploreViewKey,
            transitionSpec = {
                (fadeIn(tween(220)) + slideInHorizontally(tween(240)) { it / 14 })
                    .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(180)) { -it / 16 })
            },
            modifier = Modifier.weight(1f),
            label = "exploreModeTransition"
        ) { viewKey ->
        if (viewKey == "empty") {
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                shape = RoundedCornerShape(18.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    modifier = Modifier.padding(28.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.MusicNote,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(38.dp)
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = if (allTracks.isEmpty()) "No local songs loaded yet" else "No matching tracks found",
                        style = MaterialTheme.typography.titleMedium
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (allTracks.isEmpty()) {
                            "Scan phone memory in Settings or search online songs in the Search tab."
                        } else {
                            "Try a different keyword or clear genre filters."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        } else if (viewKey == "folders") {
            LazyColumn(
                contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 148.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                item {
                    Text(
                        text = if (strings.isBangla) {
                            "${folderGroups.size}টি ফোল্ডার"
                        } else {
                            "${folderGroups.size} folders"
                        },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                items(folderGroups, key = { it.name }) { folder ->
                    val folderInteraction = remember { MutableInteractionSource() }
                    val isFolderPressed by folderInteraction.collectIsPressedAsState()
                    val folderScale by animateFloatAsState(
                        targetValue = if (isFolderPressed) 0.97f else 1f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "folderPress_${folder.name}"
                    )
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .animateItem()
                            .graphicsLayer {
                                scaleX = folderScale
                                scaleY = folderScale
                            }
                            .clip(RoundedCornerShape(16.dp))
                            .clickable(
                                interactionSource = folderInteraction,
                                indication = LocalIndication.current,
                                onClick = { selectedFolderName = folder.name }
                            )
                            .testTag("folder_row_${folder.name}")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 14.dp)
                        ) {
                            Surface(
                                color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.size(46.dp)
                            ) {
                                Box(contentAlignment = Alignment.Center) {
                                    Icon(
                                        imageVector = Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.tertiary,
                                        modifier = Modifier.size(24.dp)
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (strings.isBangla) {
                                        "${folder.tracks.size}টি গান · ${formatDuration(folder.totalDurationSec)}"
                                    } else {
                                        "${folder.tracks.size} tracks · ${formatDuration(folder.totalDurationSec)}"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onPlayTrack(folder.tracks.first(), folder.tracks) },
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play folder",
                                    tint = MaterialTheme.colorScheme.primary
                                )
                            }
                        }
                    }
                }
            }
        } else {
            LazyColumn(
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 4.dp,
                    bottom = 148.dp
                ),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxSize()
            ) {
                if (folderViewMode && selectedFolderName != null) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 8.dp, vertical = 6.dp)
                            ) {
                                IconButton(
                                    onClick = { selectedFolderName = null },
                                    modifier = Modifier.minimumInteractiveComponentSize()
                                ) {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                        contentDescription = "All folders"
                                    )
                                }
                                Icon(
                                    imageVector = Icons.Rounded.Folder,
                                    contentDescription = null,
                                    tint = MaterialTheme.colorScheme.tertiary,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                Text(
                                    text = selectedFolderName.orEmpty(),
                                    style = MaterialTheme.typography.titleMedium,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text(
                            text = if (strings.isBangla) {
                                "${filteredSortedTracks.size}টি গান"
                            } else {
                                "${filteredSortedTracks.size} tracks"
                            },
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                items(filteredSortedTracks, key = { it.id }) { track ->
                    TrackRow(
                        track = track,
                        isPlayingNow = playbackState.currentTrack?.id == track.id,
                        isLiked = likedTrackIds.contains(track.id),
                        isOfflineDownloaded = offlineTrackIds.contains(track.id),
                        downloadProgress = downloadProgress[track.id],
                        onPlayClick = { onPlayTrack(track, filteredSortedTracks) },
                        onLikeClick = { onToggleLike(track) },
                        onDownloadClick = { onDownloadClick(track) },
                        onAddToPlaylistClick = { onAddToPlaylistClick(track) },
                        onPlayNextClick = { onPlayNextClick(track) },
                        onAddToQueueClick = { onAddToQueueClick(track) },
                        modifier = Modifier.animateItem()
                    )
                }
            }
        }
        }
    }
}
