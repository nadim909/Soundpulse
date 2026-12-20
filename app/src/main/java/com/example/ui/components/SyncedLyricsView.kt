package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.lazy.LazyListLayoutInfo
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LrcParser
import com.example.model.LyricsCandidate
import com.example.model.LyricsUiState
import kotlin.math.abs
import kotlin.math.roundToInt

@Composable
fun LiveLyricTickerBar(
    lyricsState: LyricsUiState,
    positionMs: Long,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.78f),
        shape = RoundedCornerShape(14.dp),
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(14.dp))
            .clickable(onClick = onClick)
            .testTag("live_lyric_ticker_bar")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Lyrics,
                contentDescription = "Synced Lyrics",
                tint = MaterialTheme.colorScheme.secondary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(modifier = Modifier.width(10.dp))
            Column(modifier = Modifier.weight(1f)) {
                when (lyricsState) {
                    is LyricsUiState.Loaded -> {
                        val lines = lyricsState.result.lines
                        val activeIdx = LrcParser.activeLineIndex(
                            lines = lines,
                            positionMs = positionMs,
                            offsetMs = lyricsState.result.offsetMs
                        )
                        val currentLine = lines.getOrNull(activeIdx)?.text
                            ?: lines.firstOrNull()?.text
                            ?: "♪"
                        val nextLine = lines.getOrNull(activeIdx + 1)?.text
                        Text(
                            text = currentLine,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!nextLine.isNullOrBlank()) {
                            Text(
                                text = nextLine,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    is LyricsUiState.Loading -> {
                        Text(
                            text = "Identifying song & syncing lyrics...",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    is LyricsUiState.NotFound -> {
                        Text(
                            text = "Tap to identify song & find lyrics",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    LyricsUiState.Idle -> {
                        Text(
                            text = "Lyrics ready when playback starts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                }
            }
            Text(
                text = "Lyrics",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.secondary,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
fun SyncedLyricsPanel(
    lyricsState: LyricsUiState,
    positionMs: Long,
    isFloatingLyricsActive: Boolean = false,
    onToggleFloatingLyrics: () -> Unit = {},
    onOpenSongRecognizer: () -> Unit = {},
    onSeekToTimestamp: (Long) -> Unit,
    onIdentifySearch: (String) -> Unit,
    onSelectCandidate: (LyricsCandidate) -> Unit,
    onAdjustOffset: (Long) -> Unit,
    onResetOffset: () -> Unit,
    onRetryAutoIdentify: () -> Unit,
    modifier: Modifier = Modifier
) {
    val keyboard = LocalSoftwareKeyboardController.current
    var showIdentifyBar by remember { mutableStateOf(false) }
    val initialQuery = remember(lyricsState) {
        when (lyricsState) {
            is LyricsUiState.Loaded -> "${lyricsState.result.identifiedArtist} ${lyricsState.result.identifiedTitle}".trim()
            is LyricsUiState.NotFound -> lyricsState.suggestedQuery
            is LyricsUiState.Loading -> lyricsState.queryLabel
            LyricsUiState.Idle -> ""
        }
    }
    var searchQuery by remember(initialQuery) { mutableStateOf(initialQuery) }
    var autoAlignNonce by remember { mutableIntStateOf(0) }

    Column(modifier = modifier.fillMaxSize()) {
        // Top Identified Song & Search / Sync Controls
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.weight(1f)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.secondary,
                    modifier = Modifier.size(16.dp)
                )
                Spacer(modifier = Modifier.width(6.dp))
                when (lyricsState) {
                    is LyricsUiState.Loaded -> {
                        Column {
                            Text(
                                text = "${lyricsState.result.identifiedTitle} · ${lyricsState.result.identifiedArtist}",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = lyricsState.result.source,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (lyricsState.result.isSynced) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.tertiary,
                                maxLines = 1
                            )
                        }
                    }
                    is LyricsUiState.Loading -> {
                        Text(
                            text = "Identifying \"${lyricsState.queryLabel}\"...",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.secondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    is LyricsUiState.NotFound -> {
                        Text(
                            text = "Identify song to load synced lyrics",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.tertiary,
                            maxLines = 1
                        )
                    }
                    LyricsUiState.Idle -> {
                        Text(
                            text = "Lyrics Viewer",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(6.dp))

            Surface(
                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                shape = RoundedCornerShape(50),
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(50))
                    .clickable {
                        autoAlignNonce++
                        onRetryAutoIdentify()
                    }
                    .testTag("lyrics_auto_identify_button")
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.AutoFixHigh,
                        contentDescription = "Auto identify song and sync lyrics",
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Auto Sync",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.primary,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            IconButton(
                onClick = { showIdentifyBar = !showIdentifyBar },
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .testTag("lyrics_toggle_search_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Search,
                    contentDescription = "Search or identify song lyrics",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }

        AnimatedVisibility(visible = showIdentifyBar || lyricsState is LyricsUiState.NotFound) {
            Column(modifier = Modifier.padding(top = 6.dp, bottom = 8.dp)) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text("Song name, artist, or lyric line...") },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(
                            onSearch = {
                                keyboard?.hide()
                                onIdentifySearch(searchQuery)
                            }
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("lyrics_identify_input")
                    )
                    Button(
                        onClick = {
                            keyboard?.hide()
                            onIdentifySearch(searchQuery)
                        },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("lyrics_identify_submit")
                    ) {
                        Text("Find", maxLines = 1, softWrap = false)
                    }
                }
            }
        }

        when (lyricsState) {
            is LyricsUiState.Loading -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.secondary)
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Identifying song & fetching timed lyrics...",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
            is LyricsUiState.NotFound -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerLow,
                        shape = RoundedCornerShape(20.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.padding(22.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MusicNote,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.tertiary,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(10.dp))
                            Text(
                                text = lyricsState.message,
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "Tap Auto Sync above to match the song & align lines, or search manually.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            Spacer(modifier = Modifier.height(12.dp))
                            TextButton(onClick = {
                                autoAlignNonce++
                                onRetryAutoIdentify()
                            }) {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Auto-Identify & Sync")
                            }
                        }
                    }
                }
            }
            LyricsUiState.Idle -> {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "Play any song to view live synced lyrics",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            is LyricsUiState.Loaded -> {
                val result = lyricsState.result
                val lines = result.lines
                val activeIndex = LrcParser.activeLineIndex(
                    lines = lines,
                    positionMs = positionMs,
                    offsetMs = result.offsetMs
                )
                val listState = rememberLazyListState()
                val density = LocalDensity.current
                val itemSpacingDp = 6.dp
                val itemSpacingPx = with(density) { itemSpacingDp.toPx().roundToInt() }

                fun computeCenteredScroll(
                    targetIdx: Int,
                    itemSizePx: Int,
                    info: LazyListLayoutInfo
                ): Pair<Int, Int> {
                    val viewportHeight = info.viewportSize.height
                    if (viewportHeight <= 0) return targetIdx to 0
                    val desiredTop = ((viewportHeight - itemSizePx) / 2).coerceAtLeast(0)
                    if (info.beforeContentPadding >= desiredTop) {
                        return targetIdx to (info.beforeContentPadding - desiredTop).coerceAtLeast(0)
                    }
                    var remainingAbove = desiredTop - info.beforeContentPadding
                    val visibleMap = info.visibleItemsInfo.associate { it.index to it.size }
                    val avgSize = info.visibleItemsInfo
                        .takeIf { it.isNotEmpty() }
                        ?.let { items -> items.sumOf { it.size } / items.size }
                        ?: itemSizePx
                    var cursor = targetIdx - 1
                    while (cursor >= 0) {
                        val prevSpan = (visibleMap[cursor] ?: avgSize) + itemSpacingPx
                        if (remainingAbove <= prevSpan) {
                            return cursor to (prevSpan - remainingAbove).coerceAtLeast(0)
                        }
                        remainingAbove -= prevSpan
                        cursor--
                    }
                    return 0 to 0
                }

                LaunchedEffect(result.trackId) {
                    if (activeIndex < 0 && lines.isNotEmpty()) {
                        listState.scrollToItem(0)
                    }
                }

                LaunchedEffect(
                    activeIndex,
                    result.trackId,
                    result.offsetMs,
                    autoAlignNonce,
                    listState.layoutInfo.viewportSize.height
                ) {
                    if (activeIndex in lines.indices) {
                        val info = listState.layoutInfo
                        val viewportHeight = info.viewportSize.height
                        if (viewportHeight > 0) {
                            val avgSize = info.visibleItemsInfo
                                .takeIf { it.isNotEmpty() }
                                ?.let { items -> items.sumOf { it.size } / items.size }
                                ?: (viewportHeight / 3).coerceAtLeast(1)
                            val estimatedSize = info.visibleItemsInfo
                                .firstOrNull { it.index == activeIndex }
                                ?.size
                                ?: avgSize
                            val (targetIndex, targetOffset) = computeCenteredScroll(
                                targetIdx = activeIndex,
                                itemSizePx = estimatedSize,
                                info = info
                            )
                            listState.animateScrollToItem(index = targetIndex, scrollOffset = targetOffset)

                            // Re-center once actual wrapped height is measured if the line was off-screen
                            val updatedInfo = listState.layoutInfo
                            val actualItem = updatedInfo.visibleItemsInfo.firstOrNull { it.index == activeIndex }
                            if (actualItem != null && abs(actualItem.size - estimatedSize) > 6) {
                                val (refinedIndex, refinedOffset) = computeCenteredScroll(
                                    targetIdx = activeIndex,
                                    itemSizePx = actualItem.size,
                                    info = updatedInfo
                                )
                                listState.animateScrollToItem(index = refinedIndex, scrollOffset = refinedOffset)
                            }
                        } else {
                            listState.scrollToItem(index = activeIndex)
                        }
                    }
                }

                // Floating Lyrics & Mic Song Identifier controls row
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 2.dp)
                ) {
                    Surface(
                        color = if (isFloatingLyricsActive) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.24f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .border(
                                width = if (isFloatingLyricsActive) 1.dp else 0.dp,
                                color = if (isFloatingLyricsActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(50)
                            )
                            .clickable(onClick = onToggleFloatingLyrics)
                            .testTag("lyrics_floating_overlay_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PictureInPictureAlt,
                                contentDescription = "Toggle Floating Lyrics Overlay",
                                tint = if (isFloatingLyricsActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = if (isFloatingLyricsActive) "Floating ON" else "Float Lyrics",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (isFloatingLyricsActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenSongRecognizer)
                            .testTag("lyrics_identify_by_mic_button")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.GraphicEq,
                                contentDescription = "Identify song with microphone",
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = "Listen & Match",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                // Candidate version selector if multiple matches exist
                if (result.candidates.size > 1) {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        contentPadding = PaddingValues(vertical = 0.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(result.candidates, key = { it.id }) { candidate ->
                            val isSelected = candidate.trackName.equals(result.identifiedTitle, ignoreCase = true) &&
                                candidate.artistName.equals(result.identifiedArtist, ignoreCase = true) &&
                                candidate.durationSec == result.durationSec
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectCandidate(candidate) },
                                label = {
                                    Text(
                                        text = "${candidate.artistName.take(14)} (${formatDuration(candidate.durationSec)})",
                                        maxLines = 1,
                                        softWrap = false
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = MaterialTheme.colorScheme.secondary.copy(alpha = 0.2f),
                                    selectedLabelColor = MaterialTheme.colorScheme.secondary
                                )
                            )
                        }
                    }
                }

                // Sync Timing Offset Adjuster bar
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable { autoAlignNonce++ }
                            .padding(horizontal = 6.dp, vertical = 4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Sync,
                            contentDescription = "Align to current singing line",
                            tint = MaterialTheme.colorScheme.secondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        val secOffset = result.offsetMs / 1000f
                        val sign = if (secOffset > 0.01f) "+" else ""
                        Text(
                            text = "Sync: $sign${"%.1f".format(secOffset)}s · Align",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1
                        )
                    }
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        TextButton(onClick = { onAdjustOffset(-500L) }) {
                            Text("-0.5s", maxLines = 1, softWrap = false)
                        }
                        if (result.offsetMs != 0L) {
                            TextButton(onClick = onResetOffset) {
                                Text("Reset", maxLines = 1, softWrap = false)
                            }
                        }
                        TextButton(onClick = { onAdjustOffset(500L) }) {
                            Text("+0.5s", maxLines = 1, softWrap = false)
                        }
                    }
                }

                // Auto-scrolling Karaoke Lyrics List
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = 0.75f),
                    shape = RoundedCornerShape(22.dp),
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth()
                ) {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val verticalPadDp = (maxHeight * 0.24f).coerceIn(14.dp, 64.dp)
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = verticalPadDp),
                            verticalArrangement = Arrangement.spacedBy(itemSpacingDp),
                            modifier = Modifier
                                .fillMaxSize()
                                .testTag("synced_lyrics_list")
                        ) {
                            itemsIndexed(lines, key = { idx, line -> "${idx}_${line.timestampMs}" }) { index, line ->
                                val isActive = index == activeIndex
                                val isPast = activeIndex >= 0 && index < activeIndex

                                val textColor by animateColorAsState(
                                    targetValue = when {
                                        isActive -> MaterialTheme.colorScheme.onSurface
                                        isPast -> MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f)
                                        else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.72f)
                                    },
                                    animationSpec = tween(220),
                                    label = "lyricColor"
                                )
                                val scale by animateFloatAsState(
                                    targetValue = if (isActive) 1.02f else 1.0f,
                                    animationSpec = tween(220),
                                    label = "lyricScale"
                                )

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .then(
                                            if (isActive) {
                                                Modifier
                                                    .background(
                                                        Brush.horizontalGradient(
                                                            listOf(
                                                                MaterialTheme.colorScheme.primary.copy(alpha = 0.24f),
                                                                MaterialTheme.colorScheme.secondary.copy(alpha = 0.18f)
                                                            )
                                                        )
                                                    )
                                                    .border(
                                                        width = 1.dp,
                                                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.45f),
                                                        shape = RoundedCornerShape(14.dp)
                                                    )
                                            } else {
                                                Modifier
                                            }
                                        )
                                        .clickable {
                                            val seekTarget = (line.timestampMs - result.offsetMs).coerceAtLeast(0L)
                                            onSeekToTimestamp(seekTarget)
                                        }
                                        .padding(horizontal = 12.dp, vertical = 9.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = formatMillis(line.timestampMs),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            maxLines = 1,
                                            softWrap = false,
                                            modifier = Modifier.width(44.dp)
                                        )
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = line.text,
                                            style = MaterialTheme.typography.bodyLarge.copy(
                                                fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                                            ),
                                            color = textColor,
                                            modifier = Modifier
                                                .weight(1f)
                                                .padding(end = 6.dp)
                                                .graphicsLayer {
                                                    transformOrigin = TransformOrigin(0f, 0.5f)
                                                    scaleX = scale
                                                    scaleY = scale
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
    }
}
