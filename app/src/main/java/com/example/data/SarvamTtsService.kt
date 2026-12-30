package com.example.data

import android.content.Context
import android.util.Base64
import android.util.Log
import com.example.BuildConfig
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
import java.util.Locale
import java.util.concurrent.TimeUnit

private const val TAG = "SarvamTtsService"
private const val SARVAM_ENDPOINT = "https://api.sarvam.ai/text-to-speech"
private const val PREFS_NAME = "sarvam_tts_prefs"
private const val KEY_USER_API_KEY = "sarvam_user_api_key"
private const val DEFAULT_PLACEHOLDER = "SARVAM_API_KEY_DEFAULT_VALUE"

data class CategoryAnchorRouting(
    val speakerId: String,
    val speakerLabel: String,
    val pace: Float,
    val pitch: Float,
    val categoryReason: String
)

/**
 * Sarvam AI Text-to-Speech integration:
 *  - Primary model: "bulbul:v4-flash" (expressive Tamil & Indian English)
 *  - Fallback 1: "bulbul:v3" (on model/speaker validation failure)
 *  - Splits long scripts into <= 2,400 char sentence chunks and merges returned 48kHz WAV audio.
 *  - Pre-processes numbers, ₹ currency, Cr/Lakh, percentages, and preserves native Tamil script.
 */
