package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class NewsLanguage(val label: String, val shortLabel: String, val bcp47: String) {
    TAMIL("Tamil (தமிழ்)", "தமிழ்", "ta-IN"),
    ENGLISH("English", "EN", "en-IN"),
    BILINGUAL("Tamil + English", "TA+EN", "ta-IN");

    companion object {
        fun safeValueOf(raw: String?): NewsLanguage =
            entries.firstOrNull { it.name == raw } ?: BILINGUAL
    }
}

enum class BackgroundPreset(val label: String) {
    BREAKING("Breaking Red"),
    TECH("Chennai Tech"),
    STUDIO("Newsroom Dark"),
    SPORTS("Sports Stadium"),
    CINEMA("Cinema Spotlight"),
    BUSINESS("Market Pulse");

    companion object {
        fun safeValueOf(raw: String?): BackgroundPreset =
            entries.firstOrNull { it.name == raw } ?: BREAKING
    }
}

enum class VideoLayoutStyle(val label: String, val badge: String) {
    SPLIT_HEADLINE("Split Headline", "NEWS"),
    FULL_CINEMATIC("Full Cinematic", "FILM"),
    TICKER_BROADCAST("TV Broadcast", "LIVE"),
    MINIMAL_CARD("Minimal Card", "CARD");

    companion object {
        fun safeValueOf(raw: String?): VideoLayoutStyle =
            entries.firstOrNull { it.name == raw } ?: TICKER_BROADCAST
    }
}

enum class CaptionAnimation(val label: String) {
    POP_SCALE("Pop Scale"),
    SLIDE_UP("Slide Up"),
    TYPEWRITER("Typewriter"),
    FADE_GLOW("Fade Glow");

    companion object {
        fun safeValueOf(raw: String?): CaptionAnimation =
            entries.firstOrNull { it.name == raw } ?: POP_SCALE
    }
}

enum class SceneMotion(val label: String) {
    KEN_BURNS_ZOOM("Slow Zoom"),
    PAN_DRIFT("Pan Drift"),
    PULSE_BEATS("Beat Pulse"),
    STATIC_CLEAN("Locked");

    companion object {
        fun safeValueOf(raw: String?): SceneMotion =
            entries.firstOrNull { it.name == raw } ?: KEN_BURNS_ZOOM
    }
}

enum class CaptionAccentColor(val label: String, val hex: Long) {
    AMBER_GOLD("Amber", 0xFFFFB020),
    SIGNAL_RED("Signal Red", 0xFFFF3B30),
    NEON_CYAN("Cyan", 0xFF00C2D1),
    CLEAN_WHITE("White", 0xFFFFFFFF);

    companion object {
        fun safeValueOf(raw: String?): CaptionAccentColor =
            entries.firstOrNull { it.name == raw } ?: AMBER_GOLD
    }
}

enum class PhotoFitMode(val label: String) {
    FULL_FILL("Full Fill"),
    SMART_FIT("Smart Fit"),
    SPLIT_SCREEN("Split-Screen"),
    KEN_BURNS("Ken Burns");

    companion object {
        fun safeValueOf(raw: String?): PhotoFitMode =
            entries.firstOrNull { it.name == raw } ?: FULL_FILL
    }
}

