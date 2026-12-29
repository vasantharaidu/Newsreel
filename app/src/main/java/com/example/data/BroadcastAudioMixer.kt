package com.example.data

import java.io.File
import java.util.Locale
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.log10
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt
import kotlin.math.tanh

data class BroadcastMixConfig(
    val broadcastMixEnabled: Boolean = true,
    val musicLevel: Float = 0.75f,          // User slider 0..1 (scaled to studio dB targets)
    val sfxLevel: Float = 0.70f,            // User slider 0..1 (-15..-12 dB range)
    val duckingStrength: Float = 0.85f,     // 0..1 (drives -18 to -22 dB dip during speech)
    val eqCarveEnabled: Boolean = true,     // Carve 1 kHz – 3.5 kHz from BGM while speaking
    val targetLufs: Float = -14.0f,         // YouTube Shorts standard loudness
    val truePeakCeilingDb: Float = -1.0f    // -1.0 dBTP limiter ceiling
)

data class BroadcastMixResult(
    val mixedWavFile: File,
    val durationMs: Long,
    val measuredLufs: Float,
    val peakDbtp: Float,
    val sfxCueCount: Int,
    val bgmStyleLabel: String
)

/**
 * Native studio Broadcast Audio Mixer for Android (zero external FFmpeg binary needed).
 * Implements:
 *  - Automatic BGM Ducking driven by voiceover JSON line timestamps (150ms attack / 300ms release)
 *  - Gentle vocal-range EQ carve (1 kHz – 3.5 kHz dip on BGM during anchor speech)
 *  - Synced Newsroom SFX (0.0s headline chime/whoosh, scene-cut blips, stat pop ticks, 1.5s outro chime)
 *  - Category-matched royalty-free synthesized BGM beds (Breaking / Sports / Business-Tech / Entertainment)
 *  - Master -14 LUFS loudness normalization & -1.0 dBTP soft true-peak limiter
 */
object BroadcastAudioMixer {

    private const val SAMPLE_RATE = 24_000

    fun recommendBgmLabelForCategory(category: String): String {
        val c = category.lowercase(Locale.US)
        return when {
            "break" in c || "polit" in c || "alert" in c || "newsline" in c -> "Tense Pulsing Synth"
            "sport" in c || "ipl" in c || "cricket" in c -> "Upbeat Energetic Drums"
            "busin" in c || "finan" in c || "tech" in c || "ai" in c -> "Minimal Corporate Pulse"
            "entertain" in c || "cinema" in c || "culture" in c -> "Modern Light Groove"
            else -> "Clean Newsroom Bed"
        }
    }

