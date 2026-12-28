package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import android.media.audiofx.Virtualizer
import android.net.Uri
import android.os.Bundle
import android.util.Log
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultDataSource
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.datasource.RawResourceDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.exoplayer.trackselection.DefaultTrackSelector
import androidx.media3.session.DefaultMediaNotificationProvider
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import com.example.MainActivity
import com.example.R
import com.example.model.EqualizerPreset
import com.example.model.StreamQuality
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var player: ExoPlayer? = null
    private var trackSelector: DefaultTrackSelector? = null
    private var mediaSession: MediaSession? = null
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null
    private var virtualizer: Virtualizer? = null

    private var currentEqEnabled: Boolean = true
    private var currentPreset: EqualizerPreset = EqualizerPreset.STUDIO_HIFI
    private var currentBandLevelsMb: List<Int> = EqualizerPreset.STUDIO_HIFI.bandOffsetsMb
    private var currentBassStrength: Int = EqualizerPreset.STUDIO_HIFI.bassBoostStrength
    private var currentVirtualizerStrength: Int = EqualizerPreset.STUDIO_HIFI.virtualizerStrength
    private var currentQuality: StreamQuality = StreamQuality.HIFI
    private var crossfadeSec: Int = 0
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var crossfadeJob: Job? = null
    private var fadeInStartMs: Long = 0L

    override fun onCreate() {
        super.onCreate()

        val selector = DefaultTrackSelector(this).apply {
            parameters = buildUponParameters()
                .setMaxAudioBitrate(currentQuality.maxBitrateBps)
                .build()
        }
        trackSelector = selector

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpDataSourceFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setUserAgent("SoundPulse-Android/1.0")
        val mediaSourceFactory = DefaultMediaSourceFactory(
            DefaultDataSource.Factory(this, httpDataSourceFactory)
        )

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(mediaSourceFactory)
            .setTrackSelector(selector)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .setWakeMode(C.WAKE_MODE_NETWORK)
            .build()

        exoPlayer.addListener(object : Player.Listener {

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                attachAudioEffects(audioSessionId)
                applyCurrentAudioEffects()
            }

            override fun onMediaItemTransition(mediaItem: androidx.media3.common.MediaItem?, reason: Int) {
                if (crossfadeSec > 0 && reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO) {
                    fadeInStartMs = android.os.SystemClock.elapsedRealtime()
                    exoPlayer.volume = 0.08f
                } else {
                    exoPlayer.volume = 1.0f
                }
            }
        })

        player = exoPlayer
        startCrossfadeWatcher()

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val sessionActivityPendingIntent = PendingIntent.getActivity(
            this,
            0,
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val callback = object : MediaSession.Callback {
            override fun onConnect(
                session: MediaSession,
                controller: MediaSession.ControllerInfo
            ): MediaSession.ConnectionResult {
                val sessionCommands = MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(SessionCommand(CMD_SET_QUALITY, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_EQ, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_CUSTOM_EQ, Bundle.EMPTY))
                    .add(SessionCommand(CMD_SET_CROSSFADE, Bundle.EMPTY))
                    .build()
                return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                    .setAvailableSessionCommands(sessionCommands)
                    .build()
            }

            override fun onAddMediaItems(
                mediaSession: MediaSession,
                controller: MediaSession.ControllerInfo,
                mediaItems: List<MediaItem>
            ): ListenableFuture<List<MediaItem>> {
                val resolved = mediaItems.map { item ->
                    val uri = item.localConfiguration?.uri?.takeIf { it != Uri.EMPTY }
                        ?: item.requestMetadata.mediaUri?.takeIf { it != Uri.EMPTY }
                        ?: when (item.mediaId) {
                            "builtin_midnight_pulse" ->
                                RawResourceDataSource.buildRawResourceUri(R.raw.builtin_midnight_pulse)
                            "builtin_velvet_horizon" ->
                                RawResourceDataSource.buildRawResourceUri(R.raw.builtin_velvet_horizon)
                            else -> null
                        }
                    if (uri != null && uri != Uri.EMPTY) {
                        item.buildUpon().setUri(uri).build()
                    } else {
                        item
                    }
                }
                return Futures.immediateFuture(resolved)
            }

            override fun onCustomCommand(
                session: MediaSession,
                controller: MediaSession.ControllerInfo,
                customCommand: SessionCommand,
                args: Bundle
            ): ListenableFuture<SessionResult> {
                when (customCommand.customAction) {
                    CMD_SET_QUALITY -> {
                        val quality = StreamQuality.fromRaw(args.getString(ARG_QUALITY))
                        currentQuality = quality
                        trackSelector?.let { ts ->
                            ts.parameters = ts.buildUponParameters()
                                .setMaxAudioBitrate(quality.maxBitrateBps)
                                .build()
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    CMD_SET_EQ -> {
                        val preset = EqualizerPreset.fromRaw(args.getString(ARG_EQ_PRESET))
                        currentPreset = preset
                        if (preset != EqualizerPreset.CUSTOM) {
                            currentBandLevelsMb = preset.bandOffsetsMb
                            currentBassStrength = preset.bassBoostStrength
                            currentVirtualizerStrength = preset.virtualizerStrength
                        }
                        applyCurrentAudioEffects()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    CMD_SET_CUSTOM_EQ -> {
                        currentEqEnabled = args.getBoolean(ARG_EQ_ENABLED, true)
                        currentPreset = EqualizerPreset.fromRaw(args.getString(ARG_EQ_PRESET))
                        args.getIntArray(ARG_EQ_BANDS)?.let { arr ->
                            if (arr.isNotEmpty()) currentBandLevelsMb = arr.toList()
                        }
                        currentBassStrength = args.getInt(ARG_BASS_BOOST, currentBassStrength).coerceIn(0, 1000)
                        currentVirtualizerStrength = args.getInt(ARG_VIRTUALIZER, currentVirtualizerStrength).coerceIn(0, 1000)
                        applyCurrentAudioEffects()
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                    CMD_SET_CROSSFADE -> {
                        crossfadeSec = args.getInt(ARG_CROSSFADE_SEC, 0).coerceIn(0, 12)
                        if (crossfadeSec == 0) {
                            player?.volume = 1.0f
                        }
                        return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
                    }
                }
                return super.onCustomCommand(session, controller, customCommand, args)
            }
        }

        mediaSession = MediaSession.Builder(this, exoPlayer)
            .setSessionActivity(sessionActivityPendingIntent)
            .setCallback(callback)
            .build()

        val notificationProvider = DefaultMediaNotificationProvider.Builder(this)
            .setChannelId(CHANNEL_ID)
            .setChannelName(R.string.playback_channel_name)
            .build()
        setMediaNotificationProvider(notificationProvider)
    }

    private fun attachAudioEffects(audioSessionId: Int) {
        if (audioSessionId == C.AUDIO_SESSION_ID_UNSET || audioSessionId == 0) return
        releaseAudioEffects()
        runCatching {
            equalizer = Equalizer(0, audioSessionId).apply { enabled = currentEqEnabled }
        }.onFailure { err ->
            Log.w(TAG, "Hardware Equalizer unavailable on this session: ${err.message}")
        }
        runCatching {
            bassBoost = BassBoost(0, audioSessionId).apply { enabled = currentEqEnabled }
        }.onFailure { err ->
            Log.w(TAG, "Hardware BassBoost unavailable on this session: ${err.message}")
        }
        runCatching {
            virtualizer = Virtualizer(0, audioSessionId).apply { enabled = currentEqEnabled }
        }.onFailure { err ->
            Log.w(TAG, "Hardware Virtualizer unavailable on this session: ${err.message}")
        }
    }

    private fun applyCurrentAudioEffects() {
        runCatching {
            equalizer?.let { eq ->
                eq.enabled = currentEqEnabled
                val numBands = eq.numberOfBands.toInt()
                val range = eq.bandLevelRange
                if (range != null && range.size >= 2) {
                    val minLevel = range[0].toInt()
                    val maxLevel = range[1].toInt().coerceAtLeast(minLevel)
                    for (band in 0 until numBands) {
                        val targetMb = if (currentEqEnabled) {
                            currentBandLevelsMb.getOrElse(band) { 0 }.coerceIn(minLevel, maxLevel)
                        } else {
                            0
                        }
                        eq.setBandLevel(band.toShort(), targetMb.toShort())
                    }
                }
            }
            bassBoost?.let { bb ->
                bb.enabled = currentEqEnabled && currentBassStrength > 0
                if (bb.strengthSupported) {
                    val strength = if (currentEqEnabled) currentBassStrength.coerceIn(0, 1000) else 0
                    bb.setStrength(strength.toShort())
                }
            }
            virtualizer?.let { virt ->
                virt.enabled = currentEqEnabled && currentVirtualizerStrength > 0
                if (virt.strengthSupported) {
                    val strength = if (currentEqEnabled) currentVirtualizerStrength.coerceIn(0, 1000) else 0
                    virt.setStrength(strength.toShort())
                }
            }
        }.onFailure { err ->
            Log.w(TAG, "Failed applying DSP audio effects: ${err.message}")
        }
    }

    private fun releaseAudioEffects() {
        runCatching { equalizer?.release() }
        runCatching { bassBoost?.release() }
        runCatching { virtualizer?.release() }
        equalizer = null
        bassBoost = null
        virtualizer = null
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? =
        mediaSession

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaSession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    private fun startCrossfadeWatcher() {
        crossfadeJob?.cancel()
        crossfadeJob = serviceScope.launch {
            while (true) {
                val exo = player
                val fadeMs = crossfadeSec * 1000L
                if (exo != null && fadeMs > 0L && exo.isPlaying) {
                    val dur = exo.duration
                    val pos = exo.currentPosition
                    val sinceFadeIn = android.os.SystemClock.elapsedRealtime() - fadeInStartMs
                    val targetVolume = when {
                        fadeInStartMs > 0L && sinceFadeIn in 0L until fadeMs -> {
                            (sinceFadeIn.toFloat() / fadeMs.toFloat()).coerceIn(0.08f, 1.0f)
                        }
                        dur > fadeMs * 2L && exo.hasNextMediaItem() && (dur - pos) in 0L..fadeMs -> {
                            ((dur - pos).toFloat() / fadeMs.toFloat()).coerceIn(0.05f, 1.0f)
                        }
                        else -> {
                            fadeInStartMs = 0L
                            1.0f
                        }
                    }
                    if (kotlin.math.abs(exo.volume - targetVolume) > 0.02f) {
                        exo.volume = targetVolume
                    }
                } else if (exo != null && exo.volume < 0.99f && fadeMs == 0L) {
                    exo.volume = 1.0f
                }
                delay(120L)
            }
        }
    }

    override fun onDestroy() {
        crossfadeJob?.cancel()
        serviceScope.cancel()
        releaseAudioEffects()
        mediaSession?.run {
            player.release()
            release()
            mediaSession = null
        }
        player = null
        super.onDestroy()
    }

    companion object {
        private const val TAG = "PlaybackService"
        private const val CHANNEL_ID = "soundpulse_playback_channel"
        const val CMD_SET_QUALITY = "com.example.soundpulse.SET_QUALITY"
        const val CMD_SET_EQ = "com.example.soundpulse.SET_EQ"
        const val CMD_SET_CUSTOM_EQ = "com.example.soundpulse.SET_CUSTOM_EQ"
        const val CMD_SET_CROSSFADE = "com.example.soundpulse.SET_CROSSFADE"
        const val ARG_QUALITY = "quality"
        const val ARG_EQ_PRESET = "eq_preset"
        const val ARG_EQ_ENABLED = "eq_enabled"
        const val ARG_EQ_BANDS = "eq_bands"
        const val ARG_BASS_BOOST = "bass_boost"
        const val ARG_VIRTUALIZER = "virtualizer"
        const val ARG_CROSSFADE_SEC = "crossfade_sec"
    }
}
