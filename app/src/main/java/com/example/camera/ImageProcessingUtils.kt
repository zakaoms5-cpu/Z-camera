package com.example.camera

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.ColorMatrix
import android.graphics.ColorMatrixColorFilter
import android.graphics.LinearGradient
import android.graphics.Matrix
import android.graphics.Paint
import android.graphics.PorterDuff
import android.graphics.PorterDuffXfermode
import android.graphics.RadialGradient
import android.graphics.Shader
import androidx.camera.core.ImageProxy
import com.example.data.model.CameraFilter
import com.example.data.model.NormalizedRect
import kotlin.math.abs
import kotlin.math.max
import kotlin.math.min

object ImageProcessingUtils {

    fun computeHistogram(imageProxy: ImageProxy, bins: Int = 64): FloatArray {
        val result = FloatArray(bins)
        val plane = imageProxy.planes.firstOrNull() ?: return result
        val buffer = plane.buffer.duplicate()
        val width = imageProxy.width
        val height = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val stepX = max(1, width / 64)
        val stepY = max(1, height / 48)
        var maxCount = 1f

        val rawCounts = IntArray(bins)
        var y = 0
        while (y < height) {
            var x = 0
            while (x < width) {
                val index = y * rowStride + x * pixelStride
                if (index in 0 until buffer.limit()) {
                    val luma = buffer.get(index).toInt() and 0xFF
                    val bin = (luma * bins / 256).coerceIn(0, bins - 1)
                    rawCounts[bin]++
                    if (rawCounts[bin] > maxCount) maxCount = rawCounts[bin].toFloat()
                }
                x += stepX
            }
            y += stepY
        }

        for (i in 0 until bins) {
            result[i] = (rawCounts[i] / maxCount).coerceIn(0f, 1f)
        }
        return result
    }

    fun computeFocusPeakingBitmap(imageProxy: ImageProxy, threshold: Int = 52): Bitmap? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer.duplicate()
        val srcW = imageProxy.width
        val srcH = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val outW = 160
        val outH = (outW * (srcH.toFloat() / max(1, srcW))).toInt().coerceIn(90, 220)
        val luma = IntArray(outW * outH)

        for (oy in 0 until outH) {
            val sy = oy * srcH / outH
            for (ox in 0 until outW) {
                val sx = ox * srcW / outW
                val idx = sy * rowStride + sx * pixelStride
                luma[oy * outW + ox] = if (idx in 0 until buffer.limit()) buffer.get(idx).toInt() and 0xFF else 0
            }
        }

        val pixels = IntArray(outW * outH)
        val peakColor = Color.argb(215, 0, 229, 255)
        for (y in 1 until outH - 1) {
            val row = y * outW
            for (x in 1 until outW - 1) {
                val gx = -luma[row - outW + x - 1] + luma[row - outW + x + 1] -
                    2 * luma[row + x - 1] + 2 * luma[row + x + 1] -
                    luma[row + outW + x - 1] + luma[row + outW + x + 1]
                val gy = -luma[row - outW + x - 1] - 2 * luma[row - outW + x] - luma[row - outW + x + 1] +
                    luma[row + outW + x - 1] + 2 * luma[row + outW + x] + luma[row + outW + x + 1]
                val mag = abs(gx) + abs(gy)
                if (mag > threshold * 2) {
                    pixels[row + x] = peakColor
                }
            }
        }

