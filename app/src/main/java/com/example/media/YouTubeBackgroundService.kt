package com.example.media

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.content.pm.ServiceInfo
import android.media.AudioManager
import android.media.MediaMetadata
import android.media.session.MediaSession
import android.media.session.PlaybackState
import android.net.wifi.WifiManager
import android.os.Build
import android.os.IBinder
import android.os.PowerManager
import android.util.Log
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.asSharedFlow

sealed interface YouTubeServiceCommand {
    data object Play : YouTubeServiceCommand
    data object Pause : YouTubeServiceCommand
    data object TogglePlayPause : YouTubeServiceCommand
    data object Next : YouTubeServiceCommand
    data object Previous : YouTubeServiceCommand
    data object Stop : YouTubeServiceCommand
    data class SeekTo(val positionMs: Long) : YouTubeServiceCommand
}

object YouTubePlaybackBridge {
    private val _commands = MutableSharedFlow<YouTubeServiceCommand>(extraBufferCapacity = 16)
    val commands: SharedFlow<YouTubeServiceCommand> = _commands.asSharedFlow()

    fun send(command: YouTubeServiceCommand) {
        _commands.tryEmit(command)
    }
}

class YouTubeBackgroundService : Service() {

    private var mediaSession: MediaSession? = null
    private var notificationManager: NotificationManager? = null
    private var wakeLock: PowerManager.WakeLock? = null
    private var wifiLock: WifiManager.WifiLock? = null
    private var noisyReceiverRegistered = false

    private var currentTitle: String = "YouTube Music"
    private var currentArtist: String = "SoundPulse"
    private var currentIsPlaying: Boolean = false
    private var currentPositionMs: Long = 0L
    private var currentDurationMs: Long = 0L

