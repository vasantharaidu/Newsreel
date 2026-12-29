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

private const val TAG = "ResearchScriptAi"
private const val PRIMARY_TIMEOUT_MS = 50_000L
private const val FALLBACK_TIMEOUT_MS = 65_000L

data class BilingualTwinGenerated(
    val tamilScript: GeneratedShortScript,
    val tamilEightPart: StructuredEightPartScript,
    val englishScript: GeneratedShortScript,
    val englishEightPart: StructuredEightPartScript
)

data class ProScriptGenerationResult(
    val generated: GeneratedShortScript,
    val eightPart: StructuredEightPartScript
)

class ResearchAndScriptAiEngine {

    private val researchSchema = Schema.obj(
        properties = mapOf(
            "topic" to Schema.string(),
            "whatHappened" to Schema.string(),
            "whereHappened" to Schema.string(),
            "whenHappened" to Schema.string(),
            "whoInvolved" to Schema.string(),
            "whyHappened" to Schema.string(),
            "howItHappened" to Schema.string(),
            "background" to Schema.string(),
            "consequences" to Schema.string(),
            "whatHappensNext" to Schema.string(),
            "verifiedFacts" to Schema.array(items = Schema.string()),
            "disputedClaims" to Schema.array(items = Schema.string()),
            "unknownInfo" to Schema.array(items = Schema.string())
        )
    )