enum class VoiceChangerPreset(
    val label: String,
    val pitchShift: Float,
    val speedFactor: Float,
    val sarvamPace: Float,
    val sarvamPitch: Float
) {
    NONE("Natural", 1.0f, 1.0f, 1.05f, 0.0f),
    NEWS_ANCHOR("News Anchor", 0.96f, 1.0f, 1.05f, -0.05f),
    DEEP_CINEMATIC("Deep Cinematic", 0.84f, 0.94f, 0.95f, -0.22f),
    ENERGETIC_YOUTH("Energetic Youth", 1.06f, 1.12f, 1.15f, 0.08f),
    COMEDY("Comedy Pop", 1.14f, 1.14f, 1.18f, 0.16f);

    companion object {
        fun safeValueOf(raw: String?): VoiceChangerPreset =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

enum class MusicTrack(val label: String, val bpm: Int, val mood: String) {
    NONE("No Music", 0, "Voice only"),
    BREAKING_PULSE("Breaking News Beat", 118, "Urgent news • 100% Copyright-Free"),
    TECH_AMBIENT("Lo-Fi Explain", 92, "Calm explainer • 100% Copyright-Free"),
    CINEMATIC_RISE("Dramatic Cinema", 84, "Deep chords • 100% Copyright-Free"),
    ENERGETIC_BEAT("Funny & Viral SFX", 128, "Upbeat meme • 100% Copyright-Free");

    companion object {
        fun safeValueOf(raw: String?): MusicTrack =
            entries.firstOrNull { it.name == raw } ?: BREAKING_PULSE
    }
}

enum class ShortStatus(val label: String) {
    DRAFT("Draft"),
    SCRIPT_READY("Script Ready"),
    VOICE_READY("Voice Ready"),
    EXPORTED("Exported");

    companion object {
        fun safeValueOf(raw: String?): ShortStatus =
            entries.firstOrNull { it.name == raw } ?: SCRIPT_READY
    }
}

enum class VoiceProvider(val label: String) {
    ELEVENLABS("AI Voice Clone"),
    PERSONAL_MIC("My Mic Voice");

    companion object {
        fun safeValueOf(raw: String?): VoiceProvider =
            entries.firstOrNull { it.name == raw } ?: PERSONAL_MIC
    }
}

enum class VoiceStatus(val label: String) {
    PENDING("Processing"),
    READY("Ready"),
    FAILED("Needs Setup");

    companion object {
        fun safeValueOf(raw: String?): VoiceStatus =
            entries.firstOrNull { it.name == raw } ?: READY
    }
}

enum class YouTubeFormat(
    val displayName: String,
    val ratioLabel: String,
    val targetWidth: Int,
    val targetHeight: Int,
    val fileSuffix: String,
    val description: String
) {
    SHORTS_9_16(
        displayName = "YouTube Shorts",
        ratioLabel = "9:16",
        targetWidth = 1080,
        targetHeight = 1920,
        fileSuffix = "shorts_9x16",
        description = "Vertical full-screen short (1080×1920)"
    ),
    LANDSCAPE_16_9(
        displayName = "YouTube Video",
        ratioLabel = "16:9",
        targetWidth = 1920,
        targetHeight = 1080,
        fileSuffix = "youtube_16x9",
        description = "Standard widescreen broadcast layout (1920×1080)"
    ),
    SQUARE_1_1(
        displayName = "Community Square",
        ratioLabel = "1:1",
        targetWidth = 1080,
        targetHeight = 1080,
        fileSuffix = "square_1x1",
        description = "Square feed & teaser clip format"
    ),
    PORTRAIT_4_5(
        displayName = "Portrait Feed",
        ratioLabel = "4:5",
        targetWidth = 1080,
        targetHeight = 1350,
        fileSuffix = "portrait_4x5",
        description = "Tall feed post & cross-platform reel"
    );

    companion object {
        fun safeValueOf(raw: String?): YouTubeFormat =
            entries.firstOrNull { it.name == raw } ?: SHORTS_9_16
    }
}

enum class NewsTemplate(val label: String, val subtitle: String, val accentHex: Long) {
    BREAKING_RED_BANNER("Breaking Red Banner", "Bold red header • Ticker", 0xFFFF3B30),
    MINIMAL_TECH_DARK("Minimal Tech Dark", "Glass card • Cyan bar", 0xFF00E5FF),
    SPORTS_PULSE("Sports Pulse", "Diagonal accent • Energetic", 0xFFFFB020),
    DAILY_DIGEST_CLEAN("Daily Digest Clean", "Editorial warm split", 0xFF7C3AED);

    companion object {
        fun safeValueOf(raw: String?): NewsTemplate =
            entries.firstOrNull { it.name == raw } ?: BREAKING_RED_BANNER
    }
}

enum class TransitionStyle(val label: String) {
    CROSSFADE("Crossfade"),
    SLIDE("Slide"),
    WHIP("Whip"),
    FLASH("Flash"),
    GLITCH("Glitch");

    companion object {
        fun safeValueOf(raw: String?): TransitionStyle =
            entries.firstOrNull { it.name == raw } ?: CROSSFADE
    }
}

enum class ColorFilterPreset(val label: String) {
    NONE("Original"),
    CINEMA_WARM("Cinema Warm"),
    COOL_NEWS("Cool News"),
    HIGH_CONTRAST("Punchy HDR"),
    VIGNETTE("Vignette");

    companion object {
        fun safeValueOf(raw: String?): ColorFilterPreset =
            entries.firstOrNull { it.name == raw } ?: NONE
    }
}

@Keep
@IgnoreExtraProperties
data class VideoEditConfig(
    val layoutStyle: String = VideoLayoutStyle.TICKER_BROADCAST.name,
    val templatePreset: String = NewsTemplate.BREAKING_RED_BANNER.name,
    val captionAnimation: String = CaptionAnimation.POP_SCALE.name,
    val sceneMotion: String = SceneMotion.KEN_BURNS_ZOOM.name,
    val transitionStyle: String = TransitionStyle.CROSSFADE.name,
    val colorFilter: String = ColorFilterPreset.NONE.name,
    val badgeText: String = "BREAKING",
    val captionAccentColor: String = CaptionAccentColor.AMBER_GOLD.name,
    val musicTrack: String = MusicTrack.BREAKING_PULSE.name,
    val customMusicFileName: String = "",
    val musicVolume: Double = 0.22,
    val voiceVolume: Double = 1.0,
    val autoDuckMusic: Boolean = true,
    val captionScale: Double = 1.0,
    val playbackSpeed: Double = 1.0,
    val showTickerBar: Boolean = true,
    val showProgressBar: Boolean = true,
    val showWaveform: Boolean = true,
    val showSafeZones: Boolean = false,
    val karaokeCaptions: Boolean = true,
    val highPassEnabled: Boolean = true,
    val presenceBoostEnabled: Boolean = true,
    val noiseGateLevel: Double = 0.15,
    val fadeInEnabled: Boolean = true,
    val fadeOutEnabled: Boolean = true,
    val voiceMuted: Boolean = false,
    val musicMuted: Boolean = false,
    val customImageFileName: String = "",
    val viewerQuestion: String = "",
    val viewerOptionA: String = "YES",
    val viewerOptionB: String = "NO",
    val showViewerQuestion: Boolean = true,
    val slideshowImagesCsv: String = "",
    val slideshowEnabled: Boolean = false,
    val brandLogoFileName: String = "",
    val brandWatermarkEnabled: Boolean = true,
    val brightnessAdjust: Double = 0.0,
    val contrastAdjust: Double = 1.0,
    val saturationAdjust: Double = 1.0,
    val overlayOpacity: Double = 0.35,
    val introBumperEnabled: Boolean = true,
    val outroBumperEnabled: Boolean = true,
    val showSourceCredit: Boolean = true,
    val photoFitMode: String = PhotoFitMode.FULL_FILL.name,
    val photoZoom: Double = 1.0,
    val photoPanX: Double = 0.0,
    val photoPanY: Double = 0.0,
    val vignetteStrength: Double = 0.35,
    val voiceChangerPreset: String = VoiceChangerPreset.NONE.name,
    val activeLayoutId: String = ""
) {
    val layoutEnum: VideoLayoutStyle get() = VideoLayoutStyle.safeValueOf(layoutStyle)
    val templateEnum: NewsTemplate get() = NewsTemplate.safeValueOf(templatePreset)
    val animationEnum: CaptionAnimation get() = CaptionAnimation.safeValueOf(captionAnimation)
    val motionEnum: SceneMotion get() = SceneMotion.safeValueOf(sceneMotion)
    val transitionEnum: TransitionStyle get() = TransitionStyle.safeValueOf(transitionStyle)
    val filterEnum: ColorFilterPreset get() = ColorFilterPreset.safeValueOf(colorFilter)
    val accentColorEnum: CaptionAccentColor get() = CaptionAccentColor.safeValueOf(captionAccentColor)
    val musicEnum: MusicTrack get() = MusicTrack.safeValueOf(musicTrack)
    val photoFitEnum: PhotoFitMode get() = PhotoFitMode.safeValueOf(photoFitMode)
    val voiceChangerEnum: VoiceChangerPreset get() = VoiceChangerPreset.safeValueOf(voiceChangerPreset)
    val slideshowImageList: List<String>
        get() = slideshowImagesCsv.split(",").map { it.trim() }.filter { it.isNotBlank() }.take(5)

    fun toFirestoreMap(): Map<String, Any> = mapOf(
        "layoutStyle" to layoutStyle,
        "templatePreset" to templatePreset,
        "captionAnimation" to captionAnimation,
        "sceneMotion" to sceneMotion,
        "transitionStyle" to transitionStyle,
        "colorFilter" to colorFilter,
        "badgeText" to badgeText.take(20),
        "captionAccentColor" to captionAccentColor,
        "musicTrack" to musicTrack,
        "customMusicFileName" to customMusicFileName.take(200),
        "musicVolume" to musicVolume.coerceIn(0.0, 1.0),
        "voiceVolume" to voiceVolume.coerceIn(0.0, 1.0),
        "autoDuckMusic" to autoDuckMusic,
        "captionScale" to captionScale.coerceIn(0.7, 1.5),
        "playbackSpeed" to playbackSpeed.coerceIn(0.5, 2.0),
        "showTickerBar" to showTickerBar,
        "showProgressBar" to showProgressBar,
        "showWaveform" to showWaveform,
        "showSafeZones" to showSafeZones,
        "karaokeCaptions" to karaokeCaptions,
        "highPassEnabled" to highPassEnabled,
        "presenceBoostEnabled" to presenceBoostEnabled,
        "noiseGateLevel" to noiseGateLevel.coerceIn(0.0, 1.0),
        "fadeInEnabled" to fadeInEnabled,
        "fadeOutEnabled" to fadeOutEnabled,
        "voiceMuted" to voiceMuted,
        "musicMuted" to musicMuted,
        "customImageFileName" to customImageFileName.take(200),
        "viewerQuestion" to viewerQuestion.take(180),
        "viewerOptionA" to viewerOptionA.take(30),
        "viewerOptionB" to viewerOptionB.take(30),
        "showViewerQuestion" to showViewerQuestion,
        "slideshowImagesCsv" to slideshowImagesCsv.take(500),
        "slideshowEnabled" to slideshowEnabled,
        "brandLogoFileName" to brandLogoFileName.take(200),
        "brandWatermarkEnabled" to brandWatermarkEnabled,
        "brightnessAdjust" to brightnessAdjust.coerceIn(-0.4, 0.4),
        "contrastAdjust" to contrastAdjust.coerceIn(0.6, 1.6),
        "saturationAdjust" to saturationAdjust.coerceIn(0.0, 1.8),
        "overlayOpacity" to overlayOpacity.coerceIn(0.0, 0.85),
        "introBumperEnabled" to introBumperEnabled,
        "outroBumperEnabled" to outroBumperEnabled,
        "showSourceCredit" to showSourceCredit,
        "photoFitMode" to photoFitMode,
        "photoZoom" to photoZoom.coerceIn(1.0, 2.0),
        "photoPanX" to photoPanX.coerceIn(-1.0, 1.0),
        "photoPanY" to photoPanY.coerceIn(-1.0, 1.0),
        "vignetteStrength" to vignetteStrength.coerceIn(0.0, 0.9),
        "voiceChangerPreset" to voiceChangerPreset,
        "activeLayoutId" to activeLayoutId.take(64)
    )
}

data class BrandKitDefaults(
    val channelHandle: String = "@NewsReelTamil",
    val logoFileName: String = "",
    val defaultTemplate: String = NewsTemplate.BREAKING_RED_BANNER.name,
    val defaultAccentColor: String = CaptionAccentColor.AMBER_GOLD.name,
    val defaultBadgeText: String = "BREAKING",
    val defaultMusicTrack: String = MusicTrack.BREAKING_PULSE.name,
    val watermarkEnabled: Boolean = true,
    val autoApplyToNewShorts: Boolean = true
) {
    val templateEnum: NewsTemplate get() = NewsTemplate.safeValueOf(defaultTemplate)
    val accentEnum: CaptionAccentColor get() = CaptionAccentColor.safeValueOf(defaultAccentColor)
    val musicEnum: MusicTrack get() = MusicTrack.safeValueOf(defaultMusicTrack)
}

@Keep
@IgnoreExtraProperties
data class CaptionSegment(
    val startMs: Long = 0L,
    val endMs: Long = 3000L,
    val text: String = "",
    val accentWord: String = "",
    val speaker: String = "",
    val speakerColorHex: Long = 0L
)

@Keep
@IgnoreExtraProperties
data class ShortProject(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val sourceHeadline: String = "",
    val sourceUrl: String = "",
    val sourceName: String = "",
    val sourceAuthor: String = "",
    val sourcePublishedLabel: String = "",
    val sourceImageUrl: String = "",
    val sourceImageCredit: String = "",
    val videoFormatMode: String = "SHORT",
    val language: String = NewsLanguage.BILINGUAL.name,
    val category: String = "Breaking",
    val hook: String = "",
    val scriptBody: String = "",
    val cta: String = "",
    val youtubeTitle: String = "",
    val youtubeDescription: String = "",
    val hashtags: List<String> = emptyList(),
    val backgroundPreset: String = BackgroundPreset.BREAKING.name,
    val captions: List<CaptionSegment> = emptyList(),
    val editConfig: VideoEditConfig = VideoEditConfig(),
    val voiceProfileId: String = "",
    val localVoiceoverReady: Boolean = false,
    val audioFileName: String = "",
    val audioDurationMs: Long = 30000L,
    val thumbnailHook: String = "",
    val status: String = ShortStatus.SCRIPT_READY.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val languageEnum: NewsLanguage get() = NewsLanguage.safeValueOf(language)
    val presetEnum: BackgroundPreset get() = BackgroundPreset.safeValueOf(backgroundPreset)
    val statusEnum: ShortStatus get() = ShortStatus.safeValueOf(status)
    val fullNarrationScript: String
        get() = listOf(hook, scriptBody, cta).filter { it.isNotBlank() }.joinToString("\n\n")
    val isFullVideo: Boolean
        get() = videoFormatMode == "FULL"
    val isNewsline: Boolean
        get() = videoFormatMode == "NEWSLINE"
    val isWidescreenVideo: Boolean
        get() = isFullVideo || isNewsline
    val wordCount: Int
        get() = fullNarrationScript.split(Regex("\\s+")).count { it.isNotBlank() }
    val estimatedMinutesLabel: String
        get() {
            val sec = (audioDurationMs / 1000L).coerceAtLeast(1L)
            val m = sec / 60L
            val s = sec % 60L
            return if (m > 0L) "${m}m ${s}s" else "${s}s"
        }
}

@Keep
@IgnoreExtraProperties
data class VoiceProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val provider: String = VoiceProvider.ELEVENLABS.name,
    val preferredLanguage: String = NewsLanguage.BILINGUAL.name,
    val elevenLabsVoiceId: String = "",
    val sampleFileName: String = "",
    val sampleLocalUri: String = "",
    val errorNote: String = "",
    val stability: Double = 0.5,
    val similarityBoost: Double = 0.78,
    val sampleDurationMs: Long = 0L,
    val status: String = VoiceStatus.PENDING.name,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val providerEnum: VoiceProvider get() = VoiceProvider.safeValueOf(provider)
    val statusEnum: VoiceStatus get() = VoiceStatus.safeValueOf(status)
    val languageEnum: NewsLanguage get() = NewsLanguage.safeValueOf(preferredLanguage)
}

@Keep
@IgnoreExtraProperties
data class ExportRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val shortId: String = "",
    val formatKey: String = YouTubeFormat.SHORTS_9_16.name,
    val width: Long = 1080L,
    val height: Long = 1920L,
    val durationMs: Long = 0L,
    val fileName: String = "",
    val srtFileName: String = "",
    val vttFileName: String = "",
    val mediaStoreUri: String = "",
    val fileSizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val formatEnum: YouTubeFormat get() = YouTubeFormat.safeValueOf(formatKey)
}

data class NewsArticle(
    val id: String,
    val title: String,
    val summary: String,
    val link: String,
    val source: String,
    val language: NewsLanguage,
    val category: String,
    val publishedLabel: String,
    val author: String = "",
    val imageUrl: String = "",
    val imageCredit: String = ""
)

data class GeneratedShortScript(
    val title: String,
    val hook: String,
    val scriptBody: String,
    val cta: String,
    val youtubeTitle: String,
    val youtubeDescription: String,
    val hashtags: List<String>,
    val thumbnailHook: String,
    val suggestedPreset: BackgroundPreset,
    val estimatedDurationMs: Long,
    val captions: List<CaptionSegment>,
    val viewerQuestion: String = "",
    val viewerOptionA: String = "YES",
    val viewerOptionB: String = "NO"
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
