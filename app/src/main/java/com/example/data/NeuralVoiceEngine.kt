package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

private const val TAG = "NeuralVoiceEngine"

data class EngineAvailabilityStatus(
    val cloneServerReady: Boolean,
    val geminiConfigured: Boolean,
    val activeEngine: VoiceProviderEngine,
    val summaryLabel: String
)

data class SynthesizedClip(
    val wavFile: File,
    val durationMs: Long,
    val usedEngine: VoiceProviderEngine
)

/**
 * 100% keyless multi-tier natural voice engine (no Sarvam or ElevenLabs API keys required):
 *  0) Optional Priority: User-hosted open-source zero-shot voice clone server (IndicF5 / XTTS-v2)
 *  1) Primary Cloud TTS: Built-in Gemini Expressive Audio TTS via Firebase AI Logic (App Check)
 *  2) Offline Safety Net: Tuned On-Device Neural TTS
 */
class NeuralVoiceEngine(
    private val context: Context,
    private val audioHelper: AudioRecorderHelper
) {
    private val cloneClient = SelfHostedCloneClient(context)

    fun checkAvailability(): EngineAvailabilityStatus {
        val cloneReady = cloneClient.loadConfig().isReady && cloneClient.resolveSavedReferenceSample() != null
        val active = if (cloneReady) {
            VoiceProviderEngine.CUSTOM_CLONE_SERVER
        } else {
            VoiceProviderEngine.GEMINI_AUDIO
        }
        val label = when (active) {
            VoiceProviderEngine.CUSTOM_CLONE_SERVER -> "My Cloned Voice Server active (IndicF5 / XTTS-v2)"
            VoiceProviderEngine.GEMINI_AUDIO -> "Built-in Gemini + Free Device Voices (No Keys)"
            VoiceProviderEngine.ON_DEVICE_NEURAL -> "On-Device Neural TTS"
        }
        return EngineAvailabilityStatus(
            cloneServerReady = cloneReady,
            geminiConfigured = true, // Firebase AI Logic uses App Check (no API key needed)
            activeEngine = active,
            summaryLabel = label
        )
    }

    suspend fun synthesizeLineToWav(
        text: String,
        voice: NeuralVoiceOption,
        languageMix: ScriptLanguageMix,
        emotion: SpeechEmotionCue,
        speakingRate: Float,
        outputFile: File
    ): Result<SynthesizedClip> = withContext(Dispatchers.IO) {
        val safeText = text.trim().ifBlank {
            return@withContext Result.failure(IllegalArgumentException("Spoken line is empty."))
        }
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        // 0. Priority: User-hosted open-source zero-shot Voice Clone Server (IndicF5 / XTTS-v2)
        if (cloneClient.loadConfig().isReady && cloneClient.resolveSavedReferenceSample() != null) {
            val cloneRes = cloneClient.synthesizeClonedWav(
                text = safeText,
                languageMix = languageMix,
                speakingRate = (speakingRate * emotion.paceMultiplier).coerceIn(0.8f, 1.3f),
                outputFile = outputFile
            )
            if (cloneRes.isSuccess) {
                val dur = probeWavOrMediaDurationMs(outputFile)
                return@withContext Result.success(
                    SynthesizedClip(outputFile, dur, VoiceProviderEngine.CUSTOM_CLONE_SERVER)
                )
            }
            Log.w(TAG, "Custom clone server failed, falling back: ${cloneRes.exceptionOrNull()?.message}")
        }

        // 1. Keyless Gemini Expressive Audio TTS via Firebase AI Logic (App Check)
        val geminiRes = synthesizeGeminiExpressiveAudio(
            text = safeText,
            voiceName = voice.geminiVoiceName,
            emotion = emotion,
            languageMix = languageMix,
            outFile = outputFile
        )
        if (geminiRes.isSuccess) {
            val dur = probeWavOrMediaDurationMs(outputFile)
            return@withContext Result.success(
                SynthesizedClip(outputFile, dur, VoiceProviderEngine.GEMINI_AUDIO)
            )
        }
        Log.w(TAG, "Gemini audio TTS fallback skipped/unavailable: ${geminiRes.exceptionOrNull()?.message}")

        // 2. Offline safety net: tuned on-device neural voice
        val newsLang = when (languageMix) {
            ScriptLanguageMix.TAMIL -> NewsLanguage.TAMIL
            ScriptLanguageMix.TANGLISH -> NewsLanguage.BILINGUAL
            ScriptLanguageMix.ENGLISH -> NewsLanguage.ENGLISH
        }
        val tunedPitch = (voice.devicePitch + emotion.pitchOffset).coerceIn(0.75f, 1.32f)
        val tunedRate = (voice.deviceRate * (speakingRate / 1.05f)).coerceIn(0.80f, 1.30f)

        val localRes = audioHelper.synthesizeFreeVoiceoverToFile(
            text = safeText,
            language = newsLang,
            fileName = outputFile.name,
            pitch = tunedPitch,
            speechRate = tunedRate
        )
        localRes.fold(
            onSuccess = { (file, dur) ->
                if (file.canonicalPath != outputFile.canonicalPath) {
                    file.copyTo(outputFile, overwrite = true)
                }
                Result.success(
                    SynthesizedClip(outputFile, dur.coerceAtLeast(350L), VoiceProviderEngine.ON_DEVICE_NEURAL)
                )
            },
            onFailure = { err -> Result.failure(err) }
        )
    }

    suspend fun synthesizePreviewClip(
        voice: NeuralVoiceOption,
        languageMix: ScriptLanguageMix,
        emotion: SpeechEmotionCue = SpeechEmotionCue.WARM_EXPLAINER,
        customSampleLine: String = ""
    ): Result<SynthesizedClip> {
        val sample = customSampleLine.trim().ifBlank {
            when (languageMix) {
                ScriptLanguageMix.TAMIL -> voice.previewSampleTa
                ScriptLanguageMix.TANGLISH -> voice.previewSampleEn
                ScriptLanguageMix.ENGLISH -> voice.previewSampleEn
            }
        }.take(160)
        val previewDir = File(context.filesDir, "audio").apply { mkdirs() }
        val previewFile = File(previewDir, "preview_${voice.id}_${System.currentTimeMillis()}.wav")
        return synthesizeLineToWav(
            text = sample,
            voice = voice,
            languageMix = languageMix,
            emotion = emotion,
            speakingRate = 1.05f,
            outputFile = previewFile
        )
    }

    /**
     * Keyless expressive Gemini TTS call through Firebase AI Logic (App Check protected).
     * Gracefully fails over if the model/SDK returns text-only instead of inline audio bytes.
     */
    private suspend fun synthesizeGeminiExpressiveAudio(
        text: String,
        voiceName: String,
        emotion: SpeechEmotionCue,
        languageMix: ScriptLanguageMix,
        outFile: File
    ): Result<Unit> {
        return try {
            val model = Firebase.ai.generativeModel(modelName = "gemini-3.1-flash-tts-preview")
            val prompt = buildString {
                append("Read the following ")
                append(languageMix.label)
                append(" broadcast script aloud as a natural human speaker using voice style '")
                append(voiceName)
                append("'. Delivery style: ")
                append(emotion.stylePrompt)
                append(". Output audio only.\n\n")
                append(text.take(800))
            }
            val response = model.generateContent(content { text(prompt) })
            val candidateParts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val audioPart = candidateParts.filterIsInstance<InlineDataPart>().firstOrNull { part ->
                part.mimeType.startsWith("audio/", ignoreCase = true)
            } ?: return Result.failure(IllegalStateException("No audio bytes returned by Gemini TTS."))

            val rawAudio = audioPart.inlineData
            if (rawAudio.size < 64) {
                return Result.failure(IllegalStateException("Empty Gemini audio payload."))
            }
            val mime = audioPart.mimeType.lowercase()
            if (mime.contains("pcm") || mime.contains("l16")) {
                outFile.writeBytes(SkitAudioStitcher.wrapPcm16MonoAsWav(rawAudio, sampleRate = 24_000))
            } else {
                outFile.writeBytes(rawAudio)
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun probeWavOrMediaDurationMs(file: File): Long {
        val wavDur = SkitAudioStitcher.probeWavDurationMs(file)
        if (wavDur > 0L) return wavDur
        return runCatching {
            val mmr = MediaMetadataRetriever()
            try {
                mmr.setDataSource(file.absolutePath)
                mmr.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 350L
            } finally {
                mmr.release()
            }
        }.getOrDefault(350L).coerceAtLeast(350L)
    }
}
