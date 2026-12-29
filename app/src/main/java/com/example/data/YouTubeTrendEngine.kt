package com.example.data

import kotlin.math.roundToInt

enum class YouTubeHookStyle(
    val label: String,
    val shortLabel: String,
    val promptDirective: String
) {
    AUTO(
        label = "Auto Trend Pick",
        shortLabel = "Auto",
        promptDirective = "Pick the highest-retention YouTube Shorts hook format suited to this headline (breaking alert, shocking number, or curiosity gap)."
    ),
    SHOCK_STAT(
        label = "Shock / Number Hook",
        shortLabel = "Stat",
        promptDirective = "Open in 0-2 seconds with the single most surprising number, impact, or fact from the story before explaining context."
    ),
    BREAKING_ALERT(
        label = "Breaking Flash",
        shortLabel = "Flash",
        promptDirective = "Open with an urgent newsroom pattern-interrupt flash (no greetings like 'hello guys'), jumping straight into what just happened."
    ),
    EXPLAINER_WHY(
        label = "Why It Matters",
        shortLabel = "Why",
        promptDirective = "Open with how this news directly affects the viewer's wallet, daily life, job, or city in the first 2 seconds."
    ),
    VERSUS_DEBATE(
        label = "Comment-Bait Debate",
        shortLabel = "Debate",
        promptDirective = "Open with a bold two-sided framing and close with a short polarizing question that sparks YouTube comments."
    ),
    SEAMLESS_LOOP(
        label = "Seamless Loop",
        shortLabel = "Loop",
        promptDirective = "Craft the closing sentence so it flows naturally right back into the opening hook sentence, boosting replay and >100% retention."
    )
}

enum class VideoFormatMode(val code: String, val label: String, val minSeconds: Int, val minWords: Int) {
    SHORT("SHORT", "Short (1m+)", 60, 140),
    NEWSLINE("NEWSLINE", "Newsline (4-6m)", 240, 620),
    FULL("FULL", "Full Video (8m+)", 480, 1100)
}

enum class ShortsLengthPreset(
    val seconds: Int,
    val label: String,
    val captionBeatSec: Double,
    val mode: VideoFormatMode
) {
    SHORT_60(60, "1 min", 3.5, VideoFormatMode.SHORT),
    SHORT_90(90, "1.5 min", 4.0, VideoFormatMode.SHORT),
    SHORT_120(120, "2 min", 4.2, VideoFormatMode.SHORT),
    SHORT_180(180, "3 min", 4.5, VideoFormatMode.SHORT),
    NEWSLINE_240(240, "4 min", 4.8, VideoFormatMode.NEWSLINE),
    NEWSLINE_300(300, "5 min", 5.0, VideoFormatMode.NEWSLINE),
    NEWSLINE_360(360, "6 min", 5.4, VideoFormatMode.NEWSLINE),
    FULL_480(480, "8 min", 6.0, VideoFormatMode.FULL),
    FULL_600(600, "10 min", 6.5, VideoFormatMode.FULL),
    FULL_720(720, "12 min", 7.0, VideoFormatMode.FULL),
    FULL_900(900, "15 min", 7.5, VideoFormatMode.FULL);

    companion object {
        fun presetsFor(mode: VideoFormatMode): List<ShortsLengthPreset> =
            entries.filter { it.mode == mode }
    }
}

data class TrendInsight(
    val score: Int,
    val tier: String,
    val reason: String,
    val recommendedHook: YouTubeHookStyle,
    val recommendedTemplate: NewsTemplate,
    val recommendedLength: ShortsLengthPreset,
    val bestPostingSlot: String,
    val suggestedHashtags: List<String>
)

data class RetentionCheckItem(
    val label: String,
    val detail: String,
    val passed: Boolean
)

data class RetentionScorecard(
    val totalScore: Int,
    val grade: String,
    val items: List<RetentionCheckItem>,
    val optimizedTitle: String,
    val optimizedHashtags: List<String>,
    val bestPostingSlot: String
)

object YouTubeTrendEngine {

