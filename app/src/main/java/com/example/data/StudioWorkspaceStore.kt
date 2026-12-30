package com.example.data

import android.content.Context
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

/**
 * Local atomic JSON workspace store for rich project artifacts (ResearchBrief, 8-part scripts,
 * Storyboards, Presentation Slides, Version History, Bilingual Links, Video Audits, Thumbnails,
 * Content Calendar, A/B Experiments, and Studio Settings) without bloating Firestore 1MB docs.
 */
class StudioWorkspaceStore(private val context: Context) {

    private val workspaceDir: File
        get() = File(context.filesDir, "workspace").apply { mkdirs() }

    private fun projectFile(shortId: String): File {
        val safeId = shortId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "draft" }
        return File(workspaceDir, "proj_$safeId.json")
    }

    private fun globalFile(): File = File(workspaceDir, "studio_global_state.json")

    fun loadProjectWorkspace(shortId: String): ProjectWorkspaceData {
        if (shortId.isBlank()) return ProjectWorkspaceData(shortId = "")
        val file = projectFile(shortId)
        if (!file.exists()) return ProjectWorkspaceData(shortId = shortId)
        return runCatching {
            val root = JSONObject(file.readText())
            parseProjectWorkspace(shortId, root)
        }.getOrElse { ProjectWorkspaceData(shortId = shortId) }
    }

    fun saveProjectWorkspace(data: ProjectWorkspaceData) {
        if (data.shortId.isBlank()) return
        runCatching {
            val updated = data.copy(lastAutosaveMs = System.currentTimeMillis())
            val tmp = File(workspaceDir, "tmp_${System.currentTimeMillis()}.json")
            tmp.writeText(serializeProjectWorkspace(updated).toString(2))
            tmp.renameTo(projectFile(data.shortId))
        }
    }

    fun duplicateProjectWorkspace(sourceShortId: String, targetShortId: String) {
        val src = loadProjectWorkspace(sourceShortId)
        saveProjectWorkspace(
            src.copy(
                shortId = targetShortId,
                bilingualSiblingId = "",
                bilingualRole = "",
                lastAutosaveMs = System.currentTimeMillis()
            )
        )
    }

    fun deleteProjectWorkspace(shortId: String) {
        if (shortId.isBlank()) return
        runCatching { projectFile(shortId).delete() }
    }

    fun loadSettings(): AppWorkspaceSettings {
        val f = globalFile()
        if (!f.exists()) return AppWorkspaceSettings()
        return runCatching {
            val obj = JSONObject(f.readText()).optJSONObject("settings") ?: return AppWorkspaceSettings()
            AppWorkspaceSettings(
                darkThemeEnabled = obj.optBoolean("darkThemeEnabled", true),
                guidedBeginnerMode = obj.optBoolean("guidedBeginnerMode", true),
                defaultExportQuality = ExportQualityPreset.safeValueOf(obj.optString("defaultExportQuality")),
                defaultExportFps = ExportFpsPreset.safeValueOf(obj.optString("defaultExportFps")),
                defaultCaptionPosition = CaptionPosition.safeValueOf(obj.optString("defaultCaptionPosition")),
                defaultCaptionFont = CaptionFontStyle.safeValueOf(obj.optString("defaultCaptionFont")),
                defaultTamilRegister = TamilRegister.safeValueOf(obj.optString("defaultTamilRegister"))
            )
        }.getOrElse { AppWorkspaceSettings() }
    }

    fun saveSettings(settings: AppWorkspaceSettings) {
        updateGlobalJson { root ->
            root.put(
                "settings",
                JSONObject().apply {
                    put("darkThemeEnabled", settings.darkThemeEnabled)
                    put("guidedBeginnerMode", settings.guidedBeginnerMode)
                    put("defaultExportQuality", settings.defaultExportQuality.name)
                    put("defaultExportFps", settings.defaultExportFps.name)
                    put("defaultCaptionPosition", settings.defaultCaptionPosition.name)
                    put("defaultCaptionFont", settings.defaultCaptionFont.name)
                    put("defaultTamilRegister", settings.defaultTamilRegister.name)
                }
            )
        }
    }

    fun loadCustomStyles(): List<CustomPresentationStyle> {
        val f = globalFile()
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONObject(f.readText()).optJSONArray("customStyles") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        CustomPresentationStyle(
                            id = o.optString("id"),
                            name = o.optString("name"),
                            toneDirective = o.optString("toneDirective"),
                            hookApproach = o.optString("hookApproach", "Curiosity Question"),
                            pacingWpm = o.optInt("pacingWpm", 145)
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveCustomStyles(styles: List<CustomPresentationStyle>) {
        updateGlobalJson { root ->
            val arr = JSONArray()
            styles.take(12).forEach { s ->
                arr.put(
                    JSONObject().apply {
                        put("id", s.id)
                        put("name", s.name)
                        put("toneDirective", s.toneDirective)
                        put("hookApproach", s.hookApproach)
                        put("pacingWpm", s.pacingWpm)
                    }
                )
            }
            root.put("customStyles", arr)
        }
    }

    fun loadCalendarEntries(): List<ContentCalendarEntry> {
        val f = globalFile()
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONObject(f.readText()).optJSONArray("calendar") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ContentCalendarEntry(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            languageLabel = o.optString("languageLabel"),
                            scheduledDateLabel = o.optString("scheduledDateLabel"),
                            statusLabel = o.optString("statusLabel"),
                            shortId = o.optString("shortId")
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveCalendarEntries(entries: List<ContentCalendarEntry>) {
        updateGlobalJson { root ->
            val arr = JSONArray()
            entries.take(60).forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("title", e.title)
                        put("languageLabel", e.languageLabel)
                        put("scheduledDateLabel", e.scheduledDateLabel)
                        put("statusLabel", e.statusLabel)
                        put("shortId", e.shortId)
                    }
                )
            }
            root.put("calendar", arr)
        }
    }

    fun loadAbExperiments(): List<AbExperiment> {
        val f = globalFile()
        if (!f.exists()) return emptyList()
        return runCatching {
            val arr = JSONObject(f.readText()).optJSONArray("experiments") ?: return emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        AbExperiment(
                            id = o.optString("id"),
                            shortId = o.optString("shortId"),
                            variantATitle = o.optString("variantATitle"),
                            variantBTitle = o.optString("variantBTitle"),
                            notes = o.optString("notes"),
                            winnerLabel = o.optString("winnerLabel", "Pending")
                        )
                    )
                }
            }
        }.getOrElse { emptyList() }
    }

    fun saveAbExperiments(items: List<AbExperiment>) {
        updateGlobalJson { root ->
            val arr = JSONArray()
            items.take(40).forEach { e ->
                arr.put(
                    JSONObject().apply {
                        put("id", e.id)
                        put("shortId", e.shortId)
                        put("variantATitle", e.variantATitle)
                        put("variantBTitle", e.variantBTitle)
                        put("notes", e.notes)
                        put("winnerLabel", e.winnerLabel)
                    }
                )
            }
            root.put("experiments", arr)
        }
    }

    fun loadRenderCheckpoint(): RenderRecoveryCheckpoint? {
        val f = globalFile()
        if (!f.exists()) return null
        return runCatching {
            val o = JSONObject(f.readText()).optJSONObject("renderCheckpoint") ?: return null
            val shortId = o.optString("shortId")
            if (shortId.isBlank()) return null
            RenderRecoveryCheckpoint(
                shortId = shortId,
                shortTitle = o.optString("shortTitle"),
                formatName = o.optString("formatName"),
                progressPercent = o.optInt("progressPercent"),
                savedAtMs = o.optLong("savedAtMs")
            )
        }.getOrNull()
    }

    fun saveRenderCheckpoint(checkpoint: RenderRecoveryCheckpoint?) {
        updateGlobalJson { root ->
            if (checkpoint == null) {
                root.remove("renderCheckpoint")
            } else {
                root.put(
                    "renderCheckpoint",
                    JSONObject().apply {
                        put("shortId", checkpoint.shortId)
                        put("shortTitle", checkpoint.shortTitle)
                        put("formatName", checkpoint.formatName)
                        put("progressPercent", checkpoint.progressPercent)
                        put("savedAtMs", checkpoint.savedAtMs)
                    }
                )
            }
        }
    }

    fun loadAutoPilotConfig(): AutoPilotScheduleConfig {
        val f = globalFile()
        if (!f.exists()) return AutoPilotScheduleConfig()
        return runCatching {
            val o = JSONObject(f.readText()).optJSONObject("autoPilot") ?: return AutoPilotScheduleConfig()
            AutoPilotScheduleConfig(
                enabled = o.optBoolean("enabled", false),
                frequency = o.optString("frequency", "Daily"),
                timeLabel = o.optString("timeLabel", "07:30 AM IST"),
                categoryLabel = o.optString("categoryLabel", "Trending"),
                languageName = o.optString("languageName", "BILINGUAL")
            )
        }.getOrElse { AutoPilotScheduleConfig() }
    }

    fun saveAutoPilotConfig(config: AutoPilotScheduleConfig) {
        updateGlobalJson { root ->
            root.put(
                "autoPilot",
                JSONObject().apply {
                    put("enabled", config.enabled)
                    put("frequency", config.frequency)
                    put("timeLabel", config.timeLabel)
                    put("categoryLabel", config.categoryLabel)
                    put("languageName", config.languageName)
                }
            )
        }
    }

    fun exportProjectBundleFile(short: ShortProject, workspace: ProjectWorkspaceData): File {
        val exportDir = File(context.cacheDir, "exports").apply { mkdirs() }
        val safeName = short.title.lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').take(24).ifBlank { "project" }
        val out = File(exportDir, "${safeName}_studio_bundle.json")
        val bundle = JSONObject().apply {
            put("shortId", short.id)
            put("title", short.title)
            put("language", short.language)
            put("category", short.category)
            put("sourceHeadline", short.sourceHeadline)
            put("sourceName", short.sourceName)
            put("sourceUrl", short.sourceUrl)
            put("hook", short.hook)
            put("scriptBody", short.scriptBody)
            put("cta", short.cta)
            put("youtubeTitle", short.youtubeTitle)
            put("youtubeDescription", short.youtubeDescription)
            put("hashtags", JSONArray(short.hashtags))
            put("workspace", serializeProjectWorkspace(workspace))
        }
        out.writeText(bundle.toString(2))
        return out
    }

    private fun updateGlobalJson(mutate: (JSONObject) -> Unit) {
        runCatching {
            val f = globalFile()
            val root = if (f.exists()) runCatching { JSONObject(f.readText()) }.getOrElse { JSONObject() } else JSONObject()
            mutate(root)
            val tmp = File(workspaceDir, "tmp_global_${System.currentTimeMillis()}.json")
            tmp.writeText(root.toString(2))
            tmp.renameTo(f)
        }
    }

    private fun serializeProjectWorkspace(d: ProjectWorkspaceData): JSONObject = JSONObject().apply {
        put("presentationStyle", d.presentationStyle.name)
        put("customStyleName", d.customStyleName)
        put("tamilRegister", d.tamilRegister.name)
        put("storyboardApproved", d.storyboardApproved)
        put("bilingualSiblingId", d.bilingualSiblingId)
        put("bilingualRole", d.bilingualRole)
        put("importedVideoFileName", d.importedVideoFileName)
        put("importedVideoTrimStartMs", d.importedVideoTrimStartMs)
        put("importedVideoTrimEndMs", d.importedVideoTrimEndMs)
        put("importedVideoRotateDeg", d.importedVideoRotateDeg)
        put("importedVideoCropMode", d.importedVideoCropMode)
        put("captionPosition", d.captionPosition.name)
        put("captionFontStyle", d.captionFontStyle.name)
        put("lastAutosaveMs", d.lastAutosaveMs)

        put(
            "eightPartScript",
            JSONObject().apply {
                put("openingHook", d.eightPartScript.openingHook)
                put("introduction", d.eightPartScript.introduction)
                put("whatHappened", d.eightPartScript.whatHappened)
                put("whyItHappened", d.eightPartScript.whyItHappened)
                put("howItHappened", d.eightPartScript.howItHappened)
                put("deepExplanation", d.eightPartScript.deepExplanation)
                put("whatHappensNext", d.eightPartScript.whatHappensNext)
                put("conclusion", d.eightPartScript.conclusion)
            }
        )

        d.researchBrief?.let { r ->
            put(
                "researchBrief",
                JSONObject().apply {
                    put("topic", r.topic)
                    put("whatHappened", r.whatHappened)
                    put("whereHappened", r.whereHappened)
                    put("whenHappened", r.whenHappened)
                    put("whoInvolved", r.whoInvolved)
                    put("whyHappened", r.whyHappened)
                    put("howItHappened", r.howItHappened)
                    put("background", r.background)
                    put("consequences", r.consequences)
                    put("whatHappensNext", r.whatHappensNext)
                    put("verifiedFacts", JSONArray(r.verifiedFacts))
                    put("disputedClaims", JSONArray(r.disputedClaims))
                    put("unknownInfo", JSONArray(r.unknownInfo))
                    put("createdAtMs", r.createdAtMs)
                    put(
                        "sources",
                        JSONArray().apply {
                            r.sources.forEach { s ->
                                put(
                                    JSONObject().apply {
                                        put("title", s.title)
                                        put("url", s.url)
                                        put("publisher", s.publisher)
                                        put("publishedLabel", s.publishedLabel)
                                        put("snippet", s.snippet)
                                    }
                                )
                            }
                        }
                    )
                }
            )
        }

        put(
            "storyboard",
            JSONArray().apply {
                d.storyboard.forEach { s ->
                    put(
                        JSONObject().apply {
                            put("id", s.id)
                            put("sceneNumber", s.sceneNumber)
                            put("narrationText", s.narrationText)
                            put("durationMs", s.durationMs)
                            put("visualType", s.visualType.name)
                            put("imagePosition", s.imagePosition.name)
                            put("visualPromptOrQuery", s.visualPromptOrQuery)
                            put("localImageFileName", s.localImageFileName)
                            put("slideId", s.slideId)
                            put("cameraMotion", s.cameraMotion.name)
                            put("transition", s.transition.name)
                            put("musicSfxCue", s.musicSfxCue)
                            put("licenseCredit", s.licenseCredit)
                            put("isAiReconstruction", s.isAiReconstruction)
                        }
                    )
                }
            }
        )

        put(
            "slides",
            JSONArray().apply {
                d.slides.forEach { sl ->
                    put(
                        JSONObject().apply {
                            put("id", sl.id)
                            put("slideType", sl.slideType.name)
                            put("title", sl.title)
                            put("subtitle", sl.subtitle)
                            put("points", JSONArray(sl.points))
                            put("dataLabels", JSONArray(sl.dataLabels))
                            put("dataValues", JSONArray(sl.dataValues.map { it.toDouble() }))
                            put("leftLabel", sl.leftLabel)
                            put("rightLabel", sl.rightLabel)
                            put("locationLabel", sl.locationLabel)
                            put("accentHex", sl.accentHex)
                        }
                    )
                }
            }
        )

        put(
            "versions",
            JSONArray().apply {
                d.versions.takeLast(15).forEach { v ->
                    put(
                        JSONObject().apply {
                            put("snapshotId", v.snapshotId)
                            put("label", v.label)
                            put("savedAtMs", v.savedAtMs)
                            put("hook", v.hook)
                            put("scriptBody", v.scriptBody)
                            put("cta", v.cta)
                            put("youtubeTitle", v.youtubeTitle)
                            put("captionsCount", v.captionsCount)
                        }
                    )
                }
            }
        )

        d.videoAudit?.let { a ->
            put(
                "videoAudit",
                JSONObject().apply {
                    put("fileName", a.fileName)
                    put("durationMs", a.durationMs)
                    put("width", a.width)
                    put("height", a.height)
                    put("suggestions", JSONArray(a.suggestions))
                    put("trimRecommendation", a.trimRecommendation)
                    put("pacingNote", a.pacingNote)
                    put("subtitleFixes", a.subtitleFixes)
                    put("audioImprovement", a.audioImprovement)
                    put("copyrightConcern", a.copyrightConcern)
                }
            )
        }

        put(
            "thumbnailConfig",
            JSONObject().apply {
                put("headlineText", d.thumbnailConfig.headlineText)
                put("subLabel", d.thumbnailConfig.subLabel)
                put("badgeText", d.thumbnailConfig.badgeText)
                put("accentHex", d.thumbnailConfig.accentHex)
                put("bgTopHex", d.thumbnailConfig.bgTopHex)
                put("bgBottomHex", d.thumbnailConfig.bgBottomHex)
                put("subjectImageFileName", d.thumbnailConfig.subjectImageFileName)
                put("foregroundImageFileName", d.thumbnailConfig.foregroundImageFileName)
                put("templateIndex", d.thumbnailConfig.templateIndex)
                put("aspectMode", d.thumbnailConfig.aspectMode)
                put("showRedArrow", d.thumbnailConfig.showRedArrow)
                put("showHighlightCircle", d.thumbnailConfig.showHighlightCircle)
                put("showFireBadge", d.thumbnailConfig.showFireBadge)
                put("show4kBadge", d.thumbnailConfig.show4kBadge)
                put("strokeColorHex", d.thumbnailConfig.strokeColorHex)
            }
        )
    }

    private fun parseProjectWorkspace(shortId: String, root: JSONObject): ProjectWorkspaceData {
        val ep = root.optJSONObject("eightPartScript")
        val eightPart = if (ep != null) {
            StructuredEightPartScript(
                openingHook = ep.optString("openingHook"),
                introduction = ep.optString("introduction"),
                whatHappened = ep.optString("whatHappened"),
                whyItHappened = ep.optString("whyItHappened"),
                howItHappened = ep.optString("howItHappened"),
                deepExplanation = ep.optString("deepExplanation"),
                whatHappensNext = ep.optString("whatHappensNext"),
                conclusion = ep.optString("conclusion")
            )
        } else StructuredEightPartScript()

        val rbObj = root.optJSONObject("researchBrief")
        val researchBrief = rbObj?.let { r ->
            val srcArr = r.optJSONArray("sources")
            val sources = buildList {
                if (srcArr != null) {
                    for (i in 0 until srcArr.length()) {
                        val s = srcArr.optJSONObject(i) ?: continue
                        add(
                            ResearchSourceItem(
                                title = s.optString("title"),
                                url = s.optString("url"),
                                publisher = s.optString("publisher"),
                                publishedLabel = s.optString("publishedLabel"),
                                snippet = s.optString("snippet")
                            )
                        )
                    }
                }
            }
            ResearchBrief(
                topic = r.optString("topic"),
                whatHappened = r.optString("whatHappened"),
                whereHappened = r.optString("whereHappened"),
                whenHappened = r.optString("whenHappened"),
                whoInvolved = r.optString("whoInvolved"),
                whyHappened = r.optString("whyHappened"),
                howItHappened = r.optString("howItHappened"),
                background = r.optString("background"),
                consequences = r.optString("consequences"),
                whatHappensNext = r.optString("whatHappensNext"),
                verifiedFacts = r.optJSONArray("verifiedFacts").toStringList(),
                disputedClaims = r.optJSONArray("disputedClaims").toStringList(),
                unknownInfo = r.optJSONArray("unknownInfo").toStringList(),
                sources = sources,
                createdAtMs = r.optLong("createdAtMs", System.currentTimeMillis())
            )
        }

        val sbArr = root.optJSONArray("storyboard")
        val storyboard = buildList {
            if (sbArr != null) {
                for (i in 0 until sbArr.length()) {
                    val s = sbArr.optJSONObject(i) ?: continue
                    add(
                        StoryboardScene(
                            id = s.optString("id", "sc_$i"),
                            sceneNumber = s.optInt("sceneNumber", i + 1),
                            narrationText = s.optString("narrationText"),
                            durationMs = s.optLong("durationMs", 5000L),
                            visualType = StoryboardVisualType.safeValueOf(s.optString("visualType")),
                            imagePosition = ImagePositionMode.safeValueOf(s.optString("imagePosition")),
                            visualPromptOrQuery = s.optString("visualPromptOrQuery"),
                            localImageFileName = s.optString("localImageFileName"),
                            slideId = s.optString("slideId"),
                            cameraMotion = SceneMotion.safeValueOf(s.optString("cameraMotion")),
                            transition = TransitionStyle.safeValueOf(s.optString("transition")),
                            musicSfxCue = s.optString("musicSfxCue"),
                            licenseCredit = s.optString("licenseCredit"),
                            isAiReconstruction = s.optBoolean("isAiReconstruction", false)
                        )
                    )
                }
            }
        }

        val slArr = root.optJSONArray("slides")
        val slides = buildList {
            if (slArr != null) {
                for (i in 0 until slArr.length()) {
                    val sl = slArr.optJSONObject(i) ?: continue
                    val valArr = sl.optJSONArray("dataValues")
                    val values = buildList {
                        if (valArr != null) {
                            for (j in 0 until valArr.length()) {
                                add(valArr.optDouble(j, 0.0).toFloat())
                            }
                        }
                    }
                    add(
                        PresentationSlide(
                            id = sl.optString("id", "sl_$i"),
                            slideType = SlideType.safeValueOf(sl.optString("slideType")),
                            title = sl.optString("title"),
                            subtitle = sl.optString("subtitle"),
                            points = sl.optJSONArray("points").toStringList(),
                            dataLabels = sl.optJSONArray("dataLabels").toStringList(),
                            dataValues = values,
                            leftLabel = sl.optString("leftLabel", "Before"),
                            rightLabel = sl.optString("rightLabel", "After"),
                            locationLabel = sl.optString("locationLabel"),
                            accentHex = sl.optLong("accentHex", 0xFFFFB020)
                        )
                    )
                }
            }
        }

        val verArr = root.optJSONArray("versions")
        val versions = buildList {
            if (verArr != null) {
                for (i in 0 until verArr.length()) {
                    val v = verArr.optJSONObject(i) ?: continue
                    add(
                        ProjectVersionSnapshot(
                            snapshotId = v.optString("snapshotId"),
                            label = v.optString("label"),
                            savedAtMs = v.optLong("savedAtMs"),
                            hook = v.optString("hook"),
                            scriptBody = v.optString("scriptBody"),
                            cta = v.optString("cta"),
                            youtubeTitle = v.optString("youtubeTitle"),
                            captionsCount = v.optInt("captionsCount")
                        )
                    )
                }
            }
        }

        val vaObj = root.optJSONObject("videoAudit")
        val videoAudit = vaObj?.let { a ->
            ImportedVideoAudit(
                fileName = a.optString("fileName"),
                durationMs = a.optLong("durationMs"),
                width = a.optInt("width"),
                height = a.optInt("height"),
                suggestions = a.optJSONArray("suggestions").toStringList(),
                trimRecommendation = a.optString("trimRecommendation"),
                pacingNote = a.optString("pacingNote"),
                subtitleFixes = a.optString("subtitleFixes"),
                audioImprovement = a.optString("audioImprovement"),
                copyrightConcern = a.optString("copyrightConcern")
            )
        }

        val thObj = root.optJSONObject("thumbnailConfig")
        val thumbnailConfig = if (thObj != null) {
            ThumbnailConfig(
                headlineText = thObj.optString("headlineText"),
                subLabel = thObj.optString("subLabel"),
                badgeText = thObj.optString("badgeText", "EXCLUSIVE"),
                accentHex = thObj.optLong("accentHex", 0xFFFFB020),
                bgTopHex = thObj.optLong("bgTopHex", 0xFF141B29),
                bgBottomHex = thObj.optLong("bgBottomHex", 0xFF090C12),
                subjectImageFileName = thObj.optString("subjectImageFileName"),
                foregroundImageFileName = thObj.optString("foregroundImageFileName"),
                templateIndex = thObj.optInt("templateIndex", 0),
                aspectMode = thObj.optString("aspectMode", "16:9"),
                showRedArrow = thObj.optBoolean("showRedArrow", false),
                showHighlightCircle = thObj.optBoolean("showHighlightCircle", false),
                showFireBadge = thObj.optBoolean("showFireBadge", false),
                show4kBadge = thObj.optBoolean("show4kBadge", true),
                strokeColorHex = thObj.optLong("strokeColorHex", 0xFF000000)
            )
        } else ThumbnailConfig()

        return ProjectWorkspaceData(
            shortId = shortId,
            presentationStyle = PresentationStyle.safeValueOf(root.optString("presentationStyle")),
            customStyleName = root.optString("customStyleName"),
            tamilRegister = TamilRegister.safeValueOf(root.optString("tamilRegister")),
            eightPartScript = eightPart,
            researchBrief = researchBrief,
            storyboard = storyboard,
            storyboardApproved = root.optBoolean("storyboardApproved", false),
            slides = slides,
            versions = versions,
            bilingualSiblingId = root.optString("bilingualSiblingId"),
            bilingualRole = root.optString("bilingualRole"),
            importedVideoFileName = root.optString("importedVideoFileName"),
            importedVideoTrimStartMs = root.optLong("importedVideoTrimStartMs", 0L),
            importedVideoTrimEndMs = root.optLong("importedVideoTrimEndMs", 0L),
            importedVideoRotateDeg = root.optInt("importedVideoRotateDeg", 0),
            importedVideoCropMode = root.optString("importedVideoCropMode", "FILL"),
            videoAudit = videoAudit,
            thumbnailConfig = thumbnailConfig,
            captionPosition = CaptionPosition.safeValueOf(root.optString("captionPosition")),
            captionFontStyle = CaptionFontStyle.safeValueOf(root.optString("captionFontStyle")),
            lastAutosaveMs = root.optLong("lastAutosaveMs", System.currentTimeMillis())
        )
    }

    private fun JSONArray?.toStringList(): List<String> {
        if (this == null) return emptyList()
        return buildList {
            for (i in 0 until length()) {
                val s = optString(i).trim()
                if (s.isNotBlank()) add(s)
            }
        }
    }
}
