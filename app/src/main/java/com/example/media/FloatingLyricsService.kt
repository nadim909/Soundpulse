package com.example.media

import android.annotation.SuppressLint
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.IBinder
import android.provider.Settings
import android.text.TextUtils
import android.util.Log
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import androidx.core.app.ServiceCompat
import androidx.core.content.ContextCompat
import com.example.MainActivity
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs

sealed interface FloatingLyricsCommand {
    data object TogglePlayPause : FloatingLyricsCommand
}

object FloatingLyricsBridge {
    private val _isRunning = MutableStateFlow(false)
    val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

    private val _commands = MutableSharedFlow<FloatingLyricsCommand>(extraBufferCapacity = 8)
    val commands: SharedFlow<FloatingLyricsCommand> = _commands.asSharedFlow()

    internal fun setRunning(running: Boolean) {
        _isRunning.value = running
    }

    internal fun send(command: FloatingLyricsCommand) {
        _commands.tryEmit(command)
    }
}

class FloatingLyricsService : Service() {

    private var windowManager: WindowManager? = null
    private var overlayView: View? = null
    private var layoutParams: WindowManager.LayoutParams? = null
    private var primaryLineView: TextView? = null
    private var secondaryLineView: TextView? = null
    private var playPauseButton: ImageView? = null
    private var accentBarView: View? = null
    private var cardBackground: GradientDrawable? = null

    private var currentTitle: String = "SoundPulse"
    private var currentPrimary: String = "Play a song to show lyrics"
    private var currentSecondary: String = ""
    private var currentIsPlaying: Boolean = false
    private var currentAccentColor: Int = Color.parseColor("#7C6CF6")

