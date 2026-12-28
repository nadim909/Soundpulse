package com.example.ui.theme

import android.content.Context
import android.graphics.Bitmap
import android.util.LruCache
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.core.graphics.ColorUtils
import androidx.core.graphics.drawable.toBitmap
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.model.Track
import com.example.ui.components.LocalAudioArtModel
import com.example.ui.components.SoundPulseImageLoader
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.absoluteValue

data class DynamicArtworkColors(
    val primary: Color,
    val secondary: Color,
    val tertiary: Color,
    val glowStart: Color,
    val glowEnd: Color,
    val sourceTrackId: String
)

object ArtworkPaletteExtractor {
    private val cache = LruCache<String, DynamicArtworkColors>(36)

    // Mirrors DistinctTrackArtwork palettes so tracks without embedded art still sync 1:1 with their cover card
    private val fallbackCoverAccents = listOf(
        Triple(Color(0xFFFF3366), Color(0xFF00E5C4), Color(0xFFFFB020)),
        Triple(Color(0xFF00E5C4), Color(0xFF38BDF8), Color(0xFFB366FF)),
        Triple(Color(0xFFB366FF), Color(0xFF22D3EE), Color(0xFFF472B6)),
        Triple(Color(0xFFFFB020), Color(0xFFFF3366), Color(0xFF34D399)),
        Triple(Color(0xFF34D399), Color(0xFF38BDF8), Color(0xFFA3E635)),
        Triple(Color(0xFF38BDF8), Color(0xFFF472B6), Color(0xFF00E5C4)),
        Triple(Color(0xFFF472B6), Color(0xFFB366FF), Color(0xFFFFB020)),
        Triple(Color(0xFFA3E635), Color(0xFF22D3EE), Color(0xFFFFB020)),
        Triple(Color(0xFFFB7185), Color(0xFF38BDF8), Color(0xFFFFB020)),
        Triple(Color(0xFF22D3EE), Color(0xFFB366FF), Color(0xFF34D399))
    )

    suspend fun extractFromTrack(context: Context, track: Track): DynamicArtworkColors {
        val cacheKey = "${track.id}|${track.albumArtUri.orEmpty()}|${track.localImportedUri.orEmpty()}|${track.coverKey}"
        synchronized(cache) {
            cache.get(cacheKey)?.let { return it }
        }

        val extracted = withContext(Dispatchers.IO) {
            val bitmap = loadSmallArtworkBitmap(context, track)
            if (bitmap != null) {
                try {
                    analyzeBitmap(bitmap, track.id) ?: fallbackFromTrackSeed(track)
                } finally {
                    if (!bitmap.isRecycled) {
                        bitmap.recycle()
                    }
                }
            } else {
                fallbackFromTrackSeed(track)
            }
        }

        synchronized(cache) {
            cache.put(cacheKey, extracted)
        }
        return extracted
    }

    private suspend fun loadSmallArtworkBitmap(context: Context, track: Track): Bitmap? {
        val model: Any? = when {
            !track.albumArtUri.isNullOrBlank() -> track.albumArtUri
            !track.youtubeVideoId.isNullOrBlank() -> "https://i.ytimg.com/vi/${track.youtubeVideoId}/hqdefault.jpg"
            !track.localImportedUri.isNullOrBlank() -> LocalAudioArtModel(track.id, track.localImportedUri)
            else -> null
        }
        if (model == null) return null

        return runCatching {
            val loader = SoundPulseImageLoader.get(context)
            val request = ImageRequest.Builder(context)
                .data(model)
                .size(48)
                .allowHardware(false)
                .build()
            val result = loader.execute(request)
            if (result is SuccessResult) {
                result.drawable.toBitmap(width = 48, height = 48, config = Bitmap.Config.ARGB_8888)
            } else {
                null
            }
        }.getOrNull()
    }

