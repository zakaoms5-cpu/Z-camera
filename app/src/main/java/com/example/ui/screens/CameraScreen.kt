package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.camera.view.PreviewView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AutoMode
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.ErrorOutline
import androidx.compose.material.icons.outlined.MicOff
import androidx.compose.material.icons.outlined.PanoramaHorizontal
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.ContextCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.CameraMode
import com.example.ui.components.CameraPermissionGate
import com.example.ui.components.CameraSwitchButton
import com.example.ui.components.DocumentBoundsOverlay
import com.example.ui.components.FilterStrip
import com.example.ui.components.FocusPeakingOverlay
import com.example.ui.components.FocusReticleOverlay
import com.example.ui.components.GalleryThumbnailButton
import com.example.ui.components.GridOverlay
import com.example.ui.components.HorizonLevelOverlay
import com.example.ui.components.LiveHistogramView
import com.example.ui.components.ModeCarousel
import com.example.ui.components.QrResultCard
import com.example.ui.components.RecordingTimerBadge
import com.example.ui.components.TopQuickBar
import com.example.ui.components.VideoPauseButton
import com.example.ui.components.ZShutterButton
import com.example.ui.components.ZoomPillRow
import com.example.ui.theme.FocusAmber
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.RecordRed
import com.example.ui.theme.ViewfinderPillBg
import com.example.ui.theme.ZBlue
import com.example.ui.viewmodel.CameraViewModel

