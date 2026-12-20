package com.example.media

import android.content.Context
import android.media.MediaRecorder
import android.os.Build
import android.util.Log
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.concurrent.atomic.AtomicBoolean
import kotlin.math.min

class MicAudioRecorder(context: Context) {

    private val appContext = context.applicationContext
    private var recorder: MediaRecorder? = null
    private var outputFile: File? = null
    private val stopRequested = AtomicBoolean(false)

    fun requestStopEarly() {
        stopRequested.set(true)
    }

    suspend fun recordSample(
        durationMs: Long = DEFAULT_DURATION_MS,
        onProgress: (elapsedSec: Int, totalSec: Int, amplitude: Float) -> Unit
    ): ByteArray = withContext(Dispatchers.IO) {
        stopRequested.set(false)
        val tempFile = File(appContext.cacheDir, "soundpulse_mic_${System.currentTimeMillis()}.m4a")
        outputFile = tempFile
        val totalSec = ((durationMs + 999L) / 1000L).toInt().coerceAtLeast(1)

        val mediaRecorder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            MediaRecorder(appContext)
        } else {
            @Suppress("DEPRECATION")
            MediaRecorder()
        }
        recorder = mediaRecorder

        try {
            mediaRecorder.apply {
                setAudioSource(MediaRecorder.AudioSource.MIC)
                setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
                setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
                setAudioSamplingRate(44100)
                setAudioEncodingBitRate(96000)
                setOutputFile(tempFile.absolutePath)
                prepare()
                start()
            }

            val startTime = System.currentTimeMillis()
            while (true) {
                val elapsedMs = System.currentTimeMillis() - startTime
                if (elapsedMs >= durationMs || (stopRequested.get() && elapsedMs >= MIN_EARLY_STOP_MS)) {
                    break
                }
                val rawAmp = try {
                    mediaRecorder.maxAmplitude
                } catch (_: Exception) {
                    0
                }
                val normalizedAmp = min(1f, rawAmp / 18000f)
                val elapsedSec = (elapsedMs / 1000L).toInt().coerceIn(0, totalSec)
                onProgress(elapsedSec, totalSec, normalizedAmp)
                delay(70L)
            }

            try {
                mediaRecorder.stop()
            } catch (e: RuntimeException) {
                Log.w(TAG, "MediaRecorder stop warning", e)
            }
            releaseRecorder()

            if (!tempFile.exists() || tempFile.length() < 1024L) {
                throw IllegalStateException("Microphone clip was empty. Please speak or hold closer to the music.")
            }
            tempFile.readBytes()
        } catch (ce: CancellationException) {
            releaseRecorder()
            throw ce
        } catch (e: Exception) {
            releaseRecorder()
            throw e
        } finally {
            try {
                if (tempFile.exists()) tempFile.delete()
            } catch (_: Exception) {
            }
            outputFile = null
        }
    }

    fun releaseRecorder() {
        val current = recorder
        recorder = null
        if (current != null) {
            try {
                current.reset()
            } catch (_: Exception) {
            }
            try {
                current.release()
            } catch (_: Exception) {
            }
        }
        outputFile?.let { f ->
            try {
                if (f.exists()) f.delete()
            } catch (_: Exception) {
            }
        }
    }

    companion object {
        private const val TAG = "MicAudioRecorder"
        const val DEFAULT_DURATION_MS = 7_000L
        private const val MIN_EARLY_STOP_MS = 2_500L
    }
}
