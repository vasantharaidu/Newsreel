package com.example.data

import android.content.Context
import android.media.MediaPlayer
import android.media.MediaRecorder
import android.net.Uri
import android.os.Build
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.coroutines.resume

private const val TAG = "AudioRecorderHelper"

class AudioRecorderHelper(private val context: Context) {
    private var recorder: MediaRecorder? = null
    private var player: MediaPlayer? = null
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var activeRecordingFile: File? = null
    private var recordStartMs: Long = 0L

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private val _isPlaying = MutableStateFlow(false)
    val isPlaying: StateFlow<Boolean> = _isPlaying.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    fun startRecording(fileName: String): Result<File> {
        return try {
            stopPlayback()
            val dir = File(context.filesDir, "audio").apply { mkdirs() }
            val outFile = File(dir, fileName)
            if (outFile.exists()) outFile.delete()

            val mr = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                MediaRecorder(context)
            } else {
                @Suppress("DEPRECATION")
                MediaRecorder()
            }
            mr.setAudioSource(MediaRecorder.AudioSource.MIC)
            mr.setOutputFormat(MediaRecorder.OutputFormat.MPEG_4)
            mr.setAudioEncoder(MediaRecorder.AudioEncoder.AAC)
            mr.setAudioSamplingRate(44100)
            mr.setAudioEncodingBitRate(128000)
            mr.setOutputFile(outFile.absolutePath)
            mr.prepare()
            mr.start()

            recorder = mr
            activeRecordingFile = outFile
            recordStartMs = System.currentTimeMillis()
            _isRecording.value = true
            Result.success(outFile)
        } catch (e: Exception) {
            Log.e(TAG, "Failed to start recording", e)
            releaseRecorder()
            Result.failure(e)
        }
    }

    fun pollAmplitudeFlow(): Flow<Float> = flow {
        while (_isRecording.value) {
            val amp = try {
                val maxAmp = recorder?.maxAmplitude ?: 0
                (maxAmp / 32767f).coerceIn(0f, 1f)
            } catch (_: Exception) {
                0f
            }
            _amplitude.value = amp
            emit(amp)
            delay(80L)
        }
        _amplitude.value = 0f
        emit(0f)
    }

    fun stopRecording(): Pair<File?, Long> {
        val elapsed = (System.currentTimeMillis() - recordStartMs).coerceAtLeast(0L)
        val file = activeRecordingFile
        try {
            recorder?.stop()
        } catch (e: Exception) {
            Log.w(TAG, "Recorder stop error (too short?): ${e.message}")
        } finally {
            releaseRecorder()
        }
        return if (file != null && file.exists() && file.length() > 0L) {
            file to elapsed
        } else {
            null to 0L
        }
    }

    fun copyPickedAudioToInternal(uri: Uri, targetFileName: String): Result<Pair<File, Long>> {
        return try {
            val dir = File(context.filesDir, "audio").apply { mkdirs() }
            val outFile = File(dir, targetFileName)
            context.contentResolver.openInputStream(uri)?.use { input ->
                outFile.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: return Result.failure(IllegalStateException("Could not open selected audio file."))

            val duration = ElevenLabsVoiceService().probeAudioDurationMs(outFile)
            Result.success(outFile to duration)
        } catch (e: Exception) {
            Log.e(TAG, "copyPickedAudioToInternal failed", e)
            Result.failure(e)
        }
    }

    fun playFile(file: File, onComplete: () -> Unit = {}) {
        stopPlayback()
        if (!file.exists()) {
            onComplete()
            return
        }
        try {
            val mp = MediaPlayer().apply {
                setDataSource(file.absolutePath)
                setOnCompletionListener {
                    stopPlayback()
                    onComplete()
                }
                setOnErrorListener { _, _, _ ->
                    stopPlayback()
                    onComplete()
                    true
                }
                prepare()
                start()
            }
            player = mp
            _isPlaying.value = true
        } catch (e: Exception) {
            Log.e(TAG, "Playback error", e)
            stopPlayback()
            onComplete()
        }
    }

    fun stopPlayback() {
        try {
            player?.stop()
        } catch (_: Exception) {
        }
        try {
            player?.release()
        } catch (_: Exception) {
        }
        player = null
        _isPlaying.value = false
    }

    fun speakPreview(text: String, language: NewsLanguage) {
        if (tts == null) {
            tts = TextToSpeech(context.applicationContext) { status ->
                ttsReady = status == TextToSpeech.SUCCESS
                if (ttsReady) {
                    applyTtsLanguage(language)
                    tts?.speak(text.take(600), TextToSpeech.QUEUE_FLUSH, null, "preview_utt")
                }
            }
        } else if (ttsReady) {
            applyTtsLanguage(language)
            tts?.speak(text.take(600), TextToSpeech.QUEUE_FLUSH, null, "preview_utt")
        }
    }

    fun stopTts() {
        try {
            tts?.stop()
        } catch (_: Exception) {
        }
    }

    /**
     * Synthesizes a 100% FREE natural broadcast-style Tamil or English voiceover audio file
     * using on-device TTS (zero API key, zero cost). Automatically picks the highest-quality
     * neural/enhanced voice installed, cleans markdown/URLs, chunks long 4–8+ minute scripts
     * cleanly, and merges them into one seamless WAV with natural news anchor pauses.
     */
    suspend fun synthesizeFreeVoiceoverToFile(
        text: String,
        language: NewsLanguage,
        fileName: String,
        pitch: Float = 0.98f,
        speechRate: Float = 0.96f
    ): Result<Pair<File, Long>> = withContext(Dispatchers.Main) {
        val dir = File(context.filesDir, "audio").apply { mkdirs() }
        val outFile = File(dir, fileName)
        if (outFile.exists()) outFile.delete()

        val initialized = if (tts != null && ttsReady) {
            true
        } else {
            suspendCancellableCoroutine { cont ->
                tts = TextToSpeech(context.applicationContext) { status ->
                    ttsReady = status == TextToSpeech.SUCCESS
                    if (cont.isActive) cont.resume(ttsReady)
                }
            }
        }

        val engine = tts
        if (!initialized || engine == null) {
            return@withContext Result.failure(
                IllegalStateException("Device Text-to-Speech engine is unavailable on this device.")
            )
        }

        applyTtsLanguage(language)
        engine.setPitch(pitch.coerceIn(0.65f, 1.4f))
        engine.setSpeechRate(speechRate.coerceIn(0.7f, 1.4f))

        val cleanScript = sanitizeForNaturalSpeech(text)
        val chunks = splitIntoSpeechChunks(cleanScript, maxChunkChars = 2200)
        if (chunks.isEmpty()) {
            return@withContext Result.failure(
                IllegalStateException("Script is empty. Generate or enter news narration first.")
            )
        }

        val tempFiles = mutableListOf<File>()
        try {
            for ((idx, chunk) in chunks.withIndex()) {
                val partFile = if (chunks.size == 1) outFile else File(dir, "tmp_tts_${System.currentTimeMillis()}_$idx.wav")
                if (partFile.exists()) partFile.delete()
                val utteranceId = "free_vo_${System.currentTimeMillis()}_$idx"
                val synthOk = suspendCancellableCoroutine { cont ->
                    engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(id: String?) {}
                        override fun onDone(id: String?) {
                            if (id == utteranceId && cont.isActive) cont.resume(true)
                        }
                        @Deprecated("Deprecated in Java")
                        override fun onError(id: String?) {
                            if (id == utteranceId && cont.isActive) cont.resume(false)
                        }
                        override fun onError(id: String?, errorCode: Int) {
                            if (id == utteranceId && cont.isActive) cont.resume(false)
                        }
                    })
                    val res = engine.synthesizeToFile(chunk, null, partFile, utteranceId)
                    if (res != TextToSpeech.SUCCESS && cont.isActive) {
                        cont.resume(false)
                    }
                    cont.invokeOnCancellation {
                        try { engine.stop() } catch (_: Exception) {}
                    }
                }
                if (!synthOk || !partFile.exists() || partFile.length() < 256L) {
                    return@withContext Result.failure(
                        IllegalStateException("Could not synthesize segment ${idx + 1}. Try recording with your mic instead.")
                    )
                }
                if (chunks.size > 1) tempFiles.add(partFile)
            }

            if (tempFiles.isNotEmpty()) {
                val mergedOk = withContext(Dispatchers.IO) {
                    mergeWavFilesWithPause(tempFiles, outFile, pauseMs = 380)
                }
                if (!mergedOk) {
                    tempFiles.first().copyTo(outFile, overwrite = true)
                }
            }
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }

        if (!outFile.exists() || outFile.length() < 512L) {
            return@withContext Result.failure(
                IllegalStateException("Could not synthesize free voiceover audio. Try recording with your mic instead.")
            )
        }

        val durationMs = withContext(Dispatchers.IO) {
            ElevenLabsVoiceService().probeAudioDurationMs(outFile).coerceAtLeast(3000L)
        }
        Result.success(outFile to durationMs)
    }

    private fun sanitizeForNaturalSpeech(raw: String): String =
        raw.replace(Regex("https?://\\S+"), "")
            .replace(Regex("[#*_`~>•▪■]+"), " ")
            .replace(Regex("\\s*\\n+\\s*"), ". ")
            .replace(Regex("\\.{2,}"), ".")
            .replace(Regex("\\s{2,}"), " ")
            .trim()

    private fun splitIntoSpeechChunks(text: String, maxChunkChars: Int): List<String> {
        if (text.isBlank()) return emptyList()
        if (text.length <= maxChunkChars) return listOf(text)
        val sentences = text.split(Regex("(?<=[.!?।])\\s+"))
        val chunks = mutableListOf<String>()
        val buf = StringBuilder()
        for (s in sentences) {
            val trimmed = s.trim()
            if (trimmed.isEmpty()) continue
            if (buf.isNotEmpty() && buf.length + trimmed.length + 1 > maxChunkChars) {
                chunks.add(buf.toString().trim())
                buf.setLength(0)
            }
            if (trimmed.length > maxChunkChars) {
                trimmed.chunked(maxChunkChars).forEach { part ->
                    if (buf.isNotEmpty()) {
                        chunks.add(buf.toString().trim())
                        buf.setLength(0)
                    }
                    chunks.add(part)
                }
            } else {
                if (buf.isNotEmpty()) buf.append(' ')
                buf.append(trimmed)
            }
        }
        if (buf.isNotEmpty()) chunks.add(buf.toString().trim())
        return chunks
    }

    /** Concatenates 16-bit PCM WAV files sharing the same header format with silence padding. */
    internal fun mergeWavFilesWithPause(parts: List<File>, output: File, pauseMs: Int): Boolean {
        return runCatching {
            val firstBytes = parts.first().readBytes()
            if (firstBytes.size <= 44) return false
            val header = firstBytes.copyOfRange(0, 44)
            val byteRate = readLeInt(header, 28).coerceAtLeast(16_000)
            val blockAlign = readLeShort(header, 32).coerceAtLeast(2)
            val rawPauseBytes = (byteRate * pauseMs) / 1000
            val pauseBytes = rawPauseBytes - (rawPauseBytes % blockAlign)
            val silence = ByteArray(pauseBytes.coerceAtLeast(0))

            var totalPcmBytes = 0
            val pcmChunks = parts.mapNotNull { file ->
                val data = file.readBytes()
                if (data.size <= 44) null else data.copyOfRange(44, data.size)
            }
            if (pcmChunks.isEmpty()) return false
            pcmChunks.forEachIndexed { idx, chunk ->
                totalPcmBytes += chunk.size
                if (idx < pcmChunks.lastIndex) totalPcmBytes += silence.size
            }

            writeLeInt(header, 4, totalPcmBytes + 36)
            writeLeInt(header, 40, totalPcmBytes)
            output.outputStream().buffered().use { out ->
                out.write(header)
                pcmChunks.forEachIndexed { idx, chunk ->
                    out.write(chunk)
                    if (idx < pcmChunks.lastIndex && silence.isNotEmpty()) {
                        out.write(silence)
                    }
                }
            }
            true
        }.getOrDefault(false)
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

    private fun applyTtsLanguage(language: NewsLanguage) {
        val engine = tts ?: return
        val locale = when (language) {
            NewsLanguage.TAMIL, NewsLanguage.BILINGUAL -> Locale.forLanguageTag("ta-IN")
            NewsLanguage.ENGLISH -> Locale.forLanguageTag("en-IN")
        }
        val res = engine.setLanguage(locale)
        val effectiveLocale = if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            engine.language = Locale.US
            Locale.US
        } else locale

        // Prefer Google HD/Neural/WaveNet network voices matching ta-IN / en-IN over robotic local voices
        runCatching {
            val matching = engine.voices?.filter { v ->
                v.locale.language.equals(effectiveLocale.language, ignoreCase = true) &&
                    !v.features.contains(TextToSpeech.Engine.KEY_FEATURE_NOT_INSTALLED)
            }.orEmpty()
            val bestVoice = matching.maxByOrNull { v ->
                var score = v.quality
                val n = v.name.lowercase()
                if (v.locale.country.equals(effectiveLocale.country, ignoreCase = true)) score += 250
                if ("neural" in n || "wavenet" in n || "studio" in n || "journey" in n || "chirp" in n) score += 400
                if (v.isNetworkConnectionRequired || "network" in n) score += 160
                if (v.quality >= android.speech.tts.Voice.QUALITY_VERY_HIGH) score += 150
                else if (v.quality >= android.speech.tts.Voice.QUALITY_HIGH) score += 80
                score
            }
            if (bestVoice != null) {
                engine.voice = bestVoice
                Log.d(TAG, "Selected fallback TTS voice: ${bestVoice.name} (${bestVoice.locale}, quality=${bestVoice.quality}, network=${bestVoice.isNetworkConnectionRequired})")
            }
        }
        engine.setSpeechRate(0.98f)
        engine.setPitch(1.0f)
    }

    private fun releaseRecorder() {
        try {
            recorder?.release()
        } catch (_: Exception) {
        }
        recorder = null
        _isRecording.value = false
        _amplitude.value = 0f
    }

    fun release() {
        releaseRecorder()
        stopPlayback()
        try {
            tts?.stop()
            tts?.shutdown()
        } catch (_: Exception) {
        }
        tts = null
        ttsReady = false
    }
}
