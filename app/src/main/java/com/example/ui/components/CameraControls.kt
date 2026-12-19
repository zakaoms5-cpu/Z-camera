package com.example.ui.components

import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Cameraswitch
import androidx.compose.material.icons.outlined.FlashAuto
import androidx.compose.material.icons.outlined.FlashOff
import androidx.compose.material.icons.outlined.FlashOn
import androidx.compose.material.icons.outlined.FlashlightOn
import androidx.compose.material.icons.outlined.GridOn
import androidx.compose.material.icons.outlined.HdrOn
import androidx.compose.material.icons.outlined.PhotoLibrary
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.rememberAsyncImagePainter
import com.example.R
import com.example.data.model.AspectRatioOption
import com.example.data.model.CameraMode
import com.example.data.model.FlashMode
import com.example.data.model.TimerOption
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.LocalZColors
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ViewfinderPillBg
import com.example.ui.theme.ZBlue

@Composable
fun TopQuickBar(
    flashMode: FlashMode,
    timerOption: TimerOption,
    aspectRatio: AspectRatioOption,
    hdrEnabled: Boolean,
    showFilterStrip: Boolean,
    isProMode: Boolean,
    isRecording: Boolean,
    onSettingsClick: () -> Unit,
    onFlashClick: () -> Unit,
    onTimerClick: () -> Unit,
    onAspectClick: () -> Unit,
    onHdrClick: () -> Unit,
    onFilterClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (!isRecording) {
            IconButton(
                onClick = onSettingsClick,
                modifier = Modifier.testTag("settings_button")
            ) {
                Icon(
                    imageVector = Icons.Outlined.Settings,
                    contentDescription = stringResource(R.string.cd_settings),
                    tint = Color.White,
                    modifier = Modifier.size(23.dp)
                )
            }
        } else {
            Spacer(Modifier.size(48.dp))
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            IconButton(
                onClick = onFlashClick,
                modifier = Modifier.testTag("flash_button")
            ) {
                val (icon, tint) = when (flashMode) {
                    FlashMode.OFF -> Icons.Outlined.FlashOff to Color.White.copy(alpha = 0.85f)
                    FlashMode.AUTO -> Icons.Outlined.FlashAuto to FocusAmber
                    FlashMode.ON -> Icons.Outlined.FlashOn to FocusAmber
                    FlashMode.TORCH -> Icons.Outlined.FlashlightOn to ZBlue
                }
                Icon(
                    imageVector = icon,
                    contentDescription = stringResource(R.string.cd_flash),
                    tint = tint,
                    modifier = Modifier.size(22.dp)
                )
            }

            if (!isRecording) {
                Surface(
                    onClick = onTimerClick,
                    color = if (timerOption != TimerOption.OFF) ZBlue.copy(alpha = 0.25f) else Color.Transparent,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.testTag("timer_button")
                ) {
                    Row(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.Timer,
                            contentDescription = stringResource(R.string.cd_timer),
                            tint = if (timerOption != TimerOption.OFF) FocusAmber else Color.White.copy(alpha = 0.85f),
                            modifier = Modifier.size(20.dp)
                        )
                        if (timerOption != TimerOption.OFF) {
                            Text(
                                text = stringResource(timerOption.labelRes),
                                color = FocusAmber,
                                fontFamily = JetBrainsMonoFontFamily,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }

                Surface(
                    onClick = onAspectClick,
                    color = Color.White.copy(alpha = 0.12f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.testTag("aspect_ratio_button")
                ) {
                    Box(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .padding(horizontal = 8.dp, vertical = 4.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = aspectRatio.label,
                            color = Color.White,
                            fontFamily = JetBrainsMonoFontFamily,
                            fontSize = 11.sp,
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                if (!isProMode) {
                    IconButton(
                        onClick = onHdrClick,
                        modifier = Modifier.testTag("hdr_button")
                    ) {
                        Icon(
                            imageVector = Icons.Outlined.HdrOn,
                            contentDescription = stringResource(R.string.cd_hdr),
                            tint = if (hdrEnabled) ZBlue else Color.White.copy(alpha = 0.65f),
                            modifier = Modifier.size(24.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onFilterClick,
                    modifier = Modifier.testTag("filter_button")
                ) {
                    Icon(
                        imageVector = Icons.Outlined.AutoAwesome,
                        contentDescription = stringResource(R.string.cd_filters),
                        tint = if (showFilterStrip) ZBlue else Color.White.copy(alpha = 0.85f),
                        modifier = Modifier.size(21.dp)
                    )
                }
            }
        }
    }
}

@Composable
fun ZShutterButton(
    mode: CameraMode,
    isRecording: Boolean,
    isTimelapseRunning: Boolean,
    isCapturing: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val activeVideo = mode.isVideo && (isRecording || isTimelapseRunning)
    val outerColor by animateColorAsState(
        targetValue = when {
            activeVideo -> RecordRed
            mode == CameraMode.PRO -> FocusAmber
            mode == CameraMode.NIGHT -> ZBlue
            else -> Color.White
        },
        label = "shutter_outer"
    )
    val innerColor by animateColorAsState(
        targetValue = when {
            mode.isVideo -> RecordRed
            mode == CameraMode.PRO -> Color(0xFFF3F6FB)
            else -> Color.White
        },
        label = "shutter_inner"
    )
    val innerSize by animateDpAsState(
        targetValue = when {
            activeVideo -> 26.dp
            isCapturing -> 50.dp
            else -> 58.dp
        },
        animationSpec = spring(stiffness = 500f, dampingRatio = 0.65f),
        label = "shutter_size"
    )
    val innerRadius by animateDpAsState(
        targetValue = if (activeVideo) 7.dp else 32.dp,
        animationSpec = spring(stiffness = 450f, dampingRatio = 0.7f),
        label = "shutter_radius"
    )
    val pulseScale by animateFloatAsState(
        targetValue = if (isCapturing) 0.93f else 1f,
        animationSpec = spring(stiffness = 600f),
        label = "shutter_scale"
    )

    Box(
        modifier = modifier
            .size(78.dp)
            .scale(pulseScale)
            .clip(CircleShape)
            .border(
                width = 3.5.dp,
                brush = if (mode == CameraMode.PRO) {
                    Brush.sweepGradient(listOf(FocusAmber, ZBlue, FocusAmber))
                } else {
                    Brush.linearGradient(listOf(outerColor, outerColor))
                },
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .testTag("shutter_button"),
        contentAlignment = Alignment.Center
    ) {
        Box(
            modifier = Modifier
                .size(innerSize)
                .clip(RoundedCornerShape(innerRadius))
                .background(innerColor),
            contentAlignment = Alignment.Center
        ) {
            if (activeVideo) {
                Icon(
                    imageVector = Icons.Rounded.Stop,
                    contentDescription = stringResource(R.string.cd_stop_recording),
                    tint = Color.White,
                    modifier = Modifier.size(18.dp)
                )
            } else if (mode == CameraMode.PRO && !isCapturing) {
                Box(
                    modifier = Modifier
                        .size(12.dp)
                        .clip(CircleShape)
                        .background(ZBlue)
                )
            }
        }
    }
}

@Composable
fun GalleryThumbnailButton(
    lastUri: Uri?,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = RoundedCornerShape(14.dp),
        color = Color(0xFF1A202C),
        border = BorderStroke(1.5.dp, Color.White.copy(alpha = 0.35f)),
        modifier = modifier
            .size(52.dp)
            .testTag("gallery_thumbnail_button")
    ) {
        if (lastUri != null) {
            Image(
                painter = rememberAsyncImagePainter(lastUri),
                contentDescription = stringResource(R.string.cd_gallery),
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = Icons.Outlined.PhotoLibrary,
                    contentDescription = stringResource(R.string.cd_gallery),
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(22.dp)
                )
            }
        }
    }
}

@Composable
fun CameraSwitchButton(
    rotationDegrees: Float,
    isRecording: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val animatedRot by animateFloatAsState(
        targetValue = rotationDegrees,
        animationSpec = spring(stiffness = 280f, dampingRatio = 0.72f),
        label = "switch_rot"
    )
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = if (isRecording) ZBlue.copy(alpha = 0.85f) else Color(0x33FFFFFF),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
        modifier = modifier
            .size(52.dp)
            .testTag("switch_camera_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Outlined.Cameraswitch,
                contentDescription = stringResource(R.string.cd_switch_camera),
                tint = Color.White,
                modifier = Modifier
                    .size(24.dp)
                    .rotate(animatedRot)
            )
        }
    }
}

@Composable
fun VideoPauseButton(
    isPaused: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        onClick = onClick,
        shape = CircleShape,
        color = Color(0x33FFFFFF),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.28f)),
        modifier = modifier
            .size(52.dp)
            .testTag("pause_resume_button")
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = if (isPaused) Icons.Rounded.PlayArrow else Icons.Rounded.Pause,
                contentDescription = stringResource(if (isPaused) R.string.cd_resume_recording else R.string.cd_pause_recording),
                tint = Color.White,
                modifier = Modifier.size(26.dp)
            )
        }
    }
}

