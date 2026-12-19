package com.example.camera

import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMuxer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteBuffer

object VideoMergeHelper {

    /**
     * Merges sequentially recorded MP4 camera segments into one continuous MP4 file
     * while maintaining monotonically increasing timestamps for video and audio tracks.
     */
    suspend fun mergeSegments(segments: List<File>, outputFile: File): Boolean = withContext(Dispatchers.IO) {
        val validSegments = segments.filter { it.exists() && it.length() > 0L }
        if (validSegments.isEmpty()) return@withContext false
        if (validSegments.size == 1) {
            return@withContext runCatching {
                validSegments.first().copyTo(outputFile, overwrite = true)
                true
            }.getOrDefault(false)
        }

        var muxer: MediaMuxer? = null
        try {
            if (outputFile.exists()) outputFile.delete()
            muxer = MediaMuxer(outputFile.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)

            val firstExtractor = MediaExtractor()
            firstExtractor.setDataSource(validSegments.first().absolutePath)
            var videoTrackIndex = -1
            var audioTrackIndex = -1
            for (i in 0 until firstExtractor.trackCount) {
                val fmt = firstExtractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("video/") && videoTrackIndex == -1) {
                    videoTrackIndex = muxer.addTrack(fmt)
                } else if (mime.startsWith("audio/") && audioTrackIndex == -1) {
                    audioTrackIndex = muxer.addTrack(fmt)
                }
            }
            firstExtractor.release()

            if (videoTrackIndex == -1) {
                return@withContext false
            }

            muxer.start()
            val buffer = ByteBuffer.allocate(1024 * 1024)
            val bufferInfo = MediaCodec.BufferInfo()
            var videoTimeOffsetUs = 0L
            var audioTimeOffsetUs = 0L

            for (segment in validSegments) {
                val extractor = MediaExtractor()
                try {
                    extractor.setDataSource(segment.absolutePath)
                    var segVideoTrack = -1
                    var segAudioTrack = -1
                    for (i in 0 until extractor.trackCount) {
                        val mime = extractor.getTrackFormat(i).getString(MediaFormat.KEY_MIME) ?: continue
                        if (mime.startsWith("video/") && segVideoTrack == -1) segVideoTrack = i
                        if (mime.startsWith("audio/") && segAudioTrack == -1) segAudioTrack = i
                    }

                    // Copy video frames
                    var maxVideoPts = 0L
                    if (segVideoTrack >= 0) {
                        extractor.selectTrack(segVideoTrack)
                        while (true) {
                            bufferInfo.size = extractor.readSampleData(buffer, 0)
                            if (bufferInfo.size < 0) break
                            val sampleTime = extractor.sampleTime
                            if (sampleTime > maxVideoPts) maxVideoPts = sampleTime
                            bufferInfo.presentationTimeUs = videoTimeOffsetUs + sampleTime
                            bufferInfo.flags = extractor.sampleFlags
                            bufferInfo.offset = 0
                            muxer.writeSampleData(videoTrackIndex, buffer, bufferInfo)
                            extractor.advance()
                        }
                        extractor.unselectTrack(segVideoTrack)
                        videoTimeOffsetUs += maxVideoPts + 33_333L
                    }

                    // Copy audio frames if present
                    var maxAudioPts = 0L
                    if (segAudioTrack >= 0 && audioTrackIndex >= 0) {
                        extractor.selectTrack(segAudioTrack)
                        while (true) {
                            bufferInfo.size = extractor.readSampleData(buffer, 0)
                            if (bufferInfo.size < 0) break
                            val sampleTime = extractor.sampleTime
                            if (sampleTime > maxAudioPts) maxAudioPts = sampleTime
                            bufferInfo.presentationTimeUs = audioTimeOffsetUs + sampleTime
                            bufferInfo.flags = extractor.sampleFlags
                            bufferInfo.offset = 0
                            muxer.writeSampleData(audioTrackIndex, buffer, bufferInfo)
                            extractor.advance()
                        }
                        extractor.unselectTrack(segAudioTrack)
                        audioTimeOffsetUs += maxAudioPts + 23_220L
                    } else if (audioTrackIndex >= 0) {
                        audioTimeOffsetUs = videoTimeOffsetUs
                    }
                } finally {
                    extractor.release()
                }
            }

            muxer.stop()
            muxer.release()
            muxer = null
            outputFile.exists() && outputFile.length() > 0L
        } catch (_: Exception) {
            runCatching { muxer?.release() }
            // Fallback to keeping the largest valid recorded segment
            runCatching {
                val largest = validSegments.maxByOrNull { it.length() } ?: return@withContext false
                largest.copyTo(outputFile, overwrite = true)
                true
            }.getOrDefault(false)
        }
    }
}
