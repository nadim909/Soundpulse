package com.example.data.local

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppLanguage
import com.example.model.DownloadQuality
import com.example.model.EqualizerPreset
import com.example.model.EqualizerState
import com.example.model.StreamQuality
import com.example.model.UserProfile
import com.example.model.YouTubePlaylistSummary
import com.example.ui.theme.AppThemeStyle
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject

private val Context.audioPrefsDataStore by preferencesDataStore(name = "soundpulse_prefs")

class AudioPreferencesDataStore(context: Context) {
    private val appContext = context.applicationContext

    private object Keys {
        val OFFLINE_MODE = booleanPreferencesKey("offline_only_mode")
        val DARK_THEME = booleanPreferencesKey("dark_theme_enabled")
        val WIFI_QUALITY = stringPreferencesKey("wifi_quality")
        val CELLULAR_QUALITY = stringPreferencesKey("cellular_quality")
        val DOWNLOAD_QUALITY = stringPreferencesKey("download_quality")
        val DOWNLOAD_WIFI_ONLY = booleanPreferencesKey("download_wifi_only")
        val EQ_PRESET = stringPreferencesKey("equalizer_preset")
        val EQ_ENABLED = booleanPreferencesKey("equalizer_enabled")
        val EQ_BANDS_CSV = stringPreferencesKey("equalizer_bands_csv")
        val EQ_BASS_BOOST = intPreferencesKey("equalizer_bass_boost")
        val EQ_VIRTUALIZER = intPreferencesKey("equalizer_virtualizer")
        val GAPLESS_PLAYBACK = booleanPreferencesKey("gapless_playback")
        val INSTALL_ID = stringPreferencesKey("install_uuid")
        val INSTALL_REGISTERED = booleanPreferencesKey("install_registered")
        val DEVELOPER_MODE_UNLOCKED = booleanPreferencesKey("developer_mode_unlocked")
        val OWNER_UNLOCKED = booleanPreferencesKey("owner_passcode_unlocked")
        val LAST_NOTIFIED_RELEASE_CODE = longPreferencesKey("last_notified_release_code")
        val BACKGROUND_PLAY_ENABLED = booleanPreferencesKey("background_play_enabled")
        val APP_THEME_STYLE = stringPreferencesKey("app_theme_style")
        val PLAYBACK_SPEED = floatPreferencesKey("playback_speed")
        val CROSSFADE_SEC = intPreferencesKey("crossfade_sec")
        val APP_LANGUAGE = stringPreferencesKey("app_language")
        val PLAYER_GLOW_ENABLED = booleanPreferencesKey("player_glow_enabled")
        val LAST_MANUAL_THEME = stringPreferencesKey("last_manual_theme")
        val HIDDEN_TRACK_IDS = stringSetPreferencesKey("hidden_track_ids")
        val SAVED_YT_PLAYLISTS_JSON = stringPreferencesKey("saved_yt_playlists_json")
    }

