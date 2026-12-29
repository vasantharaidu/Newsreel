package com.example.ui.viewmodel

import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AccessApprovalRepository
import com.example.data.AccessRequest
import com.example.data.AccessStatus
import com.example.data.AppReleaseInfo
import com.example.data.AppUpdateInstallReceiver
import com.example.data.AppUpdateInstallStatus
import com.example.data.AppUpdateService
import com.example.data.AudioRecorderHelper
import com.example.data.AutoVoiceRouter
import com.example.data.BackgroundMusicEngine
import com.example.data.BackgroundPreset
import com.example.data.BrandKitDefaults
import com.example.data.BroadcastAudioMixer
import com.example.data.BroadcastMixConfig
import com.example.data.BroadcastMixResult
import com.example.data.CaptionSegment
import com.example.data.CharacterCastAssignment
import com.example.data.CloneServerConfig
import com.example.data.ComedySkitPack
import com.example.data.CopyrightFreeImageService
import com.example.data.CopyrightGuardService
import com.example.data.CopyrightReport
import com.example.data.CrashLogEntry
import com.example.data.CrashReporter
import com.example.data.ElevenLabsVoiceItem
import com.example.data.ElevenLabsVoiceService
import com.example.data.EngineAvailabilityStatus
import com.example.data.ExportRecord
import com.example.data.MatchedVoiceSignature
import com.example.data.MusicTrack
import com.example.data.NeuralVoiceCatalog
import com.example.data.NeuralVoiceEngine
import com.example.data.NeuralVoiceOption
import com.example.data.NewsArticle
import com.example.data.NewsFeedRepository
import com.example.data.NewsLanguage
import com.example.data.RenderedBundle
import com.example.data.SafeRealPhoto
import com.example.data.SelfHostedCloneClient
import com.example.data.ShortProject
import com.example.data.ShortStatus
import com.example.data.ShortsAiService
import com.example.data.SkitAudioStitcher
import com.example.data.StitchedAudioResult
import com.example.data.StudioRepository
import com.example.data.SyncedLineTiming
import com.example.data.UiState
import com.example.data.VideoEditConfig
import com.example.data.VoiceProfile
import com.example.data.VoiceProvider
import com.example.data.VoiceSampleMatcher
import com.example.data.VoiceStatus
import com.example.data.NewsTemplate
import com.example.data.RetentionScorecard
import com.example.data.ShortsLengthPreset
import com.example.data.SyncAccountManager
import com.example.data.SyncAccountState
import com.example.data.CaptionAccentColor
import com.example.data.VideoFormatMode
import com.example.data.VideoLayoutStyle
import com.example.data.YouTubeChannelInfo
import com.example.data.YouTubeFormat
import com.example.data.YouTubeHookStyle
import com.example.data.YouTubeTrendEngine
import com.example.data.YouTubeUploadResult
import com.example.data.YouTubeUploadService
import com.example.data.YouTubeVideoRenderer
import androidx.credentials.CredentialManager
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

private const val TAG = "StudioViewModel"
private const val STOP_TIMEOUT_MS = 5000L

