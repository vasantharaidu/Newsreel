package com.example.data

import android.content.Context
import android.util.Log
import com.google.android.gms.auth.api.identity.AuthorizationRequest
import com.google.android.gms.auth.api.identity.Identity
import com.google.android.gms.common.api.Scope
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

private const val TAG = "YouTubeUploadService"
const val YOUTUBE_UPLOAD_SCOPE = "https://www.googleapis.com/auth/youtube.upload"
const val YOUTUBE_READONLY_SCOPE = "https://www.googleapis.com/auth/youtube.readonly"

data class YouTubeChannelInfo(
    val channelId: String,
    val title: String,
    val customHandle: String
)

data class YouTubeUploadResult(
    val videoId: String,
    val videoUrl: String,
    val title: String,
    val privacyStatus: String
)

class YouTubeApiException(
    val httpCode: Int,
    val reason: String,
    override val message: String
) : IllegalStateException(message)

/**
 * Direct YouTube Data API v3 client using Google Identity Services AuthorizationClient.
 * Access tokens are passed in memory only — never written to disk, DataStore, Firestore, or logs.
 */
class YouTubeUploadService {

    /**
     * Requests only the minimal youtube.upload scope to avoid unnecessary sensitive-scope
     * rejections or granular-consent mismatches on Google's OAuth screen.
     */
    fun buildAuthorizationRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(YOUTUBE_UPLOAD_SCOPE)))
            .build()

    fun authorizationClient(context: Context) = Identity.getAuthorizationClient(context)

    suspend fun fetchMyChannel(accessToken: String): Result<YouTubeChannelInfo> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Missing YouTube authorization token."))
            }
            var conn: HttpURLConnection? = null
            try {
                val url = URL("https://www.googleapis.com/youtube/v3/channels?part=snippet&mine=true")
                conn = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15_000
                    readTimeout = 15_000
                    setRequestProperty("Authorization", "Bearer $accessToken")
                    setRequestProperty("Accept", "application/json")
                }
                val code = conn.responseCode
                val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                    ?.bufferedReader()?.use { it.readText() }.orEmpty()
                if (code !in 200..299) {
                    Log.w(TAG, "fetchMyChannel HTTP $code")
                    return@withContext Result.failure(parseYouTubeException(code, body))
                }
                val items = JSONObject(body).optJSONArray("items")
                val first = items?.optJSONObject(0)
                    ?: return@withContext Result.failure(
                        IllegalStateException("No YouTube channel found on this Google account.")
                    )
                val snippet = first.optJSONObject("snippet")
                Result.success(
                    YouTubeChannelInfo(
                        channelId = first.optString("id"),
                        title = snippet?.optString("title", "My YouTube Channel").orEmpty()
                            .ifBlank { "My YouTube Channel" },
                        customHandle = snippet?.optString("customUrl").orEmpty()
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "fetchMyChannel failed", e)
                Result.failure(e)
            } finally {
                conn?.disconnect()
            }
        }

    /**
     * Uploads a rendered MP4 Short to YouTube using the official Resumable Upload protocol.
     * Validates that the returned upload Location stays on https://www.googleapis.com before sending bytes.
     */
    suspend fun uploadShortVideo(
        accessToken: String,
        videoFile: File,
        short: ShortProject,
        privacyStatus: String = "private",
        onProgress: (Float) -> Unit = {}
    ): Result<YouTubeUploadResult> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Connect your YouTube account first."))
        }
        if (!videoFile.exists() || videoFile.length() < 1024L) {
            return@withContext Result.failure(IllegalStateException("Rendered MP4 file is missing or empty."))
        }

        val safePrivacy = when (privacyStatus.lowercase()) {
            "public", "unlisted", "private" -> privacyStatus.lowercase()
            else -> "private"
        }

        val baseTitle = short.youtubeTitle.ifBlank { short.title }.trim().take(90)
        val finalTitle = if (baseTitle.contains("#shorts", ignoreCase = true)) {
            baseTitle.take(100)
        } else {
            "$baseTitle #Shorts".take(100)
        }

        val description = buildString {
            append(short.youtubeDescription.trim())
            val tagsLine = short.hashtags.joinToString(" ") {
                if (it.startsWith("#")) it else "#$it"
            }
            if (tagsLine.isNotBlank() && !contains(tagsLine)) {
                if (isNotEmpty()) append("\n\n")
                append(tagsLine)
            }
            if (short.editConfig.viewerQuestion.isNotBlank()) {
                append("\n\nComment your answer: ")
                append(short.editConfig.viewerQuestion)
            }
            if (short.sourceHeadline.isNotBlank()) {
                append("\n\nNews reference: ")
                append(short.sourceHeadline)
            }
        }.take(4500)

        val tagsJson = JSONArray().apply {
            short.hashtags
                .map { it.removePrefix("#").trim() }
                .filter { it.isNotBlank() }
                .take(15)
                .forEach { put(it) }
            if (short.hashtags.none { it.equals("shorts", ignoreCase = true) || it.equals("#shorts", ignoreCase = true) }) {
                put("Shorts")
            }
        }

        val metadataJson = JSONObject().apply {
            put(
                "snippet",
                JSONObject().apply {
                    put("title", finalTitle)
                    put("description", description)
                    put("tags", tagsJson)
                    put("categoryId", "25") // News & Politics
                    put("defaultLanguage", if (short.languageEnum == NewsLanguage.ENGLISH) "en" else "ta")
                }
            )
            put(
                "status",
                JSONObject().apply {
                    put("privacyStatus", safePrivacy)
                    put("selfDeclaredMadeForKids", false)
                }
            )
        }.toString().toByteArray(Charsets.UTF_8)

        var initConn: HttpURLConnection? = null
        var uploadConn: HttpURLConnection? = null
        try {
            // Step 1: Initiate resumable upload session
            val initUrl = URL("https://www.googleapis.com/upload/youtube/v3/videos?uploadType=resumable&part=snippet,status")
            initConn = (initUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 25_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "application/json; charset=UTF-8")
                setRequestProperty("X-Upload-Content-Length", videoFile.length().toString())
                setRequestProperty("X-Upload-Content-Type", "video/mp4")
                setFixedLengthStreamingMode(metadataJson.size)
            }
            initConn.outputStream.use { it.write(metadataJson) }

            val initCode = initConn.responseCode
            if (initCode !in 200..299) {
                val errBody = initConn.errorStream?.bufferedReader()?.use { it.readText() }.orEmpty()
                Log.w(TAG, "Resumable upload init HTTP $initCode")
                return@withContext Result.failure(parseYouTubeException(initCode, errBody))
            }

            val location = initConn.getHeaderField("Location").orEmpty()
            val uploadUrl = runCatching { URL(location) }.getOrNull()
            if (uploadUrl == null ||
                uploadUrl.protocol != "https" ||
                !uploadUrl.host.equals("www.googleapis.com", ignoreCase = true)
            ) {
                return@withContext Result.failure(
                    IllegalStateException("YouTube returned an invalid upload endpoint.")
                )
            }

            // Step 2: Stream MP4 file bytes to resumable session URL
            val fileSize = videoFile.length()
            uploadConn = (uploadUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "PUT"
                doOutput = true
                connectTimeout = 30_000
                readTimeout = 120_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "video/mp4")
                setRequestProperty("Content-Length", fileSize.toString())
                setFixedLengthStreamingMode(fileSize)
            }

            val buffer = ByteArray(64 * 1024)
            var uploaded = 0L
            uploadConn.outputStream.use { out ->
                videoFile.inputStream().use { input ->
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        out.write(buffer, 0, read)
                        uploaded += read
                        onProgress((uploaded.toFloat() / fileSize.coerceAtLeast(1L)).coerceIn(0f, 0.98f))
                    }
                }
            }

            val uploadCode = uploadConn.responseCode
            val uploadBody = (if (uploadCode in 200..299) uploadConn.inputStream else uploadConn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (uploadCode !in 200..299) {
                Log.w(TAG, "MP4 upload HTTP $uploadCode")
                return@withContext Result.failure(parseYouTubeException(uploadCode, uploadBody))
            }

            val videoId = JSONObject(uploadBody).optString("id")
            if (videoId.isBlank()) {
                return@withContext Result.failure(
                    IllegalStateException("Upload finished, but YouTube did not return a video ID.")
                )
            }
            onProgress(1f)
            Result.success(
                YouTubeUploadResult(
                    videoId = videoId,
                    videoUrl = "https://youtube.com/shorts/$videoId",
                    title = finalTitle,
                    privacyStatus = safePrivacy
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "uploadShortVideo failed", e)
            Result.failure(e)
        } finally {
            initConn?.disconnect()
            uploadConn?.disconnect()
        }
    }

    private fun parseYouTubeException(code: Int, raw: String): YouTubeApiException {
        var detail = ""
        var reason = ""
        try {
            val errObj = JSONObject(raw).optJSONObject("error")
            detail = errObj?.optString("message").orEmpty()
            val errors = errObj?.optJSONArray("errors")
            if (errors != null && errors.length() > 0) {
                reason = errors.optJSONObject(0)?.optString("reason").orEmpty()
            }
        } catch (_: Exception) {
        }

        val lowerReason = reason.lowercase()
        val lowerDetail = detail.lowercase()
        val userMessage = when {
            code == 401 ->
                "YouTube session expired. Please reconnect your channel."
            lowerReason == "accessnotconfigured" || lowerDetail.contains("has not been used in project") || lowerDetail.contains("is disabled") ->
                "YouTube Data API v3 is disabled for Google Cloud project 522563862826. Tap 'Enable YouTube API' below, or use 'YouTube App' to upload your MP4 directly."
            lowerReason == "insufficientpermissions" || lowerDetail.contains("insufficient authentication scopes") ->
                "YouTube upload permission was missing. Tap Connect again and allow video uploads."
            lowerReason == "youtubesignuprequired" ->
                "This Google account does not have a YouTube channel yet. Create a channel in the YouTube app first."
            lowerReason == "uploadlimitexceeded" ->
                "Your YouTube channel hit its daily upload limit. Try again in 24 hours."
            lowerReason == "quotaexceeded" || (code == 403 && lowerDetail.contains("quota")) ->
                "Daily YouTube API upload quota reached. Use 'Share to YouTube App' below or try tomorrow."
            lowerReason == "accountdisabled" || lowerReason == "forbidden" ->
                "YouTube denied access for this account/channel (${detail.ifBlank { reason.ifBlank { "check channel status & OAuth test users" } }})."
            code == 403 ->
                "YouTube access denied (${listOf(reason, detail).filter { it.isNotBlank() }.joinToString(": ").ifBlank { "enable YouTube Data API v3 & add your email as an OAuth Test User" }})."
            detail.isNotBlank() ->
                "YouTube error ($code${if (reason.isNotBlank()) " $reason" else ""}): ${detail.take(160)}"
            else ->
                "YouTube request failed (HTTP $code)."
        }
        return YouTubeApiException(httpCode = code, reason = reason, message = userMessage)
    }
}