    val installIdFlow: Flow<String?> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.INSTALL_ID]
    }

    val developerModeUnlocked: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.DEVELOPER_MODE_UNLOCKED] ?: false
    }

    val ownerUnlocked: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.OWNER_UNLOCKED] ?: false
    }

    val backgroundPlayEnabled: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.BACKGROUND_PLAY_ENABLED] ?: true
    }

    val playbackSpeed: Flow<Float> = appContext.audioPrefsDataStore.data.map { prefs ->
        (prefs[Keys.PLAYBACK_SPEED] ?: 1.0f).coerceIn(0.5f, 2.0f)
    }

    val crossfadeSec: Flow<Int> = appContext.audioPrefsDataStore.data.map { prefs ->
        (prefs[Keys.CROSSFADE_SEC] ?: 0).coerceIn(0, 12)
    }

    val appLanguage: Flow<AppLanguage> = appContext.audioPrefsDataStore.data.map { prefs ->
        val raw = prefs[Keys.APP_LANGUAGE]
        AppLanguage.entries.firstOrNull { it.name == raw } ?: AppLanguage.ENGLISH
    }

    val offlineOnlyMode: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.OFFLINE_MODE] ?: false
    }

    val playerGlowEnabled: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.PLAYER_GLOW_ENABLED] ?: true
    }

    val hiddenTrackIds: Flow<Set<String>> = appContext.audioPrefsDataStore.data.map { prefs ->
        prefs[Keys.HIDDEN_TRACK_IDS] ?: emptySet()
    }

    val savedYouTubePlaylists: Flow<List<YouTubePlaylistSummary>> =
        appContext.audioPrefsDataStore.data.map { prefs ->
            decodeYouTubePlaylists(prefs[Keys.SAVED_YT_PLAYLISTS_JSON].orEmpty())
        }

    val darkThemeEnabled: Flow<Boolean> = appContext.audioPrefsDataStore.data.map { prefs ->
        val rawStyle = prefs[Keys.APP_THEME_STYLE]
        val resolved = AppThemeStyle.fromRaw(rawStyle, darkFallback = prefs[Keys.DARK_THEME] ?: true)
        if (resolved == AppThemeStyle.AUTO_ARTWORK || rawStyle.isNullOrBlank()) {
            prefs[Keys.DARK_THEME] ?: true
        } else {
            resolved.isDark
        }
    }

    val appThemeStyle: Flow<AppThemeStyle> = appContext.audioPrefsDataStore.data.map { prefs ->
        val darkFallback = prefs[Keys.DARK_THEME] ?: true
        AppThemeStyle.fromRaw(prefs[Keys.APP_THEME_STYLE], darkFallback = darkFallback)
    }

    val equalizerState: Flow<EqualizerState> = appContext.audioPrefsDataStore.data.map { prefs ->
        val preset = EqualizerPreset.fromRaw(prefs[Keys.EQ_PRESET])
        val enabled = prefs[Keys.EQ_ENABLED] ?: true
        val parsedBands = prefs[Keys.EQ_BANDS_CSV]
            ?.split(",")
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?.takeIf { it.size == 5 }
            ?: preset.bandOffsetsMb
        val bassBoost = prefs[Keys.EQ_BASS_BOOST] ?: preset.bassBoostStrength
        val virtualizer = prefs[Keys.EQ_VIRTUALIZER] ?: preset.virtualizerStrength
        EqualizerState(
            enabled = enabled,
            preset = preset,
            bandLevelsMb = parsedBands,
            bassBoostStrength = bassBoost.coerceIn(0, 1000),
            virtualizerStrength = virtualizer.coerceIn(0, 1000)
        )
    }

    val guestProfile: Flow<UserProfile> = appContext.audioPrefsDataStore.data.map { prefs ->
        UserProfile(
            id = "guest",
            userId = "guest",
            displayName = "Local Listener",
            email = null,
            photoUrl = null,
            streamingQualityWifi = prefs[Keys.WIFI_QUALITY] ?: StreamQuality.HIFI.name,
            streamingQualityCellular = prefs[Keys.CELLULAR_QUALITY] ?: StreamQuality.NORMAL.name,
            downloadQuality = prefs[Keys.DOWNLOAD_QUALITY] ?: DownloadQuality.HIGH.name,
            downloadOverWifiOnly = prefs[Keys.DOWNLOAD_WIFI_ONLY] ?: true,
            equalizerPreset = prefs[Keys.EQ_PRESET] ?: EqualizerPreset.STUDIO_HIFI.name,
            gaplessPlayback = prefs[Keys.GAPLESS_PLAYBACK] ?: true,
            darkThemeEnabled = prefs[Keys.DARK_THEME] ?: true
        )
    }

    suspend fun getOrCreateInstallId(): String {
        var resolved = ""
        appContext.audioPrefsDataStore.edit { prefs ->
            val existing = prefs[Keys.INSTALL_ID]
            if (!existing.isNullOrBlank()) {
                resolved = existing
            } else {
                val created = "sp_${java.util.UUID.randomUUID().toString().replace("-", "")}"
                prefs[Keys.INSTALL_ID] = created
                resolved = created
            }
        }
        return resolved
    }

    suspend fun isInstallRegistered(): Boolean {
        var registered = false
        appContext.audioPrefsDataStore.edit { prefs ->
            registered = prefs[Keys.INSTALL_REGISTERED] ?: false
        }
        return registered
    }

    suspend fun markInstallRegistered() {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.INSTALL_REGISTERED] = true
        }
    }

    suspend fun setDeveloperModeUnlocked(unlocked: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.DEVELOPER_MODE_UNLOCKED] = unlocked
            if (!unlocked) {
                prefs[Keys.OWNER_UNLOCKED] = false
            }
        }
    }

    suspend fun setOwnerUnlocked(unlocked: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.OWNER_UNLOCKED] = unlocked
            if (unlocked) {
                prefs[Keys.DEVELOPER_MODE_UNLOCKED] = true
            }
        }
    }

    suspend fun getLastNotifiedReleaseCode(): Long {
        var code = 0L
        appContext.audioPrefsDataStore.edit { prefs ->
            code = prefs[Keys.LAST_NOTIFIED_RELEASE_CODE] ?: 0L
        }
        return code
    }

    suspend fun markReleaseNotified(versionCode: Long) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.LAST_NOTIFIED_RELEASE_CODE] = versionCode
        }
    }

    suspend fun setOfflineOnlyMode(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.OFFLINE_MODE] = enabled
        }
    }

    suspend fun setPlayerGlowEnabled(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.PLAYER_GLOW_ENABLED] = enabled
        }
    }

    suspend fun hideTrackId(trackId: String) {
        appContext.audioPrefsDataStore.edit { prefs ->
            val current = prefs[Keys.HIDDEN_TRACK_IDS] ?: emptySet()
            prefs[Keys.HIDDEN_TRACK_IDS] = current + trackId
        }
    }

    suspend fun restoreHiddenTracks() {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs.remove(Keys.HIDDEN_TRACK_IDS)
        }
    }

    suspend fun setDarkThemeEnabled(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.DARK_THEME] = enabled
            val current = AppThemeStyle.fromRaw(prefs[Keys.APP_THEME_STYLE], darkFallback = enabled)
            if (current != AppThemeStyle.AUTO_ARTWORK && current.isDark != enabled) {
                val fallback = if (enabled) AppThemeStyle.CRIMSON_PULSE else AppThemeStyle.FROST_GLASS
                prefs[Keys.APP_THEME_STYLE] = fallback.name
                prefs[Keys.LAST_MANUAL_THEME] = fallback.name
            }
        }
    }

    suspend fun setAppThemeStyle(style: AppThemeStyle) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_THEME_STYLE] = style.name
            if (style != AppThemeStyle.AUTO_ARTWORK) {
                prefs[Keys.DARK_THEME] = style.isDark
                prefs[Keys.LAST_MANUAL_THEME] = style.name
            }
        }
    }

    suspend fun setAutoArtworkThemeEnabled(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            if (enabled) {
                val current = AppThemeStyle.fromRaw(
                    prefs[Keys.APP_THEME_STYLE],
                    darkFallback = prefs[Keys.DARK_THEME] ?: true
                )
                if (current != AppThemeStyle.AUTO_ARTWORK) {
                    prefs[Keys.LAST_MANUAL_THEME] = current.name
                }
                prefs[Keys.APP_THEME_STYLE] = AppThemeStyle.AUTO_ARTWORK.name
            } else {
                val darkPref = prefs[Keys.DARK_THEME] ?: true
                val restored = AppThemeStyle.fromRaw(prefs[Keys.LAST_MANUAL_THEME], darkFallback = darkPref)
                    .takeIf { it != AppThemeStyle.AUTO_ARTWORK }
                    ?: if (darkPref) AppThemeStyle.CRIMSON_PULSE else AppThemeStyle.FROST_GLASS
                prefs[Keys.APP_THEME_STYLE] = restored.name
                prefs[Keys.DARK_THEME] = restored.isDark
            }
        }
    }

    suspend fun setBackgroundPlayEnabled(enabled: Boolean) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.BACKGROUND_PLAY_ENABLED] = enabled
        }
    }

    suspend fun setPlaybackSpeed(speed: Float) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.PLAYBACK_SPEED] = speed.coerceIn(0.5f, 2.0f)
        }
    }

    suspend fun setCrossfadeSec(seconds: Int) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.CROSSFADE_SEC] = seconds.coerceIn(0, 12)
        }
    }

    suspend fun setAppLanguage(language: AppLanguage) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.APP_LANGUAGE] = language.name
        }
    }

    suspend fun saveEqualizerState(state: EqualizerState) {
        appContext.audioPrefsDataStore.edit { prefs ->
            prefs[Keys.EQ_ENABLED] = state.enabled
            prefs[Keys.EQ_PRESET] = state.preset.name
            prefs[Keys.EQ_BANDS_CSV] = state.bandLevelsMb.joinToString(",")
            prefs[Keys.EQ_BASS_BOOST] = state.bassBoostStrength.coerceIn(0, 1000)
            prefs[Keys.EQ_VIRTUALIZER] = state.virtualizerStrength.coerceIn(0, 1000)
        }
    }

    suspend fun updateGuestAudioSettings(
        wifiQuality: StreamQuality? = null,
        cellularQuality: StreamQuality? = null,
        downloadQuality: DownloadQuality? = null,
        downloadOverWifiOnly: Boolean? = null,
        equalizerPreset: EqualizerPreset? = null,
        gaplessPlayback: Boolean? = null,
        darkThemeEnabled: Boolean? = null
    ) {
        appContext.audioPrefsDataStore.edit { prefs ->
            wifiQuality?.let { prefs[Keys.WIFI_QUALITY] = it.name }
            cellularQuality?.let { prefs[Keys.CELLULAR_QUALITY] = it.name }
            downloadQuality?.let { prefs[Keys.DOWNLOAD_QUALITY] = it.name }
            downloadOverWifiOnly?.let { prefs[Keys.DOWNLOAD_WIFI_ONLY] = it }
            equalizerPreset?.let { preset ->
                prefs[Keys.EQ_PRESET] = preset.name
                if (preset != EqualizerPreset.CUSTOM) {
                    prefs[Keys.EQ_BANDS_CSV] = preset.bandOffsetsMb.joinToString(",")
                    prefs[Keys.EQ_BASS_BOOST] = preset.bassBoostStrength
                    prefs[Keys.EQ_VIRTUALIZER] = preset.virtualizerStrength
                }
            }
            gaplessPlayback?.let { prefs[Keys.GAPLESS_PLAYBACK] = it }
            darkThemeEnabled?.let { prefs[Keys.DARK_THEME] = it }
        }
    }

    suspend fun saveYouTubePlaylist(playlist: YouTubePlaylistSummary) {
        appContext.audioPrefsDataStore.edit { prefs ->
            val current = decodeYouTubePlaylists(prefs[Keys.SAVED_YT_PLAYLISTS_JSON].orEmpty())
            val updated = listOf(playlist) + current.filterNot { it.playlistId == playlist.playlistId }
            prefs[Keys.SAVED_YT_PLAYLISTS_JSON] = encodeYouTubePlaylists(updated.take(60))
        }
    }

    suspend fun removeYouTubePlaylist(playlistId: String) {
        appContext.audioPrefsDataStore.edit { prefs ->
            val current = decodeYouTubePlaylists(prefs[Keys.SAVED_YT_PLAYLISTS_JSON].orEmpty())
            val updated = current.filterNot { it.playlistId == playlistId }
            prefs[Keys.SAVED_YT_PLAYLISTS_JSON] = encodeYouTubePlaylists(updated)
        }
    }

    private fun encodeYouTubePlaylists(list: List<YouTubePlaylistSummary>): String {
        val arr = JSONArray()
        for (item in list) {
            arr.put(
                JSONObject().apply {
                    put("playlistId", item.playlistId)
                    put("title", item.title)
                    put("channelTitle", item.channelTitle)
                    put("thumbnailUrl", item.thumbnailUrl)
                    put("itemCount", item.itemCount)
                }
            )
        }
        return arr.toString()
    }

    private fun decodeYouTubePlaylists(raw: String): List<YouTubePlaylistSummary> {
        if (raw.isBlank()) return emptyList()
        return runCatching {
            val arr = JSONArray(raw)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val id = obj.optString("playlistId").trim()
                    if (id.isEmpty()) continue
                    add(
                        YouTubePlaylistSummary(
                            playlistId = id,
                            title = obj.optString("title").ifBlank { "YouTube Playlist" },
                            channelTitle = obj.optString("channelTitle").ifBlank { "YouTube" },
                            thumbnailUrl = obj.optString("thumbnailUrl"),
                            itemCount = obj.optInt("itemCount", 0)
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }
}
