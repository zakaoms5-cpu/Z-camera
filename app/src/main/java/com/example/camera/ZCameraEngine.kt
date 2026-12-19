package com.example.camera

import android.annotation.SuppressLint
import android.content.Context
import android.graphics.Bitmap
import android.hardware.camera2.CameraCaptureSession
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.hardware.camera2.CaptureRequest
import android.hardware.camera2.CaptureResult
import android.hardware.camera2.TotalCaptureResult
import android.net.Uri
import android.util.Range
import androidx.camera.camera2.interop.Camera2CameraControl
import androidx.camera.camera2.interop.Camera2CameraInfo
import androidx.camera.camera2.interop.Camera2Interop
import androidx.camera.camera2.interop.CaptureRequestOptions
import androidx.camera.camera2.interop.ExperimentalCamera2Interop
import androidx.camera.core.AspectRatio
import androidx.camera.core.Camera
import androidx.camera.core.CameraSelector
import androidx.camera.core.FocusMeteringAction
import androidx.camera.core.ImageAnalysis
import androidx.camera.core.ImageCapture
import androidx.camera.core.ImageCaptureException
import androidx.camera.core.ImageProxy
import androidx.camera.core.Preview
import androidx.camera.core.resolutionselector.AspectRatioStrategy
import androidx.camera.core.resolutionselector.ResolutionSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import androidx.camera.video.FallbackStrategy
import androidx.camera.video.FileOutputOptions
import androidx.camera.video.Quality
import androidx.camera.video.QualitySelector
import androidx.camera.video.Recorder
import androidx.camera.video.Recording
import androidx.camera.video.VideoCapture
import androidx.camera.video.VideoRecordEvent
import androidx.camera.view.PreviewView
import androidx.core.content.ContextCompat
import androidx.lifecycle.LifecycleOwner
import com.example.data.model.AspectRatioOption
import com.example.data.model.CameraFilter
import com.example.data.model.CameraMode
import com.example.data.model.FlashMode
import com.example.data.model.LiveTelemetry
import com.example.data.model.ManualProState
import com.example.data.model.NormalizedRect
import com.example.data.model.QrScanResult
import com.example.data.model.UserSettings
import com.example.data.model.VideoQualityOption
import com.example.data.repository.MediaRepository
import com.google.mlkit.vision.barcode.BarcodeScanning
import com.google.mlkit.vision.barcode.common.Barcode
import com.google.mlkit.vision.common.InputImage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.io.File
import java.nio.ByteBuffer
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.suspendCoroutine

