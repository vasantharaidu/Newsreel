package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import java.net.URLEncoder

private const val TAG = "SafePhotoService"

data class SafeRealPhoto(
    val id: String,
    val title: String,
    val thumbUrl: String,
    val downloadUrl: String,
    val licenseName: String,
    val isAttributionRequired: Boolean,
    val artist: String,
    val sourcePageUrl: String
) {
    val attributionLine: String
        get() = if (isAttributionRequired) {
            "Photo: ${artist.ifBlank { "Wikimedia Contributor" }} ($licenseName) via Wikimedia Commons"
        } else {
            "Photo: Public Domain / CC0 via Wikimedia Commons"
        }
}

/**
 * Fetches real, copyright-free photographs (Public Domain, CC0, and CC BY with auto-attribution)
 * from the Wikimedia Commons public API — no API key required.
 */
class CopyrightFreeImageService {

    suspend fun searchPhotos(query: String): Result<List<SafeRealPhoto>> = withContext(Dispatchers.IO) {
        val cleanQuery = query.trim().ifBlank { "India news" }
        var conn: HttpURLConnection? = null
        try {
            val encoded = URLEncoder.encode("$cleanQuery filetype:bitmap", "UTF-8")
            val apiUrl = "https://commons.wikimedia.org/w/api.php" +
                "?action=query" +
                "&generator=search" +
                "&gsrnamespace=6" +
                "&gsrlimit=24" +
                "&gsrsearch=$encoded" +
                "&prop=imageinfo" +
                "&iiprop=url|mime|size|extmetadata" +
                "&iiurlwidth=1080" +
                "&format=json"

            conn = (URL(apiUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 12_000
                readTimeout = 15_000
                setRequestProperty("User-Agent", "NewsReelStudio/1.0 (Android; YouTube Shorts Creator)")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Photo search returned HTTP $code"))
            }

            val body = conn.inputStream.bufferedReader().use { it.readText() }
            val root = JSONObject(body)
            val pages = root.optJSONObject("query")?.optJSONObject("pages")
                ?: return@withContext Result.success(emptyList())

            val results = mutableListOf<SafeRealPhoto>()
            val keys = pages.keys()
            while (keys.hasNext()) {
                val page = pages.optJSONObject(keys.next()) ?: continue
                val infoArr = page.optJSONArray("imageinfo") ?: continue
                val info = infoArr.optJSONObject(0) ?: continue

                val mime = info.optString("mime").lowercase()
                if (mime != "image/jpeg" && mime != "image/png") continue

                val width = info.optInt("width", 0)
                val height = info.optInt("height", 0)
                if (width < 400 || height < 300) continue

                val ext = info.optJSONObject("extmetadata")
                val rawLicense = ext?.optJSONObject("LicenseShortName")?.optString("value").orEmpty().trim()
                val usageTerms = ext?.optJSONObject("UsageTerms")?.optString("value").orEmpty().trim()
                val combinedLicense = "$rawLicense $usageTerms".lowercase()

                // Strictly exclude Non-Commercial (NC), No-Derivatives (ND), or unknown/restricted licenses
                if (combinedLicense.isBlank()) continue
                if ("non-commercial" in combinedLicense || "nc" in Regex("\\bnc\\b").find(combinedLicense)?.value.orEmpty()) continue
                if ("no-deriv" in combinedLicense || Regex("\\bnd\\b").containsMatchIn(combinedLicense)) continue

                val isPdOrCc0 = "public domain" in combinedLicense ||
                    "pd-" in combinedLicense ||
                    "cc0" in combinedLicense ||
                    "pdm" in combinedLicense
                val isCcBy = "cc by" in combinedLicense || "cc-by" in combinedLicense

                if (!isPdOrCc0 && !isCcBy) continue

                val thumbUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                val downloadUrl = info.optString("thumburl").ifBlank { info.optString("url") }
                if (!thumbUrl.startsWith("https://")) continue

                val rawTitle = page.optString("title").removePrefix("File:").substringBeforeLast(".")
                    .replace("_", " ").trim()
                // Skip icons, maps, charts, seals, logos, flags
                val lowerTitle = rawTitle.lowercase()
                if (listOf("logo", "icon", "flag", "seal", "emblem", "coat of arms", "diagram", "chart", "map of", "signature", "stamp").any { it in lowerTitle }) {
                    continue
                }

                val rawArtist = ext?.optJSONObject("Artist")?.optString("value").orEmpty()
                val cleanArtist = stripHtml(rawArtist).take(60)
                val licenseLabel = when {
                    "cc0" in combinedLicense -> "CC0"
                    isPdOrCc0 -> "PUBLIC DOMAIN"
                    else -> rawLicense.ifBlank { "CC BY" }.take(18).uppercase()
                }
                val pageUrl = info.optString("descriptionurl").ifBlank {
                    "https://commons.wikimedia.org/wiki/" + URLEncoder.encode(page.optString("title"), "UTF-8")
                }

                results.add(
                    SafeRealPhoto(
                        id = page.optString("pageid", thumbUrl.hashCode().toString()),
                        title = rawTitle.take(80),
                        thumbUrl = thumbUrl,
                        downloadUrl = downloadUrl,
                        licenseName = licenseLabel,
                        isAttributionRequired = !isPdOrCc0,
                        artist = cleanArtist,
                        sourcePageUrl = pageUrl
                    )
                )
            }

            // Prioritize Public Domain & CC0 photos first (zero attribution required)
            val sorted = results.sortedBy { if (it.isAttributionRequired) 1 else 0 }.take(18)
            Result.success(sorted)
        } catch (e: Exception) {
            Log.e(TAG, "Wikimedia photo search failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Failed to search copyright-free photos."))
        } finally {
            conn?.disconnect()
        }
    }

    suspend fun downloadPhotoToInternal(
        context: Context,
        photo: SafeRealPhoto,
        shortId: String
    ): Result<String> = withContext(Dispatchers.IO) {
        var conn: HttpURLConnection? = null
        try {
            val imgDir = File(context.filesDir, "images").apply { mkdirs() }
            val ext = if (photo.downloadUrl.lowercase().contains(".png")) "png" else "jpg"
            val fileName = "safe_real_${shortId}_${System.currentTimeMillis()}.$ext"
            val destFile = File(imgDir, fileName)

            conn = (URL(photo.downloadUrl).openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                connectTimeout = 15_000
                readTimeout = 20_000
                instanceFollowRedirects = true
                setRequestProperty("User-Agent", "NewsReelStudio/1.0 (Android; YouTube Shorts Creator)")
            }

            val code = conn.responseCode
            if (code !in 200..299) {
                return@withContext Result.failure(IllegalStateException("Image download returned HTTP $code"))
            }

            conn.inputStream.use { input ->
                destFile.outputStream().use { out -> input.copyTo(out) }
            }
            if (destFile.length() < 1024L) {
                destFile.delete()
                return@withContext Result.failure(IllegalStateException("Downloaded image was empty."))
            }
            Result.success(fileName)
        } catch (e: Exception) {
            Log.e(TAG, "Download failed for ${photo.downloadUrl}", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Could not download photo."))
        } finally {
            conn?.disconnect()
        }
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace(Regex("\\s+"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .trim()
}
