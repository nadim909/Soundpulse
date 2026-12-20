package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.LocalIndication
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Battery1Bar
import androidx.compose.material.icons.rounded.Battery3Bar
import androidx.compose.material.icons.rounded.Battery5Bar
import androidx.compose.material.icons.rounded.BatteryFull
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bluetooth
import androidx.compose.material.icons.rounded.BluetoothConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.SettingsBluetooth
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Speaker
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.Usb
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.scale
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.media.AudioOutputState
import com.example.media.AudioRouteDevice
import com.example.media.PlaybackUiState
import com.example.media.YouTubeEmbeddedPlayerHolder
import com.example.model.EqualizerPreset
import com.example.model.LyricsCandidate
import com.example.model.LyricsUiState
import com.example.model.RepeatModeOption
import com.example.model.SleepTimerState
import com.example.model.SyncedPlaylist
import com.example.model.Track
import com.example.model.coverDrawableForKey
import com.example.ui.theme.LocalAppStrings
import com.example.ui.theme.LocalPlayerGlowEnabled
import com.example.ui.theme.LocalPulseGlowColors
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin

fun formatDuration(seconds: Int): String {
    val mins = seconds / 60
    val secs = seconds % 60
    return "%d:%02d".format(mins, secs)
}

fun formatMillis(ms: Long): String {
    val totalSec = (ms / 1000L).toInt().coerceAtLeast(0)
    return formatDuration(totalSec)
}

@Composable
fun BluetoothBatteryBadge(
    batteryPercent: Int?,
    modifier: Modifier = Modifier
) {
    if (batteryPercent == null) return
    val tint = when {
        batteryPercent <= 20 -> MaterialTheme.colorScheme.primary
        batteryPercent <= 45 -> MaterialTheme.colorScheme.tertiary
        else -> MaterialTheme.colorScheme.secondary
    }
    val icon = when {
        batteryPercent >= 85 -> Icons.Rounded.BatteryFull
        batteryPercent >= 55 -> Icons.Rounded.Battery5Bar
        batteryPercent >= 25 -> Icons.Rounded.Battery3Bar
        else -> Icons.Rounded.Battery1Bar
    }
    Surface(
        color = tint.copy(alpha = 0.16f),
        shape = RoundedCornerShape(8.dp),
        modifier = modifier
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = "Bluetooth battery $batteryPercent%",
                tint = tint,
                modifier = Modifier.size(13.dp)
            )
            Spacer(modifier = Modifier.width(2.dp))
            Text(
                text = "$batteryPercent%",
                style = MaterialTheme.typography.labelSmall,
                color = tint,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}

@Composable
private fun OrbitingAlbumGlow(
    glowStart: Color,
    glowEnd: Color,
    isPlaying: Boolean,
    glowFactor: Float,
    artworkSize: Dp,
    cornerRadius: Dp,
    modifier: Modifier = Modifier
) {
    val orbitTransition = rememberInfiniteTransition(label = "albumOrbitGlow")
    val orbitAngle by orbitTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 4800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "orbitAngle"
    )
    val playIntensity by animateFloatAsState(
        targetValue = if (isPlaying) 1f else 0.52f,
        animationSpec = tween(durationMillis = 360),
        label = "orbitPlayIntensity"
    )

    Canvas(modifier = modifier) {
        val strength = (glowFactor * playIntensity).coerceIn(0f, 1f)
        if (strength <= 0.01f) return@Canvas

        val cx = size.width * 0.5f
        val cy = size.height * 0.5f
        val rad = orbitAngle * (PI.toFloat() / 180f)
        val cosA = cos(rad)
        val sinA = sin(rad)
        val orbitRadius = size.minDimension * 0.34f

        val p1 = Offset(cx + cosA * orbitRadius, cy + sinA * orbitRadius)
        val p2 = Offset(cx - cosA * orbitRadius, cy - sinA * orbitRadius)
        val p3 = Offset(cx - sinA * (orbitRadius * 0.85f), cy + cosA * (orbitRadius * 0.85f))

        // Orbiting ambient halos sweeping around the outside of the album artwork
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowStart.copy(alpha = (0.72f * strength).coerceIn(0f, 0.72f)),
                    glowStart.copy(alpha = (0.24f * strength).coerceIn(0f, 0.28f)),
                    Color.Transparent
                ),
                center = p1,
                radius = size.minDimension * 0.36f
            ),
            center = p1,
            radius = size.minDimension * 0.36f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowEnd.copy(alpha = (0.64f * strength).coerceIn(0f, 0.64f)),
                    glowEnd.copy(alpha = (0.20f * strength).coerceIn(0f, 0.24f)),
                    Color.Transparent
                ),
                center = p2,
                radius = size.minDimension * 0.34f
            ),
            center = p2,
            radius = size.minDimension * 0.34f
        )
        drawCircle(
            brush = Brush.radialGradient(
                colors = listOf(
                    glowStart.copy(alpha = (0.32f * strength).coerceIn(0f, 0.36f)),
                    Color.Transparent
                ),
                center = p3,
                radius = size.minDimension * 0.26f
            ),
            center = p3,
            radius = size.minDimension * 0.26f
        )

        // Luminous sweeping aura hugging the rounded perimeter of the artwork
        val artPx = artworkSize.toPx()
        val ringPx = (artPx + 6.dp.toPx()).coerceAtMost(size.minDimension)
        val ringTopLeft = Offset((size.width - ringPx) * 0.5f, (size.height - ringPx) * 0.5f)
        val cornerPx = CornerRadius(cornerRadius.toPx(), cornerRadius.toPx())
        val sweepBrush = Brush.linearGradient(
            colors = listOf(
                glowStart.copy(alpha = (0.90f * strength).coerceIn(0f, 0.90f)),
                Color.Transparent,
                glowEnd.copy(alpha = (0.85f * strength).coerceIn(0f, 0.85f))
            ),
            start = p1,
            end = p2
        )

        drawRoundRect(
            brush = sweepBrush,
            topLeft = ringTopLeft,
            size = Size(ringPx, ringPx),
            cornerRadius = cornerPx,
            style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round),
            alpha = 0.30f
        )
        drawRoundRect(
            brush = sweepBrush,
            topLeft = ringTopLeft,
            size = Size(ringPx, ringPx),
            cornerRadius = cornerPx,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round),
            alpha = 0.78f
        )
    }
}

@Composable
fun MiniLiveEqualizerBars(
    color: Color = MaterialTheme.colorScheme.primary,
    modifier: Modifier = Modifier
) {
    val transition = rememberInfiniteTransition(label = "mini_eq")
    val bar1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(420), RepeatMode.Reverse),
        label = "eq_b1"
    )
    val bar2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.30f,
        animationSpec = infiniteRepeatable(tween(340), RepeatMode.Reverse),
        label = "eq_b2"
    )
    val bar3 by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.90f,
        animationSpec = infiniteRepeatable(tween(490), RepeatMode.Reverse),
        label = "eq_b3"
    )
    Canvas(modifier = modifier) {
        val bars = floatArrayOf(bar1, bar2, bar3)
        val slot = size.width / 3f
        val stroke = (slot * 0.55f).coerceIn(3f, 7f)
        for (i in bars.indices) {
            val h = size.height * bars[i]
            val x = slot * i + slot * 0.5f
            drawLine(
                color = color,
                start = Offset(x, size.height),
                end = Offset(x, size.height - h),
                strokeWidth = stroke,
                cap = StrokeCap.Round
            )
        }
    }
}