    private fun analyzeBitmap(bitmap: Bitmap, trackId: String): DynamicArtworkColors? {
        val w = bitmap.width
        val h = bitmap.height
        if (w <= 0 || h <= 0) return null

        val pixels = IntArray(w * h)
        bitmap.getPixels(pixels, 0, w, 0, 0, w, h)

        val binCount = 24
        val binScores = FloatArray(binCount)
        val binWeight = FloatArray(binCount)
        val binR = FloatArray(binCount)
        val binG = FloatArray(binCount)
        val binB = FloatArray(binCount)
        val hsv = FloatArray(3)

        for (px in pixels) {
            val alpha = (px ushr 24) and 0xFF
            if (alpha < 128) continue
            android.graphics.Color.colorToHSV(px, hsv)
            val hue = hsv[0]
            val sat = hsv[1]
            val value = hsv[2]
            if (value < 0.11f || (sat < 0.14f && value > 0.88f)) continue

            val bin = ((hue / 360f) * binCount).toInt().coerceIn(0, binCount - 1)
            val weight = (sat * sat * 2.4f + 0.18f) * (1.15f - abs(value - 0.62f))
            binScores[bin] += weight
            binWeight[bin] += 1f
            binR[bin] += ((px ushr 16) and 0xFF) * weight
            binG[bin] += ((px ushr 8) and 0xFF) * weight
            binB[bin] += (px and 0xFF) * weight
        }

        val sortedBins = (0 until binCount)
            .filter { binScores[it] > 0f }
            .sortedByDescending { binScores[it] }

        if (sortedBins.isEmpty()) return null

        fun colorFromBin(bin: Int): Color {
            val totalScore = binScores[bin].coerceAtLeast(0.001f)
            val r = (binR[bin] / totalScore).toInt().coerceIn(0, 255)
            val g = (binG[bin] / totalScore).toInt().coerceIn(0, 255)
            val b = (binB[bin] / totalScore).toInt().coerceIn(0, 255)
            return Color(android.graphics.Color.rgb(r, g, b))
        }

        fun hueDistanceBins(a: Int, b: Int): Int {
            val diff = abs(a - b)
            return minOf(diff, binCount - diff)
        }

        val primaryBin = sortedBins.first()
        val rawPrimary = tuneVivid(colorFromBin(primaryBin), minSat = 0.62f, targetL = 0.62f)

        val secondaryBin = sortedBins.firstOrNull { hueDistanceBins(it, primaryBin) >= 3 }
        val rawSecondary = if (secondaryBin != null) {
            tuneVivid(colorFromBin(secondaryBin), minSat = 0.58f, targetL = 0.64f)
        } else {
            rotateHue(rawPrimary, 145f, targetL = 0.65f)
        }

        val tertiaryBin = sortedBins.firstOrNull {
            hueDistanceBins(it, primaryBin) >= 2 &&
                (secondaryBin == null || hueDistanceBins(it, secondaryBin) >= 2)
        }
        val rawTertiary = if (tertiaryBin != null) {
            tuneVivid(colorFromBin(tertiaryBin), minSat = 0.56f, targetL = 0.66f)
        } else {
            rotateHue(rawPrimary, -110f, targetL = 0.68f)
        }

        return DynamicArtworkColors(
            primary = rawPrimary,
            secondary = rawSecondary,
            tertiary = rawTertiary,
            glowStart = rawPrimary,
            glowEnd = rawSecondary,
            sourceTrackId = trackId
        )
    }

    private fun fallbackFromTrackSeed(track: Track): DynamicArtworkColors {
        val seed = ("${track.id}|${track.title}|${track.artist}").hashCode() and Int.MAX_VALUE
        val triple = fallbackCoverAccents[seed % fallbackCoverAccents.size]
        return DynamicArtworkColors(
            primary = triple.first,
            secondary = triple.second,
            tertiary = triple.third,
            glowStart = triple.first,
            glowEnd = triple.second,
            sourceTrackId = track.id
        )
    }

    private fun tuneVivid(color: Color, minSat: Float, targetL: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[1] = hsl[1].coerceIn(minSat, 0.92f)
        hsl[2] = ((hsl[2] + targetL) * 0.5f).coerceIn(0.54f, 0.72f)
        return Color(ColorUtils.HSLToColor(hsl))
    }

    private fun rotateHue(color: Color, degrees: Float, targetL: Float): Color {
        val hsl = FloatArray(3)
        ColorUtils.colorToHSL(color.toArgb(), hsl)
        hsl[0] = ((hsl[0] + degrees) % 360f + 360f) % 360f
        hsl[1] = hsl[1].coerceIn(0.60f, 0.90f)
        hsl[2] = targetL.coerceIn(0.54f, 0.72f)
        return Color(ColorUtils.HSLToColor(hsl))
    }
}
