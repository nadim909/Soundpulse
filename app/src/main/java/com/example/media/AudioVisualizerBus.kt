package com.example.media

import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.TeeAudioProcessor
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sqrt

data class VisualizerFrame(
    val bands: FloatArray = FloatArray(AudioVisualizerBus.BAND_COUNT),
    val bassEnergy: Float = 0f,
    val overallEnergy: Float = 0f,
    val timestampMs: Long = 0L
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is VisualizerFrame) return false
        return timestampMs == other.timestampMs &&
            bassEnergy == other.bassEnergy &&
            overallEnergy == other.overallEnergy &&
            bands.contentEquals(other.bands)
    }

    override fun hashCode(): Int {
        var result = bands.contentHashCode()
        result = 31 * result + bassEnergy.hashCode()
        result = 31 * result + overallEnergy.hashCode()
        result = 31 * result + timestampMs.hashCode()
        return result
    }
}

@OptIn(UnstableApi::class)
object AudioVisualizerBus {
    const val BAND_COUNT = 24
    private const val ANALYSIS_SAMPLES = 256
    private const val MIN_EMIT_INTERVAL_MS = 28L

    private val _frames = MutableStateFlow(VisualizerFrame())
    val frames: StateFlow<VisualizerFrame> = _frames.asStateFlow()

    @Volatile
    private var sampleRateHz: Int = 48_000

    @Volatile
    private var channelCount: Int = 2

    @Volatile
    private var encoding: Int = C.ENCODING_PCM_16BIT

    @Volatile
    private var lastEmitMs: Long = 0L

    private val lock = Any()
    private val monoSamples = FloatArray(ANALYSIS_SAMPLES)
    private val smoothedBands = FloatArray(BAND_COUNT)
    private val goertzelCoeffs = FloatArray(BAND_COUNT)
    private var coeffSampleRate: Int = -1
    private var coeffStep: Int = -1

    private val targetFreqsHz = FloatArray(BAND_COUNT) { idx ->
        val t = idx.toFloat() / (BAND_COUNT - 1).toFloat()
        (55f * (13500f / 55f).pow(t))
    }

    val bufferSink: TeeAudioProcessor.AudioBufferSink = object : TeeAudioProcessor.AudioBufferSink {
        override fun flush(sampleRateHz: Int, channelCount: Int, encoding: Int) {
            this@AudioVisualizerBus.sampleRateHz = sampleRateHz.coerceAtLeast(8_000)
            this@AudioVisualizerBus.channelCount = channelCount.coerceAtLeast(1)
            this@AudioVisualizerBus.encoding = encoding
            reset()
        }

        override fun handleBuffer(buffer: ByteBuffer) {
            val now = SystemClock.elapsedRealtime()
            if (now - lastEmitMs < MIN_EMIT_INTERVAL_MS) return

            val dup = buffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            if (dup.remaining() < 32) return

            val ch = channelCount.coerceAtLeast(1)
            val enc = encoding
            val bytesPerSample = when (enc) {
                C.ENCODING_PCM_16BIT -> 2
                C.ENCODING_PCM_FLOAT -> 4
                C.ENCODING_PCM_8BIT -> 1
                else -> return
            }
            val frameBytes = bytesPerSample * ch
            val totalFrames = dup.remaining() / frameBytes
            if (totalFrames < 16) return

            val step = max(1, totalFrames / ANALYSIS_SAMPLES)
            var count = 0

            synchronized(lock) {
                ensureCoefficients(sampleRateHz, step)

                var frameIdx = 0
                while (frameIdx < totalFrames && count < ANALYSIS_SAMPLES) {
                    val byteOffset = dup.position() + frameIdx * frameBytes
                    val sample = when (enc) {
                        C.ENCODING_PCM_16BIT -> dup.getShort(byteOffset) / 32768f
                        C.ENCODING_PCM_FLOAT -> dup.getFloat(byteOffset).coerceIn(-1f, 1f)
                        C.ENCODING_PCM_8BIT -> ((dup.get(byteOffset).toInt() and 0xFF) - 128) / 128f
                        else -> 0f
                    }
                    monoSamples[count++] = sample
                    frameIdx += step
                }

                if (count < 16) return

                var bassSum = 0f
                var totalSum = 0f
                for (b in 0 until BAND_COUNT) {
                    val coeff = goertzelCoeffs[b]
                    var sPrev = 0f
                    var sPrev2 = 0f
                    for (n in 0 until count) {
                        val s = monoSamples[n] + coeff * sPrev - sPrev2
                        sPrev2 = sPrev
                        sPrev = s
                    }
                    val power = (sPrev2 * sPrev2 + sPrev * sPrev - coeff * sPrev * sPrev2).coerceAtLeast(0f)
                    val mag = sqrt(power) / count.toFloat()
                    // Perceptual compression + tilt so mids & highs remain animated alongside bass
                    val freqTilt = 1f + (b.toFloat() / BAND_COUNT.toFloat()) * 1.35f
                    val rawLevel = (ln(1f + mag * 18f * freqTilt) / 2.25f).coerceIn(0f, 1f)

                    val prev = smoothedBands[b]
                    val next = if (rawLevel >= prev) {
                        prev * 0.42f + rawLevel * 0.58f
                    } else {
                        prev * 0.74f + rawLevel * 0.26f
                    }
                    smoothedBands[b] = next.coerceIn(0f, 1f)
                    if (b < 5) bassSum += smoothedBands[b]
                    totalSum += smoothedBands[b]
                }

                lastEmitMs = now
                _frames.value = VisualizerFrame(
                    bands = smoothedBands.copyOf(),
                    bassEnergy = (bassSum / 5f).coerceIn(0f, 1f),
                    overallEnergy = (totalSum / BAND_COUNT.toFloat()).coerceIn(0f, 1f),
                    timestampMs = now
                )
            }
        }
    }

    fun reset() {
        synchronized(lock) {
            smoothedBands.fill(0f)
            _frames.value = VisualizerFrame()
        }
    }

    private fun ensureCoefficients(sr: Int, step: Int) {
        if (coeffSampleRate == sr && coeffStep == step) return
        coeffSampleRate = sr
        coeffStep = step
        val effectiveRate = (sr.toFloat() / step.coerceAtLeast(1)).coerceAtLeast(4000f)
        for (b in 0 until BAND_COUNT) {
            val freq = targetFreqsHz[b].coerceAtMost(effectiveRate * 0.46f)
            val omega = (2.0 * PI * freq / effectiveRate).toFloat()
            goertzelCoeffs[b] = 2f * cos(omega)
        }
    }
}
