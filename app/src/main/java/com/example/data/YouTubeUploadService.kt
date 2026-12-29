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

    fun buildAnalyticsAuthorizationRequest(): AuthorizationRequest =
        AuthorizationRequest.builder()
            .setRequestedScopes(listOf(Scope(YOUTUBE_READONLY_SCOPE)))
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
        publishAtIsoUtc: String? = null,
        onProgress: (Float) -> Unit = {}
    ): Result<YouTubeUploadResult> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Connect your YouTube account first."))
        }
        if (!videoFile.exists() || videoFile.length() < 1024L) {
            return@withContext Result.failure(IllegalStateException("Rendered MP4 file is missing or empty."))
        }

        val scheduledUtc = publishAtIsoUtc?.trim().orEmpty()
        val safePrivacy = if (scheduledUtc.isNotBlank()) {
            "private" // YouTube Data API v3 requires privacyStatus=private when publishAt is set
        } else {
            when (privacyStatus.lowercase()) {
                "public", "unlisted", "private" -> privacyStatus.lowercase()
                else -> "private"
            }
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
                    if (scheduledUtc.isNotBlank()) {
                        put("publishAt", scheduledUtc)
                    }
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
                    privacyStatus = if (scheduledUtc.isNotBlank()) "scheduled ($scheduledUtc)" else safePrivacy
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

    suspend fun uploadCaptionsSrt(
        accessToken: String,
        videoId: String,
        srtText: String,
        languageCode: String
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || videoId.isBlank() || srtText.isBlank()) {
            return@withContext Result.failure(IllegalStateException("Missing captions upload parameters."))
        }
        var conn: HttpURLConnection? = null
        try {
            val boundary = "nr_cap_${System.currentTimeMillis()}"
            val metaJson = JSONObject().apply {
                put(
                    "snippet",
                    JSONObject().apply {
                        put("videoId", videoId)
                        put("language", languageCode.ifBlank { "ta" })
                        put("name", if (languageCode == "en") "English Subtitles" else "Tamil Subtitles")
                        put("isDraft", false)
                    }
                )
            }.toString()
            val payload = buildString {
                append("--$boundary\r\n")
                append("Content-Type: application/json; charset=UTF-8\r\n\r\n")
                append(metaJson).append("\r\n")
                append("--$boundary\r\n")
                append("Content-Type: application/octet-stream\r\n\r\n")
                append(srtText).append("\r\n")
                append("--$boundary--\r\n")
            }.toByteArray(Charsets.UTF_8)

            val url = URL("https://www.googleapis.com/upload/youtube/v3/captions?part=snippet&uploadType=multipart")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "multipart/related; boundary=$boundary")
                setFixedLengthStreamingMode(payload.size)
            }
            conn.outputStream.use { it.write(payload) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return@withContext Result.failure(parseYouTubeException(code, body))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun uploadThumbnail(
        accessToken: String,
        videoId: String,
        pngFile: File
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (accessToken.isBlank() || videoId.isBlank() || !pngFile.exists()) {
            return@withContext Result.failure(IllegalStateException("Missing thumbnail upload parameters."))
        }
        var conn: HttpURLConnection? = null
        try {
            val bytes = pngFile.readBytes()
            val url = URL("https://www.googleapis.com/upload/youtube/v3/thumbnails/set?videoId=$videoId&uploadType=media")
            conn = (url.openConnection() as HttpURLConnection).apply {
                requestMethod = "POST"
                doOutput = true
                connectTimeout = 20_000
                readTimeout = 30_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Content-Type", "image/png")
                setFixedLengthStreamingMode(bytes.size)
            }
            conn.outputStream.use { it.write(bytes) }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                return@withContext Result.failure(parseYouTubeException(code, body))
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun fetchChannelAnalytics(accessToken: String): Result<YouTubeChannelAnalytics> =
        withContext(Dispatchers.IO) {
            if (accessToken.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Connect YouTube Analytics first."))
            }
            try {
                val channelJson = getJson(
                    "https://www.googleapis.com/youtube/v3/channels?part=snippet,statistics&mine=true",
                    accessToken
                ).getOrElse { return@withContext Result.failure(it) }

                val channelItem = channelJson.optJSONArray("items")?.optJSONObject(0)
                    ?: return@withContext Result.failure(IllegalStateException("No YouTube channel found on this Google account."))
                val cId = channelItem.optString("id")
                val cSnippet = channelItem.optJSONObject("snippet")
                val cStats = channelItem.optJSONObject("statistics")

                val searchRes = getJson(
                    "https://www.googleapis.com/youtube/v3/search?part=snippet&forMine=true&type=video&order=date&maxResults=8",
                    accessToken
                ).getOrNull()

                val videoIds = buildList {
                    val items = searchRes?.optJSONArray("items")
                    if (items != null) {
                        for (i in 0 until items.length()) {
                            val idObj = items.optJSONObject(i)?.optJSONObject("id")
                            val vid = idObj?.optString("videoId").orEmpty()
                            if (vid.isNotBlank()) add(vid)
                        }
                    }
                }

                val recentStats = if (videoIds.isNotEmpty()) {
                    val statsJson = getJson(
                        "https://www.googleapis.com/youtube/v3/videos?part=snippet,statistics&id=${videoIds.joinToString(",")}",
                        accessToken
                    ).getOrNull()
                    val arr = statsJson?.optJSONArray("items")
                    buildList {
                        if (arr != null) {
                            for (i in 0 until arr.length()) {
                                val v = arr.optJSONObject(i) ?: continue
                                val sn = v.optJSONObject("snippet")
                                val st = v.optJSONObject("statistics")
                                add(
                                    YouTubeRecentVideoStat(
                                        videoId = v.optString("id"),
                                        title = sn?.optString("title").orEmpty(),
                                        publishedAt = sn?.optString("publishedAt").orEmpty().take(10),
                                        viewCount = st?.optString("viewCount")?.toLongOrNull() ?: 0L,
                                        likeCount = st?.optString("likeCount")?.toLongOrNull() ?: 0L,
                                        commentCount = st?.optString("commentCount")?.toLongOrNull() ?: 0L
                                    )
                                )
                            }
                        }
                    }
                } else emptyList()

                Result.success(
                    YouTubeChannelAnalytics(
                        channelId = cId,
                        title = cSnippet?.optString("title", "My Channel").orEmpty().ifBlank { "My Channel" },
                        customHandle = cSnippet?.optString("customUrl").orEmpty(),
                        subscriberCount = cStats?.optString("subscriberCount")?.toLongOrNull() ?: 0L,
                        totalViews = cStats?.optString("viewCount")?.toLongOrNull() ?: 0L,
                        videoCount = cStats?.optString("videoCount")?.toLongOrNull() ?: 0L,
                        recentVideos = recentStats
                    )
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Result.failure(e)
            }
        }

    private fun getJson(urlStr: String, accessToken: String): Result<JSONObject> {
        var conn: HttpURLConnection? = null
        return try {
            conn = (URL(urlStr).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                setRequestProperty("Authorization", "Bearer $accessToken")
                setRequestProperty("Accept", "application/json")
            }
            val code = conn.responseCode
            val body = (if (code in 200..299) conn.inputStream else conn.errorStream)
                ?.bufferedReader()?.use { it.readText() }.orEmpty()
            if (code !in 200..299) {
                Result.failure(parseYouTubeException(code, body))
            } else {
                Result.success(JSONObject(body))
            }
        } catch (e: Exception) {
            Result.failure(e)
        } finally {
            conn?.disconnect()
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
