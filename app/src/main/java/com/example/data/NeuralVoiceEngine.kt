package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.PublicPreviewAPI
import com.google.firebase.ai.type.ResponseModality
import com.google.firebase.ai.type.SpeechConfig
import com.google.firebase.ai.type.Voice
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import java.io.File

private const val TAG = "NeuralVoiceEngine"
private const val GEMINI_TTS_MODEL = "gemini-3.1-flash-tts-preview"
private const val GEMINI_CHUNK_TIMEOUT_MS = 45_000L
private val SAMPLE_RATE_REGEX = Regex("rate=(\\d+)", RegexOption.IGNORE_CASE)

data class EngineAvailabilityStatus(
    val cloneServerReady: Boolean,
    val geminiConfigured: Boolean,
    val activeEngine: VoiceProviderEngine,
    val summaryLabel: String
)

data class SynthesizedClip(
    val wavFile: File,
    val durationMs: Long,
    val usedEngine: VoiceProviderEngine,
    val fallbackReason: String? = null
)

/**
 * 100% keyless multi-tier natural human voice engine (no Sarvam or ElevenLabs API keys required):
 *  0) Optional Priority: User-hosted open-source zero-shot voice clone server (IndicF5 / XTTS-v2)
 *  1) Primary Cloud TTS: Gemini 3.1 Flash TTS via Firebase AI Logic (App Check) configured with
 *     ResponseModality.AUDIO, SpeechConfig(Voice, languageCode = "ta-IN" | "en-IN"), and
 *     Director-style prompts for authentic Tamil Nadu & Indian English human prosody.
 *  2) Offline Safety Net: Tuned On-Device HD Neural/Network TTS
 */
