package com.example.camera

import android.graphics.Bitmap
import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

object TimelapseEncoder {

    /**
     * Encodes captured timelapse Bitmap frames into a real H.264/AVC MP4 video file using MediaCodec + MediaMuxer.
     */
    suspend fun encodeFramesToMp4(
        frames: List<Bitmap>,
        outputFile: File,
        fps: Int = 24
    ): Boolean = withContext(Dispatchers.IO) {
        if (frames.isEmpty()) return@withContext false
        val first = frames.first()
        val width = (first.width.coerceAtMost(1280) / 16) * 16
        val height = (first.height.coerceAtMost(720) / 16) * 16
        if (width < 16 || height < 16) return@withContext false

        var codec: MediaCodec? = null
        var muxer: MediaMuxer? = null
        try {
            if (outputFile.exists()) outputFile.delete()
            val format = MediaFormat.createVideoFormat(MediaFormat.MIMETYPE_VIDEO_AVC, width, height).apply {
                setInteger(MediaFormat.KEY_COLOR_FORMAT, MediaCodecInfo.CodecCapabilities.COLOR_FormatYUV420Flexible)
                setInteger(MediaFormat.KEY_BIT_RATE, 4_000_000)
                setInteger(MediaFormat.KEY_FRAME_RATE, fps)
                setInteger(MediaFormat.KEY_I_FRAME_INTERVAL, 1)
            }

            codec = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_VIDEO_AVC)
            codec.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            codec.start()

            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            var trackIndex = -1
            var muxerStarted = false
            val bufferInfo = MediaCodec.BufferInfo()
            val frameDurationUs = 1_000_000L / fps

            frames.forEachIndexed { idx, raw ->
                val scaled = if (raw.width == width && raw.height == height) raw
                else Bitmap.createScaledBitmap(raw, width, height, true)
                val yuv = bitmapToNv21(scaled)
                if (scaled !== raw) scaled.recycle()

                val inputIdx = codec.dequeueInputBuffer(10_000L)
                if (inputIdx >= 0) {
                    val inputBuf = codec.getInputBuffer(inputIdx)
                    inputBuf?.clear()
                    inputBuf?.put(yuv)
                    codec.queueInputBuffer(inputIdx, 0, yuv.size, idx * frameDurationUs, 0)
                }

                drainEncoder(codec, muxer, bufferInfo, false, { trackIndex }, { ti ->
                    trackIndex = ti
                    muxerStarted = true
                }, { muxerStarted })
            }

            // Signal end of stream
            val eosIdx = codec.dequeueInputBuffer(10_000L)
            if (eosIdx >= 0) {
                codec.queueInputBuffer(eosIdx, 0, 0, frames.size * frameDurationUs, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
            }
            drainEncoder(codec, muxer, bufferInfo, true, { trackIndex }, { ti ->
                trackIndex = ti
                muxerStarted = true
            }, { muxerStarted })

            if (muxerStarted) muxer.stop()
            muxer.release()
            muxer = null
            codec.stop()
            codec.release()
            codec = null
            outputFile.exists() && outputFile.length() > 0L
        } catch (_: Exception) {
            runCatching { codec?.stop(); codec?.release() }
            runCatching { muxer?.release() }
            false
        }
    }

    private fun drainEncoder(
        codec: MediaCodec,
        muxer: MediaMuxer,
        bufferInfo: MediaCodec.BufferInfo,
        endOfStream: Boolean,
        getTrackIndex: () -> Int,
        onTrackAdded: (Int) -> Unit,
        isMuxerStarted: () -> Boolean
    ) {
        var attempts = 0
        while (attempts < 40) {
            val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
            when {
                outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                    if (!endOfStream) return
                    attempts++
                }
                outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                    if (!isMuxerStarted()) {
                        val track = muxer.addTrack(codec.outputFormat)
                        muxer.start()
                        onTrackAdded(track)
                    }
                }
                outIdx >= 0 -> {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0 && isMuxerStarted() &&
                        (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) == 0
                    ) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        muxer.writeSampleData(getTrackIndex(), outBuf, bufferInfo)
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) return
                }
            }
        }
    }

    private fun bitmapToNv21(bitmap: Bitmap): ByteArray {
        val w = bitmap.width
        val h = bitmap.height
        val argb = IntArray(w * h)
        bitmap.getPixels(argb, 0, w, 0, 0, w, h)
        val yuv = ByteArray(w * h * 3 / 2)
        var yIndex = 0
        var uvIndex = w * h

        for (j in 0 until h) {
            for (i in 0 until w) {
                val c = argb[j * w + i]
                val r = (c shr 16) and 0xFF
                val g = (c shr 8) and 0xFF
                val b = c and 0xFF

                val y = ((66 * r + 129 * g + 25 * b + 128) shr 8) + 16
                yuv[yIndex++] = y.coerceIn(0, 255).toByte()

                if (j % 2 == 0 && i % 2 == 0 && uvIndex + 1 < yuv.size) {
                    val u = ((-38 * r - 74 * g + 112 * b + 128) shr 8) + 128
                    val v = ((112 * r - 94 * g - 18 * b + 128) shr 8) + 128
                    yuv[uvIndex++] = u.coerceIn(0, 255).toByte()
                    yuv[uvIndex++] = v.coerceIn(0, 255).toByte()
                }
            }
        }
        return yuv
    }
}
