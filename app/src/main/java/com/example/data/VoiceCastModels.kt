package com.example.data

import java.util.Locale

enum class VoiceProviderEngine(val displayName: String, val badge: String) {
    CUSTOM_CLONE_SERVER("My Cloned Voice Server", "CLONE"),
    SARVAM_BULBUL("Sarvam AI Bulbul v4-flash", "SARVAM"),
    GEMINI_AUDIO("Gemini Expressive TTS", "GEMINI"),
    ON_DEVICE_NEURAL("On-Device Neural TTS", "DEVICE")
}

enum class VoiceGender(val label: String) {
    MALE("Male"),
    FEMALE("Female")
}

enum class VoiceAgeFeel(val label: String) {
    YOUNG("Young"),
    ADULT("Mid-Age"),
    MATURE("Mature")
}

enum class VoiceEnergy(val label: String) {
    ENERGETIC("Energetic"),
    WARM("Warm"),
    CALM("Calm"),
    BRISK("Brisk"),
    DEEP("Deep")
}

data class NeuralVoiceOption(
    val id: String,
    val displayName: String,
    val gender: VoiceGender,
    val ageFeel: VoiceAgeFeel,
    val energy: VoiceEnergy,
    val toneTag: String,
    val bestFor: String,
    val supportsTamil: Boolean,
    val supportsTanglish: Boolean,
    val geminiVoiceName: String,
    val devicePitch: Float,
    val deviceRate: Float,
    val previewSampleEn: String,
    val previewSampleTa: String,
    val directorProfile: String = "Natural warm human broadcast speaker with expressive cadence and realistic breathing.",
    val sarvamSpeakerId: String = "abhilash"
)

data class DialogueLine(
    val index: Int,
    val speaker: String,
    val normalizedSpeakerKey: String,
    val rawText: String,
    val processedText: String,
    val ssmlText: String,
    val emotionCue: SpeechEmotionCue,
    val pauseAfterMs: Int,
    val appliedRules: List<String> = emptyList()
)

data class CharacterCastAssignment(
    val speakerName: String,
    val normalizedKey: String,
    val colorHex: Long,
    val assignedVoice: NeuralVoiceOption,
    val reason: String,
    val primaryEmotion: SpeechEmotionCue,
    val speakingRate: Float = 1.05f,
    val lineCount: Int = 1
)

data class ScriptVoiceAnalysis(
    val languageMix: ScriptLanguageMix,
    val isMultiSpeaker: Boolean,
    val lines: List<DialogueLine>,
    val singleNarratorVoice: NeuralVoiceOption,
    val singleNarratorReason: String,
    val characterCast: List<CharacterCastAssignment>,
    val normalizedPreviewCount: Int
)

data class WordTiming(
    val word: String,
    val speaker: String,
    val startMs: Long,
    val endMs: Long
)

data class SyncedLineTiming(
    val lineIndex: Int,
    val speaker: String,
    val speakerColorHex: Long,
    val voiceName: String,
    val text: String,
    val emotionLabel: String,
    val startMs: Long,
    val endMs: Long
)

data class StitchedAudioResult(
    val masterWavPath: String,
    val masterFileName: String,
    val totalDurationMs: Long,
    val lineTimings: List<SyncedLineTiming>,
    val wordTimings: List<WordTiming>,
    val srtContent: String,
    val jsonContent: String,
    val usedProviderSummary: String,
    val captionSegments: List<CaptionSegment>
)

/**
 * Curated bilingual Tamil / Tanglish / Indian-English voice pool mapped across
 * Gemini Expressive TTS (keyless), optional self-hosted voice clone server,
 * and on-device tuned fallback.
 */
object NeuralVoiceCatalog {

    val SPEAKER_PALETTE_HEX = listOf(
        0xFFFFB020L, // Amber Gold (Master / Narrator)
        0xFF00C2D1L, // Cyan (Buyer 1 / Co-host)
        0xFFFF5E7EL, // Coral Pink (Buyer 2 / Guest)
        0xFF34D399L, // Mint Green (Customer 3)
        0xFFA78BFAL, // Soft Violet (Speaker 5)
        0xFF60A5FAL  // Sky Blue (Speaker 6)
    )