@Composable
fun TrackRow(
    track: Track,
    isPlayingNow: Boolean,
    isLiked: Boolean,
    onPlayClick: () -> Unit,
    onLikeClick: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    modifier: Modifier = Modifier,
    subtitleOverride: String? = null,
    onPlayNextClick: (() -> Unit)? = null,
    onAddToQueueClick: (() -> Unit)? = null,
    onDeleteClick: (() -> Unit)? = null
) {
    val strings = LocalAppStrings.current
    var showMenu by remember { mutableStateOf(false) }
    val rowContainerColor by animateColorAsState(
        targetValue = if (isPlayingNow) {
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.50f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(250),
        label = "trackRowColor"
    )
    val likeScale by animateFloatAsState(
        targetValue = if (isLiked) 1.18f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "likeBounce"
    )
    val rowInteraction = remember { MutableInteractionSource() }
    val isRowPressed by rowInteraction.collectIsPressedAsState()
    val rowPressScale by animateFloatAsState(
        targetValue = if (isRowPressed) 0.975f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "trackRowPress"
    )
    Surface(
        color = rowContainerColor,
        shape = RoundedCornerShape(16.dp),
        modifier = modifier
            .fillMaxWidth()
            .graphicsLayer {
                scaleX = rowPressScale
                scaleY = rowPressScale
            }
            .clip(RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = rowInteraction,
                indication = LocalIndication.current,
                onClick = onPlayClick
            )
            .testTag("track_row_${track.id}")
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(54.dp)
                    .clip(RoundedCornerShape(12.dp))
            ) {
                TrackArtwork(
                    track = track,
                    contentDescription = "${track.title} artwork",
                    modifier = Modifier.matchParentSize()
                )
                if (isPlayingNow) {
                    Box(
                        modifier = Modifier
                            .matchParentSize()
                            .background(Color.Black.copy(alpha = 0.48f)),
                        contentAlignment = Alignment.Center
                    ) {
                        MiniLiveEqualizerBars(
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = if (isPlayingNow) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = subtitleOverride ?: "${track.artist} · ${track.genre}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(4.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (track.hiResAvailable) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.16f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "${track.sampleRateKhz.toInt()}kHz HI-RES",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    if (track.isYouTubeStream) {
                        Surface(
                            color = MaterialTheme.colorScheme.primary.copy(alpha = 0.18f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = if (track.genre == "YouTube Music") "YT MUSIC" else "YOUTUBE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (track.isBuiltIn) {
                        Surface(
                            color = MaterialTheme.colorScheme.primaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "BUILT-IN",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    } else if (track.localImportedUri != null || track.streamUrl.isBlank()) {
                        Surface(
                            color = MaterialTheme.colorScheme.secondaryContainer,
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "ON DEVICE",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.secondary,
                                maxLines = 1,
                                softWrap = false,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                    Text(
                        text = formatDuration(track.durationSec),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        softWrap = false
                    )
                }
            }

            IconButton(
                onClick = onLikeClick,
                modifier = Modifier.minimumInteractiveComponentSize()
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = if (isLiked) "Remove from liked" else "Like track",
                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.scale(likeScale)
                )
            }

            if (onPlayNextClick != null || onAddToQueueClick != null || onDeleteClick != null) {
                Box {
                    IconButton(
                        onClick = { showMenu = true },
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.MoreVert,
                            contentDescription = "Track options",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    DropdownMenu(
                        expanded = showMenu,
                        onDismissRequest = { showMenu = false }
                    ) {
                        if (onPlayNextClick != null) {
                            DropdownMenuItem(
                                text = { Text(strings.playNextAction) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.PlaylistPlay, contentDescription = null)
                                },
                                onClick = {
                                    showMenu = false
                                    onPlayNextClick()
                                }
                            )
                        }
                        if (onAddToQueueClick != null) {
                            DropdownMenuItem(
                                text = { Text(strings.addToQueueAction) },
                                leadingIcon = {
                                    Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null)
                                },
                                onClick = {
                                    showMenu = false
                                    onAddToQueueClick()
                                }
                            )
                        }
                        DropdownMenuItem(
                            text = { Text("Add to playlist") },
                            leadingIcon = {
                                Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null)
                            },
                            onClick = {
                                showMenu = false
                                onAddToPlaylistClick()
                            }
                        )
                        if (onDeleteClick != null) {
                            DropdownMenuItem(
                                text = {
                                    Text(
                                        text = if (strings.isBangla) "ডিলিট করুন" else "Delete",
                                        color = MaterialTheme.colorScheme.error
                                    )
                                },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                },
                                onClick = {
                                    showMenu = false
                                    onDeleteClick()
                                }
                            )
                        }
                    }
                }
            } else {
                IconButton(
                    onClick = onAddToPlaylistClick,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        contentDescription = "Add to playlist",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}

@Composable
fun DeleteTrackDialog(
    track: Track,
    onDeleteFromApp: () -> Unit,
    onDeleteFromPhone: () -> Unit,
    onDismiss: () -> Unit
) {
    val isBangla = LocalAppStrings.current.isBangla
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = {
            Icon(
                imageVector = Icons.Rounded.DeleteOutline,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error
            )
        },
        title = {
            Text(
                text = if (isBangla) "\"${track.title}\" ডিলিট করবেন?" else "Delete \"${track.title}\"?",
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = when {
                        track.isPhoneMediaStoreTrack -> if (isBangla) {
                            "এই গানটি আপনার ফোনের মেমোরিতে আছে। শুধু অ্যাপ থেকে সরাবেন নাকি ফোনের ফাইল থেকেই স্থায়ীভাবে ডিলিট করবেন?"
                        } else {
                            "This song is stored on your phone. Remove it from SoundPulse only, or permanently delete the audio file from phone storage?"
                        }
                        track.isBuiltIn -> if (isBangla) {
                            "বিল্ট-ইন এই গানটি অ্যাপের লাইব্রেরি থেকে সরিয়ে ফেলবেন? চাইলে সেটিংস থেকে পরে আবার ফিরিয়ে আনতে পারবেন।"
                        } else {
                            "Remove this built-in song from SoundPulse? You can restore built-in songs anytime from Settings."
                        }
                        else -> if (isBangla) {
                            "ইম্পোর্ট করা এই গানটি অ্যাপ থেকে স্থায়ীভাবে ডিলিট করবেন?"
                        } else {
                            "Permanently delete this imported audio song from SoundPulse?"
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                if (track.isPhoneMediaStoreTrack) {
                    Button(
                        onClick = onDeleteFromPhone,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.error,
                            contentColor = MaterialTheme.colorScheme.onError
                        ),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("confirm_delete_phone_file_button")
                    ) {
                        Text(
                            text = if (isBangla) "ফোনের ফাইল থেকে ডিলিট করুন" else "Delete File from Phone",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                    OutlinedButton(
                        onClick = onDeleteFromApp,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .testTag("confirm_delete_app_only_button")
                    ) {
                        Text(
                            text = if (isBangla) "শুধু অ্যাপ থেকে সরান" else "Remove from App Only",
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        },
        confirmButton = {
            if (!track.isPhoneMediaStoreTrack) {
                Button(
                    onClick = onDeleteFromApp,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.error,
                        contentColor = MaterialTheme.colorScheme.onError
                    ),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .testTag("confirm_delete_app_track_button")
                ) {
                    Text(if (isBangla) "ডিলিট করুন" else "Delete")
                }
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismiss,
                modifier = Modifier.heightIn(min = 48.dp)
            ) {
                Text(if (isBangla) "বাতিল" else "Cancel")
            }
        }
    )
}

@Composable
fun MiniPlayerBar(
    playbackState: PlaybackUiState,
    audioOutputState: AudioOutputState,
    youTubePlayerHolder: YouTubeEmbeddedPlayerHolder? = null,
    isFullPlayerVisible: Boolean = false,
    onBarClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    onPreviousClick: (() -> Unit)? = null,
    onAudioOutputClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val track = playbackState.currentTrack ?: return
    val swipeScope = rememberCoroutineScope()
    val miniSwipeX = remember(track.id) { Animatable(0f) }
    val rawProgress = if (playbackState.durationMs > 0L) {
        (playbackState.positionMs.toFloat() / playbackState.durationMs.toFloat()).coerceIn(0f, 1f)
    } else {
        0f
    }
    val animatedProgress by animateFloatAsState(
        targetValue = rawProgress,
        animationSpec = tween(durationMillis = 240, easing = LinearEasing),
        label = "miniProgress"
    )
    val miniSpinTransition = rememberInfiniteTransition(label = "miniSpin")
    val miniPulseScale by miniSpinTransition.animateFloat(
        initialValue = 1f,
        targetValue = if (playbackState.playing) 1.05f else 1f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "miniArtPulse"
    )

    val miniInteraction = remember { MutableInteractionSource() }
    val isMiniPressed by miniInteraction.collectIsPressedAsState()
    val miniPressScale by animateFloatAsState(
        targetValue = if (isMiniPressed) 0.98f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "miniPressScale"
    )

    Surface(
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 6.dp,
        shape = RoundedCornerShape(18.dp),
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp)
            .pointerInput(track.id) {
                detectHorizontalDragGestures(
                    onDragEnd = {
                        val finalOffset = miniSwipeX.value
                        swipeScope.launch {
                            when {
                                finalOffset <= -52f -> {
                                    miniSwipeX.animateTo(-140f, tween(90))
                                    onNextClick()
                                    miniSwipeX.snapTo(0f)
                                }
                                finalOffset >= 52f -> {
                                    miniSwipeX.animateTo(140f, tween(90))
                                    (onPreviousClick ?: onNextClick)()
                                    miniSwipeX.snapTo(0f)
                                }
                                else -> {
                                    miniSwipeX.animateTo(
                                        0f,
                                        spring(
                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                            stiffness = Spring.StiffnessMedium
                                        )
                                    )
                                }
                            }
                        }
                    },
                    onDragCancel = {
                        swipeScope.launch {
                            miniSwipeX.animateTo(0f, spring())
                        }
                    },
                    onHorizontalDrag = { _, dragAmount ->
                        swipeScope.launch {
                            miniSwipeX.snapTo((miniSwipeX.value + dragAmount).coerceIn(-120f, 120f))
                        }
                    }
                )
            }
            .graphicsLayer {
                scaleX = miniPressScale
                scaleY = miniPressScale
                translationX = miniSwipeX.value
                alpha = (1f - abs(miniSwipeX.value) / 260f).coerceIn(0.6f, 1f)
            }
            .clip(RoundedCornerShape(18.dp))
            .clickable(
                interactionSource = miniInteraction,
                indication = LocalIndication.current,
                onClick = onBarClick
            )
            .testTag("mini_player_bar")
    ) {
        Column {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 8.dp)
            ) {
                if (track.isYouTubeStream && !isFullPlayerVisible && youTubePlayerHolder != null) {
                    AndroidView(
                        factory = { ctx ->
                            FrameLayout(ctx).also { youTubePlayerHolder.attachTo(it) }
                        },
                        update = { container ->
                            youTubePlayerHolder.attachTo(container)
                        },
                        modifier = Modifier
                            .width(96.dp)
                            .height(54.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .background(Color.Black)
                    )
                } else {
                    AnimatedContent(
                        targetState = track,
                        transitionSpec = {
                            (fadeIn(tween(200)) + scaleIn(initialScale = 0.9f, animationSpec = tween(200)))
                                .togetherWith(fadeOut(tween(150)) + scaleOut(targetScale = 0.9f, animationSpec = tween(150)))
                        },
                        label = "miniArtSwitch"
                    ) { current ->
                        TrackArtwork(
                            track = current,
                            contentDescription = "${current.title} artwork",
                            modifier = Modifier
                                .size(44.dp)
                                .graphicsLayer {
                                    scaleX = miniPulseScale
                                    scaleY = miniPulseScale
                                }
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                }

                Spacer(modifier = Modifier.width(10.dp))

                AnimatedContent(
                    targetState = track,
                    transitionSpec = {
                        (fadeIn(tween(220)) + slideInHorizontally(tween(220)) { it / 8 })
                            .togetherWith(fadeOut(tween(150)) + slideOutHorizontally(tween(150)) { -it / 8 })
                    },
                    modifier = Modifier.weight(1f),
                    label = "miniTitleSwitch"
                ) { current ->
                    Column {
                        Text(
                            text = current.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = current.artist,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            val routeLabel = audioOutputState.activeDevice?.name
                            val btBattery = audioOutputState.activeBluetoothBatteryPercent
                            if (!routeLabel.isNullOrBlank()) {
                                val batterySuffix = if (audioOutputState.bluetoothConnected && btBattery != null) {
                                    " · $btBattery%"
                                } else {
                                    ""
                                }
                                Text(
                                    text = "· $routeLabel$batterySuffix",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (audioOutputState.bluetoothConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                IconButton(
                    onClick = onAudioOutputClick,
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .testTag("mini_audio_output_button")
                ) {
                    Icon(
                        imageVector = if (audioOutputState.bluetoothConnected) {
                            Icons.Rounded.BluetoothConnected
                        } else {
                            Icons.Rounded.Headphones
                        },
                        contentDescription = "Audio output routing",
                        tint = if (audioOutputState.bluetoothConnected) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                FilledIconButton(
                    onClick = onPlayPauseClick,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .size(48.dp)
                        .testTag("mini_play_pause_button")
                ) {
                    if (playbackState.buffering) {
                        CircularProgressIndicator(
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp,
                            modifier = Modifier.size(20.dp)
                        )
                    } else {
                        AnimatedContent(
                            targetState = playbackState.playing,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.72f, animationSpec = tween(180)) + fadeIn(tween(150)))
                                    .togetherWith(scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)))
                            },
                            label = "miniPlayPauseIcon"
                        ) { playingNow ->
                            Icon(
                                imageVector = if (playingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playingNow) "Pause" else "Play"
                            )
                        }
                    }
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

            LinearProgressIndicator(
                progress = { animatedProgress },
                color = MaterialTheme.colorScheme.primary,
                trackColor = MaterialTheme.colorScheme.outlineVariant,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(3.dp)
            )
        }
    }
}

@Composable
fun FullPlayerSheet(
    playbackState: PlaybackUiState,
    audioOutputState: AudioOutputState,
    lyricsState: LyricsUiState,
    isFloatingLyricsActive: Boolean = false,
    onToggleFloatingLyrics: () -> Unit = {},
    onOpenSongRecognizer: () -> Unit = {},
    sleepTimerState: SleepTimerState = SleepTimerState(),
    youTubePlayerHolder: YouTubeEmbeddedPlayerHolder? = null,
    isVisible: Boolean = true,
    initialShowLyrics: Boolean = false,
    isLiked: Boolean,
    isYouTubeSignedIn: Boolean = false,
    onYouTubeSignInClick: () -> Unit = {},
    onDismiss: () -> Unit,
    onPlayPause: () -> Unit,
    onSeek: (Long) -> Unit,
    onNext: () -> Unit,
    onPrevious: () -> Unit,
    onToggleShuffle: () -> Unit,
    onCycleRepeat: () -> Unit,
    onToggleLike: () -> Unit,
    onAddToPlaylistClick: () -> Unit,
    onOpenAudioOutput: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit = {},
    onOpenSleepTimer: () -> Unit = {},
    onCyclePlaybackSpeed: () -> Unit = {},
    onIdentifyLyrics: (String) -> Unit,
    onSelectLyricsCandidate: (LyricsCandidate) -> Unit,
    onAdjustLyricsOffset: (Long) -> Unit,
    onResetLyricsOffset: () -> Unit,
    onRetryAutoIdentify: () -> Unit
) {
    val track = playbackState.currentTrack ?: return
    val context = LocalContext.current
    var showLyricsMode by remember(initialShowLyrics, track.id) { mutableStateOf(initialShowLyrics) }
    var isDockExpanded by rememberSaveable { mutableStateOf(false) }
    val swipeScope = rememberCoroutineScope()
    val songSwipeX = remember(track.id) { Animatable(0f) }
    LaunchedEffect(track.id) {
        songSwipeX.snapTo(0f)
    }

    val glowEnabled = LocalPlayerGlowEnabled.current
    val (glowStart, glowEnd) = LocalPulseGlowColors.current

    val glowTransition = rememberInfiniteTransition(label = "fullPlayerGlow")
    val glowPulse by glowTransition.animateFloat(
        initialValue = 0.72f,
        targetValue = if (playbackState.playing) 1.0f else 0.76f,
        animationSpec = infiniteRepeatable(tween(1900), RepeatMode.Reverse),
        label = "ambientPulse"
    )
    val glowFactor by animateFloatAsState(
        targetValue = if (glowEnabled) 1f else 0f,
        animationSpec = tween(450),
        label = "playerGlowToggle"
    )
    val bassReactive by animateFloatAsState(
        targetValue = when {
            !glowEnabled -> 0f
            playbackState.playing -> 0.42f * glowPulse
            else -> 0.16f
        },
        animationSpec = tween(260),
        label = "bassGlowReactive"
    )

    Surface(
        color = MaterialTheme.colorScheme.surface,
        modifier = Modifier.fillMaxSize()
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .drawBehind {
                    if (glowFactor > 0.01f) {
                        val pulseBoost = (0.78f + bassReactive * 0.45f) * glowFactor * glowPulse
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glowStart.copy(alpha = (0.34f * pulseBoost).coerceIn(0f, 0.48f)),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.34f, size.height * 0.28f),
                                radius = size.width * 0.92f
                            ),
                            center = Offset(size.width * 0.34f, size.height * 0.28f),
                            radius = size.width * 0.92f
                        )
                        drawCircle(
                            brush = Brush.radialGradient(
                                colors = listOf(
                                    glowEnd.copy(alpha = (0.28f * pulseBoost).coerceIn(0f, 0.42f)),
                                    Color.Transparent
                                ),
                                center = Offset(size.width * 0.72f, size.height * 0.38f),
                                radius = size.width * 0.85f
                            ),
                            center = Offset(size.width * 0.72f, size.height * 0.38f),
                            radius = size.width * 0.85f
                        )
                    }
                }
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 20.dp)
                    .padding(top = 6.dp, bottom = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Top bar: Collapse arrow + Audio output/battery pill + Lyrics toggle
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("full_player_collapse_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.KeyboardArrowDown,
                            contentDescription = "Minimize player",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(28.dp)
                        )
                    }

                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .weight(1f, fill = false)
                            .clip(RoundedCornerShape(50))
                            .clickable(onClick = onOpenAudioOutput)
                            .testTag("full_player_audio_output_pill")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = if (audioOutputState.bluetoothConnected) {
                                    Icons.Rounded.BluetoothConnected
                                } else {
                                    Icons.Rounded.Headphones
                                },
                                contentDescription = null,
                                tint = if (audioOutputState.bluetoothConnected) {
                                    MaterialTheme.colorScheme.secondary
                                } else {
                                    MaterialTheme.colorScheme.primary
                                },
                                modifier = Modifier.size(16.dp)
                            )
                            val routeName = audioOutputState.activeDevice?.name ?: "Phone Speaker"
                            val sourceTag = when {
                                track.isYouTubeStream -> "YouTube"
                                track.isBuiltIn -> "BUILT-IN"
                                track.localImportedUri != null && track.streamUrl.isBlank() -> "ON DEVICE"
                                playbackState.playingFromOfflineCache -> "ON DEVICE"
                                else -> "${playbackState.activeQuality.bitrateKbps} kbps"
                            }
                            Text(
                                text = "$routeName · $sourceTag",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f, fill = false)
                            )
                            if (audioOutputState.bluetoothConnected) {
                                BluetoothBatteryBadge(batteryPercent = audioOutputState.activeBluetoothBatteryPercent)
                            }
                        }
                    }

                    Spacer(modifier = Modifier.width(6.dp))

                    Surface(
                        color = if (showLyricsMode) {
                            MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f)
                        } else {
                            MaterialTheme.colorScheme.surfaceContainerHigh
                        },
                        shape = RoundedCornerShape(50),
                        modifier = Modifier
                            .clip(RoundedCornerShape(50))
                            .clickable { showLyricsMode = !showLyricsMode }
                            .testTag("full_player_lyrics_toggle")
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lyrics,
                                contentDescription = "Toggle Synced Lyrics",
                                tint = if (showLyricsMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (showLyricsMode) "Player" else "Lyrics",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (showLyricsMode) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                AnimatedContent(
                    targetState = showLyricsMode,
                    transitionSpec = {
                        (fadeIn(tween(240)) + scaleIn(initialScale = 0.97f, animationSpec = tween(240)))
                            .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.97f, animationSpec = tween(180)))
                    },
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxWidth(),
                    label = "playerLyricsTransition"
                ) { lyricsMode ->
                if (lyricsMode) {
                    Column(modifier = Modifier.fillMaxSize()) {
                    if (track.isYouTubeStream && youTubePlayerHolder != null) {
                        AndroidView(
                            factory = { ctx ->
                                FrameLayout(ctx).also {
                                    if (isVisible) youTubePlayerHolder.attachTo(it)
                                }
                            },
                            update = { container ->
                                if (isVisible) youTubePlayerHolder.attachTo(container)
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(108.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .background(Color.Black)
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                    } else {
                        // Compact Header for Local/Offline Lyrics View (swipe left/right to change song)
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .pointerInput(track.id) {
                                    detectHorizontalDragGestures(
                                        onDragEnd = {
                                            val finalOffset = songSwipeX.value
                                            swipeScope.launch {
                                                when {
                                                    finalOffset <= -72f -> {
                                                        songSwipeX.animateTo(-220f, tween(110))
                                                        onNext()
                                                        songSwipeX.snapTo(0f)
                                                    }
                                                    finalOffset >= 72f -> {
                                                        songSwipeX.animateTo(220f, tween(110))
                                                        onPrevious()
                                                        songSwipeX.snapTo(0f)
                                                    }
                                                    else -> songSwipeX.animateTo(0f, spring())
                                                }
                                            }
                                        },
                                        onDragCancel = {
                                            swipeScope.launch { songSwipeX.animateTo(0f, spring()) }
                                        },
                                        onHorizontalDrag = { _, dragAmount ->
                                            swipeScope.launch {
                                                songSwipeX.snapTo((songSwipeX.value + dragAmount).coerceIn(-180f, 180f))
                                            }
                                        }
                                    )
                                }
                                .graphicsLayer {
                                    translationX = songSwipeX.value
                                    alpha = (1f - abs(songSwipeX.value) / 360f).coerceIn(0.55f, 1f)
                                }
                        ) {
                            TrackArtwork(
                                track = track,
                                contentDescription = track.title,
                                modifier = Modifier
                                    .size(46.dp)
                                    .clip(RoundedCornerShape(10.dp))
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.titleMedium,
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
                            }
                            IconButton(
                                onClick = onToggleLike,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Spacer(modifier = Modifier.height(6.dp))
                    }

                    SyncedLyricsPanel(
                        lyricsState = lyricsState,
                        positionMs = playbackState.positionMs,
                        isFloatingLyricsActive = isFloatingLyricsActive,
                        onToggleFloatingLyrics = onToggleFloatingLyrics,
                        onOpenSongRecognizer = onOpenSongRecognizer,
                        onSeekToTimestamp = onSeek,
                        onIdentifySearch = onIdentifyLyrics,
                        onSelectCandidate = onSelectLyricsCandidate,
                        onAdjustOffset = onAdjustLyricsOffset,
                        onResetOffset = onResetLyricsOffset,
                        onRetryAutoIdentify = onRetryAutoIdentify,
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxWidth()
                    )

                    Spacer(modifier = Modifier.height(4.dp))
                    }
                } else {
                    BoxWithConstraints(
                        modifier = Modifier
                            .fillMaxSize()
                            .pointerInput(track.id) {
                                detectHorizontalDragGestures(
                                    onDragEnd = {
                                        val finalOffset = songSwipeX.value
                                        swipeScope.launch {
                                            when {
                                                finalOffset <= -76f -> {
                                                    songSwipeX.animateTo(-260f, tween(115))
                                                    onNext()
                                                    songSwipeX.snapTo(0f)
                                                }
                                                finalOffset >= 76f -> {
                                                    songSwipeX.animateTo(260f, tween(115))
                                                    onPrevious()
                                                    songSwipeX.snapTo(0f)
                                                }
                                                else -> {
                                                    songSwipeX.animateTo(
                                                        0f,
                                                        spring(
                                                            dampingRatio = Spring.DampingRatioMediumBouncy,
                                                            stiffness = Spring.StiffnessMedium
                                                        )
                                                    )
                                                }
                                            }
                                        }
                                    },
                                    onDragCancel = {
                                        swipeScope.launch { songSwipeX.animateTo(0f, spring()) }
                                    },
                                    onHorizontalDrag = { _, dragAmount ->
                                        swipeScope.launch {
                                            songSwipeX.snapTo((songSwipeX.value + dragAmount).coerceIn(-220f, 220f))
                                        }
                                    }
                                )
                            }
                    ) {
                        val availableHeight = maxHeight
                        val artOuterSize = (availableHeight - 148.dp).coerceIn(152.dp, 256.dp)
                        val artInnerSize = artOuterSize * 0.84f
                        val swipeAlpha = (1f - abs(songSwipeX.value) / 380f).coerceIn(0.45f, 1f)

                        if (songSwipeX.value > 18f) {
                            Surface(
                                color = MaterialTheme.colorScheme.secondary.copy(alpha = 0.22f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.CenterStart)
                                    .padding(start = 6.dp)
                                    .graphicsLayer {
                                        alpha = (songSwipeX.value / 76f).coerceIn(0f, 1f)
                                        scaleX = 0.85f + 0.2f * (songSwipeX.value / 76f).coerceIn(0f, 1f)
                                        scaleY = scaleX
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipPrevious,
                                    contentDescription = "Previous song",
                                    tint = MaterialTheme.colorScheme.secondary,
                                    modifier = Modifier.padding(10.dp).size(24.dp)
                                )
                            }
                        } else if (songSwipeX.value < -18f) {
                            Surface(
                                color = MaterialTheme.colorScheme.primary.copy(alpha = 0.22f),
                                shape = CircleShape,
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 6.dp)
                                    .graphicsLayer {
                                        alpha = (-songSwipeX.value / 76f).coerceIn(0f, 1f)
                                        scaleX = 0.85f + 0.2f * (-songSwipeX.value / 76f).coerceIn(0f, 1f)
                                        scaleY = scaleX
                                    }
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.SkipNext,
                                    contentDescription = "Next song",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(10.dp).size(24.dp)
                                )
                            }
                        }

                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.SpaceBetween,
                            modifier = Modifier
                                .fillMaxSize()
                                .verticalScroll(rememberScrollState())
                                .graphicsLayer {
                                    translationX = songSwipeX.value
                                    rotationZ = (songSwipeX.value / 28f).coerceIn(-6f, 6f)
                                    alpha = swipeAlpha
                                }
                        ) {
                        if (track.isYouTubeStream && youTubePlayerHolder != null) {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .drawBehind {
                                        if (glowFactor > 0.01f) {
                                            val strength = (0.42f + bassReactive * 0.35f) * glowFactor * glowPulse
                                            drawCircle(
                                                brush = Brush.radialGradient(
                                                    colors = listOf(
                                                        glowStart.copy(alpha = (strength * 0.65f).coerceIn(0f, 0.55f)),
                                                        glowEnd.copy(alpha = (strength * 0.35f).coerceIn(0f, 0.35f)),
                                                        Color.Transparent
                                                    ),
                                                    center = Offset(size.width * 0.5f, size.height * 0.5f),
                                                    radius = size.width * 0.66f
                                                ),
                                                center = Offset(size.width * 0.5f, size.height * 0.5f),
                                                radius = size.width * 0.66f
                                            )
                                        }
                                    }
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .aspectRatio(16f / 9f)
                                        .shadow(
                                            elevation = (18.dp * glowFactor + 6.dp),
                                            shape = RoundedCornerShape(20.dp),
                                            ambientColor = glowStart,
                                            spotColor = glowEnd
                                        )
                                        .clip(RoundedCornerShape(20.dp))
                                        .background(Color.Black)
                                ) {
                                    AndroidView(
                                        factory = { ctx ->
                                            FrameLayout(ctx).also {
                                                if (isVisible) youTubePlayerHolder.attachTo(it)
                                            }
                                        },
                                        update = { container ->
                                            if (isVisible) youTubePlayerHolder.attachTo(container)
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }
                            }
                            Spacer(modifier = Modifier.height(8.dp))
                            if (!playbackState.errorMessage.isNullOrBlank()) {
                                Surface(
                                    color = MaterialTheme.colorScheme.errorContainer,
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier.fillMaxWidth()
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                    ) {
                                        Text(
                                            text = playbackState.errorMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onErrorContainer,
                                            modifier = Modifier.weight(1f)
                                        )
                                        TextButton(onClick = onNext) {
                                            Text("Next Track")
                                        }
                                    }
                                }
                            } else {
                                Surface(
                                    color = if (isYouTubeSignedIn) {
                                        MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
                                    } else {
                                        MaterialTheme.colorScheme.primary.copy(alpha = 0.14f)
                                    },
                                    shape = RoundedCornerShape(14.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clip(RoundedCornerShape(14.dp))
                                        .clickable(onClick = onYouTubeSignInClick)
                                        .testTag("player_yt_signin_button")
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
                                                imageVector = if (isYouTubeSignedIn) {
                                                    Icons.Rounded.CheckCircle
                                                } else {
                                                    Icons.Rounded.AccountCircle
                                                },
                                                contentDescription = null,
                                                tint = if (isYouTubeSignedIn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = if (isYouTubeSignedIn) {
                                                    "YouTube signed in · Tap to manage or reload"
                                                } else {
                                                    "Video asks to sign in? Tap to YouTube Login"
                                                },
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurface,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text(
                                            text = if (isYouTubeSignedIn) "Account" else "Sign in",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isYouTubeSignedIn) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.primary,
                                            maxLines = 1,
                                            softWrap = false
                                        )
                                    }
                                }
                            }
                        } else {
                            // Album Art with smooth orbiting luminous glow around the edges
                            val artBreathScale by animateFloatAsState(
                                targetValue = if (playbackState.playing) 1.0f else 0.94f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessLow
                                ),
                                label = "artBreath"
                            )
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier.size(artOuterSize)
                            ) {
                                if (glowFactor > 0.01f) {
                                    OrbitingAlbumGlow(
                                        glowStart = glowStart,
                                        glowEnd = glowEnd,
                                        isPlaying = playbackState.playing,
                                        glowFactor = glowFactor,
                                        artworkSize = artInnerSize,
                                        cornerRadius = 28.dp,
                                        modifier = Modifier.fillMaxSize()
                                    )
                                }

                                Box(
                                    modifier = Modifier
                                        .size(artInnerSize)
                                        .graphicsLayer {
                                            scaleX = artBreathScale
                                            scaleY = artBreathScale
                                        }
                                        .shadow(
                                            elevation = (20.dp * glowFactor + 6.dp),
                                            shape = RoundedCornerShape(26.dp),
                                            ambientColor = glowStart,
                                            spotColor = glowEnd
                                        )
                                        .clip(RoundedCornerShape(26.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainer)
                                ) {
                                    AnimatedContent(
                                        targetState = track,
                                        transitionSpec = {
                                            (fadeIn(tween(260)) + scaleIn(initialScale = 0.92f, animationSpec = tween(260)))
                                                .togetherWith(fadeOut(tween(180)) + scaleOut(targetScale = 0.92f, animationSpec = tween(180)))
                                        },
                                        modifier = Modifier.matchParentSize(),
                                        label = "fullPlayerArtworkSwitch"
                                    ) { current ->
                                        TrackArtwork(
                                            track = current,
                                            contentDescription = "${current.title} album art",
                                            modifier = Modifier.fillMaxSize()
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(8.dp))

                        // Real-time Synced Lyric Preview Bar
                        LiveLyricTickerBar(
                            lyricsState = lyricsState,
                            positionMs = playbackState.positionMs,
                            onClick = { showLyricsMode = true }
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            AnimatedContent(
                                targetState = track,
                                transitionSpec = {
                                    (fadeIn(tween(240)) + slideInHorizontally(tween(240)) { it / 6 })
                                        .togetherWith(fadeOut(tween(160)) + slideOutHorizontally(tween(160)) { -it / 6 })
                                },
                                modifier = Modifier.weight(1f),
                                label = "fullPlayerTitleSwitch"
                            ) { current ->
                                Column {
                                    Text(
                                        text = current.title,
                                        style = MaterialTheme.typography.headlineSmall,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Spacer(modifier = Modifier.height(3.dp))
                                    Text(
                                        text = "${current.artist} · ${current.album}",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            val likeBounce by animateFloatAsState(
                                targetValue = if (isLiked) 1.16f else 1.0f,
                                animationSpec = spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                ),
                                label = "fullLikeScale"
                            )
                            IconButton(
                                onClick = onToggleLike,
                                modifier = Modifier.minimumInteractiveComponentSize()
                            ) {
                                Icon(
                                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                    contentDescription = "Toggle favorite",
                                    tint = if (isLiked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier
                                        .size(28.dp)
                                        .scale(likeBounce)
                                )
                            }
                        }

                        Spacer(modifier = Modifier.height(6.dp))
                    }
                    }
                }
                }

                val duration = playbackState.durationMs.coerceAtLeast(1000L)
                var scrubbing by remember { mutableStateOf(false) }
                var scrubPos by remember(playbackState.positionMs) {
                    mutableFloatStateOf(playbackState.positionMs.toFloat())
                }
                val sliderValue = if (scrubbing) scrubPos else playbackState.positionMs.toFloat()

                Slider(
                    value = sliderValue.coerceIn(0f, duration.toFloat()),
                    onValueChange = {
                        scrubbing = true
                        scrubPos = it
                    },
                    onValueChangeFinished = {
                        scrubbing = false
                        onSeek(scrubPos.toLong())
                    },
                    valueRange = 0f..duration.toFloat(),
                    colors = SliderDefaults.colors(
                        thumbColor = MaterialTheme.colorScheme.primary,
                        activeTrackColor = MaterialTheme.colorScheme.primary,
                        inactiveTrackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                    ),
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = formatMillis(sliderValue.toLong()),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = formatMillis(duration),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Primary transport controls
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    IconButton(
                        onClick = onToggleShuffle,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Shuffle,
                            contentDescription = "Toggle shuffle",
                            tint = if (playbackState.shuffleEnabled) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }

                    IconButton(
                        onClick = onPrevious,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipPrevious,
                            contentDescription = "Previous track",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    val playBtnScale by animateFloatAsState(
                        targetValue = if (playbackState.playing) 1.05f else 1.0f,
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMedium
                        ),
                        label = "fullPlayBtnScale"
                    )
                    FilledIconButton(
                        onClick = onPlayPause,
                        colors = IconButtonDefaults.filledIconButtonColors(
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .size(68.dp)
                            .scale(playBtnScale)
                            .testTag("full_player_play_pause_button")
                    ) {
                        AnimatedContent(
                            targetState = playbackState.playing,
                            transitionSpec = {
                                (scaleIn(initialScale = 0.72f, animationSpec = tween(180)) + fadeIn(tween(150)))
                                    .togetherWith(scaleOut(targetScale = 0.72f, animationSpec = tween(140)) + fadeOut(tween(140)))
                            },
                            label = "fullPlayPauseIcon"
                        ) { playingNow ->
                            Icon(
                                imageVector = if (playingNow) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (playingNow) "Pause" else "Play",
                                modifier = Modifier.size(36.dp)
                            )
                        }
                    }

                    IconButton(
                        onClick = onNext,
                        modifier = Modifier.size(52.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SkipNext,
                            contentDescription = "Next track",
                            tint = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(34.dp)
                        )
                    }

                    IconButton(
                        onClick = onCycleRepeat,
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        val repeatIcon = if (playbackState.repeatMode == RepeatModeOption.ONE) {
                            Icons.Rounded.RepeatOne
                        } else {
                            Icons.Rounded.Repeat
                        }
                        Icon(
                            imageVector = repeatIcon,
                            contentDescription = "Cycle repeat mode",
                            tint = if (playbackState.repeatMode != RepeatModeOption.OFF) {
                                MaterialTheme.colorScheme.secondary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Pull-up Glassmorphic Studio Action Dock (drag up from bottom to show full options, drag down for half)
                ModernPlayerActionDock(
                    track = track,
                    playbackState = playbackState,
                    sleepTimerState = sleepTimerState,
                    showLyricsMode = showLyricsMode,
                    isExpanded = isDockExpanded,
                    onExpandChange = { isDockExpanded = it },
                    onWatchClick = {
                        val ytUrl = "https://www.youtube.com/watch?v=${track.youtubeVideoId}"
                        runCatching {
                            context.startActivity(
                                Intent(Intent.ACTION_VIEW, Uri.parse(ytUrl))
                            )
                        }
                    },
                    onToggleLyrics = { showLyricsMode = !showLyricsMode },
                    onOpenEqualizer = onOpenEqualizer,
                    onOpenQueue = onOpenQueue,
                    onCyclePlaybackSpeed = onCyclePlaybackSpeed,
                    onOpenSleepTimer = onOpenSleepTimer,
                    onAddToPlaylistClick = onAddToPlaylistClick
                )
            }
        }
    }
}

@Composable
private fun ModernPlayerActionDock(
    track: Track,
    playbackState: PlaybackUiState,
    sleepTimerState: SleepTimerState,
    showLyricsMode: Boolean,
    isExpanded: Boolean,
    onExpandChange: (Boolean) -> Unit,
    onWatchClick: () -> Unit,
    onToggleLyrics: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenQueue: () -> Unit,
    onCyclePlaybackSpeed: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onAddToPlaylistClick: () -> Unit
) {
    val eqLabel = if (playbackState.equalizerState.enabled) {
        playbackState.equalizerState.preset.label.substringBefore(" ")
    } else {
        "EQ Off"
    }
    val timerLabel = when {
        sleepTimerState.isActive && sleepTimerState.stopAfterCurrentTrack -> "Track End"
        sleepTimerState.isActive -> formatSleepRemaining(sleepTimerState.remainingMs)
        else -> "Timer"
    }
    val hasSecondaryActive = !isExpanded && (playbackState.playbackSpeed != 1.0f || sleepTimerState.isActive)
    val dockScope = rememberCoroutineScope()
    val dragOffsetY = remember { Animatable(0f) }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .graphicsLayer {
                translationY = dragOffsetY.value
            }
            .clip(RoundedCornerShape(22.dp))
            .background(
                Brush.verticalGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.surfaceContainerHigh.copy(alpha = 0.72f),
                        MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.92f)
                    )
                )
            )
            .border(
                width = 1.dp,
                brush = Brush.linearGradient(
                    colors = listOf(
                        MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.55f),
                        MaterialTheme.colorScheme.primary.copy(alpha = 0.24f)
                    )
                ),
                shape = RoundedCornerShape(22.dp)
            )
            .pointerInput(isExpanded) {
                var cumulativeDrag = 0f
                detectVerticalDragGestures(
                    onDragStart = { cumulativeDrag = 0f },
                    onDragEnd = {
                        dockScope.launch {
                            when {
                                cumulativeDrag < -24f && !isExpanded -> onExpandChange(true)
                                cumulativeDrag > 24f && isExpanded -> onExpandChange(false)
                            }
                            dragOffsetY.animateTo(
                                0f,
                                spring(
                                    dampingRatio = Spring.DampingRatioMediumBouncy,
                                    stiffness = Spring.StiffnessMedium
                                )
                            )
                        }
                    },
                    onDragCancel = {
                        dockScope.launch { dragOffsetY.animateTo(0f, spring()) }
                    },
                    onVerticalDrag = { _, dragAmount ->
                        cumulativeDrag += dragAmount
                        dockScope.launch {
                            dragOffsetY.snapTo((dragOffsetY.value + dragAmount * 0.35f).coerceIn(-20f, 20f))
                        }
                    }
                )
            }
            .padding(horizontal = 8.dp, vertical = 6.dp)
            .testTag("full_player_pull_dock")
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            // Minimal pull handle pill on top (pull up/down on dock to show/hide full options)
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(10.dp))
                    .clickable { onExpandChange(!isExpanded) }
                    .padding(vertical = 3.dp)
                    .testTag("full_player_dock_handle")
            ) {
                Box(
                    modifier = Modifier
                        .width(38.dp)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(
                            if (hasSecondaryActive || isExpanded) {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.primary,
                                        MaterialTheme.colorScheme.secondary
                                    )
                                )
                            } else {
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f),
                                        MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.42f)
                                    )
                                )
                            }
                        )
                )
            }

            Row(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (track.isYouTubeStream) {
                    ModernDockActionTile(
                        icon = Icons.AutoMirrored.Rounded.OpenInNew,
                        label = "Watch",
                        isActive = false,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onWatchClick,
                        modifier = Modifier.weight(1f)
                    )
                } else {
                    ModernDockActionTile(
                        icon = Icons.Rounded.Lyrics,
                        label = if (showLyricsMode) "Player" else "Lyrics",
                        isActive = showLyricsMode,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onToggleLyrics,
                        modifier = Modifier.weight(1f)
                    )
                }

                ModernDockActionTile(
                    icon = Icons.Rounded.Equalizer,
                    label = eqLabel,
                    isActive = playbackState.equalizerState.enabled,
                    accent = MaterialTheme.colorScheme.tertiary,
                    onClick = onOpenEqualizer,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("full_player_equalizer_button")
                )

                ModernDockActionTile(
                    icon = Icons.AutoMirrored.Rounded.QueueMusic,
                    label = "Queue · ${playbackState.queue.size}",
                    isActive = playbackState.queue.isNotEmpty(),
                    accent = MaterialTheme.colorScheme.primary,
                    onClick = onOpenQueue,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("full_player_queue_button")
                )
            }

            AnimatedVisibility(
                visible = isExpanded,
                enter = expandVertically(
                    animationSpec = spring(
                        dampingRatio = Spring.DampingRatioLowBouncy,
                        stiffness = Spring.StiffnessMediumLow
                    )
                ) + fadeIn(tween(200)),
                exit = shrinkVertically(
                    animationSpec = tween(180)
                ) + fadeOut(tween(140))
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    ModernDockActionTile(
                        icon = Icons.Rounded.Speed,
                        label = "${playbackState.playbackSpeed}x",
                        isActive = playbackState.playbackSpeed != 1.0f,
                        accent = MaterialTheme.colorScheme.secondary,
                        onClick = onCyclePlaybackSpeed,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("full_player_speed_button")
                    )

                    ModernDockActionTile(
                        icon = Icons.Rounded.Bedtime,
                        label = timerLabel,
                        isActive = sleepTimerState.isActive,
                        accent = MaterialTheme.colorScheme.tertiary,
                        onClick = onOpenSleepTimer,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("full_player_sleep_timer_button")
                    )

                    ModernDockActionTile(
                        icon = Icons.AutoMirrored.Rounded.PlaylistAdd,
                        label = "Playlist",
                        isActive = false,
                        accent = MaterialTheme.colorScheme.primary,
                        onClick = onAddToPlaylistClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

@Composable
private fun ModernDockActionTile(
    icon: ImageVector,
    label: String,
    isActive: Boolean,
    accent: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (isPressed) 0.92f else 1f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "dockTileScale"
    )
    val tileBg by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.42f)
        },
        animationSpec = tween(220),
        label = "dockTileBg"
    )
    val badgeBg by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = 0.22f)
        } else {
            MaterialTheme.colorScheme.onSurface.copy(alpha = 0.07f)
        },
        animationSpec = tween(220),
        label = "dockBadgeBg"
    )
    val borderColor by animateColorAsState(
        targetValue = if (isActive) {
            accent.copy(alpha = 0.40f)
        } else {
            Color.Transparent
        },
        animationSpec = tween(220),
        label = "dockBorderColor"
    )

    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .heightIn(min = 56.dp)
            .graphicsLayer {
                scaleX = pressScale
                scaleY = pressScale
            }
            .clip(RoundedCornerShape(15.dp))
            .background(tileBg)
            .border(width = 1.dp, color = borderColor, shape = RoundedCornerShape(15.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = LocalIndication.current,
                onClick = onClick
            )
            .padding(horizontal = 4.dp, vertical = 7.dp)
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(28.dp)
                    .clip(CircleShape)
                    .background(badgeBg)
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = label,
                    tint = if (isActive) accent else MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(16.dp)
                )
            }
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                fontWeight = if (isActive) FontWeight.SemiBold else FontWeight.Medium,
                color = if (isActive) accent else MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                softWrap = false,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AudioOutputSheet(
    audioOutputState: AudioOutputState,
    onDismiss: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRequestBluetoothPermission: () -> Unit,
    onOpenSystemOutputSwitcher: () -> Unit,
    onOpenBluetoothSettings: () -> Unit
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Bluetooth & Audio Output",
                        style = MaterialTheme.typography.headlineSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = if (audioOutputState.bluetoothConnected) {
                            val btPercent = audioOutputState.activeBluetoothBatteryPercent
                            if (btPercent != null) {
                                "Bluetooth connected · Battery $btPercent%"
                            } else {
                                "Bluetooth connected · Auto-pause on disconnect active"
                            }
                        } else {
                            "Auto-pause on Bluetooth disconnect is active"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.secondary
                    )
                }
                IconButton(
                    onClick = onRefreshDevices,
                    modifier = Modifier.minimumInteractiveComponentSize()
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh Bluetooth battery and devices",
                        tint = MaterialTheme.colorScheme.secondary
                    )
                }
            }
            Spacer(modifier = Modifier.height(16.dp))

            if (!audioOutputState.bluetoothPermissionGranted) {
                Surface(
                    color = MaterialTheme.colorScheme.tertiary.copy(alpha = 0.14f),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 14.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.padding(12.dp)
                    ) {
                        Text(
                            text = "Grant Bluetooth Connect permission to display paired headset names.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.tertiary,
                            modifier = Modifier.weight(1f)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        TextButton(onClick = onRequestBluetoothPermission) {
                            Text("Allow")
                        }
                    }
                }
            }

            audioOutputState.devices.forEach { device ->
                AudioDeviceRow(device = device)
                Spacer(modifier = Modifier.height(8.dp))
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Button(
                    onClick = onOpenSystemOutputSwitcher,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.Bluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Switch Output")
                }
                OutlinedButton(
                    onClick = onOpenBluetoothSettings,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .weight(1f)
                        .height(50.dp)
                ) {
                    Icon(Icons.Rounded.SettingsBluetooth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Pair Device")
                }
            }
        }
    }
}