    private val prefs by lazy {
        getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(Context.WINDOW_SERVICE) as WindowManager
        createNotificationChannel()
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                stopSelf()
                return START_NOT_STICKY
            }
            ACTION_START, ACTION_UPDATE -> {
                if (!Settings.canDrawOverlays(this)) {
                    startForegroundSafe()
                    ServiceCompat.stopForeground(this, ServiceCompat.STOP_FOREGROUND_REMOVE)
                    stopSelf()
                    return START_NOT_STICKY
                }
                currentTitle = intent.getStringExtra(EXTRA_TITLE).orEmpty().ifBlank { currentTitle }
                currentPrimary = intent.getStringExtra(EXTRA_PRIMARY_LINE).orEmpty().ifBlank { currentTitle }
                currentSecondary = intent.getStringExtra(EXTRA_SECONDARY_LINE).orEmpty()
                currentIsPlaying = intent.getBooleanExtra(EXTRA_IS_PLAYING, currentIsPlaying)
                currentAccentColor = intent.getIntExtra(EXTRA_ACCENT_COLOR, currentAccentColor)

                if (!startForegroundSafe()) {
                    stopSelf()
                    return START_NOT_STICKY
                }
                ensureOverlayAttached()
                updateOverlayContent()
                FloatingLyricsBridge.setRunning(true)
            }
        }
        return START_STICKY
    }

    private fun startForegroundSafe(): Boolean {
        val notification = buildNotification()
        return try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                ServiceCompat.startForeground(
                    this,
                    NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_MEDIA_PLAYBACK
                )
            } else {
                startForeground(NOTIFICATION_ID, notification)
            }
            true
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start floating lyrics foreground service", e)
            false
        }
    }

    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val manager = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            val channel = NotificationChannel(
                CHANNEL_ID,
                "Floating Lyrics Overlay",
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Keeps live synced lyrics floating over other apps"
                setShowBadge(false)
            }
            manager.createNotificationChannel(channel)
        }
    }

    private fun buildNotification(): Notification {
        val openAppIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        val contentPi = PendingIntent.getActivity(
            this,
            0,
            openAppIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val stopIntent = Intent(this, FloatingLyricsService::class.java).apply {
            action = ACTION_STOP
        }
        val stopPi = PendingIntent.getService(
            this,
            1,
            stopIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val builder = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            Notification.Builder(this, CHANNEL_ID)
        } else {
            @Suppress("DEPRECATION")
            Notification.Builder(this)
        }

        val closeAction = Notification.Action.Builder(
            android.R.drawable.ic_menu_close_clear_cancel,
            "Close",
            stopPi
        ).build()

        return builder
            .setSmallIcon(android.R.drawable.ic_media_play)
            .setContentTitle("Floating Lyrics Active")
            .setContentText(currentTitle)
            .setContentIntent(contentPi)
            .setOngoing(true)
            .addAction(closeAction)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun ensureOverlayAttached() {
        if (overlayView != null) return

        val wm = windowManager ?: return
        val density = resources.displayMetrics.density
        fun dp(value: Int): Int = (value * density).toInt()

        val cardBg = GradientDrawable().apply {
            shape = GradientDrawable.RECTANGLE
            cornerRadius = dp(18).toFloat()
            setColor(Color.parseColor("#E6131320"))
            setStroke(dp(1), adjustAlpha(currentAccentColor, 130))
        }
        cardBackground = cardBg

        val root = LinearLayout(this).apply {
            orientation = LinearLayout.HORIZONTAL
            gravity = Gravity.CENTER_VERTICAL
            background = cardBg
            elevation = dp(8).toFloat()
            setPadding(dp(12), dp(9), dp(8), dp(9))
        }

        val accentBar = View(this).apply {
            background = GradientDrawable().apply {
                shape = GradientDrawable.RECTANGLE
                cornerRadius = dp(4).toFloat()
                setColor(currentAccentColor)
            }
        }
        accentBarView = accentBar
        root.addView(
            accentBar,
            LinearLayout.LayoutParams(dp(4), dp(32)).apply {
                marginEnd = dp(10)
            }
        )

        val textColumn = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
        }

        val primaryTv = TextView(this).apply {
            setTextColor(Color.WHITE)
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 14f)
            typeface = Typeface.DEFAULT_BOLD
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
        }
        primaryLineView = primaryTv
        textColumn.addView(
            primaryTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        val secondaryTv = TextView(this).apply {
            setTextColor(lightenColor(currentAccentColor))
            setTextSize(TypedValue.COMPLEX_UNIT_SP, 12f)
            maxLines = 2
            ellipsize = TextUtils.TruncateAt.END
            visibility = View.GONE
            setPadding(0, dp(2), 0, 0)
        }
        secondaryLineView = secondaryTv
        textColumn.addView(
            secondaryTv,
            LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
        )

        root.addView(
            textColumn,
            LinearLayout.LayoutParams(0, LinearLayout.LayoutParams.WRAP_CONTENT, 1f)
        )

        val playPauseBtn = ImageView(this).apply {
            setImageResource(
                if (currentIsPlaying) android.R.drawable.ic_media_pause
                else android.R.drawable.ic_media_play
            )
            setColorFilter(Color.WHITE)
            contentDescription = "Play or pause"
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                FloatingLyricsBridge.send(FloatingLyricsCommand.TogglePlayPause)
            }
        }
        playPauseButton = playPauseBtn
        root.addView(
            playPauseBtn,
            LinearLayout.LayoutParams(dp(38), dp(38)).apply {
                marginStart = dp(4)
            }
        )

        val closeBtn = ImageView(this).apply {
            setImageResource(android.R.drawable.ic_menu_close_clear_cancel)
            setColorFilter(Color.parseColor("#C7C7D8"))
            contentDescription = "Close floating lyrics"
            setPadding(dp(8), dp(8), dp(8), dp(8))
            setOnClickListener {
                stopSelf()
            }
        }
        root.addView(
            closeBtn,
            LinearLayout.LayoutParams(dp(38), dp(38))
        )

        val overlayType = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY
        } else {
            @Suppress("DEPRECATION")
            WindowManager.LayoutParams.TYPE_PHONE
        }

        val screenWidth = resources.displayMetrics.widthPixels
        val cardWidth = (screenWidth - dp(28)).coerceAtLeast(dp(240))
        val savedY = prefs.getInt(KEY_POS_Y, dp(110))

        val params = WindowManager.LayoutParams(
            cardWidth,
            WindowManager.LayoutParams.WRAP_CONTENT,
            overlayType,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.TOP or Gravity.CENTER_HORIZONTAL
            x = prefs.getInt(KEY_POS_X, 0)
            y = savedY
        }

        var startX = 0
        var startY = 0
        var touchStartX = 0f
        var touchStartY = 0f
        var isDragging = false

        val dragListener = View.OnTouchListener { _, event ->
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    startX = params.x
                    startY = params.y
                    touchStartX = event.rawX
                    touchStartY = event.rawY
                    isDragging = false
                    true
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = (event.rawX - touchStartX).toInt()
                    val dy = (event.rawY - touchStartY).toInt()
                    if (abs(dx) > dp(6) || abs(dy) > dp(6)) {
                        isDragging = true
                    }
                    if (isDragging) {
                        val minY = dp(24)
                        val maxY = (resources.displayMetrics.heightPixels - dp(120)).coerceAtLeast(minY)
                        params.x = (startX + dx).coerceIn(-dp(40), dp(40))
                        params.y = (startY + dy).coerceIn(minY, maxY)
                        try {
                            wm.updateViewLayout(root, params)
                        } catch (_: Exception) {
                        }
                    }
                    true
                }
                MotionEvent.ACTION_UP -> {
                    if (isDragging) {
                        prefs.edit()
                            .putInt(KEY_POS_X, params.x)
                            .putInt(KEY_POS_Y, params.y)
                            .apply()
                    } else {
                        val openIntent = Intent(this, MainActivity::class.java).apply {
                            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                                Intent.FLAG_ACTIVITY_CLEAR_TOP
                        }
                        runCatching { startActivity(openIntent) }
                            .onFailure { Log.w(TAG, "Unable to open MainActivity from overlay", it) }
                    }
                    true
                }
                else -> false
            }
        }
        textColumn.setOnTouchListener(dragListener)
        accentBar.setOnTouchListener(dragListener)

        try {
            wm.addView(root, params)
            overlayView = root
            layoutParams = params
        } catch (e: Exception) {
            Log.e(TAG, "Unable to attach floating lyrics window", e)
            stopSelf()
        }
    }

    private fun updateOverlayContent() {
        primaryLineView?.text = currentPrimary
        if (currentSecondary.isNotBlank() && currentSecondary != currentPrimary) {
            secondaryLineView?.text = currentSecondary
            secondaryLineView?.setTextColor(lightenColor(currentAccentColor))
            secondaryLineView?.visibility = View.VISIBLE
        } else {
            secondaryLineView?.visibility = View.GONE
        }
        playPauseButton?.setImageResource(
            if (currentIsPlaying) android.R.drawable.ic_media_pause
            else android.R.drawable.ic_media_play
        )
        cardBackground?.setStroke(
            resources.displayMetrics.density.toInt().coerceAtLeast(1),
            adjustAlpha(currentAccentColor, 140)
        )
        (accentBarView?.background as? GradientDrawable)?.setColor(currentAccentColor)
    }

    private fun adjustAlpha(color: Int, alpha: Int): Int =
        Color.argb(alpha.coerceIn(0, 255), Color.red(color), Color.green(color), Color.blue(color))

    private fun lightenColor(color: Int): Int {
        val factor = 0.38f
        val r = (Color.red(color) + (255 - Color.red(color)) * factor).toInt().coerceIn(0, 255)
        val g = (Color.green(color) + (255 - Color.green(color)) * factor).toInt().coerceIn(0, 255)
        val b = (Color.blue(color) + (255 - Color.blue(color)) * factor).toInt().coerceIn(0, 255)
        return Color.rgb(r, g, b)
    }

    override fun onDestroy() {
        FloatingLyricsBridge.setRunning(false)
        overlayView?.let { view ->
            try {
                windowManager?.removeView(view)
            } catch (_: Exception) {
            }
        }
        overlayView = null
        super.onDestroy()
    }

    override fun onBind(intent: Intent?): IBinder? = null

    companion object {
        private const val TAG = "FloatingLyricsService"
        private const val CHANNEL_ID = "soundpulse_floating_lyrics_channel"
        private const val NOTIFICATION_ID = 4208
        private const val PREFS_NAME = "floating_lyrics_prefs"
        private const val KEY_POS_X = "overlay_pos_x"
        private const val KEY_POS_Y = "overlay_pos_y"

        private const val ACTION_START = "com.example.soundpulse.FLOATING_LYRICS_START"
        private const val ACTION_UPDATE = "com.example.soundpulse.FLOATING_LYRICS_UPDATE"
        private const val ACTION_STOP = "com.example.soundpulse.FLOATING_LYRICS_STOP"

        private const val EXTRA_TITLE = "extra_title"
        private const val EXTRA_PRIMARY_LINE = "extra_primary_line"
        private const val EXTRA_SECONDARY_LINE = "extra_secondary_line"
        private const val EXTRA_IS_PLAYING = "extra_is_playing"
        private const val EXTRA_ACCENT_COLOR = "extra_accent_color"

        fun start(
            context: Context,
            title: String,
            primaryLine: String,
            secondaryLine: String,
            isPlaying: Boolean,
            accentColorArgb: Int
        ) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && !Settings.canDrawOverlays(context)) {
                return
            }
            val intent = Intent(context, FloatingLyricsService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PRIMARY_LINE, primaryLine)
                putExtra(EXTRA_SECONDARY_LINE, secondaryLine)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
            }
            runCatching {
                ContextCompat.startForegroundService(context, intent)
            }.onFailure { err ->
                Log.w(TAG, "Unable to start FloatingLyricsService", err)
                FloatingLyricsBridge.setRunning(false)
            }
        }

        fun update(
            context: Context,
            title: String,
            primaryLine: String,
            secondaryLine: String,
            isPlaying: Boolean,
            accentColorArgb: Int
        ) {
            if (!FloatingLyricsBridge.isRunning.value) return
            val intent = Intent(context, FloatingLyricsService::class.java).apply {
                action = ACTION_UPDATE
                putExtra(EXTRA_TITLE, title)
                putExtra(EXTRA_PRIMARY_LINE, primaryLine)
                putExtra(EXTRA_SECONDARY_LINE, secondaryLine)
                putExtra(EXTRA_IS_PLAYING, isPlaying)
                putExtra(EXTRA_ACCENT_COLOR, accentColorArgb)
            }
            runCatching {
                context.startService(intent)
            }.onFailure { err ->
                Log.w(TAG, "Unable to update FloatingLyricsService", err)
            }
        }

        fun stop(context: Context) {
            FloatingLyricsBridge.setRunning(false)
            val intent = Intent(context, FloatingLyricsService::class.java).apply {
                action = ACTION_STOP
            }
            try {
                context.stopService(intent)
            } catch (_: Exception) {
            }
        }
    }
}