@Composable
fun ZoomPillRow(
    currentZoom: Float,
    zoomRange: ClosedFloatingPointRange<Float>,
    onSelectZoom: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val stops = buildList {
        if (zoomRange.start < 0.9f) add(zoomRange.start)
        add(1.0f)
        if (zoomRange.endInclusive >= 2.0f) add(2.0f)
        if (zoomRange.endInclusive >= 4.0f) add(4.0f)
    }.distinct()

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = ViewfinderPillBg,
        border = BorderStroke(0.8.dp, Color.White.copy(alpha = 0.16f)),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            stops.forEach { stop ->
                val selected = kotlin.math.abs(currentZoom - stop) < 0.25f ||
                    (stop == stops.last() && currentZoom > stop)
                val label = if (stop == currentZoom && kotlin.math.abs(stop - currentZoom) > 0.05f) {
                    String.format("%.1f×", currentZoom)
                } else if (stop == stop.toInt().toFloat()) {
                    "${stop.toInt()}×"
                } else {
                    String.format("%.1f×", stop)
                }
                Box(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .height(34.dp)
                        .clip(RoundedCornerShape(18.dp))
                        .background(if (selected) Color.White else Color.Transparent)
                        .clickable { onSelectZoom(stop) }
                        .padding(horizontal = 10.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = if (selected && kotlin.math.abs(currentZoom - stop) > 0.1f)
                            String.format("%.1f×", currentZoom) else label,
                        color = if (selected) Color(0xFF0A0F18) else Color.White.copy(alpha = 0.9f),
                        fontFamily = JetBrainsMonoFontFamily,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }
        }
    }
}

