package com.example.data.repository

import android.content.Context
import android.graphics.ImageFormat
import android.hardware.camera2.CameraCharacteristics
import android.hardware.camera2.CameraManager
import android.media.MediaRecorder
import android.os.Build
import androidx.camera.core.CameraSelector
import androidx.camera.extensions.ExtensionMode
import androidx.camera.extensions.ExtensionsManager
import androidx.camera.lifecycle.ProcessCameraProvider
import com.example.data.model.CameraDeviceCapability
import com.example.data.model.CapabilityItem
import com.example.data.model.CapabilityReport
import com.example.data.model.FeatureStatus
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlin.coroutines.resume

class CapabilityRepository(private val context: Context) {

    suspend fun detectCapabilities(): CapabilityReport = withContext(Dispatchers.IO) {
        val manager = context.getSystemService(Context.CAMERA_SERVICE) as? CameraManager
        val hasConcurrent = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && manager != null) {
            runCatching { manager.concurrentCameraIds.isNotEmpty() }.getOrDefault(false)
        } else {
            false
        }

        val extensionMap = probeExtensions()
        val cameras = mutableListOf<CameraDeviceCapability>()

        if (manager != null) {
            val ids = runCatching { manager.cameraIdList }.getOrDefault(emptyArray())
            for (id in ids) {
                runCatching {
                    val chars = manager.getCameraCharacteristics(id)
                    val facing = chars.get(CameraCharacteristics.LENS_FACING) ?: CameraCharacteristics.LENS_FACING_BACK
                    val isBack = facing == CameraCharacteristics.LENS_FACING_BACK
                    val facingLabel = when (facing) {
                        CameraCharacteristics.LENS_FACING_BACK -> "Rear"
                        CameraCharacteristics.LENS_FACING_FRONT -> "Front"
                        else -> "External"
                    }

                    val hwLevel = when (chars.get(CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL)) {
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_3 -> "LEVEL_3"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_FULL -> "FULL"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LIMITED -> "LIMITED"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_LEGACY -> "LEGACY"
                        CameraCharacteristics.INFO_SUPPORTED_HARDWARE_LEVEL_EXTERNAL -> "EXTERNAL"
                        else -> "UNKNOWN"
                    }

                    val caps = chars.get(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES) ?: IntArray(0)
                    val supportsManualSensor = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_MANUAL_SENSOR)
                    val supportsRaw = caps.contains(CameraCharacteristics.REQUEST_AVAILABLE_CAPABILITIES_RAW)
                    val minFocus = chars.get(CameraCharacteristics.LENS_INFO_MINIMUM_FOCUS_DISTANCE) ?: 0f
                    val supportsManualFocus = minFocus > 0f && supportsManualSensor

                    val isoRange = chars.get(CameraCharacteristics.SENSOR_INFO_SENSITIVITY_RANGE)
                    val expRange = chars.get(CameraCharacteristics.SENSOR_INFO_EXPOSURE_TIME_RANGE)
                    val zoomRange = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                        chars.get(CameraCharacteristics.CONTROL_ZOOM_RATIO_RANGE)
                    } else null
                    val maxDigitalZoom = chars.get(CameraCharacteristics.SCALER_AVAILABLE_MAX_DIGITAL_ZOOM) ?: 1f

                    val streamMap = chars.get(CameraCharacteristics.SCALER_STREAM_CONFIGURATION_MAP)
                    val photoSizes = streamMap?.getOutputSizes(ImageFormat.JPEG)
                        ?.sortedByDescending { it.width.toLong() * it.height.toLong() }
                        ?.take(12)
                        ?: emptyList()
                    val videoSizes = streamMap?.getOutputSizes(MediaRecorder::class.java)
                        ?.sortedByDescending { it.width.toLong() * it.height.toLong() }
                        ?.take(10)
                        ?: emptyList()
                    val highSpeedRanges = streamMap?.highSpeedVideoFpsRanges
                        ?.map { "${it.lower}-${it.upper}" }
                        ?.distinct()
                        ?: emptyList()

                    val oisModes = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_OPTICAL_STABILIZATION) ?: IntArray(0)
                    val vStabModes = chars.get(CameraCharacteristics.CONTROL_AVAILABLE_VIDEO_STABILIZATION_MODES) ?: IntArray(0)
                    val aeRange = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_RANGE)
                    val aeStep = chars.get(CameraCharacteristics.CONTROL_AE_COMPENSATION_STEP)?.toFloat() ?: 0.33f
                    val awbModes = chars.get(CameraCharacteristics.CONTROL_AWB_AVAILABLE_MODES)?.toList() ?: emptyList()
                    val focalLengths = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_FOCAL_LENGTHS)
                    val apertures = chars.get(CameraCharacteristics.LENS_INFO_AVAILABLE_APERTURES)
                    val hasFlash = chars.get(CameraCharacteristics.FLASH_INFO_AVAILABLE) == true

                    val supportedExts = if (isBack) extensionMap["back"].orEmpty() else extensionMap["front"].orEmpty()

                    cameras.add(
                        CameraDeviceCapability(
                            cameraId = id,
                            lensFacingLabel = facingLabel,
                            isBackFacing = isBack,
                            hardwareLevel = hwLevel,
                            hasFlash = hasFlash,
                            supportsManualSensor = supportsManualSensor,
                            supportsRawDng = supportsRaw,
                            supportsManualFocus = supportsManualFocus,
                            supportsOpticalStabilization = oisModes.any { it != 0 },
                            supportsVideoStabilization = vStabModes.any { it != 0 },
                            isoMin = isoRange?.lower,
                            isoMax = isoRange?.upper,
                            exposureMinNs = expRange?.lower,
                            exposureMaxNs = expRange?.upper,
                            minFocusDistance = minFocus,
                            maxZoom = zoomRange?.upper ?: maxDigitalZoom,
                            minZoom = zoomRange?.lower ?: 1f,
                            focalLengthMm = focalLengths?.firstOrNull(),
                            aperture = apertures?.firstOrNull(),
                            supportedAwbModes = awbModes,
                            photoSizes = photoSizes,
                            videoSizes = videoSizes,
                            highSpeedFpsRanges = highSpeedRanges,
                            aeCompensationMin = aeRange?.lower ?: -4,
                            aeCompensationMax = aeRange?.upper ?: 4,
                            aeCompensationStep = aeStep,
                            extensionsSupported = supportedExts
                        )
                    )
                }
            }
        }

        val back = cameras.firstOrNull { it.isBackFacing }
        val matrix = buildFeatureMatrix(back, hasConcurrent)

        CapabilityReport(
            deviceManufacturer = Build.MANUFACTURER.replaceFirstChar { it.uppercase() },
            deviceModel = Build.MODEL,
            androidVersion = Build.VERSION.RELEASE,
            sdkInt = Build.VERSION.SDK_INT,
            hasConcurrentCameras = hasConcurrent,
            cameras = cameras,
            featureMatrix = matrix
        )
    }

    private suspend fun probeExtensions(): Map<String, List<String>> = runCatching {
        val provider = getCameraProvider() ?: return emptyMap()
        val extManager = getExtensionsManager(provider) ?: return emptyMap()
        val modes = listOf(
            ExtensionMode.HDR to "HDR",
            ExtensionMode.NIGHT to "Night",
            ExtensionMode.BOKEH to "Portrait",
            ExtensionMode.AUTO to "Auto"
        )
        val backList = modes.filter { (mode, _) ->
            runCatching { extManager.isExtensionAvailable(CameraSelector.DEFAULT_BACK_CAMERA, mode) }.getOrDefault(false)
        }.map { it.second }
        val frontList = modes.filter { (mode, _) ->
            runCatching { extManager.isExtensionAvailable(CameraSelector.DEFAULT_FRONT_CAMERA, mode) }.getOrDefault(false)
        }.map { it.second }
        mapOf("back" to backList, "front" to frontList)
    }.getOrDefault(emptyMap())

    private suspend fun getCameraProvider(): ProcessCameraProvider? = suspendCancellableCoroutine { cont ->
        runCatching {
            val future = ProcessCameraProvider.getInstance(context)
            future.addListener({
                if (cont.isActive) cont.resume(runCatching { future.get() }.getOrNull())
            }, { it.run() })
        }.onFailure { if (cont.isActive) cont.resume(null) }
    }

    private suspend fun getExtensionsManager(provider: ProcessCameraProvider): ExtensionsManager? =
        suspendCancellableCoroutine { cont ->
            runCatching {
                val future = ExtensionsManager.getInstanceAsync(context, provider)
                future.addListener({
                    if (cont.isActive) cont.resume(runCatching { future.get() }.getOrNull())
                }, { it.run() })
            }.onFailure { if (cont.isActive) cont.resume(null) }
        }

    private fun buildFeatureMatrix(back: CameraDeviceCapability?, hasConcurrent: Boolean): List<CapabilityItem> {
        val hasHdr = back?.extensionsSupported?.contains("HDR") == true
        val hasNight = back?.extensionsSupported?.contains("Night") == true
        val hasBokeh = back?.extensionsSupported?.contains("Portrait") == true
        val hasSlowMo = back?.highSpeedFpsRanges?.isNotEmpty() == true
        val hasRaw = back?.supportsRawDng == true
        val hasManual = back?.supportsManualSensor == true
        val hasFocus = back?.supportsManualFocus == true

        return listOf(
            CapabilityItem("Photo Capture (JPEG / MediaStore)", FeatureStatus.IMPLEMENTED, "CameraX ImageCapture with EXIF & resolution selector"),
            CapabilityItem("Video Recording + Audio", FeatureStatus.IMPLEMENTED, "CameraX VideoCapture Recorder with pause/resume"),
            CapabilityItem(
                "Live Video Camera Switch",
                FeatureStatus.FALLBACK,
                if (hasConcurrent) "Concurrent sensors detected; segmented MP4 merge pipeline ready"
                else "Segmented recording + MediaExtractor/MediaMuxer merge fallback"
            ),
            CapabilityItem(
                "Pro Manual ISO & Shutter",
                if (hasManual) FeatureStatus.IMPLEMENTED else FeatureStatus.UNSUPPORTED,
                if (hasManual) "ISO ${back.isoMin}-${back.isoMax} via Camera2Interop"
                else "Hardware does not advertise MANUAL_SENSOR capability"
            ),
            CapabilityItem(
                "Manual Focus Distance",
                if (hasFocus) FeatureStatus.IMPLEMENTED else FeatureStatus.UNSUPPORTED,
                if (hasFocus) "Min focus diopters: ${String.format("%.2f", back.minFocusDistance)}"
                else "Fixed focus or manual distance not exposed"
            ),
            CapabilityItem(
                "RAW / DNG Capture",
                if (hasRaw) FeatureStatus.IMPLEMENTED else FeatureStatus.UNSUPPORTED,
                if (hasRaw) "Camera2 RAW_SENSOR + DngCreator"
                else "RAW output capability not reported by this lens"
            ),
            CapabilityItem("Live Luminance Histogram", FeatureStatus.IMPLEMENTED, "Real-time 64-bin Y-plane ImageAnalysis calculation"),
            CapabilityItem("Focus Peaking", FeatureStatus.IMPLEMENTED, "Real-time Sobel edge overlay on camera preview"),
            CapabilityItem(
                "Night Mode",
                if (hasNight) FeatureStatus.IMPLEMENTED else FeatureStatus.FALLBACK,
                if (hasNight) "CameraX Hardware Night Extension" else "Low-light exposure boost fallback (extension unavailable)"
            ),
            CapabilityItem(
                "Portrait Mode",
                if (hasBokeh) FeatureStatus.IMPLEMENTED else FeatureStatus.FALLBACK,
                if (hasBokeh) "CameraX Hardware Bokeh Extension" else "Soft radial background vignette fallback (extension unavailable)"
            ),
            CapabilityItem(
                "HDR Capture",
                if (hasHdr) FeatureStatus.IMPLEMENTED else FeatureStatus.UNSUPPORTED,
                if (hasHdr) "CameraX Hardware HDR Extension" else "No hardware HDR extension reported"
            ),
            CapabilityItem("Panorama Stitching", FeatureStatus.IMPLEMENTED, "Multi-frame horizontal feathered stitcher"),
            CapabilityItem(
                "Slow Motion Video",
                if (hasSlowMo) FeatureStatus.IMPLEMENTED else FeatureStatus.FALLBACK,
                if (hasSlowMo) "High-speed FPS: ${back.highSpeedFpsRanges.joinToString()}" else "Standard FPS software playback fallback"
            ),
            CapabilityItem("Timelapse (MP4 Encoder)", FeatureStatus.IMPLEMENTED, "Interval capture encoded with MediaCodec + MediaMuxer"),
            CapabilityItem(
                "Macro Mode",
                if ((back?.minFocusDistance ?: 0f) > 5f) FeatureStatus.IMPLEMENTED else FeatureStatus.FALLBACK,
                "Minimum lens focus distance + close-up zoom framing"
            ),
            CapabilityItem("Document Scanner", FeatureStatus.IMPLEMENTED, "Real contrast/edge detection, crop & contrast enhancement"),
            CapabilityItem("QR & Barcode Scanner", FeatureStatus.IMPLEMENTED, "ML Kit native barcode detection"),
            CapabilityItem("Horizon Level & Grid", FeatureStatus.IMPLEMENTED, "Hardware Gravity/Accelerometer sensor"),
            CapabilityItem("Arabic (RTL) & English", FeatureStatus.IMPLEMENTED, "Instant layout mirroring + IBM Plex Sans Arabic"),
            CapabilityItem("Adaptive Light / Dark Theme", FeatureStatus.IMPLEMENTED, "DataStore persisted System / Light / Dark")
        )
    }
}
