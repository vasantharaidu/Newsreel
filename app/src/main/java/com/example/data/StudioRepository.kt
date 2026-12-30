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
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map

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

    private val localStore: LocalStudioStore? by lazy {
        context?.applicationContext?.let { LocalStudioStore(it) }
    }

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

    private fun resolveUserId(expectedUserId: String? = null): String {
        val uid = auth.currentUser?.uid ?: expectedUserId
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("User session not found.")
        }
        if (expectedUserId != null && uid != expectedUserId) {
            throw IllegalStateException("Signed-in user changed; refusing cross-user operation.")
        }
        return uid
    }

    private fun requireLocalStore(): LocalStudioStore =
        localStore ?: throw IllegalStateException("Application context is required for local studio storage.")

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

    fun observeShorts(userId: String): Flow<List<ShortProject>> =
        localStore?.observeShorts(userId) ?: flow { emit(emptyList()) }

    fun observeVoiceProfiles(userId: String): Flow<List<VoiceProfile>> =
        localStore?.observeVoiceProfiles(userId) ?: flow { emit(emptyList()) }

    fun observeExports(userId: String): Flow<List<ExportRecord>> =
        localStore?.observeExports(userId) ?: flow { emit(emptyList()) }

    suspend fun createShort(short: ShortProject): Result<String> {
        return try {
            val uid = resolveUserId(short.userId.takeIf { it.isNotBlank() })
            val id = requireLocalStore().createShort(uid, short)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateShort(shortId: String, updates: Map<String, Any?>): Result<Unit> {
        return try {
            require(shortId.isNotBlank()) { "Short ID is required" }
            val uid = resolveUserId()
            requireLocalStore().updateShort(uid, shortId, updates)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteShort(shortId: String): Result<Unit> {
        return try {
            val uid = resolveUserId()
            requireLocalStore().deleteShort(uid, shortId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createVoiceProfile(profile: VoiceProfile): Result<String> {
        return try {
            val uid = resolveUserId(profile.userId.takeIf { it.isNotBlank() })
            val id = requireLocalStore().createVoiceProfile(uid, profile)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun updateVoiceProfile(profileId: String, updates: Map<String, Any?>): Result<Unit> {
        return try {
            val uid = resolveUserId()
            requireLocalStore().updateVoiceProfile(uid, profileId, updates)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteVoiceProfile(profileId: String): Result<Unit> {
        return try {
            val uid = resolveUserId()
            requireLocalStore().deleteVoiceProfile(uid, profileId)
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun logExportRecord(record: ExportRecord): Result<String> {
        return try {
            val uid = resolveUserId(record.userId.takeIf { it.isNotBlank() })
            val id = requireLocalStore().logExportRecord(uid, record)
            Result.success(id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeCrashLogs(userId: String): Flow<List<CrashLogEntry>> =
        CrashReporter.observeCloudCrashLogs(db, userId)

    suspend fun uploadPendingCrashLogs(
        appContext: Context,
        triggerSource: String = CrashAutoRectifier.TRIGGER_STARTUP
    ): Result<Int> {
        val uid = auth.currentUser?.uid ?: return Result.success(0)
        return CrashReporter.uploadPendingCrashes(appContext, db, uid, triggerSource)
    }

    suspend fun reconcileCloudCrashLog(
        appContext: Context,
        entry: CrashLogEntry,
        triggerSource: String = CrashAutoRectifier.TRIGGER_CLOUD_RECONCILE
    ): Result<CrashLogEntry> {
        val uid = auth.currentUser?.uid ?: return Result.success(entry)
        return CrashReporter.reconcileCloudCrashLog(appContext, db, uid, entry, triggerSource)
    }

    suspend fun clearCrashLogs(appContext: Context): Result<Unit> {
        CrashReporter.clearLocalHistory(appContext)
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return CrashReporter.clearCloudCrashLogs(db, uid)
    }

    fun accessApprovalRepository(): AccessApprovalRepository =
        AccessApprovalRepository(db = db, auth = auth)
}