    private val noisyReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context?, intent: Intent?) {
            if (intent?.action == AudioManager.ACTION_AUDIO_BECOMING_NOISY && currentIsPlaying) {
                YouTubePlaybackBridge.send(YouTubeServiceCommand.Pause)
            }
        }
    }

    override fun onCreate() {
        super.onCreate()
        notificationManager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        createNotificationChannel()
        initMediaSession()
        registerNoisyReceiver()
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Background Video & Music Playback",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Controls for background YouTube playback"
                setShowBadge(false)
                lockscreenVisibility = Notification.VISIBILITY_PUBLIC
            }
            notificationManager?.createNotificationChannel(channel)
        }
    }

    private fun initMediaSession() {
        val session = MediaSession(this, "SoundPulseYouTubeSession").apply {
            setCallback(object : MediaSession.Callback() {
                override fun onPlay() {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.Play)
                }

                override fun onPause() {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.Pause)
                }

                override fun onSkipToNext() {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.Next)
                }

                override fun onSkipToPrevious() {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.Previous)
                }

                override fun onSeekTo(pos: Long) {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.SeekTo(pos))
                }

                override fun onStop() {
                    YouTubePlaybackBridge.send(YouTubeServiceCommand.Stop)
                    stopForegroundAndSelf()
                }
            })
            isActive = true
        }
        mediaSession = session
    }

    private fun registerNoisyReceiver() {
        if (noisyReceiverRegistered) return
        runCatching {
            ContextCompat.registerReceiver(
                this,
                noisyReceiver,
                IntentFilter(AudioManager.ACTION_AUDIO_BECOMING_NOISY),
                ContextCompat.RECEIVER_NOT_EXPORTED
            )
            noisyReceiverRegistered = true
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_UPDATE_STATE -> {
                currentTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { "YouTube Music" }
                currentArtist = intent.getStringExtra(EXTRA_ARTIST).orEmpty().ifBlank { "SoundPulse" }
                currentIsPlaying = intent.getBooleanExtra(EXTRA_PLAYING, false)
                currentPositionMs = intent.getLongExtra(EXTRA_POSITION_MS, 0L).coerceAtLeast(0L)
                currentDurationMs = intent.getLongExtra(EXTRA_DURATION_MS, 0L).coerceAtLeast(0L)

                if (currentIsPlaying) {
                    acquireLocks()
                } else {
                    releaseLocks()
                }
                updateMediaSessionState()
                promoteForegroundNotification()
            }
            ACTION_CMD_TOGGLE -> {
                YouTubePlaybackBridge.send(YouTubeServiceCommand.TogglePlayPause)
                promoteForegroundNotification()
            }
            ACTION_CMD_NEXT -> {
                YouTubePlaybackBridge.send(YouTubeServiceCommand.Next)
                promoteForegroundNotification()
            }
            ACTION_CMD_PREVIOUS -> {
                YouTubePlaybackBridge.send(YouTubeServiceCommand.Previous)
                promoteForegroundNotification()
            }
            ACTION_CMD_STOP -> {
                YouTubePlaybackBridge.send(YouTubeServiceCommand.Stop)
                stopForegroundAndSelf()
            }
            else -> {
                updateMediaSessionState()
                promoteForegroundNotification()
            }
        }
        return START_NOT_STICKY
    }

    private fun promoteForegroundNotification() {
        val notification = buildNotification()
        val fgsType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
        } else {
            0
        }
        runCatching {
            ServiceCompat.startForeground(this, NOTIFICATION_ID, notification, fgsType)
        }.onFailure { err ->
            Log.w(TAG, "Unable to promote foreground notification: ${err.message}")
            notificationManager?.notify(NOTIFICATION_ID, notification)
        }
    }

    private fun updateMediaSessionState() {
        val session = mediaSession ?: return
        val metadata = MediaMetadata.Builder()
            .putString(MediaMetadata.METADATA_KEY_TITLE, currentTitle)
            .putString(MediaMetadata.METADATA_KEY_ARTIST, currentArtist)
            .putLong(MediaMetadata.METADATA_KEY_DURATION, currentDurationMs)
            .build()
        session.setMetadata(metadata)

        val stateCode = if (currentIsPlaying) PlaybackState.STATE_PLAYING else PlaybackState.STATE_PAUSED
        val state = PlaybackState.Builder()
            .setActions(
                PlaybackState.ACTION_PLAY or
                    PlaybackState.ACTION_PAUSE or
                    PlaybackState.ACTION_PLAY_PAUSE or
                    PlaybackState.ACTION_SKIP_TO_NEXT or
                    PlaybackState.ACTION_SKIP_TO_PREVIOUS or
                    PlaybackState.ACTION_SEEK_TO or
                    PlaybackState.ACTION_STOP
            )
            .setState(stateCode, currentPositionMs, if (currentIsPlaying) 1.0f else 0f)
            .build()
        session.setPlaybackState(state)
    }

    private fun buildNotification(): Notification {
        val contentIntent = PendingIntent.getActivity(
            this,
            100,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val prevPending = serviceActionPendingIntent(101, ACTION_CMD_PREVIOUS)
        val togglePending = serviceActionPendingIntent(102, ACTION_CMD_TOGGLE)
        val nextPending = serviceActionPendingIntent(103, ACTION_CMD_NEXT)
        val stopPending = serviceActionPendingIntent(104, ACTION_CMD_STOP)

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val playPauseIcon = if (currentIsPlaying) {
            android.R.drawable.ic_media_pause
        } else {
            android.R.drawable.ic_media_play
        }
        val playPauseLabel = if (currentIsPlaying) "Pause" else "Play"

        builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle(currentTitle)
            .setContentText("$currentArtist · Background Play")
            .setContentIntent(contentIntent)
            .setOngoing(currentIsPlaying)
            .setOnlyAlertOnce(true)
            .setVisibility(Notification.VISIBILITY_PUBLIC)
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_previous,
                    "Previous",
                    prevPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    playPauseIcon,
                    playPauseLabel,
                    togglePending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_media_next,
                    "Next",
                    nextPending
                ).build()
            )
            .addAction(
                Notification.Action.Builder(
                    android.R.drawable.ic_menu_close_clear_cancel,
                    "Stop",
                    stopPending
                ).build()
            )

        mediaSession?.sessionToken?.let { token ->
            builder.setStyle(
                Notification.MediaStyle()
                    .setMediaSession(token)
                    .setShowActionsInCompactView(0, 1, 2)
            )
        }

        return builder.build()
    }

    private fun serviceActionPendingIntent(requestCode: Int, action: String): PendingIntent {
        val intent = Intent(this, YouTubeBackgroundService::class.java).apply {
            this.action = action
        }
        return PendingIntent.getService(
            this,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun acquireLocks() {
        runCatching {
            if (wakeLock == null) {
                val pm = getSystemService(Context.POWER_SERVICE) as PowerManager
                wakeLock = pm.newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "SoundPulse::YouTubeBgWakeLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wakeLock?.isHeld == false) {
                wakeLock?.acquire(4 * 60 * 60 * 1000L)
            }
        }
        runCatching {
            if (wifiLock == null) {
                val wm = applicationContext.getSystemService(Context.WIFI_SERVICE) as WifiManager
                val lockType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                    WifiManager.WIFI_MODE_FULL_LOW_LATENCY
                } else {
                    @Suppress("DEPRECATION")
                    WifiManager.WIFI_MODE_FULL_HIGH_PERF
                }
                wifiLock = wm.createWifiLock(lockType, "SoundPulse::YouTubeBgWifiLock")
                    .apply { setReferenceCounted(false) }
            }
            if (wifiLock?.isHeld == false) {
                wifiLock?.acquire()
            }
        }
    }

    private fun releaseLocks() {
        runCatching { if (wakeLock?.isHeld == true) wakeLock?.release() }
        runCatching { if (wifiLock?.isHeld == true) wifiLock?.release() }
    }

    private fun stopForegroundAndSelf() {
        releaseLocks()
        ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
        stopSelf()
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        super.onTaskRemoved(rootIntent)
        if (!currentIsPlaying) {
            stopForegroundAndSelf()
        }
    }

    override fun onDestroy() {
        releaseLocks()
        if (noisyReceiverRegistered) {
            runCatching { unregisterReceiver(noisyReceiver) }
            noisyReceiverRegistered = false
        }
        mediaSession?.run {
            isActive = false
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "YouTubeBgService"
        private const val CHANNEL_ID = "soundpulse_yt_playback_channel"
        private const val NOTIFICATION_ID = 4401

        private const val ACTION_UPDATE_STATE = "com.example.soundpulse.YT_UPDATE_STATE"
        private const val ACTION_CMD_TOGGLE = "com.example.soundpulse.YT_CMD_TOGGLE"
        private const val ACTION_CMD_NEXT = "com.example.soundpulse.YT_CMD_NEXT"
        private const val ACTION_CMD_PREVIOUS = "com.example.soundpulse.YT_CMD_PREVIOUS"
        private const val ACTION_CMD_STOP = "com.example.soundpulse.YT_CMD_STOP"

        private const val EXTRA_TITLE = "title"
        private const val EXTRA_ARTIST = "artist"
        private const val EXTRA_PLAYING = "playing"
        private const val EXTRA_POSITION_MS = "position_ms"
        private const val EXTRA_DURATION_MS = "duration_ms"

        fun startOrUpdate(
            context: Context,
            title: String,
            artist: String,
            isPlaying: Boolean,
            positionMs: Long,
            durationMs: Long
        ) {
            val intent = Intent(context, YouTubeBackgroundService::class.java).apply {
                action = ACTION_UPDATE_STATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_ARTIST, artist)
                putExtra(EXTRA_PLAYING, isPlaying)
                putExtra(EXTRA_POSITION_MS, positionMs)
                putExtra(EXTRA_DURATION_MS, durationMs)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Could not start YouTubeBackgroundService: ${err.message}")
            }
        }

        fun stop(context: Context) {
            runCatching {
                context.stopService(Intent(context, YouTubeBackgroundService::class.java))
            }
        }
    }
}