@androidx.annotation.OptIn(ExperimentalCamera2Interop::class)
class ZCameraEngine(
    private val context: Context,
    private val mediaRepository: MediaRepository,
    private val scope: CoroutineScope
) {
    private val cameraExecutor = Executors.newSingleThreadExecutor()
    private val barcodeScanner = BarcodeScanning.getClient()

    private var cameraProvider: ProcessCameraProvider? = null
    private var extensionsManager: ExtensionsManager? = null
    private var boundCamera: Camera? = null
    private var imageCapture: ImageCapture? = null
    private var videoCapture: VideoCapture<Recorder>? = null
    private var imageAnalysis: ImageAnalysis? = null
    private var activeRecording: Recording? = null
    private var previewViewRef: PreviewView? = null
    private var currentLifecycleOwner: LifecycleOwner? = null

    private var activeLensFacing: Int = CameraSelector.LENS_FACING_BACK
    private var activeMode: CameraMode = CameraMode.PHOTO
    private var activeSettings: UserSettings = UserSettings()
    private var activeAspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3
    private var activeFlash: FlashMode = FlashMode.OFF
    fun updateSettings(settings: UserSettings) {
        activeSettings = settings
        if (!settings.proShowFocusPeaking) {
            _focusPeakingBitmap.value = null
        }
    }

    private var activeHdrEnabled: Boolean = false
    private var lastFrameAnalysisTime = 0L

    private val _zoomRatio = MutableStateFlow(1f)
    val zoomRatio: StateFlow<Float> = _zoomRatio.asStateFlow()

    private val _zoomRange = MutableStateFlow(1f..4f)
    val zoomRange: StateFlow<ClosedFloatingPointRange<Float>> = _zoomRange.asStateFlow()

    private val _liveTelemetry = MutableStateFlow(LiveTelemetry())
    val liveTelemetry: StateFlow<LiveTelemetry> = _liveTelemetry.asStateFlow()

    private val _histogram = MutableStateFlow(FloatArray(64))
    val histogram: StateFlow<FloatArray> = _histogram.asStateFlow()

    private val _focusPeakingBitmap = MutableStateFlow<Bitmap?>(null)
    val focusPeakingBitmap: StateFlow<Bitmap?> = _focusPeakingBitmap.asStateFlow()

    private val _qrResult = MutableStateFlow<QrScanResult?>(null)
    val qrResult: StateFlow<QrScanResult?> = _qrResult.asStateFlow()

    private val _documentBounds = MutableStateFlow<NormalizedRect?>(null)
    val documentBounds: StateFlow<NormalizedRect?> = _documentBounds.asStateFlow()

    private val _extensionStatus = MutableStateFlow<String?>(null)
    val extensionStatus: StateFlow<String?> = _extensionStatus.asStateFlow()

    private val _cameraError = MutableStateFlow<String?>(null)
    val cameraError: StateFlow<String?> = _cameraError.asStateFlow()

    private val _isCameraReady = MutableStateFlow(false)
    val isCameraReady: StateFlow<Boolean> = _isCameraReady.asStateFlow()

    // Segmented video recording state for live front/rear camera switching
    private val recordingSegments = mutableListOf<File>()
    private var pendingSwitchDuringRecording = false
    private var lastVideoAudioEnabled = true
    private var onVideoEventCallback: ((VideoRecordResult) -> Unit)? = null

    sealed class VideoRecordResult {
        data object Started : VideoRecordResult()
        data object Paused : VideoRecordResult()
        data object Resumed : VideoRecordResult()
        data class Progress(val durationMs: Long) : VideoRecordResult()
        data class Saved(val uri: Uri?, val wasMerged: Boolean) : VideoRecordResult()
        data class Error(val message: String) : VideoRecordResult()
    }

    suspend fun bind(
        lifecycleOwner: LifecycleOwner,
        previewView: PreviewView,
        mode: CameraMode,
        lensFacing: Int,
        aspectRatio: AspectRatioOption,
        flashMode: FlashMode,
        hdrEnabled: Boolean,
        settings: UserSettings,
        proState: ManualProState
    ) {
        currentLifecycleOwner = lifecycleOwner
        previewViewRef = previewView
        activeMode = mode
        activeLensFacing = lensFacing
        activeAspectRatio = aspectRatio
        activeFlash = flashMode
        activeHdrEnabled = hdrEnabled
        activeSettings = settings
        _cameraError.value = null

        try {
            val provider = cameraProvider ?: obtainCameraProvider().also { cameraProvider = it }
            val extMgr = extensionsManager ?: obtainExtensionsManager(provider).also { extensionsManager = it }

            val baseSelector = CameraSelector.Builder()
                .requireLensFacing(lensFacing)
                .build()

            var resolvedSelector = baseSelector
            _extensionStatus.value = null

            // Probe real CameraX Extensions for Night / Portrait / HDR
            val requestedExt = when {
                mode == CameraMode.NIGHT -> ExtensionMode.NIGHT to "Night"
                mode == CameraMode.PORTRAIT -> ExtensionMode.BOKEH to "Portrait"
                hdrEnabled && mode == CameraMode.PHOTO -> ExtensionMode.HDR to "HDR"
                else -> null
            }

            if (requestedExt != null && extMgr != null) {
                val available = runCatching {
                    extMgr.isExtensionAvailable(baseSelector, requestedExt.first)
                }.getOrDefault(false)
                if (available) {
                    resolvedSelector = extMgr.getExtensionEnabledCameraSelector(baseSelector, requestedExt.first)
                    _extensionStatus.value = "HW_${requestedExt.second}"
                } else {
                    _extensionStatus.value = "FB_${requestedExt.second}"
                }
            }

            val ratioStrategy = when (aspectRatio) {
                AspectRatioOption.RATIO_16_9 -> AspectRatioStrategy(
                    AspectRatio.RATIO_16_9,
                    AspectRatioStrategy.FALLBACK_RULE_AUTO
                )
                else -> AspectRatioStrategy(
                    AspectRatio.RATIO_4_3,
                    AspectRatioStrategy.FALLBACK_RULE_AUTO
                )
            }
            val resolutionSelector = ResolutionSelector.Builder()
                .setAspectRatioStrategy(ratioStrategy)
                .build()

            val previewBuilder = Preview.Builder()
                .setResolutionSelector(resolutionSelector)

            // Attach Camera2Interop telemetry listener for live ISO / Shutter / Focus / Aperture readouts
            val previewExtender = Camera2Interop.Extender(previewBuilder)
            previewExtender.setSessionCaptureCallback(object : CameraCaptureSession.CaptureCallback() {
                override fun onCaptureCompleted(
                    session: CameraCaptureSession,
                    request: CaptureRequest,
                    result: TotalCaptureResult
                ) {
                    val iso = result.get(CaptureResult.SENSOR_SENSITIVITY)
                    val exp = result.get(CaptureResult.SENSOR_EXPOSURE_TIME)
                    val ap = result.get(CaptureResult.LENS_APERTURE)
                    val fl = result.get(CaptureResult.LENS_FOCAL_LENGTH)
                    val fd = result.get(CaptureResult.LENS_FOCUS_DISTANCE)
                    _liveTelemetry.value = LiveTelemetry(
                        iso = iso,
                        exposureTimeNs = exp,
                        aperture = ap,
                        focalLengthMm = fl,
                        focusDistance = fd,
                        evCompensation = _liveTelemetry.value.evCompensation
                    )
                }
            })

            if (mode == CameraMode.SLOW_MOTION) {
                // Attempt 60fps high-frame-rate range when supported
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    Range(30, 60)
                )
            } else if (mode.isVideo && settings.videoFps.fps == 60) {
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_AE_TARGET_FPS_RANGE,
                    Range(30, 60)
                )
            }

            if (mode.isVideo && settings.videoStabilization) {
                previewExtender.setCaptureRequestOption(
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE,
                    CaptureRequest.CONTROL_VIDEO_STABILIZATION_MODE_ON
                )
            }

            val preview = previewBuilder.build().also {
                it.surfaceProvider = previewView.surfaceProvider
            }

            val analysis = ImageAnalysis.Builder()
                .setBackpressureStrategy(ImageAnalysis.STRATEGY_KEEP_ONLY_LATEST)
                .build()
                .also { ia ->
                    ia.setAnalyzer(cameraExecutor) { proxy -> analyzeFrame(proxy, activeMode, activeSettings) }
                }
            imageAnalysis = analysis

            provider.unbindAll()

            val camera = if (mode.isVideo && mode != CameraMode.TIMELAPSE) {
                val quality = when (settings.videoQuality) {
                    VideoQualityOption.UHD_4K -> Quality.UHD
                    VideoQualityOption.FHD_1080P -> Quality.FHD
                    VideoQualityOption.HD_720P -> Quality.HD
                    VideoQualityOption.SD_480P -> Quality.SD
                }
                val recorder = Recorder.Builder()
                    .setQualitySelector(
                        QualitySelector.from(quality, FallbackStrategy.higherQualityOrLowerThan(Quality.FHD))
                    )
                    .build()
                val vc = VideoCapture.withOutput(recorder)
                videoCapture = vc
                imageCapture = null
                provider.bindToLifecycle(lifecycleOwner, resolvedSelector, preview, vc, analysis)
            } else {
                val ic = ImageCapture.Builder()
                    .setCaptureMode(
                        if (mode == CameraMode.NIGHT || mode == CameraMode.PRO)
                            ImageCapture.CAPTURE_MODE_MAXIMIZE_QUALITY
                        else ImageCapture.CAPTURE_MODE_MINIMIZE_LATENCY
                    )
                    .setJpegQuality(settings.jpegQuality.quality)
                    .setFlashMode(mapFlashMode(flashMode))
                    .setResolutionSelector(resolutionSelector)
                    .build()
                imageCapture = ic
                videoCapture = null
                provider.bindToLifecycle(lifecycleOwner, resolvedSelector, preview, ic, analysis)
            }

            boundCamera = camera
            _isCameraReady.value = true

            // Observe real zoom range
            camera.cameraInfo.zoomState.value?.let { zs ->
                _zoomRange.value = zs.minZoomRatio..zs.maxZoomRatio
                _zoomRatio.value = zs.zoomRatio
            }
            camera.cameraInfo.zoomState.observe(lifecycleOwner) { zs ->
                _zoomRange.value = zs.minZoomRatio..zs.maxZoomRatio
                _zoomRatio.value = zs.zoomRatio
            }

            // Apply torch if selected
            if (flashMode == FlashMode.TORCH && camera.cameraInfo.hasFlashUnit()) {
                camera.cameraControl.enableTorch(true)
            } else {
                camera.cameraControl.enableTorch(false)
            }

            // Apply Macro gentle framing boost if rear camera selected in macro mode
            if (mode == CameraMode.MACRO) {
                camera.cameraControl.setZoomRatio(1.6f.coerceIn(_zoomRange.value.start, _zoomRange.value.endInclusive))
            }

            // Apply manual Pro parameters via Camera2Interop
            if (mode == CameraMode.PRO) {
                applyProControls(proState)
            } else {
                applyExposureCompensation(proState.evIndex)
            }
        } catch (e: Exception) {
            _isCameraReady.value = false
            _cameraError.value = e.localizedMessage ?: "Camera unavailable"
        }
    }

    private fun analyzeFrame(proxy: ImageProxy, mode: CameraMode, settings: UserSettings) {
        val now = System.currentTimeMillis()
        // Clear unused overlays quickly
        if (mode != CameraMode.PRO || !settings.proShowFocusPeaking) {
            if (_focusPeakingBitmap.value != null) _focusPeakingBitmap.value = null
        }
        if (mode != CameraMode.QR_SCANNER && _qrResult.value != null) {
            _qrResult.value = null
        }
        if (mode != CameraMode.DOCUMENT && _documentBounds.value != null) {
            _documentBounds.value = null
        }

        val intervalMs = when (mode) {
            CameraMode.QR_SCANNER -> 220L
            CameraMode.DOCUMENT -> 260L
            CameraMode.PRO -> 140L
            else -> 320L
        }

        if (now - lastFrameAnalysisTime < intervalMs) {
            proxy.close()
            return
        }
        lastFrameAnalysisTime = now

        try {
            when (mode) {
                CameraMode.PRO -> {
                    if (settings.proShowHistogram) {
                        _histogram.value = ImageProcessingUtils.computeHistogram(proxy)
                    }
                    if (settings.proShowFocusPeaking) {
                        _focusPeakingBitmap.value = ImageProcessingUtils.computeFocusPeakingBitmap(proxy)
                    }
                    proxy.close()
                }
                CameraMode.DOCUMENT -> {
                    _documentBounds.value = ImageProcessingUtils.detectDocumentBounds(proxy)
                    proxy.close()
                }
                CameraMode.QR_SCANNER -> {
                    val mediaImage = proxy.image
                    if (mediaImage != null) {
                        val inputImage = InputImage.fromMediaImage(mediaImage, proxy.imageInfo.rotationDegrees)
                        barcodeScanner.process(inputImage)
                            .addOnSuccessListener { barcodes ->
                                val first = barcodes.firstOrNull()
                                if (first != null && !first.rawValue.isNullOrBlank()) {
                                    val box = first.boundingBox?.let { r ->
                                        val w = proxy.width.toFloat().coerceAtLeast(1f)
                                        val h = proxy.height.toFloat().coerceAtLeast(1f)
                                        NormalizedRect(
                                            left = (r.left / w).coerceIn(0f, 1f),
                                            top = (r.top / h).coerceIn(0f, 1f),
                                            right = (r.right / w).coerceIn(0f, 1f),
                                            bottom = (r.bottom / h).coerceIn(0f, 1f)
                                        )
                                    }
                                    _qrResult.value = QrScanResult(
                                        rawValue = first.rawValue.orEmpty(),
                                        displayValue = first.displayValue ?: first.rawValue.orEmpty(),
                                        isUrl = first.valueType == Barcode.TYPE_URL ||
                                            first.rawValue.orEmpty().startsWith("http", ignoreCase = true),
                                        isWifi = first.valueType == Barcode.TYPE_WIFI,
                                        boundingBoxNormalized = box
                                    )
                                }
                            }
                            .addOnCompleteListener { proxy.close() }
                    } else {
                        proxy.close()
                    }
                }
                else -> {
                    proxy.close()
                }
            }
        } catch (_: Exception) {
            proxy.close()
        }
    }

    fun applyProControls(state: ManualProState) {
        val camera = boundCamera ?: return
        val camera2Control = Camera2CameraControl.from(camera.cameraControl)
        val builder = CaptureRequestOptions.Builder()

        // Determine if hardware really supports MANUAL_SENSOR
        val hasManualSensor = runCatching {
            val info = Camera2CameraInfo.from(camera.cameraInfo)
            val caps = info.getCameraCharacteristic(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES)
            caps?.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR) == true
        }.getOrDefault(false)

        if (hasManualSensor && (state.isIsoManual || state.isShutterManual)) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_OFF)
            if (state.isIsoManual) {
                builder.setCaptureRequestOption(CaptureRequest.SENSOR_SENSITIVITY, state.isoValue)
            }
            if (state.isShutterManual) {
                builder.setCaptureRequestOption(CaptureRequest.SENSOR_EXPOSURE_TIME, state.shutterTimeNs)
            }
        } else {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AE_MODE, CaptureRequest.CONTROL_AE_MODE_ON)
            applyExposureCompensation(state.evIndex)
        }

        if (state.isFocusManual) {
            builder.setCaptureRequestOption(CaptureRequest.CONTROL_AF_MODE, CaptureRequest.CONTROL_AF_MODE_OFF)
            builder.setCaptureRequestOption(CaptureRequest.LENS_FOCUS_DISTANCE, state.focusDistance)
        } else {
            builder.setCaptureRequestOption(
                CaptureRequest.CONTROL_AF_MODE,
                CaptureRequest.CONTROL_AF_MODE_CONTINUOUS_PICTURE
            )
        }

        builder.setCaptureRequestOption(CaptureRequest.CONTROL_AWB_MODE, state.whiteBalance.awbCode)

        runCatching { camera2Control.setCaptureRequestOptions(builder.build()) }
    }

    fun applyExposureCompensation(evIndex: Int) {
        val camera = boundCamera ?: return
        val range = camera.cameraInfo.exposureState.exposureCompensationRange
        val clamped = evIndex.coerceIn(range.lower, range.upper)
        camera.cameraControl.setExposureCompensationIndex(clamped)
        _liveTelemetry.value = _liveTelemetry.value.copy(evCompensation = clamped)
    }

    fun setZoomRatio(ratio: Float) {
        val camera = boundCamera ?: return
        val range = _zoomRange.value
        val clamped = ratio.coerceIn(range.start, range.endInclusive)
        camera.cameraControl.setZoomRatio(clamped)
    }

    fun setFlashMode(mode: FlashMode) {
        activeFlash = mode
        imageCapture?.flashMode = mapFlashMode(mode)
        val camera = boundCamera ?: return
        if (camera.cameraInfo.hasFlashUnit()) {
            camera.cameraControl.enableTorch(mode == FlashMode.TORCH)
        }
    }

    fun focusAt(x: Float, y: Float, viewWidth: Int, viewHeight: Int) {
        val previewView = previewViewRef ?: return
        val camera = boundCamera ?: return
        val factory = previewView.meteringPointFactory
        val point = factory.createPoint(x, y)
        val action = FocusMeteringAction.Builder(point, FocusMeteringAction.FLAG_AF or FocusMeteringAction.FLAG_AE)
            .setAutoCancelDuration(3, TimeUnit.SECONDS)
            .build()
        camera.cameraControl.startFocusAndMetering(action)
    }

    fun capturePhotoBitmap(
        mirrorFront: Boolean,
        onResult: (Bitmap?, String?) -> Unit
    ) {
        val ic = imageCapture ?: run {
            onResult(null, "ImageCapture not ready")
            return
        }
        ic.takePicture(
            cameraExecutor,
            object : ImageCapture.OnImageCapturedCallback() {
                override fun onCaptureSuccess(image: ImageProxy) {
                    try {
                        val buffer: ByteBuffer = image.planes[0].buffer
                        val bytes = ByteArray(buffer.remaining())
                        buffer.get(bytes)
                        val shouldMirror = mirrorFront && activeLensFacing == CameraSelector.LENS_FACING_FRONT
                        val bmp = ImageProcessingUtils.decodeRotatedBitmap(
                            bytes,
                            image.imageInfo.rotationDegrees,
                            shouldMirror
                        )
                        scope.launch(Dispatchers.Main) { onResult(bmp, null) }
                    } catch (e: Exception) {
                        scope.launch(Dispatchers.Main) { onResult(null, e.localizedMessage) }
                    } finally {
                        image.close()
                    }
                }

                override fun onError(exception: ImageCaptureException) {
                    scope.launch(Dispatchers.Main) { onResult(null, exception.localizedMessage) }
                }
            }
        )
    }

    fun saveProcessedPhoto(
        bitmap: Bitmap,
        mode: CameraMode,
        filter: CameraFilter,
        quality: Int,
        docBounds: NormalizedRect?,
        hasHardwareExt: Boolean,
        onDone: (Uri?) -> Unit
    ) {
        scope.launch {
            val processed = when {
                mode == CameraMode.DOCUMENT -> ImageProcessingUtils.enhanceDocumentBitmap(bitmap, docBounds)
                mode == CameraMode.NIGHT && !hasHardwareExt -> ImageProcessingUtils.applyNightBoost(bitmap)
                mode == CameraMode.PORTRAIT && !hasHardwareExt -> ImageProcessingUtils.applyPortraitVignetteFallback(bitmap)
                filter != CameraFilter.NONE -> ImageProcessingUtils.applyFilter(bitmap, filter)
                else -> bitmap
            }
            val finalBmp = if (mode != CameraMode.DOCUMENT && filter != CameraFilter.NONE && processed !== bitmap) {
                ImageProcessingUtils.applyFilter(processed, filter)
            } else processed

            val prefix = when (mode) {
                CameraMode.DOCUMENT -> "ZDOC"
                CameraMode.PORTRAIT -> "ZPORT"
                CameraMode.NIGHT -> "ZNIGHT"
                CameraMode.PRO -> "ZPRO"
                else -> "ZCAM"
            }
            val relPath = if (mode == CameraMode.DOCUMENT) MediaRepository.DOC_RELATIVE_PATH else MediaRepository.PHOTO_RELATIVE_PATH
            val uri = mediaRepository.saveBitmapToMediaStore(finalBmp, quality, prefix, relPath)
            if (finalBmp !== bitmap && finalBmp !== processed) finalBmp.recycle()
            if (processed !== bitmap) processed.recycle()
            onDone(uri)
        }
    }

    @SuppressLint("MissingPermission")
    fun startVideoRecording(
        withAudio: Boolean,
        clearSegments: Boolean = true,
        callback: (VideoRecordResult) -> Unit
    ) {
        val vc = videoCapture ?: run {
            callback(VideoRecordResult.Error("VideoCapture not ready"))
            return
        }
        onVideoEventCallback = callback
        lastVideoAudioEnabled = withAudio
        if (clearSegments) {
            recordingSegments.forEach { runCatching { it.delete() } }
            recordingSegments.clear()
        }

        val segmentFile = File(context.cacheDir, "zcam_seg_${System.currentTimeMillis()}.mp4")
        recordingSegments.add(segmentFile)
        val outputOptions = FileOutputOptions.Builder(segmentFile).build()

        var pending = vc.output.prepareRecording(context, outputOptions)
        if (withAudio) {
            pending = pending.withAudioEnabled()
        }

        activeRecording = pending.start(ContextCompat.getMainExecutor(context)) { event ->
            when (event) {
                is VideoRecordEvent.Start -> callback(VideoRecordResult.Started)
                is VideoRecordEvent.Pause -> callback(VideoRecordResult.Paused)
                is VideoRecordEvent.Resume -> callback(VideoRecordResult.Resumed)
                is VideoRecordEvent.Status -> {
                    callback(VideoRecordResult.Progress(event.recordingStats.recordedDurationNanos / 1_000_000L))
                }
                is VideoRecordEvent.Finalize -> {
                    activeRecording = null
                    if (pendingSwitchDuringRecording) {
                        pendingSwitchDuringRecording = false
                        rebindAndContinueRecording()
                    } else if (!event.hasError()) {
                        finalizeAllSegments(callback)
                    } else {
                        callback(VideoRecordResult.Error(event.cause?.localizedMessage ?: "Recording stopped unexpectedly"))
                    }
                }
            }
        }
    }

    fun switchCameraWhileRecording() {
        val rec = activeRecording ?: return
        pendingSwitchDuringRecording = true
        activeLensFacing = if (activeLensFacing == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        rec.stop()
    }

    private fun rebindAndContinueRecording() {
        val owner = currentLifecycleOwner ?: return
        val pv = previewViewRef ?: return
        val cb = onVideoEventCallback ?: return
        scope.launch(Dispatchers.Main) {
            bind(
                lifecycleOwner = owner,
                previewView = pv,
                mode = activeMode,
                lensFacing = activeLensFacing,
                aspectRatio = activeAspectRatio,
                flashMode = FlashMode.OFF,
                hdrEnabled = false,
                settings = activeSettings,
                proState = ManualProState()
            )
            startVideoRecording(withAudio = lastVideoAudioEnabled, clearSegments = false, callback = cb)
        }
    }

    private fun finalizeAllSegments(callback: (VideoRecordResult) -> Unit) {
        val segmentsSnapshot = recordingSegments.toList()
        val wasMultiSegment = segmentsSnapshot.size > 1
        scope.launch {
            val merged = File(context.cacheDir, "zcam_final_${System.currentTimeMillis()}.mp4")
            val ok = VideoMergeHelper.mergeSegments(segmentsSnapshot, merged)
            val uri = if (ok) mediaRepository.saveVideoFileToMediaStore(merged, if (activeMode == CameraMode.SLOW_MOTION) "ZSLOW" else "ZVID") else null
            segmentsSnapshot.forEach { runCatching { it.delete() } }
            recordingSegments.clear()
            runCatching { merged.delete() }
            callback(VideoRecordResult.Saved(uri, wasMultiSegment))
        }
    }

    fun stopVideoRecording() {
        pendingSwitchDuringRecording = false
        activeRecording?.stop()
        activeRecording = null
    }

    fun pauseVideoRecording() {
        activeRecording?.pause()
    }

    fun resumeVideoRecording() {
        activeRecording?.resume()
    }

    fun clearQrResult() {
        _qrResult.value = null
    }

    fun release() {
        runCatching { activeRecording?.stop() }
        runCatching { cameraProvider?.unbindAll() }
        runCatching { barcodeScanner.close() }
        runCatching { cameraExecutor.shutdown() }
    }

    private fun mapFlashMode(mode: FlashMode): Int = when (mode) {
        FlashMode.ON -> ImageCapture.FLASH_MODE_ON
        FlashMode.AUTO -> ImageCapture.FLASH_MODE_AUTO
        FlashMode.OFF, FlashMode.TORCH -> ImageCapture.FLASH_MODE_OFF
    }

    private suspend fun obtainCameraProvider(): ProcessCameraProvider = suspendCoroutine { cont ->
        val future = ProcessCameraProvider.getInstance(context)
        future.addListener({
            cont.resume(future.get())
        }, ContextCompat.getMainExecutor(context))
    }

    private suspend fun obtainExtensionsManager(provider: ProcessCameraProvider): ExtensionsManager? =
        suspendCoroutine { cont ->
            runCatching {
                val future = ExtensionsManager.getInstanceAsync(context, provider)
                future.addListener({
                    cont.resume(runCatching { future.get() }.getOrNull())
                }, ContextCompat.getMainExecutor(context))
            }.onFailure { cont.resume(null) }
        }
}
