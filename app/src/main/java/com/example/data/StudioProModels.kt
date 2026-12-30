package com.example.data

enum class NewsCategoryFilter(val label: String, val queryHint: String) {
    ALL("All", "top news"),
    TRENDING("Trending", "trending viral news india"),
    POLITICS("Politics", "Politics government parliament"),
    MOVIES("Movies", "Tamil cinema movies entertainment"),
    FUNNY_EVENTS("Funny Events", "funny viral news events"),
    TAMIL_NADU("Tamil Nadu", "Tamil Nadu Chennai"),
    INDIA("India", "India national"),
    WORLD("World", "World international"),
    TECH_AI("Tech & AI", "Technology AI ISRO"),
    BUSINESS("Business", "Business economy RBI market"),
    CINEMA("Cinema", "Tamil cinema entertainment"),
    SCIENCE_EDU("Science & Edu", "Science education research"),
    HISTORY_FACTS("History & Facts", "History mystery facts"),
    SOCIAL_ISSUES("Social Issues", "Social issues public welfare"),
    BREAKING("Breaking", "Breaking urgent");

    companion object {
        fun safeValueOf(raw: String?): NewsCategoryFilter =
            entries.firstOrNull { it.name == raw || it.label.equals(raw, ignoreCase = true) } ?: ALL
    }
}

enum class NewsSourceFilter(val label: String) {
    ALL("All Sources"),
    THE_HINDU("The Hindu"),
    INDIAN_EXPRESS("Indian Express"),
    SUN_NEWS("Sun News"),
    DINAKARAN("Dinakaran"),
    DINAMALAR("Dinamalar"),
    INTERNATIONAL("International");

    companion object {
        fun safeValueOf(raw: String?): NewsSourceFilter =
            entries.firstOrNull { it.name == raw } ?: ALL
    }
}

enum class PresentationStyle(
    val label: String,
    val description: String,
    val toneDirective: String,
    val defaultBadge: String
) {
    TAMIL_NEWS_BULLETIN(
        label = "Tamil News Bulletin",
        description = "Crisp prime-time anchor delivery",
        toneDirective = "Authoritative, neutral prime-time TV news bulletin anchor pacing with clear transitions.",
        defaultBadge = "NEWSLINE"
    ),
    CINEMATIC_DOCUMENTARY(
        label = "Cinematic Documentary",
        description = "Deep atmospheric storytelling",
        toneDirective = "Reflective, immersive documentary voice that paints vivid context and human impact.",
        defaultBadge = "DOCUMENTARY"
    ),
    INVESTIGATIVE_EXPLAINER(
        label = "Investigative Explainer",
        description = "Follow the evidence & timeline",
        toneDirective = "Investigative, evidence-led explanation contrasting verified facts, claims, and unanswered questions.",
        defaultBadge = "INVESTIGATE"
    ),
    EDUCATIONAL_STORYTELLING(
        label = "Educational Storytelling",
        description = "Simple analogies & clear takeaways",
        toneDirective = "Warm educator style breaking down complex topics using everyday examples and clear step-by-step logic.",
        defaultBadge = "EXPLAINER"
    ),
    INTERESTING_FACTS(
        label = "Facts & Mysteries",
        description = "Curiosity-driven true stories",
        toneDirective = "Engaging curiosity-led storytelling grounded strictly in verified historical or scientific records.",
        defaultBadge = "FACTS"
    ),
    TECH_EXPLAINER(
        label = "Technology Explainer",
        description = "Gadgets, AI & future impact",
        toneDirective = "Sharp, modern tech analyst tone focusing on how the innovation works and affects everyday users.",
        defaultBadge = "TECH"
    ),
    POLITICAL_ANALYSIS(
        label = "Political Analysis",
        description = "Balanced policy & governance breakdown",
        toneDirective = "Balanced civic policy analysis presenting institutional decisions, multiple viewpoints, and voter impact.",
        defaultBadge = "POLICY"
    ),
    HISTORICAL_STORYTELLING(
        label = "Historical Storytelling",
        description = "Timeline & turning points",
        toneDirective = "Chronological historical narrative showing causes, turning points, and lasting legacy.",
        defaultBadge = "HISTORY"
    ),
    FAST_SHORTS(
        label = "Fast YouTube Shorts",
        description = "High-retention 60s punchy pacing",
        toneDirective = "Tight, dynamic, rapid-hook vertical pacing engineered for maximum 60-second completion.",
        defaultBadge = "SHORTS"
    ),
    BREAKING_UPDATE(
        label = "Breaking Update",
        description = "Urgent verified developments",
        toneDirective = "Urgent, concise, fact-checked breaking report highlighting confirmed details vs developing status.",
        defaultBadge = "BREAKING"
    ),
    CUSTOM(
        label = "My Custom Style",
        description = "Your saved creator voice & pacing",
        toneDirective = "Creator's personalized presentation tone and pacing.",
        defaultBadge = "STUDIO"
    );

    companion object {
        fun safeValueOf(raw: String?): PresentationStyle =
            entries.firstOrNull { it.name == raw } ?: TAMIL_NEWS_BULLETIN
    }
}

