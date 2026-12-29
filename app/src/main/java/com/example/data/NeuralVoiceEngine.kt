package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.InlineDataPart
import com.google.firebase.ai.type.content
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "NeuralVoiceEngine"
private const val SARVAM_TTS_URL = "https://api.sarvam.ai/text-to-speech"
private const val ELEVENLABS_BASE_URL = "https://api.elevenlabs.io/v1"
private const val SARVAM_PLACEHOLDER = "SARVAM_API_KEY_DEFAULT_VALUE"
private const val ELEVENLABS_PLACEHOLDER = "ELEVENLABS_API_KEY_DEFAULT_VALUE"

data class EngineAvailabilityStatus(
    val sarvamConfigured: Boolean,
    val elevenLabsConfigured: Boolean,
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
 * Multi-tier natural human neural voice engine:
 *  1) Primary: Sarvam AI (bulbul:v2) — authentic Chennai/Tamil & Indian-English cadence
 *  2) Secondary: ElevenLabs (eleven_multilingual_v2, pcm_24000 -> lossless WAV)
 *  3) Expressive Cloud Fallback: Gemini Native Audio TTS via keyless Firebase AI Logic
 *  4) Offline Safety Net: Tuned On-Device Neural TTS
 */
class NeuralVoiceEngine(
    private val context: Context,
    private val audioHelper: AudioRecorderHelper,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {

    fun resolveSarvamKey(): String {
        val k = runCatching { BuildConfig.SARVAM_API_KEY }.getOrDefault("").trim()
        return if (k.isNotBlank() && k != SARVAM_PLACEHOLDER && !k.startsWith("YOUR_")) k else ""
    }

    fun resolveElevenLabsKey(userOverrideKey: String = ""): String {
        val override = userOverrideKey.trim()
        if (override.isNotBlank() && override != ELEVENLABS_PLACEHOLDER && override != "MY_ELEVENLABS_API_KEY") {
            return override
        }
        val k = runCatching { BuildConfig.ELEVENLABS_API_KEY }.getOrDefault("").trim()
        return if (k.isNotBlank() && k != ELEVENLABS_PLACEHOLDER && !k.startsWith("YOUR_")) k else ""
    }

    private val cloneClient = SelfHostedCloneClient(context)

    fun checkAvailability(userElevenLabsOverride: String = ""): EngineAvailabilityStatus {
        val cloneReady = cloneClient.loadConfig().isReady && cloneClient.resolveSavedReferenceSample() != null
        val hasSarvam = resolveSarvamKey().isNotBlank()
        val hasEleven = resolveElevenLabsKey(userElevenLabsOverride).isNotBlank()
        val active = when {
            cloneReady -> VoiceProviderEngine.CUSTOM_CLONE_SERVER
            hasSarvam -> VoiceProviderEngine.SARVAM_AI
            hasEleven -> VoiceProviderEngine.ELEVENLABS
            else -> VoiceProviderEngine.GEMINI_AUDIO
        }
        val label = when (active) {
            VoiceProviderEngine.CUSTOM_CLONE_SERVER -> "My Cloned Voice Server active (IndicF5 / XTTS-v2)"
            VoiceProviderEngine.SARVAM_AI -> "Sarvam AI (bulbul:v2) active"
            VoiceProviderEngine.ELEVENLABS -> "ElevenLabs Multilingual v2 active"
            VoiceProviderEngine.GEMINI_AUDIO -> "Built-in Gemini + Free Device Voices (No Keys)"
            VoiceProviderEngine.ON_DEVICE_NEURAL -> "On-Device Neural TTS"
        }
        return EngineAvailabilityStatus(
            sarvamConfigured = hasSarvam,
            elevenLabsConfigured = hasEleven,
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
        outputFile: File,
        userElevenLabsOverride: String = ""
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

        // 1. Primary: Sarvam AI (bulbul:v2)
        val sarvamKey = resolveSarvamKey()
        if (sarvamKey.isNotBlank()) {
            val sarvamRes = synthesizeSarvamBulbul(
                apiKey = sarvamKey,
                text = safeText,
                speakerId = voice.sarvamSpeakerId,
                langCode = languageMix.sarvamCode,
                pace = (speakingRate * emotion.paceMultiplier).coerceIn(0.7f, 1.5f),
                pitch = (emotion.pitchOffset).coerceIn(-0.4f, 0.4f),
                outFile = outputFile
            )
            if (sarvamRes.isSuccess) {
                val dur = probeWavOrMediaDurationMs(outputFile)
                return@withContext Result.success(
                    SynthesizedClip(outputFile, dur, VoiceProviderEngine.SARVAM_AI)
                )
            }
            Log.w(TAG, "Sarvam AI failed, falling back: ${sarvamRes.exceptionOrNull()?.message}")
        }

        // 2. Secondary: ElevenLabs Multilingual v2 (pcm_24000 -> lossless WAV)
        val elevenKey = resolveElevenLabsKey(userElevenLabsOverride)
        if (elevenKey.isNotBlank()) {
            val elRes = synthesizeElevenLabsPcmWav(
                apiKey = elevenKey,
                voiceId = voice.elevenLabsVoiceId,
                text = safeText,
                emotion = emotion,
                outFile = outputFile
            )
            if (elRes.isSuccess) {
                val dur = probeWavOrMediaDurationMs(outputFile)
                return@withContext Result.success(
                    SynthesizedClip(outputFile, dur, VoiceProviderEngine.ELEVENLABS)
                )
            }
            Log.w(TAG, "ElevenLabs failed, falling back: ${elRes.exceptionOrNull()?.message}")
        }

        // 3. Keyless Gemini Expressive Audio TTS via Firebase AI Logic (gemini-3.1-flash-tts-preview)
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

        // 4. Final offline safety net: tuned on-device neural voice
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
        customSampleLine: String = "",
        userElevenLabsOverride: String = ""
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
            outputFile = previewFile,
            userElevenLabsOverride = userElevenLabsOverride
        )
    }

    private fun synthesizeSarvamBulbul(
        apiKey: String,
        text: String,
        speakerId: String,
        langCode: String,
        pace: Float,
        pitch: Float,
        outFile: File
    ): Result<Unit> {
        return try {
            val payload = JSONObject().apply {
                put("inputs", JSONArray().put(text.take(500)))
                put("target_language_code", langCode)
                put("speaker", speakerId)
                put("pitch", pitch.toDouble())
                put("pace", pace.toDouble())
                put("loudness", 1.35)
                put("speech_sample_rate", 24000)
                put("enable_preprocessing", true)
                put("model", "bulbul:v2")
            }.toString()

            val request = Request.Builder()
                .url(SARVAM_TTS_URL)
                .header("api-subscription-key", apiKey)
                .header("Content-Type", "application/json")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                val raw = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("Sarvam HTTP ${response.code}: ${raw.take(140)}"))
                }
                val audios = JSONObject(raw).optJSONArray("audios")
                val b64 = audios?.optString(0).orEmpty()
                if (b64.isBlank()) {
                    return Result.failure(IllegalStateException("Sarvam returned empty audio array."))
                }
                val wavBytes = Base64.decode(b64, Base64.DEFAULT)
                if (wavBytes.size < 44) {
                    return Result.failure(IllegalStateException("Sarvam returned invalid WAV data."))
                }
                outFile.writeBytes(wavBytes)
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun synthesizeElevenLabsPcmWav(
        apiKey: String,
        voiceId: String,
        text: String,
        emotion: SpeechEmotionCue,
        outFile: File
    ): Result<Unit> {
        return try {
            val style = when (emotion) {
                SpeechEmotionCue.EXCITED, SpeechEmotionCue.URGENT_ANCHOR -> 0.45
                SpeechEmotionCue.BANTER_BRISK -> 0.40
                SpeechEmotionCue.CURIOUS_UP -> 0.35
                else -> 0.25
            }
            val payload = JSONObject().apply {
                put("text", text.take(1500))
                put("model_id", "eleven_multilingual_v2")
                put(
                    "voice_settings",
                    JSONObject().apply {
                        put("stability", 0.44)
                        put("similarity_boost", 0.80)
                        put("style", style)
                        put("use_speaker_boost", true)
                    }
                )
            }.toString()

            val request = Request.Builder()
                .url("$ELEVENLABS_BASE_URL/text-to-speech/$voiceId?output_format=pcm_24000")
                .header("xi-api-key", apiKey)
                .header("Accept", "application/octet-stream")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    return Result.failure(IllegalStateException("ElevenLabs HTTP ${response.code}: ${err.take(140)}"))
                }
                val pcmBytes = response.body?.bytes() ?: ByteArray(0)
                if (pcmBytes.size < 256) {
                    return Result.failure(IllegalStateException("ElevenLabs returned empty PCM stream."))
                }
                val wavBytes = SkitAudioStitcher.wrapPcm16MonoAsWav(pcmBytes, sampleRate = 24_000)
                outFile.writeBytes(wavBytes)
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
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
        return ElevenLabsVoiceService().probeAudioDurationMs(file).coerceAtLeast(350L)
    }
}
