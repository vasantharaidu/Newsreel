package com.example.data

import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AppUpdateService"
private const val GITHUB_RELEASES_API = "https://api.github.com/repos/vasantharaidu/Newsreel/releases/latest"
private const val GITHUB_RELEASES_PAGE = "https://github.com/vasantharaidu/Newsreel/releases/latest"

data class AppReleaseInfo(
    val currentVersion: String,
    val latestTag: String,
    val releaseName: String,
    val releaseNotes: String,
    val publishedDate: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val hasUpdate: Boolean,
    val apkSizeMb: Double
)

class AppUpdateService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    suspend fun checkForUpdate(): Result<AppReleaseInfo> = withContext(Dispatchers.IO) {
        try {
            val request = Request.Builder()
                .url(GITHUB_RELEASES_API)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "NewsReelStudio/${BuildConfig.VERSION_NAME}")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return@withContext Result.failure(
                        IllegalStateException("Update check returned HTTP ${response.code}.")
                    )
                }
                val raw = response.body?.string().orEmpty()
                if (raw.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Empty response from GitHub Releases."))
                }
                val json = JSONObject(raw)
                val latestTag = json.optString("tag_name").trim().ifBlank { "v1.0" }
                val releaseName = json.optString("name").trim().ifBlank { "NewsReel Studio $latestTag" }
                val body = json.optString("body").trim().ifBlank { "Performance, stability, and feature updates." }
                val publishedAt = json.optString("published_at").take(10)
                val htmlUrl = json.optString("html_url").trim()
                    .takeIf { isTrustedGitHubUrl(it) } ?: GITHUB_RELEASES_PAGE

                var apkUrl = ""
                var apkSizeBytes = 0L
                val assets = json.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.optJSONObject(i) ?: continue
                        val name = asset.optString("name").lowercase()
                        val url = asset.optString("browser_download_url").trim()
                        if (name.endsWith(".apk") && isTrustedGitHubUrl(url)) {
                            apkUrl = url
                            apkSizeBytes = asset.optLong("size", 0L)
                            break
                        }
                    }
                }

                val currentVersion = BuildConfig.VERSION_NAME
                val hasUpdate = isNewerVersion(latestTag, currentVersion)

                Result.success(
                    AppReleaseInfo(
                        currentVersion = currentVersion,
                        latestTag = latestTag,
                        releaseName = releaseName,
                        releaseNotes = body,
                        publishedDate = publishedAt,
                        apkDownloadUrl = apkUrl.ifBlank { htmlUrl },
                        releasePageUrl = htmlUrl,
                        hasUpdate = hasUpdate,
                        apkSizeMb = if (apkSizeBytes > 0L) apkSizeBytes / (1024.0 * 1024.0) else 0.0
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Update check failed: ${e.message}")
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not check for updates."))
        }
    }

    private fun isTrustedGitHubUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.startsWith("https://github.com/vasantharaidu/newsreel/") ||
            lower.startsWith("https://objects.githubusercontent.com/")
    }

    private fun isNewerVersion(remoteTag: String, localVersion: String): Boolean {
        val remoteParts = parseVersionParts(remoteTag)
        val localParts = parseVersionParts(localVersion)
        val maxLen = maxOf(remoteParts.size, localParts.size)
        for (i in 0 until maxLen) {
            val r = remoteParts.getOrElse(i) { 0 }
            val l = localParts.getOrElse(i) { 0 }
            if (r > l) return true
            if (r < l) return false
        }
        return false
    }

    private fun parseVersionParts(raw: String): List<Int> {
        val cleaned = raw.trim().removePrefix("v").removePrefix("V")
        return cleaned.split(".", "-", "_")
            .mapNotNull { it.takeWhile(Char::isDigit).toIntOrNull() }
    }
}
