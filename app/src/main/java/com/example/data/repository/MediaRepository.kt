package com.example.data.repository

import android.content.ContentUris
import android.content.ContentValues
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.os.StatFs
import android.provider.MediaStore
import androidx.exifinterface.media.ExifInterface
import com.example.data.model.ExifDetails
import com.example.data.model.MediaAlbum
import com.example.data.model.MediaItem
import com.example.data.model.StorageInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class MediaRepository(private val context: Context) {

    companion object {
        const val PHOTO_RELATIVE_PATH = "DCIM/ZCamera"
        const val VIDEO_RELATIVE_PATH = "Movies/ZCamera"
        const val RAW_RELATIVE_PATH = "DCIM/ZCamera/RAW"
        const val DOC_RELATIVE_PATH = "Pictures/ZCamera Documents"
    }

    fun generateFileName(prefix: String, extension: String): String {
        val stamp = SimpleDateFormat("yyyyMMdd_HHmmss_SSS", Locale.US).format(Date())
        return "${prefix}_${stamp}.$extension"
    }

    suspend fun saveBitmapToMediaStore(
        bitmap: Bitmap,
        quality: Int = 95,
        prefix: String = "ZCAM",
        relativePath: String = PHOTO_RELATIVE_PATH
    ): Uri? = withContext(Dispatchers.IO) {
        val name = generateFileName(prefix, "jpg")
        val values = ContentValues().apply {
            put(MediaStore.Images.Media.DISPLAY_NAME, name)
            put(MediaStore.Images.Media.MIME_TYPE, "image/jpeg")
            put(MediaStore.Images.Media.WIDTH, bitmap.width)
            put(MediaStore.Images.Media.HEIGHT, bitmap.height)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Images.Media.RELATIVE_PATH, relativePath)
                put(MediaStore.Images.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, quality.coerceIn(50, 100), out)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Images.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    suspend fun saveVideoFileToMediaStore(file: File, prefix: String = "ZVID"): Uri? = withContext(Dispatchers.IO) {
        val name = generateFileName(prefix, "mp4")
        val values = ContentValues().apply {
            put(MediaStore.Video.Media.DISPLAY_NAME, name)
            put(MediaStore.Video.Media.MIME_TYPE, "video/mp4")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                put(MediaStore.Video.Media.RELATIVE_PATH, VIDEO_RELATIVE_PATH)
                put(MediaStore.Video.Media.IS_PENDING, 1)
            }
        }
        val resolver = context.contentResolver
        val uri = resolver.insert(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, values) ?: return@withContext null
        try {
            resolver.openOutputStream(uri)?.use { out ->
                file.inputStream().use { input -> input.copyTo(out) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.Video.Media.IS_PENDING, 0)
                resolver.update(uri, values, null, null)
            }
            uri
        } catch (_: Exception) {
            runCatching { resolver.delete(uri, null, null) }
            null
        }
    }

    suspend fun loadZCameraMedia(favoriteUris: Set<String>): List<MediaItem> = withContext(Dispatchers.IO) {
        val items = mutableListOf<MediaItem>()
        val resolver = context.contentResolver

        // Load Photos created by Z Camera (no broad storage permission needed on Android 10+)
        runCatching {
            val projection = arrayOf(
                MediaStore.Images.Media._ID,
                MediaStore.Images.Media.DISPLAY_NAME,
                MediaStore.Images.Media.MIME_TYPE,
                MediaStore.Images.Media.DATE_ADDED,
                MediaStore.Images.Media.SIZE,
                MediaStore.Images.Media.WIDTH,
                MediaStore.Images.Media.HEIGHT,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Images.Media.RELATIVE_PATH
                else MediaStore.Images.Media.DATA,
                MediaStore.Images.Media.BUCKET_DISPLAY_NAME
            )
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Images.Media.RELATIVE_PATH} LIKE ?"
            } else null
            val selectionArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf("%ZCamera%")
            } else null

            resolver.query(
                MediaStore.Images.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Images.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Images.Media.HEIGHT)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.Images.Media.RELATIVE_PATH) else -1
                val bucketCol = cursor.getColumnIndex(MediaStore.Images.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Images.Media.EXTERNAL_CONTENT_URI, id)
                    val relPath = if (pathCol >= 0) cursor.getString(pathCol) ?: PHOTO_RELATIVE_PATH else PHOTO_RELATIVE_PATH
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "ZCamera" else "ZCamera"
                    items.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            displayName = cursor.getString(nameCol) ?: "Photo",
                            mimeType = cursor.getString(mimeCol) ?: "image/jpeg",
                            isVideo = false,
                            dateAddedSeconds = cursor.getLong(dateCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            durationMs = 0L,
                            relativePath = relPath,
                            bucketName = bucket,
                            isFavorite = favoriteUris.contains(uri.toString())
                        )
                    )
                }
            }
        }

        // Load Videos created by Z Camera
        runCatching {
            val projection = arrayOf(
                MediaStore.Video.Media._ID,
                MediaStore.Video.Media.DISPLAY_NAME,
                MediaStore.Video.Media.MIME_TYPE,
                MediaStore.Video.Media.DATE_ADDED,
                MediaStore.Video.Media.SIZE,
                MediaStore.Video.Media.WIDTH,
                MediaStore.Video.Media.HEIGHT,
                MediaStore.Video.Media.DURATION,
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) MediaStore.Video.Media.RELATIVE_PATH
                else MediaStore.Video.Media.DATA,
                MediaStore.Video.Media.BUCKET_DISPLAY_NAME
            )
            val selection = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                "${MediaStore.Video.Media.RELATIVE_PATH} LIKE ?"
            } else null
            val selectionArgs = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                arrayOf("%ZCamera%")
            } else null

            resolver.query(
                MediaStore.Video.Media.EXTERNAL_CONTENT_URI,
                projection,
                selection,
                selectionArgs,
                "${MediaStore.Video.Media.DATE_ADDED} DESC"
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media._ID)
                val nameCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DISPLAY_NAME)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.MIME_TYPE)
                val dateCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.SIZE)
                val wCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.WIDTH)
                val hCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.HEIGHT)
                val durCol = cursor.getColumnIndexOrThrow(MediaStore.Video.Media.DURATION)
                val pathCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q)
                    cursor.getColumnIndex(MediaStore.Video.Media.RELATIVE_PATH) else -1
                val bucketCol = cursor.getColumnIndex(MediaStore.Video.Media.BUCKET_DISPLAY_NAME)

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val uri = ContentUris.withAppendedId(MediaStore.Video.Media.EXTERNAL_CONTENT_URI, id)
                    val relPath = if (pathCol >= 0) cursor.getString(pathCol) ?: VIDEO_RELATIVE_PATH else VIDEO_RELATIVE_PATH
                    val bucket = if (bucketCol >= 0) cursor.getString(bucketCol) ?: "Videos" else "Videos"
                    items.add(
                        MediaItem(
                            id = id,
                            uri = uri,
                            displayName = cursor.getString(nameCol) ?: "Video",
                            mimeType = cursor.getString(mimeCol) ?: "video/mp4",
                            isVideo = true,
                            dateAddedSeconds = cursor.getLong(dateCol),
                            sizeBytes = cursor.getLong(sizeCol),
                            width = cursor.getInt(wCol),
                            height = cursor.getInt(hCol),
                            durationMs = cursor.getLong(durCol),
                            relativePath = relPath,
                            bucketName = bucket,
                            isFavorite = favoriteUris.contains(uri.toString())
                        )
                    )
                }
            }
        }

        items.sortedByDescending { it.dateAddedSeconds }
    }

    fun buildAlbums(items: List<MediaItem>): List<MediaAlbum> {
        return items.groupBy {
            when {
                it.relativePath.contains("RAW", ignoreCase = true) -> "RAW"
                it.relativePath.contains("Documents", ignoreCase = true) -> "Documents"
                it.isVideo -> "Videos"
                it.displayName.startsWith("ZPANO") -> "Panorama"
                else -> "Camera"
            }
        }.map { (name, list) ->
            MediaAlbum(name = name, count = list.size, coverUri = list.firstOrNull()?.uri)
        }.sortedByDescending { it.count }
    }

    suspend fun readExif(item: MediaItem): ExifDetails = withContext(Dispatchers.IO) {
        if (item.isVideo) return@withContext ExifDetails(width = item.width, height = item.height)
        runCatching {
            context.contentResolver.openInputStream(item.uri)?.use { stream ->
                val exif = ExifInterface(stream)
                val latLong = exif.latLong
                ExifDetails(
                    width = exif.getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, item.width),
                    height = exif.getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, item.height),
                    dateTime = exif.getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL)
                        ?: exif.getAttribute(ExifInterface.TAG_DATETIME),
                    make = exif.getAttribute(ExifInterface.TAG_MAKE),
                    model = exif.getAttribute(ExifInterface.TAG_MODEL),
                    iso = exif.getAttribute(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY),
                    exposureTime = exif.getAttribute(ExifInterface.TAG_EXPOSURE_TIME)?.let { formatExposure(it) },
                    fNumber = exif.getAttribute(ExifInterface.TAG_F_NUMBER)?.let { "f/$it" },
                    focalLength = exif.getAttribute(ExifInterface.TAG_FOCAL_LENGTH)?.let { formatRational(it, "mm") },
                    latitude = latLong?.getOrNull(0),
                    longitude = latLong?.getOrNull(1)
                )
            } ?: ExifDetails(width = item.width, height = item.height)
        }.getOrDefault(ExifDetails(width = item.width, height = item.height))
    }

    suspend fun deleteMedia(item: MediaItem): Boolean = withContext(Dispatchers.IO) {
        runCatching {
            context.contentResolver.delete(item.uri, null, null) > 0
        }.getOrDefault(false)
    }

    fun shareMedia(item: MediaItem) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = item.mimeType
            putExtra(Intent.EXTRA_STREAM, item.uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        val chooser = Intent.createChooser(intent, item.displayName).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        runCatching { context.startActivity(chooser) }
    }

    fun getStorageInfo(): StorageInfo {
        return runCatching {
            val path = Environment.getDataDirectory()
            val stat = StatFs(path.path)
            StorageInfo(
                freeBytes = stat.availableBlocksLong * stat.blockSizeLong,
                totalBytes = stat.blockCountLong * stat.blockSizeLong
            )
        }.getOrDefault(StorageInfo(0L, 0L))
    }

    fun hasEnoughStorage(minFreeMb: Long = 50L): Boolean {
        val info = getStorageInfo()
        return info.totalBytes == 0L || info.freeBytes >= minFreeMb * 1024L * 1024L
    }

    private fun formatExposure(raw: String): String {
        val v = raw.toDoubleOrNull() ?: return raw
        return if (v >= 0.5) String.format(Locale.US, "%.1fs", v)
        else if (v > 0) "1/${(1.0 / v).toInt().coerceAtLeast(1)}s"
        else raw
    }

    private fun formatRational(raw: String, suffix: String): String {
        val parts = raw.split("/")
        if (parts.size == 2) {
            val num = parts[0].toDoubleOrNull()
            val den = parts[1].toDoubleOrNull()
            if (num != null && den != null && den != 0.0) {
                return String.format(Locale.US, "%.1f %s", num / den, suffix)
            }
        }
        return "$raw $suffix"
    }
}
