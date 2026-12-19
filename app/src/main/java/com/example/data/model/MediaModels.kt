package com.example.data.model

import android.net.Uri

data class MediaItem(
    val id: Long,
    val uri: Uri,
    val displayName: String,
    val mimeType: String,
    val isVideo: Boolean,
    val dateAddedSeconds: Long,
    val sizeBytes: Long,
    val width: Int,
    val height: Int,
    val durationMs: Long,
    val relativePath: String,
    val bucketName: String,
    val isFavorite: Boolean = false
)

data class MediaAlbum(
    val name: String,
    val count: Int,
    val coverUri: Uri?
)

data class ExifDetails(
    val width: Int = 0,
    val height: Int = 0,
    val dateTime: String? = null,
    val make: String? = null,
    val model: String? = null,
    val iso: String? = null,
    val exposureTime: String? = null,
    val fNumber: String? = null,
    val focalLength: String? = null,
    val latitude: Double? = null,
    val longitude: Double? = null
)

data class QrScanResult(
    val rawValue: String,
    val displayValue: String,
    val isUrl: Boolean,
    val isWifi: Boolean,
    val boundingBoxNormalized: NormalizedRect? = null
)

data class NormalizedRect(
    val left: Float,
    val top: Float,
    val right: Float,
    val bottom: Float
)

data class StorageInfo(
    val freeBytes: Long,
    val totalBytes: Long
) {
    val usedFraction: Float
        get() = if (totalBytes > 0) ((totalBytes - freeBytes).toFloat() / totalBytes).coerceIn(0f, 1f) else 0f
}