data class CustomPresentationStyle(
    val id: String = "custom_default",
    val name: String = "My Creator Style",
    val toneDirective: String = "Warm, conversational Tamil-English analytical explainer with clear examples.",
    val hookApproach: String = "Curiosity Question",
    val pacingWpm: Int = 145
)

enum class TamilRegister(val label: String, val directive: String) {
    CONVERSATIONAL("Conversational Tamil", "Natural everyday spoken Tamil (பேச்சுத் தமிழ்), warm and direct to the viewer."),
    FORMAL("Formal News Tamil", "Crisp formal broadcast Tamil (செந்தமிழ் செய்தி நடை), clear and authoritative."),
    TANGLISH("Tamil + English Mix", "Natural Chennai/Tamil-English bilingual news explainer style.");

    companion object {
        fun safeValueOf(raw: String?): TamilRegister =
            entries.firstOrNull { it.name == raw } ?: CONVERSATIONAL
    }
}

data class StructuredEightPartScript(
    val openingHook: String = "",
    val introduction: String = "",
    val whatHappened: String = "",
    val whyItHappened: String = "",
    val howItHappened: String = "",
    val deepExplanation: String = "",
    val whatHappensNext: String = "",
    val conclusion: String = ""
) {
    fun hasAnySection(): Boolean = listOf(
        openingHook, introduction, whatHappened, whyItHappened,
        howItHappened, deepExplanation, whatHappensNext, conclusion
    ).any { it.isNotBlank() }

    fun toMergedBody(): String = listOf(
        introduction,
        whatHappened,
        whyItHappened,
        howItHappened,
        deepExplanation,
        whatHappensNext
    ).filter { it.isNotBlank() }.joinToString("\n\n")
}

data class ResearchSourceItem(
    val title: String,
    val url: String = "",
    val publisher: String = "",
    val publishedLabel: String = "",
    val snippet: String = ""
)

data class ResearchBrief(
    val topic: String = "",
    val whatHappened: String = "",
    val whereHappened: String = "",
    val whenHappened: String = "",
    val whoInvolved: String = "",
    val whyHappened: String = "",
    val howItHappened: String = "",
    val background: String = "",
    val consequences: String = "",
    val whatHappensNext: String = "",
    val verifiedFacts: List<String> = emptyList(),
    val disputedClaims: List<String> = emptyList(),
    val unknownInfo: List<String> = emptyList(),
    val sources: List<ResearchSourceItem> = emptyList(),
    val createdAtMs: Long = System.currentTimeMillis()
)

enum class StoryboardVisualType(val label: String) {
    PHOTO("Real Photo"),
    SLIDE("Info Slide"),
    ANIMATION_2D("2D Motion Card"),
    GLOBE_MAP_3D("3D Globe / Map"),
    BAR_CHART("Data Chart"),
    TIMELINE("Timeline Graphic"),
    INFOGRAPHIC("Infographic"),
    AI_ILLUSTRATION("AI Illustration"),
    VIDEO_CLIP("Video Clip");

    companion object {
        fun safeValueOf(raw: String?): StoryboardVisualType =
            entries.firstOrNull { it.name == raw } ?: PHOTO
    }
}

