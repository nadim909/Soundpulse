package com.soundpulse.desktop

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Lyrics
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.QueueMusic
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Window
import androidx.compose.ui.window.application
import androidx.compose.ui.window.rememberWindowState
import java.io.File
import javax.swing.JFileChooser
import javax.swing.SwingUtilities
import kotlinx.coroutines.launch

fun main() = application {
    Window(
        onCloseRequest = ::exitApplication,
        title = "SoundPulse",
        state = rememberWindowState(size = DpSize(1160.dp, 760.dp)),
    ) {
        SoundPulseDesktopTheme {
            SoundPulseDesktopApp()
        }
    }
}

@Composable
private fun SoundPulseDesktopApp() {
    val scope = rememberCoroutineScope()
    val youtubeRepo = remember { DesktopYouTubeRepository() }
    val lyricsRepo = remember { DesktopLyricsRepository() }
    val localLibrary = remember { DesktopLocalLibrary() }

    var activeTab by remember { mutableStateOf(DesktopTab.HOME) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    var userApiKey by remember {
        mutableStateOf(DesktopConfig.loadUserSettings().getProperty("youtube.api.key", ""))
    }
    var musicFolder by remember { mutableStateOf(DesktopConfig.resolveMusicFolder()) }
    val effectiveApiKey by remember(userApiKey) {
        derivedStateOf { DesktopConfig.resolveYouTubeApiKey(userApiKey) }
    }
    val hasBundledKey = remember { DesktopConfig.resolveYouTubeApiKey("").isNotBlank() }

    var localTracks by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var isScanning by remember { mutableStateOf(false) }
    var libraryFilter by remember { mutableStateOf("") }
    var selectedArtist by remember { mutableStateOf<String?>(null) }

    val artistGroups by remember(localTracks) {
        derivedStateOf {
            localTracks.groupBy { it.artist.ifBlank { "Unknown Artist" } }
                .entries
                .sortedBy { it.key.lowercase() }
                .map { ArtistGroup(it.key, it.value) }
        }
    }

    var savedPlaylists by remember { mutableStateOf(localLibrary.loadSavedPlaylists()) }
    var playlistImportInput by remember { mutableStateOf("") }
    var isImportingPlaylist by remember { mutableStateOf(false) }
    var selectedPlaylist by remember { mutableStateOf<DesktopPlaylist?>(null) }
    var playlistTracks by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var isLoadingPlaylistTracks by remember { mutableStateOf(false) }

    var searchQuery by remember { mutableStateOf("") }
    var searchMode by remember { mutableStateOf(SearchMode.SONGS) }
    var isSearching by remember { mutableStateOf(false) }
    var songResults by remember { mutableStateOf<List<DesktopTrack>>(emptyList()) }
    var playlistResults by remember { mutableStateOf<List<DesktopPlaylist>>(emptyList()) }

    var lyricsTrackQuery by remember { mutableStateOf("") }
    var lyricsArtistQuery by remember { mutableStateOf("") }
    var isLoadingLyrics by remember { mutableStateOf(false) }
    var lyricsResult by remember { mutableStateOf<DesktopLyricsResult?>(null) }

    fun scanMusicFolder(path: String) {
        if (path.isBlank()) return
        scope.launch {
            isScanning = true
            val found = localLibrary.scanFolder(path)
            localTracks = found
            isScanning = false
            statusMessage = "Indexed ${found.size} audio file${if (found.size == 1) "" else "s"}."
        }
    }

    fun openFolderPicker() {
        SwingUtilities.invokeLater {
            val chooser = JFileChooser().apply {
                dialogTitle = "Select Music Folder"
                fileSelectionMode = JFileChooser.DIRECTORIES_ONLY
                val current = File(musicFolder)
                if (musicFolder.isNotBlank() && current.isDirectory) {
                    currentDirectory = current
                }
            }
            if (chooser.showOpenDialog(null) == JFileChooser.APPROVE_OPTION) {
                val chosen = chooser.selectedFile.absolutePath
                musicFolder = chosen
                DesktopConfig.saveUserSettings(userApiKey, chosen)
                scanMusicFolder(chosen)
            }
        }
    }

    fun lookupLyrics(track: DesktopTrack) {
        lyricsTrackQuery = track.title
        lyricsArtistQuery = track.artist
        activeTab = DesktopTab.LYRICS
        scope.launch {
            isLoadingLyrics = true
            lyricsRepo.searchLyrics(track.title, track.artist)
                .onSuccess { result ->
                    lyricsResult = result
                    if (result == null) statusMessage = "No lyrics found on LRCLIB."
                }
                .onFailure { statusMessage = it.message ?: "Failed to fetch lyrics." }
            isLoadingLyrics = false
        }
    }

    fun openPlaylistDetails(playlist: DesktopPlaylist) {
        selectedPlaylist = playlist
        activeTab = DesktopTab.PLAYLISTS
        scope.launch {
            isLoadingPlaylistTracks = true
            playlistTracks = emptyList()
            youtubeRepo.fetchPlaylistTracks(playlist.id, effectiveApiKey)
                .onSuccess { playlistTracks = it }
                .onFailure { statusMessage = it.message ?: "Unable to load playlist tracks." }
            isLoadingPlaylistTracks = false
        }
    }

    fun savePlaylist(playlist: DesktopPlaylist) {
        if (savedPlaylists.any { it.id == playlist.id }) {
            statusMessage = "\"${playlist.title}\" is already saved."
            return
        }
        val updated = listOf(playlist) + savedPlaylists
        savedPlaylists = updated
        localLibrary.savePlaylists(updated)
        statusMessage = "Saved \"${playlist.title}\"."
    }

    LaunchedEffect(Unit) {
        if (musicFolder.isNotBlank()) {
            scanMusicFolder(musicFolder)
        }
    }

    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
        Row(modifier = Modifier.fillMaxSize()) {
            NavigationRail(
                modifier = Modifier.fillMaxHeight().width(92.dp),
                containerColor = MaterialTheme.colorScheme.surface,
                header = {
                    Column(
                        modifier = Modifier.padding(top = 18.dp, bottom = 14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                Icons.Filled.MusicNote,
                                contentDescription = "SoundPulse",
                                tint = MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "Pulse",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                },
            ) {
                DesktopTab.entries.forEach { tab ->
                    val icon = when (tab) {
                        DesktopTab.HOME -> Icons.Filled.Home
                        DesktopTab.ARTISTS -> Icons.Filled.Person
                        DesktopTab.SEARCH -> Icons.Filled.Search
                        DesktopTab.PLAYLISTS -> Icons.Filled.QueueMusic
                        DesktopTab.LYRICS -> Icons.Filled.Lyrics
                        DesktopTab.SETTINGS -> Icons.Filled.Settings
                    }
                    NavigationRailItem(
                        selected = activeTab == tab,
                        onClick = { activeTab = tab },
                        icon = { Icon(icon, contentDescription = tab.label) },
                        label = { Text(tab.label) },
                    )
                }
            }

            Column(modifier = Modifier.weight(1f).fillMaxHeight()) {
                statusMessage?.let { message ->
                    Surface(
                        modifier = Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(12.dp),
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Text(message, style = MaterialTheme.typography.bodyMedium, modifier = Modifier.weight(1f))
                            IconButton(onClick = { statusMessage = null }) {
                                Icon(Icons.Filled.Close, contentDescription = "Dismiss")
                            }
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    when (activeTab) {
                        DesktopTab.HOME -> LocalLibraryScreen(
                            musicFolder = musicFolder,
                            tracks = localTracks,
                            isScanning = isScanning,
                            filterQuery = libraryFilter,
                            onFilterChange = { libraryFilter = it },
                            onPickFolder = ::openFolderPicker,
                            onRescan = { scanMusicFolder(musicFolder) },
                            onOpenTrack = { track ->
                                SystemLauncher.openTrack(track)
                                    .onFailure { statusMessage = it.message ?: "Unable to open track." }
                            },
                            onLookupLyrics = ::lookupLyrics,
                        )
                        DesktopTab.ARTISTS -> ArtistsScreen(
                            artists = artistGroups,
                            selectedArtistName = selectedArtist,
                            onSelectArtist = { selectedArtist = it },
                            onOpenTrack = { track ->
                                SystemLauncher.openTrack(track)
                                    .onFailure { statusMessage = it.message ?: "Unable to open track." }
                            },
                            onLookupLyrics = ::lookupLyrics,
                        )
                        DesktopTab.SEARCH -> SearchScreen(
                            query = searchQuery,
                            mode = searchMode,
                            isSearching = isSearching,
                            songResults = songResults,
                            playlistResults = playlistResults,
                            savedPlaylistIds = savedPlaylists.map { it.id }.toSet(),
                            apiKeyConfigured = effectiveApiKey.isNotBlank(),
                            onQueryChange = { searchQuery = it },
                            onModeChange = { searchMode = it },
                            onSearch = {
                                scope.launch {
                                    isSearching = true
                                    if (searchMode == SearchMode.SONGS) {
                                        youtubeRepo.searchSongs(searchQuery, effectiveApiKey)
                                            .onSuccess { songResults = it }
                                            .onFailure { statusMessage = it.message ?: "Song search failed." }
                                    } else {
                                        val directId = youtubeRepo.extractPlaylistId(searchQuery)
                                        if (directId != null) {
                                            youtubeRepo.fetchPlaylistDetails(directId, effectiveApiKey)
                                                .onSuccess { playlistResults = listOf(it) }
                                                .onFailure { statusMessage = it.message ?: "Playlist lookup failed." }
                                        } else {
                                            youtubeRepo.searchPlaylists(searchQuery, effectiveApiKey)
                                                .onSuccess { playlistResults = it }
                                                .onFailure { statusMessage = it.message ?: "Playlist search failed." }
                                        }
                                    }
                                    isSearching = false
                                }
                            },
                            onOpenTrack = { track ->
                                SystemLauncher.openTrack(track)
                                    .onFailure { statusMessage = it.message ?: "Unable to open track." }
                            },
                            onLookupLyrics = ::lookupLyrics,
                            onSavePlaylist = ::savePlaylist,
                            onOpenPlaylist = ::openPlaylistDetails,
                            onOpenInBrowser = { url ->
                                SystemLauncher.openUrl(url)
                                    .onFailure { statusMessage = it.message ?: "Unable to open browser." }
                            },
                            onGoToSettings = { activeTab = DesktopTab.SETTINGS },
                        )
                        DesktopTab.PLAYLISTS -> PlaylistsScreen(
                            playlists = savedPlaylists,
                            importInput = playlistImportInput,
                            isBusy = isImportingPlaylist,
                            selectedPlaylist = selectedPlaylist,
                            playlistTracks = playlistTracks,
                            isLoadingTracks = isLoadingPlaylistTracks,
                            onImportInputChange = { playlistImportInput = it },
                            onImportPlaylist = {
                                scope.launch {
                                    isImportingPlaylist = true
                                    youtubeRepo.fetchPlaylistDetails(playlistImportInput, effectiveApiKey)
                                        .onSuccess { playlist ->
                                            savePlaylist(playlist)
                                            playlistImportInput = ""
                                        }
                                        .onFailure { statusMessage = it.message ?: "Playlist import failed." }
                                    isImportingPlaylist = false
                                }
                            },
                            onOpenPlaylist = ::openPlaylistDetails,
                            onBackFromPlaylist = { selectedPlaylist = null },
                            onRemovePlaylist = { playlist ->
                                val updated = savedPlaylists.filterNot { it.id == playlist.id }
                                savedPlaylists = updated
                                localLibrary.savePlaylists(updated)
                                if (selectedPlaylist?.id == playlist.id) selectedPlaylist = null
                                statusMessage = "Removed \"${playlist.title}\"."
                            },
                            onOpenInBrowser = { url ->
                                SystemLauncher.openUrl(url)
                                    .onFailure { statusMessage = it.message ?: "Unable to open browser." }
                            },
                            onOpenTrack = { track ->
                                SystemLauncher.openTrack(track)
                                    .onFailure { statusMessage = it.message ?: "Unable to open track." }
                            },
                            onLookupLyrics = ::lookupLyrics,
                        )
                        DesktopTab.LYRICS -> LyricsScreen(
                            trackQuery = lyricsTrackQuery,
                            artistQuery = lyricsArtistQuery,
                            isLoading = isLoadingLyrics,
                            result = lyricsResult,
                            onTrackQueryChange = { lyricsTrackQuery = it },
                            onArtistQueryChange = { lyricsArtistQuery = it },
                            onSearch = {
                                scope.launch {
                                    isLoadingLyrics = true
                                    lyricsRepo.searchLyrics(lyricsTrackQuery, lyricsArtistQuery)
                                        .onSuccess { result ->
                                            lyricsResult = result
                                            if (result == null) statusMessage = "No lyrics found on LRCLIB."
                                        }
                                        .onFailure { statusMessage = it.message ?: "Lyrics lookup failed." }
                                    isLoadingLyrics = false
                                }
                            },
                        )
                        DesktopTab.SETTINGS -> SettingsScreen(
                            apiKeyInput = userApiKey,
                            musicFolderInput = musicFolder,
                            hasBundledKey = hasBundledKey,
                            onApiKeyChange = { userApiKey = it },
                            onMusicFolderChange = { musicFolder = it },
                            onPickFolder = ::openFolderPicker,
                            onSave = {
                                DesktopConfig.saveUserSettings(userApiKey, musicFolder)
                                statusMessage = "Settings saved."
                                if (musicFolder.isNotBlank()) scanMusicFolder(musicFolder)
                            },
                        )
                    }
                }
            }
        }
    }
}
