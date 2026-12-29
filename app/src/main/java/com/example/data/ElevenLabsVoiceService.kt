package com.example.data

import android.content.Context
import android.media.MediaMetadataRetriever
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val TAG = "ElevenLabsVoice"
private const val BASE_URL = "https://api.elevenlabs.io/v1"
private const val PLACEHOLDER_KEY = "MY_ELEVENLABS_API_KEY"

data class ElevenLabsVoiceItem(
    val voiceId: String,
    val name: String,
    val category: String,
    val accent: String,
    val previewUrl: String
)

class ElevenLabsVoiceService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .build()
) {
    private fun resolveApiKey(userOverrideKey: String): String {
        val override = userOverrideKey.trim()
        if (override.isNotBlank() && override != PLACEHOLDER_KEY) return override
        val builtIn = BuildConfig.ELEVENLABS_API_KEY.trim()
        return if (builtIn.isNotBlank() && builtIn != PLACEHOLDER_KEY) builtIn else ""
    }

    fun isApiKeyConfigured(userOverrideKey: String = ""): Boolean =
        resolveApiKey(userOverrideKey).isNotBlank()

    /**
     * Lists voices available on the user's ElevenLabs account (works on the FREE tier!).
     */
    suspend fun fetchAvailableVoices(
        userOverrideKey: String = ""
    ): Result<List<ElevenLabsVoiceItem>> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(userOverrideKey)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Enter your free ElevenLabs API key (from elevenlabs.io) to load voices.")
            )
        }
        try {
            val request = Request.Builder()
                .url("$BASE_URL/voices")
                .header("xi-api-key", apiKey)
                .get()
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("ElevenLabs voices error (${response.code}): ${parseErrorMessage(rawBody)}")
                    )
                }
                val arr = JSONObject(rawBody).optJSONArray("voices")
                val voices = buildList {
                    if (arr != null) {
                        for (i in 0 until arr.length()) {
                            val obj = arr.optJSONObject(i) ?: continue
                            val id = obj.optString("voice_id")
                            if (id.isBlank()) continue
                            val labels = obj.optJSONObject("labels")
                            add(
                                ElevenLabsVoiceItem(
                                    voiceId = id,
                                    name = obj.optString("name", "ElevenLabs Voice"),
                                    category = obj.optString("category", "premade"),
                                    accent = labels?.optString("accent").orEmpty()
                                        .ifBlank { labels?.optString("description").orEmpty() },
                                    previewUrl = obj.optString("preview_url")
                                )
                            )
                        }
                    }
                }
                Result.success(voices)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "fetchAvailableVoices exception", e)
            Result.failure(e)
        }
    }

    /**
     * Clones the user's voice using ElevenLabs Instant Voice Cloning (/v1/voices/add).
     * Note: ElevenLabs requires a paid Starter+ plan for cloning; free tier can still use built-in voices.
     */
    suspend fun cloneVoice(
        name: String,
        sampleFile: File,
        userOverrideKey: String = "",
        description: String = "Personal Tamil & English news anchor voice cloned via NewsReel Studio"
    ): Result<String> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(userOverrideKey)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add your ElevenLabs API key inside Voice Studio or AI Studio Secrets.")
            )
        }
        if (!sampleFile.exists() || sampleFile.length() == 0L) {
            return@withContext Result.failure(
                IllegalArgumentException("Voice sample file is missing or empty.")
            )
        }
        try {
            val mimeType = when (sampleFile.extension.lowercase()) {
                "mp3" -> "audio/mpeg"
                "wav" -> "audio/wav"
                "m4a", "mp4" -> "audio/mp4"
                "ogg" -> "audio/ogg"
                else -> "audio/mpeg"
            }

            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("name", name.take(60))
                .addFormDataPart("description", description)
                .addFormDataPart(
                    "files",
                    sampleFile.name,
                    sampleFile.asRequestBody(mimeType.toMediaType())
                )
                .build()

            val request = Request.Builder()
                .url("$BASE_URL/voices/add")
                .header("xi-api-key", apiKey)
                .post(body)
                .build()

            httpClient.newCall(request).execute().use { response ->
                val rawBody = response.body?.string().orEmpty()
                if (!response.isSuccessful) {
                    Log.e(TAG, "Voice clone failed HTTP ${response.code}: $rawBody")
                    val detail = parseErrorMessage(rawBody)
                    val friendly = if (response.code in listOf(401, 402, 403)) {
                        "ElevenLabs cloning requires Starter+ plan. Use the FREE ElevenLabs voices list or Free On-Device Voice instead! ($detail)"
                    } else {
                        "ElevenLabs clone failed (${response.code}): $detail"
                    }
                    return@withContext Result.failure(IllegalStateException(friendly))
                }
                val voiceId = JSONObject(rawBody).optString("voice_id")
                if (voiceId.isBlank()) {
                    return@withContext Result.failure(
                        IllegalStateException("ElevenLabs did not return a voice_id.")
                    )
                }
                Result.success(voiceId)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "cloneVoice exception", e)
            Result.failure(e)
        }
    }

    /**
     * Synthesizes Tamil or English news narration using eleven_multilingual_v2.
     * Works with both FREE premade voices and cloned voices.
     */
    suspend fun synthesizeVoiceover(
        context: Context,
        voiceId: String,
        scriptText: String,
        outputFileName: String,
        userOverrideKey: String = "",
        stability: Double = 0.5,
        similarityBoost: Double = 0.78
    ): Result<Pair<File, Long>> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey(userOverrideKey)
        if (apiKey.isBlank()) {
            return@withContext Result.failure(
                IllegalStateException("Add your free ElevenLabs API key in Voice Studio or AI Studio Secrets.")
            )
        }
        if (voiceId.isBlank()) {
            return@withContext Result.failure(
                IllegalArgumentException("Select a voice from the ElevenLabs list or saved profiles first.")
            )
        }
        try {
            val payload = JSONObject().apply {
                put("text", scriptText.take(4500))
                put("model_id", "eleven_multilingual_v2")
                put(
                    "voice_settings",
                    JSONObject().apply {
                        put("stability", stability.coerceIn(0.0, 1.0))
                        put("similarity_boost", similarityBoost.coerceIn(0.0, 1.0))
                        put("use_speaker_boost", true)
                    }
                )
            }.toString()

            val request = Request.Builder()
                .url("$BASE_URL/text-to-speech/$voiceId?output_format=mp3_44100_128")
                .header("xi-api-key", apiKey)
                .header("Accept", "audio/mpeg")
                .post(payload.toRequestBody("application/json".toMediaType()))
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    val err = response.body?.string().orEmpty()
                    Log.e(TAG, "TTS failed HTTP ${response.code}: $err")
                    return@withContext Result.failure(
                        IllegalStateException("TTS failed (${response.code}): ${parseErrorMessage(err)}")
                    )
                }
                val audioDir = File(context.filesDir, "audio").apply { mkdirs() }
                val outFile = File(audioDir, outputFileName)
                response.body?.byteStream()?.use { input ->
                    outFile.outputStream().use { output ->
                        input.copyTo(output)
                    }
                } ?: return@withContext Result.failure(
                    IllegalStateException("Empty audio stream received from ElevenLabs.")
                )

                val durationMs = probeAudioDurationMs(outFile)
                Result.success(outFile to durationMs)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "synthesizeVoiceover exception", e)
            Result.failure(e)
        }
    }

    fun probeAudioDurationMs(file: File): Long {
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(file.absolutePath)
            retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 0L
        } catch (_: Exception) {
            0L
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun parseErrorMessage(raw: String): String {
        return try {
            val obj = JSONObject(raw)
            val detail = obj.opt("detail")
            when (detail) {
                is JSONObject -> detail.optString("message", raw.take(160))
                is String -> detail.take(160)
                else -> raw.take(160)
            }
        } catch (_: Exception) {
            raw.take(160)
        }
    }
}
