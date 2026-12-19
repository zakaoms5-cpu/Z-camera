package com.example.data.model

import androidx.annotation.StringRes
import com.example.R

enum class CameraMode(@StringRes val labelRes: Int, val isVideo: Boolean = false) {
    PORTRAIT(R.string.mode_portrait),
    PHOTO(R.string.mode_photo),
    VIDEO(R.string.mode_video, isVideo = true),
    PRO(R.string.mode_pro),
    NIGHT(R.string.mode_night),
    PANORAMA(R.string.mode_panorama),
    SLOW_MOTION(R.string.mode_slow_motion, isVideo = true),
    TIMELAPSE(R.string.mode_timelapse, isVideo = true),
    MACRO(R.string.mode_macro),
    DOCUMENT(R.string.mode_document),
    QR_SCANNER(R.string.mode_qr);

    companion object {
        val primaryOrder = listOf(
            NIGHT,
            PORTRAIT,
            PHOTO,
            VIDEO,
            PRO,
            PANORAMA,
            SLOW_MOTION,
            TIMELAPSE,
            MACRO,
            DOCUMENT,
            QR_SCANNER
        )
    }
}

enum class ThemeMode {
    SYSTEM, LIGHT, DARK
}

enum class AppLanguage(val code: String) {
    ENGLISH("en"),
    ARABIC("ar")
}

enum class FlashMode(@StringRes val labelRes: Int) {
    OFF(R.string.flash_off),
    AUTO(R.string.flash_auto),
    ON(R.string.flash_on),
    TORCH(R.string.flash_torch)
}

enum class TimerOption(val seconds: Int, @StringRes val labelRes: Int) {
    OFF(0, R.string.timer_off),
    THREE(3, R.string.timer_3s),
    FIVE(5, R.string.timer_5s),
    TEN(10, R.string.timer_10s)
}

enum class AspectRatioOption(val label: String, val ratioValue: Float) {
    RATIO_4_3("4:3", 4f / 3f),
    RATIO_16_9("16:9", 16f / 9f),
    RATIO_1_1("1:1", 1f),
    FULL("FULL", 0f)
}

enum class GridMode(@StringRes val labelRes: Int) {
    NONE(R.string.grid_off),
    RULE_OF_THIRDS(R.string.grid_thirds),
    GOLDEN_RATIO(R.string.grid_golden),
    SQUARE(R.string.grid_square)
}

enum class JpegQualityOption(val quality: Int, @StringRes val labelRes: Int) {
    HIGH(95, R.string.quality_high),
    BALANCED(85, R.string.quality_balanced),
    COMPACT(72, R.string.quality_compact)
}

enum class VideoQualityOption(val label: String) {
    FHD_1080P("1080p"),
    HD_720P("720p"),
    UHD_4K("4K"),
    SD_480P("480p")
}

enum class VideoFpsOption(val fps: Int, val label: String) {
    FPS_30(30, "30 FPS"),
    FPS_60(60, "60 FPS")
}

