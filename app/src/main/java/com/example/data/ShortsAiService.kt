package com.example.data

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "ShortsAiService"
private const val PRIMARY_TIMEOUT_MS = 45_000L
private const val FALLBACK_TIMEOUT_MS = 60_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class ShortsAiService {

    private val shortScriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(description = "Short internal project title under 80 chars"),
            "hook" to Schema.string(description = "Punchy opening 3-5 second spoken hook"),
            "scriptBody" to Schema.string(description = "Full detailed news narration body meeting the requested minimum duration and word count"),
            "cta" to Schema.string(description = "Strong closing YouTube call to action"),
            "youtubeTitle" to Schema.string(description = "Viral SEO YouTube title under 95 chars"),
            "youtubeDescription" to Schema.string(description = "Detailed YouTube description with chapter summary and source credit"),
            "hashtags" to Schema.array(
                items = Schema.string(),
                description = "5 to 10 relevant hashtags starting with #"
            ),
            "thumbnailHook" to Schema.string(description = "2-4 bold words for the thumbnail banner"),
            "suggestedPreset" to Schema.enumeration(
                values = listOf("BREAKING", "TECH", "STUDIO", "SPORTS", "CINEMA", "BUSINESS"),
                description = "Best studio background image style matching the story category"
            ),
            "viewerQuestion" to Schema.string(description = "Short punchy question to ask viewers in the comment section (Tamil or English matching output language, under 90 chars)"),
            "viewerOptionA" to Schema.string(description = "Short 1-2 word poll option A (e.g. Agree / ஆமாம்)"),
            "viewerOptionB" to Schema.string(description = "Short 1-2 word poll option B (e.g. Disagree / இல்லை)"),
            "estimatedDurationMs" to Schema.integer(description = "Estimated total spoken duration in milliseconds matching targetSeconds"),
            "captions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(description = "Start time in milliseconds"),
                        "endMs" to Schema.integer(description = "End time in milliseconds"),
                        "text" to Schema.string(description = "Short crisp caption chunk of 5 to 10 words"),
                        "accentWord" to Schema.string(description = "One key word inside text to highlight")
                    )
                ),
                description = "Sequentially timed caption segments covering the script"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are an expert senior Tamil and English TV newsroom anchor and YouTube producer optimizing for high retention, natural spoken narration, and YouTube Partner Program (YPP) monetization safety. " +
                "Follow these strict rules: " +
                "(1) Start at 0s with a gripping headline tease or pattern-interrupt hook—NEVER start with 'Hello guys', 'Welcome back', or 'Vanakkam'. " +
                "(2) Write strictly for natural human-sounding voiceover: short breathable sentences, natural commas and periods for anchor pauses, NO markdown symbols (*, #, bullet dashes), NO emojis inside scriptBody/hook/cta, NO URLs inside spoken script. " +
                "(3) Keep every story transformative, factual, neutral, and advertiser-friendly (green-dollar safe): explicit source attribution ('According to ...'), zero graphic violence, zero hate speech, zero fabricated quotes or fake stats, zero spammy clickbait. " +
                "(4) Add mid-script curiosity re-hooks between stories so viewers stay until the final headline and comment. " +
                "(5) Keep youtubeTitle punchy and click-worthy (50-72 chars) without ALL CAPS spam."
        )
    }

    private fun scriptConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = shortScriptSchema
        maxOutputTokens = 16384
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = scriptConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = scriptConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun generateShortFromNews(
        headline: String,
        summary: String,
        sourceName: String,
        category: String,
        outputLanguage: NewsLanguage,
        targetSeconds: Int = 60,
        hookStyle: YouTubeHookStyle = YouTubeHookStyle.AUTO,
        suggestedHashtags: List<String> = emptyList(),
        formatMode: VideoFormatMode = VideoFormatMode.SHORT,
        sourceUrl: String = "",
        sourcePublishedLabel: String = "",
        sourceAuthor: String = ""
    ): Result<GeneratedShortScript> {
        return try {
            val safeTargetSeconds = when (formatMode) {
                VideoFormatMode.FULL -> targetSeconds.coerceIn(480, 900)
                VideoFormatMode.NEWSLINE -> targetSeconds.coerceIn(240, 360)
                VideoFormatMode.SHORT -> targetSeconds.coerceIn(60, 180)
            }
            val targetWords = when (formatMode) {
                VideoFormatMode.FULL -> (safeTargetSeconds * 2.4).toInt().coerceAtLeast(1150)
                VideoFormatMode.NEWSLINE -> (safeTargetSeconds * 2.5).toInt().coerceAtLeast(620)
                VideoFormatMode.SHORT -> (safeTargetSeconds * 2.5).toInt().coerceAtLeast(150)
            }
            val minDurationMs = when (formatMode) {
                VideoFormatMode.FULL -> 480_000L
                VideoFormatMode.NEWSLINE -> 240_000L
                VideoFormatMode.SHORT -> 60_000L
            }
            val maxDurationMs = when (formatMode) {
                VideoFormatMode.FULL -> 960_000L
                VideoFormatMode.NEWSLINE -> 420_000L
                VideoFormatMode.SHORT -> 240_000L
            }

            val langInstruction = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Write hook, scriptBody, cta, and captions in crisp natural spoken Tamil script (தமிழ்). Keep youtubeTitle readable in Tamil/English mix."
                NewsLanguage.ENGLISH -> "Write hook, scriptBody, cta, captions, and youtube metadata in warm, authoritative broadcast English."
                NewsLanguage.BILINGUAL -> "Write spoken narration in natural Tamil + English mix (bilingual newsroom anchor style), with each caption pairing a short crisp Tamil or English punchline."
            }
            val trendTagHint = if (suggestedHashtags.isNotEmpty()) {
                "Prefer high-velocity hashtags such as: ${suggestedHashtags.joinToString(" ")}"
            } else if (formatMode != VideoFormatMode.SHORT) {
                "Include 6-8 targeted Tamil/English news hashtags (do not force #Shorts)."
            } else {
                "Include #Shorts plus 4-6 high-velocity Tamil/English news hashtags."
            }

            val formatBlock = when (formatMode) {
                VideoFormatMode.FULL -> """
                FORMAT: Full-Length YouTube News Video (minimum 8 minutes / $safeTargetSeconds seconds).
                MINIMUM LENGTH: scriptBody MUST be a rich, thorough, newsroom-style broadcast script of AT LEAST $targetWords words (~${safeTargetSeconds / 60} minutes spoken).
                Structure scriptBody with clear spoken chapter transitions:
                1. Intro & Big Picture (why this matters right now)
                2. Background & Timeline (how the story developed)
                3. Core Verified Facts (break down every key detail accurately)
                4. Impact Analysis (economy, citizens, local/global implications)
                5. Key Perspectives & Questions (multiple viewpoints, no invented quotes)
                6. What Happens Next (upcoming dates, decisions, or watchpoints)
                7. Viewer Debate & Takeaways
                Generate 28 to 48 evenly paced key-highlight caption beats covering the full $safeTargetSeconds seconds.
                Include chapter timestamps in youtubeDescription (00:00 Intro, etc.).
                """.trimIndent()
                VideoFormatMode.NEWSLINE -> """
                FORMAT: Newsline Broadcast Report (4 to 6 minutes / $safeTargetSeconds seconds).
                MINIMUM LENGTH: scriptBody MUST be an engaging, natural TV news anchor script of AT LEAST $targetWords words (~${safeTargetSeconds / 60} minutes spoken).
                Structure:
                1. Cold Open Hook (strong headline tease + why viewers should stay to the end)
                2. Detailed Newsroom Report (verified facts, source credit, background context)
                3. Mid-video Retention Tease ("Coming up next: what this changes for your daily life")
                4. Deep Analysis & Key Numbers/Impacts
                5. Quick Summary & What to Watch Next
                6. Natural Comment Question & Subscribe CTA
                Generate 28 to 45 sequentially timed caption beats covering the full $safeTargetSeconds seconds.
                Include chapter timestamps in youtubeDescription (00:00 Headlines, etc.) and advertiser-friendly phrasing for YPP monetization.
                """.trimIndent()
                VideoFormatMode.SHORT -> """
                FORMAT: YouTube Shorts (minimum 1 minute / $safeTargetSeconds seconds).
                MINIMUM LENGTH: scriptBody MUST be AT LEAST $targetWords words so spoken voiceover runs at least 60 seconds.
                Structure: 0-3s pattern-interrupt hook -> verified facts -> why it matters -> mid-script curiosity re-hook -> takeaway -> looping CTA.
                Generate 14 to 24 sequentially timed caption beats covering the full $safeTargetSeconds seconds (starting at 0ms).
                Keep youtubeTitle under 70 characters including #Shorts.
                """.trimIndent()
            }

            val prompt = """
                Create a high-retention YouTube news package targeting AT LEAST $safeTargetSeconds seconds.
                $formatBlock
                Language directive: $langInstruction
                Hook strategy (${hookStyle.label}): ${hookStyle.promptDirective}
                $trendTagHint
                Category: $category
                Source: $sourceName
                ${if (sourceAuthor.isNotBlank()) "Author: $sourceAuthor" else ""}
                ${if (sourcePublishedLabel.isNotBlank()) "Published: $sourcePublishedLabel" else ""}
                ${if (sourceUrl.isNotBlank()) "Source URL: $sourceUrl" else ""}
                Headline: $headline
                Story Details: $summary

                Important: Stick strictly to the supplied story facts and clear analytical framing—never fabricate fake quotes or statistics.
                Set estimatedDurationMs to at least $minDurationMs.
                Also include a crisp viewerQuestion (under 85 chars) plus viewerOptionA and viewerOptionB (1-2 words each) for comments/polls.
            """.trimIndent()

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty script response."))
            }

            val json = JSONObject(jsonString)
            val hashtagsArr = json.optJSONArray("hashtags")
            val hashtags = buildList {
                if (hashtagsArr != null) {
                    for (i in 0 until minOf(hashtagsArr.length(), 12)) {
                        val tag = hashtagsArr.optString(i).trim()
                        if (tag.isNotBlank()) {
                            add(if (tag.startsWith("#")) tag else "#$tag")
                        }
                    }
                }
            }.ifEmpty {
                if (formatMode == VideoFormatMode.FULL) listOf("#TamilNews", "#NewsExplainer", "#BreakingNews")
                else listOf("#NewsShorts", "#TamilNews", "#Shorts")
            }

            val estimatedMs = json.optLong("estimatedDurationMs", safeTargetSeconds * 1000L)
                .coerceIn(minDurationMs, maxDurationMs)

            val captionsArr = json.optJSONArray("captions")
            val parsedCaptions = buildList {
                if (captionsArr != null) {
                    var cursor = 0L
                    for (i in 0 until minOf(captionsArr.length(), 160)) {
                        val obj = captionsArr.optJSONObject(i) ?: continue
                        val rawStart = obj.optLong("startMs", cursor).coerceAtLeast(cursor)
                        val rawEnd = obj.optLong("endMs", rawStart + 3500L).coerceAtLeast(rawStart + 1000L)
                        val text = obj.optString("text").trim()
                        if (text.isNotBlank()) {
                            add(
                                CaptionSegment(
                                    startMs = rawStart,
                                    endMs = rawEnd,
                                    text = text.take(160),
                                    accentWord = obj.optString("accentWord").trim().take(40)
                                )
                            )
                            cursor = rawEnd
                        }
                    }
                }
            }

            val rawBody = json.optString("scriptBody", summary).trim()
            val finalDurationMs = maxOf(minDurationMs, parsedCaptions.lastOrNull()?.endMs ?: estimatedMs)
                .coerceAtMost(maxDurationMs)

            val finalCaptions = if (parsedCaptions.size >= 4) {
                // Stretch caption timeline cleanly if AI ended earlier than target minimum
                val currentEnd = parsedCaptions.last().endMs.coerceAtLeast(1L)
                if (currentEnd < minDurationMs) {
                    val scale = finalDurationMs.toDouble() / currentEnd.toDouble()
                    parsedCaptions.map { seg ->
                        seg.copy(
                            startMs = (seg.startMs * scale).toLong(),
                            endMs = (seg.endMs * scale).toLong()
                        )
                    }
                } else {
                    parsedCaptions
                }
            } else {
                buildTimedFallbackCaptions(
                    hook = json.optString("hook", headline),
                    body = rawBody,
                    cta = json.optString("cta"),
                    totalMs = finalDurationMs
                )
            }

            val sourceCreditBlock = buildString {
                if (sourceName.isNotBlank()) {
                    append("\n\nSource: $sourceName")
                    if (sourceAuthor.isNotBlank()) append(" | By $sourceAuthor")
                    if (sourcePublishedLabel.isNotBlank()) append(" | $sourcePublishedLabel")
                    if (sourceUrl.startsWith("https://")) append("\nOriginal Article: $sourceUrl")
                }
            }
            val fullDescription = (json.optString("youtubeDescription", summary).trim() + sourceCreditBlock).take(3800)

            val rawTitle = json.optString("youtubeTitle", headline).trim()
            val finalTitle = if (formatMode == VideoFormatMode.SHORT && !rawTitle.contains("#shorts", true)) {
                "${rawTitle.take(98)} #Shorts".trim()
            } else {
                rawTitle.take(115)
            }

            Result.success(
                GeneratedShortScript(
                    title = json.optString("title", headline).trim().take(120),
                    hook = json.optString("hook").trim().take(750),
                    scriptBody = rawBody.take(24_000),
                    cta = json.optString("cta", "Subscribe for daily Tamil & English news!").trim().take(550),
                    youtubeTitle = finalTitle,
                    youtubeDescription = fullDescription,
                    hashtags = hashtags,
                    thumbnailHook = json.optString("thumbnailHook", "BREAKING").trim().take(40),
                    suggestedPreset = BackgroundPreset.safeValueOf(json.optString("suggestedPreset")),
                    estimatedDurationMs = finalCaptions.lastOrNull()?.endMs ?: finalDurationMs,
                    captions = finalCaptions,
                    viewerQuestion = json.optString("viewerQuestion").trim().take(160).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "What is your take on this news? Comment below!"
                        else "இதைப் பற்றி உங்கள் கருத்து என்ன? கமெண்ட் பண்ணுங்க!"
                    },
                    viewerOptionA = json.optString("viewerOptionA").trim().take(24).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "Support" else "சரி"
                    },
                    viewerOptionB = json.optString("viewerOptionB").trim().take(24).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "Wait & Watch" else "தவறு"
                    }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI script generation timed out after fallback", e)
            Result.failure(IllegalStateException("Script generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate short script", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "AI script generation failed."))
        }
    }

    /**
     * Builds a cohesive 4-to-6 minute multi-headline Newsline TV bulletin from live RSS stories.
     * Engineered for natural news anchor voiceover, high YouTube retention, chapter indexing,
     * explicit source citations, and YouTube Partner Program (YPP) monetization safety.
     */
    suspend fun generateNewslineBulletin(
        articles: List<NewsArticle>,
        outputLanguage: NewsLanguage,
        targetSeconds: Int = 300,
        hookStyle: YouTubeHookStyle = YouTubeHookStyle.BREAKING_ALERT
    ): Result<GeneratedShortScript> {
        val selected = articles.take(8)
        if (selected.isEmpty()) {
            return Result.failure(IllegalStateException("No news headlines available yet. Refresh the News Desk first."))
        }
        return try {
            val safeTargetSeconds = targetSeconds.coerceIn(240, 360)
            val targetWords = (safeTargetSeconds * 2.5).toInt().coerceAtLeast(650)
            val minDurationMs = 240_000L
            val maxDurationMs = 420_000L

            val langInstruction = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Deliver the entire newsroom bulletin in smooth, crisp, natural spoken Tamil (தமிழ்) like a prime-time Tamil TV news anchor. Keep youtubeTitle readable in Tamil/English mix."
                NewsLanguage.ENGLISH -> "Deliver the entire newsroom bulletin in warm, authoritative, natural broadcast English like a prime-time global news anchor."
                NewsLanguage.BILINGUAL -> "Deliver the newsroom bulletin in polished bilingual Tamil + English newsroom anchor style, naturally blending headlines and analysis."
            }

            val storiesBrief = selected.mapIndexed { idx, a ->
                val author = if (a.author.isNotBlank()) " | By ${a.author}" else ""
                val url = if (a.link.startsWith("https://")) " | URL: ${a.link}" else ""
                "STORY ${idx + 1} [${a.category}] (${a.source}$author, ${a.publishedLabel}$url):\nHeadline: ${a.title}\nDetails: ${a.summary.ifBlank { a.title }}"
            }.joinToString("\n\n")

            val prompt = """
                You are anchoring a flagship ${safeTargetSeconds / 60}-minute daily newsroom broadcast called "Newsline" covering ALL ${selected.size} top stories below.
                TARGET LENGTH: $safeTargetSeconds seconds (~${safeTargetSeconds / 60} minutes).
                MINIMUM LENGTH: scriptBody MUST be AT LEAST $targetWords words written strictly for NATURAL SPOKEN VOICEOVER (smooth sentences, natural commas for breath pauses, NO markdown symbols, NO emojis, NO bullet characters, NO raw URLs inside scriptBody).

                NEWSROOM FORMAT & YOUTUBE RETENTION STRUCTURE:
                1. Cold Open Hook (0:00–0:20): Fast, high-energy teaser of the top 3 biggest stories + a curiosity line ("and stay till our final headline because..."). Zero slow greetings.
                2. Full Coverage of Every Story (1 through ${selected.size}):
                   - Use natural newsroom transitions ("Moving to our next major headline...", "In technology news...", "Meanwhile, here is what markets are watching...").
                   - Attribute every story naturally ("According to [Source]...").
                   - Explain clearly what happened, why it matters to viewers, and what to watch next.
                   - Add a mid-show retention re-hook around the halfway mark.
                3. Quick Flash Recap (20 seconds): Crisp rapid-fire summary of all headlines covered.
                4. Natural Closing Question & Subscribe CTA: Invite viewers to vote/comment and subscribe for daily Newsline updates.

                MONETIZATION & YPP SAFETY:
                - Ensure 100% advertiser-friendly (green-dollar safe), objective, transformative journalism.
                - Zero graphic shock descriptions, zero false statistics, zero invented quotes, zero spammy ALL CAPS titles.
                - Craft a high-CTR, curiosity-driven youtubeTitle (52–72 chars) highlighting the top story plus "Top ${selected.size} News Headlines".
                - Include complete YouTube Chapter Timestamps in youtubeDescription starting at 00:00 (e.g. 00:00 Top Headlines, 00:25 Story 1, ...).
                - Generate 32 to 54 sequentially timed caption beats (5–10 crisp words each) spanning 0ms to ${safeTargetSeconds * 1000}ms.

                Language directive: $langInstruction
                Hook style (${hookStyle.label}): ${hookStyle.promptDirective}

                TODAY'S LIVE HEADLINES:
                $storiesBrief
            """.trimIndent()

            val jsonString = runWithFallback { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) buffer.append(delta)
                }
                buffer.toString()
            }

            if (jsonString.isBlank()) {
                return Result.failure(IllegalStateException("AI returned an empty Newsline script."))
            }

            val json = JSONObject(jsonString)
            val hashtagsArr = json.optJSONArray("hashtags")
            val hashtags = buildList {
                if (hashtagsArr != null) {
                    for (i in 0 until minOf(hashtagsArr.length(), 10)) {
                        val tag = hashtagsArr.optString(i).trim()
                        if (tag.isNotBlank()) add(if (tag.startsWith("#")) tag else "#$tag")
                    }
                }
            }.ifEmpty {
                listOf("#Newsline", "#DailyNews", "#TamilNews", "#IndiaNews", "#BreakingNews", "#TopHeadlines")
            }

            val captionsArr = json.optJSONArray("captions")
            val parsedCaptions = buildList {
                if (captionsArr != null) {
                    var cursor = 0L
                    for (i in 0 until minOf(captionsArr.length(), 160)) {
                        val obj = captionsArr.optJSONObject(i) ?: continue
                        val rawStart = obj.optLong("startMs", cursor).coerceAtLeast(cursor)
                        val rawEnd = obj.optLong("endMs", rawStart + 4500L).coerceAtLeast(rawStart + 1200L)
                        val text = obj.optString("text").trim()
                        if (text.isNotBlank()) {
                            add(
                                CaptionSegment(
                                    startMs = rawStart,
                                    endMs = rawEnd,
                                    text = text.take(160),
                                    accentWord = obj.optString("accentWord").trim().take(40)
                                )
                            )
                            cursor = rawEnd
                        }
                    }
                }
            }

            val rawBody = json.optString("scriptBody").trim()
            val estimatedMs = json.optLong("estimatedDurationMs", safeTargetSeconds * 1000L)
                .coerceIn(minDurationMs, maxDurationMs)
            val finalDurationMs = maxOf(minDurationMs, parsedCaptions.lastOrNull()?.endMs ?: estimatedMs)
                .coerceAtMost(maxDurationMs)

            val finalCaptions = if (parsedCaptions.size >= 6) {
                val currentEnd = parsedCaptions.last().endMs.coerceAtLeast(1L)
                if (currentEnd < minDurationMs) {
                    val scale = finalDurationMs.toDouble() / currentEnd.toDouble()
                    parsedCaptions.map { seg ->
                        seg.copy(
                            startMs = (seg.startMs * scale).toLong(),
                            endMs = (seg.endMs * scale).toLong()
                        )
                    }
                } else parsedCaptions
            } else {
                buildTimedFallbackCaptions(
                    hook = json.optString("hook", selected.first().title),
                    body = rawBody,
                    cta = json.optString("cta"),
                    totalMs = finalDurationMs
                )
            }

            val citationsBlock = buildString {
                append("\n\nSources & Credits:\n")
                selected.forEachIndexed { idx, a ->
                    append("${idx + 1}. ${a.source}")
                    if (a.author.isNotBlank()) append(" (${a.author})")
                    append(" — ${a.title.take(80)}")
                    if (a.link.startsWith("https://")) append("\n   ${a.link}")
                    append("\n")
                }
            }
            val descBase = json.optString("youtubeDescription", "Top ${selected.size} news headlines covered in detail.").trim()
            val fullDescription = (descBase + citationsBlock).take(3900)

            val defaultTitle = "Newsline: Top ${selected.size} Headlines — ${selected.first().title.take(38)}"
            val finalTitle = json.optString("youtubeTitle", defaultTitle).trim().take(100)

            Result.success(
                GeneratedShortScript(
                    title = json.optString("title", "Newsline Top ${selected.size} Bulletin").trim().take(120),
                    hook = json.optString("hook").trim().take(750),
                    scriptBody = rawBody.take(24_000),
                    cta = json.optString("cta", "Which headline matters most to you? Comment below and subscribe for daily Newsline!").trim().take(550),
                    youtubeTitle = finalTitle,
                    youtubeDescription = fullDescription,
                    hashtags = hashtags,
                    thumbnailHook = json.optString("thumbnailHook", "NEWSLINE ${selected.size}").trim().take(40),
                    suggestedPreset = BackgroundPreset.STUDIO,
                    estimatedDurationMs = finalCaptions.lastOrNull()?.endMs ?: finalDurationMs,
                    captions = finalCaptions,
                    viewerQuestion = json.optString("viewerQuestion").trim().take(160).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "Which story affects you the most today?"
                        else "இன்றைய முக்கிய செய்திகளில் எது உங்களை அதிகம் கவர்ந்தது?"
                    },
                    viewerOptionA = json.optString("viewerOptionA").trim().take(24).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "Story #1" else "செய்தி #1"
                    },
                    viewerOptionB = json.optString("viewerOptionB").trim().take(24).ifBlank {
                        if (outputLanguage == NewsLanguage.ENGLISH) "Story #2" else "செய்தி #2"
                    }
                )
            )
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Newsline generation timed out", e)
            Result.failure(IllegalStateException("Newsline script generation timed out. Please try again."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Failed to generate Newsline bulletin", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Newsline generation failed."))
        }
    }

    private fun buildTimedFallbackCaptions(
        hook: String,
        body: String,
        cta: String,
        totalMs: Long
    ): List<CaptionSegment> {
        val sentences = listOf(hook, body, cta)
            .flatMap { it.split(Regex("[.!?।\n]+")) }
            .map { it.trim() }
            .filter { it.isNotBlank() }
            .take(16)
        if (sentences.isEmpty()) return emptyList()
        val slice = (totalMs / sentences.size).coerceAtLeast(1800L)
        return sentences.mapIndexed { index, text ->
            CaptionSegment(
                startMs = index * slice,
                endMs = (index + 1) * slice,
                text = text.take(120),
                accentWord = text.split(" ").firstOrNull().orEmpty().take(30)
            )
        }
    }

    suspend fun rewriteAndBoostScript(
        headline: String,
        currentHook: String,
        currentBody: String,
        currentCta: String,
        outputLanguage: NewsLanguage
    ): Result<Triple<String, String, String>> {
        return try {
            val langLabel = when (outputLanguage) {
                NewsLanguage.TAMIL -> "crisp natural Tamil script (தமிழ்)"
                NewsLanguage.ENGLISH -> "authoritative Indian English broadcast style"
                NewsLanguage.BILINGUAL -> "engaging natural Tamil + English Tanglish creator style"
            }
            val prompt = """
                Rewrite this YouTube video script into a high-retention screenplay in $langLabel with punchy 0-3s hook, clear scene beats, and strong subscribe CTA.
                Keep it strictly factual, natural to speak aloud (NO markdown stars or emojis), and advertiser-friendly.

                Headline: $headline
                Current Hook: $currentHook
                Current Body: $currentBody
                Current CTA: $currentCta
            """.trimIndent()

            val schema = Schema.obj(
                properties = mapOf(
                    "hook" to Schema.string(description = "0-3s pattern-interrupt viral hook"),
                    "scriptBody" to Schema.string(description = "High-retention screenplay body with spoken transitions"),
                    "cta" to Schema.string(description = "Audience question + Subscribe CTA")
                )
            )
            val primary = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                }
            )
            val fallback = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = 4096
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                }
            )
            val jsonStr = try {
                withTimeout(PRIMARY_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    primary.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                withTimeout(FALLBACK_TIMEOUT_MS) {
                    val sb = StringBuilder()
                    fallback.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString()
                }
            }
            val obj = JSONObject(jsonStr)
            Result.success(
                Triple(
                    obj.optString("hook", currentHook).trim(),
                    obj.optString("scriptBody", currentBody).trim(),
                    obj.optString("cta", currentCta).trim()
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "rewriteAndBoostScript failed", e)
            Result.failure(e)
        }
    }

    suspend fun generateViralThumbnailConcept(
        headline: String,
        category: String,
        language: NewsLanguage
    ): Result<Triple<String, String, Int>> {
        return try {
            val langHint = if (language == NewsLanguage.ENGLISH) "English" else "Tamil or crisp Tanglish (2-5 punchy words)"
            val schema = Schema.obj(
                properties = mapOf(
                    "thumbnailHeadline" to Schema.string(description = "2-5 bold words in $langHint for maximum YouTube CTR"),
                    "badgeText" to Schema.string(description = "Short 1-2 word badge like BREAKING, EXCLUSIVE, SHOCKING"),
                    "presetIndex" to Schema.integer(description = "0=Breaking Red, 1=Yellow/Black, 2=Movie Glow, 3=Shocking Reveal, 4=Minimal Newsroom, 5=Comedy Pop")
                )
            )
            val model = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    responseMimeType = "application/json"
                    responseSchema = schema
                    maxOutputTokens = 1024
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                }
            )
            val prompt = "Suggest a high-CTR YouTube thumbnail headline ($langHint), badge, and presetIndex (0..5) for: [$category] $headline"
            val sb = StringBuilder()
            withTimeout(25_000L) {
                model.generateContentStream(prompt).collect { sb.append(it.text.orEmpty()) }
            }
            val obj = JSONObject(sb.toString())
            Result.success(
                Triple(
                    obj.optString("thumbnailHeadline", headline.take(32)).trim(),
                    obj.optString("badgeText", "BREAKING").trim().uppercase().take(16),
                    obj.optInt("presetIndex", 0).coerceIn(0, 5)
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateViralThumbnailConcept failed", e)
            Result.failure(e)
        }
    }

    suspend fun chatWithPersona(
        personaName: String,
        userPrompt: String,
        activeHeadline: String,
        outputLanguage: NewsLanguage
    ): Result<String> {
        return try {
            val personaDirective = when (personaName) {
                "ChatGPT" -> "You are acting in a crisp, structured ChatGPT creative assistant persona: give clear numbered bullet steps, viral hooks, and practical YouTube retention tips."
                "Claude" -> "You are acting in a thoughtful, nuanced Claude editorial writer persona: focus on natural storytelling, authentic human tone, and accurate journalistic framing."
                "Meta AI" -> "You are acting in a fast, social-media-savvy Meta AI Shorts & Reels strategist persona: optimize for viral shareability, punchy captions, and trend angles."
                else -> "You are Gemini Studio Copilot, an expert Tamil & English YouTube news producer and Shorts director."
            }
            val langHint = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Respond primarily in natural spoken Tamil (தமிழ்) when writing script lines."
                NewsLanguage.ENGLISH -> "Respond in crisp Indian English."
                NewsLanguage.BILINGUAL -> "Respond in Tamil + English mix suited for Tamil YouTube creators."
            }
            val sys = content {
                text("$personaDirective $langHint Keep spoken script lines clean without markdown clutter so creators can send them straight to their video script.")
            }
            val primary = Firebase.ai.generativeModel(
                modelName = "gemini-4-hydrogen",
                generationConfig = generationConfig {
                    maxOutputTokens = 2048
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.LOW }
                },
                systemInstruction = sys
            )
            val fallback = Firebase.ai.generativeModel(
                modelName = "gemini-3.5-flash-lite",
                generationConfig = generationConfig {
                    maxOutputTokens = 2048
                    thinkingConfig = thinkingConfig { thinkingLevel = ThinkingLevel.MINIMAL }
                },
                systemInstruction = sys
            )
            val fullPrompt = if (activeHeadline.isNotBlank()) {
                "Active Story Context: $activeHeadline\n\nCreator Request: $userPrompt"
            } else {
                userPrompt
            }
            val reply = try {
                withTimeout(25_000L) {
                    val sb = StringBuilder()
                    primary.generateContentStream(fullPrompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString().trim()
                }
            } catch (e: TimeoutCancellationException) {
                currentCoroutineContext().ensureActive()
                withTimeout(30_000L) {
                    val sb = StringBuilder()
                    fallback.generateContentStream(fullPrompt).collect { sb.append(it.text.orEmpty()) }
                    sb.toString().trim()
                }
            }
            if (reply.isBlank()) Result.failure(IllegalStateException("AI returned an empty reply."))
            else Result.success(reply)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "chatWithPersona failed", e)
            Result.failure(e)
        }
    }
}