    private val highVelocityKeywords = mapOf(
        "breaking" to 16, "urgent" to 14, "live" to 12, "alert" to 12,
        "ai" to 15, "iphone" to 14, "google" to 12, "tesla" to 13, "space" to 12, "isro" to 16,
        "cricket" to 16, "ipl" to 18, "dhoni" to 16, "kohli" to 15, "rohit" to 13, "match" to 10,
        "cinema" to 13, "vijay" to 16, "rajini" to 16, "ajith" to 15, "trailer" to 14, "box office" to 14,
        "chennai" to 14, "tamil nadu" to 14, "india" to 11, "rbi" to 13, "gold" to 15, "petrol" to 14,
        "weather" to 13, "rain" to 14, "cyclone" to 17, "school" to 13, "holiday" to 15, "salary" to 14,
        "election" to 15, "pm" to 11, "cm" to 11, "supreme court" to 13, "record" to 12, "banned" to 14,
        "புயல்" to 17, "மழை" to 14, "தங்கம்" to 15, "விடுமுறை" to 15, "கிரிக்கெட்" to 15,
        "சென்னை" to 14, "தமிழ்நாடு" to 14, "முக்கிய" to 14, "அதிரடி" to 15, "விஜய்" to 15, "ரஜினி" to 15
    )

    private val curiosityMarkers = listOf("?", "!", "why", "how", "shock", "secret", "first", "huge", "new", "vs", "top", "₹", "%", "ஏன்", "எப்படி", "அதிர்ச்சி")

    fun analyzeArticle(article: NewsArticle): TrendInsight {
        val text = "${article.title} ${article.summary}".lowercase()
        var score = 46
        val matchedReasons = mutableListOf<String>()

        var kwBoost = 0
        for ((kw, pts) in highVelocityKeywords) {
            if (text.contains(kw)) {
                kwBoost += pts
                if (matchedReasons.size < 2) {
                    matchedReasons.add(kw.replaceFirstChar { it.uppercase() })
                }
            }
        }
        score += kwBoost.coerceAtMost(32)

        if (curiosityMarkers.any { text.contains(it) }) {
            score += 8
            if (matchedReasons.size < 2) matchedReasons.add("High curiosity")
        }

        val pub = article.publishedLabel.lowercase()
        if (pub.contains("m ") || pub.contains("min") || pub.contains("just") || pub.contains("now") || pub.contains("1h") || pub.contains("2h")) {
            score += 10
            matchedReasons.add("Fresh news")
        } else if (pub.contains("h ")) {
            score += 5
        }

        // Bilingual / Tamil Shorts often have lower competition and strong regional discovery
        if (article.language == NewsLanguage.TAMIL) {
            score += 4
        }

        // Sweet-spot title length (clear conflict/subject in 40..95 chars)
        if (article.title.length in 35..100) score += 4

        val finalScore = score.coerceIn(38, 98)
        val tier = when {
            finalScore >= 78 -> "VIRAL"
            finalScore >= 62 -> "RISING"
            else -> "STEADY"
        }

        val cat = article.category.lowercase()
        val recommendedTemplate = when {
            "tech" in cat || "ai" in text || "isro" in text -> NewsTemplate.MINIMAL_TECH_DARK
            "sport" in cat || "cricket" in text || "ipl" in text -> NewsTemplate.SPORTS_PULSE
            "business" in cat || "gold" in text || "rbi" in text -> NewsTemplate.DAILY_DIGEST_CLEAN
            else -> NewsTemplate.BREAKING_RED_BANNER
        }

        val recommendedHook = when {
            Regex("\\d+").containsMatchIn(article.title) -> YouTubeHookStyle.SHOCK_STAT
            "breaking" in cat || "cyclone" in text || "alert" in text || "rain" in text -> YouTubeHookStyle.BREAKING_ALERT
            "gold" in text || "petrol" in text || "salary" in text || "school" in text || "tech" in cat -> YouTubeHookStyle.EXPLAINER_WHY
            "sport" in cat || "cinema" in cat || "ipl" in text -> YouTubeHookStyle.VERSUS_DEBATE
            else -> YouTubeHookStyle.SEAMLESS_LOOP
        }

        val recommendedLength = when {
            finalScore >= 80 -> ShortsLengthPreset.SHORT_60
            "business" in cat || "tech" in cat -> ShortsLengthPreset.SHORT_120
            else -> ShortsLengthPreset.SHORT_90
        }

        val bestPostingSlot = bestPostingWindowFor(article.category, article.language)
        val hashtags = buildTrendingHashtags(article.category, article.language)
        val reason = matchedReasons.take(2).joinToString(" • ").ifBlank { "Steady daily news demand" }

        return TrendInsight(
            score = finalScore,
            tier = tier,
            reason = reason,
            recommendedHook = recommendedHook,
            recommendedTemplate = recommendedTemplate,
            recommendedLength = recommendedLength,
            bestPostingSlot = bestPostingSlot,
            suggestedHashtags = hashtags
        )
    }