        val rawBmp = Bitmap.createBitmap(pixels, outW, outH, Bitmap.Config.ARGB_8888)
        val rotation = imageProxy.imageInfo.rotationDegrees
        return if (rotation != 0) {
            val m = Matrix().apply { postRotate(rotation.toFloat()) }
            Bitmap.createBitmap(rawBmp, 0, 0, rawBmp.width, rawBmp.height, m, false).also {
                if (it != rawBmp) rawBmp.recycle()
            }
        } else {
            rawBmp
        }
    }

    /**
     * Detects a bright rectangular document region inside the Y plane by scanning edge contrast.
     */
    fun detectDocumentBounds(imageProxy: ImageProxy): NormalizedRect? {
        val plane = imageProxy.planes.firstOrNull() ?: return null
        val buffer = plane.buffer.duplicate()
        val w = imageProxy.width
        val h = imageProxy.height
        val rowStride = plane.rowStride
        val pixelStride = plane.pixelStride

        val gw = 64
        val gh = 48
        val grid = IntArray(gw * gh)
        var sum = 0L
        for (gy in 0 until gh) {
            val sy = gy * h / gh
            for (gx in 0 until gw) {
                val sx = gx * w / gw
                val idx = sy * rowStride + sx * pixelStride
                val v = if (idx in 0 until buffer.limit()) buffer.get(idx).toInt() and 0xFF else 0
                grid[gy * gw + gx] = v
                sum += v
            }
        }
        val mean = (sum / (gw * gh)).toInt()
        val brightThreshold = (mean + 28).coerceIn(115, 225)

        var minX = gw
        var maxX = 0
        var minY = gh
        var maxY = 0
        var brightCount = 0

        for (y in 4 until gh - 4) {
            for (x in 4 until gw - 4) {
                if (grid[y * gw + x] >= brightThreshold) {
                    brightCount++
                    if (x < minX) minX = x
                    if (x > maxX) maxX = x
                    if (y < minY) minY = y
                    if (y > maxY) maxY = y
                }
            }
        }

        val areaRatio = brightCount.toFloat() / (gw * gh)
        val boxW = maxX - minX
        val boxH = maxY - minY
        if (areaRatio < 0.14f || areaRatio > 0.88f || boxW < 18 || boxH < 14) {
            return null
        }

        return NormalizedRect(
            left = (minX.toFloat() / gw).coerceIn(0.05f, 0.35f),
            top = (minY.toFloat() / gh).coerceIn(0.05f, 0.35f),
            right = (maxX.toFloat() / gw).coerceIn(0.65f, 0.95f),
            bottom = (maxY.toFloat() / gh).coerceIn(0.65f, 0.95f)
        )
    }

    fun applyFilter(source: Bitmap, filter: CameraFilter): Bitmap {
        val values = filter.matrix ?: return source
        val result = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)
        val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            colorFilter = ColorMatrixColorFilter(ColorMatrix(values))
        }
        canvas.drawBitmap(source, 0f, 0f, paint)
        return result
    }

    fun enhanceDocumentBitmap(source: Bitmap, bounds: NormalizedRect?): Bitmap {
        val cropped = if (bounds != null) {
            val l = (bounds.left * source.width).toInt().coerceIn(0, source.width - 20)
            val t = (bounds.top * source.height).toInt().coerceIn(0, source.height - 20)
            val r = (bounds.right * source.width).toInt().coerceIn(l + 10, source.width)
            val b = (bounds.bottom * source.height).toInt().coerceIn(t + 10, source.height)
            Bitmap.createBitmap(source, l, t, r - l, b - t)
        } else source

        val out = Bitmap.createBitmap(cropped.width, cropped.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix().apply {
            setSaturation(0.15f)
            val contrast = 1.45f
            val brightness = -18f
            postConcat(
                ColorMatrix(
                    floatArrayOf(
                        contrast, 0f, 0f, 0f, brightness,
                        0f, contrast, 0f, 0f, brightness,
                        0f, 0f, contrast, 0f, brightness,
                        0f, 0f, 0f, 1f, 0f
                    )
                )
            )
        }
        val paint = Paint().apply { colorFilter = ColorMatrixColorFilter(cm) }
        canvas.drawBitmap(cropped, 0f, 0f, paint)
        if (cropped != source) cropped.recycle()
        return out
    }

    fun applyNightBoost(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        val cm = ColorMatrix(
            floatArrayOf(
                1.18f, 0f, 0f, 0f, 14f,
                0f, 1.18f, 0f, 0f, 14f,
                0f, 0f, 1.20f, 0f, 16f,
                0f, 0f, 0f, 1f, 0f
            )
        )
        canvas.drawBitmap(source, 0f, 0f, Paint().apply { colorFilter = ColorMatrixColorFilter(cm) })
        return out
    }

    fun applyPortraitVignetteFallback(source: Bitmap): Bitmap {
        val out = Bitmap.createBitmap(source.width, source.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(out)
        canvas.drawBitmap(source, 0f, 0f, null)

        val cx = source.width / 2f
        val cy = source.height * 0.46f
        val radius = min(source.width, source.height) * 0.62f
        val vignettePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = RadialGradient(
                cx, cy, radius * 1.18f,
                intArrayOf(Color.TRANSPARENT, Color.TRANSPARENT, Color.argb(105, 8, 12, 18)),
                floatArrayOf(0f, 0.58f, 1f),
                Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, source.width.toFloat(), source.height.toFloat(), vignettePaint)
        return out
    }

    /**
     * Stitches multiple captured frames horizontally with alpha feathering for a real wide panorama.
     */
    fun stitchPanorama(frames: List<Bitmap>): Bitmap? {
        if (frames.isEmpty()) return null
        if (frames.size == 1) return frames.first()

        val targetHeight = frames.minOf { it.height }.coerceAtMost(1440)
        val scaled = frames.map { bmp ->
            if (bmp.height == targetHeight) bmp
            else {
                val newW = max(1, (bmp.width.toFloat() * targetHeight / bmp.height).toInt())
                Bitmap.createScaledBitmap(bmp, newW, targetHeight, true)
            }
        }

        val overlapFraction = 0.22f
        val stepWidths = scaled.mapIndexed { idx, bmp ->
            if (idx == 0) bmp.width
            else (bmp.width * (1f - overlapFraction)).toInt().coerceAtLeast(1)
        }
        val totalWidth = stepWidths.sum().coerceAtMost(8192)
        val result = Bitmap.createBitmap(totalWidth, targetHeight, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(result)

        var xOffset = 0
        scaled.forEachIndexed { idx, bmp ->
            if (idx == 0) {
                canvas.drawBitmap(bmp, 0f, 0f, null)
                xOffset = bmp.width
            } else {
                val overlapW = (bmp.width * overlapFraction).toInt().coerceAtLeast(1)
                val drawX = (xOffset - overlapW).coerceAtLeast(0)

                val blended = Bitmap.createBitmap(bmp.width, targetHeight, Bitmap.Config.ARGB_8888)
                val bCanvas = Canvas(blended)
                bCanvas.drawBitmap(bmp, 0f, 0f, null)
                val maskPaint = Paint().apply {
                    xfermode = PorterDuffXfermode(PorterDuff.Mode.DST_IN)
                    shader = LinearGradient(
                        0f, 0f, overlapW.toFloat(), 0f,
                        Color.TRANSPARENT, Color.BLACK,
                        Shader.TileMode.CLAMP
                    )
                }
                bCanvas.drawRect(0f, 0f, overlapW.toFloat(), targetHeight.toFloat(), maskPaint)
                canvas.drawBitmap(blended, drawX.toFloat(), 0f, null)
                blended.recycle()
                xOffset = drawX + bmp.width
            }
        }

        scaled.forEachIndexed { i, bmp -> if (bmp !== frames[i]) bmp.recycle() }
        return result
    }

    fun decodeRotatedBitmap(bytes: ByteArray, rotationDegrees: Int, mirrorHorizontal: Boolean): Bitmap? {
        val raw = BitmapFactory.decodeByteArray(bytes, 0, bytes.size) ?: return null
        if (rotationDegrees == 0 && !mirrorHorizontal) return raw
        val matrix = Matrix().apply {
            if (rotationDegrees != 0) postRotate(rotationDegrees.toFloat())
            if (mirrorHorizontal) postScale(-1f, 1f)
        }
        return Bitmap.createBitmap(raw, 0, 0, raw.width, raw.height, matrix, true).also {
            if (it !== raw) raw.recycle()
        }
    }
}
