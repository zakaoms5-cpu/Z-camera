package com.example.ui.viewmodel

import android.app.Application
import android.graphics.Bitmap
import android.net.Uri
import android.view.HapticFeedbackConstants
import android.view.View
import androidx.camera.core.CameraSelector
import androidx.camera.view.PreviewView
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.viewModelScope
import com.example.R
import com.example.camera.HorizonSensorHelper
import com.example.camera.ImageProcessingUtils
import com.example.camera.TimelapseEncoder
import com.example.camera.ZCameraEngine
import com.example.data.model.AspectRatioOption
import com.example.data.model.CameraDeviceCapability
import com.example.data.model.CameraFilter
import com.example.data.model.CameraMode
import com.example.data.model.CapabilityReport
import com.example.data.model.FlashMode
import com.example.data.model.ManualProState
import com.example.data.model.ProParameter
import com.example.data.model.TimerOption
import com.example.data.model.UserSettings
import com.example.data.model.WhiteBalanceMode
import com.example.data.repository.CapabilityRepository
import com.example.data.repository.MediaRepository
import com.example.data.repository.SettingsRepository
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

data class CameraUiState(
    val mode: CameraMode = CameraMode.PHOTO,
    val lensFacing: Int = CameraSelector.LENS_FACING_BACK,
    val aspectRatio: AspectRatioOption = AspectRatioOption.RATIO_4_3,
    val flashMode: FlashMode = FlashMode.OFF,
    val hdrEnabled: Boolean = false,
    val activeFilter: CameraFilter = CameraFilter.NONE,
    val showFilterStrip: Boolean = false,
    val proState: ManualProState = ManualProState(),
    val selectedProParam: ProParameter = ProParameter.NONE,
    val isCapturing: Boolean = false,
    val shutterFlashPulse: Boolean = false,
    val isRecording: Boolean = false,
    val isRecordingPaused: Boolean = false,
    val isSwitchingDuringRecord: Boolean = false,
    val isMergingVideo: Boolean = false,
    val recordingDurationMs: Long = 0L,
    val timerCountdown: Int = 0,
    val panoramaFrameCount: Int = 0,
    val isStitchingPanorama: Boolean = false,
    val isTimelapseRunning: Boolean = false,
    val timelapseFrameCount: Int = 0,
    val isEncodingTimelapse: Boolean = false,
    val lastCapturedUri: Uri? = null,
    val toastMessageRes: Int? = null,
    val toastArg: String? = null,
    val burstCount: Int = 0,
    val focusPoint: Pair<Float, Float>? = null
)

class CameraViewModel(application: Application) : AndroidViewModel(application) {

    val settingsRepository = SettingsRepository(application)
    val mediaRepository = MediaRepository(application)
    private val capabilityRepository = CapabilityRepository(application)
    val horizonSensor = HorizonSensorHelper(application)

    val engine = ZCameraEngine(application, mediaRepository, viewModelScope)

    val settings: StateFlow<UserSettings> = settingsRepository.settingsFlow
        .stateIn(viewModelScope, SharingStarted.Eagerly, UserSettings())

    private val _uiState = MutableStateFlow(CameraUiState())
    val uiState: StateFlow<CameraUiState> = _uiState.asStateFlow()

    private val _capabilityReport = MutableStateFlow<CapabilityReport?>(null)
    val capabilityReport: StateFlow<CapabilityReport?> = _capabilityReport.asStateFlow()

    private val panoramaFrames = mutableListOf<Bitmap>()
    private val timelapseFrames = mutableListOf<Bitmap>()
    private var timerJob: Job? = null
    private var timelapseJob: Job? = null
    private var focusClearJob: Job? = null
    private var toastClearJob: Job? = null

    init {
        viewModelScope.launch {
            _capabilityReport.value = capabilityRepository.detectCapabilities()
            refreshLastThumbnail()
        }
    }

    fun refreshLastThumbnail() {
        viewModelScope.launch {
            val latest = mediaRepository.loadZCameraMedia(settings.value.favoriteUris).firstOrNull()
            _uiState.value = _uiState.value.copy(lastCapturedUri = latest?.uri)
        }
    }

