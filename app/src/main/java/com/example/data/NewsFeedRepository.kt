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
            name = "The Hindu National",
            url = "https://www.thehindu.com/news/national/feeder/default.rss",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Trending"
        ),
        FeedSource(
            name = "The Hindu Tamil Nadu",
            url = "https://www.thehindu.com/news/national/tamil-nadu/feeder/default.rss",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Politics"
        ),
        FeedSource(
            name = "Indian Express",
            url = "https://indianexpress.com/feed/",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Trending"
        ),
        FeedSource(
            name = "Sun News Tamil",
            url = "https://news.google.com/rss/search?q=Sun+News+Tamil&hl=ta&gl=IN&ceid=IN:ta",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Trending"
        ),
        FeedSource(
            name = "Dinakaran Tamil",
            url = "https://news.google.com/rss/search?q=Dinakaran+Tamil+news&hl=ta&gl=IN&ceid=IN:ta",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Politics"
        ),
        FeedSource(
            name = "Dinamalar Tamil",
            url = "https://news.google.com/rss/search?q=Dinamalar+Tamil+news&hl=ta&gl=IN&ceid=IN:ta",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Tamil Nadu"
        ),
        FeedSource(
            name = "BBC Tamil",
            url = "https://feeds.bbci.co.uk/tamil/rss.xml",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Tamil Nadu"
        ),
        FeedSource(
            name = "OneIndia Tamil",
            url = "https://tamil.oneindia.com/rss/feeds/tamil-news-fb.xml",
            language = NewsLanguage.TAMIL,
            defaultCategory = "Movies"
        ),
        FeedSource(
            name = "BBC World (International)",
            url = "https://feeds.bbci.co.uk/news/world/rss.xml",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "World"
        ),
        FeedSource(
            name = "BBC Entertainment",
            url = "https://feeds.bbci.co.uk/news/entertainment_and_arts/rss.xml",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Movies"
        ),
        FeedSource(
            name = "The Hindu Business",
            url = "https://www.thehindu.com/business/feeder/default.rss",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Business"
        ),
        FeedSource(
            name = "Times of India Tech",
            url = "https://timesofindia.indiatimes.com/rssfeeds/66949542.cms",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Tech & AI"
        ),
        FeedSource(
            name = "Viral & Funny Events",
            url = "https://news.google.com/rss/search?q=viral+funny+news+india&hl=en-IN&gl=IN&ceid=IN:en",
            language = NewsLanguage.ENGLISH,
            defaultCategory = "Funny Events"
        )
    )

    suspend fun fetchLiveNews(
        filterLanguage: NewsLanguage,
        categoryFilter: NewsCategoryFilter = NewsCategoryFilter.ALL,
        sourceFilter: NewsSourceFilter = NewsSourceFilter.ALL
    ): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            try {
                val langFiltered = when (filterLanguage) {
                    NewsLanguage.TAMIL -> sources.filter { it.language == NewsLanguage.TAMIL }
                    NewsLanguage.ENGLISH -> sources.filter { it.language == NewsLanguage.ENGLISH }
                    NewsLanguage.BILINGUAL -> sources
                }
                val sourceFiltered = when (sourceFilter) {
                    NewsSourceFilter.ALL -> langFiltered
                    NewsSourceFilter.THE_HINDU -> sources.filter { it.name.contains("The Hindu", true) }
                    NewsSourceFilter.INDIAN_EXPRESS -> sources.filter { it.name.contains("Indian Express", true) }
                    NewsSourceFilter.SUN_NEWS -> sources.filter { it.name.contains("Sun News", true) }
                    NewsSourceFilter.DINAKARAN -> sources.filter { it.name.contains("Dinakaran", true) }
                    NewsSourceFilter.DINAMALAR -> sources.filter { it.name.contains("Dinamalar", true) }
                    NewsSourceFilter.INTERNATIONAL -> sources.filter {
                        it.name.contains("BBC World", true) || it.name.contains("International", true) || it.name.contains("Entertainment", true)
                    }
                }.ifEmpty { langFiltered }

                val activeSources = if (categoryFilter == NewsCategoryFilter.ALL) {
                    sourceFiltered
                } else {
                    sourceFiltered.filter { it.defaultCategory.equals(categoryFilter.label, ignoreCase = true) }
                        .ifEmpty { sourceFiltered }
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
                                    articles.addAll(parseRss(xml, source, limit = 6))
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

                // For specialized categories (Politics, Funny Events, Movies, etc.), supplement with live Google News topic RSS
                if (categoryFilter != NewsCategoryFilter.ALL && articles.none {
                        it.category.equals(categoryFilter.label, ignoreCase = true)
                    }
                ) {
                    fetchGoogleNewsTopic(categoryFilter.queryHint, filterLanguage, categoryFilter.label)
                        .getOrNull()
                        ?.let { articles.addAll(it) }
                }

                if (articles.isNotEmpty()) {
                    val distinct = articles
                        .distinctBy { it.title.trim().lowercase() }
                        .take(40)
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

    suspend fun searchTopicFeeds(query: String, language: NewsLanguage): Result<List<NewsArticle>> =
        withContext(Dispatchers.IO) {
            val clean = query.trim()
            if (clean.isBlank()) return@withContext fetchLiveNews(language)
            fetchGoogleNewsTopic(clean, language, "Search: ${clean.take(20)}")
        }

    private fun fetchGoogleNewsTopic(
        query: String,
        language: NewsLanguage,
        categoryLabel: String
    ): Result<List<NewsArticle>> {
        return try {
            val encoded = java.net.URLEncoder.encode(query, "UTF-8")
            val (hl, ceid) = when (language) {
                NewsLanguage.TAMIL -> "ta" to "IN:ta"
                else -> "en-IN" to "IN:en"
            }
            val url = "https://news.google.com/rss/search?q=$encoded&hl=$hl&gl=IN&ceid=$ceid"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", "NewsReelStudio/1.0")
                .build()
            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return Result.failure(IllegalStateException("Search returned HTTP ${response.code}"))
                }
                val xml = response.body?.string().orEmpty()
                val source = FeedSource(
                    name = "Google News",
                    url = url,
                    language = if (language == NewsLanguage.TAMIL) NewsLanguage.TAMIL else NewsLanguage.ENGLISH,
                    defaultCategory = categoryLabel
                )
                val parsed = parseRss(xml, source, limit = 14)
                Result.success(parsed)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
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
        var rawDescription = ""
        var link = ""
        var pubDate = ""
        var author = ""
        var imageUrl = ""

        var eventType = parser.eventType
        while (eventType != XmlPullParser.END_DOCUMENT && result.size < limit) {
            val tagName = parser.name?.lowercase().orEmpty()
            when (eventType) {
                XmlPullParser.START_TAG -> {
                    if (tagName == "item" || tagName == "entry") {
                        insideItem = true
                        title = ""
                        rawDescription = ""
                        link = ""
                        pubDate = ""
                        author = ""
                        imageUrl = ""
                    } else if (insideItem) {
                        when (tagName) {
                            "title" -> title = safeNextText(parser)
                            "description", "summary", "content:encoded" -> {
                                val chunk = safeNextText(parser)
                                if (rawDescription.isBlank() || tagName == "content:encoded") {
                                    rawDescription = chunk
                                }
                                if (imageUrl.isBlank()) {
                                    imageUrl = extractImgSrc(chunk)
                                }
                            }
                            "link" -> {
                                val href = parser.getAttributeValue(null, "href")
                                val nextLink = if (!href.isNullOrBlank()) href else safeNextText(parser)
                                if (link.isBlank() && nextLink.isNotBlank()) link = nextLink
                            }
                            "pubdate", "updated", "published", "dc:date" -> pubDate = safeNextText(parser)
                            "author", "dc:creator" -> {
                                val candidate = stripHtml(safeNextText(parser)).take(100)
                                if (candidate.isNotBlank() && author.isBlank()) author = candidate
                            }
                            "media:content", "media:thumbnail", "enclosure" -> {
                                val mediaType = parser.getAttributeValue(null, "type").orEmpty().lowercase()
                                val urlAttr = parser.getAttributeValue(null, "url").orEmpty().trim()
                                val looksLikeImage = mediaType.startsWith("image/") ||
                                    tagName == "media:thumbnail" ||
                                    Regex("\\.(jpg|jpeg|png|webp)(\\?|$)", RegexOption.IGNORE_CASE).containsMatchIn(urlAttr)
                                if (imageUrl.isBlank() && looksLikeImage && isSafeHttpsUrl(urlAttr)) {
                                    imageUrl = urlAttr
                                }
                            }
                        }
                    }
                }
                XmlPullParser.END_TAG -> {
                    if ((tagName == "item" || tagName == "entry") && insideItem) {
                        val cleanTitle = stripHtml(title).trim()
                        val cleanDesc = stripHtml(rawDescription).trim()
                        val resolvedImg = imageUrl.ifBlank { extractImgSrc(rawDescription) }
                        if (cleanTitle.isNotBlank()) {
                            result.add(
                                NewsArticle(
                                    id = "${source.name}_${cleanTitle.hashCode()}",
                                    title = cleanTitle.take(260),
                                    summary = cleanDesc.ifBlank { cleanTitle }.take(700),
                                    link = link.trim().takeIf { isSafeHttpsUrl(it) }.orEmpty(),
                                    source = source.name,
                                    language = source.language,
                                    category = source.defaultCategory,
                                    publishedLabel = formatPubDate(pubDate),
                                    author = author,
                                    imageUrl = resolvedImg,
                                    imageCredit = if (resolvedImg.isNotBlank()) "Image source: ${source.name}" else ""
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

    private fun isSafeHttpsUrl(raw: String): Boolean {
        val clean = raw.trim()
        return clean.startsWith("https://", ignoreCase = true)
    }

    private fun extractImgSrc(html: String): String {
        val match = Regex("<img[^>]+src=[\"'](https://[^\"']+)[\"']", RegexOption.IGNORE_CASE).find(html)
        return match?.groupValues?.getOrNull(1)?.trim().orEmpty()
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
        return trimmed.substringAfter(", ", trimmed).take(22)
    }
}
