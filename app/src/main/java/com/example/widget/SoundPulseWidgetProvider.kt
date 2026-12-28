package com.example.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.widget.RemoteViews
import com.example.MainActivity
import com.example.R
import com.example.media.YouTubePlaybackBridge
import com.example.media.YouTubeServiceCommand

class SoundPulseWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        for (appWidgetId in appWidgetIds) {
            appWidgetManager.updateAppWidget(appWidgetId, buildRemoteViews(context))
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        when (intent.action) {
            ACTION_WIDGET_PLAY_PAUSE -> YouTubePlaybackBridge.send(YouTubeServiceCommand.TogglePlayPause)
            ACTION_WIDGET_NEXT -> YouTubePlaybackBridge.send(YouTubeServiceCommand.Next)
            ACTION_WIDGET_PREVIOUS -> YouTubePlaybackBridge.send(YouTubeServiceCommand.Previous)
        }
    }

    companion object {
        private const val PREFS_NAME = "soundpulse_widget_state"
        private const val KEY_TITLE = "title"
        private const val KEY_ARTIST = "artist"
        private const val KEY_PLAYING = "playing"

        const val ACTION_WIDGET_PLAY_PAUSE = "com.example.soundpulse.WIDGET_PLAY_PAUSE"
        const val ACTION_WIDGET_NEXT = "com.example.soundpulse.WIDGET_NEXT"
        const val ACTION_WIDGET_PREVIOUS = "com.example.soundpulse.WIDGET_PREVIOUS"

        fun updateWidgets(
            context: Context,
            title: String?,
            artist: String?,
            isPlaying: Boolean
        ) {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            prefs.edit()
                .putString(KEY_TITLE, title ?: context.getString(R.string.app_name))
                .putString(KEY_ARTIST, artist ?: context.getString(R.string.widget_tap_to_play))
                .putBoolean(KEY_PLAYING, isPlaying)
                .apply()

            runCatching {
                val manager = AppWidgetManager.getInstance(context)
                val component = ComponentName(context, SoundPulseWidgetProvider::class.java)
                val ids = manager.getAppWidgetIds(component)
                if (ids.isNotEmpty()) {
                    val views = buildRemoteViews(context)
                    manager.updateAppWidget(ids, views)
                }
            }
        }

        private fun buildRemoteViews(context: Context): RemoteViews {
            val prefs = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            val title = prefs.getString(KEY_TITLE, null).orEmpty().ifBlank {
                context.getString(R.string.app_name)
            }
            val artist = prefs.getString(KEY_ARTIST, null).orEmpty().ifBlank {
                context.getString(R.string.widget_tap_to_play)
            }
            val isPlaying = prefs.getBoolean(KEY_PLAYING, false)

            val launchIntent = Intent(context, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            }
            val openAppPendingIntent = PendingIntent.getActivity(
                context,
                200,
                launchIntent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )

            return RemoteViews(context.packageName, R.layout.widget_soundpulse_player).apply {
                setTextViewText(R.id.widget_track_title, title)
                setTextViewText(R.id.widget_track_artist, artist)
                setImageViewResource(
                    R.id.widget_btn_play_pause,
                    if (isPlaying) android.R.drawable.ic_media_pause else android.R.drawable.ic_media_play
                )
                setOnClickPendingIntent(R.id.widget_root, openAppPendingIntent)
                setOnClickPendingIntent(R.id.widget_btn_prev, actionPendingIntent(context, 201, ACTION_WIDGET_PREVIOUS))
                setOnClickPendingIntent(R.id.widget_btn_play_pause, actionPendingIntent(context, 202, ACTION_WIDGET_PLAY_PAUSE))
                setOnClickPendingIntent(R.id.widget_btn_next, actionPendingIntent(context, 203, ACTION_WIDGET_NEXT))
            }
        }

        private fun actionPendingIntent(context: Context, requestCode: Int, action: String): PendingIntent {
            val intent = Intent(context, SoundPulseWidgetProvider::class.java).apply {
                this.action = action
            }
            return PendingIntent.getBroadcast(
                context,
                requestCode,
                intent,
                PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
            )
        }
    }
}
