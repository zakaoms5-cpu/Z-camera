package com.example.data.model

import android.util.Size

data class CameraDeviceCapability(
    val cameraId: String,
    val lensFacingLabel: String,
    val isBackFacing: Boolean,
    val hardwareLevel: String,
    val hasFlash: Boolean,
    val supportsManualSensor: Boolean,
    val supportsRawDng: Boolean,
    val supportsManualFocus: Boolean,
    val supportsOpticalStabilization: Boolean,
    val supportsVideoStabilization: Boolean,
    val isoMin: Int?,
    val isoMax: Int?,
    val exposureMinNs: Long?,
    val exposureMaxNs: Long?,
    val minFocusDistance: Float,
    val maxZoom: Float,
    val minZoom: Float,
    val focalLengthMm: Float?,
    val aperture: Float?,
    val supportedAwbModes: List<Int>,
    val photoSizes: List<Size>,
    val videoSizes: List<Size>,
    val highSpeedFpsRanges: List<String>,
    val aeCompensationMin: Int,
    val aeCompensationMax: Int,
    val aeCompensationStep: Float,
    val extensionsSupported: List<String>
) {
    val maxPhotoSize: Size? get() = photoSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }
    val maxVideoSize: Size? get() = videoSizes.maxByOrNull { it.width.toLong() * it.height.toLong() }
}

data class CapabilityItem(
    val name: String,
    val status: FeatureStatus,
    val detail: String
)

data class CapabilityReport(
    val deviceManufacturer: String,
    val deviceModel: String,
    val androidVersion: String,
    val sdkInt: Int,
    val hasConcurrentCameras: Boolean,
    val cameras: List<CameraDeviceCapability>,
    val featureMatrix: List<CapabilityItem>
) {
    val backCamera: CameraDeviceCapability? get() = cameras.firstOrNull { it.isBackFacing }
    val frontCamera: CameraDeviceCapability? get() = cameras.firstOrNull { !it.isBackFacing }

    fun toShareableText(): String = buildString {
        appendLine("Z Camera — Hardware Capability Report")
        appendLine("Device: $deviceManufacturer $deviceModel")
        appendLine("Android: $androidVersion (API $sdkInt)")
        appendLine("Concurrent Cameras: ${if (hasConcurrentCameras) "Yes" else "No"}")
        appendLine()
        appendLine("Cameras (${cameras.size}):")
        cameras.forEach { cam ->
            appendLine("- ID ${cam.cameraId} (${cam.lensFacingLabel}) | Level: ${cam.hardwareLevel}")
            appendLine("  Manual Sensor: ${cam.supportsManualSensor} | RAW/DNG: ${cam.supportsRawDng}")
            appendLine("  ISO: ${cam.isoMin ?: "N/A"}–${cam.isoMax ?: "N/A"} | Focus Min Diopters: ${cam.minFocusDistance}")
            appendLine("  Max Photo: ${cam.maxPhotoSize?.let { "${it.width}x${it.height}" } ?: "N/A"}")
            appendLine("  Max Video: ${cam.maxVideoSize?.let { "${it.width}x${it.height}" } ?: "N/A"}")
            appendLine("  High-Speed FPS: ${cam.highSpeedFpsRanges.ifEmpty { listOf("None") }.joinToString()}")
            appendLine("  Extensions: ${cam.extensionsSupported.ifEmpty { listOf("None") }.joinToString()}")
        }
        appendLine()
        appendLine("Feature Matrix:")
        featureMatrix.forEach { item ->
            appendLine("[${item.status.name}] ${item.name}: ${item.detail}")
        }
    }
}

data class LiveTelemetry(
    val iso: Int? = null,
    val exposureTimeNs: Long? = null,
    val aperture: Float? = null,
    val focalLengthMm: Float? = null,
    val focusDistance: Float? = null,
    val evCompensation: Int = 0
) {
    fun formatShutter(): String {
        val ns = exposureTimeNs ?: return "--"
        val sec = ns / 1_000_000_000.0
        return if (sec >= 0.5) {
            String.format("%.1f\"", sec)
        } else if (sec > 0) {
            "1/${(1.0 / sec).toInt().coerceAtLeast(1)}"
        } else {
            "--"
        }
    }
}
