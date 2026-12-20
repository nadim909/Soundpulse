package com.example.media

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.RecognizerIntent
import android.util.Log

sealed interface GoogleSongSearchLaunchResult {
    data object LaunchedSongSearch : GoogleSongSearchLaunchResult
    data object LaunchedVoiceFallback : GoogleSongSearchLaunchResult
    data class Unavailable(val reason: String) : GoogleSongSearchLaunchResult
}

object GoogleSongSearchHelper {

    private const val TAG = "GoogleSongSearch"
    const val GOOGLE_SEARCH_PACKAGE = "com.google.android.googlequicksearchbox"
    const val ACTION_GOOGLE_MUSIC_SEARCH = "com.google.android.googlequicksearchbox.MUSIC_SEARCH"

    fun launchGoogleSongSearch(context: Context): GoogleSongSearchLaunchResult {
        val candidates = listOf(
            // 1. Direct Google App Song Search / Hum-to-Search
            Intent(ACTION_GOOGLE_MUSIC_SEARCH).apply {
                setPackage(GOOGLE_SEARCH_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            // 2. Any installed handler supporting Google MUSIC_SEARCH action
            Intent(ACTION_GOOGLE_MUSIC_SEARCH).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (intent in candidates) {
            try {
                if (intent.resolveActivity(context.packageManager) != null) {
                    context.startActivity(intent)
                    return GoogleSongSearchLaunchResult.LaunchedSongSearch
                }
            } catch (e: SecurityException) {
                Log.w(TAG, "SecurityException launching MUSIC_SEARCH", e)
            } catch (e: ActivityNotFoundException) {
                Log.w(TAG, "ActivityNotFoundException launching MUSIC_SEARCH", e)
            } catch (e: Exception) {
                Log.w(TAG, "Unexpected error launching MUSIC_SEARCH", e)
            }
        }

        // Try direct startActivity even if resolveActivity was filtered
        try {
            val directIntent = Intent(ACTION_GOOGLE_MUSIC_SEARCH).apply {
                setPackage(GOOGLE_SEARCH_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(directIntent)
            return GoogleSongSearchLaunchResult.LaunchedSongSearch
        } catch (e: Exception) {
            Log.w(TAG, "Direct MUSIC_SEARCH launch unavailable on this Google App version", e)
        }

        // 3. Fallback: Google Voice / Web Search ("What's this song?")
        val voiceFallbacks = listOf(
            Intent(RecognizerIntent.ACTION_WEB_SEARCH).apply {
                setPackage(GOOGLE_SEARCH_PACKAGE)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_WEB_SEARCH)
                putExtra(RecognizerIntent.EXTRA_PROMPT, "Tap the song icon or say \"What's this song?\"")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
            Intent(Intent.ACTION_VOICE_COMMAND).apply {
                setPackage(GOOGLE_SEARCH_PACKAGE)
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
        )

        for (fallback in voiceFallbacks) {
            try {
                context.startActivity(fallback)
                return GoogleSongSearchLaunchResult.LaunchedVoiceFallback
            } catch (e: Exception) {
                Log.w(TAG, "Fallback voice search launch failed", e)
            }
        }

        return GoogleSongSearchLaunchResult.Unavailable(
            "Google App Song Search is unavailable on this device. Install or update the Google app, or try searching lyrics below."
        )
    }

    fun buildGoogleVoiceQueryIntent(prompt: String): Intent {
        return Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_PROMPT, prompt)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
    }
}
