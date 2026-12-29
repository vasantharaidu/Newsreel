package com.example.data

import android.content.Context
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.asRequestBody
import org.json.JSONObject
import java.io.File
import java.util.concurrent.TimeUnit

private const val CLONE_PREFS = "newsreel_custom_clone_server_prefs"

data class CloneServerConfig(
    val serverUrl: String = "",
    val bearerToken: String = "",
    val enabled: Boolean = false,
    val lastStatus: String = ""
) {
    val isReady: Boolean
        get() = enabled && serverUrl.startsWith("https://", ignoreCase = true) && serverUrl.length > 12
}

/**
 * Connects NewsReel Studio to a user-hosted open-source zero-shot voice cloning server
 * (e.g., IndicF5, F5-TTS, Coqui XTTS-v2, or OpenVoice running on a GPU / Hugging Face Space).
 * Enforces HTTPS and stores credentials privately in device preferences only.
 */
class SelfHostedCloneClient(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(20, TimeUnit.SECONDS)
        .readTimeout(120, TimeUnit.SECONDS)
        .writeTimeout(90, TimeUnit.SECONDS)
        .build()
) {
    private val prefs = context.applicationContext.getSharedPreferences(CLONE_PREFS, Context.MODE_PRIVATE)

    fun loadConfig(): CloneServerConfig = CloneServerConfig(
        serverUrl = prefs.getString("serverUrl", "").orEmpty(),
        bearerToken = prefs.getString("bearerToken", "").orEmpty(),
        enabled = prefs.getBoolean("enabled", false),
        lastStatus = prefs.getString("lastStatus", "").orEmpty()
    )

    fun saveConfig(config: CloneServerConfig) {
        prefs.edit()
            .putString("serverUrl", config.serverUrl.trim().trimEnd('/'))
            .putString("bearerToken", config.bearerToken.trim())
            .putBoolean("enabled", config.enabled)
            .putString("lastStatus", config.lastStatus)
            .apply()
    }

    fun clearConfig() {
        prefs.edit().clear().apply()
    }

    fun resolveSavedReferenceSample(): File? {
        val sampleName = VoiceSampleMatcher(context).loadSavedSignature()?.sampleFileName.orEmpty()
        if (sampleName.isBlank()) return null
        val audioDir = File(context.filesDir, "audio")
        val file = File(audioDir, File(sampleName).name)
        val safe = runCatching {
            file.canonicalPath.startsWith(audioDir.canonicalPath + File.separator)
        }.getOrDefault(false)
        return file.takeIf { safe && it.exists() && it.length() > 1024L }
    }

    suspend fun testHealth(serverUrl: String, bearerToken: String): Result<String> = withContext(Dispatchers.IO) {
        val cleanUrl = serverUrl.trim().trimEnd('/')
        if (!cleanUrl.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(
                IllegalArgumentException("Server URL must start with https:// for secure audio upload.")
            )
        }
        try {
            val req = Request.Builder()
                .url("$cleanUrl/health")
                .apply {
                    if (bearerToken.isNotBlank()) header("Authorization", "Bearer ${bearerToken.trim()}")
                }
                .get()
                .build()

            httpClient.newCall(req).execute().use { resp ->
                val raw = resp.body?.string().orEmpty()
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Server responded HTTP ${resp.code}: ${raw.take(120)}")
                    )
                }
                val engine = runCatching { JSONObject(raw).optString("engine", "Custom Clone Server") }
                    .getOrDefault("Custom Clone Server")
                Result.success("Connected • $engine")
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not reach server: ${e.localizedMessage}"))
        }
    }

    suspend fun synthesizeClonedWav(
        text: String,
        languageMix: ScriptLanguageMix,
        speakingRate: Float,
        outputFile: File,
        referenceOverride: File? = null
    ): Result<File> = withContext(Dispatchers.IO) {
        val cfg = loadConfig()
        if (!cfg.isReady) {
            return@withContext Result.failure(IllegalStateException("Custom voice clone server is not enabled."))
        }
        val refFile = referenceOverride ?: resolveSavedReferenceSample()
            ?: return@withContext Result.failure(
                IllegalStateException("Record or upload your 10–20s reference voice sample first.")
            )

        try {
            val langCode = when (languageMix) {
                ScriptLanguageMix.TAMIL, ScriptLanguageMix.TANGLISH -> "ta"
                ScriptLanguageMix.ENGLISH -> "en"
            }
            val mime = when (refFile.extension.lowercase()) {
                "wav" -> "audio/wav"
                "mp3" -> "audio/mpeg"
                else -> "audio/mp4"
            }
            val body = MultipartBody.Builder()
                .setType(MultipartBody.FORM)
                .addFormDataPart("text", text.take(800))
                .addFormDataPart("language", langCode)
                .addFormDataPart("speed", speakingRate.coerceIn(0.8f, 1.3f).toString())
                .addFormDataPart(
                    "reference_audio",
                    refFile.name,
                    refFile.asRequestBody(mime.toMediaType())
                )
                .build()

            val req = Request.Builder()
                .url("${cfg.serverUrl}/clone-tts")
                .apply {
                    if (cfg.bearerToken.isNotBlank()) header("Authorization", "Bearer ${cfg.bearerToken}")
                }
                .post(body)
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    val err = resp.body?.string().orEmpty()
                    return@withContext Result.failure(
                        IllegalStateException("Clone server HTTP ${resp.code}: ${err.take(140)}")
                    )
                }
                val bytes = resp.body?.bytes() ?: ByteArray(0)
                if (bytes.size < 128) {
                    return@withContext Result.failure(IllegalStateException("Clone server returned empty audio."))
                }
                outputFile.parentFile?.mkdirs()
                outputFile.writeBytes(bytes)
                Result.success(outputFile)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }
}