    fun rankArticlesByTrend(articles: List<NewsArticle>): List<Pair<NewsArticle, TrendInsight>> =
        articles.map { it to analyzeArticle(it) }
            .sortedByDescending { it.second.score }

    fun bestPostingWindowFor(category: String, language: NewsLanguage): String {
        val cat = category.lowercase()
        return when {
            "breaking" in cat || "politics" in cat -> "7:30–9:00 AM IST"
            "tech" in cat || "business" in cat -> "12:30–2:00 PM IST"
            "sport" in cat || "cinema" in cat -> "6:30–9:00 PM IST"
            language == NewsLanguage.TAMIL -> "7:00–9:00 PM IST"
            else -> "1:00–2:30 PM & 7:30 PM IST"
        }
    }

    fun buildTrendingHashtags(category: String, language: NewsLanguage): List<String> {
        val base = mutableListOf("#Shorts", "#YouTubeShorts")
        when (language) {
            NewsLanguage.TAMIL -> base.addAll(listOf("#TamilNews", "#TamilShorts", "#BreakingTamil"))
            NewsLanguage.ENGLISH -> base.addAll(listOf("#NewsShorts", "#IndiaNews", "#BreakingNews"))
            NewsLanguage.BILINGUAL -> base.addAll(listOf("#TamilNews", "#IndiaNews", "#NewsShorts"))
        }
        val catTag = when {
            category.contains("tech", true) -> "#TechNews"
            category.contains("sport", true) -> "#SportsNews"
            category.contains("cinema", true) -> "#CinemaNews"
            category.contains("business", true) -> "#BusinessNews"
            else -> "#TrendingNow"
        }
        if (catTag !in base) base.add(catTag)
        return base.distinct().take(7)
    }

