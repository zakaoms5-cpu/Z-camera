package com.example.ui.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import com.example.data.model.ThemeMode

private val ZDarkColorScheme = darkColorScheme(
    primary = ZBlue,
    onPrimary = Color.White,
    primaryContainer = ZBlueContainerDark,
    onPrimaryContainer = ZBlueLight,
    secondary = ZBlueLight,
    onSecondary = DarkBackground,
    secondaryContainer = DarkSurfaceHigh,
    onSecondaryContainer = DarkOnSurface,
    background = DarkBackground,
    onBackground = DarkOnSurface,
    surface = DarkSurface,
    onSurface = DarkOnSurface,
    surfaceVariant = DarkSurfaceElevated,
    onSurfaceVariant = DarkOnSurfaceMuted,
    outline = DarkOutline,
    outlineVariant = Color(0xFF1A2230),
    error = RecordRed,
    onError = Color.White,
    errorContainer = RecordRedContainer,
    onErrorContainer = Color(0xFFFFB3BC)
)

private val ZLightColorScheme = lightColorScheme(
    primary = ZBlueDark,
    onPrimary = Color.White,
    primaryContainer = ZBlueContainerLight,
    onPrimaryContainer = ZBlueDark,
    secondary = ZBlue,
    onSecondary = Color.White,
    secondaryContainer = LightSurfaceHigh,
    onSecondaryContainer = LightOnSurface,
    background = LightBackground,
    onBackground = LightOnSurface,
    surface = LightSurface,
    onSurface = LightOnSurface,
    surfaceVariant = LightSurfaceElevated,
    onSurfaceVariant = LightOnSurfaceMuted,
    outline = LightOutline,
    outlineVariant = Color(0xFFE6ECF4),
    error = Color(0xFFD1293B),
    onError = Color.White,
    errorContainer = Color(0xFFFFE4E7),
    onErrorContainer = Color(0xFF8C1624)
)

@Immutable
data class ZCameraExtraColors(
    val isDark: Boolean,
    val panelBackground: Color,
    val panelElevated: Color,
    val panelBorder: Color,
    val accentBlue: Color,
    val proAccent: Color,
    val mutedText: Color,
    val verifiedGreen: Color,
    val warningAmber: Color,
    val unsupportedRed: Color
)

val LocalZColors = staticCompositionLocalOf {
    ZCameraExtraColors(
        isDark = true,
        panelBackground = DarkSurface,
        panelElevated = DarkSurfaceElevated,
        panelBorder = DarkOutline,
        accentBlue = ZBlue,
        proAccent = FocusAmber,
        mutedText = DarkOnSurfaceMuted,
        verifiedGreen = StatusVerifiedGreen,
        warningAmber = StatusWarningAmber,
        unsupportedRed = StatusUnsupportedRed
    )
}

@Composable
fun ZCameraTheme(
    themeMode: ThemeMode = ThemeMode.SYSTEM,
    isArabic: Boolean = false,
    content: @Composable () -> Unit
) {
    val isDark = when (themeMode) {
        ThemeMode.SYSTEM -> isSystemInDarkTheme()
        ThemeMode.LIGHT -> false
        ThemeMode.DARK -> true
    }

    val colorScheme = if (isDark) ZDarkColorScheme else ZLightColorScheme
    val extras = if (isDark) {
        ZCameraExtraColors(
            isDark = true,
            panelBackground = DarkSurface,
            panelElevated = DarkSurfaceElevated,
            panelBorder = DarkOutline,
            accentBlue = ZBlue,
            proAccent = FocusAmber,
            mutedText = DarkOnSurfaceMuted,
            verifiedGreen = StatusVerifiedGreen,
            warningAmber = StatusWarningAmber,
            unsupportedRed = StatusUnsupportedRed
        )
    } else {
        ZCameraExtraColors(
            isDark = false,
            panelBackground = LightSurface,
            panelElevated = LightSurfaceElevated,
            panelBorder = LightOutline,
            accentBlue = ZBlueDark,
            proAccent = Color(0xFFC27C00),
            mutedText = LightOnSurfaceMuted,
            verifiedGreen = Color(0xFF12945B),
            warningAmber = Color(0xFFB86B00),
            unsupportedRed = Color(0xFFC43140)
        )
    }

    CompositionLocalProvider(LocalZColors provides extras) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = buildZTypography(isArabic),
            shapes = ZShapes,
            content = content
        )
    }
}