@Composable
fun ModeCarousel(
    selectedMode: CameraMode,
    enabled: Boolean,
    onSelectMode: (CameraMode) -> Unit,
    modifier: Modifier = Modifier
) {
    val extras = LocalZColors.current
    val scrollState = rememberScrollState()
    Row(
        modifier = modifier
            .fillMaxWidth()
            .horizontalScroll(scrollState)
            .padding(horizontal = 16.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CameraMode.primaryOrder.forEach { mode ->
            val isSelected = mode == selectedMode
            val accent = if (mode == CameraMode.PRO) extras.proAccent else ZBlue
            Box(
                modifier = Modifier
                    .minimumInteractiveComponentSize()
                    .clip(RoundedCornerShape(18.dp))
                    .background(if (isSelected) accent.copy(alpha = 0.22f) else Color.Transparent)
                    .border(
                        width = if (isSelected) 1.dp else 0.dp,
                        color = if (isSelected) accent.copy(alpha = 0.7f) else Color.Transparent,
                        shape = RoundedCornerShape(18.dp)
                    )
                    .clickable(enabled = enabled) { onSelectMode(mode) }
                    .padding(horizontal = 14.dp, vertical = 8.dp)
                    .testTag("mode_${mode.name.lowercase()}"),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(mode.labelRes),
                    style = MaterialTheme.typography.labelMedium,
                    color = when {
                        isSelected && mode == CameraMode.PRO -> FocusAmber
                        isSelected -> Color.White
                        enabled -> Color.White.copy(alpha = 0.62f)
                        else -> Color.White.copy(alpha = 0.3f)
                    },
                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun RecordingTimerBadge(
    durationMs: Long,
    isPaused: Boolean,
    modifier: Modifier = Modifier
) {
    val totalSec = durationMs / 1000L
    val mins = totalSec / 60L
    val secs = totalSec % 60L
    val text = String.format("%02d:%02d", mins, secs)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = if (isPaused) FocusAmber.copy(alpha = 0.9f) else RecordRed.copy(alpha = 0.92f),
        modifier = modifier
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 5.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .clip(CircleShape)
                    .background(Color.White)
            )
            Text(
                text = if (isPaused) stringResource(R.string.video_paused) else text,
                color = if (isPaused) Color(0xFF10141C) else Color.White,
                fontFamily = JetBrainsMonoFontFamily,
                fontSize = 12.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}