class NeuralVoiceEngine(
    private val context: Context,
    private val audioHelper: AudioRecorderHelper
) {
    private val cloneClient = SelfHostedCloneClient(context)
    val sarvamService = SarvamTtsService(context, audioHelper)

    fun checkAvailability(): EngineAvailabilityStatus {
        val cloneReady = cloneClient.loadConfig().isReady && cloneClient.resolveSavedReferenceSample() != null
        val sarvamReady = sarvamService.isConfigured()
        val active = when {
            cloneReady -> VoiceProviderEngine.CUSTOM_CLONE_SERVER
            sarvamReady -> VoiceProviderEngine.SARVAM_BULBUL
            else -> VoiceProviderEngine.GEMINI_AUDIO
        }
        val label = when (active) {
            VoiceProviderEngine.CUSTOM_CLONE_SERVER -> "My Cloned Voice Server active (IndicF5 / XTTS-v2)"
            VoiceProviderEngine.SARVAM_BULBUL -> "Sarvam AI Bulbul v4-flash (48kHz Studio TA/EN)"
            VoiceProviderEngine.GEMINI_AUDIO -> "Gemini Human Voice (ta-IN / en-IN • Auto Fallback)"
            VoiceProviderEngine.ON_DEVICE_NEURAL -> "On-Device HD TTS"
        }
        return EngineAvailabilityStatus(
            cloneServerReady = cloneReady,
            geminiConfigured = true,
            activeEngine = active,
            summaryLabel = label
        )
    }

    /**
     * Synthesizes a full script (Short or multi-minute Newsline) using natural human
     * Gemini TTS split across sentence chunks and stitched with natural breathing pauses.
     */
    suspend fun synthesizeScriptToWav(
        scriptText: String,
        voice: NeuralVoiceOption,
        languageMix: ScriptLanguageMix,
        emotion: SpeechEmotionCue = SpeechEmotionCue.WARM_EXPLAINER,
        speakingRate: Float = 1.0f,
        outputFile: File
    ): Result<SynthesizedClip> = withContext(Dispatchers.IO) {
        val cleaned = scriptText
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("[#*_`~>•▪■]+"), " ")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
        if (cleaned.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Script is empty. Generate or enter narration first."))
        }
        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val chunks = splitScriptIntoNaturalChunks(cleaned, maxChars = 900)
        if (chunks.size == 1) {
            return@withContext synthesizeLineToWav(
                text = chunks.first(),
                voice = voice,
                languageMix = languageMix,
                emotion = emotion,
                speakingRate = speakingRate,
                outputFile = outputFile
            )
        }

        val tempDir = File(context.cacheDir, "tts_chunks").apply { mkdirs() }
        val chunkFiles = mutableListOf<File>()
        var usedGeminiCount = 0
        var lastFallbackReason: String? = null
        var firstEngine = VoiceProviderEngine.GEMINI_AUDIO
        try {
            chunks.forEachIndexed { idx, chunk ->
                val partFile = File(tempDir, "part_${System.currentTimeMillis()}_$idx.wav")
                val res = synthesizeLineToWav(
                    text = chunk,
                    voice = voice,
                    languageMix = languageMix,
                    emotion = emotion,
                    speakingRate = speakingRate,
                    outputFile = partFile
                )
                val clip = res.getOrElse { err ->
                    return@withContext Result.failure(err)
                }
                if (idx == 0) firstEngine = clip.usedEngine
                if (clip.usedEngine == VoiceProviderEngine.GEMINI_AUDIO) usedGeminiCount++
                if (clip.fallbackReason != null) lastFallbackReason = clip.fallbackReason
                chunkFiles.add(clip.wavFile)
            }

            val mergedOk = audioHelper.mergeWavFilesWithPause(chunkFiles, outputFile, pauseMs = 320)
            if (!mergedOk) {
                chunkFiles.first().copyTo(outputFile, overwrite = true)
            }
            val durationMs = probeWavOrMediaDurationMs(outputFile).coerceAtLeast(1000L)
            val finalEngine = when {
                firstEngine == VoiceProviderEngine.CUSTOM_CLONE_SERVER -> VoiceProviderEngine.CUSTOM_CLONE_SERVER
                usedGeminiCount > 0 -> VoiceProviderEngine.GEMINI_AUDIO
                else -> VoiceProviderEngine.ON_DEVICE_NEURAL
            }
            Result.success(
                SynthesizedClip(
                    wavFile = outputFile,
                    durationMs = durationMs,
                    usedEngine = finalEngine,
                    fallbackReason = if (usedGeminiCount == 0) lastFallbackReason else null
                )
            )
        } finally {
            chunkFiles.forEach { runCatching { it.delete() } }
        }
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

        // 1. Primary Cloud TTS: Sarvam AI Bulbul v4-flash (with automatic bulbul:v3 fallback) when configured
        if (sarvamService.isConfigured()) {
            val sarvamRes = sarvamService.synthesizeToWav(
                scriptText = safeText,
                languageMix = languageMix,
                speakerId = voice.sarvamSpeakerId,
                pace = (speakingRate * emotion.paceMultiplier).coerceIn(0.5f, 2.0f),
                pitch = emotion.pitchOffset.coerceIn(-0.5f, 0.5f),
                loudness = 1.2f,
                outputFile = outputFile
            )
            if (sarvamRes.isSuccess) {
                val dur = probeWavOrMediaDurationMs(outputFile)
                return@withContext Result.success(
                    SynthesizedClip(outputFile, dur, VoiceProviderEngine.SARVAM_BULBUL)
                )
            }
            Log.w(TAG, "Sarvam Bulbul TTS failed, falling back to Gemini TTS: ${sarvamRes.exceptionOrNull()?.message}")
        }

        // 2. Fallback Cloud TTS: Keyless Gemini Human TTS via Firebase AI Logic (AUDIO response modality + SpeechConfig)
        val geminiRes = synthesizeGeminiExpressiveAudio(
            text = safeText,
            voice = voice,
            emotion = emotion,
            languageMix = languageMix,
            speakingRate = speakingRate,
            outFile = outputFile
        )
        if (geminiRes.isSuccess) {
            val dur = probeWavOrMediaDurationMs(outputFile)
            return@withContext Result.success(
                SynthesizedClip(outputFile, dur, VoiceProviderEngine.GEMINI_AUDIO)
            )
        }
        val geminiErr = geminiRes.exceptionOrNull()
        val fallbackReason = geminiErr?.localizedMessage ?: geminiErr?.javaClass?.simpleName ?: "Gemini TTS unavailable"
        Log.e(TAG, "Gemini human TTS failed — falling back to device TTS: $fallbackReason", geminiErr)
        if (geminiErr != null) {
            runCatching { CrashReporter.recordNonFatal(geminiErr, action = "Gemini Human TTS (${languageMix.sarvamCode})") }
        }

        // 2. Offline safety net: best available HD on-device Indian English / Tamil voice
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
                    SynthesizedClip(
                        wavFile = outputFile,
                        durationMs = dur.coerceAtLeast(350L),
                        usedEngine = VoiceProviderEngine.ON_DEVICE_NEURAL,
                        fallbackReason = fallbackReason
                    )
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
        }.take(200)
        val previewDir = File(context.filesDir, "audio").apply { mkdirs() }
        val previewFile = File(previewDir, "preview_${voice.id}_${System.currentTimeMillis()}.wav")
        return synthesizeLineToWav(
            text = sample,
            voice = voice,
            languageMix = languageMix,
            emotion = emotion,
            speakingRate = 1.0f,
            outputFile = previewFile
        )
    }

    /**
     * Calls Gemini 3.1 Flash TTS through Firebase AI Logic with explicit AUDIO response modality,
     * prebuilt voice selection, regional locale (ta-IN / en-IN), and Director-style prompting so
     * instructions are never read aloud and output sounds warm and authentically human.
     */
    @OptIn(PublicPreviewAPI::class)
    private suspend fun synthesizeGeminiExpressiveAudio(
        text: String,
        voice: NeuralVoiceOption,
        emotion: SpeechEmotionCue,
        languageMix: ScriptLanguageMix,
        speakingRate: Float,
        outFile: File
    ): Result<Unit> {
        return try {
            val languageCode = when (languageMix) {
                ScriptLanguageMix.TAMIL, ScriptLanguageMix.TANGLISH -> "ta-IN"
                ScriptLanguageMix.ENGLISH -> "en-IN"
            }
            val accentNote = when (languageMix) {
                ScriptLanguageMix.TAMIL ->
                    "Authentic native Tamil Nadu (Chennai) accent. Natural everyday human Tamil pronunciation, warm vowels, real breathing pauses, zero robotic cadence."
                ScriptLanguageMix.TANGLISH ->
                    "Natural Chennai bilingual Tanglish accent. Pronounce Tamil words natively and English words in a relaxed South Indian accent, seamlessly flowing like a real Tamil YouTuber."
                ScriptLanguageMix.ENGLISH ->
                    "Authentic warm Indian English accent (South Indian broadcast clarity). Natural human melody, varied pitch, realistic breaths — not American, not British, not robotic."
            }
            val paceNote = when {
                speakingRate >= 1.12f -> "Slightly brisk, lively conversational pace."
                speakingRate <= 0.92f -> "Calm, unhurried, reflective pacing with comfortable breath pauses."
                else -> "Natural conversational human pace with subtle rhythm variation."
            }

            val model = Firebase.ai.generativeModel(
                modelName = GEMINI_TTS_MODEL,
                generationConfig = generationConfig {
                    responseModalities = listOf(ResponseModality.AUDIO)
                    speechConfig = SpeechConfig(
                        voice = Voice(voiceName = voice.geminiVoiceName),
                        languageCode = languageCode
                    )
                }
            )

            // Director-style prompt structure with strict TRANSCRIPT delimiter prevents reading notes aloud.
            val prompt = buildString {
                appendLine("Synthesize natural human speech for the transcript below.")
                appendLine()
                appendLine("# AUDIO PROFILE: ${voice.displayName}")
                appendLine(voice.directorProfile)
                appendLine()
                appendLine("### DIRECTOR'S NOTES")
                appendLine("Accent: $accentNote")
                appendLine("Style: ${emotion.stylePrompt}. Sound genuinely human — subtle warmth, natural phrasing, organic inflection.")
                appendLine("Pacing: $paceNote")
                appendLine("Rule: Speak ONLY the words under TRANSCRIPT. Never read any heading or note aloud.")
                appendLine()
                appendLine("#### TRANSCRIPT")
                append(text.take(1000))
            }

            val response = withTimeout(GEMINI_CHUNK_TIMEOUT_MS) {
                model.generateContent(content { text(prompt) })
            }
            val candidateParts = response.candidates.firstOrNull()?.content?.parts.orEmpty()
            val audioPart = candidateParts.filterIsInstance<InlineDataPart>().firstOrNull { part ->
                part.mimeType.startsWith("audio/", ignoreCase = true)
            } ?: return Result.failure(
                IllegalStateException("Gemini TTS returned no audio bytes (check App Check / network).")
            )

            val rawAudio = audioPart.inlineData
            if (rawAudio.size < 128) {
                return Result.failure(IllegalStateException("Gemini TTS returned an empty audio clip."))
            }
            val mime = audioPart.mimeType.lowercase()
            if (mime.contains("pcm") || mime.contains("l16")) {
                val parsedRate = SAMPLE_RATE_REGEX.find(mime)?.groupValues?.get(1)?.toIntOrNull()
                    ?.takeIf { it in 8_000..48_000 } ?: 24_000
                outFile.writeBytes(SkitAudioStitcher.wrapPcm16MonoAsWav(rawAudio, sampleRate = parsedRate))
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

    private fun splitScriptIntoNaturalChunks(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val sentences = text.split(Regex("(?<=[.!?।\\n])\\s+"))
        val chunks = mutableListOf<String>()
        val current = StringBuilder()
        for (sentence in sentences) {
            val s = sentence.trim()
            if (s.isEmpty()) continue
            if (current.isNotEmpty() && current.length + s.length + 1 > maxChars) {
                chunks.add(current.toString().trim())
                current.setLength(0)
            }
            if (s.length > maxChars) {
                s.chunked(maxChars).forEach { part ->
                    if (current.isNotEmpty()) {
                        chunks.add(current.toString().trim())
                        current.setLength(0)
                    }
                    chunks.add(part)
                }
            } else {
                if (current.isNotEmpty()) current.append(' ')
                current.append(s)
            }
        }
        if (current.isNotEmpty()) chunks.add(current.toString().trim())
        return chunks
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