    val voices: List<NeuralVoiceOption> = listOf(
        NeuralVoiceOption(
            id = "karthik_anchor",
            displayName = "Karthik (Tamil Anchor)",
            gender = VoiceGender.MALE,
            ageFeel = VoiceAgeFeel.ADULT,
            energy = VoiceEnergy.ENERGETIC,
            toneTag = "Sports / Breaking",
            bestFor = "Breaking news, IPL & fast Tamil Shorts",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Fenrir",
            devicePitch = 0.96f,
            deviceRate = 1.08f,
            previewSampleEn = "Breaking update from Chennai! Here is the big IPL story you need right now.",
            previewSampleTa = "வணக்கம் சென்னை! இன்றைய முக்கிய விளையாட்டு செய்தி இதுதான்!",
            directorProfile = "Energetic South Indian male TV sports and breaking-news anchor in his early 30s. Natural warm Chennai resonance, crisp diction, dynamic emphasis on key words.",
            sarvamSpeakerId = "karthik"
        ),
        NeuralVoiceOption(
            id = "ananya_news",
            displayName = "Ananya (News Desk)",
            gender = VoiceGender.FEMALE,
            ageFeel = VoiceAgeFeel.ADULT,
            energy = VoiceEnergy.ENERGETIC,
            toneTag = "Bright Anchor",
            bestFor = "Breaking headlines, Tamil & English bulletins",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Kore",
            devicePitch = 1.07f,
            deviceRate = 1.05f,
            previewSampleEn = "Good evening! Top five headlines from Tamil Nadu in the next sixty seconds.",
            previewSampleTa = "வணக்கம்! இன்றைய டாப் முக்கிய செய்திகளை வேகமாக பார்ப்போம்!",
            directorProfile = "Confident, articulate South Indian female prime-time news anchor. Warm, clear, polished human intonation with natural micro-pauses between phrases.",
            sarvamSpeakerId = "anushka"
        ),
        NeuralVoiceOption(
            id = "master_karun",
            displayName = "Senthil (Warm Master)",
            gender = VoiceGender.MALE,
            ageFeel = VoiceAgeFeel.MATURE,
            energy = VoiceEnergy.WARM,
            toneTag = "Host / Tea Master",
            bestFor = "Tea-shop master, elder host, mature storyteller",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Charon",
            devicePitch = 0.85f,
            deviceRate = 0.98f,
            previewSampleEn = "Vanakkam bhai! One special tea and two black coffees coming right up.",
            previewSampleTa = "வாங்க பாய்! ஒரு ஸ்பெஷல் டீ, ரெண்டு பிளாக் காபி உடனே போட்டுடலாம்!",
            directorProfile = "Friendly, seasoned South Indian male host in his late 40s with a warm smile in his voice. Natural everyday conversational rhythm like a beloved local narrator."
        ),
        NeuralVoiceOption(
            id = "arjun_brisk",
            displayName = "Arjun (Brisk Youth)",
            gender = VoiceGender.MALE,
            ageFeel = VoiceAgeFeel.YOUNG,
            energy = VoiceEnergy.BRISK,
            toneTag = "Youth / Buyer",
            bestFor = "Skit buyers, fast banter & tech Shorts",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Puck",
            devicePitch = 1.04f,
            deviceRate = 1.12f,
            previewSampleEn = "Master, one boost without sugar! Hurry up, match is starting in five minutes!",
            previewSampleTa = "மாஸ்டர், சுகர் இல்லாம ஒரு பூஸ்ட் போடுங்க! மேட்ச் ஸ்டார்ட் ஆகிடுச்சு!",
            directorProfile = "Lively, relatable 24-year-old Chennai college grad / YouTuber. Quick, expressive, natural human timing without sounding rushed or robotic."
        ),
        NeuralVoiceOption(
            id = "divya_friendly",
            displayName = "Divya (Warm Explainer)",
            gender = VoiceGender.FEMALE,
            ageFeel = VoiceAgeFeel.YOUNG,
            energy = VoiceEnergy.WARM,
            toneTag = "Tech / Finance",
            bestFor = "Explainers, finance tips & lively buyer roles",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Sulafat",
            devicePitch = 1.12f,
            deviceRate = 1.03f,
            previewSampleEn = "Here is the simple math behind why this savings rule works so well in India.",
            previewSampleTa = "இந்த சிம்பிள் ஃபார்முலா உங்க பணத்தை எப்படி சேமிக்க உதவுதுன்னு பாருங்க.",
            directorProfile = "Warm, engaging Indian female explainer host speaking directly to a friend. Genuine emotional inflection, gentle breath pauses, crisp natural pronunciation."
        ),
        NeuralVoiceOption(
            id = "vidya_calm",
            displayName = "Vidya (Storyteller)",
            gender = VoiceGender.FEMALE,
            ageFeel = VoiceAgeFeel.MATURE,
            energy = VoiceEnergy.CALM,
            toneTag = "Calm / Inspiration",
            bestFor = "Human-interest stories, calm documentaries & polite roles",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Aoede",
            devicePitch = 1.01f,
            deviceRate = 0.94f,
            previewSampleEn = "Sometimes a quiet moment teaches us more than a hundred loud headlines.",
            previewSampleTa = "சில நேரங்களில் அமைதியான கதைகள் நமக்கு பெரிய பாடத்தை சொல்லிக் கொடுக்கும்.",
            directorProfile = "Soft, empathetic South Indian female storyteller. Gentle warmth, thoughtful human pacing, authentic emotional pauses."
        ),
        NeuralVoiceOption(
            id = "hitesh_deep",
            displayName = "Vikram (Deep Narrator)",
            gender = VoiceGender.MALE,
            ageFeel = VoiceAgeFeel.ADULT,
            energy = VoiceEnergy.DEEP,
            toneTag = "Finance / Deep",
            bestFor = "Deep storytelling, documentary & market analysis",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Orus",
            devicePitch = 0.88f,
            deviceRate = 0.96f,
            previewSampleEn = "Behind every market shift lies a clear story about people and trust.",
            previewSampleTa = "ஒவ்வொரு பொருளாதார மாற்றத்திற்குப் பின்னும் ஒரு தெளிவான காரணம் இருக்கிறது.",
            directorProfile = "Deep, trustworthy Indian male documentary narrator. Rich chest voice, measured human cadence, natural warmth and authority."
        ),
        NeuralVoiceOption(
            id = "ravi_doc_in",
            displayName = "Ravi (Indian Journalist)",
            gender = VoiceGender.MALE,
            ageFeel = VoiceAgeFeel.ADULT,
            energy = VoiceEnergy.CALM,
            toneTag = "Newsline / Analysis",
            bestFor = "4-to-6 min Newsline bulletins & explainer essays",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Rasalgethi",
            devicePitch = 0.94f,
            deviceRate = 0.99f,
            previewSampleEn = "Let us break down what actually happened today in Tamil Nadu and why it matters to you.",
            previewSampleTa = "இன்று தமிழ்நாட்டில் நடந்த முக்கிய நிகழ்வை எளிமையாகவும் தெளிவாகவும் பார்ப்போம்.",
            directorProfile = "Experienced Indian broadcast journalist speaking calmly and clearly with authentic South Indian English and native Tamil cadence."
        ),
        NeuralVoiceOption(
            id = "meera_bright_in",
            displayName = "Meera (Lifestyle Host)",
            gender = VoiceGender.FEMALE,
            ageFeel = VoiceAgeFeel.YOUNG,
            energy = VoiceEnergy.ENERGETIC,
            toneTag = "Bright / Reels",
            bestFor = "Cinema updates, trending viral stories & upbeat Reels",
            supportsTamil = true,
            supportsTanglish = true,
            geminiVoiceName = "Leda",
            devicePitch = 1.09f,
            deviceRate = 1.06f,
            previewSampleEn = "Wait till you hear the latest buzz coming straight out of Kollywood today!",
            previewSampleTa = "இன்றைய கோலிவுட் ஹாட் அப்டேட் கேட்டா நீங்க நிஜமாவே ஷாக் ஆகிடுவீங்க!",
            directorProfile = "Youthful, cheerful South Indian female creator with natural smiling energy, lively conversational pacing, and authentic Tamil/Tanglish delivery."
        )
    )