enum class ImagePositionMode(val label: String) {
    FULL_SCREEN("Full Screen"),
    TOP("Top Frame"),
    CENTER("Centered Card"),
    SPLIT_SCREEN("Split Screen"),
    IMAGE_WITH_EXPLANATION("Image + Notes"),
    PICTURE_IN_PICTURE("Picture-in-Pic");

    companion object {
        fun safeValueOf(raw: String?): ImagePositionMode =
            entries.firstOrNull { it.name == raw } ?: FULL_SCREEN
    }
}

enum class CaptionPosition(val label: String) {
    TOP("Top"),
    CENTER("Center"),
    BOTTOM("Bottom");

    companion object {
        fun safeValueOf(raw: String?): CaptionPosition =
            entries.firstOrNull { it.name == raw } ?: BOTTOM
    }
}

enum class CaptionFontStyle(val label: String) {
    BROADCAST_BOLD("Broadcast Bold"),
    CLEAN_SANS("Clean Sans"),
    TAMIL_EDITORIAL("Tamil Editorial");

    companion object {
        fun safeValueOf(raw: String?): CaptionFontStyle =
            entries.firstOrNull { it.name == raw } ?: BROADCAST_BOLD
    }
}

data class StoryboardScene(
    val id: String,
    val sceneNumber: Int,
    val narrationText: String,
    val durationMs: Long = 5000L,
    val visualType: StoryboardVisualType = StoryboardVisualType.PHOTO,
    val imagePosition: ImagePositionMode = ImagePositionMode.FULL_SCREEN,
    val visualPromptOrQuery: String = "",
    val localImageFileName: String = "",
    val slideId: String = "",
    val cameraMotion: SceneMotion = SceneMotion.KEN_BURNS_ZOOM,
    val transition: TransitionStyle = TransitionStyle.CROSSFADE,
    val musicSfxCue: String = "Subtle Whoosh",
    val licenseCredit: String = "Public Domain / Studio Graphic",
    val isAiReconstruction: Boolean = false
)

enum class SlideType(val label: String) {
    NEWS("News Headline"),
    COMPARISON("Comparison"),
    BAR_CHART("Bar Chart"),
    PIE_CHART("Share Breakdown"),
    TIMELINE("Timeline"),
    MAP_PIN("Location Map"),
    STEP_BY_STEP("Step-by-Step"),
    BEFORE_AFTER("Before vs After"),
    KEY_POINTS("Key Takeaways");

    companion object {
        fun safeValueOf(raw: String?): SlideType =
            entries.firstOrNull { it.name == raw } ?: NEWS
    }
}

data class PresentationSlide(
    val id: String,
    val slideType: SlideType = SlideType.NEWS,
    val title: String = "",
    val subtitle: String = "",
    val points: List<String> = emptyList(),
    val dataLabels: List<String> = emptyList(),
    val dataValues: List<Float> = emptyList(),
    val leftLabel: String = "Before",
    val rightLabel: String = "After",
    val locationLabel: String = "",
    val accentHex: Long = 0xFFFFB020
)

data class ProjectVersionSnapshot(
    val snapshotId: String,
    val label: String,
    val savedAtMs: Long,
    val hook: String,
    val scriptBody: String,
    val cta: String,
    val youtubeTitle: String,
    val captionsCount: Int
)

data class ImportedVideoAudit(
    val fileName: String,
    val durationMs: Long,
    val width: Int,
    val height: Int,
    val suggestions: List<String> = emptyList(),
    val trimRecommendation: String = "",
    val pacingNote: String = "",
    val subtitleFixes: String = "",
    val audioImprovement: String = "",
    val copyrightConcern: String = ""
)

data class ThumbnailConfig(
    val headlineText: String = "",
    val subLabel: String = "",
    val badgeText: String = "EXCLUSIVE",
    val accentHex: Long = 0xFFFFB020,
    val bgTopHex: Long = 0xFF141B29,
    val bgBottomHex: Long = 0xFF090C12,
    val subjectImageFileName: String = "",
    val foregroundImageFileName: String = "",
    val templateIndex: Int = 0,
    val aspectMode: String = "16:9",
    val showRedArrow: Boolean = false,
    val showHighlightCircle: Boolean = false,
    val showFireBadge: Boolean = false,
    val show4kBadge: Boolean = true,
    val strokeColorHex: Long = 0xFF000000
)

