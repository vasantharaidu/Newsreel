package com.example.data

import android.content.Context
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

private val Context.studioPrefsDataStore by preferencesDataStore(name = "newsreel_studio_prefs")

class StudioRepository(
    private val db: FirebaseFirestore,
    private val context: Context? = null,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        ),
        context = context.applicationContext
    )

    private val channelHandleKey = stringPreferencesKey("channel_handle")
    private val preferredLanguageKey = stringPreferencesKey("preferred_language")
    private val elevenLabsKeyKey = stringPreferencesKey("elevenlabs_user_api_key")
    private val brandLogoKey = stringPreferencesKey("brand_logo_file_name")
    private val brandTemplateKey = stringPreferencesKey("brand_default_template")
    private val brandAccentKey = stringPreferencesKey("brand_default_accent")
    private val brandBadgeKey = stringPreferencesKey("brand_default_badge")
    private val brandMusicKey = stringPreferencesKey("brand_default_music")
    private val brandWatermarkKey = booleanPreferencesKey("brand_watermark_enabled")
    private val brandAutoApplyKey = booleanPreferencesKey("brand_auto_apply")

    private fun requireUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    val channelHandleFlow: Flow<String> = flow {
        val appContext = context
        if (appContext == null) {
            emit("@NewsReelTamil")
        } else {
            emitAll(
                appContext.studioPrefsDataStore.data.map { prefs ->
                    prefs[channelHandleKey] ?: "@NewsReelTamil"
                }
            )
        }
    }

    suspend fun saveChannelHandle(handle: String) {
        val clean = handle.trim().take(32).ifBlank { "@NewsReelTamil" }
        context?.studioPrefsDataStore?.edit { prefs ->
            prefs[channelHandleKey] = if (clean.startsWith("@")) clean else "@$clean"
        }
    }

    val preferredLanguageFlow: Flow<NewsLanguage> = flow {
        val appContext = context
        if (appContext == null) {
            emit(NewsLanguage.BILINGUAL)
        } else {
            emitAll(
                appContext.studioPrefsDataStore.data.map { prefs ->
                    NewsLanguage.safeValueOf(prefs[preferredLanguageKey])
                }
            )
        }
    }

    suspend fun savePreferredLanguage(language: NewsLanguage) {
        context?.studioPrefsDataStore?.edit { prefs ->
            prefs[preferredLanguageKey] = language.name
        }
    }

    val elevenLabsKeyFlow: Flow<String> = flow {
        val appContext = context
        if (appContext == null) {
            emit("")
        } else {
            emitAll(
                appContext.studioPrefsDataStore.data.map { prefs ->
                    prefs[elevenLabsKeyKey] ?: ""
                }
            )
        }
    }

    suspend fun saveElevenLabsKey(apiKey: String) {
        context?.studioPrefsDataStore?.edit { prefs ->
            prefs[elevenLabsKeyKey] = apiKey.trim().take(200)
        }
    }

    val brandKitFlow: Flow<BrandKitDefaults> = flow {
        val appContext = context
        if (appContext == null) {
            emit(BrandKitDefaults())
        } else {
            emitAll(
                appContext.studioPrefsDataStore.data.map { prefs ->
                    BrandKitDefaults(
                        channelHandle = prefs[channelHandleKey] ?: "@NewsReelTamil",
                        logoFileName = prefs[brandLogoKey] ?: "",
                        defaultTemplate = prefs[brandTemplateKey] ?: NewsTemplate.BREAKING_RED_BANNER.name,
                        defaultAccentColor = prefs[brandAccentKey] ?: CaptionAccentColor.AMBER_GOLD.name,
                        defaultBadgeText = prefs[brandBadgeKey] ?: "BREAKING",
                        defaultMusicTrack = prefs[brandMusicKey] ?: MusicTrack.BREAKING_PULSE.name,
                        watermarkEnabled = prefs[brandWatermarkKey] ?: true,
                        autoApplyToNewShorts = prefs[brandAutoApplyKey] ?: true
                    )
                }
            )
        }
    }

    suspend fun saveBrandKit(kit: BrandKitDefaults) {
        val cleanHandle = kit.channelHandle.trim().take(32).ifBlank { "@NewsReelTamil" }
        val formattedHandle = if (cleanHandle.startsWith("@")) cleanHandle else "@$cleanHandle"
        context?.studioPrefsDataStore?.edit { prefs ->
            prefs[channelHandleKey] = formattedHandle
            prefs[brandLogoKey] = kit.logoFileName.trim().take(200)
            prefs[brandTemplateKey] = kit.templateEnum.name
            prefs[brandAccentKey] = kit.accentEnum.name
            prefs[brandBadgeKey] = kit.defaultBadgeText.trim().take(20)
            prefs[brandMusicKey] = kit.musicEnum.name
            prefs[brandWatermarkKey] = kit.watermarkEnabled
            prefs[brandAutoApplyKey] = kit.autoApplyToNewShorts
        }
    }

    fun observeShorts(userId: String): Flow<List<ShortProject>> {
        val path = "users/$userId/shorts"
        return db.collection("users").document(userId).collection("shorts")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ShortProject::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeVoiceProfiles(userId: String): Flow<List<VoiceProfile>> {
        val path = "users/$userId/voice_profiles"
        return db.collection("users").document(userId).collection("voice_profiles")
            .orderBy("updatedAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    VoiceProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    fun observeExports(userId: String): Flow<List<ExportRecord>> {
        val path = "users/$userId/exports"
        return db.collection("users").document(userId).collection("exports")
            .orderBy("createdAt", Query.Direction.DESCENDING)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(
                    ExportRecord::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                )
            }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(firestoreError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    suspend fun createShort(short: ShortProject): Result<String> {
        var docPath = "users/${short.userId.ifBlank { "unknown" }}/shorts"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("shorts").document()
            docPath = docRef.path

            val captionsMaps = short.captions.take(200).map { seg ->
                buildMap<String, Any> {
                    put("startMs", seg.startMs.coerceAtLeast(0L))
                    put("endMs", seg.endMs.coerceAtLeast(seg.startMs + 100L))
                    put("text", seg.text.take(200))
                    put("accentWord", seg.accentWord.take(60))
                    if (seg.speaker.isNotBlank()) put("speaker", seg.speaker.take(32))
                    if (seg.speakerColorHex != 0L) put("speakerColorHex", seg.speakerColorHex)
                }
            }

            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "title" to short.title.trim().take(140).ifBlank { "Untitled News Video" },
                "sourceHeadline" to short.sourceHeadline.trim().take(300).ifBlank { "News Update" },
                "sourceUrl" to short.sourceUrl.trim().take(500).takeIf { it.isNotBlank() },
                "sourceName" to short.sourceName.trim().take(120).takeIf { it.isNotBlank() },
                "sourceAuthor" to short.sourceAuthor.trim().take(120).takeIf { it.isNotBlank() },
                "sourcePublishedLabel" to short.sourcePublishedLabel.trim().take(80).takeIf { it.isNotBlank() },
                "sourceImageUrl" to short.sourceImageUrl.trim().take(600).takeIf { it.startsWith("https://") },
                "sourceImageCredit" to short.sourceImageCredit.trim().take(240).takeIf { it.isNotBlank() },
                "videoFormatMode" to when (short.videoFormatMode) {
                    "FULL" -> "FULL"
                    "NEWSLINE" -> "NEWSLINE"
                    else -> "SHORT"
                },
                "language" to short.languageEnum.name,
                "category" to short.category.trim().take(60).ifBlank { "Breaking" },
                "hook" to short.hook.trim().take(800),
                "scriptBody" to short.scriptBody.trim().take(25_000).ifBlank { short.sourceHeadline.take(300) },
                "cta" to short.cta.trim().take(600),
                "youtubeTitle" to short.youtubeTitle.trim().take(120).ifBlank { short.title.take(120) },
                "youtubeDescription" to short.youtubeDescription.trim().take(4000),
                "hashtags" to short.hashtags.take(15),
                "backgroundPreset" to short.presetEnum.name,
                "captions" to captionsMaps,
                "editConfig" to short.editConfig.toFirestoreMap(),
                "voiceProfileId" to short.voiceProfileId.takeIf { it.isNotBlank() },
                "localVoiceoverReady" to short.localVoiceoverReady,
                "audioFileName" to short.audioFileName.takeIf { it.isNotBlank() },
                "audioDurationMs" to short.audioDurationMs.coerceIn(0L, 1_200_000L),
                "thumbnailHook" to short.thumbnailHook.take(120).takeIf { it.isNotBlank() },
                "status" to short.statusEnum.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateShort(shortId: String, updates: Map<String, Any?>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shorts/$shortId"
        return try {
            val uid = requireUserId()
            require(shortId.isNotBlank()) { "Short ID is required" }
            val docRef = db.collection("users").document(uid).collection("shorts").document(shortId)
            docPath = docRef.path
            val safeUpdates = updates.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>
            docRef.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteShort(shortId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/shorts/$shortId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("shorts").document(shortId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun createVoiceProfile(profile: VoiceProfile): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voice_profiles"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("voice_profiles").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "displayName" to profile.displayName.trim().take(80).ifBlank { "My Voice" },
                "provider" to profile.providerEnum.name,
                "preferredLanguage" to profile.languageEnum.name,
                "elevenLabsVoiceId" to profile.elevenLabsVoiceId.take(128).takeIf { it.isNotBlank() },
                "sampleFileName" to profile.sampleFileName.take(200).takeIf { it.isNotBlank() },
                "sampleLocalUri" to profile.sampleLocalUri.take(500).takeIf { it.isNotBlank() },
                "errorNote" to profile.errorNote.take(300).takeIf { it.isNotBlank() },
                "stability" to profile.stability.coerceIn(0.0, 1.0),
                "similarityBoost" to profile.similarityBoost.coerceIn(0.0, 1.0),
                "sampleDurationMs" to profile.sampleDurationMs.coerceIn(0L, 300_000L),
                "status" to profile.statusEnum.name,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateVoiceProfile(profileId: String, updates: Map<String, Any?>): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voice_profiles/$profileId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("voice_profiles").document(profileId)
            docPath = docRef.path
            val safeUpdates = updates.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null } as Map<String, Any>
            docRef.update(safeUpdates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceProfile(profileId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/voice_profiles/$profileId"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("voice_profiles").document(profileId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun logExportRecord(record: ExportRecord): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/exports"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid).collection("exports").document()
            docPath = docRef.path
            val payload = mutableMapOf<String, Any?>(
                "userId" to uid,
                "shortId" to record.shortId,
                "formatKey" to record.formatEnum.name,
                "width" to record.width.coerceIn(240L, 3840L),
                "height" to record.height.coerceIn(240L, 3840L),
                "durationMs" to record.durationMs.coerceIn(0L, 1_200_000L),
                "fileName" to record.fileName.take(200),
                "srtFileName" to record.srtFileName.take(200).takeIf { it.isNotBlank() },
                "vttFileName" to record.vttFileName.take(200).takeIf { it.isNotBlank() },
                "mediaStoreUri" to record.mediaStoreUri.take(500).takeIf { it.isNotBlank() },
                "fileSizeBytes" to record.fileSizeBytes.coerceIn(0L, 500_000_000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    fun observeCrashLogs(userId: String): Flow<List<CrashLogEntry>> =
        CrashReporter.observeCloudCrashLogs(db, userId)

    suspend fun uploadPendingCrashLogs(appContext: Context): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.success(0)
        return CrashReporter.uploadPendingCrashes(appContext, db, uid)
    }

    suspend fun clearCrashLogs(appContext: Context): Result<Unit> {
        CrashReporter.clearLocalHistory(appContext)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return CrashReporter.clearCloudCrashLogs(db, uid)
    }

    fun accessApprovalRepository(): AccessApprovalRepository =
        AccessApprovalRepository(db = db, auth = auth)
}
