package com.example.ui.components

import android.content.Context
import android.media.MediaMetadataRetriever
import android.net.Uri
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.ImageLoader
import coil.compose.AsyncImage
import coil.decode.DataSource
import coil.decode.ImageSource
import coil.disk.DiskCache
import coil.fetch.FetchResult
import coil.fetch.Fetcher
import coil.fetch.SourceResult
import coil.key.Keyer
import coil.memory.MemoryCache
import coil.request.Options
import com.example.model.Track
import okio.Buffer
import java.io.File
import kotlin.math.absoluteValue

data class LocalAudioArtModel(
    val trackId: String,
    val uriString: String
)

private class LocalAudioArtKeyer : Keyer<LocalAudioArtModel> {
    override fun key(data: LocalAudioArtModel, options: Options): String =
        "embedded_audio_art_${data.trackId}_${data.uriString.hashCode()}"
}

private class EmbeddedAudioArtFetcher(
    private val appContext: Context,
    private val data: LocalAudioArtModel
) : Fetcher {
    override suspend fun fetch(): FetchResult? {
        val retriever = MediaMetadataRetriever()
        return try {
            val uri = Uri.parse(data.uriString)
            if (uri.scheme == "file" && uri.path != null) {
                retriever.setDataSource(uri.path)
            } else {
                retriever.setDataSource(appContext, uri)
            }
            val bytes = retriever.embeddedPicture
            if (bytes != null && bytes.isNotEmpty()) {
                val buffer = Buffer().write(bytes)
                SourceResult(
                    source = ImageSource(buffer, appContext),
                    mimeType = null,
                    dataSource = DataSource.DISK
                )
            } else {
                null
            }
        } catch (_: Exception) {
            null
        } finally {
            runCatching { retriever.release() }
        }
    }

    class Factory(private val appContext: Context) : Fetcher.Factory<LocalAudioArtModel> {
        override fun create(
            data: LocalAudioArtModel,
            options: Options,
            imageLoader: ImageLoader
        ): Fetcher = EmbeddedAudioArtFetcher(appContext, data)
    }
}

object SoundPulseImageLoader {
    @Volatile
    private var instance: ImageLoader? = null

    fun get(context: Context): ImageLoader {
        return instance ?: synchronized(this) {
            instance ?: buildLoader(context.applicationContext).also { instance = it }
        }
    }

    private fun buildLoader(appContext: Context): ImageLoader {
        return ImageLoader.Builder(appContext)
            .components {
                add(LocalAudioArtKeyer())
                add(EmbeddedAudioArtFetcher.Factory(appContext))
            }
            .memoryCache {
                MemoryCache.Builder(appContext)
                    .maxSizePercent(0.20)
                    .build()
            }
            .diskCache {
                DiskCache.Builder()
                    .directory(File(appContext.cacheDir, "track_art_cache"))
                    .maxSizeBytes(48L * 1024 * 1024)
                    .build()
            }
            .crossfade(true)
            .build()
    }
}