data class AutoPilotScheduleConfig(
    val enabled: Boolean = false,
    val frequency: String = "Daily",
    val timeLabel: String = "07:30 AM IST",
    val categoryLabel: String = "Trending",
    val languageName: String = "BILINGUAL"
)

enum class ExportQualityPreset(val label: String, val maxShortSide: Int, val bitrateBps: Int) {
    RES_1080P("1080p HD", 1080, 6_000_000),
    RES_1440P("1440p QHD", 1440, 10_000_000),
    RES_4K("4K UHD (Device Max)", 2160, 16_000_000);

    companion object {
        fun safeValueOf(raw: String?): ExportQualityPreset =
            entries.firstOrNull { it.name == raw } ?: RES_1080P
    }
}

enum class ExportFpsPreset(val label: String, val fps: Int) {
    FPS_30("30 FPS", 30),
    FPS_60("60 FPS", 60);

    companion object {
        fun safeValueOf(raw: String?): ExportFpsPreset =
            entries.firstOrNull { it.name == raw } ?: FPS_30
    }
}

data class ContentCalendarEntry(
    val id: String,
    val title: String,
    val languageLabel: String,
    val scheduledDateLabel: String,
    val statusLabel: String,
    val shortId: String = ""
)

data class AbExperiment(
    val id: String,
    val shortId: String,
    val variantATitle: String,
    val variantBTitle: String,
    val notes: String = "",
    val winnerLabel: String = "Pending"
)

data class YouTubeRecentVideoStat(
    val videoId: String,
    val title: String,
    val publishedAt: String,
    val viewCount: Long,
    val likeCount: Long,
    val commentCount: Long
)

data class YouTubeChannelAnalytics(
    val channelId: String,
    val title: String,
    val customHandle: String,
    val subscriberCount: Long,
    val totalViews: Long,
    val videoCount: Long,
    val recentVideos: List<YouTubeRecentVideoStat> = emptyList(),
    val fetchedAtMs: Long = System.currentTimeMillis()
)

data class AppWorkspaceSettings(
    val darkThemeEnabled: Boolean = true,
    val guidedBeginnerMode: Boolean = true,
    val defaultExportQuality: ExportQualityPreset = ExportQualityPreset.RES_1080P,
    val defaultExportFps: ExportFpsPreset = ExportFpsPreset.FPS_30,
    val defaultCaptionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val defaultCaptionFont: CaptionFontStyle = CaptionFontStyle.BROADCAST_BOLD,
    val defaultTamilRegister: TamilRegister = TamilRegister.CONVERSATIONAL
)

data class RenderRecoveryCheckpoint(
    val shortId: String,
    val shortTitle: String,
    val formatName: String,
    val progressPercent: Int,
    val savedAtMs: Long
)

data class ProjectWorkspaceData(
    val shortId: String,
    val presentationStyle: PresentationStyle = PresentationStyle.TAMIL_NEWS_BULLETIN,
    val customStyleName: String = "",
    val tamilRegister: TamilRegister = TamilRegister.CONVERSATIONAL,
    val eightPartScript: StructuredEightPartScript = StructuredEightPartScript(),
    val researchBrief: ResearchBrief? = null,
    val storyboard: List<StoryboardScene> = emptyList(),
    val storyboardApproved: Boolean = false,
    val slides: List<PresentationSlide> = emptyList(),
    val versions: List<ProjectVersionSnapshot> = emptyList(),
    val bilingualSiblingId: String = "",
    val bilingualRole: String = "",
    val importedVideoFileName: String = "",
    val importedVideoTrimStartMs: Long = 0L,
    val importedVideoTrimEndMs: Long = 0L,
    val importedVideoRotateDeg: Int = 0,
    val importedVideoCropMode: String = "FILL",
    val videoAudit: ImportedVideoAudit? = null,
    val thumbnailConfig: ThumbnailConfig = ThumbnailConfig(),
    val captionPosition: CaptionPosition = CaptionPosition.BOTTOM,
    val captionFontStyle: CaptionFontStyle = CaptionFontStyle.BROADCAST_BOLD,
    val lastAutosaveMs: Long = System.currentTimeMillis()
)