    val sampleTeaShopTanglishSkit: String = """
        Master: Vanakkam bhai! Token vanguga, unakku enna venum?
        Buyer 1: Master, one SP tea, konjam strong-ah podunga!
        Buyer 2: Enakku 2 BC, boost without sugar kudunga master!
        Master: No tea master-nu yaravadhu sollalaama? Fresh vada irukku!
        Buyer 1: Super master! Rendu samosa parcel, total evlo aachu?
        Master: Total ₹120 bhai! UPI pannunga, next token ready!
        Buyer 2: Semma speed master! Daily morning ingadhan namma news adda!
    """.trimIndent()
}

/**
 * Parses skit or narration scripts line-by-line by speaker tag (e.g. "Master:", "Buyer 1:").
 * If no speaker tags are detected, treats lines as single-narrator broadcast segments.
 */
object SpeakerScriptParser {

    private val SPEAKER_TAG_REGEX = Regex(
        "^\\s*([A-Za-z\\u0B80-\\u0BFF][A-Za-z0-9\\u0B80-\\u0BFF ._-]{0,22})\\s*:\\s*(.+)$"
    )

    private val IGNORED_PREFIX_TAGS = setOf(
        "http", "https", "source", "note", "url", "credit", "chapter", "title", "tags"
    )

    fun parseScript(
        rawScript: String,
        category: String = "Breaking",
        defaultPauseMs: Int = 300
    ): Pair<Boolean, List<DialogueLine>> {
        val rawLines = rawScript
            .replace("\r\n", "\n")
            .split("\n")
            .map { it.trim() }
            .filter { it.isNotBlank() }

        if (rawLines.isEmpty()) return false to emptyList()

        val detectedTags = rawLines.mapNotNull { line ->
            val match = SPEAKER_TAG_REGEX.find(line) ?: return@mapNotNull null
            val candidate = match.groupValues[1].trim()
            if (candidate.lowercase(Locale.US) in IGNORED_PREFIX_TAGS) null else candidate
        }
        val isMultiSpeaker = detectedTags.distinctBy { it.lowercase(Locale.US) }.size >= 2

        val overallMix = TanglishPreprocessor.detectLanguageMix(rawScript)
        var currentSpeaker = "Narrator"
        val parsed = mutableListOf<DialogueLine>()

        rawLines.forEachIndexed { idx, line ->
            val match = SPEAKER_TAG_REGEX.find(line)
            val speakerLabel: String
            val spokenRaw: String

            if (isMultiSpeaker && match != null) {
                val cand = match.groupValues[1].trim()
                if (cand.lowercase(Locale.US) !in IGNORED_PREFIX_TAGS) {
                    speakerLabel = cand
                    currentSpeaker = cand
                    spokenRaw = match.groupValues[2].trim()
                } else {
                    speakerLabel = currentSpeaker
                    spokenRaw = line
                }
            } else {
                speakerLabel = if (isMultiSpeaker) currentSpeaker else "Narrator"
                spokenRaw = line
            }

            if (spokenRaw.isNotBlank()) {
                val processed = TanglishPreprocessor.preprocessForSpeech(
                    rawText = spokenRaw,
                    languageMix = overallMix,
                    category = category,
                    isSkitDialogue = isMultiSpeaker
                )
                val turnPause = if (isMultiSpeaker) {
                    processed.emotionCue.pauseAfterMs.coerceIn(200, 450)
                } else {
                    defaultPauseMs.coerceIn(200, 500)
                }
                parsed.add(
                    DialogueLine(
                        index = parsed.size,
                        speaker = speakerLabel,
                        normalizedSpeakerKey = speakerLabel.lowercase(Locale.US).replace(Regex("\\s+"), "_"),
                        rawText = spokenRaw,
                        processedText = processed.normalizedText,
                        ssmlText = processed.ssmlFriendlyText,
                        emotionCue = processed.emotionCue,
                        pauseAfterMs = turnPause,
                        appliedRules = processed.appliedRules
                    )
                )
            }
        }

        return isMultiSpeaker to parsed
    }
}