class StudioViewModel(
    private val appContext: Context,
    private val repository: StudioRepository,
    val currentUserId: String,
    private val newsRepo: NewsFeedRepository = NewsFeedRepository(),
    private val aiService: ShortsAiService = ShortsAiService(),
    val voiceService: ElevenLabsVoiceService = ElevenLabsVoiceService(),
    private val copyrightService: CopyrightGuardService = CopyrightGuardService(),
    private val safePhotoService: CopyrightFreeImageService = CopyrightFreeImageService(),
    private val videoRenderer: YouTubeVideoRenderer = YouTubeVideoRenderer(appContext),
    val youTubeUploadService: YouTubeUploadService = YouTubeUploadService(),
    private val appUpdateService: AppUpdateService = AppUpdateService(),
    val syncAccountManager: SyncAccountManager = SyncAccountManager(appContext)
) : ViewModel() {

    private val audioHelper = AudioRecorderHelper(appContext)
    private val neuralVoiceEngine = NeuralVoiceEngine(appContext, audioHelper)
    private val voiceSampleMatcher = VoiceSampleMatcher(appContext)
    private val cloneClient = SelfHostedCloneClient(appContext)
    private var ampJob: Job? = null
    private var musicPreviewJob: Job? = null

    val isRecording: StateFlow<Boolean> = audioHelper.isRecording
    val isPlayingAudio: StateFlow<Boolean> = audioHelper.isPlaying
    val micAmplitude: StateFlow<Float> = audioHelper.amplitude

    val shortsState: StateFlow<UiState<List<ShortProject>>> = repository.observeShorts(currentUserId)
        .map<List<ShortProject>, UiState<List<ShortProject>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing shorts", fsError ?: error)
            emit(UiState.Error((fsError ?: error).message ?: "Failed to load shorts."))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val voiceProfilesState: StateFlow<UiState<List<VoiceProfile>>> =
        repository.observeVoiceProfiles(currentUserId)
            .map<List<VoiceProfile>, UiState<List<VoiceProfile>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing voice profiles", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load voice profiles."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val exportsState: StateFlow<UiState<List<ExportRecord>>> =
        repository.observeExports(currentUserId)
            .map<List<ExportRecord>, UiState<List<ExportRecord>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                Log.w(TAG, "Error observing exports", fsError ?: error)
                emit(UiState.Error((fsError ?: error).message ?: "Failed to load exports."))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), UiState.Loading)

    val channelHandle: StateFlow<String> = repository.channelHandleFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "@NewsReelTamil")

    val brandKit: StateFlow<BrandKitDefaults> = repository.brandKitFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), BrandKitDefaults())

    val elevenLabsUserKey: StateFlow<String> = repository.elevenLabsKeyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), "")

    private val _selectedLanguage = MutableStateFlow(NewsLanguage.BILINGUAL)
    val selectedLanguage: StateFlow<NewsLanguage> = _selectedLanguage.asStateFlow()

    private val _newsState = MutableStateFlow<UiState<List<NewsArticle>>>(UiState.Loading)
    val newsState: StateFlow<UiState<List<NewsArticle>>> = _newsState.asStateFlow()

    private val _activeShortId = MutableStateFlow<String?>(null)
    val activeShortId: StateFlow<String?> = _activeShortId.asStateFlow()

    private val _isGeneratingScript = MutableStateFlow(false)
    val isGeneratingScript: StateFlow<Boolean> = _isGeneratingScript.asStateFlow()

    private val _isCloningVoice = MutableStateFlow(false)
    val isCloningVoice: StateFlow<Boolean> = _isCloningVoice.asStateFlow()

    private val _isSynthesizingVoice = MutableStateFlow(false)
    val isSynthesizingVoice: StateFlow<Boolean> = _isSynthesizingVoice.asStateFlow()

    private val _isPreviewingMusic = MutableStateFlow(false)
    val isPreviewingMusic: StateFlow<Boolean> = _isPreviewingMusic.asStateFlow()

    private val _isExporting = MutableStateFlow(false)
    val isExporting: StateFlow<Boolean> = _isExporting.asStateFlow()

    private val _exportProgress = MutableStateFlow<Map<YouTubeFormat, Float>>(emptyMap())
    val exportProgress: StateFlow<Map<YouTubeFormat, Float>> = _exportProgress.asStateFlow()

    private val _recentBundles = MutableStateFlow<List<RenderedBundle>>(emptyList())
    val recentBundles: StateFlow<List<RenderedBundle>> = _recentBundles.asStateFlow()

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _lastPickedSample = MutableStateFlow<Pair<File, Long>?>(null)
    val lastPickedSample: StateFlow<Pair<File, Long>?> = _lastPickedSample.asStateFlow()

    private val _isCheckingCopyright = MutableStateFlow(false)
    val isCheckingCopyright: StateFlow<Boolean> = _isCheckingCopyright.asStateFlow()

    private val _copyrightReport = MutableStateFlow<CopyrightReport?>(null)
    val copyrightReport: StateFlow<CopyrightReport?> = _copyrightReport.asStateFlow()

    private val _safePhotosState = MutableStateFlow<UiState<List<SafeRealPhoto>>>(UiState.Success(emptyList()))
    val safePhotosState: StateFlow<UiState<List<SafeRealPhoto>>> = _safePhotosState.asStateFlow()

    private val _isApplyingSafePhoto = MutableStateFlow(false)
    val isApplyingSafePhoto: StateFlow<Boolean> = _isApplyingSafePhoto.asStateFlow()

    private val _elevenLabsVoicesState =
        MutableStateFlow<UiState<List<ElevenLabsVoiceItem>>>(UiState.Success(emptyList()))
    val elevenLabsVoicesState: StateFlow<UiState<List<ElevenLabsVoiceItem>>> =
        _elevenLabsVoicesState.asStateFlow()

    private val _isGeneratingFreeTts = MutableStateFlow(false)
    val isGeneratingFreeTts: StateFlow<Boolean> = _isGeneratingFreeTts.asStateFlow()

    private val _isBuildingSlideshow = MutableStateFlow(false)
    val isBuildingSlideshow: StateFlow<Boolean> = _isBuildingSlideshow.asStateFlow()

    // OAuth access token strictly held in memory only — never persisted or logged.
    private var youTubeAccessToken: String? = null

    private val _youTubeChannel = MutableStateFlow<YouTubeChannelInfo?>(null)
    val youTubeChannel: StateFlow<YouTubeChannelInfo?> = _youTubeChannel.asStateFlow()

    private val _isUploadingToYouTube = MutableStateFlow(false)
    val isUploadingToYouTube: StateFlow<Boolean> = _isUploadingToYouTube.asStateFlow()

    private val _youTubeUploadProgress = MutableStateFlow(0f)
    val youTubeUploadProgress: StateFlow<Float> = _youTubeUploadProgress.asStateFlow()

    private val _lastYouTubeUpload = MutableStateFlow<YouTubeUploadResult?>(null)
    val lastYouTubeUpload: StateFlow<YouTubeUploadResult?> = _lastYouTubeUpload.asStateFlow()

    private val _youTubeError = MutableStateFlow<String?>(null)
    val youTubeError: StateFlow<String?> = _youTubeError.asStateFlow()

    private val _showUpdateDialog = MutableStateFlow(false)
    val showUpdateDialog: StateFlow<Boolean> = _showUpdateDialog.asStateFlow()

    private val _isCheckingUpdate = MutableStateFlow(false)
    val isCheckingUpdate: StateFlow<Boolean> = _isCheckingUpdate.asStateFlow()

    private val _updateReleaseInfo = MutableStateFlow<AppReleaseInfo?>(null)
    val updateReleaseInfo: StateFlow<AppReleaseInfo?> = _updateReleaseInfo.asStateFlow()

    private val _updateError = MutableStateFlow<String?>(null)
    val updateError: StateFlow<String?> = _updateError.asStateFlow()

    val updateInstallStatus: StateFlow<AppUpdateInstallStatus> = AppUpdateInstallReceiver.status

    private var updateInstallJob: Job? = null

    val syncAccountState: StateFlow<SyncAccountState> = syncAccountManager.state

    // --- Neural Broadcast Voice, Auto-Casting & Smart Audio Mixing State ---
    private val _autoCastEnabled = MutableStateFlow(true)
    val autoCastEnabled: StateFlow<Boolean> = _autoCastEnabled.asStateFlow()

    private val _voiceOverridesBySpeaker = MutableStateFlow<Map<String, NeuralVoiceOption>>(emptyMap())
    val voiceOverridesBySpeaker: StateFlow<Map<String, NeuralVoiceOption>> = _voiceOverridesBySpeaker.asStateFlow()

    private val _customSkitText = MutableStateFlow("")
    val customSkitText: StateFlow<String> = _customSkitText.asStateFlow()

    private val _useCustomSkit = MutableStateFlow(false)
    val useCustomSkit: StateFlow<Boolean> = _useCustomSkit.asStateFlow()

    private val _dialoguePace = MutableStateFlow(1.06f)
    val dialoguePace: StateFlow<Float> = _dialoguePace.asStateFlow()

    private val _turnPauseMs = MutableStateFlow(280)
    val turnPauseMs: StateFlow<Int> = _turnPauseMs.asStateFlow()

    private val _broadcastMixConfig = MutableStateFlow(BroadcastMixConfig())
    val broadcastMixConfig: StateFlow<BroadcastMixConfig> = _broadcastMixConfig.asStateFlow()

    private val _isPreviewingVoiceId = MutableStateFlow<String?>(null)
    val isPreviewingVoiceId: StateFlow<String?> = _isPreviewingVoiceId.asStateFlow()

    private val _isRenderingMasterBroadcast = MutableStateFlow(false)
    val isRenderingMasterBroadcast: StateFlow<Boolean> = _isRenderingMasterBroadcast.asStateFlow()

    private val _masterRenderProgress = MutableStateFlow(0f)
    val masterRenderProgress: StateFlow<Float> = _masterRenderProgress.asStateFlow()

    private val _masterRenderStatus = MutableStateFlow("")
    val masterRenderStatus: StateFlow<String> = _masterRenderStatus.asStateFlow()

    private val _lastStitchedResult = MutableStateFlow<StitchedAudioResult?>(null)
    val lastStitchedResult: StateFlow<StitchedAudioResult?> = _lastStitchedResult.asStateFlow()

    private val _lastBroadcastMixResult = MutableStateFlow<BroadcastMixResult?>(null)
    val lastBroadcastMixResult: StateFlow<BroadcastMixResult?> = _lastBroadcastMixResult.asStateFlow()

    // --- Free My Voice Sample Matcher State ---
    private val _voiceSignature = MutableStateFlow(voiceSampleMatcher.loadSavedSignature())
    val voiceSignature: StateFlow<MatchedVoiceSignature?> = _voiceSignature.asStateFlow()

    private val _useMatchedVoiceSignature = MutableStateFlow(voiceSampleMatcher.loadSavedSignature() != null)
    val useMatchedVoiceSignature: StateFlow<Boolean> = _useMatchedVoiceSignature.asStateFlow()

    private val _isRecordingMatcherSample = MutableStateFlow(false)
    val isRecordingMatcherSample: StateFlow<Boolean> = _isRecordingMatcherSample.asStateFlow()

    private val _isAnalyzingSample = MutableStateFlow(false)
    val isAnalyzingSample: StateFlow<Boolean> = _isAnalyzingSample.asStateFlow()

    private val _isPolishingMicAudio = MutableStateFlow(false)
    val isPolishingMicAudio: StateFlow<Boolean> = _isPolishingMicAudio.asStateFlow()

    private val _cloneServerConfig = MutableStateFlow(cloneClient.loadConfig())
    val cloneServerConfig: StateFlow<CloneServerConfig> = _cloneServerConfig.asStateFlow()

    private val _isTestingCloneServer = MutableStateFlow(false)
    val isTestingCloneServer: StateFlow<Boolean> = _isTestingCloneServer.asStateFlow()

    fun getVoiceEngineStatus(): EngineAvailabilityStatus =
        neuralVoiceEngine.checkAvailability()

    val isElevenLabsConfigured: Boolean
        get() = voiceService.isApiKeyConfigured(elevenLabsUserKey.value)

    fun hasAnyElevenLabsKey(): Boolean =
        voiceService.isApiKeyConfigured(elevenLabsUserKey.value)

    private val approvalRepo = repository.accessApprovalRepository()
    val isAdminUser: Boolean = AccessApprovalRepository.isAdminUser(Firebase.auth.currentUser)

    val accessRequestsState: StateFlow<List<AccessRequest>> = approvalRepo.observeAllRequests()
        .catch { emit(emptyList()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS), emptyList())

    private val _localCrashHistory = MutableStateFlow(CrashReporter.loadLocalHistory(appContext))
    private val _pendingCrashCount = MutableStateFlow(CrashReporter.loadPendingCount(appContext))
    val pendingCrashCount: StateFlow<Int> = _pendingCrashCount.asStateFlow()

    private val _isUploadingCrashes = MutableStateFlow(false)
    val isUploadingCrashes: StateFlow<Boolean> = _isUploadingCrashes.asStateFlow()

    val crashLogsState: StateFlow<List<CrashLogEntry>> = combine(
        repository.observeCrashLogs(currentUserId).catch { emit(emptyList()) },
        _localCrashHistory
    ) { cloud, local ->
        val byId = linkedMapOf<String, CrashLogEntry>()
        cloud.forEach { entry ->
            if (entry.id.isNotBlank()) byId[entry.id] = entry.copy(uploadedToCloud = true)
        }
        local.forEach { entry ->
            if (entry.id.isNotBlank() && entry.id !in byId) {
                byId[entry.id] = entry
            }
        }
        byId.values.sortedByDescending { it.occurredAtMs }
    }.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
        CrashReporter.loadLocalHistory(appContext)
    )

    init {
        refreshNews(NewsLanguage.BILINGUAL)
        syncAccountManager.refreshState()
        checkForAppUpdate(openDialogEvenIfUpToDate = false)
        syncPendingCrashLogs(silent = true)
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    fun showToast(msg: String) {
        _toastMessage.value = msg
    }

    fun selectActiveShort(id: String?) {
        _activeShortId.value = id
    }

    fun setFeedLanguage(language: NewsLanguage) {
        _selectedLanguage.value = language
        viewModelScope.launch { repository.savePreferredLanguage(language) }
        refreshNews(language)
    }

    fun saveChannelHandle(handle: String) {
        viewModelScope.launch {
            repository.saveChannelHandle(handle)
            _toastMessage.value = "Channel handle updated"
        }
    }

    fun saveBrandKit(kit: BrandKitDefaults) {
        viewModelScope.launch {
            repository.saveBrandKit(kit)
            _toastMessage.value = "Brand Kit saved as default!"
        }
    }

    fun importBrandLogoFromUri(uri: Uri, onSaved: (String) -> Unit = {}) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imgDir = File(appContext.filesDir, "images").apply { mkdirs() }
                val fileName = "brand_logo_${System.currentTimeMillis()}.jpg"
                val destFile = File(imgDir, fileName)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not open selected logo image")
                val updatedKit = brandKit.value.copy(logoFileName = fileName, watermarkEnabled = true)
                repository.saveBrandKit(updatedKit)
                _toastMessage.value = "Channel logo updated!"
                kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Main) {
                    onSaved(fileName)
                }
            } catch (e: Exception) {
                _toastMessage.value = "Logo import failed: ${e.localizedMessage}"
            }
        }
    }

    fun applyBrandKitToShort(shortId: String, currentConfig: VideoEditConfig) {
        val kit = brandKit.value
        val next = currentConfig.copy(
            templatePreset = kit.defaultTemplate,
            captionAccentColor = kit.defaultAccentColor,
            badgeText = kit.defaultBadgeText,
            musicTrack = kit.defaultMusicTrack,
            brandLogoFileName = kit.logoFileName,
            brandWatermarkEnabled = kit.watermarkEnabled
        )
        updateShortEditConfig(shortId, next)
        _toastMessage.value = "Applied Brand Kit defaults to this Short!"
    }

    fun refreshNews(language: NewsLanguage = _selectedLanguage.value) {
        viewModelScope.launch {
            _newsState.value = UiState.Loading
            val result = newsRepo.fetchLiveNews(language)
            _newsState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Unable to fetch news feeds.") }
            )
        }
    }

    fun generateShortFromArticle(
        headline: String,
        summary: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        outputLanguage: NewsLanguage,
        targetSeconds: Int = ShortsLengthPreset.SHORT_60.seconds,
        hookStyle: YouTubeHookStyle = YouTubeHookStyle.AUTO,
        formatMode: VideoFormatMode = VideoFormatMode.SHORT,
        sourceAuthor: String = "",
        sourcePublishedLabel: String = "",
        sourceImageUrl: String = "",
        sourceImageCredit: String = "",
        onCreated: (String) -> Unit
    ) {
        if (_isGeneratingScript.value) return
        viewModelScope.launch {
            _isGeneratingScript.value = true
            try {
                val insight = YouTubeTrendEngine.analyzeArticle(
                    NewsArticle(
                        id = "temp",
                        title = headline,
                        summary = summary,
                        link = sourceUrl,
                        source = sourceName,
                        language = outputLanguage,
                        category = category,
                        publishedLabel = sourcePublishedLabel.ifBlank { "Today" },
                        author = sourceAuthor,
                        imageUrl = sourceImageUrl,
                        imageCredit = sourceImageCredit
                    )
                )
                val resolvedHook = if (hookStyle == YouTubeHookStyle.AUTO) insight.recommendedHook else hookStyle
                val aiResult = aiService.generateShortFromNews(
                    headline = headline,
                    summary = summary,
                    sourceName = sourceName,
                    category = category,
                    outputLanguage = outputLanguage,
                    targetSeconds = targetSeconds,
                    hookStyle = resolvedHook,
                    suggestedHashtags = insight.suggestedHashtags,
                    formatMode = formatMode,
                    sourceUrl = sourceUrl,
                    sourcePublishedLabel = sourcePublishedLabel,
                    sourceAuthor = sourceAuthor
                )
                aiResult.onSuccess { generated ->
                    val autoBadge = when (insight.recommendedTemplate) {
                        NewsTemplate.SPORTS_PULSE -> "LIVE"
                        NewsTemplate.MINIMAL_TECH_DARK -> "UPDATE"
                        NewsTemplate.DAILY_DIGEST_CLEAN -> "EXCLUSIVE"
                        NewsTemplate.BREAKING_RED_BANNER -> "BREAKING"
                    }
                    val autoMusic = when (insight.recommendedTemplate) {
                        NewsTemplate.MINIMAL_TECH_DARK -> MusicTrack.TECH_AMBIENT
                        NewsTemplate.SPORTS_PULSE -> MusicTrack.ENERGETIC_BEAT
                        NewsTemplate.DAILY_DIGEST_CLEAN -> MusicTrack.CINEMATIC_RISE
                        NewsTemplate.BREAKING_RED_BANNER -> MusicTrack.BREAKING_PULSE
                    }
                    val kit = brandKit.value
                    val useKit = kit.autoApplyToNewShorts
                    val project = ShortProject(
                        userId = currentUserId,
                        title = generated.title,
                        sourceHeadline = headline.take(280),
                        sourceUrl = sourceUrl.take(480),
                        sourceName = sourceName.take(110),
                        sourceAuthor = sourceAuthor.take(110),
                        sourcePublishedLabel = sourcePublishedLabel.take(70),
                        sourceImageUrl = sourceImageUrl.take(580),
                        sourceImageCredit = sourceImageCredit.take(220),
                        videoFormatMode = formatMode.code,
                        language = outputLanguage.name,
                        category = category.take(50),
                        hook = generated.hook,
                        scriptBody = generated.scriptBody,
                        cta = generated.cta,
                        youtubeTitle = generated.youtubeTitle,
                        youtubeDescription = generated.youtubeDescription,
                        hashtags = generated.hashtags,
                        backgroundPreset = generated.suggestedPreset.name,
                        captions = generated.captions,
                        editConfig = VideoEditConfig(
                            templatePreset = if (useKit) kit.defaultTemplate else insight.recommendedTemplate.name,
                            captionAccentColor = if (useKit) kit.defaultAccentColor else VideoEditConfig().captionAccentColor,
                            badgeText = if (useKit && kit.defaultBadgeText.isNotBlank()) kit.defaultBadgeText else autoBadge,
                            musicTrack = if (useKit) kit.defaultMusicTrack else autoMusic.name,
                            brandLogoFileName = if (useKit) kit.logoFileName else "",
                            brandWatermarkEnabled = if (useKit) kit.watermarkEnabled else false,
                            karaokeCaptions = true,
                            showProgressBar = true,
                            showTickerBar = insight.recommendedTemplate != NewsTemplate.MINIMAL_TECH_DARK,
                            viewerQuestion = generated.viewerQuestion,
                            viewerOptionA = generated.viewerOptionA,
                            viewerOptionB = generated.viewerOptionB,
                            showViewerQuestion = generated.viewerQuestion.isNotBlank(),
                            showSourceCredit = sourceName.isNotBlank()
                        ),
                        audioDurationMs = generated.estimatedDurationMs,
                        thumbnailHook = generated.thumbnailHook,
                        status = ShortStatus.SCRIPT_READY.name
                    )
                    repository.createShort(project).onSuccess { newId ->
                        _activeShortId.value = newId
                        val modeLabel = when (formatMode) {
                            VideoFormatMode.FULL -> "8m+ Full Video"
                            VideoFormatMode.NEWSLINE -> "4–6m Newsline"
                            VideoFormatMode.SHORT -> "1m+ Short"
                        }
                        _toastMessage.value = "$modeLabel ready! Fetching live news photos…"
                        onCreated(newId)
                        // Automatically fetch real copyright-free news photos for this story
                        autoBuildRealPhotoSlideshow(project.copy(id = newId), project.editConfig)
                    }.onFailure { err ->
                        _toastMessage.value = "Failed to save project: ${err.localizedMessage}"
                    }
                }.onFailure { err ->
                    logAndSyncNonFatal(err, "Generate Short Script")
                    _toastMessage.value = err.localizedMessage ?: "AI script generation failed."
                }
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    /**
     * Generates a complete 4-to-6 minute multi-headline Newsline TV bulletin combining
     * today's top live RSS stories, natural newsroom narration, chapters, source citations,
     * and YPP monetization-safe framing.
     */
    fun generateNewslineBulletin(
        articles: List<NewsArticle>,
        outputLanguage: NewsLanguage,
        targetSeconds: Int = ShortsLengthPreset.NEWSLINE_300.seconds,
        hookStyle: YouTubeHookStyle = YouTubeHookStyle.BREAKING_ALERT,
        onCreated: (String) -> Unit
    ) {
        if (_isGeneratingScript.value) return
        val topStories = YouTubeTrendEngine.rankArticlesByTrend(articles).take(7).map { it.first }
        if (topStories.isEmpty()) {
            _toastMessage.value = "Refresh the News Desk first to load live headlines."
            return
        }
        viewModelScope.launch {
            _isGeneratingScript.value = true
            try {
                val safeSeconds = targetSeconds.coerceIn(240, 360)
                val aiResult = aiService.generateNewslineBulletin(
                    articles = topStories,
                    outputLanguage = outputLanguage,
                    targetSeconds = safeSeconds,
                    hookStyle = hookStyle
                )
                aiResult.onSuccess { generated ->
                    val lead = topStories.first()
                    val combinedSources = topStories.map { it.source }.distinct().take(4).joinToString(", ")
                    val liveThumb = topStories.firstOrNull { it.imageUrl.startsWith("https://") }
                    val kit = brandKit.value
                    val useKit = kit.autoApplyToNewShorts
                    val project = ShortProject(
                        userId = currentUserId,
                        title = generated.title,
                        sourceHeadline = "Top ${topStories.size} Headlines: ${lead.title}".take(280),
                        sourceUrl = lead.link.take(480),
                        sourceName = combinedSources.ifBlank { lead.source }.take(110),
                        sourceAuthor = "NewsReel Studio Newsroom",
                        sourcePublishedLabel = "Today's Bulletin",
                        sourceImageUrl = liveThumb?.imageUrl.orEmpty().take(580),
                        sourceImageCredit = liveThumb?.imageCredit.orEmpty().ifBlank { liveThumb?.source.orEmpty() }.take(220),
                        videoFormatMode = VideoFormatMode.NEWSLINE.code,
                        language = outputLanguage.name,
                        category = "Newsline",
                        hook = generated.hook,
                        scriptBody = generated.scriptBody,
                        cta = generated.cta,
                        youtubeTitle = generated.youtubeTitle,
                        youtubeDescription = generated.youtubeDescription,
                        hashtags = generated.hashtags,
                        backgroundPreset = BackgroundPreset.STUDIO.name,
                        captions = generated.captions,
                        editConfig = VideoEditConfig(
                            templatePreset = if (useKit) kit.defaultTemplate else NewsTemplate.BREAKING_RED_BANNER.name,
                            layoutStyle = VideoLayoutStyle.TICKER_BROADCAST.name,
                            captionAccentColor = if (useKit) kit.defaultAccentColor else CaptionAccentColor.AMBER_GOLD.name,
                            badgeText = "NEWSLINE",
                            musicTrack = if (useKit) kit.defaultMusicTrack else MusicTrack.BREAKING_PULSE.name,
                            brandLogoFileName = if (useKit) kit.logoFileName else "",
                            brandWatermarkEnabled = if (useKit) kit.watermarkEnabled else false,
                            karaokeCaptions = true,
                            showProgressBar = true,
                            showTickerBar = true,
                            introBumperEnabled = true,
                            outroBumperEnabled = true,
                            showSourceCredit = true,
                            viewerQuestion = generated.viewerQuestion,
                            viewerOptionA = generated.viewerOptionA,
                            viewerOptionB = generated.viewerOptionB,
                            showViewerQuestion = generated.viewerQuestion.isNotBlank()
                        ),
                        audioDurationMs = generated.estimatedDurationMs,
                        thumbnailHook = generated.thumbnailHook,
                        status = ShortStatus.SCRIPT_READY.name
                    )
                    repository.createShort(project).onSuccess { newId ->
                        _activeShortId.value = newId
                        _toastMessage.value = "${safeSeconds / 60}m Newsline (${topStories.size} stories) ready! Fetching photos…"
                        onCreated(newId)
                        autoBuildRealPhotoSlideshow(project.copy(id = newId), project.editConfig)
                    }.onFailure { err ->
                        _toastMessage.value = "Failed to save Newsline: ${err.localizedMessage}"
                    }
                }.onFailure { err ->
                    logAndSyncNonFatal(err, "Generate Newsline Script")
                    _toastMessage.value = err.localizedMessage ?: "Newsline generation failed."
                }
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    fun applyTrendOptimization(short: ShortProject, scorecard: RetentionScorecard) {
        viewModelScope.launch {
            val nextCfg = short.editConfig.copy(
                karaokeCaptions = true,
                showProgressBar = true
            )
            repository.updateShort(
                shortId = short.id,
                updates = mapOf(
                    "youtubeTitle" to scorecard.optimizedTitle.take(110),
                    "hashtags" to scorecard.optimizedHashtags,
                    "editConfig" to nextCfg.toFirestoreMap()
                )
            ).onSuccess {
                _toastMessage.value = if (short.isWidescreenVideo) {
                    "Optimized title, tags & captions for YouTube!"
                } else {
                    "Optimized title, #Shorts tags & kinetic captions!"
                }
            }.onFailure { err ->
                _toastMessage.value = "Optimization failed: ${err.localizedMessage}"
            }
        }
    }

    fun updateShortEditConfig(shortId: String, config: VideoEditConfig) {
        viewModelScope.launch {
            repository.updateShort(
                shortId = shortId,
                updates = mapOf("editConfig" to config.toFirestoreMap())
            ).onFailure { err ->
                _toastMessage.value = "Could not save edit settings: ${err.localizedMessage}"
            }
        }
    }

    fun updateShortContent(
        shortId: String,
        hook: String,
        scriptBody: String,
        cta: String,
        youtubeTitle: String,
        thumbnailHook: String,
        preset: BackgroundPreset,
        captions: List<CaptionSegment>
    ) {
        viewModelScope.launch {
            val captionsMaps = captions.take(200).map { seg ->
                buildMap<String, Any> {
                    put("startMs", seg.startMs.coerceAtLeast(0L))
                    put("endMs", seg.endMs.coerceAtLeast(seg.startMs + 200L))
                    put("text", seg.text.take(200))
                    put("accentWord", seg.accentWord.take(60))
                    if (seg.speaker.isNotBlank()) put("speaker", seg.speaker.take(32))
                    if (seg.speakerColorHex != 0L) put("speakerColorHex", seg.speakerColorHex)
                }
            }
            val duration = (captions.lastOrNull()?.endMs ?: 60_000L).coerceIn(10_000L, 1_200_000L)
            repository.updateShort(
                shortId = shortId,
                updates = mapOf(
                    "hook" to hook.take(800),
                    "scriptBody" to scriptBody.take(25_000),
                    "cta" to cta.take(600),
                    "youtubeTitle" to youtubeTitle.take(120),
                    "thumbnailHook" to thumbnailHook.take(120),
                    "backgroundPreset" to preset.name,
                    "captions" to captionsMaps,
                    "audioDurationMs" to duration
                )
            ).onSuccess {
                _toastMessage.value = "Changes saved to cloud"
            }.onFailure { err ->
                _toastMessage.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun deleteShort(shortId: String) {
        viewModelScope.launch {
            repository.deleteShort(shortId).onSuccess {
                if (_activeShortId.value == shortId) _activeShortId.value = null
                _toastMessage.value = "Short deleted"
            }.onFailure { err ->
                _toastMessage.value = "Delete failed: ${err.localizedMessage}"
            }
        }
    }

    fun importVoiceSampleFromUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = "voice_sample_${System.currentTimeMillis()}.m4a"
            audioHelper.copyPickedAudioToInternal(uri, fileName).onSuccess { pair ->
                _lastPickedSample.value = pair
                _toastMessage.value = "Voice sample loaded (${pair.second / 1000}s)"
            }.onFailure { err ->
                _toastMessage.value = "Could not import audio: ${err.localizedMessage}"
            }
        }
    }

    fun importCustomMusicFromUri(shortId: String, config: VideoEditConfig, uri: Uri) {
        viewModelScope.launch {
            val fileName = "custom_music_${shortId}_${System.currentTimeMillis()}.m4a"
            audioHelper.copyPickedAudioToInternal(uri, fileName).onSuccess {
                updateShortEditConfig(shortId, config.copy(customMusicFileName = fileName))
                _toastMessage.value = "Custom music imported"
            }.onFailure { err ->
                _toastMessage.value = "Music import failed: ${err.localizedMessage}"
            }
        }
    }

    fun importCustomImageFromUri(shortId: String, config: VideoEditConfig, uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imgDir = File(appContext.filesDir, "images").apply { mkdirs() }
                val fileName = "custom_bg_${shortId}_${System.currentTimeMillis()}.jpg"
                val destFile = File(imgDir, fileName)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not open selected image")
                val nextCfg = config.copy(customImageFileName = fileName)
                updateShortEditConfig(shortId, nextCfg)
                _toastMessage.value = "Custom background image applied!"
            } catch (e: Exception) {
                _toastMessage.value = "Image import failed: ${e.localizedMessage}"
            }
        }
    }

    fun searchSafeRealPhotos(query: String) {
        viewModelScope.launch {
            _safePhotosState.value = UiState.Loading
            safePhotoService.searchPhotos(query).onSuccess { list ->
                _safePhotosState.value = UiState.Success(list)
            }.onFailure { err ->
                _safePhotosState.value = UiState.Error(err.localizedMessage ?: "Photo search failed.")
            }
        }
    }

    fun applySafeRealPhoto(short: ShortProject, config: VideoEditConfig, photo: SafeRealPhoto) {
        if (_isApplyingSafePhoto.value) return
        viewModelScope.launch {
            _isApplyingSafePhoto.value = true
            try {
                safePhotoService.downloadPhotoToInternal(appContext, photo, short.id)
                    .onSuccess { fileName ->
                        val nextCfg = config.copy(customImageFileName = fileName)
                        val updatedDesc = buildString {
                            val existing = short.youtubeDescription.trim()
                            append(existing)
                            if (photo.attributionLine.isNotBlank() && !existing.contains(photo.attributionLine)) {
                                if (isNotEmpty()) append("\n\n")
                                append(photo.attributionLine)
                            }
                        }.take(2000)
                        repository.updateShort(
                            shortId = short.id,
                            updates = mapOf(
                                "editConfig" to nextCfg.toFirestoreMap(),
                                "youtubeDescription" to updatedDesc
                            )
                        ).onSuccess {
                            _toastMessage.value = "Applied ${photo.licenseName} photo (attribution saved)"
                        }.onFailure { err ->
                            _toastMessage.value = "Failed to save photo: ${err.localizedMessage}"
                        }
                    }
                    .onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Could not download photo."
                    }
            } finally {
                _isApplyingSafePhoto.value = false
            }
        }
    }

    fun autoBuildRealPhotoSlideshow(short: ShortProject, config: VideoEditConfig) {
        if (_isBuildingSlideshow.value) return
        viewModelScope.launch {
            _isBuildingSlideshow.value = true
            try {
                // Build a clean English search query from category + alphanumeric headline keywords
                val keywords = short.sourceHeadline
                    .replace(Regex("[^A-Za-z0-9 ]"), " ")
                    .split(Regex("\\s+"))
                    .filter { it.length >= 4 }
                    .take(3)
                    .joinToString(" ")
                val query = keywords.ifBlank { short.category.ifBlank { "India news" } }

                var photosResult = safePhotoService.searchPhotos(query)
                if (photosResult.getOrNull().orEmpty().size < 2) {
                    photosResult = safePhotoService.searchPhotos(short.category.ifBlank { "India" })
                }

                val candidates = photosResult.getOrNull().orEmpty().take(4)
                if (candidates.isEmpty()) {
                    _toastMessage.value = "No copyright-free slideshow photos found. Try searching a broader topic!"
                    return@launch
                }

                val downloadedNames = mutableListOf<String>()
                val attributions = mutableListOf<String>()
                for (photo in candidates) {
                    safePhotoService.downloadPhotoToInternal(appContext, photo, short.id)
                        .onSuccess { fileName ->
                            downloadedNames.add(fileName)
                            if (photo.attributionLine.isNotBlank()) attributions.add(photo.attributionLine)
                        }
                }

                if (downloadedNames.isEmpty()) {
                    _toastMessage.value = "Could not download slideshow photos right now."
                    return@launch
                }

                val nextCfg = config.copy(
                    slideshowImagesCsv = downloadedNames.joinToString(","),
                    slideshowEnabled = true
                )
                val updatedDesc = buildString {
                    val existing = short.youtubeDescription.trim()
                    append(existing)
                    attributions.distinct().forEach { line ->
                        if (!existing.contains(line)) {
                            if (isNotEmpty()) append("\n")
                            append(line)
                        }
                    }
                }.take(2000)

                repository.updateShort(
                    shortId = short.id,
                    updates = mapOf(
                        "editConfig" to nextCfg.toFirestoreMap(),
                        "youtubeDescription" to updatedDesc
                    )
                ).onSuccess {
                    _toastMessage.value = "Built ${downloadedNames.size}-photo copyright-free slideshow!"
                }.onFailure { err ->
                    _toastMessage.value = "Could not save slideshow: ${err.localizedMessage}"
                }
            } finally {
                _isBuildingSlideshow.value = false
            }
        }
    }

    fun addPhotoToSlideshow(short: ShortProject, config: VideoEditConfig, photo: SafeRealPhoto) {
        if (_isApplyingSafePhoto.value) return
        viewModelScope.launch {
            _isApplyingSafePhoto.value = true
            try {
                safePhotoService.downloadPhotoToInternal(appContext, photo, short.id)
                    .onSuccess { fileName ->
                        val updatedList = (config.slideshowImageList + fileName).distinct().take(5)
                        val nextCfg = config.copy(
                            slideshowImagesCsv = updatedList.joinToString(","),
                            slideshowEnabled = true
                        )
                        val updatedDesc = buildString {
                            val existing = short.youtubeDescription.trim()
                            append(existing)
                            if (photo.attributionLine.isNotBlank() && !existing.contains(photo.attributionLine)) {
                                if (isNotEmpty()) append("\n")
                                append(photo.attributionLine)
                            }
                        }.take(2000)
                        repository.updateShort(
                            shortId = short.id,
                            updates = mapOf(
                                "editConfig" to nextCfg.toFirestoreMap(),
                                "youtubeDescription" to updatedDesc
                            )
                        ).onSuccess {
                            _toastMessage.value = "Added slide (${updatedList.size}/5) — auto-attributed!"
                        }
                    }
                    .onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Could not add photo to slideshow."
                    }
            } finally {
                _isApplyingSafePhoto.value = false
            }
        }
    }

    fun removeSlideshowImage(shortId: String, config: VideoEditConfig, fileName: String) {
        val nextList = config.slideshowImageList.filterNot { it == fileName }
        updateShortEditConfig(
            shortId,
            config.copy(
                slideshowImagesCsv = nextList.joinToString(","),
                slideshowEnabled = nextList.isNotEmpty() && config.slideshowEnabled
            )
        )
    }

    fun importVoiceoverAudioFromUri(shortId: String, uri: Uri) {
        viewModelScope.launch {
            val fileName = "imported_vo_${shortId}_${System.currentTimeMillis()}.m4a"
            audioHelper.copyPickedAudioToInternal(uri, fileName).onSuccess { (file, duration) ->
                repository.updateShort(
                    shortId = shortId,
                    updates = mapOf(
                        "localVoiceoverReady" to true,
                        "audioFileName" to file.name,
                        "audioDurationMs" to duration.coerceIn(1000L, 180_000L),
                        "status" to ShortStatus.VOICE_READY.name
                    )
                ).onSuccess {
                    _toastMessage.value = "Voiceover audio imported (${duration / 1000}s)!"
                }
            }.onFailure { err ->
                _toastMessage.value = "Audio import failed: ${err.localizedMessage}"
            }
        }
    }

    fun startVoiceRecording(fileName: String) {
        audioHelper.startRecording(fileName).onSuccess {
            ampJob?.cancel()
            ampJob = viewModelScope.launch {
                audioHelper.pollAmplitudeFlow().collect {}
            }
        }.onFailure { err ->
            _toastMessage.value = "Mic error: ${err.localizedMessage}"
        }
    }

    fun stopVoiceSampleRecording() {
        ampJob?.cancel()
        val (file, duration) = audioHelper.stopRecording()
        if (file != null) {
            _lastPickedSample.value = file to duration
            _toastMessage.value = "Voice sample recorded (${duration / 1000}s)"
        }
    }

    fun stopShortVoiceoverRecording(shortId: String) {
        ampJob?.cancel()
        val (file, duration) = audioHelper.stopRecording()
        if (file != null) {
            viewModelScope.launch {
                repository.updateShort(
                    shortId = shortId,
                    updates = mapOf(
                        "localVoiceoverReady" to true,
                        "audioFileName" to file.name,
                        "audioDurationMs" to duration.coerceIn(1000L, 180_000L),
                        "status" to ShortStatus.VOICE_READY.name
                    )
                ).onSuccess {
                    _toastMessage.value = "Personal voiceover saved (${duration / 1000}s)"
                }
            }
        }
    }

    fun saveElevenLabsApiKey(apiKey: String) {
        val clean = apiKey.trim()
        viewModelScope.launch {
            repository.saveElevenLabsKey(clean)
            if (clean.isBlank()) {
                _elevenLabsVoicesState.value = UiState.Success(emptyList())
                _toastMessage.value = "ElevenLabs key cleared from device"
            } else {
                _toastMessage.value = "ElevenLabs key saved privately on device"
                loadFreeElevenLabsVoices(clean)
            }
        }
    }

    fun loadFreeElevenLabsVoices(overrideKey: String = elevenLabsUserKey.value) {
        viewModelScope.launch {
            _elevenLabsVoicesState.value = UiState.Loading
            voiceService.fetchAvailableVoices(overrideKey)
                .onSuccess { voices ->
                    _elevenLabsVoicesState.value = UiState.Success(voices)
                    _toastMessage.value = "Loaded ${voices.size} ElevenLabs voice(s)"
                }
                .onFailure { err ->
                    _elevenLabsVoicesState.value =
                        UiState.Error(err.localizedMessage ?: "Failed to load ElevenLabs voices.")
                    _toastMessage.value = err.localizedMessage ?: "Failed to load ElevenLabs voices."
                }
        }
    }

    fun generateWithElevenLabsVoice(short: ShortProject, voice: ElevenLabsVoiceItem) {
        if (_isSynthesizingVoice.value) return
        viewModelScope.launch {
            _isSynthesizingVoice.value = true
            try {
                val fileName = "el_${short.id}_${System.currentTimeMillis()}.mp3"
                val result = voiceService.synthesizeVoiceover(
                    context = appContext,
                    voiceId = voice.voiceId,
                    scriptText = short.fullNarrationScript,
                    outputFileName = fileName,
                    userOverrideKey = elevenLabsUserKey.value
                )
                result.onSuccess { (file, durationMs) ->
                    repository.updateShort(
                        shortId = short.id,
                        updates = mapOf(
                            "localVoiceoverReady" to true,
                            "audioFileName" to file.name,
                            "audioDurationMs" to durationMs.coerceAtLeast(3000L),
                            "status" to ShortStatus.VOICE_READY.name
                        )
                    )
                    _toastMessage.value = "Generated with ${voice.name} (${durationMs / 1000}s)!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "ElevenLabs synthesis failed."
                }
            } finally {
                _isSynthesizingVoice.value = false
            }
        }
    }

    fun generateFreeOnDeviceVoiceover(short: ShortProject, pitch: Float, rate: Float) {
        if (_isGeneratingFreeTts.value) return
        viewModelScope.launch {
            _isGeneratingFreeTts.value = true
            try {
                val mix = when (short.languageEnum) {
                    NewsLanguage.TAMIL -> com.example.data.ScriptLanguageMix.TAMIL
                    NewsLanguage.BILINGUAL -> com.example.data.ScriptLanguageMix.TANGLISH
                    NewsLanguage.ENGLISH -> com.example.data.ScriptLanguageMix.ENGLISH
                }
                val (autoVoice, _) = AutoVoiceRouter.autoSelectSingleVoice(
                    scriptText = short.fullNarrationScript,
                    category = short.category,
                    mix = mix,
                    isSkit = false
                )
                val activeVoice = _voiceOverridesBySpeaker.value["narrator"] ?: autoVoice
                val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                val fileName = "human_tts_${short.id}_${System.currentTimeMillis()}.wav"
                val outFile = File(audioDir, fileName)

                neuralVoiceEngine.synthesizeScriptToWav(
                    scriptText = short.fullNarrationScript,
                    voice = activeVoice,
                    languageMix = mix,
                    emotion = com.example.data.SpeechEmotionCue.WARM_EXPLAINER,
                    speakingRate = rate.coerceIn(0.85f, 1.25f),
                    outputFile = outFile
                ).onSuccess { clip ->
                    repository.updateShort(
                        shortId = short.id,
                        updates = mapOf(
                            "localVoiceoverReady" to true,
                            "audioFileName" to clip.wavFile.name,
                            "audioDurationMs" to clip.durationMs.coerceAtLeast(3000L),
                            "status" to ShortStatus.VOICE_READY.name
                        )
                    )
                    val secs = clip.durationMs / 1000
                    _toastMessage.value = when (clip.usedEngine) {
                        com.example.data.VoiceProviderEngine.GEMINI_AUDIO ->
                            "Human voice ready: ${activeVoice.displayName} (${mix.shortBadge}, ${secs}s)!"
                        com.example.data.VoiceProviderEngine.CUSTOM_CLONE_SERVER ->
                            "Cloned voice ready (${secs}s)!"
                        com.example.data.VoiceProviderEngine.ON_DEVICE_NEURAL ->
                            "Offline device voice used (${secs}s) — ${clip.fallbackReason ?: "check internet for human voice"}"
                    }
                }.onFailure { err ->
                    logAndSyncNonFatal(err, "Generate Voiceover")
                    _toastMessage.value = err.localizedMessage ?: "Could not generate voiceover."
                }
            } finally {
                _isGeneratingFreeTts.value = false
            }
        }
    }

    fun clonePersonalVoiceProfile(
        displayName: String,
        preferredLanguage: NewsLanguage,
        stability: Double,
        similarityBoost: Double
    ) {
        val sample = _lastPickedSample.value
        if (sample == null) {
            _toastMessage.value = "Record or upload a voice sample first."
            return
        }
        viewModelScope.launch {
            _isCloningVoice.value = true
            try {
                val (file, durationMs) = sample
                val userKey = elevenLabsUserKey.value
                if (!voiceService.isApiKeyConfigured(userKey)) {
                    val savedProfile = VoiceProfile(
                        userId = currentUserId,
                        displayName = displayName.ifBlank { "My Voice Sample" },
                        provider = VoiceProvider.ELEVENLABS.name,
                        preferredLanguage = preferredLanguage.name,
                        sampleFileName = file.name,
                        sampleLocalUri = file.absolutePath,
                        stability = stability,
                        similarityBoost = similarityBoost,
                        sampleDurationMs = durationMs.coerceAtLeast(1000L),
                        status = VoiceStatus.FAILED.name,
                        errorNote = "Link your ElevenLabs API key in the hub above (Starter+ plan required for cloning). Free voices & on-device TTS work right away!"
                    )
                    repository.createVoiceProfile(savedProfile)
                    _toastMessage.value = "Sample saved! Add your ElevenLabs key above for cloning."
                    return@launch
                }

                val cloneResult = voiceService.cloneVoice(
                    name = displayName,
                    sampleFile = file,
                    userOverrideKey = userKey
                )
                cloneResult.onSuccess { voiceId ->
                    val profile = VoiceProfile(
                        userId = currentUserId,
                        displayName = displayName.ifBlank { "My Cloned Voice" },
                        provider = VoiceProvider.ELEVENLABS.name,
                        preferredLanguage = preferredLanguage.name,
                        elevenLabsVoiceId = voiceId,
                        sampleFileName = file.name,
                        sampleLocalUri = file.absolutePath,
                        stability = stability,
                        similarityBoost = similarityBoost,
                        sampleDurationMs = durationMs.coerceAtLeast(1000L),
                        status = VoiceStatus.READY.name
                    )
                    repository.createVoiceProfile(profile)
                    _toastMessage.value = "Voice cloned successfully!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Voice cloning failed."
                }
            } finally {
                _isCloningVoice.value = false
            }
        }
    }

    fun generateClonedVoiceoverForShort(short: ShortProject, profile: VoiceProfile) {
        viewModelScope.launch {
            _isSynthesizingVoice.value = true
            try {
                val fileName = "cloned_${short.id}_${System.currentTimeMillis()}.mp3"
                val result = voiceService.synthesizeVoiceover(
                    context = appContext,
                    voiceId = profile.elevenLabsVoiceId,
                    scriptText = short.fullNarrationScript,
                    outputFileName = fileName,
                    userOverrideKey = elevenLabsUserKey.value,
                    stability = profile.stability,
                    similarityBoost = profile.similarityBoost
                )
                result.onSuccess { (file, durationMs) ->
                    repository.updateShort(
                        shortId = short.id,
                        updates = mapOf(
                            "voiceProfileId" to profile.id,
                            "localVoiceoverReady" to true,
                            "audioFileName" to file.name,
                            "audioDurationMs" to durationMs.coerceAtLeast(short.audioDurationMs),
                            "status" to ShortStatus.VOICE_READY.name
                        )
                    )
                    _toastMessage.value = "Cloned voiceover generated (${durationMs / 1000}s)!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Voiceover synthesis failed."
                }
            } finally {
                _isSynthesizingVoice.value = false
            }
        }
    }

    fun deleteVoiceProfile(profileId: String) {
        viewModelScope.launch {
            repository.deleteVoiceProfile(profileId).onSuccess {
                _toastMessage.value = "Voice profile removed"
            }
        }
    }

    fun playAudioFile(file: File) {
        stopMusicPreview()
        audioHelper.playFile(file)
    }

    fun playShortVoiceover(short: ShortProject) {
        val file = resolveShortAudioFile(short)
        if (file != null && file.exists()) {
            playAudioFile(file)
        } else {
            audioHelper.speakPreview(short.fullNarrationScript, short.languageEnum)
            _toastMessage.value = "Previewing via device TTS (record or clone for your voice)"
        }
    }

    fun stopAllAudio() {
        audioHelper.stopPlayback()
        audioHelper.stopTts()
        stopMusicPreview()
    }

    fun toggleMusicPreview(track: MusicTrack, volume: Float) {
        if (_isPreviewingMusic.value) {
            stopMusicPreview()
            return
        }
        if (track == MusicTrack.NONE) return
        musicPreviewJob?.cancel()
        _isPreviewingMusic.value = true
        musicPreviewJob = viewModelScope.launch {
            try {
                BackgroundMusicEngine.streamPreview(track, volume.coerceIn(0.05f, 0.7f), 10_000L)
            } finally {
                _isPreviewingMusic.value = false
            }
        }
    }

    fun stopMusicPreview() {
        musicPreviewJob?.cancel()
        musicPreviewJob = null
        _isPreviewingMusic.value = false
    }

    fun resolveShortAudioFile(short: ShortProject): File? {
        if (short.audioFileName.isBlank()) return null
        val file = File(File(appContext.filesDir, "audio"), short.audioFileName)
        return file.takeIf { it.exists() }
    }

    fun exportFormats(short: ShortProject, formats: List<YouTubeFormat>) {
        if (_isExporting.value || formats.isEmpty()) return
        viewModelScope.launch {
            _isExporting.value = true
            val progressMap = formats.associateWith { 0f }.toMutableMap()
            _exportProgress.value = progressMap.toMap()
            val finishedBundles = mutableListOf<RenderedBundle>()
            val voiceFile = resolveShortAudioFile(short)
            val handle = channelHandle.value

            try {
                for (format in formats) {
                    val result = videoRenderer.renderFormat(
                        short = short,
                        format = format,
                        channelHandle = handle,
                        voiceoverFile = voiceFile,
                        onProgress = { pct ->
                            progressMap[format] = pct
                            _exportProgress.value = progressMap.toMap()
                        }
                    )
                    result.onSuccess { bundle ->
                        progressMap[format] = 1f
                        _exportProgress.value = progressMap.toMap()
                        finishedBundles.add(bundle)
                        repository.logExportRecord(
                            ExportRecord(
                                userId = currentUserId,
                                shortId = short.id,
                                formatKey = format.name,
                                width = bundle.width.toLong(),
                                height = bundle.height.toLong(),
                                durationMs = bundle.durationMs,
                                fileName = bundle.mp4File.name,
                                srtFileName = bundle.srtFile.name,
                                vttFileName = bundle.vttFile.name,
                                mediaStoreUri = bundle.mediaStoreUri?.toString().orEmpty(),
                                fileSizeBytes = bundle.mp4File.length()
                            )
                        )
                    }.onFailure { err ->
                        Log.e(TAG, "Export failed for ${format.name}", err)
                        logAndSyncNonFatal(err, "Export ${format.name}")
                        _toastMessage.value = "Export failed for ${format.ratioLabel}: ${err.localizedMessage}"
                    }
                }
                if (finishedBundles.isNotEmpty()) {
                    _recentBundles.value = finishedBundles + _recentBundles.value.take(12)
                    repository.updateShort(short.id, mapOf("status" to ShortStatus.EXPORTED.name))
                    _toastMessage.value = "Prepared ${finishedBundles.size} YouTube format(s) + SRT/VTT captions!"
                }
            } finally {
                _isExporting.value = false
            }
        }
    }

    fun runCopyrightCheck(short: ShortProject) {
        if (_isCheckingCopyright.value) return
        viewModelScope.launch {
            _isCheckingCopyright.value = true
            try {
                copyrightService.checkBeforePublish(short).onSuccess { report ->
                    _copyrightReport.value = report
                    _toastMessage.value = "Copyright scan: ${report.safetyScore}/100 (${report.riskLevel} risk)"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Copyright check failed."
                }
            } finally {
                _isCheckingCopyright.value = false
            }
        }
    }

    fun applyCopyrightRewrite(short: ShortProject, report: CopyrightReport) {
        viewModelScope.launch {
            val captionsMaps = report.safeCaptions.take(40).map { seg ->
                mapOf(
                    "startMs" to seg.startMs.coerceAtLeast(0L),
                    "endMs" to seg.endMs.coerceAtLeast(seg.startMs + 200L),
                    "text" to seg.text.take(200),
                    "accentWord" to seg.accentWord.take(60)
                )
            }
            val desc = buildString {
                append(short.youtubeDescription.trim())
                if (report.attributionLine.isNotBlank() && !short.youtubeDescription.contains(report.attributionLine)) {
                    if (isNotEmpty()) append("\n\n")
                    append(report.attributionLine)
                }
            }.take(2000)

            repository.updateShort(
                shortId = short.id,
                updates = mapOf(
                    "hook" to report.safeRewriteHook.take(500),
                    "scriptBody" to report.safeRewriteBody.take(4000),
                    "cta" to report.safeRewriteCta.take(400),
                    "youtubeDescription" to desc,
                    "captions" to captionsMaps
                )
            ).onSuccess {
                _copyrightReport.value = report.copy(
                    safetyScore = maxOf(report.safetyScore, 92),
                    riskLevel = if (report.hasCustomMusicWarning) "MEDIUM" else "LOW",
                    issues = report.issues.filter { it.category.equals("Music", ignoreCase = true) },
                    summary = "Applied original fair-use rewrite with factual attribution."
                )
                _toastMessage.value = "Original safe rewrite applied!"
            }.onFailure { err ->
                _toastMessage.value = "Rewrite save failed: ${err.localizedMessage}"
            }
        }
    }

    fun switchToRoyaltyFreeMusic(short: ShortProject) {
        val nextCfg = short.editConfig.copy(
            customMusicFileName = "",
            musicTrack = MusicTrack.BREAKING_PULSE.name
        )
        updateShortEditConfig(short.id, nextCfg)
        _copyrightReport.value = _copyrightReport.value?.let { rep ->
            if (rep.shortId == short.id) {
                val remaining = rep.issues.filterNot { it.category.equals("Music", ignoreCase = true) }
                val score = (rep.safetyScore + 15).coerceAtMost(98)
                rep.copy(
                    hasCustomMusicWarning = false,
                    issues = remaining,
                    safetyScore = score,
                    riskLevel = if (score >= 80) "LOW" else "MEDIUM",
                    musicLicenseNote = "Switched to built-in royalty-free studio track (safe for YouTube monetization)."
                )
            } else rep
        }
        _toastMessage.value = "Switched to royalty-free studio track"
    }

    fun reportYouTubeAuthError(message: String, cause: Throwable? = null) {
        _youTubeError.value = message
        _toastMessage.value = message
        if (cause != null) {
            logAndSyncNonFatal(cause, "YouTube OAuth")
        }
    }

    fun onYouTubeAuthorized(accessToken: String, hasReadonlyScope: Boolean = false) {
        if (accessToken.isBlank()) {
            reportYouTubeAuthError("YouTube did not return an access token.")
            return
        }
        youTubeAccessToken = accessToken
        _youTubeError.value = null
        if (!hasReadonlyScope) {
            _youTubeChannel.value = YouTubeChannelInfo(
                channelId = "",
                title = "Connected YouTube Account",
                customHandle = ""
            )
            _toastMessage.value = "YouTube connected and ready to upload!"
            return
        }
        viewModelScope.launch {
            youTubeUploadService.fetchMyChannel(accessToken)
                .onSuccess { info ->
                    _youTubeChannel.value = info
                    _toastMessage.value = "Connected YouTube: ${info.title}"
                }
                .onFailure { err ->
                    // Still allow upload attempts if only readonly channel fetch failed
                    _youTubeChannel.value = YouTubeChannelInfo(
                        channelId = "",
                        title = "Connected YouTube Account",
                        customHandle = ""
                    )
                    _toastMessage.value = err.localizedMessage ?: "YouTube connected!"
                }
        }
    }

    fun disconnectYouTube() {
        youTubeAccessToken = null
        _youTubeChannel.value = null
        _lastYouTubeUpload.value = null
        _youTubeError.value = null
        _youTubeUploadProgress.value = 0f
        _toastMessage.value = "YouTube channel disconnected"
    }

    fun uploadShortToYouTube(short: ShortProject, privacyStatus: String = "private") {
        val token = youTubeAccessToken
        if (token.isNullOrBlank()) {
            _youTubeError.value = "Connect your YouTube channel first."
            _toastMessage.value = "Connect your YouTube channel first."
            return
        }
        if (_isUploadingToYouTube.value) return
        viewModelScope.launch {
            _isUploadingToYouTube.value = true
            _youTubeError.value = null
            _youTubeUploadProgress.value = 0.05f
            try {
                val targetFmt = if (short.isWidescreenVideo) YouTubeFormat.LANDSCAPE_16_9 else YouTubeFormat.SHORTS_9_16
                var mp4File = _recentBundles.value
                    .firstOrNull { it.format == targetFmt && it.mp4File.exists() }
                    ?.mp4File

                if (mp4File == null) {
                    _toastMessage.value = "Rendering ${targetFmt.ratioLabel} video before upload…"
                    val renderResult = videoRenderer.renderFormat(
                        short = short,
                        format = targetFmt,
                        channelHandle = channelHandle.value,
                        voiceoverFile = resolveShortAudioFile(short),
                        onProgress = { pct ->
                            _youTubeUploadProgress.value = (pct * 0.45f).coerceIn(0.05f, 0.45f)
                        }
                    )
                    val bundle = renderResult.getOrElse { err ->
                        logAndSyncNonFatal(err, "Render Before YouTube Upload")
                        val msg = "Render failed: ${err.localizedMessage}"
                        _youTubeError.value = msg
                        _toastMessage.value = msg
                        return@launch
                    }
                    _recentBundles.value = listOf(bundle) + _recentBundles.value.take(12)
                    mp4File = bundle.mp4File
                }

                _youTubeUploadProgress.value = 0.5f
                val uploadResult = youTubeUploadService.uploadShortVideo(
                    accessToken = token,
                    videoFile = mp4File,
                    short = short,
                    privacyStatus = privacyStatus,
                    onProgress = { pct ->
                        _youTubeUploadProgress.value = 0.5f + (pct * 0.5f)
                    }
                )
                uploadResult.onSuccess { res ->
                    _lastYouTubeUpload.value = res
                    _youTubeError.value = null
                    _youTubeUploadProgress.value = 1f
                    repository.updateShort(short.id, mapOf("status" to ShortStatus.EXPORTED.name))
                    _toastMessage.value = "Uploaded to YouTube (${res.privacyStatus})!"
                }.onFailure { err ->
                    val msg = err.localizedMessage ?: "Upload failed."
                    _youTubeError.value = msg
                    logAndSyncNonFatal(err, "YouTube Direct Upload")
                    val apiErr = err as? com.example.data.YouTubeApiException
                    val shouldResetToken = apiErr?.httpCode == 401 ||
                        apiErr?.reason.equals("insufficientPermissions", ignoreCase = true) ||
                        msg.contains("expired", ignoreCase = true)
                    if (shouldResetToken) {
                        youTubeAccessToken = null
                        _youTubeChannel.value = null
                    }
                    _toastMessage.value = msg
                }
            } finally {
                _isUploadingToYouTube.value = false
            }
        }
    }

    fun checkForAppUpdate(openDialogEvenIfUpToDate: Boolean = true) {
        if (_isCheckingUpdate.value) return
        viewModelScope.launch {
            if (openDialogEvenIfUpToDate) _showUpdateDialog.value = true
            _isCheckingUpdate.value = true
            _updateError.value = null
            appUpdateService.checkForUpdate().onSuccess { info ->
                _updateReleaseInfo.value = info
                if (info.hasUpdate) {
                    _showUpdateDialog.value = true
                }
            }.onFailure { err ->
                if (openDialogEvenIfUpToDate) {
                    _updateError.value = err.localizedMessage ?: "Unable to reach GitHub Releases."
                }
            }
            _isCheckingUpdate.value = false
        }
    }

    fun startInAppUpdate(releaseInfo: AppReleaseInfo) {
        if (updateInstallStatus.value.isBusy) return
        if (!releaseInfo.hasDirectApk || releaseInfo.apkDownloadUrl.isBlank()) {
            AppUpdateInstallReceiver.setStatus(
                AppUpdateInstallStatus.Failed("No direct APK package was found on this release.")
            )
            return
        }
        if (!AppUpdateService.canRequestPackageInstalls(appContext)) {
            AppUpdateInstallReceiver.setStatus(AppUpdateInstallStatus.NeedsInstallPermission)
            return
        }
        updateInstallJob?.cancel()
        updateInstallJob = viewModelScope.launch {
            val result = appUpdateService.streamAndInstallUpdate(
                context = appContext,
                apkUrl = releaseInfo.apkDownloadUrl,
                expectedSizeBytes = releaseInfo.apkSizeBytes,
                onStatus = AppUpdateInstallReceiver::setStatus
            )
            result.onFailure { err ->
                if (err !is kotlinx.coroutines.CancellationException) {
                    logAndSyncNonFatal(err, "In-App Update ${releaseInfo.latestTag}")
                }
            }
        }
    }

    fun cancelInAppUpdate() {
        updateInstallJob?.cancel()
        updateInstallJob = null
        AppUpdateInstallReceiver.setStatus(AppUpdateInstallStatus.Idle)
    }

    fun resetUpdateInstallStatus() {
        AppUpdateInstallReceiver.resetIfNotBusy()
    }

    fun dismissUpdateDialog() {
        if (updateInstallStatus.value.isBusy) {
            cancelInAppUpdate()
        } else {
            AppUpdateInstallReceiver.resetIfNotBusy()
        }
        _showUpdateDialog.value = false
    }

    fun connectSeparateSyncAccount(activityContext: Context, credentialManager: CredentialManager) {
        viewModelScope.launch {
            syncAccountManager.connectSeparateSyncAccount(activityContext, credentialManager)
                .onSuccess { email ->
                    _toastMessage.value = "Data sync linked to $email"
                }
                .onFailure { err ->
                    val msg = err.localizedMessage ?: "Could not link sync account."
                    if (!msg.contains("cancelled", ignoreCase = true)) {
                        _toastMessage.value = msg
                    }
                }
        }
    }

    fun useSameGoogleAccountForSync() {
        viewModelScope.launch {
            syncAccountManager.useSameAsLoginAccount()
            _toastMessage.value = "Data sync set to match your login account"
        }
    }

    fun syncAllProjectsNow() {
        viewModelScope.launch {
            val currentShorts = (shortsState.value as? UiState.Success)?.data.orEmpty()
            syncAccountManager.syncShortsToTarget(currentShorts)
                .onSuccess { count ->
                    _toastMessage.value = "Synced $count project(s) to ${syncAccountManager.state.value.activeSyncEmail}"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Sync failed."
                }
        }
    }

    fun toggleAutoCast(enabled: Boolean) {
        _autoCastEnabled.value = enabled
        if (enabled) {
            _voiceOverridesBySpeaker.value = emptyMap()
            _toastMessage.value = "Auto-Voice routing enabled"
        }
    }

    fun overrideSpeakerVoice(speakerKey: String, voice: NeuralVoiceOption) {
        _voiceOverridesBySpeaker.value = _voiceOverridesBySpeaker.value + (speakerKey to voice)
    }

    fun setUseCustomSkit(use: Boolean) {
        _useCustomSkit.value = use
    }

    fun updateCustomSkitText(text: String) {
        _customSkitText.value = text
    }

    fun loadSampleTeaShopSkit() {
        _customSkitText.value = NeuralVoiceCatalog.sampleTeaShopTanglishSkit
        _useCustomSkit.value = true
        _voiceOverridesBySpeaker.value = emptyMap()
        _toastMessage.value = "Loaded Tea-Shop Tanglish skit (Master, Buyer 1, Buyer 2)"
    }

    fun applyComedyPack(short: ShortProject, pack: ComedySkitPack) {
        _customSkitText.value = pack.script
        _useCustomSkit.value = true
        _voiceOverridesBySpeaker.value = emptyMap()
        val nextCfg = short.editConfig.copy(
            templatePreset = pack.template.name,
            layoutStyle = pack.layoutStyle.name,
            captionAccentColor = pack.accentColor.name,
            badgeText = pack.badgeText,
            musicTrack = pack.musicTrack.name,
            karaokeCaptions = true,
            showTickerBar = true
        )
        updateShortEditConfig(short.id, nextCfg)
        _toastMessage.value = "Applied ${pack.title} pack — ${pack.copyrightSafeTip}"
    }

    fun setDialoguePace(pace: Float) {
        _dialoguePace.value = pace.coerceIn(0.94f, 1.18f)
    }

    fun setTurnPauseMs(ms: Int) {
        _turnPauseMs.value = ms.coerceIn(200, 450)
    }

    fun updateBroadcastMixConfig(config: BroadcastMixConfig) {
        _broadcastMixConfig.value = config
    }

    fun previewCastVoice(short: ShortProject, assignment: CharacterCastAssignment) {
        if (_isPreviewingVoiceId.value != null) return
        viewModelScope.launch {
            _isPreviewingVoiceId.value = assignment.assignedVoice.id
            try {
                val activeScript = if (_useCustomSkit.value && _customSkitText.value.isNotBlank()) {
                    _customSkitText.value
                } else {
                    short.fullNarrationScript
                }
                val analysis = AutoVoiceRouter.analyzeScript(
                    scriptText = activeScript,
                    category = short.category,
                    overridesBySpeaker = _voiceOverridesBySpeaker.value,
                    defaultPauseMs = _turnPauseMs.value
                )
                val sampleLine = analysis.lines
                    .firstOrNull { it.normalizedSpeakerKey == assignment.normalizedKey }
                    ?.processedText
                    .orEmpty()
                    .take(110)

                neuralVoiceEngine.synthesizePreviewClip(
                    voice = assignment.assignedVoice,
                    languageMix = analysis.languageMix,
                    emotion = assignment.primaryEmotion,
                    customSampleLine = sampleLine
                ).onSuccess { clip ->
                    playAudioFile(clip.wavFile)
                    _toastMessage.value = if (clip.usedEngine == com.example.data.VoiceProviderEngine.ON_DEVICE_NEURAL && clip.fallbackReason != null) {
                        "Offline device fallback: ${assignment.assignedVoice.displayName} (${clip.fallbackReason})"
                    } else {
                        "Preview: ${assignment.assignedVoice.displayName} (${clip.usedEngine.badge})"
                    }
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Preview failed."
                }
            } finally {
                _isPreviewingVoiceId.value = null
            }
        }
    }

    fun renderSmartBroadcastVoiceover(short: ShortProject) {
        if (_isRenderingMasterBroadcast.value) return
        viewModelScope.launch {
            _isRenderingMasterBroadcast.value = true
            _masterRenderProgress.value = 0.05f
            _masterRenderStatus.value = "Analyzing script & casting voices…"
            val tempDir = File(appContext.filesDir, "audio/tmp_cast_${System.currentTimeMillis()}").apply { mkdirs() }
            try {
                val scriptToRender = if (_useCustomSkit.value && _customSkitText.value.isNotBlank()) {
                    _customSkitText.value
                } else {
                    short.fullNarrationScript
                }
                val analysis = AutoVoiceRouter.analyzeScript(
                    scriptText = scriptToRender,
                    category = short.category,
                    overridesBySpeaker = if (_autoCastEnabled.value) _voiceOverridesBySpeaker.value else _voiceOverridesBySpeaker.value,
                    defaultPauseMs = _turnPauseMs.value
                )
                if (analysis.lines.isEmpty()) {
                    _toastMessage.value = "Script is empty. Enter dialogue or generate news first."
                    return@launch
                }

                val castByKey = analysis.characterCast.associateBy { it.normalizedKey }
                val defaultAssignment = analysis.characterCast.first()
                val clips = mutableListOf<SkitAudioStitcher.StitchInputClip>()
                val usedEngines = mutableSetOf<String>()

                analysis.lines.forEachIndexed { idx, line ->
                    val assignment = castByKey[line.normalizedSpeakerKey] ?: defaultAssignment
                    _masterRenderStatus.value = "Voicing ${line.speaker} (${idx + 1}/${analysis.lines.size})…"
                    _masterRenderProgress.value = 0.08f + (0.62f * (idx.toFloat() / analysis.lines.size.coerceAtLeast(1)))
                    val clipFile = File(tempDir, "line_${idx.toString().padStart(3, '0')}.wav")
                    val res = neuralVoiceEngine.synthesizeLineToWav(
                        text = line.ssmlText.ifBlank { line.processedText },
                        voice = assignment.assignedVoice,
                        languageMix = analysis.languageMix,
                        emotion = line.emotionCue,
                        speakingRate = (_dialoguePace.value * (assignment.speakingRate / 1.05f)).coerceIn(0.92f, 1.22f),
                        outputFile = clipFile
                    )
                    val synth = res.getOrElse { err ->
                        _toastMessage.value = "Voice synthesis failed on line ${idx + 1}: ${err.localizedMessage}"
                        return@launch
                    }
                    usedEngines.add(synth.usedEngine.badge)
                    clips.add(SkitAudioStitcher.StitchInputClip(line, assignment, synth.wavFile))
                }

                _masterRenderStatus.value = "Stitching & generating SRT/JSON timestamps…"
                _masterRenderProgress.value = 0.74f
                val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                val rawMasterFile = File(audioDir, "cast_raw_${short.id}_${System.currentTimeMillis()}.wav")
                val stitchRes = SkitAudioStitcher.stitchClipsWithTimestamps(
                    clips = clips,
                    outputMasterWav = rawMasterFile,
                    pauseOverrideMs = _turnPauseMs.value,
                    isMultiSpeaker = analysis.isMultiSpeaker,
                    usedProviderSummary = usedEngines.joinToString(" + ")
                )
                val stitched = stitchRes.getOrElse { err ->
                    _toastMessage.value = "Audio stitch failed: ${err.localizedMessage}"
                    return@launch
                }

                _masterRenderStatus.value = "Applying auto-ducking, SFX & -14 LUFS master…"
                _masterRenderProgress.value = 0.88f
                val finalMasterFile = File(audioDir, "broadcast_master_${short.id}_${System.currentTimeMillis()}.wav")
                val mixRes = BroadcastAudioMixer.mixBroadcastMaster(
                    voiceWavFile = rawMasterFile,
                    lineTimings = stitched.lineTimings,
                    category = short.category,
                    config = _broadcastMixConfig.value,
                    outputWavFile = finalMasterFile
                )
                val mixed = mixRes.getOrNull()
                val activeAudioFile = mixed?.mixedWavFile ?: rawMasterFile
                val activeDurationMs = mixed?.durationMs ?: stitched.totalDurationMs

                _lastStitchedResult.value = stitched.copy(
                    masterWavPath = activeAudioFile.absolutePath,
                    masterFileName = activeAudioFile.name,
                    totalDurationMs = activeDurationMs
                )
                _lastBroadcastMixResult.value = mixed

                val captionsMaps = stitched.captionSegments.take(200).map { seg ->
                    buildMap<String, Any> {
                        put("startMs", seg.startMs.coerceAtLeast(0L))
                        put("endMs", seg.endMs.coerceAtLeast(seg.startMs + 200L))
                        put("text", seg.text.take(200))
                        put("accentWord", seg.accentWord.take(60))
                        if (seg.speaker.isNotBlank()) put("speaker", seg.speaker.take(32))
                        if (seg.speakerColorHex != 0L) put("speakerColorHex", seg.speakerColorHex)
                    }
                }

                val updates = mutableMapOf<String, Any?>(
                    "localVoiceoverReady" to true,
                    "audioFileName" to activeAudioFile.name,
                    "audioDurationMs" to activeDurationMs.coerceIn(1000L, 1_200_000L),
                    "captions" to captionsMaps,
                    "status" to ShortStatus.VOICE_READY.name
                )
                if (_useCustomSkit.value && _customSkitText.value.isNotBlank()) {
                    updates["scriptBody"] = _customSkitText.value.take(25_000)
                }

                repository.updateShort(short.id, updates)
                _masterRenderProgress.value = 1f
                _toastMessage.value = "Broadcast master ready (${activeDurationMs / 1000}s) via ${usedEngines.joinToString("+")}!"
            } finally {
                runCatching { tempDir.deleteRecursively() }
                _isRenderingMasterBroadcast.value = false
                _masterRenderStatus.value = ""
            }
        }
    }

    fun toggleUseMatchedVoiceSignature(enabled: Boolean) {
        _useMatchedVoiceSignature.value = enabled
        if (enabled) {
            val sig = _voiceSignature.value
            if (sig != null) {
                val matched = NeuralVoiceCatalog.voices.firstOrNull { it.id == sig.matchedVoiceId }
                if (matched != null) {
                    _voiceOverridesBySpeaker.value = mapOf("narrator" to matched)
                    _dialoguePace.value = sig.tunedPaceFactor.coerceIn(0.94f, 1.18f)
                }
                _toastMessage.value = "Applied your voice match: ${sig.matchedVoiceName}"
            }
        } else {
            _voiceOverridesBySpeaker.value = _voiceOverridesBySpeaker.value - "narrator"
        }
    }

    fun startMatcherSampleRecording() {
        val fileName = "user_voice_sig_${System.currentTimeMillis()}.m4a"
        audioHelper.startRecording(fileName).onSuccess {
            _isRecordingMatcherSample.value = true
            ampJob?.cancel()
            ampJob = viewModelScope.launch {
                audioHelper.pollAmplitudeFlow().collect {}
            }
        }.onFailure { err ->
            _toastMessage.value = "Mic error: ${err.localizedMessage}"
        }
    }

    fun stopAndAnalyzeMatcherSample() {
        ampJob?.cancel()
        _isRecordingMatcherSample.value = false
        val (file, _) = audioHelper.stopRecording()
        if (file == null) {
            _toastMessage.value = "Recording was too short. Try speaking for 5–15 seconds."
            return
        }
        analyzeVoiceSampleFile(file)
    }

    fun importAndAnalyzeVoiceSampleUri(uri: Uri) {
        viewModelScope.launch {
            val fileName = "imported_sig_${System.currentTimeMillis()}.m4a"
            audioHelper.copyPickedAudioToInternal(uri, fileName).onSuccess { (file, _) ->
                analyzeVoiceSampleFile(file)
            }.onFailure { err ->
                _toastMessage.value = "Sample import failed: ${err.localizedMessage}"
            }
        }
    }

    private fun analyzeVoiceSampleFile(file: File) {
        if (_isAnalyzingSample.value) return
        viewModelScope.launch {
            _isAnalyzingSample.value = true
            try {
                voiceSampleMatcher.analyzeSample(file).onSuccess { sig ->
                    _voiceSignature.value = sig
                    _useMatchedVoiceSignature.value = true
                    val matched = NeuralVoiceCatalog.voices.firstOrNull { it.id == sig.matchedVoiceId }
                    if (matched != null) {
                        _voiceOverridesBySpeaker.value = mapOf("narrator" to matched)
                        _dialoguePace.value = sig.tunedPaceFactor.coerceIn(0.94f, 1.18f)
                    }
                    _toastMessage.value = "Voice matched! ${sig.toneLabel} → ${sig.matchedVoiceName}"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Could not analyze voice sample."
                }
            } finally {
                _isAnalyzingSample.value = false
            }
        }
    }

    fun clearVoiceSignature() {
        voiceSampleMatcher.clearSignature()
        _voiceSignature.value = null
        _useMatchedVoiceSignature.value = false
        _voiceOverridesBySpeaker.value = _voiceOverridesBySpeaker.value - "narrator"
        _toastMessage.value = "Saved voice sample cleared"
    }

    fun polishActiveVoiceoverWithBroadcastMix(short: ShortProject) {
        val sourceFile = resolveShortAudioFile(short)
        if (sourceFile == null || !sourceFile.exists()) {
            _toastMessage.value = "Record or generate a voiceover first to apply Broadcast Mix."
            return
        }
        if (_isPolishingMicAudio.value) return
        viewModelScope.launch {
            _isPolishingMicAudio.value = true
            try {
                val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                val cleanWav = File(audioDir, "mic_clean_${short.id}_${System.currentTimeMillis()}.wav")
                val decoded = voiceSampleMatcher.convertAnyAudioToBroadcastWav(sourceFile, cleanWav)
                    .getOrElse { err ->
                        _toastMessage.value = "Decode failed: ${err.localizedMessage}"
                        return@launch
                    }
                val (wavFile, durMs) = decoded
                val timings = if (short.captions.isNotEmpty()) {
                    short.captions.mapIndexed { idx, seg ->
                        SyncedLineTiming(
                            lineIndex = idx,
                            speaker = seg.speaker.ifBlank { "My Voice" },
                            speakerColorHex = if (seg.speakerColorHex != 0L) seg.speakerColorHex else NeuralVoiceCatalog.SPEAKER_PALETTE_HEX[0],
                            voiceName = "My Voice",
                            text = seg.text,
                            emotionLabel = "Natural Mic",
                            startMs = seg.startMs.coerceIn(0L, durMs),
                            endMs = seg.endMs.coerceIn(seg.startMs + 200L, durMs.coerceAtLeast(seg.startMs + 200L))
                        )
                    }
                } else {
                    listOf(
                        SyncedLineTiming(
                            lineIndex = 0,
                            speaker = "My Voice",
                            speakerColorHex = NeuralVoiceCatalog.SPEAKER_PALETTE_HEX[0],
                            voiceName = "My Voice",
                            text = short.hook.ifBlank { short.title },
                            emotionLabel = "Natural Mic",
                            startMs = 0L,
                            endMs = durMs
                        )
                    )
                }

                val outMixed = File(audioDir, "mic_broadcast_${short.id}_${System.currentTimeMillis()}.wav")
                val mixResult = BroadcastAudioMixer.mixBroadcastMaster(
                    voiceWavFile = wavFile,
                    lineTimings = timings,
                    category = short.category,
                    config = _broadcastMixConfig.value,
                    outputWavFile = outMixed
                )
                runCatching { cleanWav.delete() }
                mixResult.onSuccess { mixed ->
                    _lastBroadcastMixResult.value = mixed
                    repository.updateShort(
                        short.id,
                        mapOf(
                            "localVoiceoverReady" to true,
                            "audioFileName" to mixed.mixedWavFile.name,
                            "audioDurationMs" to mixed.durationMs.coerceIn(1000L, 1_200_000L),
                            "status" to ShortStatus.VOICE_READY.name
                        )
                    )
                    _toastMessage.value = "Polished your voiceover (${mixed.durationMs / 1000}s) with ducked BGM, ${mixed.sfxCueCount} SFX & -14 LUFS!"
                }.onFailure { err ->
                    _toastMessage.value = "Broadcast polish failed: ${err.localizedMessage}"
                }
            } finally {
                _isPolishingMicAudio.value = false
            }
        }
    }

    fun saveCloneServerConfig(config: CloneServerConfig) {
        val clean = config.copy(
            serverUrl = config.serverUrl.trim().trimEnd('/'),
            bearerToken = config.bearerToken.trim()
        )
        cloneClient.saveConfig(clean)
        _cloneServerConfig.value = clean
        _toastMessage.value = if (clean.enabled) {
            "Custom AI Voice Clone Server enabled!"
        } else {
            "Custom clone server paused (using free built-in voices)"
        }
    }

    fun testAndSaveCloneServer(serverUrl: String, bearerToken: String) {
        if (_isTestingCloneServer.value) return
        viewModelScope.launch {
            _isTestingCloneServer.value = true
            try {
                val res = cloneClient.testHealth(serverUrl, bearerToken)
                res.onSuccess { status ->
                    val next = CloneServerConfig(
                        serverUrl = serverUrl.trim().trimEnd('/'),
                        bearerToken = bearerToken.trim(),
                        enabled = true,
                        lastStatus = status
                    )
                    cloneClient.saveConfig(next)
                    _cloneServerConfig.value = next
                    _toastMessage.value = status
                }.onFailure { err ->
                    val next = _cloneServerConfig.value.copy(
                        serverUrl = serverUrl.trim().trimEnd('/'),
                        bearerToken = bearerToken.trim(),
                        enabled = false,
                        lastStatus = err.localizedMessage ?: "Connection failed"
                    )
                    cloneClient.saveConfig(next)
                    _cloneServerConfig.value = next
                    _toastMessage.value = err.localizedMessage ?: "Connection failed"
                }
            } finally {
                _isTestingCloneServer.value = false
            }
        }
    }

    private fun logAndSyncNonFatal(err: Throwable, action: String) {
        CrashReporter.recordNonFatal(err, action = action)
        _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
        _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
        viewModelScope.launch {
            repository.uploadPendingCrashLogs(appContext)
            _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
            _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
        }
    }

    fun syncPendingCrashLogs(silent: Boolean = false) {
        if (_isUploadingCrashes.value) return
        viewModelScope.launch {
            _isUploadingCrashes.value = true
            try {
                val res = repository.uploadPendingCrashLogs(appContext)
                _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
                _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
                res.onSuccess { count ->
                    if (!silent) {
                        _toastMessage.value = if (count > 0) {
                            "Uploaded $count crash report(s) to database"
                        } else {
                            "All crash logs are already synced to database"
                        }
                    } else if (count > 0) {
                        _toastMessage.value = "Uploaded $count previous crash report(s) to database"
                    }
                }.onFailure { err ->
                    if (!silent) {
                        _toastMessage.value = "Crash upload failed: ${err.localizedMessage}"
                    }
                }
            } finally {
                _isUploadingCrashes.value = false
            }
        }
    }

    fun clearAllCrashLogs() {
        viewModelScope.launch {
            _isUploadingCrashes.value = true
            try {
                repository.clearCrashLogs(appContext)
                    .onSuccess {
                        _localCrashHistory.value = emptyList()
                        _pendingCrashCount.value = 0
                        _toastMessage.value = "Crash logs cleared"
                    }
                    .onFailure { err ->
                        _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
                        _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
                        _toastMessage.value = "Cleared local logs; cloud clear failed: ${err.localizedMessage}"
                    }
            } finally {
                _isUploadingCrashes.value = false
            }
        }
    }

    fun approveAccessRequest(request: AccessRequest) {
        viewModelScope.launch {
            approvalRepo.reviewRequest(request.userId.ifBlank { request.id }, AccessStatus.APPROVED)
                .onSuccess {
                    _toastMessage.value = "Approved ${request.email}"
                }
                .onFailure { err ->
                    _toastMessage.value = "Could not approve: ${err.localizedMessage}"
                }
        }
    }

    fun rejectAccessRequest(request: AccessRequest) {
        val actionLabel = if (request.statusEnum == AccessStatus.APPROVED) "Revoked" else "Rejected"
        viewModelScope.launch {
            approvalRepo.reviewRequest(request.userId.ifBlank { request.id }, AccessStatus.REJECTED)
                .onSuccess {
                    _toastMessage.value = "$actionLabel ${request.email}"
                }
                .onFailure { err ->
                    _toastMessage.value = "Could not update: ${err.localizedMessage}"
                }
        }
    }

    fun deleteAccessRequest(request: AccessRequest) {
        viewModelScope.launch {
            approvalRepo.deleteRequest(request.userId.ifBlank { request.id })
                .onSuccess {
                    _toastMessage.value = "Removed request for ${request.email}"
                }
                .onFailure { err ->
                    _toastMessage.value = "Delete failed: ${err.localizedMessage}"
                }
        }
    }

    override fun onCleared() {
        super.onCleared()
        youTubeAccessToken = null
        ampJob?.cancel()
        musicPreviewJob?.cancel()
        audioHelper.release()
    }
}
