package com.example.data

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.nio.ByteOrder
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.sqrt

private const val TAG = "VoiceSampleMatcher"
private const val PREFS_NAME = "newsreel_voice_matcher_prefs"

data class MatchedVoiceSignature(
    val sampleFileName: String,
    val sampleDurationMs: Long,
    val estimatedPitchHz: Int,
    val rmsEnergy: Float,
    val toneLabel: String,
    val matchedVoiceId: String,
    val matchedVoiceName: String,
    val tunedDevicePitch: Float,
    val tunedPaceFactor: Float,
    val summaryReason: String,
    val analyzedAtMs: Long
)

/**
 * 100% free on-device voice sample analyzer & audio decoder.
 * Decodes recorded M4A/MP3/WAV clips via Android MediaExtractor/MediaCodec,
 * estimates fundamental pitch (F0 Hz) via autocorrelation, matches the closest
 * built-in Tamil/English voice profile, and converts recorded mic audio to WAV
 * so it can pass directly through BroadcastAudioMixer (-14 LUFS, ducked BGM, SFX).
 */
class VoiceSampleMatcher(private val context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadSavedSignature(): MatchedVoiceSignature? {
        val voiceId = prefs.getString("matchedVoiceId", null) ?: return null
        val fileName = prefs.getString("sampleFileName", "").orEmpty()
        return MatchedVoiceSignature(
            sampleFileName = fileName,
            sampleDurationMs = prefs.getLong("sampleDurationMs", 0L),
            estimatedPitchHz = prefs.getInt("estimatedPitchHz", 140),
            rmsEnergy = prefs.getFloat("rmsEnergy", 0.12f),
            toneLabel = prefs.getString("toneLabel", "Warm Voice").orEmpty(),
            matchedVoiceId = voiceId,
            matchedVoiceName = prefs.getString("matchedVoiceName", "Matched Voice").orEmpty(),
            tunedDevicePitch = prefs.getFloat("tunedDevicePitch", 1.0f),
            tunedPaceFactor = prefs.getFloat("tunedPaceFactor", 1.03f),
            summaryReason = prefs.getString("summaryReason", "").orEmpty(),
            analyzedAtMs = prefs.getLong("analyzedAtMs", 0L)
        )
    }

    fun saveSignature(sig: MatchedVoiceSignature) {
        prefs.edit()
            .putString("sampleFileName", sig.sampleFileName)
            .putLong("sampleDurationMs", sig.sampleDurationMs)
            .putInt("estimatedPitchHz", sig.estimatedPitchHz)
            .putFloat("rmsEnergy", sig.rmsEnergy)
            .putString("toneLabel", sig.toneLabel)
            .putString("matchedVoiceId", sig.matchedVoiceId)
            .putString("matchedVoiceName", sig.matchedVoiceName)
            .putFloat("tunedDevicePitch", sig.tunedDevicePitch)
            .putFloat("tunedPaceFactor", sig.tunedPaceFactor)
            .putString("summaryReason", sig.summaryReason)
            .putLong("analyzedAtMs", sig.analyzedAtMs)
            .apply()
    }

    fun clearSignature() {
        prefs.edit().clear().apply()
    }

    suspend fun analyzeSample(audioFile: File): Result<MatchedVoiceSignature> = withContext(Dispatchers.IO) {
        if (!audioFile.exists() || audioFile.length() < 512L) {
            return@withContext Result.failure(IllegalArgumentException("Voice sample is missing or too short."))
        }
        runCatching {
            val decoded = decodeAudioToMonoPcm(audioFile, maxSeconds = 20)
                ?: throw IllegalStateException("Could not decode audio format. Try recording via mic or importing WAV/M4A/MP3.")
            val sampleRate = decoded.first
            val samples = decoded.second
            if (samples.size < sampleRate / 2) {
                throw IllegalStateException("Sample is too short. Please record at least 2–10 seconds.")
            }

            val f0Hz = estimateMedianPitchHz(samples, sampleRate)
            val rms = computeRms(samples)
            val durationMs = ((samples.size.toLong() * 1000L) / sampleRate).coerceAtLeast(1000L)
            val speechDensity = computeVoicedRatio(samples)

            val (toneLabel, matchedVoice, tunedPitch) = when {
                f0Hz < 125 -> Triple(
                    "Deep Mature Male (~$f0Hz Hz)",
                    NeuralVoiceCatalog.voices.first { it.id == "master_karun" },
                    ((f0Hz / 135f) * 0.90f).coerceIn(0.80f, 0.95f)
                )
                f0Hz < 160 -> Triple(
                    "Warm Mid Male (~$f0Hz Hz)",
                    NeuralVoiceCatalog.voices.first { it.id == "karthik_anchor" },
                    ((f0Hz / 155f) * 0.97f).coerceIn(0.88f, 1.04f)
                )
                f0Hz < 195 -> Triple(
                    "Brisk Light / Youth (~$f0Hz Hz)",
                    NeuralVoiceCatalog.voices.first { it.id == "arjun_brisk" },
                    ((f0Hz / 180f) * 1.02f).coerceIn(0.95f, 1.12f)
                )
                f0Hz < 235 -> Triple(
                    "Warm Female (~$f0Hz Hz)",
                    NeuralVoiceCatalog.voices.first { it.id == "divya_friendly" },
                    ((f0Hz / 215f) * 1.07f).coerceIn(1.00f, 1.18f)
                )
                else -> Triple(
                    "Bright High Female (~$f0Hz Hz)",
                    NeuralVoiceCatalog.voices.first { it.id == "ananya_news" },
                    ((f0Hz / 250f) * 1.12f).coerceIn(1.04f, 1.24f)
                )
            }

            val paceFactor = when {
                speechDensity > 0.72f -> 1.09f
                speechDensity > 0.56f -> 1.04f
                else -> 0.98f
            }

            val reason = "Matched $toneLabel → ${matchedVoice.displayName} (pitch ${String.format("%.2f", tunedPitch)}x, pace ${String.format("%.2f", paceFactor)}x)"
            val signature = MatchedVoiceSignature(
                sampleFileName = audioFile.name,
                sampleDurationMs = durationMs,
                estimatedPitchHz = f0Hz,
                rmsEnergy = rms,
                toneLabel = toneLabel,
                matchedVoiceId = matchedVoice.id,
                matchedVoiceName = matchedVoice.displayName,
                tunedDevicePitch = tunedPitch,
                tunedPaceFactor = paceFactor,
                summaryReason = reason,
                analyzedAtMs = System.currentTimeMillis()
            )
            saveSignature(signature)
            signature
        }
    }

    /**
     * Decodes a recorded mic file (M4A/MP3/AAC/WAV) into a clean 24 kHz mono WAV
     * so it can run directly through BroadcastAudioMixer (ducked BGM + SFX + -14 LUFS).
     */
    suspend fun convertAnyAudioToBroadcastWav(
        inputFile: File,
        outputWavFile: File,
        targetSampleRate: Int = 24_000
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        runCatching {
            val decoded = decodeAudioToMonoPcm(inputFile, maxSeconds = 600)
                ?: throw IllegalStateException("Could not decode recorded audio track.")
            val (srcRate, samples) = decoded
            val outSamples = if (srcRate == targetSampleRate) samples else resampleLinear(samples, srcRate, targetSampleRate)
            // Apply subtle 80Hz high-pass DC/rumble removal for clean mic broadcast sound
            val cleaned = applyHighPassRumbleFilter(outSamples)
            SkitAudioStitcher.writeMonoWav(outputWavFile, cleaned, targetSampleRate)
            val durMs = ((cleaned.size.toLong() * 1000L) / targetSampleRate).coerceAtLeast(1000L)
            outputWavFile to durMs
        }
    }

    private fun decodeAudioToMonoPcm(file: File, maxSeconds: Int): Pair<Int, ShortArray>? {
        // Fast path for PCM WAV files
        if (file.extension.equals("wav", ignoreCase = true)) {
            SkitAudioStitcher.readWavToMonoSamples(file)?.let { return it }
        }

        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        return try {
            extractor.setDataSource(file.absolutePath)
            var trackIndex = -1
            var format: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val tf = extractor.getTrackFormat(i)
                val mime = tf.getString(MediaFormat.KEY_MIME).orEmpty()
                if (mime.startsWith("audio/")) {
                    trackIndex = i
                    format = tf
                    break
                }
            }
            if (trackIndex < 0 || format == null) return null

            extractor.selectTrack(trackIndex)
            val mime = format.getString(MediaFormat.KEY_MIME) ?: return null
            val sampleRate = format.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceIn(8000, 48000)
            val channelCount = if (format.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                format.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            } else 1
            val maxSamples = sampleRate * maxSeconds

            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(format, null, null, 0)
            codec.start()

            val bufferInfo = MediaCodec.BufferInfo()
            val collected = ArrayList<Short>(sampleRate * 8)
            var inputDone = false
            var outputDone = false

            while (!outputDone && collected.size < maxSamples) {
                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(10_000L)
                    if (inIdx >= 0) {
                        val inBuf = codec.getInputBuffer(inIdx) ?: continue
                        val read = extractor.readSampleData(inBuf, 0)
                        if (read < 0) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, read, extractor.sampleTime, 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                if (outIdx >= 0) {
                    val outBuf = codec.getOutputBuffer(outIdx)
                    if (outBuf != null && bufferInfo.size > 0) {
                        outBuf.position(bufferInfo.offset)
                        outBuf.limit(bufferInfo.offset + bufferInfo.size)
                        outBuf.order(ByteOrder.LITTLE_ENDIAN)
                        val shortBuf = outBuf.asShortBuffer()
                        val count = shortBuf.remaining()
                        var i = 0
                        while (i + channelCount <= count && collected.size < maxSamples) {
                            var sum = 0
                            for (c in 0 until channelCount) {
                                sum += shortBuf.get(i + c).toInt()
                            }
                            collected.add((sum / channelCount).toShort())
                            i += channelCount
                        }
                    }
                    codec.releaseOutputBuffer(outIdx, false)
                    if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                        outputDone = true
                    }
                } else if (outIdx == MediaCodec.INFO_TRY_AGAIN_LATER && inputDone) {
                    break
                }
            }

            if (collected.isEmpty()) null else sampleRate to ShortArray(collected.size) { collected[it] }
        } catch (e: Exception) {
            Log.e(TAG, "Failed decoding audio sample", e)
            null
        } finally {
            runCatching { codec?.stop() }
            runCatching { codec?.release() }
            runCatching { extractor.release() }
        }
    }

    private fun estimateMedianPitchHz(samples: ShortArray, sampleRate: Int): Int {
        val frameSize = (sampleRate * 0.04).toInt().coerceIn(256, 2048) // 40ms window
        val minLag = (sampleRate / 320).coerceAtLeast(10) // 320 Hz ceiling
        val maxLag = (sampleRate / 75).coerceAtLeast(minLag + 10) // 75 Hz floor
        val pitches = mutableListOf<Int>()

        var offset = 0
        while (offset + frameSize < samples.size && pitches.size < 80) {
            val energy = frameEnergy(samples, offset, frameSize)
            if (energy > 0.025f) {
                var bestLag = -1
                var bestCorr = 0.0
                for (lag in minLag..maxLag) {
                    if (offset + lag + frameSize / 2 >= samples.size) break
                    var corr = 0.0
                    var normA = 0.0
                    var normB = 0.0
                    var i = 0
                    while (i < frameSize / 2) {
                        val a = samples[offset + i].toDouble()
                        val b = samples[offset + i + lag].toDouble()
                        corr += a * b
                        normA += a * a
                        normB += b * b
                        i += 2
                    }
                    val denom = sqrt(normA * normB)
                    val score = if (denom > 1.0) corr / denom else 0.0
                    if (score > bestCorr) {
                        bestCorr = score
                        bestLag = lag
                    }
                }
                if (bestLag > 0 && bestCorr > 0.42) {
                    pitches.add((sampleRate.toFloat() / bestLag.toFloat()).roundToInt())
                }
            }
            offset += frameSize
        }

        if (pitches.isEmpty()) return 148
        pitches.sort()
        return pitches[pitches.size / 2].coerceIn(85, 300)
    }

    private fun frameEnergy(samples: ShortArray, start: Int, len: Int): Float {
        var sum = 0.0
        val end = (start + len).coerceAtMost(samples.size)
        for (i in start until end) {
            val v = samples[i] / 32768.0
            sum += v * v
        }
        return sqrt(sum / (end - start).coerceAtLeast(1)).toFloat()
    }

    private fun computeRms(samples: ShortArray): Float = frameEnergy(samples, 0, samples.size)

    private fun computeVoicedRatio(samples: ShortArray): Float {
        var active = 0
        for (s in samples) {
            if (abs(s.toInt()) > 750) active++
        }
        return active.toFloat() / samples.size.coerceAtLeast(1).toFloat()
    }

    private fun applyHighPassRumbleFilter(samples: ShortArray): ShortArray {
        val out = ShortArray(samples.size)
        var prevIn = 0f
        var prevOut = 0f
        val alpha = 0.975f
        for (i in samples.indices) {
            val x = samples[i].toFloat()
            val y = alpha * (prevOut + x - prevIn)
            prevIn = x
            prevOut = y
            out[i] = y.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        val outLen = ((input.size.toLong() * toRate) / fromRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = fromRate.toDouble() / toRate.toDouble()
        for (i in 0 until outLen) {
            val pos = i * ratio
            val i0 = pos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
            val frac = pos - i0
            out[i] = (input[i0] + (input[i1] - input[i0]) * frac).toInt().toShort()
        }
        return out
    }
}