/**
 * Smart Auto-Voice Router & Multi-Character Casting engine.
 * Never repeats consecutive voices; varies gender, age feel, pitch, and energy across speakers.
 */
object AutoVoiceRouter {

    fun analyzeScript(
        scriptText: String,
        category: String = "Breaking",
        overridesBySpeaker: Map<String, NeuralVoiceOption> = emptyMap(),
        singleOverride: NeuralVoiceOption? = null,
        defaultPauseMs: Int = 300
    ): ScriptVoiceAnalysis {
        val mix = TanglishPreprocessor.detectLanguageMix(scriptText)
        val (isMulti, lines) = SpeakerScriptParser.parseScript(
            rawScript = scriptText,
            category = category,
            defaultPauseMs = defaultPauseMs
        )

        val (autoSingle, singleReason) = autoSelectSingleVoice(scriptText, category, mix, isMulti)
        val resolvedSingle = singleOverride ?: autoSingle

        val cast = if (isMulti) {
            autoCastCharacters(lines, category, mix, overridesBySpeaker)
        } else {
            val lineEmotion = lines.firstOrNull()?.emotionCue ?: SpeechEmotionCue.WARM_EXPLAINER
            listOf(
                CharacterCastAssignment(
                    speakerName = "Narrator",
                    normalizedKey = "narrator",
                    colorHex = NeuralVoiceCatalog.SPEAKER_PALETTE_HEX[0],
                    assignedVoice = resolvedSingle,
                    reason = if (singleOverride != null) {
                        "Manual override: ${singleOverride.displayName}"
                    } else singleReason,
                    primaryEmotion = lineEmotion,
                    speakingRate = if (mix == ScriptLanguageMix.TANGLISH) 1.06f else 1.04f,
                    lineCount = lines.size.coerceAtLeast(1)
                )
            )
        }

        val ruleCount = lines.sumOf { it.appliedRules.size }
        return ScriptVoiceAnalysis(
            languageMix = mix,
            isMultiSpeaker = isMulti,
            lines = lines,
            singleNarratorVoice = resolvedSingle,
            singleNarratorReason = if (singleOverride != null) {
                "Manual override: ${singleOverride.displayName}"
            } else singleReason,
            characterCast = cast,
            normalizedPreviewCount = ruleCount
        )
    }

