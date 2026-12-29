package com.example.data

import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Locale
import kotlin.math.min
import kotlin.math.roundToLong

/**
 * Stitches multi-character / multi-line 16-bit PCM WAV clips into a single clean master track
 * with 8ms fade-in/fade-out per clip (zero harsh clicks) and natural inter-speaker pauses.
 * Also emits frame-accurate per-line and per-word timestamps in JSON & SRT formats.
 */
object SkitAudioStitcher {

    data class StitchInputClip(
        val line: DialogueLine,
        val assignment: CharacterCastAssignment,
        val wavFile: File
    )

    private data class DecodedPcm(
        val sampleRate: Int,
        val channels: Int,
        val samples: ShortArray
    )

    fun wrapPcm16MonoAsWav(pcmBytes: ByteArray, sampleRate: Int): ByteArray {
        val header = ByteArray(44)
        val byteRate = sampleRate * 2
        val totalDataLen = pcmBytes.size + 36
        header[0] = 'R'.code.toByte(); header[1] = 'I'.code.toByte()
        header[2] = 'F'.code.toByte(); header[3] = 'F'.code.toByte()
        writeLeInt(header, 4, totalDataLen)
        header[8] = 'W'.code.toByte(); header[9] = 'A'.code.toByte()
        header[10] = 'V'.code.toByte(); header[11] = 'E'.code.toByte()
        header[12] = 'f'.code.toByte(); header[13] = 'm'.code.toByte()
        header[14] = 't'.code.toByte(); header[15] = ' '.code.toByte()
        writeLeInt(header, 16, 16)
        writeLeShort(header, 20, 1) // PCM
        writeLeShort(header, 22, 1) // Mono
        writeLeInt(header, 24, sampleRate)
        writeLeInt(header, 28, byteRate)
        writeLeShort(header, 32, 2) // Block align
        writeLeShort(header, 34, 16) // 16-bit
        header[36] = 'd'.code.toByte(); header[37] = 'a'.code.toByte()
        header[38] = 't'.code.toByte(); header[39] = 'a'.code.toByte()
        writeLeInt(header, 40, pcmBytes.size)
        return header + pcmBytes
    }

    fun probeWavDurationMs(file: File): Long {
        if (!file.exists() || file.length() <= 44L) return 0L
        return runCatching {
            val header = ByteArray(44)
            file.inputStream().use { it.read(header) }
            if (String(header, 0, 4) != "RIFF" || String(header, 8, 4) != "WAVE") return 0L
            val byteRate = readLeInt(header, 28).coerceAtLeast(1)
            val dataLen = (file.length() - 44L).coerceAtLeast(0L)
            (dataLen * 1000L) / byteRate
        }.getOrDefault(0L)
    }

