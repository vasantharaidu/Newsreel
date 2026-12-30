package com.example.data

import android.content.Context
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.util.Date
import java.util.UUID

/**
 * Device-local atomic JSON repository for all user-generated content:
 * ShortProjects (scripts, captions, edit configs), VoiceProfiles, and ExportRecords.
 * None of these user-generated records are sent to or stored in Firestore.
 */
class LocalStudioStore(private val context: Context) {

    private val lock = Any()
    private val activeFlowsByUser = mutableMapOf<String, UserLocalFlows>()

    private data class UserLocalFlows(
        val shorts: MutableStateFlow<List<ShortProject>>,
        val voiceProfiles: MutableStateFlow<List<VoiceProfile>>,
        val exports: MutableStateFlow<List<ExportRecord>>
    )

    private fun userDir(userId: String): File {
        val safeUid = userId.replace(Regex("[^a-zA-Z0-9_-]"), "_").ifBlank { "local_user" }
        return File(File(context.filesDir, "local_studio"), safeUid).apply { mkdirs() }
    }

    private fun shortsFile(userId: String): File = File(userDir(userId), "shorts.json")
    private fun voiceProfilesFile(userId: String): File = File(userDir(userId), "voice_profiles.json")
    private fun exportsFile(userId: String): File = File(userDir(userId), "exports.json")

    private fun flowsFor(userId: String): UserLocalFlows = synchronized(lock) {
        activeFlowsByUser.getOrPut(userId) {
            UserLocalFlows(
                shorts = MutableStateFlow(readShortsFromDisk(userId)),
                voiceProfiles = MutableStateFlow(readVoiceProfilesFromDisk(userId)),
                exports = MutableStateFlow(readExportsFromDisk(userId))
            )
        }
    }

    fun observeShorts(userId: String): Flow<List<ShortProject>> = flowsFor(userId).shorts.asStateFlow()

    fun observeVoiceProfiles(userId: String): Flow<List<VoiceProfile>> = flowsFor(userId).voiceProfiles.asStateFlow()

    fun observeExports(userId: String): Flow<List<ExportRecord>> = flowsFor(userId).exports.asStateFlow()

