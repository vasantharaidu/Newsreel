package com.example.data

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.util.concurrent.TimeUnit

private const val TAG = "AppUpdateService"
private const val GITHUB_RELEASES_API = "https://api.github.com/repos/vasantharaidu/Newsreel/releases/latest"
private const val GITHUB_RELEASES_PAGE = "https://github.com/vasantharaidu/Newsreel/releases/latest"
private const val INSTALL_REQUEST_CODE = 4209

data class AppReleaseInfo(
    val currentVersion: String,
    val latestTag: String,
    val releaseName: String,
    val releaseNotes: String,
    val publishedDate: String,
    val apkDownloadUrl: String,
    val releasePageUrl: String,
    val hasUpdate: Boolean,
    val apkSizeMb: Double,
    val apkSizeBytes: Long = 0L,
    val hasDirectApk: Boolean = false
)

class AppUpdateService(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build(),
    private val installClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .followRedirects(true)
        .followSslRedirects(true)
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
                        apkDownloadUrl = apkUrl,
                        releasePageUrl = htmlUrl,
                        hasUpdate = hasUpdate,
                        apkSizeMb = if (apkSizeBytes > 0L) apkSizeBytes / (1024.0 * 1024.0) else 0.0,
                        apkSizeBytes = apkSizeBytes,
                        hasDirectApk = apkUrl.isNotBlank()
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

    /**
     * Streams the release APK directly from GitHub into Android's PackageInstaller session.
     * No APK file is written to Downloads, Files, or app cache.
     */
    suspend fun streamAndInstallUpdate(
        context: Context,
        apkUrl: String,
        expectedSizeBytes: Long,
        onStatus: (AppUpdateInstallStatus) -> Unit
    ): Result<Unit> = withContext(Dispatchers.IO) {
        if (!isTrustedGitHubUrl(apkUrl) || !apkUrl.lowercase().contains(".apk")) {
            val err = IllegalArgumentException("Invalid or untrusted update package URL.")
            onStatus(AppUpdateInstallStatus.Failed(err.message.orEmpty()))
            return@withContext Result.failure(err)
        }
        if (!canRequestPackageInstalls(context)) {
            onStatus(AppUpdateInstallStatus.NeedsInstallPermission)
            return@withContext Result.success(Unit)
        }

        val packageInstaller = context.packageManager.packageInstaller
        var sessionId = -1
        var session: PackageInstaller.Session? = null
        var committed = false

        try {
            onStatus(
                AppUpdateInstallStatus.Streaming(
                    bytesDownloaded = 0L,
                    totalBytes = expectedSizeBytes.coerceAtLeast(0L),
                    percent = 0
                )
            )

            val request = Request.Builder()
                .url(apkUrl)
                .header("Accept", "application/vnd.android.package-archive, application/octet-stream, */*")
                .header("User-Agent", "NewsReelStudio/${BuildConfig.VERSION_NAME}")
                .build()

            val call = installClient.newCall(request)
            call.execute().use { response ->
                if (!response.isSuccessful) {
                    throw IllegalStateException("Update server returned HTTP ${response.code}.")
                }
                val finalUrl = response.request.url
                if (!finalUrl.isHttps || !isTrustedHost(finalUrl.host)) {
                    throw SecurityException("Redirected update host was not trusted.")
                }
                val body = response.body ?: throw IllegalStateException("Empty update stream.")
                val contentType = body.contentType()?.toString()?.lowercase().orEmpty()
                if (contentType.contains("text/html")) {
                    throw IllegalStateException("Release link returned a web page instead of an app package.")
                }

                val totalBytes = body.contentLength().takeIf { it > 0L } ?: expectedSizeBytes.coerceAtLeast(0L)

                val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
                    setAppPackageName(context.packageName)
                    if (totalBytes > 0L) {
                        setSize(totalBytes)
                    }
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_REQUIRED)
                    }
                }

                sessionId = packageInstaller.createSession(params)
                session = packageInstaller.openSession(sessionId)

                val streamSize = if (totalBytes > 0L) totalBytes else -1L
                session!!.openWrite("newsreel_update.apk", 0L, streamSize).use { out ->
                    body.byteStream().use { input ->
                        val buffer = ByteArray(64 * 1024)
                        var downloaded = 0L
                        var lastEmitMs = 0L
                        var lastPercent = -1

                        while (true) {
                            currentCoroutineContext().ensureActive()
                            val read = input.read(buffer)
                            if (read == -1) break
                            out.write(buffer, 0, read)
                            downloaded += read

                            val percent = if (totalBytes > 0L) {
                                ((downloaded * 100L) / totalBytes).toInt().coerceIn(0, 100)
                            } else {
                                -1
                            }
                            val now = System.currentTimeMillis()
                            if (now - lastEmitMs >= 120L || percent != lastPercent) {
                                lastEmitMs = now
                                lastPercent = percent
                                onStatus(
                                    AppUpdateInstallStatus.Streaming(
                                        bytesDownloaded = downloaded,
                                        totalBytes = totalBytes,
                                        percent = percent
                                    )
                                )
                            }
                        }

                        if (downloaded == 0L) {
                            throw IllegalStateException("Update stream was empty.")
                        }
                    }
                    session!!.fsync(out)
                }

                currentCoroutineContext().ensureActive()
                onStatus(AppUpdateInstallStatus.Committing)

                val receiverIntent = Intent(context, AppUpdateInstallReceiver::class.java).apply {
                    `package` = context.packageName
                }
                val flags = PendingIntent.FLAG_UPDATE_CURRENT or
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) PendingIntent.FLAG_MUTABLE else 0
                val pendingIntent = PendingIntent.getBroadcast(
                    context,
                    INSTALL_REQUEST_CODE,
                    receiverIntent,
                    flags
                )

                session!!.commit(pendingIntent.intentSender)
                committed = true
                Result.success(Unit)
            }
        } catch (e: CancellationException) {
            if (!committed) {
                runCatching { session?.abandon() }
                onStatus(AppUpdateInstallStatus.Idle)
            }
            throw e
        } catch (e: Exception) {
            if (!committed) {
                runCatching {
                    session?.abandon()
                    if (sessionId >= 0) packageInstaller.abandonSession(sessionId)
                }
            }
            Log.e(TAG, "Direct in-app update failed", e)
            val msg = e.localizedMessage ?: "Direct update failed. Please try again."
            onStatus(AppUpdateInstallStatus.Failed(msg))
            Result.failure(e)
        } finally {
            runCatching { session?.close() }
        }
    }

    private fun isTrustedGitHubUrl(raw: String): Boolean {
        val lower = raw.trim().lowercase()
        return lower.startsWith("https://github.com/vasantharaidu/newsreel/") ||
            lower.startsWith("https://objects.githubusercontent.com/") ||
            lower.startsWith("https://release-assets.githubusercontent.com/")
    }

    private fun isTrustedHost(host: String): Boolean {
        val lower = host.lowercase()
        return lower == "github.com" ||
            lower == "objects.githubusercontent.com" ||
            lower == "release-assets.githubusercontent.com" ||
            lower.endsWith(".githubusercontent.com")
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

    companion object {
        fun canRequestPackageInstalls(context: Context): Boolean {
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.packageManager.canRequestPackageInstalls()
            } else {
                true
            }
        }
    }
}