@Composable
private fun AudioDeviceRow(device: AudioRouteDevice) {
    val icon = when {
        device.isBluetooth -> Icons.Rounded.BluetoothConnected
        device.typeLabel.contains("USB") -> Icons.Rounded.Usb
        device.isWired -> Icons.Rounded.Headphones
        else -> Icons.Rounded.Speaker
    }
    Surface(
        color = if (device.isActive) {
            MaterialTheme.colorScheme.secondary.copy(alpha = 0.14f)
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(14.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (device.isActive) MaterialTheme.colorScheme.secondary else MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(24.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = device.name,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = buildString {
                        append(device.typeLabel)
                        if (device.supportsHiRes) append(" · Hi-Res Capable")
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (device.isBluetooth) {
                if (device.batteryPercent != null) {
                    BluetoothBatteryBadge(
                        batteryPercent = device.batteryPercent,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                } else {
                    Text(
                        text = "Battery N/A",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(end = 8.dp)
                    )
                }
            }
            if (device.isActive) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "Active output",
                    tint = MaterialTheme.colorScheme.secondary
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AddToPlaylistSheet(
    track: Track,
    playlists: List<SyncedPlaylist>,
    onDismiss: () -> Unit,
    onSelectPlaylist: (SyncedPlaylist) -> Unit,
    onCreateNewPlaylistClick: () -> Unit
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
            Text(
                text = "Add \"${track.title}\" to Playlist",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = onCreateNewPlaylistClick,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
            ) {
                Text("Create New Synced Playlist")
            }

            Spacer(modifier = Modifier.height(12.dp))

            if (playlists.isEmpty()) {
                Text(
                    text = "No playlists yet. Create one above to sync across your devices.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(vertical = 16.dp)
                )
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    items(playlists, key = { it.id }) { playlist ->
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainerLow,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable { onSelectPlaylist(playlist) }
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.padding(12.dp)
                            ) {
                                Image(
                                    painter = painterResource(id = coverDrawableForKey(playlist.coverKey)),
                                    contentDescription = null,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(44.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )
                                Spacer(modifier = Modifier.width(12.dp))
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
                                if (playlist.trackIds.contains(track.id)) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Already added",
                                        tint = MaterialTheme.colorScheme.secondary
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
fun CreatePlaylistDialog(
    onDismiss: () -> Unit,
    onCreate: (name: String, description: String, coverKey: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    val covers = listOf("midnight_synth", "velvet_echoes", "cyber_drift", "ambient_horizon")
    var selectedCover by remember { mutableStateOf(covers.first()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Synced Playlist") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { if (it.length <= 80) name = it },
                    label = { Text("Playlist Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { if (it.length <= 240) description = it },
                    label = { Text("Description (optional)") },
                    maxLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                Text(
                    text = "Cover Art",
                    style = MaterialTheme.typography.labelLarge
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    covers.forEach { key ->
                        Box(
                            modifier = Modifier
                                .size(52.dp)
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { selectedCover = key }
                        ) {
                            Image(
                                painter = painterResource(id = coverDrawableForKey(key)),
                                contentDescription = key,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.matchParentSize()
                            )
                            if (selectedCover == key) {
                                Box(
                                    modifier = Modifier
                                        .matchParentSize()
                                        .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.35f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.CheckCircle,
                                        contentDescription = "Selected cover",
                                        tint = MaterialTheme.colorScheme.onPrimary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name.trim(), description.trim(), selectedCover) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text("Create")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