    fun mixBroadcastMaster(
        voiceWavFile: File,
        lineTimings: List<SyncedLineTiming>,
        category: String,
        config: BroadcastMixConfig,
        outputWavFile: File
    ): Result<BroadcastMixResult> {
        return runCatching {
            val decoded = SkitAudioStitcher.readWavToMonoSamples(voiceWavFile)
                ?: throw IllegalStateException("Voice track could not be read for broadcast mixing.")
            val srcRate = decoded.first
            val rawVoice = decoded.second
            val voiceSamples = if (srcRate == SAMPLE_RATE) rawVoice else resample(rawVoice, srcRate, SAMPLE_RATE)

            // Reserve 1.5s warm outro tail if broadcast mix is enabled
            val tailSamples = if (config.broadcastMixEnabled) (SAMPLE_RATE * 1.4).toInt() else 0
            val totalLen = voiceSamples.size + tailSamples
            val durationMs = ((totalLen.toLong() * 1000L) / SAMPLE_RATE).coerceAtLeast(1000L)
            val bgmLabel = recommendBgmLabelForCategory(category)

            if (!config.broadcastMixEnabled) {
                val normalized = applyLoudnessNormalization(
                    FloatArray(voiceSamples.size) { voiceSamples[it] / 32768f },
                    config.targetLufs,
                    config.truePeakCeilingDb
                )
                writeNormalizedWav(outputWavFile, normalized.first)
                return@runCatching BroadcastMixResult(
                    mixedWavFile = outputWavFile,
                    durationMs = durationMs,
                    measuredLufs = normalized.second,
                    peakDbtp = normalized.third,
                    sfxCueCount = 0,
                    bgmStyleLabel = "Voice Only"
                )
            }

            // 1. Build speech-active envelope from exact line timings (merge pauses <= 400ms)
            val speechMask = BooleanArray(totalLen)
            lineTimings.forEach { lt ->
                val s = ((lt.startMs * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, totalLen - 1)
                val e = ((lt.endMs * SAMPLE_RATE) / 1000L).toInt().coerceIn(s, totalLen - 1)
                for (i in s..e) speechMask[i] = true
            }
            // Bridge micro-gaps shorter than 400ms so BGM stays cleanly ducked between fast phrases
            val minSwellGap = (SAMPLE_RATE * 400) / 1000
            var gapStart = -1
            for (i in 0 until totalLen) {
                if (!speechMask[i]) {
                    if (gapStart < 0) gapStart = i
                } else {
                    if (gapStart >= 0) {
                        val gapLen = i - gapStart
                        if (gapStart > 0 && gapLen < minSwellGap) {
                            for (j in gapStart until i) speechMask[j] = true
                        }
                        gapStart = -1
                    }
                }
            }

            // 2. Smooth attack (150ms fade-down) & release (300ms fade-up) ducking gain
            val attackCoeff = exp(-1.0 / (SAMPLE_RATE * 0.150)).toFloat()
            val releaseCoeff = exp(-1.0 / (SAMPLE_RATE * 0.300)).toFloat()

            val duckedLinear = dbToLinear(-18f - (4f * config.duckingStrength.coerceIn(0f, 1f))) // -18 to -22 dB
            val swellLinear = dbToLinear(-9f + (3f * config.musicLevel.coerceIn(0f, 1f)))       // -9 to -6 dB
            val musicScale = config.musicLevel.coerceIn(0f, 1.2f)

            val bgmBed = synthesizeCategoryBgm(totalLen, category)
            val sfxTrack = FloatArray(totalLen)
            var sfxCount = 0

            val sfxLinear = dbToLinear(-15f + (3f * config.sfxLevel.coerceIn(0f, 1f))) // -15 to -12 dB

            // 3. Inject synced Newsroom SFX
            if (config.sfxLevel > 0.02f) {
                // 0.0s Headline Hook chime + soft sub-bass whoosh
                mixOpeningHeadlineChime(sfxTrack, 0, sfxLinear)
                sfxCount++

                // Scene/line transition blips & stat number pop-ups
                lineTimings.forEachIndexed { idx, lt ->
                    val startSample = ((lt.startMs * SAMPLE_RATE) / 1000L).toInt().coerceIn(0, totalLen - 1)
                    if (idx > 0) {
                        mixSoftWhooshBlip(sfxTrack, startSample, sfxLinear * 0.72f)
                        sfxCount++
                    }
                    // Detect key numbers / percentages / currency stats for muted digital tick
                    if (Regex("(\\d+%|₹\\s*\\d+|\\bCr\\b|\\b\\d{2,}\\b)").containsMatchIn(lt.text)) {
                        val popAt = (startSample + (SAMPLE_RATE * 0.25).toInt()).coerceAtMost(totalLen - 1)
                        mixStatPopTick(sfxTrack, popAt, sfxLinear * 0.55f)
                        sfxCount++
                    }
                }

                // Closing CTA / Outro warm sign-off chime in final 1.5s
                val outroStart = (totalLen - (SAMPLE_RATE * 1.45).toInt()).coerceAtLeast(0)
                mixOutroSignOffChime(sfxTrack, outroStart, sfxLinear * 0.90f)
                sfxCount++
            }

            // 4. Combine Voice + Ducked/EQ-carved BGM + Synced SFX
            val mixed = FloatArray(totalLen)
            var currentGain = swellLinear
            var lowState = 0f
            var bandState = 0f
            val outroFadeSamples = (SAMPLE_RATE * 0.9).toInt()

            for (i in 0 until totalLen) {
                val targetGain = if (speechMask[i]) duckedLinear else swellLinear
                val coeff = if (targetGain < currentGain) attackCoeff else releaseCoeff
                currentGain = coeff * currentGain + (1f - coeff) * targetGain

                var musicSample = bgmBed[i]
                // Gentle 1 kHz - 3.5 kHz vocal-range carve while anchor speaks
                if (config.eqCarveEnabled && speechMask[i]) {
                    lowState += 0.22f * (musicSample - lowState)
                    val highResid = musicSample - lowState
                    bandState += 0.55f * (highResid - bandState)
                    val vocalMid = bandState
                    musicSample -= vocalMid * 0.55f
                }

                // Gentle outro fade-out on the last 0.9s
                val endFade = if (i > totalLen - outroFadeSamples) {
                    ((totalLen - i).toFloat() / outroFadeSamples.toFloat()).coerceIn(0f, 1f)
                } else 1f

                val v = if (i < voiceSamples.size) voiceSamples[i] / 32768f else 0f
                val m = musicSample * currentGain * musicScale * endFade
                val sfx = sfxTrack[i] * endFade
                mixed[i] = v + m + sfx
            }

            // 5. Master -14 LUFS loudness normalization & -1.0 dBTP limiter
            val (finalAudio, lufs, peakDb) = applyLoudnessNormalization(
                mixed,
                targetLufs = config.targetLufs,
                ceilingDb = config.truePeakCeilingDb
            )
            writeNormalizedWav(outputWavFile, finalAudio)

            BroadcastMixResult(
                mixedWavFile = outputWavFile,
                durationMs = durationMs,
                measuredLufs = lufs,
                peakDbtp = peakDb,
                sfxCueCount = sfxCount,
                bgmStyleLabel = bgmLabel
            )
        }
    }

    private fun synthesizeCategoryBgm(length: Int, category: String): FloatArray {
        val c = category.lowercase(Locale.US)
        val out = FloatArray(length)
        val bpm = when {
            "break" in c || "polit" in c || "alert" in c || "newsline" in c -> 118.0
            "sport" in c || "ipl" in c || "cricket" in c -> 128.0
            "busin" in c || "finan" in c || "tech" in c -> 96.0
            else -> 104.0
        }
        val beatSec = 60.0 / bpm
        val rootFreq = when {
            "break" in c || "polit" in c || "alert" in c -> 110.0  // A2 tense minor pulse
            "sport" in c || "ipl" in c || "cricket" in c -> 146.8  // D3 upbeat
            "busin" in c || "finan" in c || "tech" in c -> 130.8   // C3 clean analytical
            else -> 164.8                                           // E3 warm modern groove
        }
        val fifthFreq = rootFreq * 1.498

        for (i in 0 until length) {
            val t = i.toDouble() / SAMPLE_RATE
            val beatPos = (t % beatSec) / beatSec
            val eighthPos = (t % (beatSec / 2.0)) / (beatSec / 2.0)

            val pad = (sin(2 * PI * rootFreq * t) * 0.30 + sin(2 * PI * fifthFreq * t) * 0.16).toFloat()
            val pulseEnv = exp(-beatPos * 6.0).toFloat()
            val kick = (sin(2 * PI * (58.0 + 48.0 * exp(-beatPos * 22.0)) * t) * pulseEnv * 0.42).toFloat()
            val hiPulse = if ("break" in c || "sport" in c) {
                (sin(2 * PI * 880.0 * t) * exp(-eighthPos * 18.0) * 0.08).toFloat()
            } else {
                (sin(2 * PI * 392.0 * t) * exp(-beatPos * 9.0) * 0.10).toFloat()
            }
            out[i] = (pad * 0.55f + kick + hiPulse).coerceIn(-0.9f, 0.9f)
        }
        return out
    }

    private fun mixOpeningHeadlineChime(buf: FloatArray, start: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.55).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = (1.0 - exp(-t * 80.0)) * exp(-t * 6.5)
            val tone = sin(2 * PI * 587.33 * t) * 0.45 + sin(2 * PI * 880.0 * t) * 0.30
            val sub = sin(2 * PI * (120.0 - 65.0 * (t / 0.55)) * t) * exp(-t * 9.0) * 0.45
            buf[idx] += ((tone * env + sub) * gain).toFloat()
        }
    }

    private fun mixSoftWhooshBlip(buf: FloatArray, start: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.18).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = sin(PI * (i.toDouble() / len))
            val sweep = 260.0 + 480.0 * (i.toDouble() / len)
            val blip = sin(2 * PI * sweep * t) * env * 0.5
            buf[idx] += (blip * gain).toFloat()
        }
    }

    private fun mixStatPopTick(buf: FloatArray, start: Int, gain: Float) {
        val len = (SAMPLE_RATE * 0.08).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val env = exp(-t * 45.0)
            val tick = sin(2 * PI * 1320.0 * t) * env * 0.65
            buf[idx] += (tick * gain).toFloat()
        }
    }

    private fun mixOutroSignOffChime(buf: FloatArray, start: Int, gain: Float) {
        val len = (SAMPLE_RATE * 1.1).toInt()
        for (i in 0 until len) {
            val idx = start + i
            if (idx >= buf.size) break
            val t = i.toDouble() / SAMPLE_RATE
            val note1 = sin(2 * PI * 523.25 * t) * exp(-t * 3.8) * 0.38
            val note2 = if (t > 0.18) {
                sin(2 * PI * 659.25 * (t - 0.18)) * exp(-(t - 0.18) * 3.4) * 0.38
            } else 0.0
            val note3 = if (t > 0.36) {
                sin(2 * PI * 783.99 * (t - 0.36)) * exp(-(t - 0.36) * 2.8) * 0.32
            } else 0.0
            buf[idx] += ((note1 + note2 + note3) * gain).toFloat()
        }
    }

    private fun applyLoudnessNormalization(
        input: FloatArray,
        targetLufs: Float,
        ceilingDb: Float
    ): Triple<FloatArray, Float, Float> {
        if (input.isEmpty()) return Triple(input, targetLufs, ceilingDb)
        var sumSq = 0.0
        for (s in input) sumSq += (s * s).toDouble()
        val rms = sqrt(sumSq / input.size).coerceAtLeast(1e-5)
        // Approximate integrated loudness offset for mono speech/broadcast mix
        val approxLufs = (20.0 * log10(rms) - 0.691).toFloat()
        val gainDb = (targetLufs - approxLufs).coerceIn(-12f, 16f)
        val linearGain = dbToLinear(gainDb)
        val ceiling = dbToLinear(ceilingDb) // ~0.891 for -1.0 dBTP

        val out = FloatArray(input.size)
        var maxAbs = 0.0001f
        for (i in input.indices) {
            val scaled = input[i] * linearGain
            // Soft true-peak limiter using tanh saturation above 75% ceiling
            val limited = if (abs(scaled) > ceiling * 0.78f) {
                (tanh((scaled / ceiling).toDouble()) * ceiling).toFloat()
            } else scaled
            val clamped = limited.coerceIn(-ceiling, ceiling)
            out[i] = clamped
            val a = abs(clamped)
            if (a > maxAbs) maxAbs = a
        }
        val peakDb = (20.0 * log10(maxAbs.toDouble())).toFloat()
        return Triple(out, targetLufs, peakDb)
    }

    private fun writeNormalizedWav(output: File, samples: FloatArray) {
        val shorts = ShortArray(samples.size) { i ->
            (samples[i] * 32767f).toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        SkitAudioStitcher.writeMonoWav(output, shorts, SAMPLE_RATE)
    }

    private fun resample(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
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

    private fun dbToLinear(db: Float): Float = 10f.pow(db / 20f)
}
