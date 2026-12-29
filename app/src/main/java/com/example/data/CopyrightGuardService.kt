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

private const val TAG = "CopyrightGuard"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

data class CopyrightIssue(
    val category: String,
    val severity: String,
    val excerpt: String,
    val reason: String,
    val fixSuggestion: String
)

data class CopyrightReport(
    val shortId: String,
    val safetyScore: Int,
    val riskLevel: String,
    val summary: String,
    val attributionLine: String,
    val musicLicenseNote: String,
    val hasCustomMusicWarning: Boolean,
    val issues: List<CopyrightIssue>,
    val safeRewriteHook: String,
    val safeRewriteBody: String,
    val safeRewriteCta: String,
    val safeCaptions: List<CaptionSegment>,
    val auditedAssets: List<String> = emptyList(),
    val disclaimer: String = "Automated pre-publish review only — cannot guarantee YouTube Content ID clearance."
)

class CopyrightGuardService {

    private val schema = Schema.obj(
        properties = mapOf(
            "safetyScore" to Schema.integer(description = "Originality and copyright safety score from 0 to 100"),
            "riskLevel" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH"), description = "Overall copyright risk level"),
            "summary" to Schema.string(description = "Brief 1-2 sentence assessment of copyright/Content ID risk"),
            "attributionLine" to Schema.string(description = "Clean factual news attribution credit line"),
            "issues" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "category" to Schema.string(description = "Script, Attribution, Headline, Music, or Branding"),
                        "severity" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH")),
                        "excerpt" to Schema.string(description = "Short exact snippet that may cause risk"),
                        "reason" to Schema.string(description = "Why it might trigger copyright or reused-content flags"),
                        "fixSuggestion" to Schema.string(description = "Actionable modification to make it safer")
                    )
                ),
                description = "Specific risks found; empty if very clean"
            ),
            "safeRewriteHook" to Schema.string(description = "Original transformative opening hook keeping facts accurate"),
            "safeRewriteBody" to Schema.string(description = "Original transformative news narration avoiding verbatim copying"),
            "safeRewriteCta" to Schema.string(description = "Clean original closing CTA"),
            "safeCaptions" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "startMs" to Schema.integer(),
                        "endMs" to Schema.integer(),
                        "text" to Schema.string(),
                        "accentWord" to Schema.string()
                    )
                ),
                description = "Updated timed captions matching the safe rewrite"
            )
        )
    )

    private val systemPrompt = content {
        text(
            "You are a YouTube Shorts and documentary copyright, fair-use, and reused-content compliance reviewer. " +
                "Analyze scripts, uploaded video clips, images, music, voiceovers, and third-party logos/watermarks before publishing. " +
                "Flag verbatim headline/article copying, missing asset licenses, missing factual attribution, third-party TV channel logos, " +
                "unlicensed music, or reused-content issues. Never suggest evasion tactics (cropping, mirroring, pitch shifting, or speeding up audio); " +
                "only suggest licensed, public-domain, or original transformative replacements. " +
                "Always provide a crisp, transformative, original safe rewrite in the exact same language " +
                "(Tamil, English, or Bilingual) that preserves factual accuracy without infringing copyright."
        )
    }

    private fun buildConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = schema
        maxOutputTokens = 8192
        thinkingConfig = thinkingConfig { thinkingLevel = level }
    }

    private val primaryModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = buildConfig(ThinkingLevel.LOW),
            systemInstruction = systemPrompt
        )
    }

    private val fallbackModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = buildConfig(ThinkingLevel.MINIMAL),
            systemInstruction = systemPrompt
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary copyright model timed out; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            val isTransient = e is RequestTimeoutException || e is QuotaExceededException ||
                (e is ServerException && e.message.orEmpty().lowercase().let {
                    "app check" !in it && !Regex("\\b(?:400|401|403)\\b").containsMatchIn(it)
                })
            if (!isTransient) throw e
            Log.w(TAG, "Transient copyright model error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    suspend fun checkBeforePublish(
        short: ShortProject,
        workspace: ProjectWorkspaceData? = null
    ): Result<CopyrightReport> {
        return try {
            val hasCustomMusic = short.editConfig.customMusicFileName.isNotBlank()
            val musicNote = if (hasCustomMusic) {
                "Imported custom track '${short.editConfig.customMusicFileName}' detected — verify you hold a YouTube license or switch to a built-in royalty-free bed to avoid Content ID claims."
            } else {
                "Built-in track '${short.editConfig.musicEnum.label}' is procedurally synthesized on-device (100% royalty-free, no Content ID claims)."
            }

            val importedClip = workspace?.importedVideoFileName.orEmpty()
            val hasImportedClip = importedClip.isNotBlank()
            val hasCustomPhoto = short.editConfig.customImageFileName.isNotBlank()
            val slidePhotoCredits = workspace?.storyboard.orEmpty()
                .mapNotNull { it.licenseCredit.takeIf { c -> c.isNotBlank() } }
                .distinct()
            val auditedAssetsList = buildList {
                add("Script & Title (${short.languageEnum.shortLabel})")
                add(if (hasCustomMusic) "Music: ${short.editConfig.customMusicFileName} (Custom)" else "Music: ${short.editConfig.musicEnum.label} (Studio Free)")
                add(if (short.localVoiceoverReady) "Voiceover: ${short.audioFileName.ifBlank { "Studio Narration" }}" else "Voiceover: None attached yet")
                if (hasCustomPhoto) add("Photo: ${short.editConfig.customImageFileName}")
                if (short.editConfig.slideshowImageList.isNotEmpty()) add("Slideshow: ${short.editConfig.slideshowImageList.size} images")
                if (hasImportedClip) add("Uploaded Video: $importedClip")
                if (short.editConfig.brandLogoFileName.isNotBlank()) add("Channel Watermark: ${short.editConfig.brandLogoFileName}")
            }

            val prompt = """
                Review this YouTube project for copyright, verbatim news copying, reused-content policy, missing licenses, third-party logos/watermarks, and attribution safety before publishing.
                Output Language: ${short.languageEnum.label}
                Source Headline: ${short.sourceHeadline}
                Source Link: ${short.sourceUrl.ifBlank { "Custom desk" }}
                Image Credit: ${short.sourceImageCredit.ifBlank { "None specified" }}
                Thumbnail Hook: ${short.thumbnailHook}
                YouTube Title: ${short.youtubeTitle}
                Current Music: ${if (hasCustomMusic) "Custom uploaded file: ${short.editConfig.customMusicFileName}" else "Built-in royalty-free synthesizer: ${short.editConfig.musicEnum.label}"}
                Custom Uploaded Image: ${short.editConfig.customImageFileName.ifBlank { "None" }}
                Slideshow Photo Count: ${short.editConfig.slideshowImageList.size}
                Uploaded Video Clip: ${importedClip.ifBlank { "None" }}
                Existing Clip Audit Note: ${workspace?.videoAudit?.copyrightConcern.orEmpty().ifBlank { "None" }}
                Storyboard Credits: ${slidePhotoCredits.joinToString("; ").ifBlank { "Studio presets" }}
                Voiceover Asset: ${if (short.localVoiceoverReady) "Authorised studio/creator voiceover (${short.audioFileName})" else "None"}

                Current Hook: ${short.hook}
                Current Script Body: ${short.scriptBody}
                Current CTA: ${short.cta}

                Current Captions:
                ${short.captions.joinToString("\n") { "[${it.startMs}-${it.endMs}] ${it.text}" }}

                Rewrite safeRewriteHook, safeRewriteBody, safeRewriteCta, and safeCaptions in ${short.languageEnum.label} so the video is original, transformative commentary with clean factual attribution. Never recommend cropping/mirroring/speeding up to evade detection.
            """.trimIndent()

            val rawJson = runWithFallback { model ->
                val sb = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    chunk.text?.let { sb.append(it) }
                }
                sb.toString()
            }

            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Copyright check returned an empty response."))
            }

            val json = JSONObject(rawJson)
            val issuesArr = json.optJSONArray("issues")
            val parsedIssues = buildList {
                if (issuesArr != null) {
                    for (i in 0 until minOf(issuesArr.length(), 10)) {
                        val obj = issuesArr.optJSONObject(i) ?: continue
                        add(
                            CopyrightIssue(
                                category = obj.optString("category", "Script"),
                                severity = obj.optString("severity", "LOW"),
                                excerpt = obj.optString("excerpt"),
                                reason = obj.optString("reason"),
                                fixSuggestion = obj.optString("fixSuggestion")
                            )
                        )
                    }
                }
                if (hasCustomMusic) {
                    add(
                        CopyrightIssue(
                            category = "Music",
                            severity = "MEDIUM",
                            excerpt = short.editConfig.customMusicFileName,
                            reason = "External imported audio can trigger YouTube Content ID claims unless properly licensed.",
                            fixSuggestion = "Verify commercial license or switch to a built-in royalty-free track."
                        )
                    )
                }
                if (hasImportedClip) {
                    add(
                        CopyrightIssue(
                            category = "Uploaded Video",
                            severity = "MEDIUM",
                            excerpt = importedClip,
                            reason = "Uploaded external video clips may contain third-party broadcasts, logos, or audio.",
                            fixSuggestion = "Ensure you hold permission or transform the clip with commentary and verified attribution."
                        )
                    )
                }
                if (hasCustomPhoto && short.sourceImageCredit.isBlank()) {
                    add(
                        CopyrightIssue(
                            category = "Images & Logos",
                            severity = "LOW",
                            excerpt = short.editConfig.customImageFileName,
                            reason = "Custom device image has no license or attribution credit recorded.",
                            fixSuggestion = "Confirm photo rights or pick a Public Domain / CC0 image from Safe Photo Search."
                        )
                    )
                }
            }

            val capArr = json.optJSONArray("safeCaptions")
            val safeCaps = buildList {
                if (capArr != null) {
                    var cursor = 0L
                    for (i in 0 until minOf(capArr.length(), 30)) {
                        val obj = capArr.optJSONObject(i) ?: continue
                        val start = obj.optLong("startMs", cursor).coerceAtLeast(cursor)
                        val end = obj.optLong("endMs", start + 3000L).coerceAtLeast(start + 700L)
                        val txt = obj.optString("text").trim()
                        if (txt.isNotBlank()) {
                            add(
                                CaptionSegment(
                                    startMs = start,
                                    endMs = end,
                                    text = txt.take(160),
                                    accentWord = obj.optString("accentWord").trim().take(40)
                                )
                            )
                            cursor = end
                        }
                    }
                }
            }.ifEmpty { short.captions }

            val baseScore = json.optInt("safetyScore", 82).coerceIn(0, 100)
            var adjustedScore = baseScore
            if (hasCustomMusic) adjustedScore -= 15
            if (hasImportedClip) adjustedScore -= 10
            adjustedScore = adjustedScore.coerceAtLeast(25)
            val risk = when {
                (hasCustomMusic || hasImportedClip) && adjustedScore < 75 -> "MEDIUM"
                adjustedScore >= 80 -> "LOW"
                adjustedScore >= 55 -> "MEDIUM"
                else -> "HIGH"
            }

            Result.success(
                CopyrightReport(
                    shortId = short.id,
                    safetyScore = adjustedScore,
                    riskLevel = risk,
                    summary = json.optString("summary", "Reviewed script, uploaded clips, images, attribution, voiceover, and audio licensing."),
                    attributionLine = json.optString("attributionLine", "Original news commentary."),
                    musicLicenseNote = musicNote,
                    hasCustomMusicWarning = hasCustomMusic,
                    issues = parsedIssues,
                    safeRewriteHook = json.optString("safeRewriteHook", short.hook).ifBlank { short.hook },
                    safeRewriteBody = json.optString("safeRewriteBody", short.scriptBody).ifBlank { short.scriptBody },
                    safeRewriteCta = json.optString("safeRewriteCta", short.cta).ifBlank { short.cta },
                    safeCaptions = safeCaps,
                    auditedAssets = auditedAssetsList
                )
            )
        } catch (e: TimeoutCancellationException) {
            Result.failure(IllegalStateException("Copyright check timed out. Please retry."))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Copyright check failed", e)
            Result.failure(IllegalStateException(e.localizedMessage ?: "Copyright check failed."))
        }
    }
}