@Composable
fun TrackArtwork(
    track: Track,
    contentDescription: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val imageLoader = remember(context) { SoundPulseImageLoader.get(context) }

    val model: Any? = remember(track.id, track.albumArtUri, track.localImportedUri) {
        when {
            !track.albumArtUri.isNullOrBlank() -> track.albumArtUri
            !track.localImportedUri.isNullOrBlank() -> LocalAudioArtModel(track.id, track.localImportedUri)
            else -> null
        }
    }

    var showGeneratedArt by remember(track.id, model) { mutableStateOf(model == null) }

    Box(modifier = modifier) {
        if (showGeneratedArt || model == null) {
            DistinctTrackArtwork(
                track = track,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            AsyncImage(
                model = model,
                imageLoader = imageLoader,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                onError = { showGeneratedArt = true },
                onSuccess = { showGeneratedArt = false },
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

private data class ArtworkPalette(
    val start: Color,
    val end: Color,
    val accent: Color
)

private val ArtworkPalettes = listOf(
    ArtworkPalette(Color(0xFF421024), Color(0xFF14192E), Color(0xFFFF3366)),
    ArtworkPalette(Color(0xFF0A323E), Color(0xFF13182B), Color(0xFF00E5C4)),
    ArtworkPalette(Color(0xFF2D1749), Color(0xFF131326), Color(0xFFB366FF)),
    ArtworkPalette(Color(0xFF3E2411), Color(0xFF161626), Color(0xFFFFB020)),
    ArtworkPalette(Color(0xFF12372A), Color(0xFF101925), Color(0xFF34D399)),
    ArtworkPalette(Color(0xFF152950), Color(0xFF121424), Color(0xFF38BDF8)),
    ArtworkPalette(Color(0xFF471636), Color(0xFF1A1427), Color(0xFFF472B6)),
    ArtworkPalette(Color(0xFF2A2D15), Color(0xFF151924), Color(0xFFA3E635)),
    ArtworkPalette(Color(0xFF3A1C1C), Color(0xFF16192A), Color(0xFFFB7185)),
    ArtworkPalette(Color(0xFF173342), Color(0xFF1A142D), Color(0xFF22D3EE))
)

@Composable
fun DistinctTrackArtwork(
    track: Track,
    modifier: Modifier = Modifier
) {
    val seed = remember(track.id, track.title, track.artist) {
        ("${track.id}|${track.title}|${track.artist}").hashCode() and Int.MAX_VALUE
    }
    val palette = ArtworkPalettes[seed % ArtworkPalettes.size]
    val patternVariant = (seed / 10) % 3
    val monogram = remember(track.title) {
        val cleaned = track.title.trim()
        val letters = cleaned.filter { it.isLetterOrDigit() }
        when {
            letters.length >= 2 -> letters.take(2).uppercase()
            cleaned.isNotEmpty() -> cleaned.take(1).uppercase()
            else -> "♪"
        }
    }

    BoxWithConstraints(
        modifier = modifier.background(
            Brush.linearGradient(
                colors = listOf(palette.start, palette.end)
            )
        ),
        contentAlignment = Alignment.Center
    ) {
        val isLarge = maxWidth >= 140.dp
        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cx = w * (0.35f + ((seed % 30) / 100f))
            val cy = h * (0.35f + (((seed / 7) % 30) / 100f))

            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(palette.accent.copy(alpha = 0.42f), Color.Transparent),
                    center = Offset(cx, cy),
                    radius = w * 0.78f
                ),
                center = Offset(cx, cy),
                radius = w * 0.78f
            )

            when (patternVariant) {
                0 -> {
                    // Concentric vinyl grooves
                    val center = Offset(w * 0.5f, h * 0.5f)
                    listOf(0.24f, 0.36f, 0.48f).forEachIndexed { idx, rFactor ->
                        drawCircle(
                            color = palette.accent.copy(alpha = 0.22f - idx * 0.04f),
                            radius = w * rFactor,
                            center = center,
                            style = Stroke(width = (w * 0.025f).coerceAtLeast(1.5f))
                        )
                    }
                }
                1 -> {
                    // Studio waveform bars
                    val barCount = 7
                    val spacing = w / (barCount + 2)
                    for (i in 0 until barCount) {
                        val barSeed = ((seed shr (i * 2)) and 0x7) + 2
                        val barHeight = h * (0.16f + barSeed * 0.055f)
                        val x = spacing * (i + 1.5f)
                        drawLine(
                            color = palette.accent.copy(alpha = 0.32f),
                            start = Offset(x, h * 0.5f - barHeight / 2f),
                            end = Offset(x, h * 0.5f + barHeight / 2f),
                            strokeWidth = (w * 0.055f).coerceAtLeast(2.5f),
                            cap = StrokeCap.Round
                        )
                    }
                }
                else -> {
                    // Diagonal kinetic sound arcs
                    drawArc(
                        color = palette.accent.copy(alpha = 0.28f),
                        startAngle = (seed % 180).toFloat(),
                        sweepAngle = 210f,
                        useCenter = false,
                        style = Stroke(width = (w * 0.04f).coerceAtLeast(2f), cap = StrokeCap.Round)
                    )
                    drawCircle(
                        color = Color.White.copy(alpha = 0.14f),
                        radius = w * 0.22f,
                        center = Offset(w * 0.78f, h * 0.24f)
                    )
                }
            }
        }

        Text(
            text = monogram,
            style = if (isLarge) {
                MaterialTheme.typography.displaySmall.copy(
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = 2.sp
                )
            } else {
                MaterialTheme.typography.titleSmall.copy(
                    fontWeight = FontWeight.ExtraBold
                )
            },
            color = Color.White.copy(alpha = 0.92f),
            modifier = Modifier.padding(4.dp)
        )
    }
}
