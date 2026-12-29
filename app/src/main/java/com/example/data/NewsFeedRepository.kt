package com.example.data

import android.util.Log
import android.util.Xml
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.xmlpull.v1.XmlPullParser
import java.io.StringReader
import java.util.concurrent.TimeUnit

private const val TAG = "NewsFeedRepo"

data class FeedSource(
    val name: String,
    val url: String,
    val language: NewsLanguage,
    val defaultCategory: String
)

class NewsFeedRepository(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()
) {
    private val sources = listOf(
        FeedSource(
            name = "BBC Tamil",
            url = "https://feeds.bbci.co.uk/tamil/rss.xml",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Tamil News"
        ),
        FeedSource(
            name = "OneIndia Tamil",
            url = "https://tamil.oneindia.com/rss/feeds/tamil-news-fb.xml",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Tamil Nadu"
        ),
        FeedSource(
            name = "BBC World",
            url = "https://feeds.bbci.co.uk/news/world/rss.xml",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "World"
        ),
        FeedSource(
            name = "The Hindu",
            url = "https://www.thehindu.com/news/national/feeder/default.rss",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "India"
        ),
        FeedSource(
            name = "Times of India Tech",
            url = "https://timesofindia.indiatimes.com/rssfeeds/66949542.cms",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Tech"
        )
    )

    suspend fun fetchLiveNews(filterLanguage: NewsLanguage): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            try {
                val activeSources = when (filterLanguage) {
                    NewsLanguage.TAMIL -> sources.filter { it.language == NewsLanguage.TAMIL }
                    NewsLanguage.ENGLISH -> sources.filter { it.language == NewsLanguage.ENGLISH }
                    NewsLanguage.BILINGUAL -> sources
                }
                val articles = mutableListOf<NewsArticle>()
                var lastError: Exception? = null

                for (source in activeSources) {
                    try {
                        val request = Request.Builder()
                            .url(source.url)
                            .header("User-Agent", "NewsReelStudio/1.0")
                            .build()
                        httpClient.newCall(request).execute().use { response ->
                            if (response.isSuccessful) {
                                val xml = response.body?.string().orEmpty()
                                if (xml.isNotBlank()) {
                                    articles.addAll(parseRss(xml, source, limit = 8))
                                }
                            } else {
                                Log.w(TAG, "Feed ${source.name} returned HTTP ${response.code}")
                            }
                        }
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        lastError = e
                        Log.w(TAG, "Failed to fetch ${source.name}: ${e.message}")
                    }
                }

                if (articles.isNotEmpty()) {
                    val distinct = articles
                        .distinctBy { it.title.trim().lowercase() }
                        .take(30)
                    Result.success(distinct)
                } else {
                    Result.failure(
                        lastError ?: IllegalStateException("Could not reach live news feeds right now.")
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "fetchLiveNews failed", e)
                Result.failure(e)
            }
        }

    private fun parseRss(xml: String, source: FeedSource, limit: Int): List<NewsArticle> {
        val result = mutableListOf<NewsArticle>()
        val parser = Xml.newPullParser()
        parser.setFeature(XmlPullParser.FEATURE_PROCESS_NAMESPACES, false)
        parser.setInput(StringReader(xml))

        var insideItem = false
        var title = ""
        var description = ""
        var link = ""
        var pubDate = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && result.size < limit) {
            val tagName = parser.name?.lowercase().orEmpty()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (tagName == "item" || tagName == "entry") {
                        insideItem = true
                        title = ""
                        description = ""
                        link = ""
                        pubDate = ""
                    } else if (insideItem) {
                        when (tagName) {
                            "title" -> title = safeNextText(parser)
                            "description", "summary" -> description = stripHtml(safeNextText(parser))
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                link = if (!href.isNullOrBlank()) href else safeNextText(parser)
                            }
                            "pubdate", "updated", "published" -> pubDate = safeNextText(parser)
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if ((tagName == "item" || tagName == "entry") && insideItem) {
                        val cleanTitle = stripHtml(title).trim()
                        if (cleanTitle.isNotBlank()) {
                            result.add(
                                NewsArticle(
                                    id = "${source.name}_${cleanTitle.hashCode()}",
                                    title = cleanTitle.take(260),
                                    summary = description.ifBlank { cleanTitle }.take(500),
                                    link = link.trim(),
                                    source = source.name,
                                    language = source.language,
                                    category = source.defaultCategory,
                                    publishedLabel = formatPubDate(pubDate)
                                )
                            )
                        }
                        insideItem = false
                    }
                }
            }
            eventType = parser.next()
        }
        return result
    }

    private fun safeNextText(parser: XmlPullParser): String =
        try {
            parser.nextText().orEmpty()
        } catch (_: Exception) {
            ""
        }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&apos;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun formatPubDate(raw: String): String {
        val trimmed = raw.trim()
        if (trimmed.isBlank()) return "Today"
        return trimmed.substringAfter(", ", trimmed).take(17)
    }
}