    fun autoSelectSingleVoice(
        scriptText: String,
        category: String,
        mix: ScriptLanguageMix,
        isSkit: Boolean
    ): Pair<NeuralVoiceOption, String> {
        val cat = category.lowercase(Locale.US)
        val lower = scriptText.lowercase(Locale.US)
        val langLabel = when (mix) {
            ScriptLanguageMix.TAMIL -> "Tamil"
            ScriptLanguageMix.TANGLISH -> "Tanglish"
            ScriptLanguageMix.ENGLISH -> "Indian English"
        }

        return when {
            isSkit || "comedy" in cat || "skit" in cat || "tea" in lower -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "master_karun" }
                v to "Auto-picked: Warm $langLabel Male — lively casual skit feel"
            }
            "sport" in cat || "ipl" in lower || "cricket" in lower || "break" in cat -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "karthik_anchor" }
                v to "Auto-picked: Energetic $langLabel Male — matches Sports/Breaking tone"
            }
            "newsline" in cat || "digest" in cat -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "ananya_news" }
                v to "Auto-picked: Clear $langLabel Female Anchor — built for newsroom bulletins"
            }
            "tech" in cat || "finance" in cat || "business" in cat || "explain" in cat -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "divya_friendly" }
                v to "Auto-picked: Warm $langLabel Explainer — trusted Tech/Finance pace"
            }
            "story" in cat || "inspir" in cat || "cinema" in cat -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "vidya_calm" }
                v to "Auto-picked: Calm $langLabel Storyteller — natural empathetic pauses"
            }
            else -> {
                val v = NeuralVoiceCatalog.voices.first { it.id == "karthik_anchor" }
                v to "Auto-picked: Clear $langLabel Broadcast Anchor — balanced pacing"
            }
        }
    }

    fun autoCastCharacters(
        lines: List<DialogueLine>,
        category: String,
        mix: ScriptLanguageMix,
        overridesBySpeaker: Map<String, NeuralVoiceOption> = emptyMap()
    ): List<CharacterCastAssignment> {
        val speakerOrder = mutableListOf<String>()
        val linesByKey = mutableMapOf<String, MutableList<DialogueLine>>()
        lines.forEach { line ->
            if (line.normalizedSpeakerKey !in linesByKey) {
                speakerOrder.add(line.normalizedSpeakerKey)
                linesByKey[line.normalizedSpeakerKey] = mutableListOf()
            }
            linesByKey[line.normalizedSpeakerKey]?.add(line)
        }

        val usedVoiceIds = mutableSetOf<String>()
        var lastAssignedVoiceId: String? = null
        var lastGender: VoiceGender? = null
        val assignments = mutableListOf<CharacterCastAssignment>()

        speakerOrder.forEachIndexed { idx, key ->
            val spLines = linesByKey[key].orEmpty()
            val displayName = spLines.firstOrNull()?.speaker ?: key
            val lowerName = displayName.lowercase(Locale.US)
            val colorHex = NeuralVoiceCatalog.SPEAKER_PALETTE_HEX[idx % NeuralVoiceCatalog.SPEAKER_PALETTE_HEX.size]
            val primaryEmotion = spLines.firstOrNull()?.emotionCue ?: SpeechEmotionCue.BANTER_BRISK

            val manualOverride = overridesBySpeaker[key]
            val chosenPair: Pair<NeuralVoiceOption, String> = if (manualOverride != null) {
                manualOverride to "Manual cast: ${manualOverride.gender.label} ${manualOverride.energy.label.lowercase(Locale.US)}"
            } else {
                pickDistinctVoiceForRole(
                    lowerName = lowerName,
                    mix = mix,
                    usedVoiceIds = usedVoiceIds,
                    lastVoiceId = lastAssignedVoiceId,
                    lastGender = lastGender
                )
            }

            val voice = chosenPair.first
            usedVoiceIds.add(voice.id)
            lastAssignedVoiceId = voice.id
            lastGender = voice.gender

            assignments.add(
                CharacterCastAssignment(
                    speakerName = displayName,
                    normalizedKey = key,
                    colorHex = colorHex,
                    assignedVoice = voice,
                    reason = chosenPair.second,
                    primaryEmotion = primaryEmotion,
                    speakingRate = if (lowerName.contains("master") || lowerName.contains("host")) 1.02f else 1.09f,
                    lineCount = spLines.size
                )
            )
        }

        return assignments
    }

    private fun pickDistinctVoiceForRole(
        lowerName: String,
        mix: ScriptLanguageMix,
        usedVoiceIds: Set<String>,
        lastVoiceId: String?,
        lastGender: VoiceGender?
    ): Pair<NeuralVoiceOption, String> {
        val pool = NeuralVoiceCatalog.voices
        val langTag = if (mix == ScriptLanguageMix.ENGLISH) "Indian English" else "Tamil"

        // Role-specific casting preference first
        val preferred = when {
            "master" in lowerName || "anna" in lowerName || "shop" in lowerName || "host" in lowerName || "uncle" in lowerName ->
                pool.first { it.id == "master_karun" } to "Warm mature $langTag male (host tone)"
            "anchor" in lowerName || "news" in lowerName ->
                pool.first { it.id == "ananya_news" } to "Crisp $langTag female anchor"
            "buyer 1" in lowerName || "customer 1" in lowerName || "speaker 1" in lowerName ->
                pool.first { it.id == "arjun_brisk" } to "Brisk younger $langTag male (banter energy)"
            "buyer 2" in lowerName || "customer 2" in lowerName || "speaker 2" in lowerName ->
                pool.first { it.id == "divya_friendly" } to "Expressive $langTag female (distinct contrast)"
            "buyer 3" in lowerName || "customer 3" in lowerName || "speaker 3" in lowerName ->
                pool.first { it.id == "karthik_anchor" } to "Energetic $langTag male (quick reply)"
            "akka" in lowerName || "amma" in lowerName || "aunty" in lowerName ->
                pool.first { it.id == "vidya_calm" } to "Mature warm $langTag female (polite tone)"
            else -> null
        }

        if (preferred != null && preferred.first.id !in usedVoiceIds && preferred.first.id != lastVoiceId) {
            return preferred
        }

        // Rotate pool: prefer unused voice & opposite gender from previous speaker
        val unused = pool.filter { it.id !in usedVoiceIds && it.id != lastVoiceId }
        val candidate = unused.firstOrNull { lastGender != null && it.gender != lastGender }
            ?: unused.firstOrNull()
            ?: pool.firstOrNull { it.id != lastVoiceId }
            ?: pool.first()

        val reason = "${candidate.energy.label} ${candidate.ageFeel.label.lowercase(Locale.US)} $langTag ${candidate.gender.label.lowercase(Locale.US)} (rotated distinct voice)"
        return candidate to reason
    }
}
