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
            "You are an expert Tamil and English YouTube Shorts news producer optimizing for the YouTube algorithm. " +
                "Follow proven YouTube Shorts retention rules: " +
                "(1) Start at 0s with a pattern-interrupt hook—NEVER start with 'Hello guys', 'Welcome back', or 'Vanakkam'. " +
                "(2) Keep every visual/caption beat fast (4-8 words, changing every 2.5-3.5 seconds). " +
                "(3) Include a subtle mid-script curiosity re-hook around the 50% mark so viewers do not swipe away. " +
                "(4) Make the final CTA loop seamlessly back into the opening line or spark comments. " +
                "(5) Keep youtubeTitle punchy and under 70 characters including #Shorts so it never truncates on mobile. " +
                "Never invent false facts beyond the supplied story."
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
            val safeTargetSeconds = if (formatMode == VideoFormatMode.FULL) {
                targetSeconds.coerceIn(480, 900)
            } else {
                targetSeconds.coerceIn(60, 180)
            }
            val targetWords = if (formatMode == VideoFormatMode.FULL) {
                (safeTargetSeconds * 2.4).toInt().coerceAtLeast(1150)
            } else {
                (safeTargetSeconds * 2.5).toInt().coerceAtLeast(150)
            }
            val minDurationMs = if (formatMode == VideoFormatMode.FULL) 480_000L else 60_000L
            val maxDurationMs = if (formatMode == VideoFormatMode.FULL) 960_000L else 240_000L

            val langInstruction = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Write hook, scriptBody, cta, and captions in crisp natural spoken Tamil script (தமிழ்). Keep youtubeTitle readable in Tamil/English mix."
                NewsLanguage.ENGLISH -> "Write hook, scriptBody, cta, captions, and youtube metadata in punchy broadcast English."
                NewsLanguage.BILINGUAL -> "Write spoken narration in natural Tamil + English mix (bilingual newsroom style), with each caption pairing a short crisp Tamil or English punchline."
            }
            val trendTagHint = if (suggestedHashtags.isNotEmpty()) {
                "Prefer high-velocity hashtags such as: ${suggestedHashtags.joinToString(" ")}"
            } else if (formatMode == VideoFormatMode.FULL) {
                "Include 5-7 high-velocity Tamil/English news hashtags (do not force #Shorts)."
            } else {
                "Include #Shorts plus 4-6 high-velocity Tamil/English news hashtags."
            }

            val formatBlock = if (formatMode == VideoFormatMode.FULL) {
                """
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
                Generate 24 to 40 evenly paced key-highlight caption beats covering the full $safeTargetSeconds seconds.
                Include chapter timestamps in youtubeDescription (00:00 Intro, etc.).
                """.trimIndent()
            } else {
                """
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
}
