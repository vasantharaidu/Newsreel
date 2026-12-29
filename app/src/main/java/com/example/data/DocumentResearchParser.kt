package com.example.data

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.net.Uri
import android.provider.OpenableColumns
import com.google.firebase.Firebase
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeout
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.ByteArrayOutputStream
import java.util.concurrent.TimeUnit

/**
 * Extracts real article text from HTTPS URLs and SAF-picked PDFs/text documents
 * so users can research and fact-verify stories from external URLs and uploaded documents.
 */
class DocumentResearchParser(
    private val context: Context,
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(18, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()
) {

    suspend fun fetchUrlArticle(rawUrl: String): Result<NewsArticle> = withContext(Dispatchers.IO) {
        val url = rawUrl.trim().let {
            if (it.startsWith("http://", ignoreCase = true) || it.startsWith("https://", ignoreCase = true)) it
            else "https://$it"
        }
        if (!url.startsWith("https://", ignoreCase = true)) {
            return@withContext Result.failure(IllegalArgumentException("Please enter a valid HTTPS news article URL."))
        }
        try {
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "Mozilla/5.0 (Linux; Android 14) NewsReelStudio/1.0")
                .build()
            httpClient.newCall(request).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@withContext Result.failure(IllegalStateException("Could not open link (HTTP ${resp.code})."))
                }
                val html = resp.body?.string().orEmpty()
                if (html.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("The article page returned empty content."))
                }
                val ogTitle = extractMeta(html, "og:title")
                val pageTitle = Regex("<title[^>]*>(.*?)</title>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .find(html)?.groupValues?.getOrNull(1).orEmpty()
                val title = cleanHtmlText(ogTitle.ifBlank { pageTitle }).take(240)
                    .ifBlank { "Imported Article" }

                val ogDesc = cleanHtmlText(extractMeta(html, "og:description").ifBlank { extractMeta(html, "description") })
                val ogImage = extractMeta(html, "og:image").takeIf { it.startsWith("https://") }.orEmpty()
                val siteName = cleanHtmlText(extractMeta(html, "og:site_name"))
                    .ifBlank { runCatching { java.net.URL(url).host.removePrefix("www.") }.getOrDefault("Web Article") }

                val paragraphs = Regex("<p[^>]*>(.*?)</p>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL))
                    .findAll(html)
                    .map { cleanHtmlText(it.groupValues[1]) }
                    .filter { it.length >= 45 && !it.contains("cookie", ignoreCase = true) }
                    .take(10)
                    .joinToString("\n\n")

                val summary = paragraphs.ifBlank { ogDesc }.ifBlank { title }.take(2800)
                val detectedLang = if (title.any { it in '\u0B80'..'\u0BFF' } || summary.any { it in '\u0B80'..'\u0BFF' }) {
                    NewsLanguage.TAMIL
                } else {
                    NewsLanguage.ENGLISH
                }
                Result.success(
                    NewsArticle(
                        id = "url_${url.hashCode()}",
                        title = title,
                        summary = summary,
                        link = url,
                        source = siteName.take(80),
                        language = detectedLang,
                        category = "Imported URL",
                        publishedLabel = "Fetched now",
                        imageUrl = ogImage,
                        imageCredit = if (ogImage.isNotBlank()) "Image source: $siteName" else ""
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Could not fetch URL: ${e.localizedMessage}"))
        }
    }

    suspend fun extractDocument(uri: Uri): Result<NewsArticle> = withContext(Dispatchers.IO) {
        try {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val fileName = resolveFileName(uri).ifBlank { "Document" }
            val isPdf = mime.contains("pdf") || fileName.endsWith(".pdf", ignoreCase = true)

            if (!isPdf) {
                val rawText = context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }.orEmpty().trim()
                if (rawText.isBlank()) {
                    return@withContext Result.failure(IllegalStateException("Selected document is empty or unreadable."))
                }
                val firstLine = rawText.lineSequence().firstOrNull { it.isNotBlank() }?.trim().orEmpty().take(180)
                val lang = if (rawText.any { it in '\u0B80'..'\u0BFF' }) NewsLanguage.TAMIL else NewsLanguage.ENGLISH
                return@withContext Result.success(
                    NewsArticle(
                        id = "doc_${System.currentTimeMillis()}",
                        title = firstLine.ifBlank { fileName },
                        summary = rawText.take(3500),
                        link = "",
                        source = "Document: $fileName",
                        language = lang,
                        category = "Uploaded Doc",
                        publishedLabel = "Local File"
                    )
                )
            }

            // PDF extraction via Android PdfRenderer + Gemini Vision text extraction (no inventing facts)
            val pfd = context.contentResolver.openFileDescriptor(uri, "r")
                ?: return@withContext Result.failure(IllegalStateException("Cannot open selected PDF."))

            val pageBitmaps = mutableListOf<Bitmap>()
            pfd.use { descriptor ->
                PdfRenderer(descriptor).use { renderer ->
                    val pageCount = minOf(renderer.pageCount, 3)
                    for (i in 0 until pageCount) {
                        renderer.openPage(i).use { page ->
                            val scale = (1100f / page.width.coerceAtLeast(1)).coerceIn(1f, 2f)
                            val bmp = Bitmap.createBitmap(
                                (page.width * scale).toInt().coerceAtLeast(400),
                                (page.height * scale).toInt().coerceAtLeast(400),
                                Bitmap.Config.ARGB_8888
                            )
                            bmp.eraseColor(Color.WHITE)
                            page.render(bmp, null, null, PdfRenderer.Page.RENDER_MODE_FOR_DISPLAY)
                            pageBitmaps.add(bmp)
                        }
                    }
                }
            }

            if (pageBitmaps.isEmpty()) {
                return@withContext Result.failure(IllegalStateException("PDF has 0 readable pages."))
            }

            val extractedText = try {
                val model = Firebase.ai.generativeModel(
                    modelName = "gemini-3.5-flash-lite",
                    generationConfig = generationConfig {
                        maxOutputTokens = 4096
                        thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                    }
                )
                val promptContent = content {
                    text("Transcribe and summarize ONLY the factual text printed inside these PDF pages in order. Do NOT invent or assume any missing information.")
                    pageBitmaps.forEach { bmp ->
                        image(bmp)
                    }
                }
                withTimeout(35_000L) {
                    val out = model.generateContent(promptContent)
                    out.text.orEmpty().trim()
                }
            } finally {
                pageBitmaps.forEach { it.recycle() }
            }

            if (extractedText.isBlank()) {
                return@withContext Result.failure(IllegalStateException("Could not extract readable text from this PDF."))
            }
            val title = extractedText.lineSequence().firstOrNull { it.isNotBlank() }?.take(180) ?: fileName
            val lang = if (extractedText.any { it in '\u0B80'..'\u0BFF' }) NewsLanguage.TAMIL else NewsLanguage.ENGLISH
            Result.success(
                NewsArticle(
                    id = "pdf_${System.currentTimeMillis()}",
                    title = title,
                    summary = extractedText.take(3500),
                    link = "",
                    source = "PDF: $fileName",
                    language = lang,
                    category = "Uploaded PDF",
                    publishedLabel = "PDF Document"
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException("Document import failed: ${e.localizedMessage}"))
        }
    }

    private fun resolveFileName(uri: Uri): String {
        return runCatching {
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull().orEmpty()
    }

    private fun extractMeta(html: String, key: String): String {
        val pattern = Regex(
            "<meta[^>]+(?:property|name)=[\"']${Regex.escape(key)}[\"'][^>]+content=[\"']([^\"']+)[\"']",
            RegexOption.IGNORE_CASE
        )
        val revPattern = Regex(
            "<meta[^>]+content=[\"']([^\"']+)[\"'][^>]+(?:property|name)=[\"']${Regex.escape(key)}[\"']",
            RegexOption.IGNORE_CASE
        )
        return pattern.find(html)?.groupValues?.getOrNull(1)
            ?: revPattern.find(html)?.groupValues?.getOrNull(1)
            ?: ""
    }

    private fun cleanHtmlText(raw: String): String =
        raw.replace(Regex("<script[^>]*>.*?</script>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<style[^>]*>.*?</style>", setOf(RegexOption.IGNORE_CASE, RegexOption.DOT_MATCHES_ALL)), " ")
            .replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
}
