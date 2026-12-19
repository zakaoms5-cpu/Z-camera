package com.example.data.repository

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.model.AppLanguage
import com.example.data.model.GridMode
import com.example.data.model.JpegQualityOption
import com.example.data.model.ThemeMode
import com.example.data.model.TimerOption
import com.example.data.model.UserSettings
import com.example.data.model.VideoFpsOption
import com.example.data.model.VideoQualityOption
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private val Context.zCameraDataStore: DataStore<Preferences> by preferencesDataStore(name = "z_camera_settings")

class SettingsRepository(private val context: Context) {

    private object Keys {
        val THEME_MODE = stringPreferencesKey("theme_mode")
        val LANGUAGE = stringPreferencesKey("language")
        val JPEG_QUALITY = stringPreferencesKey("jpeg_quality")
        val PHOTO_RESOLUTION = stringPreferencesKey("photo_resolution")
        val TIMER_OPTION = stringPreferencesKey("timer_option")
        val GRID_MODE = stringPreferencesKey("grid_mode")
        val SHOW_HORIZON = booleanPreferencesKey("show_horizon")
        val MIRROR_FRONT = booleanPreferencesKey("mirror_front")
        val HAPTIC_FEEDBACK = booleanPreferencesKey("haptic_feedback")
        val GEOTAG_ENABLED = booleanPreferencesKey("geotag_enabled")
        val VIDEO_QUALITY = stringPreferencesKey("video_quality")
        val VIDEO_FPS = stringPreferencesKey("video_fps")
        val VIDEO_STAB = booleanPreferencesKey("video_stab")
        val RECORD_AUDIO = booleanPreferencesKey("record_audio")
        val TIMELAPSE_INTERVAL = intPreferencesKey("timelapse_interval")
        val PRO_HISTOGRAM = booleanPreferencesKey("pro_histogram")
        val PRO_PEAKING = booleanPreferencesKey("pro_peaking")
        val PRO_RAW = booleanPreferencesKey("pro_raw")
        val FAVORITE_URIS = stringSetPreferencesKey("favorite_uris")
    }

    val settingsFlow: Flow<UserSettings> = context.zCameraDataStore.data.map { prefs ->
        UserSettings(
            themeMode = runCatching { ThemeMode.valueOf(prefs[Keys.THEME_MODE] ?: "") }.getOrDefault(ThemeMode.DARK),
            language = runCatching { AppLanguage.valueOf(prefs[Keys.LANGUAGE] ?: "") }.getOrDefault(AppLanguage.ENGLISH),
            jpegQuality = runCatching { JpegQualityOption.valueOf(prefs[Keys.JPEG_QUALITY] ?: "") }.getOrDefault(JpegQualityOption.HIGH),
            selectedPhotoResolution = prefs[Keys.PHOTO_RESOLUTION] ?: "",
            timerOption = runCatching { TimerOption.valueOf(prefs[Keys.TIMER_OPTION] ?: "") }.getOrDefault(TimerOption.OFF),
            gridMode = runCatching { GridMode.valueOf(prefs[Keys.GRID_MODE] ?: "") }.getOrDefault(GridMode.RULE_OF_THIRDS),
            showHorizonLevel = prefs[Keys.SHOW_HORIZON] ?: true,
            mirrorFrontCamera = prefs[Keys.MIRROR_FRONT] ?: true,
            hapticFeedback = prefs[Keys.HAPTIC_FEEDBACK] ?: true,
            geotagEnabled = prefs[Keys.GEOTAG_ENABLED] ?: false,
            videoQuality = runCatching { VideoQualityOption.valueOf(prefs[Keys.VIDEO_QUALITY] ?: "") }.getOrDefault(VideoQualityOption.FHD_1080P),
            videoFps = runCatching { VideoFpsOption.valueOf(prefs[Keys.VIDEO_FPS] ?: "") }.getOrDefault(VideoFpsOption.FPS_30),
            videoStabilization = prefs[Keys.VIDEO_STAB] ?: true,
            recordAudio = prefs[Keys.RECORD_AUDIO] ?: true,
            timelapseIntervalSeconds = prefs[Keys.TIMELAPSE_INTERVAL] ?: 2,
            proShowHistogram = prefs[Keys.PRO_HISTOGRAM] ?: true,
            proShowFocusPeaking = prefs[Keys.PRO_PEAKING] ?: false,
            proCaptureRaw = prefs[Keys.PRO_RAW] ?: false,
            favoriteUris = prefs[Keys.FAVORITE_URIS] ?: emptySet()
        )
    }

    suspend fun setThemeMode(mode: ThemeMode) = edit { it[Keys.THEME_MODE] = mode.name }
    suspend fun setLanguage(lang: AppLanguage) = edit { it[Keys.LANGUAGE] = lang.name }
    suspend fun setJpegQuality(q: JpegQualityOption) = edit { it[Keys.JPEG_QUALITY] = q.name }
    suspend fun setPhotoResolution(res: String) = edit { it[Keys.PHOTO_RESOLUTION] = res }
    suspend fun setTimerOption(t: TimerOption) = edit { it[Keys.TIMER_OPTION] = t.name }
    suspend fun setGridMode(g: GridMode) = edit { it[Keys.GRID_MODE] = g.name }
    suspend fun setShowHorizon(show: Boolean) = edit { it[Keys.SHOW_HORIZON] = show }
    suspend fun setMirrorFront(mirror: Boolean) = edit { it[Keys.MIRROR_FRONT] = mirror }
    suspend fun setHapticFeedback(enabled: Boolean) = edit { it[Keys.HAPTIC_FEEDBACK] = enabled }
    suspend fun setGeotagEnabled(enabled: Boolean) = edit { it[Keys.GEOTAG_ENABLED] = enabled }
    suspend fun setVideoQuality(q: VideoQualityOption) = edit { it[Keys.VIDEO_QUALITY] = q.name }
    suspend fun setVideoFps(f: VideoFpsOption) = edit { it[Keys.VIDEO_FPS] = f.name }
    suspend fun setVideoStabilization(enabled: Boolean) = edit { it[Keys.VIDEO_STAB] = enabled }
    suspend fun setRecordAudio(enabled: Boolean) = edit { it[Keys.RECORD_AUDIO] = enabled }
    suspend fun setTimelapseInterval(seconds: Int) = edit { it[Keys.TIMELAPSE_INTERVAL] = seconds.coerceIn(1, 30) }
    suspend fun setProHistogram(enabled: Boolean) = edit { it[Keys.PRO_HISTOGRAM] = enabled }
    suspend fun setProPeaking(enabled: Boolean) = edit { it[Keys.PRO_PEAKING] = enabled }
    suspend fun setProRaw(enabled: Boolean) = edit { it[Keys.PRO_RAW] = enabled }

    suspend fun toggleFavorite(uriString: String) {
        context.zCameraDataStore.edit { prefs ->
            val current = prefs[Keys.FAVORITE_URIS]?.toMutableSet() ?: mutableSetOf()
            if (!current.add(uriString)) {
                current.remove(uriString)
            }
            prefs[Keys.FAVORITE_URIS] = current
        }
    }

    private suspend fun edit(block: (androidx.datastore.preferences.core.MutablePreferences) -> Unit) {
        context.zCameraDataStore.edit { block(it) }
    }
}