enum class CameraFilter(
    @StringRes val labelRes: Int,
    val matrix: FloatArray?
) {
    NONE(R.string.filter_none, null),
    VIVID(
        R.string.filter_vivid,
        floatArrayOf(
            1.22f, -0.08f, -0.04f, 0f, 4f,
            -0.06f, 1.22f, -0.04f, 0f, 4f,
            -0.06f, -0.08f, 1.26f, 0f, 6f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    MONO(
        R.string.filter_mono,
        floatArrayOf(
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0.33f, 0.59f, 0.11f, 0f, 0f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    WARM(
        R.string.filter_warm,
        floatArrayOf(
            1.12f, 0.04f, 0f, 0f, 12f,
            0.02f, 1.04f, 0f, 0f, 5f,
            0f, 0f, 0.88f, 0f, -8f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    COOL(
        R.string.filter_cool,
        floatArrayOf(
            0.92f, 0f, 0f, 0f, -6f,
            0f, 1.02f, 0.04f, 0f, 2f,
            0.04f, 0.08f, 1.16f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    CINEMATIC(
        R.string.filter_cinematic,
        floatArrayOf(
            1.10f, 0.02f, -0.05f, 0f, -6f,
            -0.02f, 1.02f, 0.02f, 0f, -4f,
            -0.04f, 0.04f, 1.08f, 0f, 10f,
            0f, 0f, 0f, 1f, 0f
        )
    ),
    FILM(
        R.string.filter_film,
        floatArrayOf(
            1.04f, 0.06f, 0.02f, 0f, 10f,
            0.02f, 1.00f, 0.04f, 0f, 8f,
            0.02f, 0.04f, 0.90f, 0f, 12f,
            0f, 0f, 0f, 1f, 0f
        )
    )
}

enum class WhiteBalanceMode(val awbCode: Int, @StringRes val labelRes: Int) {
    AUTO(1, R.string.pro_wb_auto),
    DAYLIGHT(5, R.string.pro_wb_daylight),
    CLOUDY(6, R.string.pro_wb_cloudy),
    TUNGSTEN(2, R.string.pro_wb_tungsten),
    FLUORESCENT(3, R.string.pro_wb_fluorescent),
    SHADE(8, R.string.pro_wb_shade)
}

enum class ProParameter {
    NONE, ISO, SHUTTER, EV, FOCUS, WB
}

enum class FeatureStatus {
    IMPLEMENTED,
    VERIFIED,
    UNSUPPORTED,
    FALLBACK
}

data class UserSettings(
    val themeMode: ThemeMode = ThemeMode.DARK,
    val language: AppLanguage = AppLanguage.ENGLISH,
    val jpegQuality: JpegQualityOption = JpegQualityOption.HIGH,
    val selectedPhotoResolution: String = "",
    val timerOption: TimerOption = TimerOption.OFF,
    val gridMode: GridMode = GridMode.RULE_OF_THIRDS,
    val showHorizonLevel: Boolean = true,
    val mirrorFrontCamera: Boolean = true,
    val hapticFeedback: Boolean = true,
    val geotagEnabled: Boolean = false,
    val videoQuality: VideoQualityOption = VideoQualityOption.FHD_1080P,
    val videoFps: VideoFpsOption = VideoFpsOption.FPS_30,
    val videoStabilization: Boolean = true,
    val recordAudio: Boolean = true,
    val timelapseIntervalSeconds: Int = 2,
    val proShowHistogram: Boolean = true,
    val proShowFocusPeaking: Boolean = false,
    val proCaptureRaw: Boolean = false,
    val favoriteUris: Set<String> = emptySet()
)

data class ManualProState(
    val isIsoManual: Boolean = false,
    val isoValue: Int = 100,
    val isShutterManual: Boolean = false,
    val shutterTimeNs: Long = 16_666_666L, // 1/60s
    val isFocusManual: Boolean = false,
    val focusDistance: Float = 0f,
    val whiteBalance: WhiteBalanceMode = WhiteBalanceMode.AUTO,
    val evIndex: Int = 0
)

data class ProShutterPreset(val label: String, val nanos: Long)

val STANDARD_SHUTTER_PRESETS = listOf(
    ProShutterPreset("1/4000", 250_000L),
    ProShutterPreset("1/2000", 500_000L),
    ProShutterPreset("1/1000", 1_000_000L),
    ProShutterPreset("1/500", 2_000_000L),
    ProShutterPreset("1/250", 4_000_000L),
    ProShutterPreset("1/125", 8_000_000L),
    ProShutterPreset("1/60", 16_666_666L),
    ProShutterPreset("1/30", 33_333_333L),
    ProShutterPreset("1/15", 66_666_666L),
    ProShutterPreset("1/8", 125_000_000L),
    ProShutterPreset("1/4", 250_000_000L),
    ProShutterPreset("1/2", 500_000_000L),
    ProShutterPreset("1\"", 1_000_000_000L),
    ProShutterPreset("2\"", 2_000_000_000L),
    ProShutterPreset("4\"", 4_000_000_000L),
    ProShutterPreset("8\"", 8_000_000_000L)
)