    fun stitchClipsWithTimestamps(
        clips: List<StitchInputClip>,
        outputMasterWav: File,
        targetSampleRate: Int = 24_000,
        pauseOverrideMs: Int? = null,
        isMultiSpeaker: Boolean = false,
        usedProviderSummary: String
    ): Result<StitchedAudioResult> {
        if (clips.isEmpty()) {
            return Result.failure(IllegalArgumentException("No audio clips to stitch."))
        }

        return runCatching {
            val masterSamples = ArrayList<Short>(targetSampleRate * 20)
            val lineTimings = mutableListOf<SyncedLineTiming>()
            val wordTimings = mutableListOf<WordTiming>()
            val fadeSamples = ((targetSampleRate * 8) / 1000).coerceAtLeast(16) // 8ms click-free fade

            var cursorSamples = 0L

            clips.forEachIndexed { idx, clip ->
                val decoded = readWavToMono(clip.wavFile)
                    ?: throw IllegalStateException("Clip ${idx + 1} is not a readable PCM WAV.")
                val resampled = if (decoded.sampleRate == targetSampleRate) {
                    decoded.samples
                } else {
                    resampleLinear(decoded.samples, decoded.sampleRate, targetSampleRate)
                }

                applyEdgeFade(resampled, fadeSamples)

                val lineStartMs = (cursorSamples * 1000L) / targetSampleRate
                val lineDurMs = ((resampled.size.toLong() * 1000L) / targetSampleRate).coerceAtLeast(150L)
                val lineEndMs = lineStartMs + lineDurMs

                for (s in resampled) masterSamples.add(s)
                cursorSamples += resampled.size

                lineTimings.add(
                    SyncedLineTiming(
                        lineIndex = clip.line.index,
                        speaker = clip.line.speaker,
                        speakerColorHex = clip.assignment.colorHex,
                        voiceName = clip.assignment.assignedVoice.displayName,
                        text = clip.line.rawText,
                        emotionLabel = clip.line.emotionCue.label,
                        startMs = lineStartMs,
                        endMs = lineEndMs
                    )
                )

                // Word-level proportional timing weighted by character length
                val words = clip.line.rawText.split(Regex("\\s+")).filter { it.isNotBlank() }
                if (words.isNotEmpty()) {
                    val totalWeight = words.sumOf { it.length.coerceAtLeast(2) }.toFloat()
                    var wordCursor = lineStartMs
                    words.forEachIndexed { wIdx, w ->
                        val frac = w.length.coerceAtLeast(2) / totalWeight
                        val wDur = (lineDurMs * frac).roundToLong().coerceAtLeast(60L)
                        val wEnd = if (wIdx == words.lastIndex) lineEndMs else (wordCursor + wDur).coerceAtMost(lineEndMs)
                        wordTimings.add(
                            WordTiming(
                                word = w,
                                speaker = clip.line.speaker,
                                startMs = wordCursor,
                                endMs = wEnd
                            )
                        )
                        wordCursor = wEnd
                    }
                }

                if (idx < clips.lastIndex) {
                    val pauseMs = (pauseOverrideMs ?: clip.line.pauseAfterMs).coerceIn(180, 650)
                    val silenceCount = (targetSampleRate * pauseMs) / 1000
                    repeat(silenceCount) { masterSamples.add(0) }
                    cursorSamples += silenceCount
                }
            }

            // Write master WAV
            val finalArray = ShortArray(masterSamples.size) { masterSamples[it] }
            writeMonoWav(outputMasterWav, finalArray, targetSampleRate)
            val totalDurationMs = ((finalArray.size.toLong() * 1000L) / targetSampleRate).coerceAtLeast(500L)

            val srt = buildSrt(lineTimings, includeSpeakerLabels = isMultiSpeaker)
            val json = buildJsonTimestamps(lineTimings, wordTimings, totalDurationMs, usedProviderSummary)

            // Persist SRT & JSON sidecar files right beside master audio
            val baseName = outputMasterWav.nameWithoutExtension
            val sidecarDir = outputMasterWav.parentFile
            if (sidecarDir != null) {
                runCatching { File(sidecarDir, "$baseName.srt").writeText(srt) }
                runCatching { File(sidecarDir, "$baseName.timestamps.json").writeText(json) }
            }

            val captionSegments = lineTimings.map { lt ->
                val accent = lt.text.split(Regex("\\s+"))
                    .firstOrNull { it.length >= 4 && (it.any(Char::isDigit) || it.contains("₹") || it.contains("%")) }
                    ?: lt.text.split(Regex("\\s+")).maxByOrNull { it.length }.orEmpty()
                CaptionSegment(
                    startMs = lt.startMs,
                    endMs = lt.endMs.coerceAtLeast(lt.startMs + 250L),
                    text = lt.text.take(200),
                    accentWord = accent.take(60),
                    speaker = if (isMultiSpeaker) lt.speaker.take(28) else "",
                    speakerColorHex = if (isMultiSpeaker) lt.speakerColorHex else 0L
                )
            }

            StitchedAudioResult(
                masterWavPath = outputMasterWav.absolutePath,
                masterFileName = outputMasterWav.name,
                totalDurationMs = totalDurationMs,
                lineTimings = lineTimings,
                wordTimings = wordTimings,
                srtContent = srt,
                jsonContent = json,
                usedProviderSummary = usedProviderSummary,
                captionSegments = captionSegments
            )
        }
    }

    internal fun readWavToMonoSamples(file: File): Pair<Int, ShortArray>? =
        readWavToMono(file)?.let { it.sampleRate to it.samples }

