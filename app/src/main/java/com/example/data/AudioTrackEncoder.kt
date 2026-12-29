package com.example.data

import android.media.MediaCodec
import android.media.MediaCodecInfo
import android.media.MediaFormat
import android.media.MediaMuxer
import android.util.Log
import java.io.File
import java.nio.ByteBuffer
import java.nio.ByteOrder

private const val TAG = "AudioTrackEncoder"

/**
 * Encodes raw mono 16-bit PCM (from .wav voiceovers or synthesized background music)
 * into a standard AAC-LC (.m4a) file so MediaMuxer can embed audio directly into exported MP4s.
 */
object AudioTrackEncoder {

    fun encodePcmToM4a(
        samples: ShortArray,
        sampleRate: Int,
        outputM4a: File,
        bitrate: Int = 96_000
    ): Result<File> {
        if (samples.isEmpty()) {
            return Result.failure(IllegalArgumentException("PCM audio is empty."))
        }
        val safeRate = sampleRate.coerceIn(16_000, 48_000)
        outputM4a.parentFile?.mkdirs()
        if (outputM4a.exists()) outputM4a.delete()

        var encoder: MediaCodec? = null
        var muxer: MediaMuxer? = null
        var muxerStarted = false
        var audioTrackIndex = -1

        return try {
            val format = MediaFormat.createAudioFormat(
                MediaFormat.MIMETYPE_AUDIO_AAC,
                safeRate,
                1
            ).apply {
                setInteger(MediaFormat.KEY_AAC_PROFILE, MediaCodecInfo.CodecProfileLevel.AACObjectLC)
                setInteger(MediaFormat.KEY_BIT_RATE, bitrate)
                setInteger(MediaFormat.KEY_MAX_INPUT_SIZE, 16_384)
            }

            encoder = MediaCodec.createEncoderByType(MediaFormat.MIMETYPE_AUDIO_AAC)
            encoder.configure(format, null, null, MediaCodec.CONFIGURE_FLAG_ENCODE)
            encoder.start()

            muxer = MediaMuxer(outputM4a.absolutePath, MediaMuxer.OutputFormat.MUXER_OUTPUT_MPEG_4)
            val bufferInfo = MediaCodec.BufferInfo()
            var sampleCursor = 0
            var inputDone = false
            var outputDone = false
            var lastPtsUs = -1L
            var outputFormat: MediaFormat? = null
            var emptyDrains = 0

            while (!outputDone && emptyDrains < 200) {
                if (!inputDone) {
                    val inIdx = encoder.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = encoder.getInputBuffer(inIdx)
                        if (inBuf != null) {
                            inBuf.clear()
                            val maxSamples = (inBuf.remaining() / 2).coerceAtLeast(1)
                            val remaining = samples.size - sampleCursor
                            if (remaining <= 0) {
                                val eosPts = (sampleCursor.toLong() * 1_000_000L) / safeRate
                                encoder.queueInputBuffer(
                                    inIdx,
                                    0,
                                    0,
                                    eosPts,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                inputDone = true
                            } else {
                                val count = minOf(maxSamples, remaining)
                                val shortBuf = inBuf.order(ByteOrder.LITTLE_ENDIAN)
                                for (i in 0 until count) {
                                    shortBuf.putShort(samples[sampleCursor + i])
                                }
                                val ptsUs = (sampleCursor.toLong() * 1_000_000L) / safeRate
                                sampleCursor += count
                                encoder.queueInputBuffer(inIdx, 0, count * 2, ptsUs, 0)
                            }
                        }
                    }
                }

                val outIdx = encoder.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIdx == MediaCodec.INFO_TRY_AGAIN_LATER -> {
                        if (inputDone) emptyDrains++
                    }
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        outputFormat = encoder.outputFormat
                        if (!muxerStarted && outputFormat != null) {
                            audioTrackIndex = muxer.addTrack(outputFormat)
                            muxer.start()
                            muxerStarted = true
                        }
                    }
                    outIdx >= 0 -> {
                        emptyDrains = 0
                        val outBuf = encoder.getOutputBuffer(outIdx)
                        val isConfig = (bufferInfo.flags and MediaCodec.BUFFER_FLAG_CODEC_CONFIG) != 0
                        if (outBuf != null && bufferInfo.size > 0 && !isConfig) {
                            if (!muxerStarted) {
                                val fmt = outputFormat ?: encoder.outputFormat
                                audioTrackIndex = muxer.addTrack(fmt)
                                muxer.start()
                                muxerStarted = true
                            }
                            if (audioTrackIndex >= 0) {
                                val safePts = maxOf(bufferInfo.presentationTimeUs, lastPtsUs + 1L)
                                lastPtsUs = safePts
                                bufferInfo.presentationTimeUs = safePts
                                outBuf.position(bufferInfo.offset)
                                outBuf.limit(bufferInfo.offset + bufferInfo.size)
                                muxer.writeSampleData(audioTrackIndex, outBuf, bufferInfo)
                            }
                        }
                        encoder.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (!muxerStarted || !outputM4a.exists() || outputM4a.length() < 128L) {
                Result.failure(IllegalStateException("AAC encoder produced an empty audio file."))
            } else {
                Result.success(outputM4a)
            }
        } catch (e: Exception) {
            Log.w(TAG, "PCM-to-AAC encode failed: ${e.message}")
            runCatching { outputM4a.delete() }
            Result.failure(e)
        } finally {
            runCatching { encoder?.stop() }
            runCatching { encoder?.release() }
            runCatching {
                if (muxerStarted) muxer?.stop()
                muxer?.release()
            }
        }
    }
}