    private val structuredScriptSchema = Schema.obj(
        properties = mapOf(
            "title" to Schema.string(),
            "openingHook" to Schema.string(description = "A. Opening Hook (first 5-15s curiosity question or surprising verified fact, NO misleading clickbait)"),
            "introduction" to Schema.string(description = "B. Introduction: people, place, situation, why it matters"),
            "whatHappened" to Schema.string(description = "C. What Happened: chronological verified details"),
            "whyItHappened" to Schema.string(description = "D. Why Did It Happen: causes, historical/policy background, separating facts vs analysis"),
            "howItHappened" to Schema.string(description = "E. How Did It Happen: sequence of events with simple comparisons"),
            "deepExplanation" to Schema.string(description = "F. Deep Explanation: hidden context, different perspectives, ordinary people impact"),
            "whatHappensNext" to Schema.string(description = "G. What Happens Next: confirmed vs uncertain watchpoints"),
            "conclusion" to Schema.string(description = "H. Conclusion: key takeaway, thought-provoking question, natural subscribe invite"),
            "youtubeTitle" to Schema.string(),
            "youtubeDescription" to Schema.string(),
            "hashtags" to Schema.array(items = Schema.string()),
            "thumbnailHook" to Schema.string(),
            "suggestedPreset" to Schema.enumeration(listOf("BREAKING", "TECH", "STUDIO", "SPORTS", "CINEMA", "BUSINESS")),
            "viewerQuestion" to Schema.string(),
            "viewerOptionA" to Schema.string(),
            "viewerOptionB" to Schema.string(),
            "estimatedDurationMs" to Schema.integer(),
            "captions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(),
                        "endMs" to Schema.integer(),
                        "text" to Schema.string(),
                        "accentWord" to Schema.string()
                    )
                )
            )
        )
    )

    private val storyboardSchema = Schema.obj(
        properties = mapOf(
            "scenes" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "sceneNumber" to Schema.integer(),
                        "narrationText" to Schema.string(),
                        "durationMs" to Schema.integer(),
                        "visualType" to Schema.enumeration(
                            listOf("PHOTO", "SLIDE", "ANIMATION_2D", "GLOBE_MAP_3D", "BAR_CHART", "TIMELINE", "INFOGRAPHIC", "AI_ILLUSTRATION")
                        ),
                        "imagePosition" to Schema.enumeration(
                            listOf("FULL_SCREEN", "TOP", "CENTER", "SPLIT_SCREEN", "IMAGE_WITH_EXPLANATION", "PICTURE_IN_PICTURE")
                        ),
                        "visualPromptOrQuery" to Schema.string(description = "Clean English photo search phrase or slide visual summary"),
                        "cameraMotion" to Schema.enumeration(listOf("KEN_BURNS_ZOOM", "PAN_DRIFT", "PULSE_BEATS", "STATIC_CLEAN")),
                        "transition" to Schema.enumeration(listOf("CROSSFADE", "SLIDE", "WHIP", "FLASH", "GLITCH")),
                        "musicSfxCue" to Schema.string(),
                        "isAiReconstruction" to Schema.boolean(),
                        "slideTitle" to Schema.string(),
                        "slideType" to Schema.enumeration(listOf("NEWS", "COMPARISON", "BAR_CHART", "TIMELINE", "MAP_PIN", "STEP_BY_STEP", "KEY_POINTS")),
                        "slidePoints" to Schema.array(items = Schema.string())
                    )
                )
            )
        )
    )

    private val auditSchema = Schema.obj(
        properties = mapOf(
            "suggestions" to Schema.array(items = Schema.string()),
            "trimRecommendation" to Schema.string(),
            "pacingNote" to Schema.string(),
            "subtitleFixes" to Schema.string(),
            "audioImprovement" to Schema.string(),
            "copyrightConcern" to Schema.string()
        )
    )

    private fun buildModel(modelName: String, schema: Schema, level: ThinkingLevel, systemText: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = schema
                maxOutputTokens = 16384
                thinkingConfig = thinkingConfig { thinkingLevel = level }
            },
            systemInstruction = content { text(systemText) }
        )

    private suspend fun <T> runWithModels(
        schema: Schema,
        systemText: String,
        block: suspend (GenerativeModel) -> T
    ): T {
        val primary = buildModel("gemini-4-hydrogen", schema, ThinkingLevel.LOW, systemText)
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                (e is ServerException && e.message.orEmpty().lowercase().let {
                    "app check" !in it && !Regex("\\b(?:400|401|403)\\b").containsMatchIn(it)
                })
            if (!isTransient) throw e
            Log.w(TAG, "Transient error on primary model; falling back", e)
        }
        val fallback = buildModel("gemini-3.5-flash-lite", schema, ThinkingLevel.MINIMAL, systemText)
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun researchMultipleSources(
        topic: String,
        sources: List<NewsArticle>,
        outputLanguage: NewsLanguage
    ): Result<ResearchBrief> {
        if (sources.isEmpty() && topic.isBlank()) {
            return Result.failure(IllegalArgumentException("Select at least one news source or enter a topic."))
        }
        return try {
            val sourceText = sources.mapIndexed { idx, a ->
                "SOURCE ${idx + 1}: ${a.source} | Date: ${a.publishedLabel} | URL: ${a.link}\nHeadline: ${a.title}\nContent: ${a.summary}"
            }.joinToString("\n\n")

            val langNote = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Write clear analytical answers in natural Tamil (தமிழ்) while keeping source names/numbers exact."
                NewsLanguage.ENGLISH -> "Write clear analytical answers in crisp English."
                NewsLanguage.BILINGUAL -> "Write clear analytical answers in Tamil with exact English terms where helpful."
            }

            val prompt = """
                Analyze ONLY the provided sources and topic below.
                NEVER invent facts, quotes, dates, names, or statistics. If a question is not answered in the supplied sources, clearly mark it as "Not specified in supplied sources" and list it inside unknownInfo.
                Separate confirmed verifiedFacts from disputedClaims and unknownInfo.
                $langNote

                Topic: ${topic.ifBlank { sources.firstOrNull()?.title.orEmpty() }}

                SUPPLIED SOURCES:
                $sourceText
            """.trimIndent()

            val jsonStr = runWithModels(
                schema = researchSchema,
                systemText = "You are a strict investigative fact-checker. Separate verified facts, disputed claims, and unknown gaps honestly. Never fabricate any claim or statistic."
            ) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
            val json = JSONObject(jsonStr)
            Result.success(
                ResearchBrief(
                    topic = json.optString("topic", topic.ifBlank { sources.firstOrNull()?.title.orEmpty() }),
                    whatHappened = json.optString("whatHappened"),
                    whereHappened = json.optString("whereHappened"),
                    whenHappened = json.optString("whenHappened"),
                    whoInvolved = json.optString("whoInvolved"),
                    whyHappened = json.optString("whyHappened"),
                    howItHappened = json.optString("howItHappened"),
                    background = json.optString("background"),
                    consequences = json.optString("consequences"),
                    whatHappensNext = json.optString("whatHappensNext"),
                    verifiedFacts = json.optJSONArray("verifiedFacts").toList(),
                    disputedClaims = json.optJSONArray("disputedClaims").toList(),
                    unknownInfo = json.optJSONArray("unknownInfo").toList(),
                    sources = sources.map {
                        ResearchSourceItem(
                            title = it.title,
                            url = it.link,
                            publisher = it.source,
                            publishedLabel = it.publishedLabel,
                            snippet = it.summary.take(240)
                        )
                    }
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "researchMultipleSources failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Fact research failed."))
        }
    }

    suspend fun generateStructuredEightPartScript(
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        outputLanguage: NewsLanguage,
        presentationStyle: PresentationStyle,
        customStyle: CustomPresentationStyle?,
        tamilRegister: TamilRegister,
        targetSeconds: Int,
        formatMode: VideoFormatMode,
        researchBrief: ResearchBrief? = null
    ): Result<ProScriptGenerationResult> {
        return try {
            val safeSeconds = when (formatMode) {
                VideoFormatMode.FULL -> targetSeconds.coerceIn(480, 900)
                VideoFormatMode.NEWSLINE -> targetSeconds.coerceIn(240, 360)
                VideoFormatMode.SHORT -> targetSeconds.coerceIn(60, 180)
            }
            val targetWords = (safeSeconds * 2.4).toInt().coerceAtLeast(150)

            val langDirective = when (outputLanguage) {
                NewsLanguage.TAMIL -> "Language: Tamil script ONLY where natural. Style: ${tamilRegister.directive}"
                NewsLanguage.ENGLISH -> "Language: Warm, natural, authoritative Indian-English documentary/newsroom narration."
                NewsLanguage.BILINGUAL -> "Language: ${tamilRegister.directive} Mix Tamil narrative with clear English technical/headline terms."
            }

            val styleDirective = if (presentationStyle == PresentationStyle.CUSTOM && customStyle != null) {
                "Style (${customStyle.name}): ${customStyle.toneDirective} Target ~${customStyle.pacingWpm} WPM."
            } else {
                "Style (${presentationStyle.label}): ${presentationStyle.toneDirective}"
            }

            val researchContext = researchBrief?.let { rb ->
                """
                VERIFIED RESEARCH BRIEF:
                - What: ${rb.whatHappened}
                - Where/When: ${rb.whereHappened} / ${rb.whenHappened}
                - Who: ${rb.whoInvolved}
                - Why: ${rb.whyHappened}
                - How: ${rb.howItHappened}
                - Consequences: ${rb.consequences}
                - Next: ${rb.whatHappensNext}
                - Verified Facts: ${rb.verifiedFacts.joinToString("; ")}
                - Unknown/Disputed (do NOT claim as certainty): ${(rb.disputedClaims + rb.unknownInfo).joinToString("; ")}
                """.trimIndent()
            }.orEmpty()

            val prompt = """
                Build an original, human-sounding documentary/news storytelling script in ALL 8 SECTIONS (A through H):
                A. openingHook (5-15s): Interesting question or surprising verified development; NO clickbait, NO 'Hello guys' or 'Vanakkam'.
                B. introduction: People, place, situation, and why viewers should care.
                C. whatHappened: Chronological verified facts.
                D. whyItHappened: Underlying causes & historical/policy context (clearly distinguish confirmed facts from analysis).
                E. howItHappened: Sequence with simple relatable comparisons.
                F. deepExplanation: Hidden context, multiple viewpoints, statistics ONLY if provided, impact on ordinary people.
                G. whatHappensNext: Confirmed schedule vs uncertain outcomes, what viewers should watch next.
                H. conclusion: Key takeaway, thoughtful viewer question, natural subscribe invite.

                CRITICAL HUMAN WRITING RULES:
                - Sound like a knowledgeable human speaking directly to the viewer, NOT a robotic newsreader.
                - Zero markdown bullets/asterisks/emojis inside spoken sections.
                - Never fabricate quotes, names, or statistics.
                - Target total spoken duration: $safeSeconds seconds (~$targetWords total words across A-H).
                - Generate 16 to 48 sequential caption beats covering 0ms to ${safeSeconds * 1000L}ms.
                - Include YouTube chapter timestamps in youtubeDescription and source attribution.

                $langDirective
                $styleDirective
                Category: $category
                Source: $sourceName ${if (sourceUrl.startsWith("https://")) "($sourceUrl)" else ""}
                Headline: $headline
                Details: $summary
                $researchContext
            """.trimIndent()

            val jsonStr = runWithModels(
                schema = structuredScriptSchema,
                systemText = "You are a senior investigative journalist and documentary storyteller creating ethical, accurate, high-retention Tamil and English video scripts."
            ) { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk -> chunk.text?.let(sb::append) }
                sb.toString()
            }
            val json = JSONObject(jsonStr)
            val eightPart = StructuredEightPartScript(
                openingHook = json.optString("openingHook").trim(),
                introduction = json.optString("introduction").trim(),
                whatHappened = json.optString("whatHappened").trim(),
                whyItHappened = json.optString("whyItHappened").trim(),
                howItHappened = json.optString("howItHappened").trim(),
                deepExplanation = json.optString("deepExplanation").trim(),
                whatHappensNext = json.optString("whatHappensNext").trim(),
                conclusion = json.optString("conclusion").trim()
            )
            val minMs = when (formatMode) {
                VideoFormatMode.FULL -> 480_000L
                VideoFormatMode.NEWSLINE -> 240_000L
                VideoFormatMode.SHORT -> 60_000L
            }
            val captionsArr = json.optJSONArray("captions")
            val parsedCaptions = buildList {
                if (captionsArr != null) {
                    var cursor = 0L
                    for (i in 0 until minOf(captionsArr.length(), 160)) {
                        val c = captionsArr.optJSONObject(i) ?: continue
                        val start = c.optLong("startMs", cursor).coerceAtLeast(cursor)
                        val end = c.optLong("endMs", start + 3500L).coerceAtLeast(start + 1000L)
                        val text = c.optString("text").trim()
                        if (text.isNotBlank()) {
                            add(CaptionSegment(start, end, text.take(160), c.optString("accentWord").take(40)))
                            cursor = end
                        }
                    }
                }
            }.ifEmpty {
                listOf(CaptionSegment(0L, 6000L, eightPart.openingHook.take(120).ifBlank { headline }))
            }
            val totalMs = maxOf(minMs, parsedCaptions.lastOrNull()?.endMs ?: (safeSeconds * 1000L))
            val hashtags = json.optJSONArray("hashtags").toList().map { if (it.startsWith("#")) it else "#$it" }
                .ifEmpty { listOf("#TamilNews", "#Explainer", if (formatMode == VideoFormatMode.SHORT) "#Shorts" else "#NewsAnalysis") }

            val rawTitle = json.optString("youtubeTitle", headline).trim()
            val ytTitle = if (formatMode == VideoFormatMode.SHORT && !rawTitle.contains("#shorts", true)) {
                "${rawTitle.take(96)} #Shorts"
            } else rawTitle.take(110)

            val sourceCredit = if (sourceName.isNotBlank()) {
                "\n\nSource: $sourceName" + if (sourceUrl.startsWith("https://")) "\n$sourceUrl" else ""
            } else ""

            val generated = GeneratedShortScript(
                title = json.optString("title", headline).trim().take(120),
                hook = eightPart.openingHook.ifBlank { headline },
                scriptBody = eightPart.toMergedBody().ifBlank { summary },
                cta = eightPart.conclusion.ifBlank { "Subscribe and share your thoughts in the comments." },
                youtubeTitle = ytTitle,
                youtubeDescription = (json.optString("youtubeDescription") + sourceCredit).take(3800),
                hashtags = hashtags,
                thumbnailHook = json.optString("thumbnailHook", "EXCLUSIVE").take(40),
                suggestedPreset = BackgroundPreset.safeValueOf(json.optString("suggestedPreset")),
                estimatedDurationMs = totalMs,
                captions = parsedCaptions,
                viewerQuestion = json.optString("viewerQuestion").ifBlank {
                    if (outputLanguage == NewsLanguage.ENGLISH) "What is your take? Comment below!"
                    else "இதைப் பற்றி உங்கள் கருத்து என்ன?"
                },
                viewerOptionA = json.optString("viewerOptionA", "Agree").take(24),
                viewerOptionB = json.optString("viewerOptionB", "Disagree").take(24)
            )
            Result.success(ProScriptGenerationResult(generated = generated, eightPart = eightPart))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateStructuredEightPartScript failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Structured script generation failed."))
        }
    }

    suspend fun generateBilingualTwinScripts(
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        presentationStyle: PresentationStyle,
        customStyle: CustomPresentationStyle?,
        tamilRegister: TamilRegister,
        targetSeconds: Int,
        formatMode: VideoFormatMode,
        researchBrief: ResearchBrief? = null
    ): Result<BilingualTwinGenerated> {
        val tamilRes = generateStructuredEightPartScript(
            headline = headline,
            summary = summary,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            category = category,
            outputLanguage = NewsLanguage.TAMIL,
            presentationStyle = presentationStyle,
            customStyle = customStyle,
            tamilRegister = tamilRegister,
            targetSeconds = targetSeconds,
            formatMode = formatMode,
            researchBrief = researchBrief
        ).getOrElse { return Result.failure(it) }

        val englishRes = generateStructuredEightPartScript(
            headline = headline,
            summary = summary,
            sourceName = sourceName,
            sourceUrl = sourceUrl,
            category = category,
            outputLanguage = NewsLanguage.ENGLISH,
            presentationStyle = presentationStyle,
            customStyle = customStyle,
            tamilRegister = tamilRegister,
            targetSeconds = targetSeconds,
            formatMode = formatMode,
            researchBrief = researchBrief
        ).getOrElse { return Result.failure(it) }

        return Result.success(
            BilingualTwinGenerated(
                tamilScript = tamilRes.generated,
                tamilEightPart = tamilRes.eightPart,
                englishScript = englishRes.generated,
                englishEightPart = englishRes.eightPart
            )
        )
    }

    suspend fun generateStoryboardAndSlides(
        short: ShortProject,
        existingImages: List<String>
    ): Result<Pair<List<StoryboardScene>, List<PresentationSlide>>> {
        return try {
            val sceneCount = if (short.isWidescreenVideo) 8 else 5
            val prompt = """
                Plan a visual storyboard of $sceneCount scenes for this video script.
                For each scene, suggest:
                - narrationText (the exact spoken portion for that scene)
                - durationMs (evenly dividing ${short.audioDurationMs.coerceAtLeast(30_000L)} ms)
                - visualType (choose wisely across PHOTO, SLIDE, ANIMATION_2D, GLOBE_MAP_3D, BAR_CHART, TIMELINE, INFOGRAPHIC)
                - imagePosition (choose varied professional layouts: FULL_SCREEN, TOP, CENTER, SPLIT_SCREEN, IMAGE_WITH_EXPLANATION, PICTURE_IN_PICTURE)
                - visualPromptOrQuery (clean 2-4 English keywords for real photo search or visual note)
                - cameraMotion and transition
                - musicSfxCue (e.g. News Sting, Soft Swoosh, Ambient Pulse)
                - isAiReconstruction (true ONLY if illustrating a hypothetical/historical scene that is not a real photo)
                - slideTitle, slideType, and 2-4 crisp slidePoints (each under 65 chars) when visualType is a graphic/slide/chart/timeline/map.

                Title: ${short.title}
                Category: ${short.category}
                Script:
                ${short.fullNarrationScript.take(4000)}
            """.trimIndent()

            val jsonStr = runWithModels(
                schema = storyboardSchema,
                systemText = "You are a broadcast TV visual director and motion-graphics planner."
            ) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
            val arr = JSONObject(jsonStr).optJSONArray("scenes")
            val scenes = mutableListOf<StoryboardScene>()
            val slides = mutableListOf<PresentationSlide>()
            if (arr != null) {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    val vType = StoryboardVisualType.safeValueOf(o.optString("visualType"))
                    val slideId = if (vType in listOf(
                            StoryboardVisualType.SLIDE,
                            StoryboardVisualType.ANIMATION_2D,
                            StoryboardVisualType.GLOBE_MAP_3D,
                            StoryboardVisualType.BAR_CHART,
                            StoryboardVisualType.TIMELINE,
                            StoryboardVisualType.INFOGRAPHIC
                        )
                    ) {
                        val sId = "slide_${short.id}_$i"
                        val sType = when (vType) {
                            StoryboardVisualType.BAR_CHART -> SlideType.BAR_CHART
                            StoryboardVisualType.TIMELINE -> SlideType.TIMELINE
                            StoryboardVisualType.GLOBE_MAP_3D -> SlideType.MAP_PIN
                            else -> SlideType.safeValueOf(o.optString("slideType"))
                        }
                        val pts = o.optJSONArray("slidePoints").toList().ifEmpty {
                            listOf(o.optString("narrationText").take(70))
                        }
                        slides.add(
                            PresentationSlide(
                                id = sId,
                                slideType = sType,
                                title = o.optString("slideTitle").ifBlank { short.title.take(50) },
                                subtitle = short.category,
                                points = pts,
                                dataLabels = listOf("Phase 1", "Phase 2", "Impact"),
                                dataValues = listOf(42f, 76f, 90f),
                                locationLabel = short.category
                            )
                        )
                        sId
                    } else ""

                    scenes.add(
                        StoryboardScene(
                            id = "sc_${short.id}_$i",
                            sceneNumber = o.optInt("sceneNumber", i + 1),
                            narrationText = o.optString("narrationText").ifBlank { short.hook },
                            durationMs = o.optLong("durationMs", 6000L).coerceIn(2500L, 60_000L),
                            visualType = vType,
                            imagePosition = ImagePositionMode.safeValueOf(o.optString("imagePosition")),
                            visualPromptOrQuery = o.optString("visualPromptOrQuery"),
                            localImageFileName = existingImages.getOrNull(i % existingImages.size.coerceAtLeast(1)).orEmpty(),
                            slideId = slideId,
                            cameraMotion = SceneMotion.safeValueOf(o.optString("cameraMotion")),
                            transition = TransitionStyle.safeValueOf(o.optString("transition")),
                            musicSfxCue = o.optString("musicSfxCue", "Smooth Transition"),
                            licenseCredit = if (o.optBoolean("isAiReconstruction")) {
                                "AI Reconstruction / Studio Visual"
                            } else "Source Photo / Studio Graphic",
                            isAiReconstruction = o.optBoolean("isAiReconstruction", false)
                        )
                    )
                }
            }
            Result.success(scenes to slides)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "generateStoryboardAndSlides failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Storyboard generation failed."))
        }
    }

    suspend fun analyzeImportedVideo(
        fileName: String,
        durationMs: Long,
        width: Int,
        height: Int,
        associatedScript: String
    ): Result<ImportedVideoAudit> {
        return try {
            val prompt = """
                Review this user-uploaded video metadata and accompanying script, and provide helpful editorial suggestions.
                Do NOT claim to inspect audio/copyright databases you cannot verify—focus on pacing, framing, subtitles, audio polish, and transparent copyright reminders.
                Video File: $fileName
                Dimensions: ${width}x${height}
                Duration: ${durationMs / 1000} seconds
                Script/Topic Context: ${associatedScript.take(1500)}
            """.trimIndent()
            val jsonStr = runWithModels(
                schema = auditSchema,
                systemText = "You are a helpful YouTube video editor reviewing uploaded footage non-destructively."
            ) { model ->
                model.generateContent(prompt).text.orEmpty()
            }
            val json = JSONObject(jsonStr)
            Result.success(
                ImportedVideoAudit(
                    fileName = fileName,
                    durationMs = durationMs,
                    width = width,
                    height = height,
                    suggestions = json.optJSONArray("suggestions").toList(),
                    trimRecommendation = json.optString("trimRecommendation"),
                    pacingNote = json.optString("pacingNote"),
                    subtitleFixes = json.optString("subtitleFixes"),
                    audioImprovement = json.optString("audioImprovement"),
                    copyrightConcern = json.optString("copyrightConcern")
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(IllegalStateException(e.localizedMessage ?: "Video analysis failed."))
        }
    }

    private fun org.json.JSONArray?.toList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