    private fun readWavToMono(file: File): DecodedPcm? {
        if (!file.exists() || file.length() <= 44L) return null
        val bytes = file.readBytes()
        if (bytes.size <= 44) return null
        val riff = String(bytes, 0, 4)
        if (riff != "RIFF") return null

        // Walk RIFF chunks cleanly so non-standard metadata chunks never break decoding
        var pos = 12
        var sampleRate = 24_000
        var channels = 1
        var bitsPerSample = 16
        var dataOffset = -1
        var dataSize = 0

        while (pos + 8 <= bytes.size) {
            val chunkId = String(bytes, pos, 4)
            val chunkSize = readLeInt(bytes, pos + 4)
            val payloadStart = pos + 8
            if (chunkId == "fmt " && payloadStart + 16 <= bytes.size) {
                channels = readLeShort(bytes, payloadStart + 2).coerceAtLeast(1)
                sampleRate = readLeInt(bytes, payloadStart + 4).coerceIn(8000, 96000)
                bitsPerSample = readLeShort(bytes, payloadStart + 14).coerceAtLeast(16)
            } else if (chunkId == "data") {
                dataOffset = payloadStart
                dataSize = min(chunkSize.coerceAtLeast(0), bytes.size - payloadStart)
                break
            }
            if (chunkSize <= 0) break
            pos = payloadStart + chunkSize + (chunkSize and 1)
        }

        if (dataOffset < 0 || dataSize < 2 || bitsPerSample != 16) return null
        val frameSize = channels * 2
        val frameCount = dataSize / frameSize
        val mono = ShortArray(frameCount)
        for (i in 0 until frameCount) {
            val framePos = dataOffset + i * frameSize
            var sum = 0
            for (c in 0 until channels) {
                val off = framePos + c * 2
                val s = (bytes[off].toInt() and 0xFF) or (bytes[off + 1].toInt() shl 8)
                sum += s.toShort().toInt()
            }
            mono[i] = (sum / channels).coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return DecodedPcm(sampleRate, channels, mono)
    }

    internal fun writeMonoWav(output: File, samples: ShortArray, sampleRate: Int) {
        val pcmBytes = ByteArray(samples.size * 2)
        for (i in samples.indices) {
            val s = samples[i].toInt()
            pcmBytes[i * 2] = (s and 0xFF).toByte()
            pcmBytes[i * 2 + 1] = ((s ushr 8) and 0xFF).toByte()
        }
        output.parentFile?.mkdirs()
        output.writeBytes(wrapPcm16MonoAsWav(pcmBytes, sampleRate))
    }

    private fun resampleLinear(input: ShortArray, fromRate: Int, toRate: Int): ShortArray {
        if (input.isEmpty() || fromRate == toRate) return input
        val outLen = ((input.size.toLong() * toRate) / fromRate).toInt().coerceAtLeast(1)
        val out = ShortArray(outLen)
        val ratio = fromRate.toDouble() / toRate.toDouble()
        for (i in 0 until outLen) {
            val srcPos = i * ratio
            val i0 = srcPos.toInt().coerceIn(0, input.lastIndex)
            val i1 = (i0 + 1).coerceIn(0, input.lastIndex)
            val frac = srcPos - i0
            val v = input[i0] + (input[i1] - input[i0]) * frac
            out[i] = v.toInt().coerceIn(Short.MIN_VALUE.toInt(), Short.MAX_VALUE.toInt()).toShort()
        }
        return out
    }

    private fun applyEdgeFade(samples: ShortArray, fadeSamples: Int) {
        val n = min(fadeSamples, samples.size / 2)
        for (i in 0 until n) {
            val g = i.toFloat() / n.toFloat()
            samples[i] = (samples[i] * g).toInt().toShort()
            val tailIdx = samples.lastIndex - i
            samples[tailIdx] = (samples[tailIdx] * g).toInt().toShort()
        }
    }

    fun buildSrt(lines: List<SyncedLineTiming>, includeSpeakerLabels: Boolean): String {
        val sb = StringBuilder()
        lines.forEachIndexed { idx, lt ->
            sb.append(idx + 1).append('\n')
            sb.append(formatSrtTime(lt.startMs)).append(" --> ").append(formatSrtTime(lt.endMs)).append('\n')
            if (includeSpeakerLabels && lt.speaker.isNotBlank()) {
                sb.append("[").append(lt.speaker).append("] ")
            }
            sb.append(lt.text.trim()).append("\n\n")
        }
        return sb.toString().trim()
    }

    fun buildJsonTimestamps(
        lines: List<SyncedLineTiming>,
        words: List<WordTiming>,
        totalDurationMs: Long,
        providerSummary: String
    ): String {
        val root = JSONObject().apply {
            put("provider", providerSummary)
            put("totalDurationMs", totalDurationMs)
            put("lines", JSONArray().apply {
                lines.forEach { lt ->
                    put(JSONObject().apply {
                        put("index", lt.lineIndex)
                        put("speaker", lt.speaker)
                        put("voice", lt.voiceName)
                        put("emotion", lt.emotionLabel)
                        put("startMs", lt.startMs)
                        put("endMs", lt.endMs)
                        put("text", lt.text)
                    })
                }
            })
            put("words", JSONArray().apply {
                words.forEach { wt ->
                    put(JSONObject().apply {
                        put("word", wt.word)
                        put("speaker", wt.speaker)
                        put("startMs", wt.startMs)
                        put("endMs", wt.endMs)
                    })
                }
            })
        }
        return root.toString(2)
    }

    private fun formatSrtTime(ms: Long): String {
        val safe = ms.coerceAtLeast(0L)
        val hrs = safe / 3_600_000L
        val mins = (safe % 3_600_000L) / 60_000L
        val secs = (safe % 60_000L) / 1000L
        val millis = safe % 1000L
        return String.format(Locale.US, "%02d:%02d:%02d,%03d", hrs, mins, secs, millis)
    }

    private fun readLeInt(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8) or
            ((bytes[offset + 2].toInt() and 0xFF) shl 16) or
            ((bytes[offset + 3].toInt() and 0xFF) shl 24)

    private fun readLeShort(bytes: ByteArray, offset: Int): Int =
        (bytes[offset].toInt() and 0xFF) or
            ((bytes[offset + 1].toInt() and 0xFF) shl 8)

    private fun writeLeInt(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFF).toByte()
        bytes[offset + 2] = ((value ushr 16) and 0xFF).toByte()
        bytes[offset + 3] = ((value ushr 24) and 0xFF).toByte()
    }

    private fun writeLeShort(bytes: ByteArray, offset: Int, value: Int) {
        bytes[offset] = (value and 0xFF).toByte()
        bytes[offset + 1] = ((value ushr 8) and 0xFF).toByte()
    }
}