@Composable
fun CameraScreen(
    viewModel: CameraViewModel,
    onOpenGallery: () -> Unit,
    onOpenSettings: () -> Unit
) {
    val context = LocalContext.current
    val view = LocalView.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val settings by viewModel.settings.collectAsStateWithLifecycle()
    val zoomRatio by viewModel.engine.zoomRatio.collectAsStateWithLifecycle()
    val zoomRange by viewModel.engine.zoomRange.collectAsStateWithLifecycle()
    val telemetry by viewModel.engine.liveTelemetry.collectAsStateWithLifecycle()
    val histogram by viewModel.engine.histogram.collectAsStateWithLifecycle()
    val peakingBitmap by viewModel.engine.focusPeakingBitmap.collectAsStateWithLifecycle()
    val qrResult by viewModel.engine.qrResult.collectAsStateWithLifecycle()
    val docBounds by viewModel.engine.documentBounds.collectAsStateWithLifecycle()
    val extStatus by viewModel.engine.extensionStatus.collectAsStateWithLifecycle()
    val cameraError by viewModel.engine.cameraError.collectAsStateWithLifecycle()
    val isCameraReady by viewModel.engine.isCameraReady.collectAsStateWithLifecycle()
    val rollDegrees by viewModel.horizonSensor.rollDegrees.collectAsStateWithLifecycle()

    var hasCameraPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED)
    }
    var hasAudioPermission by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED)
    }

    val cameraPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        hasCameraPermission = grants[Manifest.permission.CAMERA] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
        hasAudioPermission = grants[Manifest.permission.RECORD_AUDIO] == true ||
            ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
    }

    LaunchedEffect(Unit) {
        if (!hasCameraPermission) {
            cameraPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
        }
    }

    // Re-check permissions on resume & manage horizon sensor lifecycle
    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_RESUME -> {
                    hasCameraPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.CAMERA) == PackageManager.PERMISSION_GRANTED
                    hasAudioPermission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                    viewModel.horizonSensor.start()
                    viewModel.refreshLastThumbnail()
                }
                Lifecycle.Event.ON_PAUSE -> {
                    viewModel.horizonSensor.stop()
                }
                else -> Unit
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            viewModel.horizonSensor.stop()
        }
    }

    if (!hasCameraPermission) {
        CameraPermissionGate(
            onRequestPermission = {
                cameraPermissionLauncher.launch(arrayOf(Manifest.permission.CAMERA, Manifest.permission.RECORD_AUDIO))
            },
            onOpenSettings = {
                val intent = Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS).apply {
                    data = Uri.fromParts("package", context.packageName, null)
                }
                runCatching { context.startActivity(intent) }
            }
        )
        return
    }

    var previewViewRef by remember { mutableStateOf<PreviewView?>(null) }
    var previewSize by remember { mutableStateOf(IntSize.Zero) }
    var switchIconRotation by remember { mutableFloatStateOf(0f) }

    LaunchedEffect(previewViewRef, hasCameraPermission) {
        previewViewRef?.let { pv ->
            viewModel.bindCamera(lifecycleOwner, pv)
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
    ) {
        // FULL-BLEED CAMERA PREVIEW
        Column(modifier = Modifier.fillMaxSize()) {
            // Top safe bar
            TopQuickBar(
                flashMode = uiState.flashMode,
                timerOption = settings.timerOption,
                aspectRatio = uiState.aspectRatio,
                hdrEnabled = uiState.hdrEnabled,
                showFilterStrip = uiState.showFilterStrip,
                isProMode = uiState.mode == CameraMode.PRO,
                isRecording = uiState.isRecording,
                onSettingsClick = onOpenSettings,
                onFlashClick = { viewModel.cycleFlash() },
                onTimerClick = { viewModel.cycleTimer() },
                onAspectClick = { viewModel.cycleAspectRatio(lifecycleOwner, previewViewRef) },
                onHdrClick = { viewModel.toggleHdr(lifecycleOwner, previewViewRef) },
                onFilterClick = { viewModel.toggleFilterStrip() },
                modifier = Modifier.windowInsetsPadding(WindowInsets.statusBars)
            )

            // Viewfinder area
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .padding(horizontal = 4.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .background(Color(0xFF0A0D12))
                    .onSizeChanged { previewSize = it }
                    .pointerInput(Unit) {
                        detectTapGestures { offset ->
                            viewModel.onTapFocus(offset.x, offset.y, previewSize.width, previewSize.height)
                        }
                    }
                    .pointerInput(zoomRange) {
                        detectTransformGestures { _, _, zoom, _ ->
                            if (zoom != 1f) {
                                viewModel.engine.setZoomRatio(zoomRatio * zoom)
                            }
                        }
                    }
            ) {
                AndroidView(
                    factory = { ctx ->
                        PreviewView(ctx).apply {
                            implementationMode = PreviewView.ImplementationMode.COMPATIBLE
                            scaleType = PreviewView.ScaleType.FILL_CENTER
                            previewViewRef = this
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )

                // Focus Peaking overlay (Pro Mode)
                if (uiState.mode == CameraMode.PRO && settings.proShowFocusPeaking) {
                    FocusPeakingOverlay(bitmap = peakingBitmap)
                }

                // Grid overlay
                if (uiState.mode != CameraMode.QR_SCANNER) {
                    GridOverlay(gridMode = settings.gridMode)
                }

                // Document scanner quad
                if (uiState.mode == CameraMode.DOCUMENT) {
                    DocumentBoundsOverlay(bounds = docBounds)
                }

                // Horizon level
                if (settings.showHorizonLevel && uiState.mode != CameraMode.QR_SCANNER) {
                    HorizonLevelOverlay(
                        rollDegrees = rollDegrees,
                        modifier = Modifier.align(Alignment.Center)
                    )
                }

                // Tap-to-focus reticle
                FocusReticleOverlay(focusPoint = uiState.focusPoint)

                // Shutter flash animation
                if (uiState.shutterFlashPulse) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.White.copy(alpha = 0.55f))
                    )
                }

                // Preview initializing or error state
                if (!isCameraReady && cameraError == null) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            CircularProgressIndicator(color = ZBlue, modifier = Modifier.size(30.dp), strokeWidth = 2.5.dp)
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.status_preview_starting),
                                color = Color.White.copy(alpha = 0.8f),
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }
                cameraError?.let { err ->
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color(0xDD080B10)).padding(24.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Outlined.ErrorOutline, null, tint = RecordRed, modifier = Modifier.size(40.dp))
                            Spacer(Modifier.height(10.dp))
                            Text(
                                text = stringResource(R.string.error_camera_unavailable),
                                color = Color.White,
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.titleSmall
                            )
                            Spacer(Modifier.height(4.dp))
                            Text(
                                text = err,
                                color = Color.White.copy(alpha = 0.6f),
                                textAlign = TextAlign.Center,
                                style = MaterialTheme.typography.bodySmall
                            )
                        }
                    }
                }

                // Top status badges inside viewfinder
                Column(
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .fillMaxWidth()
                        .padding(top = 10.dp, start = 10.dp, end = 10.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (uiState.isRecording) {
                        RecordingTimerBadge(
                            durationMs = uiState.recordingDurationMs,
                            isPaused = uiState.isRecordingPaused
                        )
                        if (!hasAudioPermission || !settings.recordAudio) {
                            StatusPill(text = stringResource(R.string.video_audio_off), color = FocusAmber)
                        }
                    }

                    if (uiState.isTimelapseRunning) {
                        StatusPill(
                            text = stringResource(R.string.video_timelapse_frames, uiState.timelapseFrameCount),
                            color = RecordRed
                        )
                    }

                    if (uiState.mode == CameraMode.SLOW_MOTION) {
                        val hasHwSlowMo = viewModel.activeCameraCapability()?.highSpeedFpsRanges?.isNotEmpty() == true
                        StatusPill(
                            text = stringResource(if (hasHwSlowMo) R.string.video_slowmo_hw else R.string.video_slowmo_fallback),
                            color = if (hasHwSlowMo) ZBlue else FocusAmber
                        )
                    }

                    if (uiState.mode == CameraMode.MACRO) {
                        val isRealMacro = (viewModel.activeCameraCapability()?.minFocusDistance ?: 0f) > 5f
                        StatusPill(
                            text = stringResource(if (isRealMacro) R.string.macro_hint else R.string.macro_fallback),
                            color = if (isRealMacro) ZBlue else FocusAmber
                        )
                    }

                    extStatus?.let { status ->
                        val isHw = status.startsWith("HW_")
                        val name = status.removePrefix("HW_").removePrefix("FB_")
                        StatusPill(
                            text = if (isHw) stringResource(R.string.extension_active, name)
                            else stringResource(R.string.extension_fallback),
                            color = if (isHw) ZBlue else Color.White.copy(alpha = 0.72f)
                        )
                    }

                    if (uiState.mode == CameraMode.PRO) {
                        ProTelemetryBar(
                            telemetry = telemetry,
                            settings = settings,
                            capability = viewModel.activeCameraCapability(),
                            onToggleHistogram = { viewModel.toggleProHistogram() },
                            onTogglePeaking = { viewModel.toggleProPeaking() },
                            onToggleRaw = { viewModel.toggleProRaw() }
                        )
                    }

                    if (uiState.mode == CameraMode.DOCUMENT) {
                        StatusPill(
                            text = stringResource(if (docBounds != null) R.string.doc_detected else R.string.doc_searching),
                            color = if (docBounds != null) ZBlue else Color.White.copy(alpha = 0.85f)
                        )
                    }

                    if (uiState.mode == CameraMode.QR_SCANNER && qrResult == null) {
                        StatusPill(text = stringResource(R.string.qr_searching), color = Color.White.copy(alpha = 0.85f))
                    }

                    if (uiState.mode == CameraMode.PANORAMA) {
                        StatusPill(
                            text = if (uiState.panoramaFrameCount == 0) stringResource(R.string.panorama_hint)
                            else stringResource(R.string.panorama_frames, uiState.panoramaFrameCount, 6),
                            color = if (uiState.panoramaFrameCount > 0) ZBlue else Color.White.copy(alpha = 0.85f)
                        )
                    }

                    if (uiState.burstCount > 0) {
                        StatusPill(text = stringResource(R.string.video_burst_count, uiState.burstCount), color = FocusAmber)
                    }
                }

                // Live Histogram inside Pro Mode corner
                if (uiState.mode == CameraMode.PRO && settings.proShowHistogram) {
                    LiveHistogramView(
                        bins = histogram,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(top = 60.dp, end = 12.dp)
                    )
                }

                // Timer big countdown
                if (uiState.timerCountdown > 0) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Text(
                            text = "${uiState.timerCountdown}",
                            color = Color.White,
                            fontSize = 96.sp,
                            fontWeight = FontWeight.Bold,
                            fontFamily = JetBrainsMonoFontFamily
                        )
                    }
                }

                // Merging / Encoding / Stitching progress overlay
                if (uiState.isMergingVideo || uiState.isStitchingPanorama || uiState.isEncodingTimelapse) {
                    Box(
                        modifier = Modifier.fillMaxSize().background(Color.Black.copy(alpha = 0.6f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Surface(
                            shape = RoundedCornerShape(18.dp),
                            color = ViewfinderPillBg,
                            border = BorderStroke(1.dp, ZBlue.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 20.dp, vertical = 14.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(color = ZBlue, modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Text(
                                    text = stringResource(
                                        when {
                                            uiState.isStitchingPanorama -> R.string.panorama_stitching
                                            uiState.isEncodingTimelapse -> R.string.video_timelapse_encoding
                                            else -> R.string.video_merging_segments
                                        }
                                    ),
                                    color = Color.White,
                                    style = MaterialTheme.typography.labelLarge
                                )
                            }
                        }
                    }
                }

                // Toast feedback pill
                androidx.compose.animation.AnimatedVisibility(
                    visible = uiState.toastMessageRes != null,
                    enter = fadeIn(),
                    exit = fadeOut(),
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 124.dp)
                ) {
                    uiState.toastMessageRes?.let { res ->
                        val msg = if (uiState.toastArg != null) stringResource(res, uiState.toastArg!!) else stringResource(res)
                        Surface(
                            shape = RoundedCornerShape(20.dp),
                            color = Color(0xEE101724),
                            border = BorderStroke(0.8.dp, ZBlue.copy(alpha = 0.5f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.CheckCircle, null, tint = ZBlue, modifier = Modifier.size(16.dp))
                                Text(msg, color = Color.White, style = MaterialTheme.typography.labelLarge)
                            }
                        }
                    }
                }

                // Bottom inside viewfinder: Filter strip, QR Card, Panorama Save button, Pro Control Deck, or Zoom Pills
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(bottom = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnimatedVisibility(visible = uiState.showFilterStrip && !uiState.isRecording) {
                        FilterStrip(
                            selectedFilter = uiState.activeFilter,
                            onSelectFilter = { viewModel.setFilter(it) }
                        )
                    }

                    qrResult?.let { qr ->
                        QrResultCard(
                            result = qr,
                            onCopy = {
                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                cm.setPrimaryClip(ClipData.newPlainText("QR", qr.rawValue))
                                viewModel.showToast(R.string.qr_copied)
                            },
                            onOpenUrl = if (qr.isUrl) {
                                {
                                    runCatching {
                                        context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(qr.rawValue)))
                                    }
                                }
                            } else null,
                            onDismiss = { viewModel.engine.clearQrResult() }
                        )
                    }

                    if (uiState.mode == CameraMode.PANORAMA && uiState.panoramaFrameCount >= 2) {
                        Button(
                            onClick = { viewModel.finishPanorama() },
                            colors = ButtonDefaults.buttonColors(containerColor = ZBlue),
                            shape = RoundedCornerShape(18.dp)
                        ) {
                            Icon(Icons.Outlined.PanoramaHorizontal, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(stringResource(R.string.panorama_finish))
                        }
                    }

                    if (uiState.mode == CameraMode.PRO) {
                        ProControlDeck(
                            proState = uiState.proState,
                            selectedParam = uiState.selectedProParam,
                            capability = viewModel.activeCameraCapability(),
                            onSelectParam = { viewModel.setSelectedProParam(it) },
                            onIsoChange = { viewModel.updateProIso(it) },
                            onShutterChange = { viewModel.updateProShutter(it) },
                            onFocusChange = { viewModel.updateProFocus(it) },
                            onWhiteBalanceChange = { viewModel.updateProWhiteBalance(it) },
                            onEvChange = { viewModel.updateEv(it) },
                            onResetAuto = { viewModel.resetProToAuto() }
                        )
                    } else if (uiState.mode != CameraMode.QR_SCANNER) {
                        ZoomPillRow(
                            currentZoom = zoomRatio,
                            zoomRange = zoomRange,
                            onSelectZoom = { viewModel.engine.setZoomRatio(it) }
                        )
                    }
                }
            }

            // Bottom Control Dock (safe above navigation bar)
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color.Black)
                    .windowInsetsPadding(WindowInsets.navigationBars)
                    .padding(top = 6.dp, bottom = 10.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ModeCarousel(
                    selectedMode = uiState.mode,
                    enabled = !uiState.isRecording && !uiState.isTimelapseRunning,
                    onSelectMode = { viewModel.setMode(it, lifecycleOwner, previewViewRef) }
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 28.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (uiState.isRecording) {
                        VideoPauseButton(
                            isPaused = uiState.isRecordingPaused,
                            onClick = { viewModel.togglePauseVideo() }
                        )
                    } else {
                        GalleryThumbnailButton(
                            lastUri = uiState.lastCapturedUri,
                            onClick = onOpenGallery
                        )
                    }

                    ZShutterButton(
                        mode = uiState.mode,
                        isRecording = uiState.isRecording,
                        isTimelapseRunning = uiState.isTimelapseRunning,
                        isCapturing = uiState.isCapturing,
                        onClick = {
                            if (uiState.mode.isVideo && !hasAudioPermission && settings.recordAudio && !uiState.isRecording) {
                                cameraPermissionLauncher.launch(arrayOf(Manifest.permission.RECORD_AUDIO))
                            }
                            viewModel.onShutterPressed(view, hasAudioPermission)
                        }
                    )

                    CameraSwitchButton(
                        rotationDegrees = switchIconRotation,
                        isRecording = uiState.isRecording,
                        onClick = {
                            switchIconRotation += 180f
                            viewModel.switchCamera(lifecycleOwner, previewViewRef)
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun StatusPill(text: String, color: Color) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = ViewfinderPillBg,
        border = BorderStroke(0.8.dp, color.copy(alpha = 0.5f))
    ) {
        Text(
            text = text,
            color = color,
            fontSize = 11.sp,
            fontWeight = FontWeight.SemiBold,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
        )
    }
}