class SarvamTtsService(
    private val context: Context,
    private val audioHelper: AudioRecorderHelper,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(45, TimeUnit.SECONDS)
        .build()
) {
    private val prefs by lazy {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    }

    fun getSavedUserApiKey(): String = prefs.getString(KEY_USER_API_KEY, "").orEmpty().trim()

    fun saveUserApiKey(apiKey: String) {
        prefs.edit().putString(KEY_USER_API_KEY, apiKey.trim()).apply()
    }

    fun resolveApiKey(): String {
        val userKey = getSavedUserApiKey()
        if (userKey.isNotBlank()) return userKey
        val buildKey = runCatching { BuildConfig.SARVAM_API_KEY }.getOrNull().orEmpty().trim()
        return if (buildKey.isNotBlank() && buildKey != DEFAULT_PLACEHOLDER) buildKey else ""
    }

    fun isConfigured(): Boolean = resolveApiKey().isNotBlank()

    /**
     * Category-based auto-anchor routing matching Breaking/Politics, Movies/Entertainment, and Funny Events.
     */
    fun recommendAnchorForCategory(category: String): CategoryAnchorRouting {
        val cat = category.lowercase(Locale.US)
        return when {
            "movie" in cat || "cinema" in cat || "entertain" in cat -> CategoryAnchorRouting(
                speakerId = "meera",
                speakerLabel = "Expressive Movie Narrator",
                pace = 1.12f,
                pitch = 0.05f,
                categoryReason = "Movies/Entertainment preset: energetic pace 1.12x, +0.05 pitch"
            )
            "funny" in cat || "comedy" in cat || "meme" in cat || "skit" in cat -> CategoryAnchorRouting(
                speakerId = "karun",
                speakerLabel = "Lively Comedy Host",
                pace = 1.15f,
                pitch = 0.10f,
                categoryReason = "Funny Events preset: lively conversational pace 1.15x, +0.10 pitch"
            )
            else -> CategoryAnchorRouting(
                speakerId = "abhilash",
                speakerLabel = "Authoritative News Anchor",
                pace = 1.05f,
                pitch = -0.05f,
                categoryReason = "Breaking/Politics preset: crisp broadcast anchor pace 1.05x, -0.05 pitch"
            )
        }
    }

    suspend fun synthesizeToWav(
        scriptText: String,
        languageMix: ScriptLanguageMix,
        speakerId: String,
        pace: Float = 1.05f,
        pitch: Float = 0.0f,
        loudness: Float = 1.2f,
        outputFile: File
    ): Result<File> = withContext(Dispatchers.IO) {
        val apiKey = resolveApiKey()
        if (apiKey.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Sarvam AI key not configured."))
        }

        val preprocessed = preprocessForSarvam(scriptText, languageMix)
        if (preprocessed.isBlank()) {
            return@withContext Result.failure(IllegalArgumentException("Spoken script is empty."))
        }

        val chunks = splitIntoChunksUnderLimit(preprocessed, maxChars = 2400)
        val targetLang = when (languageMix) {
            ScriptLanguageMix.ENGLISH -> "en-IN"
            ScriptLanguageMix.TAMIL, ScriptLanguageMix.TANGLISH -> "ta-IN"
        }

        outputFile.parentFile?.mkdirs()
        if (outputFile.exists()) outputFile.delete()

        val tempDir = File(context.cacheDir, "sarvam_chunks").apply { mkdirs() }
        val tempFiles = mutableListOf<File>()

        try {
            // Try bulbul:v4-flash first, then automatically fall back to bulbul:v3
            val modelRes = requestSarvamBatches(
                apiKey = apiKey,
                chunks = chunks,
                targetLang = targetLang,
                model = "bulbul:v4-flash",
                speaker = speakerId,
                pace = pace.coerceIn(0.5f, 2.0f),
                pitch = pitch.coerceIn(-0.5f, 0.5f),
                loudness = loudness.coerceIn(0.1f, 2.5f),
                tempDir = tempDir,
                tempFiles = tempFiles
            ).recoverCatching { primaryErr ->
                Log.w(TAG, "bulbul:v4-flash failed (${primaryErr.message}); retrying with bulbul:v3")
                tempFiles.forEach { runCatching { it.delete() } }
                tempFiles.clear()
                requestSarvamBatches(
                    apiKey = apiKey,
                    chunks = chunks,
                    targetLang = targetLang,
                    model = "bulbul:v3",
                    speaker = safeV3Speaker(speakerId),
                    pace = pace.coerceIn(0.5f, 2.0f),
                    pitch = pitch.coerceIn(-0.5f, 0.5f),
                    loudness = loudness.coerceIn(0.1f, 2.5f),
                    tempDir = tempDir,
                    tempFiles = tempFiles
                ).getOrThrow()
            }

            modelRes.fold(
                onSuccess = { files ->
                    if (files.size == 1) {
                        files.first().copyTo(outputFile, overwrite = true)
                    } else {
                        val merged = audioHelper.mergeWavFilesWithPause(files, outputFile, pauseMs = 260)
                        if (!merged) files.first().copyTo(outputFile, overwrite = true)
                    }
                    Result.success(outputFile)
                },
                onFailure = { err ->
                    if (err is CancellationException) throw err
                    Result.failure(err)
                }
            )
        } finally {
            tempFiles.forEach { runCatching { it.delete() } }
        }
    }

    private fun requestSarvamBatches(
        apiKey: String,
        chunks: List<String>,
        targetLang: String,
        model: String,
        speaker: String,
        pace: Float,
        pitch: Float,
        loudness: Float,
        tempDir: File,
        tempFiles: MutableList<File>
    ): Result<List<File>> {
        return runCatching {
            // Sarvam API accepts up to 3 inputs per call cleanly
            val batches = chunks.chunked(3)
            var fileIndex = 0
            for (batch in batches) {
                val payload = JSONObject().apply {
                    put("inputs", JSONArray(batch))
                    put("target_language_code", targetLang)
                    put("model", model)
                    put("speaker", speaker)
                    put("pace", pace.toDouble())
                    put("pitch", pitch.toDouble())
                    put("loudness", loudness.toDouble())
                    put("speech_sample_rate", 48000)
                    put("output_audio_codec", "wav")
                    put("enable_preprocessing", true)
                }

                val body = payload.toString().toRequestBody("application/json; charset=utf-8".toMediaType())
                val request = Request.Builder()
                    .url(SARVAM_ENDPOINT)
                    .header("api-subscription-key", apiKey)
                    .header("Content-Type", "application/json")
                    .post(body)
                    .build()

                httpClient.newCall(request).execute().use { resp ->
                    val raw = resp.body?.string().orEmpty()
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Sarvam $model HTTP ${resp.code}: ${raw.take(180)}")
                    }
                    val json = JSONObject(raw)
                    val audios = json.optJSONArray("audios")
                        ?: throw IllegalStateException("Sarvam $model returned no audio array.")
                    for (i in 0 until audios.length()) {
                        val b64 = audios.optString(i)
                        if (b64.isNotBlank()) {
                            val bytes = Base64.decode(b64, Base64.DEFAULT)
                            val f = File(tempDir, "sarvam_${System.currentTimeMillis()}_${fileIndex++}.wav")
                            f.writeBytes(bytes)
                            tempFiles.add(f)
                        }
                    }
                }
            }
            if (tempFiles.isEmpty()) {
                throw IllegalStateException("Sarvam $model returned empty audio bytes.")
            }
            tempFiles.toList()
        }
    }

    /**
     * Broadcast Script Pre-Processor:
     * Normalizes numbers, ₹ currency, Cr, Lakh, percentages, and dates while preserving Tamil script.
     */
    fun preprocessForSarvam(raw: String, mix: ScriptLanguageMix): String {
        val processed = TanglishPreprocessor.preprocessForSpeech(
            rawText = raw,
            languageMix = mix,
            category = "Breaking",
            isSkitDialogue = false
        ).normalizedText

        return processed
            .replace(Regex("₹\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[Cc]r\\b"), "$1 crore rupees")
            .replace(Regex("₹\\s*([0-9]+(?:\\.[0-9]+)?)\\s*[Ll]akh\\b"), "$1 lakh rupees")
            .replace(Regex("₹\\s*([0-9,]+)"), "$1 rupees")
            .replace(Regex("(\\d+)%"), "$1 percent")
            .replace(Regex("\\b(\\d{1,2})/(\\d{1,2})/(\\d{4})\\b"), "$1 $2 $3")
            .replace(Regex("\\s{2,}"), " ")
            .trim()
    }

    private fun splitIntoChunksUnderLimit(text: String, maxChars: Int): List<String> {
        if (text.length <= maxChars) return listOf(text)
        val sentences = text.split(Regex("(?<=[.!?।\\n])\\s+"))
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        for (s in sentences) {
            val clean = s.trim()
            if (clean.isEmpty()) continue
            if (cur.isNotEmpty() && cur.length + clean.length + 1 > maxChars) {
                out.add(cur.toString().trim())
                cur.setLength(0)
            }
            if (clean.length > maxChars) {
                clean.chunked(maxChars).forEach { part ->
                    if (cur.isNotEmpty()) {
                        out.add(cur.toString().trim())
                        cur.setLength(0)
                    }
                    out.add(part)
                }
            } else {
                if (cur.isNotEmpty()) cur.append(' ')
                cur.append(clean)
            }
        }
        if (cur.isNotEmpty()) out.add(cur.toString().trim())
        return out
    }

    private fun safeV3Speaker(v4Speaker: String): String = when (v4Speaker.lowercase(Locale.US)) {
        "ananya", "meera", "divya", "vidya" -> "anushka"
        "abhilash", "karthik", "karun", "arvind" -> "abhilash"
        else -> "anushka"
    }
}