    fun createShort(userId: String, short: ShortProject): String {
        val id = short.id.ifBlank { "short_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
        val nowMs = System.currentTimeMillis()
        val nowTs = Timestamp(Date(nowMs))
        val entry = short.copy(
            id = id,
            userId = userId,
            title = short.title.trim().take(140).ifBlank { "Untitled News Video" },
            sourceHeadline = short.sourceHeadline.trim().take(300).ifBlank { "News Update" },
            scriptBody = short.scriptBody.trim().take(25_000).ifBlank { short.sourceHeadline.take(300) },
            youtubeTitle = short.youtubeTitle.trim().take(120).ifBlank { short.title.take(120) },
            createdAt = short.createdAt ?: nowTs,
            updatedAt = nowTs
        )
        synchronized(lock) {
            val flows = flowsFor(userId)
            val updated = listOf(entry) + flows.shorts.value.filterNot { it.id == id }
            writeShortsToDisk(userId, updated)
            flows.shorts.value = updated
        }
        return id
    }

    fun updateShort(userId: String, shortId: String, updates: Map<String, Any?>) {
        synchronized(lock) {
            val flows = flowsFor(userId)
            val current = flows.shorts.value
            val idx = current.indexOfFirst { it.id == shortId }
            if (idx < 0) return
            val existing = current[idx]
            val updatedItem = applyShortUpdates(existing, updates).copy(
                updatedAt = Timestamp(Date(System.currentTimeMillis()))
            )
            val next = current.toMutableList().apply {
                set(idx, updatedItem)
            }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
            writeShortsToDisk(userId, next)
            flows.shorts.value = next
        }
    }

    fun deleteShort(userId: String, shortId: String) {
        synchronized(lock) {
            val flows = flowsFor(userId)
            val next = flows.shorts.value.filterNot { it.id == shortId }
            writeShortsToDisk(userId, next)
            flows.shorts.value = next
        }
    }

    fun createVoiceProfile(userId: String, profile: VoiceProfile): String {
        val id = profile.id.ifBlank { "voice_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
        val nowTs = Timestamp(Date(System.currentTimeMillis()))
        val entry = profile.copy(
            id = id,
            userId = userId,
            displayName = profile.displayName.trim().take(80).ifBlank { "My Voice" },
            createdAt = profile.createdAt ?: nowTs,
            updatedAt = nowTs
        )
        synchronized(lock) {
            val flows = flowsFor(userId)
            val next = listOf(entry) + flows.voiceProfiles.value.filterNot { it.id == id }
            writeVoiceProfilesToDisk(userId, next)
            flows.voiceProfiles.value = next
        }
        return id
    }

    fun updateVoiceProfile(userId: String, profileId: String, updates: Map<String, Any?>) {
        synchronized(lock) {
            val flows = flowsFor(userId)
            val current = flows.voiceProfiles.value
            val idx = current.indexOfFirst { it.id == profileId }
            if (idx < 0) return
            val existing = current[idx]
            val updatedItem = applyVoiceProfileUpdates(existing, updates).copy(
                updatedAt = Timestamp(Date(System.currentTimeMillis()))
            )
            val next = current.toMutableList().apply { set(idx, updatedItem) }
            writeVoiceProfilesToDisk(userId, next)
            flows.voiceProfiles.value = next
        }
    }

    fun deleteVoiceProfile(userId: String, profileId: String) {
        synchronized(lock) {
            val flows = flowsFor(userId)
            val next = flows.voiceProfiles.value.filterNot { it.id == profileId }
            writeVoiceProfilesToDisk(userId, next)
            flows.voiceProfiles.value = next
        }
    }

    fun logExportRecord(userId: String, record: ExportRecord): String {
        val id = record.id.ifBlank { "exp_${System.currentTimeMillis()}_${UUID.randomUUID().toString().take(6)}" }
        val nowTs = Timestamp(Date(System.currentTimeMillis()))
        val entry = record.copy(
            id = id,
            userId = userId,
            createdAt = record.createdAt ?: nowTs,
            updatedAt = nowTs
        )
        synchronized(lock) {
            val flows = flowsFor(userId)
            val next = (listOf(entry) + flows.exports.value.filterNot { it.id == id }).take(100)
            writeExportsToDisk(userId, next)
            flows.exports.value = next
        }
        return id
    }

    /**
     * Repairs malformed local JSON files and purges stale temp files if a crash occurred mid-write.
     * Called automatically by CrashAutoRectifier.
     */
    fun validateAndRepairAllLocalStores(): List<String> {
        val actions = mutableListOf<String>()
        val root = File(context.filesDir, "local_studio")
        if (!root.exists()) return actions
        root.listFiles()?.filter { it.isDirectory }?.forEach { dir ->
            dir.listFiles()?.filter { it.name.startsWith("tmp_") }?.forEach { tmp ->
                if (tmp.delete()) actions.add("Cleaned stale temp file ${tmp.name}")
            }
            listOf("shorts.json", "voice_profiles.json", "exports.json").forEach { name ->
                val f = File(dir, name)
                if (f.exists()) {
                    val valid = runCatching { JSONArray(f.readText()) }.isSuccess
                    if (!valid) {
                        val backup = File(dir, "${name}.corrupt_${System.currentTimeMillis()}.bak")
                        f.renameTo(backup)
                        f.writeText("[]")
                        actions.add("Repaired corrupt local $name (backed up)")
                    }
                }
            }
        }
        return actions
    }

    private fun applyShortUpdates(existing: ShortProject, updates: Map<String, Any?>): ShortProject {
        var s = existing
        updates["title"]?.let { s = s.copy(title = it.toString().take(140)) }
        updates["sourceHeadline"]?.let { s = s.copy(sourceHeadline = it.toString().take(300)) }
        updates["sourceUrl"]?.let { s = s.copy(sourceUrl = it.toString().take(500)) }
        updates["sourceName"]?.let { s = s.copy(sourceName = it.toString().take(120)) }
        updates["sourceAuthor"]?.let { s = s.copy(sourceAuthor = it.toString().take(120)) }
        updates["sourcePublishedLabel"]?.let { s = s.copy(sourcePublishedLabel = it.toString().take(80)) }
        updates["sourceImageUrl"]?.let { s = s.copy(sourceImageUrl = it.toString().take(600)) }
        updates["sourceImageCredit"]?.let { s = s.copy(sourceImageCredit = it.toString().take(240)) }
        updates["videoFormatMode"]?.let { s = s.copy(videoFormatMode = it.toString()) }
        updates["language"]?.let { s = s.copy(language = it.toString()) }
        updates["category"]?.let { s = s.copy(category = it.toString().take(60)) }
        updates["hook"]?.let { s = s.copy(hook = it.toString().take(800)) }
        updates["scriptBody"]?.let { s = s.copy(scriptBody = it.toString().take(25_000)) }
        updates["cta"]?.let { s = s.copy(cta = it.toString().take(600)) }
        updates["youtubeTitle"]?.let { s = s.copy(youtubeTitle = it.toString().take(120)) }
        updates["youtubeDescription"]?.let { s = s.copy(youtubeDescription = it.toString().take(4000)) }
        updates["backgroundPreset"]?.let { s = s.copy(backgroundPreset = it.toString()) }
        updates["voiceProfileId"]?.let { s = s.copy(voiceProfileId = it.toString().take(128)) }
        updates["localVoiceoverReady"]?.let { if (it is Boolean) s = s.copy(localVoiceoverReady = it) }
        updates["audioFileName"]?.let { s = s.copy(audioFileName = it.toString().take(200)) }
        updates["audioDurationMs"]?.let { if (it is Number) s = s.copy(audioDurationMs = it.toLong().coerceIn(0L, 1_200_000L)) }
        updates["thumbnailHook"]?.let { s = s.copy(thumbnailHook = it.toString().take(120)) }
        updates["status"]?.let { s = s.copy(status = it.toString()) }
        (updates["hashtags"] as? List<*>)?.let { list ->
            s = s.copy(hashtags = list.mapNotNull { it?.toString() }.take(15))
        }
        (updates["captions"] as? List<*>)?.let { list ->
            val segs = list.mapNotNull { item ->
                when (item) {
                    is CaptionSegment -> item
                    is Map<*, *> -> CaptionSegment(
                        startMs = (item["startMs"] as? Number)?.toLong() ?: 0L,
                        endMs = (item["endMs"] as? Number)?.toLong() ?: 3000L,
                        text = item["text"]?.toString().orEmpty(),
                        accentWord = item["accentWord"]?.toString().orEmpty(),
                        speaker = item["speaker"]?.toString().orEmpty(),
                        speakerColorHex = (item["speakerColorHex"] as? Number)?.toLong() ?: 0L
                    )
                    else -> null
                }
            }
            s = s.copy(captions = segs)
        }
        updates["editConfig"]?.let { raw ->
            when (raw) {
                is VideoEditConfig -> s = s.copy(editConfig = raw)
                is Map<*, *> -> s = s.copy(editConfig = editConfigFromMap(raw, s.editConfig))
            }
        }
        return s
    }

    private fun applyVoiceProfileUpdates(existing: VoiceProfile, updates: Map<String, Any?>): VoiceProfile {
        var v = existing
        updates["displayName"]?.let { v = v.copy(displayName = it.toString().take(80)) }
        updates["preferredLanguage"]?.let { v = v.copy(preferredLanguage = it.toString()) }
        updates["elevenLabsVoiceId"]?.let { v = v.copy(elevenLabsVoiceId = it.toString().take(128)) }
        updates["sampleFileName"]?.let { v = v.copy(sampleFileName = it.toString().take(200)) }
        updates["sampleLocalUri"]?.let { v = v.copy(sampleLocalUri = it.toString().take(500)) }
        updates["errorNote"]?.let { v = v.copy(errorNote = it.toString().take(300)) }
        updates["stability"]?.let { if (it is Number) v = v.copy(stability = it.toDouble().coerceIn(0.0, 1.0)) }
        updates["similarityBoost"]?.let { if (it is Number) v = v.copy(similarityBoost = it.toDouble().coerceIn(0.0, 1.0)) }
        updates["sampleDurationMs"]?.let { if (it is Number) v = v.copy(sampleDurationMs = it.toLong().coerceIn(0L, 300_000L)) }
        updates["status"]?.let { v = v.copy(status = it.toString()) }
        return v
    }

    private fun editConfigFromMap(m: Map<*, *>, base: VideoEditConfig): VideoEditConfig = base.copy(
        layoutStyle = m["layoutStyle"]?.toString() ?: base.layoutStyle,
        templatePreset = m["templatePreset"]?.toString() ?: base.templatePreset,
        captionAnimation = m["captionAnimation"]?.toString() ?: base.captionAnimation,
        sceneMotion = m["sceneMotion"]?.toString() ?: base.sceneMotion,
        transitionStyle = m["transitionStyle"]?.toString() ?: base.transitionStyle,
        colorFilter = m["colorFilter"]?.toString() ?: base.colorFilter,
        badgeText = m["badgeText"]?.toString() ?: base.badgeText,
        captionAccentColor = m["captionAccentColor"]?.toString() ?: base.captionAccentColor,
        musicTrack = m["musicTrack"]?.toString() ?: base.musicTrack,
        customMusicFileName = m["customMusicFileName"]?.toString() ?: base.customMusicFileName,
        musicVolume = (m["musicVolume"] as? Number)?.toDouble() ?: base.musicVolume,
        voiceVolume = (m["voiceVolume"] as? Number)?.toDouble() ?: base.voiceVolume,
        autoDuckMusic = (m["autoDuckMusic"] as? Boolean) ?: base.autoDuckMusic,
        captionScale = (m["captionScale"] as? Number)?.toDouble() ?: base.captionScale,
        playbackSpeed = (m["playbackSpeed"] as? Number)?.toDouble() ?: base.playbackSpeed,
        showTickerBar = (m["showTickerBar"] as? Boolean) ?: base.showTickerBar,
        showProgressBar = (m["showProgressBar"] as? Boolean) ?: base.showProgressBar,
        showWaveform = (m["showWaveform"] as? Boolean) ?: base.showWaveform,
        showSafeZones = (m["showSafeZones"] as? Boolean) ?: base.showSafeZones,
        karaokeCaptions = (m["karaokeCaptions"] as? Boolean) ?: base.karaokeCaptions,
        highPassEnabled = (m["highPassEnabled"] as? Boolean) ?: base.highPassEnabled,
        presenceBoostEnabled = (m["presenceBoostEnabled"] as? Boolean) ?: base.presenceBoostEnabled,
        noiseGateLevel = (m["noiseGateLevel"] as? Number)?.toDouble() ?: base.noiseGateLevel,
        fadeInEnabled = (m["fadeInEnabled"] as? Boolean) ?: base.fadeInEnabled,
        fadeOutEnabled = (m["fadeOutEnabled"] as? Boolean) ?: base.fadeOutEnabled,
        voiceMuted = (m["voiceMuted"] as? Boolean) ?: base.voiceMuted,
        musicMuted = (m["musicMuted"] as? Boolean) ?: base.musicMuted,
        customImageFileName = m["customImageFileName"]?.toString() ?: base.customImageFileName,
        viewerQuestion = m["viewerQuestion"]?.toString() ?: base.viewerQuestion,
        viewerOptionA = m["viewerOptionA"]?.toString() ?: base.viewerOptionA,
        viewerOptionB = m["viewerOptionB"]?.toString() ?: base.viewerOptionB,
        showViewerQuestion = (m["showViewerQuestion"] as? Boolean) ?: base.showViewerQuestion,
        slideshowImagesCsv = m["slideshowImagesCsv"]?.toString() ?: base.slideshowImagesCsv,
        slideshowEnabled = (m["slideshowEnabled"] as? Boolean) ?: base.slideshowEnabled,
        brandLogoFileName = m["brandLogoFileName"]?.toString() ?: base.brandLogoFileName,
        brandWatermarkEnabled = (m["brandWatermarkEnabled"] as? Boolean) ?: base.brandWatermarkEnabled,
        brightnessAdjust = (m["brightnessAdjust"] as? Number)?.toDouble() ?: base.brightnessAdjust,
        contrastAdjust = (m["contrastAdjust"] as? Number)?.toDouble() ?: base.contrastAdjust,
        saturationAdjust = (m["saturationAdjust"] as? Number)?.toDouble() ?: base.saturationAdjust,
        overlayOpacity = (m["overlayOpacity"] as? Number)?.toDouble() ?: base.overlayOpacity,
        introBumperEnabled = (m["introBumperEnabled"] as? Boolean) ?: base.introBumperEnabled,
        outroBumperEnabled = (m["outroBumperEnabled"] as? Boolean) ?: base.outroBumperEnabled,
        showSourceCredit = (m["showSourceCredit"] as? Boolean) ?: base.showSourceCredit,
        photoFitMode = m["photoFitMode"]?.toString() ?: base.photoFitMode,
        photoZoom = (m["photoZoom"] as? Number)?.toDouble() ?: base.photoZoom,
        photoPanX = (m["photoPanX"] as? Number)?.toDouble() ?: base.photoPanX,
        photoPanY = (m["photoPanY"] as? Number)?.toDouble() ?: base.photoPanY,
        vignetteStrength = (m["vignetteStrength"] as? Number)?.toDouble() ?: base.vignetteStrength,
        voiceChangerPreset = m["voiceChangerPreset"]?.toString() ?: base.voiceChangerPreset,
        activeLayoutId = m["activeLayoutId"]?.toString() ?: base.activeLayoutId
    )

    private fun readShortsFromDisk(userId: String): List<ShortProject> {
        val file = shortsFile(userId)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(parseShortJson(o))
                }
            }.sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
        }.getOrDefault(emptyList())
    }

    private fun writeShortsToDisk(userId: String, list: List<ShortProject>) {
        val arr = JSONArray()
        list.forEach { arr.put(serializeShortJson(it)) }
        atomicWrite(shortsFile(userId), arr.toString(2))
    }

    private fun readVoiceProfilesFromDisk(userId: String): List<VoiceProfile> {
        val file = voiceProfilesFile(userId)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        VoiceProfile(
                            id = o.optString("id"),
                            userId = o.optString("userId", userId),
                            displayName = o.optString("displayName"),
                            provider = o.optString("provider", VoiceProvider.PERSONAL_MIC.name),
                            preferredLanguage = o.optString("preferredLanguage", NewsLanguage.BILINGUAL.name),
                            elevenLabsVoiceId = o.optString("elevenLabsVoiceId"),
                            sampleFileName = o.optString("sampleFileName"),
                            sampleLocalUri = o.optString("sampleLocalUri"),
                            errorNote = o.optString("errorNote"),
                            stability = o.optDouble("stability", 0.5),
                            similarityBoost = o.optDouble("similarityBoost", 0.78),
                            sampleDurationMs = o.optLong("sampleDurationMs", 0L),
                            status = o.optString("status", VoiceStatus.READY.name),
                            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
                            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeVoiceProfilesToDisk(userId: String, list: List<VoiceProfile>) {
        val arr = JSONArray()
        list.forEach { v ->
            arr.put(
                JSONObject().apply {
                    put("id", v.id)
                    put("userId", v.userId)
                    put("displayName", v.displayName)
                    put("provider", v.provider)
                    put("preferredLanguage", v.preferredLanguage)
                    put("elevenLabsVoiceId", v.elevenLabsVoiceId)
                    put("sampleFileName", v.sampleFileName)
                    put("sampleLocalUri", v.sampleLocalUri)
                    put("errorNote", v.errorNote)
                    put("stability", v.stability)
                    put("similarityBoost", v.similarityBoost)
                    put("sampleDurationMs", v.sampleDurationMs)
                    put("status", v.status)
                    put("createdAtMs", v.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", v.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        atomicWrite(voiceProfilesFile(userId), arr.toString(2))
    }

    private fun readExportsFromDisk(userId: String): List<ExportRecord> {
        val file = exportsFile(userId)
        if (!file.exists()) return emptyList()
        return runCatching {
            val arr = JSONArray(file.readText())
            buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.optJSONObject(i) ?: continue
                    add(
                        ExportRecord(
                            id = o.optString("id"),
                            userId = o.optString("userId", userId),
                            shortId = o.optString("shortId"),
                            formatKey = o.optString("formatKey", YouTubeFormat.SHORTS_9_16.name),
                            width = o.optLong("width", 1080L),
                            height = o.optLong("height", 1920L),
                            durationMs = o.optLong("durationMs", 0L),
                            fileName = o.optString("fileName"),
                            srtFileName = o.optString("srtFileName"),
                            vttFileName = o.optString("vttFileName"),
                            mediaStoreUri = o.optString("mediaStoreUri"),
                            fileSizeBytes = o.optLong("fileSizeBytes", 0L),
                            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
                            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
                        )
                    )
                }
            }
        }.getOrDefault(emptyList())
    }

    private fun writeExportsToDisk(userId: String, list: List<ExportRecord>) {
        val arr = JSONArray()
        list.forEach { e ->
            arr.put(
                JSONObject().apply {
                    put("id", e.id)
                    put("userId", e.userId)
                    put("shortId", e.shortId)
                    put("formatKey", e.formatKey)
                    put("width", e.width)
                    put("height", e.height)
                    put("durationMs", e.durationMs)
                    put("fileName", e.fileName)
                    put("srtFileName", e.srtFileName)
                    put("vttFileName", e.vttFileName)
                    put("mediaStoreUri", e.mediaStoreUri)
                    put("fileSizeBytes", e.fileSizeBytes)
                    put("createdAtMs", e.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                    put("updatedAtMs", e.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
                }
            )
        }
        atomicWrite(exportsFile(userId), arr.toString(2))
    }

    private fun atomicWrite(target: File, content: String) {
        runCatching {
            val dir = target.parentFile ?: return
            if (!dir.exists()) dir.mkdirs()
            val tmp = File(dir, "tmp_${System.currentTimeMillis()}_${target.name}")
            tmp.writeText(content)
            tmp.renameTo(target)
        }
    }

    private fun serializeShortJson(s: ShortProject): JSONObject = JSONObject().apply {
        put("id", s.id)
        put("userId", s.userId)
        put("title", s.title)
        put("sourceHeadline", s.sourceHeadline)
        put("sourceUrl", s.sourceUrl)
        put("sourceName", s.sourceName)
        put("sourceAuthor", s.sourceAuthor)
        put("sourcePublishedLabel", s.sourcePublishedLabel)
        put("sourceImageUrl", s.sourceImageUrl)
        put("sourceImageCredit", s.sourceImageCredit)
        put("videoFormatMode", s.videoFormatMode)
        put("language", s.language)
        put("category", s.category)
        put("hook", s.hook)
        put("scriptBody", s.scriptBody)
        put("cta", s.cta)
        put("youtubeTitle", s.youtubeTitle)
        put("youtubeDescription", s.youtubeDescription)
        put("hashtags", JSONArray(s.hashtags))
        put("backgroundPreset", s.backgroundPreset)
        put("captions", JSONArray().apply {
            s.captions.forEach { c ->
                put(
                    JSONObject().apply {
                        put("startMs", c.startMs)
                        put("endMs", c.endMs)
                        put("text", c.text)
                        put("accentWord", c.accentWord)
                        put("speaker", c.speaker)
                        put("speakerColorHex", c.speakerColorHex)
                    }
                )
            }
        })
        put("editConfig", JSONObject().apply {
            s.editConfig.toFirestoreMap().forEach { (k, v) -> put(k, v) }
        })
        put("voiceProfileId", s.voiceProfileId)
        put("localVoiceoverReady", s.localVoiceoverReady)
        put("audioFileName", s.audioFileName)
        put("audioDurationMs", s.audioDurationMs)
        put("thumbnailHook", s.thumbnailHook)
        put("status", s.status)
        put("createdAtMs", s.createdAt?.toDate()?.time ?: System.currentTimeMillis())
        put("updatedAtMs", s.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
    }

    private fun parseShortJson(o: JSONObject): ShortProject {
        val tagsArr = o.optJSONArray("hashtags")
        val hashtags = buildList {
            if (tagsArr != null) {
                for (i in 0 until tagsArr.length()) {
                    val t = tagsArr.optString(i).trim()
                    if (t.isNotBlank()) add(t)
                }
            }
        }
        val capArr = o.optJSONArray("captions")
        val captions = buildList {
            if (capArr != null) {
                for (i in 0 until capArr.length()) {
                    val c = capArr.optJSONObject(i) ?: continue
                    add(
                        CaptionSegment(
                            startMs = c.optLong("startMs", 0L),
                            endMs = c.optLong("endMs", 3000L),
                            text = c.optString("text"),
                            accentWord = c.optString("accentWord"),
                            speaker = c.optString("speaker"),
                            speakerColorHex = c.optLong("speakerColorHex", 0L)
                        )
                    )
                }
            }
        }
        val ecObj = o.optJSONObject("editConfig")
        val editConfig = if (ecObj != null) {
            val map = buildMap<String, Any?> {
                val keys = ecObj.keys()
                while (keys.hasNext()) {
                    val k = keys.next()
                    put(k, ecObj.opt(k))
                }
            }
            editConfigFromMap(map, VideoEditConfig())
        } else VideoEditConfig()

        return ShortProject(
            id = o.optString("id"),
            userId = o.optString("userId"),
            title = o.optString("title"),
            sourceHeadline = o.optString("sourceHeadline"),
            sourceUrl = o.optString("sourceUrl"),
            sourceName = o.optString("sourceName"),
            sourceAuthor = o.optString("sourceAuthor"),
            sourcePublishedLabel = o.optString("sourcePublishedLabel"),
            sourceImageUrl = o.optString("sourceImageUrl"),
            sourceImageCredit = o.optString("sourceImageCredit"),
            videoFormatMode = o.optString("videoFormatMode", "SHORT"),
            language = o.optString("language", NewsLanguage.BILINGUAL.name),
            category = o.optString("category", "Breaking"),
            hook = o.optString("hook"),
            scriptBody = o.optString("scriptBody"),
            cta = o.optString("cta"),
            youtubeTitle = o.optString("youtubeTitle"),
            youtubeDescription = o.optString("youtubeDescription"),
            hashtags = hashtags,
            backgroundPreset = o.optString("backgroundPreset", BackgroundPreset.BREAKING.name),
            captions = captions,
            editConfig = editConfig,
            voiceProfileId = o.optString("voiceProfileId"),
            localVoiceoverReady = o.optBoolean("localVoiceoverReady", false),
            audioFileName = o.optString("audioFileName"),
            audioDurationMs = o.optLong("audioDurationMs", 30_000L),
            thumbnailHook = o.optString("thumbnailHook"),
            status = o.optString("status", ShortStatus.SCRIPT_READY.name),
            createdAt = o.optLong("createdAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) },
            updatedAt = o.optLong("updatedAtMs", 0L).takeIf { it > 0L }?.let { Timestamp(Date(it)) }
        )
    }
}