    fun evaluateShortRetention(short: ShortProject): RetentionScorecard {
        val items = mutableListOf<RetentionCheckItem>()

        // 1. Mobile-safe SEO title length
        val titleLen = short.youtubeTitle.trim().length
        val titleOk = titleLen in 20..75
        items += RetentionCheckItem(
            label = "Title Length ($titleLen chars)",
            detail = if (titleOk) "Fits cleanly on YouTube Shorts mobile overlay." else "Trim to 20–75 chars so mobile viewers see the full hook.",
            passed = titleOk
        )

        // 2. Discovery tag (#Shorts for vertical shorts, Chapters for widescreen videos)
        val isWide = short.isWidescreenVideo
        if (isWide) {
            val hasChapters = short.youtubeDescription.contains("00:00")
            items += RetentionCheckItem(
                label = "YouTube Video Chapters",
                detail = if (hasChapters) "Timestamps ready for Google & YouTube search indexing." else "Add 00:00 chapters to description to boost watch time.",
                passed = hasChapters
            )
        } else {
            val hasShortsTag = short.youtubeTitle.contains("#shorts", ignoreCase = true) ||
                short.hashtags.any { it.equals("#shorts", ignoreCase = true) }
            items += RetentionCheckItem(
                label = "#Shorts Algorithm Tag",
                detail = if (hasShortsTag) "Indexed for the YouTube Shorts shelf." else "Add #Shorts to title or hashtags for shelf discovery.",
                passed = hasShortsTag
            )
        }

        // 3. Zero-fluff 0–3s Hook
        val hookLower = short.hook.trim().lowercase()
        val hasSlowIntro = hookLower.startsWith("hello") || hookLower.startsWith("hi ") || hookLower.startsWith("welcome") || hookLower.startsWith("vanakkam")
        val hookWords = short.hook.trim().split(Regex("\\s+")).filter { it.isNotBlank() }.size
        val hookOk = hookWords in 4..32 && !hasSlowIntro
        items += RetentionCheckItem(
            label = "0–5s Retention Hook",
            detail = if (hookOk) "Strong newsroom opening ($hookWords words) with no slow greeting." else "Skip greetings & tighten hook to punchy headline tease.",
            passed = hookOk
        )

        // 4. Retention Pacing (caption beat speed)
        val totalSec = (short.audioDurationMs / 1000.0).coerceAtLeast(1.0)
        val avgBeatSec = if (short.captions.isNotEmpty()) totalSec / short.captions.size else totalSec
        val maxBeat = if (isWide) 6.5 else 4.5
        val pacingOk = avgBeatSec <= maxBeat
        items += RetentionCheckItem(
            label = "Visual Beat Pacing (${String.format("%.1f", avgBeatSec)}s/beat)",
            detail = if (pacingOk) "Dynamic visual changes keep viewers watching." else "Split long captions so screen updates every 3–6s.",
            passed = pacingOk
        )

        // 5. Duration Target (Shorts >= 60s, Newsline 4-6m, Full Video >= 8m)
        val durOk = when {
            short.isFullVideo -> short.audioDurationMs >= 480_000L
            short.isNewsline -> short.audioDurationMs >= 240_000L
            else -> short.audioDurationMs >= 60_000L
        }
        val targetDesc = when {
            short.isFullVideo -> "8+ min Full Video"
            short.isNewsline -> "4–6 min Newsline"
            else -> "1+ min Short"
        }
        items += RetentionCheckItem(
            label = "Duration (${short.estimatedMinutesLabel} • Target: $targetDesc)",
            detail = if (durOk) "Meets your $targetDesc length target." else "Expand script or pick a longer preset to reach $targetDesc.",
            passed = durOk
        )

        // 6. Hashtag Density (3–10)
        val tagCount = short.hashtags.size
        val tagsOk = tagCount in 3..10
        items += RetentionCheckItem(
            label = "Hashtag Density ($tagCount tags)",
            detail = if (tagsOk) "Balanced niche + broad discovery tags." else "Use 3–10 targeted hashtags (avoid spam stuffing).",
            passed = tagsOk
        )

        // 7. YPP Monetization & Advertiser-Friendly Check
        val hasSourceAttribution = short.sourceName.isNotBlank() &&
            (short.youtubeDescription.contains("source", ignoreCase = true) || short.editConfig.showSourceCredit)
        val riskyTerms = listOf("gore", "bloodbath", "murder video", "click here free", "100% guarantee money", "hack password")
        val combinedLower = "${short.youtubeTitle} ${short.hook}".lowercase()
        val hasRiskyTone = riskyTerms.any { it in combinedLower }
        val monetizationOk = hasSourceAttribution && !hasRiskyTone && short.wordCount >= 120
        items += RetentionCheckItem(
            label = "Monetization & Ad-Safe",
            detail = when {
                hasRiskyTone -> "Soften sensitive/clickbait phrasing for green-dollar ad eligibility."
                !hasSourceAttribution -> "Enable source credit & citation for YPP reused-content safety."
                short.wordCount < 120 -> "Add original analysis (120+ words) for stronger YPP compliance."
                else -> "Original reporting + source attribution + ad-safe headline ready."
            },
            passed = monetizationOk
        )

        // 8. Karaoke + Progress Bar Ready
        val visualTrendOk = short.editConfig.karaokeCaptions && short.editConfig.showProgressBar
        items += RetentionCheckItem(
            label = "Kinetic Captions & Progress Bar",
            detail = if (visualTrendOk) "Word-highlight captions + retention bar enabled." else "Enable karaoke captions & progress bar in Editor.",
            passed = visualTrendOk
        )

        val passedCount = items.count { it.passed }
        val totalScore = ((passedCount.toFloat() / items.size) * 100f).roundToInt()
        val grade = when {
            totalScore >= 85 -> "A • Ready to Go Viral"
            totalScore >= 70 -> "B • Strong Potential"
            totalScore >= 50 -> "C • Optimize First"
            else -> "D • Needs Polish"
        }

        val optimizedHashtags = (short.hashtags + buildTrendingHashtags(short.category, short.languageEnum))
            .map { if (it.startsWith("#")) it else "#$it" }
            .distinctBy { it.lowercase() }
            .take(6)

        val baseTitle = short.youtubeTitle
            .replace(Regex("#shorts", RegexOption.IGNORE_CASE), "")
            .trim()
            .ifBlank { short.title.trim() }
        val maxBaseLen = 62
        val clippedBase = if (baseTitle.length > maxBaseLen) {
            baseTitle.take(maxBaseLen).substringBeforeLast(" ").ifBlank { baseTitle.take(maxBaseLen) }
        } else baseTitle
        val optimizedTitle = if (isWide) {
            baseTitle.take(72).trim()
        } else {
            "$clippedBase #Shorts".trim()
        }

        return RetentionScorecard(
            totalScore = totalScore,
            grade = grade,
            items = items,
            optimizedTitle = optimizedTitle,
            optimizedHashtags = optimizedHashtags,
            bestPostingSlot = bestPostingWindowFor(short.category, short.languageEnum)
        )
    }
}