    fun activeCameraCapability(): CameraDeviceCapability? {
        val report = _capabilityReport.value ?: return null
        return if (_uiState.value.lensFacing == CameraSelector.LENS_FACING_BACK) report.backCamera else report.frontCamera
    }

    fun bindCamera(lifecycleOwner: LifecycleOwner, previewView: PreviewView) {
        val s = _uiState.value
        viewModelScope.launch {
            engine.bind(
                lifecycleOwner = lifecycleOwner,
                previewView = previewView,
                mode = s.mode,
                lensFacing = s.lensFacing,
                aspectRatio = s.aspectRatio,
                flashMode = s.flashMode,
                hdrEnabled = s.hdrEnabled,
                settings = settings.value,
                proState = s.proState
            )
        }
    }

    fun setMode(mode: CameraMode, lifecycleOwner: LifecycleOwner?, previewView: PreviewView?) {
        if (_uiState.value.isRecording || _uiState.value.isTimelapseRunning) return
        if (_uiState.value.mode == mode) return
        panoramaFrames.forEach { it.recycle() }
        panoramaFrames.clear()
        _uiState.value = _uiState.value.copy(
            mode = mode,
            selectedProParam = ProParameter.NONE,
            panoramaFrameCount = 0,
            showFilterStrip = false
        )
        if (lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun switchCamera(lifecycleOwner: LifecycleOwner?, previewView: PreviewView?) {
        if (_uiState.value.isRecording) {
            _uiState.value = _uiState.value.copy(isSwitchingDuringRecord = true)
            engine.switchCameraWhileRecording()
            val newFacing = if (_uiState.value.lensFacing == CameraSelector.LENS_FACING_BACK)
                CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
            _uiState.value = _uiState.value.copy(lensFacing = newFacing, isSwitchingDuringRecord = false)
            return
        }
        val newFacing = if (_uiState.value.lensFacing == CameraSelector.LENS_FACING_BACK)
            CameraSelector.LENS_FACING_FRONT else CameraSelector.LENS_FACING_BACK
        _uiState.value = _uiState.value.copy(lensFacing = newFacing)
        if (lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun cycleFlash() {
        val order = listOf(FlashMode.OFF, FlashMode.AUTO, FlashMode.ON, FlashMode.TORCH)
        val next = order[(order.indexOf(_uiState.value.flashMode) + 1) % order.size]
        _uiState.value = _uiState.value.copy(flashMode = next)
        engine.setFlashMode(next)
    }

    fun cycleAspectRatio(lifecycleOwner: LifecycleOwner?, previewView: PreviewView?) {
        val all = AspectRatioOption.entries
        val next = all[(all.indexOf(_uiState.value.aspectRatio) + 1) % all.size]
        _uiState.value = _uiState.value.copy(aspectRatio = next)
        if (lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun cycleTimer() {
        viewModelScope.launch {
            val all = TimerOption.entries
            val next = all[(all.indexOf(settings.value.timerOption) + 1) % all.size]
            settingsRepository.setTimerOption(next)
        }
    }

    fun toggleHdr(lifecycleOwner: LifecycleOwner?, previewView: PreviewView?) {
        _uiState.value = _uiState.value.copy(hdrEnabled = !_uiState.value.hdrEnabled)
        if (lifecycleOwner != null && previewView != null) {
            bindCamera(lifecycleOwner, previewView)
        }
    }

    fun toggleFilterStrip() {
        _uiState.value = _uiState.value.copy(showFilterStrip = !_uiState.value.showFilterStrip)
    }

    fun setFilter(filter: CameraFilter) {
        _uiState.value = _uiState.value.copy(activeFilter = filter)
    }

    fun setSelectedProParam(param: ProParameter) {
        _uiState.value = _uiState.value.copy(
            selectedProParam = if (_uiState.value.selectedProParam == param) ProParameter.NONE else param
        )
    }

    fun updateProIso(iso: Int?) {
        val updated = if (iso == null) {
            _uiState.value.proState.copy(isIsoManual = false)
        } else {
            _uiState.value.proState.copy(isIsoManual = true, isoValue = iso)
        }
        _uiState.value = _uiState.value.copy(proState = updated)
        engine.applyProControls(updated)
    }

    fun updateProShutter(nanos: Long?) {
        val updated = if (nanos == null) {
            _uiState.value.proState.copy(isShutterManual = false)
        } else {
            _uiState.value.proState.copy(isShutterManual = true, shutterTimeNs = nanos)
        }
        _uiState.value = _uiState.value.copy(proState = updated)
        engine.applyProControls(updated)
    }

    fun updateProFocus(distance: Float?) {
        val updated = if (distance == null) {
            _uiState.value.proState.copy(isFocusManual = false)
        } else {
            _uiState.value.proState.copy(isFocusManual = true, focusDistance = distance)
        }
        _uiState.value = _uiState.value.copy(proState = updated)
        engine.applyProControls(updated)
    }

    fun updateProWhiteBalance(wb: WhiteBalanceMode) {
        val updated = _uiState.value.proState.copy(whiteBalance = wb)
        _uiState.value = _uiState.value.copy(proState = updated)
        engine.applyProControls(updated)
    }

    fun updateEv(evIndex: Int) {
        val updated = _uiState.value.proState.copy(evIndex = evIndex)
        _uiState.value = _uiState.value.copy(proState = updated)
        engine.applyExposureCompensation(evIndex)
    }

    fun resetProToAuto() {
        val updated = ManualProState()
        _uiState.value = _uiState.value.copy(proState = updated, selectedProParam = ProParameter.NONE)
        engine.applyProControls(updated)
    }

    fun toggleProHistogram() {
        val next = !settings.value.proShowHistogram
        engine.updateSettings(settings.value.copy(proShowHistogram = next))
        viewModelScope.launch { settingsRepository.setProHistogram(next) }
    }

    fun toggleProPeaking() {
        val next = !settings.value.proShowFocusPeaking
        engine.updateSettings(settings.value.copy(proShowFocusPeaking = next))
        viewModelScope.launch { settingsRepository.setProPeaking(next) }
    }

    fun toggleProRaw() {
        val next = !settings.value.proCaptureRaw
        engine.updateSettings(settings.value.copy(proCaptureRaw = next))
        viewModelScope.launch { settingsRepository.setProRaw(next) }
    }

    fun onTapFocus(x: Float, y: Float, viewW: Int, viewH: Int) {
        engine.focusAt(x, y, viewW, viewH)
        _uiState.value = _uiState.value.copy(focusPoint = x to y)
        focusClearJob?.cancel()
        focusClearJob = viewModelScope.launch {
            delay(2600L)
            _uiState.value = _uiState.value.copy(focusPoint = null)
        }
    }

    fun onShutterPressed(view: View?, hasAudioPermission: Boolean) {
        if (!mediaRepository.hasEnoughStorage()) {
            showToast(R.string.error_storage_low)
            return
        }
        if (settings.value.hapticFeedback) {
            view?.performHapticFeedback(HapticFeedbackConstants.CONFIRM)
        }
        val state = _uiState.value
        when (state.mode) {
            CameraMode.VIDEO, CameraMode.SLOW_MOTION -> {
                if (state.isRecording) stopVideo() else startVideo(hasAudioPermission)
            }
            CameraMode.TIMELAPSE -> {
                if (state.isTimelapseRunning) stopAndEncodeTimelapse() else startTimelapse()
            }
            CameraMode.PANORAMA -> capturePanoramaFrame()
            CameraMode.QR_SCANNER -> Unit
            else -> {
                val delaySeconds = settings.value.timerOption.seconds
                if (delaySeconds > 0 && state.timerCountdown == 0) {
                    startTimerAndCapture(delaySeconds)
                } else {
                    captureSinglePhoto()
                }
            }
        }
    }

    private fun startTimerAndCapture(seconds: Int) {
        timerJob?.cancel()
        timerJob = viewModelScope.launch {
            for (s in seconds downTo 1) {
                _uiState.value = _uiState.value.copy(timerCountdown = s)
                delay(1000L)
            }
            _uiState.value = _uiState.value.copy(timerCountdown = 0)
            captureSinglePhoto()
        }
    }

    private fun captureSinglePhoto() {
        if (_uiState.value.isCapturing) return
        _uiState.value = _uiState.value.copy(isCapturing = true, shutterFlashPulse = true)
        viewModelScope.launch {
            delay(90L)
            _uiState.value = _uiState.value.copy(shutterFlashPulse = false)
        }

        val currentMode = _uiState.value.mode
        val filter = _uiState.value.activeFilter
        val docBounds = engine.documentBounds.value
        val hasHwExt = engine.extensionStatus.value?.startsWith("HW_") == true

        engine.capturePhotoBitmap(settings.value.mirrorFrontCamera) { bmp, err ->
            if (bmp == null) {
                _uiState.value = _uiState.value.copy(isCapturing = false)
                showToast(R.string.error_capture_failed, err ?: "Unknown")
                return@capturePhotoBitmap
            }
            engine.saveProcessedPhoto(
                bitmap = bmp,
                mode = currentMode,
                filter = filter,
                quality = settings.value.jpegQuality.quality,
                docBounds = docBounds,
                hasHardwareExt = hasHwExt
            ) { uri ->
                bmp.recycle()
                _uiState.value = _uiState.value.copy(
                    isCapturing = false,
                    lastCapturedUri = uri ?: _uiState.value.lastCapturedUri
                )
                if (uri != null) {
                    showToast(
                        if (currentMode == CameraMode.DOCUMENT) R.string.doc_saved
                        else R.string.saved_photo
                    )
                } else {
                    showToast(R.string.error_capture_failed, "MediaStore")
                }
            }
        }
    }

    private fun capturePanoramaFrame() {
        if (_uiState.value.isCapturing || panoramaFrames.size >= 6) return
        _uiState.value = _uiState.value.copy(isCapturing = true, shutterFlashPulse = true)
        viewModelScope.launch {
            delay(80L)
            _uiState.value = _uiState.value.copy(shutterFlashPulse = false)
        }
        engine.capturePhotoBitmap(false) { bmp, err ->
            _uiState.value = _uiState.value.copy(isCapturing = false)
            if (bmp != null) {
                panoramaFrames.add(bmp)
                _uiState.value = _uiState.value.copy(panoramaFrameCount = panoramaFrames.size)
                if (panoramaFrames.size >= 6) {
                    finishPanorama()
                }
            } else {
                showToast(R.string.error_capture_failed, err ?: "Panorama")
            }
        }
    }

    fun finishPanorama() {
        if (panoramaFrames.isEmpty()) return
        _uiState.value = _uiState.value.copy(isStitchingPanorama = true)
        val snapshot = panoramaFrames.toList()
        panoramaFrames.clear()
        viewModelScope.launch {
            val stitched = ImageProcessingUtils.stitchPanorama(snapshot)
            val uri = stitched?.let {
                mediaRepository.saveBitmapToMediaStore(
                    it,
                    quality = settings.value.jpegQuality.quality,
                    prefix = "ZPANO"
                )
            }
            snapshot.forEach { if (it !== stitched) it.recycle() }
            stitched?.recycle()
            _uiState.value = _uiState.value.copy(
                isStitchingPanorama = false,
                panoramaFrameCount = 0,
                lastCapturedUri = uri ?: _uiState.value.lastCapturedUri
            )
            if (uri != null) showToast(R.string.saved_panorama)
        }
    }

    private fun startTimelapse() {
        timelapseFrames.forEach { it.recycle() }
        timelapseFrames.clear()
        _uiState.value = _uiState.value.copy(isTimelapseRunning = true, timelapseFrameCount = 0)
        timelapseJob = viewModelScope.launch {
            val intervalMs = settings.value.timelapseIntervalSeconds * 1000L
            while (_uiState.value.isTimelapseRunning && timelapseFrames.size < 180) {
                engine.capturePhotoBitmap(settings.value.mirrorFrontCamera) { bmp, _ ->
                    if (bmp != null && _uiState.value.isTimelapseRunning) {
                        val scaled = Bitmap.createScaledBitmap(bmp, 960, (960f * bmp.height / bmp.width).toInt().coerceAtLeast(16), true)
                        bmp.recycle()
                        timelapseFrames.add(scaled)
                        _uiState.value = _uiState.value.copy(timelapseFrameCount = timelapseFrames.size)
                    }
                }
                delay(intervalMs)
            }
        }
    }

    private fun stopAndEncodeTimelapse() {
        timelapseJob?.cancel()
        _uiState.value = _uiState.value.copy(isTimelapseRunning = false, isEncodingTimelapse = true)
        val frames = timelapseFrames.toList()
        timelapseFrames.clear()
        viewModelScope.launch {
            val outFile = File(getApplication<Application>().cacheDir, "ztime_${System.currentTimeMillis()}.mp4")
            val ok = TimelapseEncoder.encodeFramesToMp4(frames, outFile, fps = 24)
            frames.forEach { it.recycle() }
            val uri = if (ok) mediaRepository.saveVideoFileToMediaStore(outFile, "ZTIME") else null
            runCatching { outFile.delete() }
            _uiState.value = _uiState.value.copy(
                isEncodingTimelapse = false,
                timelapseFrameCount = 0,
                lastCapturedUri = uri ?: _uiState.value.lastCapturedUri
            )
            if (uri != null) showToast(R.string.saved_timelapse)
            else showToast(R.string.error_recording_failed, "Encoder")
        }
    }

    private fun startVideo(hasAudioPermission: Boolean) {
        val useAudio = settings.value.recordAudio && hasAudioPermission
        engine.startVideoRecording(withAudio = useAudio) { result ->
            when (result) {
                is ZCameraEngine.VideoRecordResult.Started -> {
                    _uiState.value = _uiState.value.copy(
                        isRecording = true,
                        isRecordingPaused = false,
                        recordingDurationMs = 0L
                    )
                }
                is ZCameraEngine.VideoRecordResult.Paused -> {
                    _uiState.value = _uiState.value.copy(isRecordingPaused = true)
                }
                is ZCameraEngine.VideoRecordResult.Resumed -> {
                    _uiState.value = _uiState.value.copy(isRecordingPaused = false)
                }
                is ZCameraEngine.VideoRecordResult.Progress -> {
                    _uiState.value = _uiState.value.copy(recordingDurationMs = result.durationMs)
                }
                is ZCameraEngine.VideoRecordResult.Saved -> {
                    _uiState.value = _uiState.value.copy(
                        isRecording = false,
                        isRecordingPaused = false,
                        isMergingVideo = false,
                        recordingDurationMs = 0L,
                        lastCapturedUri = result.uri ?: _uiState.value.lastCapturedUri
                    )
                    if (result.uri != null) showToast(R.string.saved_video)
                }
                is ZCameraEngine.VideoRecordResult.Error -> {
                    _uiState.value = _uiState.value.copy(
                        isRecording = false,
                        isRecordingPaused = false,
                        isMergingVideo = false
                    )
                    showToast(R.string.error_recording_failed, result.message)
                }
            }
        }
    }

    fun stopVideo() {
        _uiState.value = _uiState.value.copy(isMergingVideo = true)
        engine.stopVideoRecording()
    }

    fun togglePauseVideo() {
        if (_uiState.value.isRecordingPaused) engine.resumeVideoRecording()
        else engine.pauseVideoRecording()
    }

    fun triggerBurstCapture() {
        if (_uiState.value.isCapturing || _uiState.value.mode != CameraMode.PHOTO) return
        viewModelScope.launch {
            _uiState.value = _uiState.value.copy(burstCount = 0)
            repeat(5) { idx ->
                _uiState.value = _uiState.value.copy(burstCount = idx + 1)
                captureSinglePhoto()
                delay(320L)
            }
            _uiState.value = _uiState.value.copy(burstCount = 0)
        }
    }

    fun showToast(resId: Int, arg: String? = null) {
        _uiState.value = _uiState.value.copy(toastMessageRes = resId, toastArg = arg)
        toastClearJob?.cancel()
        toastClearJob = viewModelScope.launch {
            delay(2600L)
            _uiState.value = _uiState.value.copy(toastMessageRes = null, toastArg = null)
        }
    }

    override fun onCleared() {
        super.onCleared()
        horizonSensor.stop()
        engine.release()
        panoramaFrames.forEach { it.recycle() }
        timelapseFrames.forEach { it.recycle() }
    }
}
