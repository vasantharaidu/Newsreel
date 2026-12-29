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
     * Synthesizes a 100% FREE Tamil or English voiceover audio file using on-device TTS
     * (zero API key, zero cost). Saves a real playable WAV file inside filesDir/audio.
     */
    suspend fun synthesizeFreeVoiceoverToFile(
        text: String,
        language: NewsLanguage,
        fileName: String,
        pitch: Float = 1.0f,
        speechRate: Float = 1.0f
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
        engine.setPitch(pitch.coerceIn(0.6f, 1.5f))
        engine.setSpeechRate(speechRate.coerceIn(0.6f, 1.5f))

        val utteranceId = "free_vo_${System.currentTimeMillis()}"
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
            val res = engine.synthesizeToFile(text.take(3500), null, outFile, utteranceId)
            if (res != TextToSpeech.SUCCESS && cont.isActive) {
                cont.resume(false)
            }
            cont.invokeOnCancellation {
                try { engine.stop() } catch (_: Exception) {}
            }
        }

        if (!synthOk || !outFile.exists() || outFile.length() < 512L) {
            return@withContext Result.failure(
                IllegalStateException("Could not synthesize free voiceover audio. Try recording with your mic instead.")
            )
        }

        val durationMs = withContext(Dispatchers.IO) {
            ElevenLabsVoiceService().probeAudioDurationMs(outFile).coerceAtLeast(3000L)
        }
        Result.success(outFile to durationMs)
    }

    private fun applyTtsLanguage(language: NewsLanguage) {
        val locale = when (language) {
            NewsLanguage.TAMIL, NewsLanguage.BILINGUAL -> Locale.forLanguageTag("ta-IN")
            NewsLanguage.ENGLISH -> Locale.forLanguageTag("en-IN")
        }
        val res = tts?.setLanguage(locale)
        if (res == TextToSpeech.LANG_MISSING_DATA || res == TextToSpeech.LANG_NOT_SUPPORTED) {
            tts?.language = Locale.US
        }
        tts?.setSpeechRate(1.02f)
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
