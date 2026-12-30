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
import com.example.data.CrashAutoRectifier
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
import com.example.data.AbExperiment
import com.example.data.ContentCalendarEntry
import com.example.data.NewsTemplate
import com.example.data.RetentionScorecard
import com.example.data.ShortsLengthPreset
import com.example.data.SyncAccountManager
import com.example.data.SyncAccountState
import com.example.data.ThumbnailConfig
import com.example.data.ThumbnailGenerator
import com.example.data.CaptionAccentColor
import com.example.data.VideoFormatMode
import com.example.data.VideoLayoutStyle
import com.example.data.YouTubeChannelInfo
import com.example.data.YouTubeFormat
import com.example.data.YouTubeHookStyle
import com.example.data.AppWorkspaceSettings
import com.example.data.CaptionFontStyle
import com.example.data.CaptionPosition
import com.example.data.CustomPresentationStyle
import com.example.data.DocumentResearchParser
import com.example.data.ExportFpsPreset
import com.example.data.ExportQualityPreset
import com.example.data.ImagePositionMode
import com.example.data.ImportedVideoAudit
import com.example.data.NewsCategoryFilter
import com.example.data.PresentationSlide
import com.example.data.PresentationStyle
import com.example.data.ProjectVersionSnapshot
import com.example.data.ProjectWorkspaceData
import com.example.data.RenderRecoveryCheckpoint
import com.example.data.ResearchAndScriptAiEngine
import com.example.data.ResearchBrief
import com.example.data.SlideType
import com.example.data.StoryboardScene
import com.example.data.StoryboardVisualType
import com.example.data.StructuredEightPartScript
import com.example.data.StudioWorkspaceStore
import com.example.data.TamilRegister
import com.example.data.YouTubeChannelAnalytics
import com.example.data.YouTubeTrendEngine
import com.example.data.YouTubeUploadResult
import com.example.data.YouTubeUploadService
import com.example.data.YouTubeVideoRenderer
import android.content.Intent
import androidx.core.content.FileProvider
import com.example.data.AutoPilotScheduleConfig
import com.example.data.NewsSourceFilter
import com.example.data.ProLayoutTemplate
import com.example.data.ProLayoutsCatalog
import com.example.data.SarvamTtsService
import com.example.data.ScriptLanguageMix
import com.example.data.VoiceProviderEngine
import com.example.ui.screens.AiHubChatMessage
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
    private val sarvamTtsService = SarvamTtsService(appContext, audioHelper)
    private val voiceSampleMatcher = VoiceSampleMatcher(appContext)
    private val cloneClient = SelfHostedCloneClient(appContext)
    private val workspaceStore = StudioWorkspaceStore(appContext)
    private val documentParser = DocumentResearchParser(appContext)
    private val proAiEngine = ResearchAndScriptAiEngine()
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

    private val _selectedCategoryFilter = MutableStateFlow(NewsCategoryFilter.ALL)
    val selectedCategoryFilter: StateFlow<NewsCategoryFilter> = _selectedCategoryFilter.asStateFlow()

    private val _selectedSourceFilter = MutableStateFlow(NewsSourceFilter.ALL)
    val selectedSourceFilter: StateFlow<NewsSourceFilter> = _selectedSourceFilter.asStateFlow()

    private val _activeFormat = MutableStateFlow(YouTubeFormat.SHORTS_9_16)
    val activeFormat: StateFlow<YouTubeFormat> = _activeFormat.asStateFlow()

    private val _newsState = MutableStateFlow<UiState<List<NewsArticle>>>(UiState.Loading)
    val newsState: StateFlow<UiState<List<NewsArticle>>> = _newsState.asStateFlow()

    private val _activeShortId = MutableStateFlow<String?>(null)
    val activeShortId: StateFlow<String?> = _activeShortId.asStateFlow()

    private val _isGeneratingScript = MutableStateFlow(false)
    val isGeneratingScript: StateFlow<Boolean> = _isGeneratingScript.asStateFlow()

    private val _isRewritingScript = MutableStateFlow(false)
    val isRewritingScript: StateFlow<Boolean> = _isRewritingScript.asStateFlow()

    private val _isAiGeneratingThumbnail = MutableStateFlow(false)
    val isAiGeneratingThumbnail: StateFlow<Boolean> = _isAiGeneratingThumbnail.asStateFlow()

    private val _sarvamUserKey = MutableStateFlow(sarvamTtsService.getSavedUserApiKey())
    val sarvamUserKey: StateFlow<String> = _sarvamUserKey.asStateFlow()

    private val _sarvamKeyConfigured = MutableStateFlow(sarvamTtsService.isConfigured())
    val sarvamKeyConfigured: StateFlow<Boolean> = _sarvamKeyConfigured.asStateFlow()

    private val _autoPilotConfig = MutableStateFlow(workspaceStore.loadAutoPilotConfig())
    val autoPilotConfig: StateFlow<AutoPilotScheduleConfig> = _autoPilotConfig.asStateFlow()

    private val _multiAiPersona = MutableStateFlow("Gemini")
    val multiAiPersona: StateFlow<String> = _multiAiPersona.asStateFlow()

    private val _multiAiMessages = MutableStateFlow<List<AiHubChatMessage>>(emptyList())
    val multiAiMessages: StateFlow<List<AiHubChatMessage>> = _multiAiMessages.asStateFlow()

    private val _isSendingAiChat = MutableStateFlow(false)
    val isSendingAiChat: StateFlow<Boolean> = _isSendingAiChat.asStateFlow()

    // --- Pro News Studio Workspace, Multi-Source Research, Bilingual & Settings State ---
    private val _workspaceSettings = MutableStateFlow(workspaceStore.loadSettings())
    val workspaceSettings: StateFlow<AppWorkspaceSettings> = _workspaceSettings.asStateFlow()

    private val _workspaceById = MutableStateFlow<Map<String, ProjectWorkspaceData>>(emptyMap())
    val workspaceById: StateFlow<Map<String, ProjectWorkspaceData>> = _workspaceById.asStateFlow()

    private val _customStyles = MutableStateFlow(workspaceStore.loadCustomStyles())
    val customStyles: StateFlow<List<CustomPresentationStyle>> = _customStyles.asStateFlow()

    private val _calendarEntries = MutableStateFlow(workspaceStore.loadCalendarEntries())
    val calendarEntries: StateFlow<List<ContentCalendarEntry>> = _calendarEntries.asStateFlow()

    private val _abExperiments = MutableStateFlow(workspaceStore.loadAbExperiments())
    val abExperiments: StateFlow<List<AbExperiment>> = _abExperiments.asStateFlow()

    private val _renderCheckpoint = MutableStateFlow(workspaceStore.loadRenderCheckpoint())
    val renderCheckpoint: StateFlow<RenderRecoveryCheckpoint?> = _renderCheckpoint.asStateFlow()

    private val _researchBrief = MutableStateFlow<ResearchBrief?>(null)
    val researchBrief: StateFlow<ResearchBrief?> = _researchBrief.asStateFlow()

    private val _isResearching = MutableStateFlow(false)
    val isResearching: StateFlow<Boolean> = _isResearching.asStateFlow()

    private val _isImportingSource = MutableStateFlow(false)
    val isImportingSource: StateFlow<Boolean> = _isImportingSource.asStateFlow()

    private val _isGeneratingStoryboard = MutableStateFlow(false)
    val isGeneratingStoryboard: StateFlow<Boolean> = _isGeneratingStoryboard.asStateFlow()

    private val _isAnalyzingVideo = MutableStateFlow(false)
    val isAnalyzingVideo: StateFlow<Boolean> = _isAnalyzingVideo.asStateFlow()

    private val _isRegeneratingLineIdx = MutableStateFlow<Int?>(null)
    val isRegeneratingLineIdx: StateFlow<Int?> = _isRegeneratingLineIdx.asStateFlow()

    private val _youTubeAnalytics = MutableStateFlow<YouTubeChannelAnalytics?>(null)
    val youTubeAnalytics: StateFlow<YouTubeChannelAnalytics?> = _youTubeAnalytics.asStateFlow()

    private val _isLoadingYouTubeAnalytics = MutableStateFlow(false)
    val isLoadingYouTubeAnalytics: StateFlow<Boolean> = _isLoadingYouTubeAnalytics.asStateFlow()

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

    // OAuth access tokens strictly held in memory only — never persisted or logged.
    private var youTubeAccessToken: String? = null
    private var youTubeAnalyticsToken: String? = null

    private val _isGeneratingThumbnail = MutableStateFlow(false)
    val isGeneratingThumbnail: StateFlow<Boolean> = _isGeneratingThumbnail.asStateFlow()

    private val _lastThumbnailFile = MutableStateFlow<File?>(null)
    val lastThumbnailFile: StateFlow<File?> = _lastThumbnailFile.asStateFlow()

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

    private val reconciledCloudCrashIds = mutableSetOf<String>()

    init {
        refreshNews(NewsLanguage.BILINGUAL)
        syncAccountManager.refreshState()
        checkForAppUpdate(openDialogEvenIfUpToDate = false)
        runStartupCrashAutoTrigger()
        viewModelScope.launch {
            crashLogsState.collect { logs ->
                logs.filter { !it.autoRectified && it.id.isNotBlank() && it.id !in reconciledCloudCrashIds }
                    .forEach { unfixed ->
                        reconciledCloudCrashIds.add(unfixed.id)
                        repository.reconcileCloudCrashLog(
                            appContext = appContext,
                            entry = unfixed,
                            triggerSource = CrashAutoRectifier.TRIGGER_CLOUD_RECONCILE
                        )
                        _workspaceSettings.value = workspaceStore.loadSettings()
                        _renderCheckpoint.value = workspaceStore.loadRenderCheckpoint()
                        _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
                    }
            }
        }
        viewModelScope.launch {
            shortsState.collect { state ->
                val list = (state as? UiState.Success)?.data.orEmpty()
                if (list.isNotEmpty()) {
                    val map = _workspaceById.value.toMutableMap()
                    var changed = false
                    list.forEach { proj ->
                        if (proj.id.isNotBlank() && proj.id !in map) {
                            map[proj.id] = workspaceStore.loadProjectWorkspace(proj.id)
                            changed = true
                        }
                    }
                    if (changed) _workspaceById.value = map
                }
            }
        }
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

    fun refreshNews(
        language: NewsLanguage = _selectedLanguage.value,
        categoryFilter: NewsCategoryFilter = _selectedCategoryFilter.value,
        sourceFilter: NewsSourceFilter = _selectedSourceFilter.value
    ) {
        _selectedCategoryFilter.value = categoryFilter
        _selectedSourceFilter.value = sourceFilter
        viewModelScope.launch {
            _newsState.value = UiState.Loading
            val result = newsRepo.fetchLiveNews(language, categoryFilter, sourceFilter)
            _newsState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Unable to fetch news feeds.") }
            )
        }
    }

    fun setSourceFilter(sourceFilter: NewsSourceFilter) {
        refreshNews(_selectedLanguage.value, _selectedCategoryFilter.value, sourceFilter)
    }

    fun setActiveFormat(format: YouTubeFormat) {
        _activeFormat.value = format
    }

    fun searchNews(query: String, language: NewsLanguage = _selectedLanguage.value) {
        viewModelScope.launch {
            _newsState.value = UiState.Loading
            val result = newsRepo.searchTopicFeeds(query, language)
            _newsState.value = result.fold(
                onSuccess = { UiState.Success(it) },
                onFailure = { UiState.Error(it.localizedMessage ?: "Search failed.") }
            )
        }
    }

    fun importArticleFromUrl(url: String, onLoaded: (NewsArticle) -> Unit = {}) {
        if (_isImportingSource.value) return
        viewModelScope.launch {
            _isImportingSource.value = true
            try {
                documentParser.fetchUrlArticle(url)
                    .onSuccess { article ->
                        prependImportedArticle(article)
                        _toastMessage.value = "Loaded article: ${article.title.take(40)}"
                        onLoaded(article)
                    }
                    .onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Failed to read URL."
                    }
            } finally {
                _isImportingSource.value = false
            }
        }
    }

    fun importDocumentFromUri(uri: Uri, onLoaded: (NewsArticle) -> Unit = {}) {
        if (_isImportingSource.value) return
        viewModelScope.launch {
            _isImportingSource.value = true
            try {
                documentParser.extractDocument(uri)
                    .onSuccess { article ->
                        prependImportedArticle(article)
                        _toastMessage.value = "Extracted ${article.source}"
                        onLoaded(article)
                    }
                    .onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Document import failed."
                    }
            } finally {
                _isImportingSource.value = false
            }
        }
    }

    private fun prependImportedArticle(article: NewsArticle) {
        val current = (_newsState.value as? UiState.Success)?.data.orEmpty()
        _newsState.value = UiState.Success(listOf(article) + current.filterNot { it.id == article.id })
    }

    fun clearResearchBrief() {
        _researchBrief.value = null
    }

    fun researchSelectedSources(
        topic: String,
        sources: List<NewsArticle>,
        outputLanguage: NewsLanguage
    ) {
        if (_isResearching.value) return
        viewModelScope.launch {
            _isResearching.value = true
            try {
                proAiEngine.researchMultipleSources(topic, sources, outputLanguage)
                    .onSuccess { brief ->
                        _researchBrief.value = brief
                        _toastMessage.value = "Verified ${brief.verifiedFacts.size} facts • ${brief.disputedClaims.size} disputed"
                    }
                    .onFailure { err ->
                        logAndSyncNonFatal(err, "Multi-source Research")
                        _toastMessage.value = err.localizedMessage ?: "Fact research failed."
                    }
            } finally {
                _isResearching.value = false
            }
        }
    }

    fun saveCustomPresentationStyle(style: CustomPresentationStyle) {
        val next = listOf(style) + _customStyles.value.filterNot { it.id == style.id }
        _customStyles.value = next.take(12)
        workspaceStore.saveCustomStyles(next.take(12))
        _toastMessage.value = "Saved custom style: ${style.name}"
    }

    fun updateWorkspaceSettings(settings: AppWorkspaceSettings) {
        _workspaceSettings.value = settings
        workspaceStore.saveSettings(settings)
    }

    fun saveProjectWorkspace(data: ProjectWorkspaceData) {
        val updated = data.copy(lastAutosaveMs = System.currentTimeMillis())
        workspaceStore.saveProjectWorkspace(updated)
        _workspaceById.value = _workspaceById.value + (updated.shortId to updated)
    }

    fun getOrLoadWorkspace(shortId: String): ProjectWorkspaceData {
        return _workspaceById.value[shortId] ?: workspaceStore.loadProjectWorkspace(shortId).also {
            if (shortId.isNotBlank()) _workspaceById.value = _workspaceById.value + (shortId to it)
        }
    }

    fun generateProScript(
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
        researchBrief: ResearchBrief? = _researchBrief.value,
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
                val res = proAiEngine.generateStructuredEightPartScript(
                    headline = headline,
                    summary = summary,
                    sourceName = sourceName,
                    sourceUrl = sourceUrl,
                    category = category,
                    outputLanguage = outputLanguage,
                    presentationStyle = presentationStyle,
                    customStyle = customStyle,
                    tamilRegister = tamilRegister,
                    targetSeconds = targetSeconds,
                    formatMode = formatMode,
                    researchBrief = researchBrief
                )
                res.onSuccess { pro ->
                    val project = buildShortProjectFromGenerated(
                        generated = pro.generated,
                        headline = headline,
                        sourceName = sourceName,
                        sourceUrl = sourceUrl,
                        category = category,
                        outputLanguage = outputLanguage,
                        formatMode = formatMode,
                        badgeOverride = presentationStyle.defaultBadge,
                        sourceAuthor = sourceAuthor,
                        sourcePublishedLabel = sourcePublishedLabel,
                        sourceImageUrl = sourceImageUrl,
                        sourceImageCredit = sourceImageCredit
                    )
                    repository.createShort(project).onSuccess { newId ->
                        val settings = _workspaceSettings.value
                        val ws = ProjectWorkspaceData(
                            shortId = newId,
                            presentationStyle = presentationStyle,
                            customStyleName = customStyle?.name.orEmpty(),
                            tamilRegister = tamilRegister,
                            eightPartScript = pro.eightPart,
                            researchBrief = researchBrief,
                            thumbnailConfig = ThumbnailConfig(
                                headlineText = pro.generated.thumbnailHook.ifBlank { pro.generated.title.take(36) },
                                subLabel = sourceName.ifBlank { category },
                                badgeText = presentationStyle.defaultBadge
                            ),
                            captionPosition = settings.defaultCaptionPosition,
                            captionFontStyle = settings.defaultCaptionFont
                        )
                        saveProjectWorkspace(ws)
                        _activeShortId.value = newId
                        _toastMessage.value = "8-Part ${presentationStyle.label} script ready! Fetching photos…"
                        onCreated(newId)
                        autoBuildRealPhotoSlideshow(project.copy(id = newId), project.editConfig)
                    }.onFailure { err ->
                        _toastMessage.value = "Failed to save project: ${err.localizedMessage}"
                    }
                }.onFailure { err ->
                    logAndSyncNonFatal(err, "Generate 8-Part Script")
                    _toastMessage.value = err.localizedMessage ?: "Script generation failed."
                }
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    fun generateBilingualTwinProjects(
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
        researchBrief: ResearchBrief? = _researchBrief.value,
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
                val res = proAiEngine.generateBilingualTwinScripts(
                    headline = headline,
                    summary = summary,
                    sourceName = sourceName,
                    sourceUrl = sourceUrl,
                    category = category,
                    presentationStyle = presentationStyle,
                    customStyle = customStyle,
                    tamilRegister = tamilRegister,
                    targetSeconds = targetSeconds,
                    formatMode = formatMode,
                    researchBrief = researchBrief
                )
                res.onSuccess { twin ->
                    val taProject = buildShortProjectFromGenerated(
                        generated = twin.tamilScript,
                        headline = headline,
                        sourceName = sourceName,
                        sourceUrl = sourceUrl,
                        category = category,
                        outputLanguage = NewsLanguage.TAMIL,
                        formatMode = formatMode,
                        badgeOverride = presentationStyle.defaultBadge,
                        sourceAuthor = sourceAuthor,
                        sourcePublishedLabel = sourcePublishedLabel,
                        sourceImageUrl = sourceImageUrl,
                        sourceImageCredit = sourceImageCredit
                    )
                    val enProject = buildShortProjectFromGenerated(
                        generated = twin.englishScript,
                        headline = headline,
                        sourceName = sourceName,
                        sourceUrl = sourceUrl,
                        category = category,
                        outputLanguage = NewsLanguage.ENGLISH,
                        formatMode = formatMode,
                        badgeOverride = presentationStyle.defaultBadge,
                        sourceAuthor = sourceAuthor,
                        sourcePublishedLabel = sourcePublishedLabel,
                        sourceImageUrl = sourceImageUrl,
                        sourceImageCredit = sourceImageCredit
                    )
                    val taId = repository.createShort(taProject).getOrElse { err ->
                        _toastMessage.value = "Failed to save Tamil twin: ${err.localizedMessage}"
                        return@launch
                    }
                    val enId = repository.createShort(enProject).getOrElse { "" }
                    val settings = _workspaceSettings.value
                    saveProjectWorkspace(
                        ProjectWorkspaceData(
                            shortId = taId,
                            presentationStyle = presentationStyle,
                            customStyleName = customStyle?.name.orEmpty(),
                            tamilRegister = tamilRegister,
                            eightPartScript = twin.tamilEightPart,
                            researchBrief = researchBrief,
                            bilingualSiblingId = enId,
                            bilingualRole = "TAMIL",
                            thumbnailConfig = ThumbnailConfig(
                                headlineText = twin.tamilScript.thumbnailHook.ifBlank { twin.tamilScript.title.take(36) },
                                subLabel = sourceName,
                                badgeText = presentationStyle.defaultBadge
                            ),
                            captionPosition = settings.defaultCaptionPosition,
                            captionFontStyle = settings.defaultCaptionFont
                        )
                    )
                    if (enId.isNotBlank()) {
                        saveProjectWorkspace(
                            ProjectWorkspaceData(
                                shortId = enId,
                                presentationStyle = presentationStyle,
                                customStyleName = customStyle?.name.orEmpty(),
                                tamilRegister = tamilRegister,
                                eightPartScript = twin.englishEightPart,
                                researchBrief = researchBrief,
                                bilingualSiblingId = taId,
                                bilingualRole = "ENGLISH",
                                thumbnailConfig = ThumbnailConfig(
                                    headlineText = twin.englishScript.thumbnailHook.ifBlank { twin.englishScript.title.take(36) },
                                    subLabel = sourceName,
                                    badgeText = presentationStyle.defaultBadge
                                ),
                                captionPosition = settings.defaultCaptionPosition,
                                captionFontStyle = settings.defaultCaptionFont
                            )
                        )
                    }
                    _activeShortId.value = taId
                    _toastMessage.value = if (enId.isNotBlank()) {
                        "Created linked Tamil + English twin projects!"
                    } else {
                        "Tamil script created!"
                    }
                    onCreated(taId)
                    autoBuildRealPhotoSlideshow(taProject.copy(id = taId), taProject.editConfig)
                }.onFailure { err ->
                    logAndSyncNonFatal(err, "Generate Bilingual Twins")
                    _toastMessage.value = err.localizedMessage ?: "Bilingual twin generation failed."
                }
            } finally {
                _isGeneratingScript.value = false
            }
        }
    }

    private fun buildShortProjectFromGenerated(
        generated: com.example.data.GeneratedShortScript,
        headline: String,
        sourceName: String,
        sourceUrl: String,
        category: String,
        outputLanguage: NewsLanguage,
        formatMode: VideoFormatMode,
        badgeOverride: String,
        sourceAuthor: String,
        sourcePublishedLabel: String,
        sourceImageUrl: String,
        sourceImageCredit: String
    ): ShortProject {
        val kit = brandKit.value
        val useKit = kit.autoApplyToNewShorts
        return ShortProject(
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
                templatePreset = if (useKit) kit.defaultTemplate else NewsTemplate.DAILY_DIGEST_CLEAN.name,
                layoutStyle = if (formatMode == VideoFormatMode.SHORT) VideoLayoutStyle.SPLIT_HEADLINE.name else VideoLayoutStyle.TICKER_BROADCAST.name,
                captionAccentColor = if (useKit) kit.defaultAccentColor else CaptionAccentColor.AMBER_GOLD.name,
                badgeText = if (useKit && kit.defaultBadgeText.isNotBlank()) kit.defaultBadgeText else badgeOverride,
                musicTrack = if (useKit) kit.defaultMusicTrack else MusicTrack.CINEMATIC_RISE.name,
                brandLogoFileName = if (useKit) kit.logoFileName else "",
                brandWatermarkEnabled = if (useKit) kit.watermarkEnabled else false,
                karaokeCaptions = true,
                showProgressBar = true,
                showTickerBar = true,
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
    }

    fun duplicateProject(source: ShortProject) {
        viewModelScope.launch {
            val copyProj = source.copy(
                id = "",
                title = "${source.title.take(90)} (Copy)",
                status = ShortStatus.DRAFT.name,
                localVoiceoverReady = false,
                audioFileName = ""
            )
            repository.createShort(copyProj).onSuccess { newId ->
                workspaceStore.duplicateProjectWorkspace(source.id, newId)
                _workspaceById.value = _workspaceById.value + (newId to workspaceStore.loadProjectWorkspace(newId))
                _activeShortId.value = newId
                _toastMessage.value = "Duplicated project!"
            }.onFailure { err ->
                _toastMessage.value = "Duplicate failed: ${err.localizedMessage}"
            }
        }
    }

    fun renameProject(short: ShortProject, newTitle: String) {
        viewModelScope.launch {
            repository.updateShort(short.id, mapOf("title" to newTitle.take(120)))
                .onSuccess { _toastMessage.value = "Project renamed" }
                .onFailure { _toastMessage.value = "Rename failed: ${it.localizedMessage}" }
        }
    }

    fun saveVersionSnapshot(short: ShortProject, label: String) {
        val ws = getOrLoadWorkspace(short.id)
        val snap = ProjectVersionSnapshot(
            snapshotId = "v_${System.currentTimeMillis()}",
            label = label,
            savedAtMs = System.currentTimeMillis(),
            hook = short.hook,
            scriptBody = short.scriptBody,
            cta = short.cta,
            youtubeTitle = short.youtubeTitle,
            captionsCount = short.captions.size
        )
        saveProjectWorkspace(ws.copy(versions = (ws.versions + snap).takeLast(15)))
        _toastMessage.value = "Saved version snapshot!"
    }

    fun restoreVersionSnapshot(short: ShortProject, snap: ProjectVersionSnapshot) {
        viewModelScope.launch {
            repository.updateShort(
                shortId = short.id,
                updates = mapOf(
                    "hook" to snap.hook,
                    "scriptBody" to snap.scriptBody,
                    "cta" to snap.cta,
                    "youtubeTitle" to snap.youtubeTitle
                )
            ).onSuccess {
                _toastMessage.value = "Restored snapshot: ${snap.label}"
            }
        }
    }

    fun exportProjectBundle(short: ShortProject): File? {
        val ws = getOrLoadWorkspace(short.id)
        return runCatching { workspaceStore.exportProjectBundleFile(short, ws) }.getOrNull()
    }

    fun dismissRenderCheckpoint() {
        _renderCheckpoint.value = null
        workspaceStore.saveRenderCheckpoint(null)
    }

    fun updateCaptionStyling(shortId: String, position: CaptionPosition, font: CaptionFontStyle) {
        val ws = getOrLoadWorkspace(shortId)
        saveProjectWorkspace(ws.copy(captionPosition = position, captionFontStyle = font))
    }

    fun updateEightPartScript(short: ShortProject, eightPart: StructuredEightPartScript) {
        val ws = getOrLoadWorkspace(short.id)
        saveProjectWorkspace(ws.copy(eightPartScript = eightPart))
        val mergedHook = eightPart.openingHook.ifBlank { short.hook }
        val mergedBody = eightPart.toMergedBody().ifBlank { short.scriptBody }
        val mergedCta = eightPart.conclusion.ifBlank { short.cta }
        viewModelScope.launch {
            repository.updateShort(
                shortId = short.id,
                updates = mapOf(
                    "hook" to mergedHook.take(800),
                    "scriptBody" to mergedBody.take(25_000),
                    "cta" to mergedCta.take(600)
                )
            ).onSuccess {
                _toastMessage.value = "8-Part storytelling script saved!"
            }.onFailure { err ->
                _toastMessage.value = "Script save failed: ${err.localizedMessage}"
            }
        }
    }

    fun generateStoryboardAndSlides(short: ShortProject) {
        if (_isGeneratingStoryboard.value) return
        viewModelScope.launch {
            _isGeneratingStoryboard.value = true
            try {
                val existingImgs = buildList {
                    if (short.editConfig.customImageFileName.isNotBlank()) add(short.editConfig.customImageFileName)
                    addAll(short.editConfig.slideshowImageList)
                }.distinct()
                proAiEngine.generateStoryboardAndSlides(short, existingImgs)
                    .onSuccess { (scenes, slides) ->
                        val ws = getOrLoadWorkspace(short.id)
                        saveProjectWorkspace(
                            ws.copy(
                                storyboard = scenes,
                                slides = (slides + ws.slides).distinctBy { it.id }.take(20),
                                storyboardApproved = false
                            )
                        )
                        _toastMessage.value = "Storyboard ready (${scenes.size} scenes, ${slides.size} slides)!"
                    }
                    .onFailure { err ->
                        logAndSyncNonFatal(err, "Generate Storyboard")
                        _toastMessage.value = err.localizedMessage ?: "Storyboard generation failed."
                    }
            } finally {
                _isGeneratingStoryboard.value = false
            }
        }
    }

    fun approveStoryboard(shortId: String, approved: Boolean) {
        val ws = getOrLoadWorkspace(shortId)
        saveProjectWorkspace(ws.copy(storyboardApproved = approved))
        _toastMessage.value = if (approved) "Storyboard approved for rendering!" else "Storyboard unlocked for edits"
    }

    fun updateStoryboardScene(shortId: String, scene: StoryboardScene) {
        val ws = getOrLoadWorkspace(shortId)
        val updated = ws.storyboard.map { if (it.id == scene.id) scene else it }
        saveProjectWorkspace(ws.copy(storyboard = updated))
    }

    fun upsertPresentationSlide(shortId: String, slide: PresentationSlide) {
        val ws = getOrLoadWorkspace(shortId)
        val exists = ws.slides.any { it.id == slide.id }
        val updated = if (exists) {
            ws.slides.map { if (it.id == slide.id) slide else it }
        } else {
            ws.slides + slide
        }
        saveProjectWorkspace(ws.copy(slides = updated.take(24)))
        _toastMessage.value = "Saved slide: ${slide.title.take(28)}"
    }

    fun deletePresentationSlide(shortId: String, slideId: String) {
        val ws = getOrLoadWorkspace(shortId)
        saveProjectWorkspace(
            ws.copy(
                slides = ws.slides.filterNot { it.id == slideId },
                storyboard = ws.storyboard.map { if (it.slideId == slideId) it.copy(slideId = "") else it }
            )
        )
    }

    fun importUserVideoFromUri(shortId: String, uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val vidDir = File(appContext.filesDir, "videos").apply { mkdirs() }
                val fileName = "clip_${shortId}_${System.currentTimeMillis()}.mp4"
                val destFile = File(vidDir, fileName)
                appContext.contentResolver.openInputStream(uri)?.use { input ->
                    destFile.outputStream().use { out -> input.copyTo(out) }
                } ?: throw IllegalStateException("Could not open selected video clip.")

                val mmr = android.media.MediaMetadataRetriever()
                var dur = 5000L
                var w = 1280
                var h = 720
                try {
                    mmr.setDataSource(destFile.absolutePath)
                    dur = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_DURATION)?.toLongOrNull() ?: 5000L
                    w = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_WIDTH)?.toIntOrNull() ?: 1280
                    h = mmr.extractMetadata(android.media.MediaMetadataRetriever.METADATA_KEY_VIDEO_HEIGHT)?.toIntOrNull() ?: 720
                } finally {
                    runCatching { mmr.release() }
                }

                val ws = getOrLoadWorkspace(shortId)
                saveProjectWorkspace(
                    ws.copy(
                        importedVideoFileName = fileName,
                        importedVideoTrimStartMs = 0L,
                        importedVideoTrimEndMs = dur,
                        importedVideoRotateDeg = 0,
                        videoAudit = ImportedVideoAudit(fileName = fileName, durationMs = dur, width = w, height = h)
                    )
                )
                _toastMessage.value = "Original clip imported safely (${dur / 1000}s, ${w}x${h})!"
            } catch (e: Exception) {
                _toastMessage.value = "Video import failed: ${e.localizedMessage}"
            }
        }
    }

    fun updateImportedVideoEdits(
        shortId: String,
        trimStartMs: Long,
        trimEndMs: Long,
        rotateDeg: Int,
        cropMode: String
    ) {
        val ws = getOrLoadWorkspace(shortId)
        saveProjectWorkspace(
            ws.copy(
                importedVideoTrimStartMs = trimStartMs.coerceAtLeast(0L),
                importedVideoTrimEndMs = trimEndMs.coerceAtLeast(trimStartMs + 300L),
                importedVideoRotateDeg = ((rotateDeg % 360) + 360) % 360,
                importedVideoCropMode = cropMode
            )
        )
    }

    fun analyzeImportedVideo(short: ShortProject) {
        if (_isAnalyzingVideo.value) return
        val ws = getOrLoadWorkspace(short.id)
        if (ws.importedVideoFileName.isBlank()) {
            _toastMessage.value = "Import a video clip first."
            return
        }
        viewModelScope.launch {
            _isAnalyzingVideo.value = true
            try {
                val baseAudit = ws.videoAudit ?: ImportedVideoAudit(
                    fileName = ws.importedVideoFileName,
                    durationMs = ws.importedVideoTrimEndMs.coerceAtLeast(5000L),
                    width = 1280,
                    height = 720
                )
                proAiEngine.analyzeImportedVideo(
                    fileName = baseAudit.fileName,
                    durationMs = baseAudit.durationMs,
                    width = baseAudit.width,
                    height = baseAudit.height,
                    associatedScript = short.fullNarrationScript
                ).onSuccess { audit ->
                    saveProjectWorkspace(ws.copy(videoAudit = audit))
                    _toastMessage.value = "Video editorial review ready (${audit.suggestions.size} tips)!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Video analysis failed."
                }
            } finally {
                _isAnalyzingVideo.value = false
            }
        }
    }

    fun regenerateSentenceVoiceLine(
        short: ShortProject,
        lineIndex: Int,
        editedText: String,
        pace: Float,
        pauseAfterMs: Int
    ) {
        if (_isRegeneratingLineIdx.value != null) return
        val cleanEdited = editedText.trim()
        if (cleanEdited.isBlank()) {
            _toastMessage.value = "Enter spoken text for line ${lineIndex + 1}."
            return
        }
        viewModelScope.launch {
            _isRegeneratingLineIdx.value = lineIndex
            try {
                val lines = short.fullNarrationScript
                    .split(Regex("(?<=[.!?।\\n])\\s+|\\n+"))
                    .map { it.trim() }
                    .filter { it.isNotBlank() }
                    .toMutableList()
                if (lines.isEmpty()) lines.add(cleanEdited)
                val targetIdx = lineIndex.coerceIn(0, lines.lastIndex)
                lines[targetIdx] = cleanEdited

                val analysis = AutoVoiceRouter.analyzeScript(
                    scriptText = lines.joinToString("\n"),
                    category = short.category,
                    overridesBySpeaker = _voiceOverridesBySpeaker.value,
                    defaultPauseMs = pauseAfterMs
                )
                val castByKey = analysis.characterCast.associateBy { it.normalizedKey }
                val fallbackAssign = analysis.characterCast.firstOrNull()
                val linesDir = File(appContext.filesDir, "audio/lines/${short.id}").apply { mkdirs() }
                val clips = mutableListOf<SkitAudioStitcher.StitchInputClip>()

                for ((idx, lineObj) in analysis.lines.withIndex()) {
                    val clipFile = File(linesDir, "line_${idx.toString().padStart(3, '0')}.wav")
                    val assign = castByKey[lineObj.normalizedSpeakerKey] ?: fallbackAssign ?: continue
                    val mustSynth = idx == targetIdx || !clipFile.exists() || clipFile.length() <= 64L
                    if (mustSynth) {
                        val synthRes = neuralVoiceEngine.synthesizeLineToWav(
                            text = lineObj.ssmlText.ifBlank { lineObj.processedText },
                            voice = assign.assignedVoice,
                            languageMix = analysis.languageMix,
                            emotion = lineObj.emotionCue,
                            speakingRate = pace.coerceIn(0.85f, 1.25f),
                            outputFile = clipFile
                        )
                        synthRes.getOrElse { err ->
                            _toastMessage.value = "Line ${idx + 1} voice failed: ${err.localizedMessage}"
                            return@launch
                        }
                    }
                    clips.add(SkitAudioStitcher.StitchInputClip(lineObj, assign, clipFile))
                }

                val targetClip = clips.getOrNull(targetIdx)?.wavFile
                if (targetClip != null && targetClip.exists()) {
                    playAudioFile(targetClip)
                }

                val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                val masterWav = File(audioDir, "voiced_${short.id}_${System.currentTimeMillis()}.wav")
                val stitched = SkitAudioStitcher.stitchClipsWithTimestamps(
                    clips = clips,
                    outputMasterWav = masterWav,
                    pauseOverrideMs = pauseAfterMs,
                    isMultiSpeaker = analysis.isMultiSpeaker,
                    usedProviderSummary = "Gemini Expressive TTS"
                ).getOrElse { err ->
                    _toastMessage.value = "Stitch failed: ${err.localizedMessage}"
                    return@launch
                }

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
                repository.updateShort(
                    shortId = short.id,
                    updates = mapOf(
                        "scriptBody" to lines.joinToString("\n\n").take(25_000),
                        "captions" to captionsMaps,
                        "localVoiceoverReady" to true,
                        "audioFileName" to masterWav.name,
                        "audioDurationMs" to stitched.totalDurationMs.coerceIn(1000L, 1_200_000L),
                        "status" to ShortStatus.VOICE_READY.name
                    )
                )
                _toastMessage.value = "Regenerated line ${targetIdx + 1} & updated master audio!"
            } finally {
                _isRegeneratingLineIdx.value = null
            }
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
                _toastMessage.value = "Changes saved locally"
            }.onFailure { err ->
                _toastMessage.value = "Save failed: ${err.localizedMessage}"
            }
        }
    }

    fun deleteShort(shortId: String) {
        viewModelScope.launch {
            repository.deleteShort(shortId).onSuccess {
                workspaceStore.deleteProjectWorkspace(shortId)
                _workspaceById.value = _workspaceById.value - shortId
                if (_activeShortId.value == shortId) _activeShortId.value = null
                _toastMessage.value = "Project deleted"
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
                        com.example.data.VoiceProviderEngine.SARVAM_BULBUL ->
                            "Sarvam 48kHz voice ready: ${activeVoice.displayName} (${secs}s)!"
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
            val ws = getOrLoadWorkspace(short.id)
            val settings = _workspaceSettings.value

            try {
                for (format in formats) {
                    var lastCheckpointBucket = -1
                    val result = videoRenderer.renderFormat(
                        short = short,
                        format = format,
                        channelHandle = handle,
                        voiceoverFile = voiceFile,
                        workspace = ws,
                        qualityPreset = settings.defaultExportQuality,
                        fpsPreset = settings.defaultExportFps,
                        onProgress = { pct ->
                            progressMap[format] = pct
                            _exportProgress.value = progressMap.toMap()
                            val pctInt = (pct * 100).toInt()
                            val bucket = pctInt / 20
                            if (bucket > lastCheckpointBucket && pctInt in 10..95) {
                                lastCheckpointBucket = bucket
                                val cp = RenderRecoveryCheckpoint(
                                    shortId = short.id,
                                    shortTitle = short.title,
                                    formatName = format.name,
                                    progressPercent = pctInt,
                                    savedAtMs = System.currentTimeMillis()
                                )
                                _renderCheckpoint.value = cp
                                workspaceStore.saveRenderCheckpoint(cp)
                            }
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
                    dismissRenderCheckpoint()
                    _toastMessage.value = "Prepared ${finishedBundles.size} ${settings.defaultExportQuality.label} MP4 + SRT/VTT!"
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
                val ws = getOrLoadWorkspace(short.id)
                copyrightService.checkBeforePublish(short, ws).onSuccess { report ->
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

    fun updateThumbnailConfig(shortId: String, config: ThumbnailConfig) {
        val ws = getOrLoadWorkspace(shortId)
        saveProjectWorkspace(ws.copy(thumbnailConfig = config))
    }

    fun importThumbnailSubjectFromUri(shortId: String, uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imgDir = File(appContext.filesDir, "images").apply { mkdirs() }
                val fileName = "thumb_subj_${shortId}_${System.currentTimeMillis()}.jpg"
                val dest = File(imgDir, fileName)
                appContext.contentResolver.openInputStream(uri)?.use { inp ->
                    dest.outputStream().use { out -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Unable to read selected image.")
                val ws = getOrLoadWorkspace(shortId)
                saveProjectWorkspace(ws.copy(thumbnailConfig = ws.thumbnailConfig.copy(subjectImageFileName = fileName)))
                _toastMessage.value = "Thumbnail background photo updated!"
            } catch (e: Exception) {
                _toastMessage.value = "Photo import failed: ${e.localizedMessage}"
            }
        }
    }

    fun importThumbnailForegroundFromUri(shortId: String, uri: Uri) {
        viewModelScope.launch(kotlinx.coroutines.Dispatchers.IO) {
            try {
                val imgDir = File(appContext.filesDir, "images").apply { mkdirs() }
                val fileName = "thumb_fg_${shortId}_${System.currentTimeMillis()}.jpg"
                val dest = File(imgDir, fileName)
                appContext.contentResolver.openInputStream(uri)?.use { inp ->
                    dest.outputStream().use { out -> inp.copyTo(out) }
                } ?: throw IllegalStateException("Unable to read selected cutout photo.")
                val ws = getOrLoadWorkspace(shortId)
                saveProjectWorkspace(ws.copy(thumbnailConfig = ws.thumbnailConfig.copy(foregroundImageFileName = fileName)))
                _toastMessage.value = "Foreground anchor/person cutout updated!"
            } catch (e: Exception) {
                _toastMessage.value = "Cutout import failed: ${e.localizedMessage}"
            }
        }
    }

    fun aiGenerateThumbnailConcept(short: ShortProject) {
        if (_isAiGeneratingThumbnail.value) return
        viewModelScope.launch {
            _isAiGeneratingThumbnail.value = true
            try {
                aiService.generateViralThumbnailConcept(
                    headline = short.sourceHeadline.ifBlank { short.title },
                    category = short.category,
                    language = short.languageEnum
                ).onSuccess { (headlineText, badgeText, presetIdx) ->
                    val ws = getOrLoadWorkspace(short.id)
                    val presetColors = listOf(
                        Triple(0xFFFF3B30L, 0xFF240B12L, 0xFF090B10L),
                        Triple(0xFFFFD000L, 0xFF1A180DL, 0xFF08090CL),
                        Triple(0xFF7C3AEDL, 0xFF1A0F2EL, 0xFF090B14L),
                        Triple(0xFF00E5FFL, 0xFF0C1E2BL, 0xFF070A10L),
                        Triple(0xFFFFFFFFL, 0xFF131A26L, 0xFF0B0F17L),
                        Triple(0xFFFF6D00L, 0xFF24140BL, 0xFF0B0F17L)
                    )
                    val colors = presetColors.getOrElse(presetIdx) { presetColors.first() }
                    val updated = ws.thumbnailConfig.copy(
                        headlineText = headlineText,
                        badgeText = badgeText,
                        templateIndex = presetIdx,
                        accentHex = colors.first,
                        bgTopHex = colors.second,
                        bgBottomHex = colors.third,
                        showFireBadge = true
                    )
                    updateThumbnailConfig(short.id, updated)
                    _toastMessage.value = "Gemini generated high-CTR thumbnail layout!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "AI thumbnail idea failed."
                }
            } finally {
                _isAiGeneratingThumbnail.value = false
            }
        }
    }

    fun generateThumbnailPng(short: ShortProject, config: ThumbnailConfig) {
        if (_isGeneratingThumbnail.value) return
        viewModelScope.launch {
            _isGeneratingThumbnail.value = true
            try {
                updateThumbnailConfig(short.id, config)
                ThumbnailGenerator.generateThumbnailPng(
                    context = appContext,
                    short = short,
                    config = config,
                    saveToGallery = true
                ).onSuccess { file ->
                    _lastThumbnailFile.value = file
                    val dims = if (config.aspectMode == "9:16") "1080×1920" else "1280×720"
                    _toastMessage.value = "$dims Thumbnail saved to Pictures/NewsReelStudio!"
                }.onFailure { err ->
                    _toastMessage.value = "Thumbnail error: ${err.localizedMessage}"
                }
            } finally {
                _isGeneratingThumbnail.value = false
            }
        }
    }

    fun addCalendarEntry(title: String, languageLabel: String, dateLabel: String, shortId: String) {
        val entry = ContentCalendarEntry(
            id = "cal_${System.currentTimeMillis()}",
            title = title,
            languageLabel = languageLabel,
            scheduledDateLabel = dateLabel,
            statusLabel = "Planned",
            shortId = shortId
        )
        val next = (listOf(entry) + _calendarEntries.value).take(60)
        _calendarEntries.value = next
        workspaceStore.saveCalendarEntries(next)
        _toastMessage.value = "Added to upload planner!"
    }

    fun toggleCalendarStatus(entryId: String) {
        val next = _calendarEntries.value.map { e ->
            if (e.id == entryId) {
                val nextStatus = when (e.statusLabel) {
                    "Planned" -> "Scheduled"
                    "Scheduled" -> "Published"
                    else -> "Planned"
                }
                e.copy(statusLabel = nextStatus)
            } else e
        }
        _calendarEntries.value = next
        workspaceStore.saveCalendarEntries(next)
    }

    fun deleteCalendarEntry(entryId: String) {
        val next = _calendarEntries.value.filterNot { it.id == entryId }
        _calendarEntries.value = next
        workspaceStore.saveCalendarEntries(next)
    }

    fun addAbExperiment(shortId: String, variantA: String, variantB: String, notes: String) {
        val exp = AbExperiment(
            id = "ab_${System.currentTimeMillis()}",
            shortId = shortId,
            variantATitle = variantA,
            variantBTitle = variantB,
            notes = notes,
            winnerLabel = "Pending"
        )
        val next = (listOf(exp) + _abExperiments.value).take(40)
        _abExperiments.value = next
        workspaceStore.saveAbExperiments(next)
        _toastMessage.value = "Logged A/B title experiment!"
    }

    fun setAbExperimentWinner(expId: String, winnerLabel: String) {
        val next = _abExperiments.value.map {
            if (it.id == expId) it.copy(winnerLabel = winnerLabel) else it
        }
        _abExperiments.value = next
        workspaceStore.saveAbExperiments(next)
    }

    fun onYouTubeAnalyticsAuthorized(token: String) {
        if (token.isBlank()) {
            _toastMessage.value = "YouTube Analytics authorization returned no token."
            return
        }
        youTubeAnalyticsToken = token
        refreshYouTubeAnalytics()
    }

    fun refreshYouTubeAnalytics() {
        val token = youTubeAnalyticsToken
        if (token.isNullOrBlank()) {
            _toastMessage.value = "Connect YouTube Analytics first."
            return
        }
        if (_isLoadingYouTubeAnalytics.value) return
        viewModelScope.launch {
            _isLoadingYouTubeAnalytics.value = true
            try {
                youTubeUploadService.fetchChannelAnalytics(token)
                    .onSuccess { stats ->
                        _youTubeAnalytics.value = stats
                        _toastMessage.value = "Loaded live analytics for ${stats.title}"
                    }
                    .onFailure { err ->
                        val apiErr = err as? com.example.data.YouTubeApiException
                        if (apiErr?.httpCode == 401 || apiErr?.reason.equals("insufficientPermissions", ignoreCase = true)) {
                            youTubeAnalyticsToken = null
                        }
                        _toastMessage.value = err.localizedMessage ?: "Failed to load YouTube Analytics."
                    }
            } finally {
                _isLoadingYouTubeAnalytics.value = false
            }
        }
    }

    fun uploadShortToYouTube(
        short: ShortProject,
        privacyStatus: String = "private",
        publishAtIsoUtc: String? = null,
        includeCaptions: Boolean = false,
        includeThumbnail: Boolean = false
    ) {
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
                val ws = getOrLoadWorkspace(short.id)
                val settings = _workspaceSettings.value

                if (mp4File == null) {
                    _toastMessage.value = "Rendering ${targetFmt.ratioLabel} video before upload…"
                    val renderResult = videoRenderer.renderFormat(
                        short = short,
                        format = targetFmt,
                        channelHandle = channelHandle.value,
                        voiceoverFile = resolveShortAudioFile(short),
                        workspace = ws,
                        qualityPreset = settings.defaultExportQuality,
                        fpsPreset = settings.defaultExportFps,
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
                    publishAtIsoUtc = publishAtIsoUtc,
                    onProgress = { pct ->
                        _youTubeUploadProgress.value = 0.5f + (pct * 0.42f)
                    }
                )
                uploadResult.onSuccess { res ->
                    val warnings = mutableListOf<String>()
                    if (includeCaptions && short.captions.isNotEmpty()) {
                        val srtText = YouTubeVideoRenderer.buildSrt(short.captions)
                        val langCode = if (short.languageEnum == NewsLanguage.ENGLISH) "en" else "ta"
                        youTubeUploadService.uploadCaptionsSrt(token, res.videoId, srtText, langCode)
                            .onFailure { warnings += "Captions upload skipped (${it.localizedMessage})" }
                    }
                    val thumbFile = _lastThumbnailFile.value
                    if (includeThumbnail && thumbFile != null && thumbFile.exists()) {
                        youTubeUploadService.uploadThumbnail(token, res.videoId, thumbFile)
                            .onFailure { warnings += "Thumbnail set skipped (${it.localizedMessage})" }
                    }

                    _lastYouTubeUpload.value = res
                    _youTubeError.value = null
                    _youTubeUploadProgress.value = 1f
                    repository.updateShort(short.id, mapOf("status" to ShortStatus.EXPORTED.name))
                    _toastMessage.value = if (warnings.isEmpty()) {
                        "Uploaded to YouTube (${res.privacyStatus})!"
                    } else {
                        "Video uploaded! Note: ${warnings.joinToString("; ")}"
                    }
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
                    _toastMessage.value = "Verified $count local project(s) on device"
                }
                .onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "Local storage check failed."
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

    private fun runStartupCrashAutoTrigger() {
        viewModelScope.launch {
            val fixedCount = CrashReporter.runAutoRectificationPass(
                context = appContext,
                triggerSource = CrashAutoRectifier.TRIGGER_STARTUP
            )
            if (fixedCount > 0) {
                _workspaceSettings.value = workspaceStore.loadSettings()
                _renderCheckpoint.value = workspaceStore.loadRenderCheckpoint()
            }
            _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
            _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
            syncPendingCrashLogs(silent = true)
        }
    }

    private fun logAndSyncNonFatal(err: Throwable, action: String) {
        CrashReporter.recordNonFatal(err, action = action)
        _workspaceSettings.value = workspaceStore.loadSettings()
        _renderCheckpoint.value = workspaceStore.loadRenderCheckpoint()
        _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
        _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
        viewModelScope.launch {
            repository.uploadPendingCrashLogs(appContext, CrashAutoRectifier.TRIGGER_NON_FATAL)
            _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
            _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
        }
    }

    fun syncPendingCrashLogs(silent: Boolean = false) {
        if (_isUploadingCrashes.value) return
        viewModelScope.launch {
            _isUploadingCrashes.value = true
            try {
                val trigger = if (silent) {
                    CrashAutoRectifier.TRIGGER_STARTUP
                } else {
                    CrashAutoRectifier.TRIGGER_MANUAL
                }
                val res = repository.uploadPendingCrashLogs(appContext, trigger)
                _workspaceSettings.value = workspaceStore.loadSettings()
                _renderCheckpoint.value = workspaceStore.loadRenderCheckpoint()
                _localCrashHistory.value = CrashReporter.loadLocalHistory(appContext)
                _pendingCrashCount.value = CrashReporter.loadPendingCount(appContext)
                res.onSuccess { count ->
                    if (!silent) {
                        _toastMessage.value = if (count > 0) {
                            "Auto-diagnosed & synced $count crash report(s) to database"
                        } else {
                            "All crash diagnostics are auto-rectified and synced"
                        }
                    } else if (count > 0) {
                        _toastMessage.value = "Auto-rectified & synced $count crash report(s)"
                    }
                }.onFailure { err ->
                    if (!silent) {
                        _toastMessage.value = "Crash sync failed: ${err.localizedMessage}"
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

    fun saveSarvamApiKey(apiKey: String) {
        val clean = apiKey.trim()
        sarvamTtsService.saveUserApiKey(clean)
        _sarvamUserKey.value = sarvamTtsService.getSavedUserApiKey()
        _sarvamKeyConfigured.value = sarvamTtsService.isConfigured()
        _toastMessage.value = if (clean.isBlank()) {
            "Sarvam AI key cleared from device"
        } else {
            "Sarvam AI bulbul:v4-flash key saved privately on device!"
        }
    }

    fun generateSarvamVoiceover(
        short: ShortProject,
        speakerId: String,
        pitch: Float,
        speed: Float
    ) {
        if (_isGeneratingFreeTts.value) return
        viewModelScope.launch {
            _isGeneratingFreeTts.value = true
            try {
                val mix = when (short.languageEnum) {
                    NewsLanguage.TAMIL -> ScriptLanguageMix.TAMIL
                    NewsLanguage.BILINGUAL -> ScriptLanguageMix.TANGLISH
                    NewsLanguage.ENGLISH -> ScriptLanguageMix.ENGLISH
                }
                val routing = sarvamTtsService.recommendAnchorForCategory(short.category)
                val targetSpeaker = speakerId.ifBlank { routing.speakerId }
                val audioDir = File(appContext.filesDir, "audio").apply { mkdirs() }
                val rawWav = File(audioDir, "sarvam_${short.id}_${System.currentTimeMillis()}.wav")

                val sarvamRes = if (sarvamTtsService.isConfigured()) {
                    sarvamTtsService.synthesizeToWav(
                        scriptText = short.fullNarrationScript,
                        languageMix = mix,
                        speakerId = targetSpeaker,
                        pace = speed.coerceIn(0.6f, 1.8f),
                        pitch = (pitch - 1.0f).coerceIn(-0.4f, 0.4f),
                        outputFile = rawWav
                    )
                } else {
                    Result.failure(IllegalStateException("Sarvam key not set"))
                }

                if (sarvamRes.isSuccess) {
                    val outMixed = File(audioDir, "sarvam_master_${short.id}_${System.currentTimeMillis()}.wav")
                    val timings = short.captions.mapIndexed { idx, seg ->
                        SyncedLineTiming(
                            lineIndex = idx,
                            speaker = targetSpeaker,
                            speakerColorHex = NeuralVoiceCatalog.SPEAKER_PALETTE_HEX[0],
                            voiceName = targetSpeaker,
                            text = seg.text,
                            emotionLabel = routing.speakerLabel,
                            startMs = seg.startMs,
                            endMs = seg.endMs
                        )
                    }
                    val mixed = BroadcastAudioMixer.mixBroadcastMaster(
                        voiceWavFile = rawWav,
                        lineTimings = timings,
                        category = short.category,
                        config = _broadcastMixConfig.value,
                        outputWavFile = outMixed
                    ).getOrNull()

                    val finalFile = mixed?.mixedWavFile ?: rawWav
                    val durMs = mixed?.durationMs
                        ?: com.example.data.ElevenLabsVoiceService().probeAudioDurationMs(finalFile)
                            .coerceAtLeast(3000L)
                    repository.updateShort(
                        shortId = short.id,
                        updates = mapOf(
                            "localVoiceoverReady" to true,
                            "audioFileName" to finalFile.name,
                            "audioDurationMs" to durMs,
                            "status" to ShortStatus.VOICE_READY.name
                        )
                    )
                    _toastMessage.value = "Sarvam 48kHz voiceover ready ($targetSpeaker, ${durMs / 1000}s)!"
                } else {
                    // Graceful fallback to NeuralVoiceEngine (Gemini 3.1 Flash TTS / On-device neural)
                    val (autoVoice, _) = AutoVoiceRouter.autoSelectSingleVoice(
                        scriptText = short.fullNarrationScript,
                        category = short.category,
                        mix = mix,
                        isSkit = false
                    )
                    val fallbackFile = File(audioDir, "voice_${short.id}_${System.currentTimeMillis()}.wav")
                    neuralVoiceEngine.synthesizeScriptToWav(
                        scriptText = short.fullNarrationScript,
                        voice = autoVoice,
                        languageMix = mix,
                        emotion = com.example.data.SpeechEmotionCue.WARM_EXPLAINER,
                        speakingRate = speed.coerceIn(0.85f, 1.25f),
                        outputFile = fallbackFile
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
                        val note = if (sarvamTtsService.isConfigured()) "Sarvam fallback -> ${clip.usedEngine.badge}" else "Generated via ${clip.usedEngine.badge}"
                        _toastMessage.value = "$note (${clip.durationMs / 1000}s)!"
                    }.onFailure { err ->
                        _toastMessage.value = err.localizedMessage ?: "Voiceover generation failed."
                    }
                }
            } finally {
                _isGeneratingFreeTts.value = false
            }
        }
    }

    fun shareVoiceWavFile(activityContext: Context, short: ShortProject) {
        val file = resolveShortAudioFile(short)
        if (file == null || !file.exists()) {
            _toastMessage.value = "Generate or record a voiceover first."
            return
        }
        runCatching {
            val uri = FileProvider.getUriForFile(activityContext, "${activityContext.packageName}.fileprovider", file)
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "audio/*"
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            activityContext.startActivity(Intent.createChooser(intent, "Share Broadcast Voice WAV"))
        }.onFailure { err ->
            _toastMessage.value = "Could not share audio: ${err.localizedMessage}"
        }
    }

    fun applyProLayout(shortId: String, layout: ProLayoutTemplate) {
        val current = (shortsState.value as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == shortId }
            ?: return
        val nextCfg = ProLayoutsCatalog.applyLayout(current.editConfig, layout)
        updateShortEditConfig(shortId, nextCfg)
        _toastMessage.value = "Applied layout: ${layout.name}"
    }

    fun autoCutSilentGaps(shortId: String) {
        val short = (shortsState.value as? UiState.Success)?.data.orEmpty().firstOrNull { it.id == shortId }
            ?: return
        if (short.captions.isEmpty()) {
            _toastMessage.value = "Add captions first to auto-cut pauses."
            return
        }
        var cursor = 0L
        val tightened = short.captions.map { seg ->
            val clipLen = (seg.endMs - seg.startMs).coerceIn(700L, 4200L)
            val start = cursor
            val end = start + clipLen
            cursor = end + 40L
            seg.copy(startMs = start, endMs = end, text = seg.text.trim())
        }
        val captionsMaps = tightened.map { seg ->
            buildMap<String, Any> {
                put("startMs", seg.startMs)
                put("endMs", seg.endMs)
                put("text", seg.text.take(200))
                put("accentWord", seg.accentWord.take(60))
                if (seg.speaker.isNotBlank()) put("speaker", seg.speaker.take(32))
                if (seg.speakerColorHex != 0L) put("speakerColorHex", seg.speakerColorHex)
            }
        }
        viewModelScope.launch {
            repository.updateShort(
                shortId = shortId,
                updates = mapOf(
                    "captions" to captionsMaps,
                    "audioDurationMs" to (tightened.lastOrNull()?.endMs ?: short.audioDurationMs).coerceAtLeast(3000L)
                )
            ).onSuccess {
                _toastMessage.value = "Auto-Cut removed silent gaps (${tightened.size} tight beats)!"
            }
        }
    }

    fun aiRewriteAndBoostScript(short: ShortProject, language: NewsLanguage) {
        if (_isRewritingScript.value) return
        viewModelScope.launch {
            _isRewritingScript.value = true
            try {
                aiService.rewriteAndBoostScript(
                    headline = short.sourceHeadline.ifBlank { short.title },
                    currentHook = short.hook,
                    currentBody = short.scriptBody,
                    currentCta = short.cta,
                    outputLanguage = language
                ).onSuccess { (hook, body, cta) ->
                    val sentences = listOf(hook, body, cta)
                        .flatMap { it.split(Regex("[.!?।\n]+")) }
                        .map { it.trim() }
                        .filter { it.isNotBlank() }
                        .take(30)
                    val slice = (short.audioDurationMs.coerceAtLeast(24_000L) / sentences.size.coerceAtLeast(1)).coerceIn(1800L, 4500L)
                    val rebuilt = sentences.mapIndexed { idx, txt ->
                        CaptionSegment(
                            startMs = idx * slice,
                            endMs = (idx + 1) * slice,
                            text = txt.take(120),
                            accentWord = txt.split(" ").firstOrNull().orEmpty().take(30)
                        )
                    }
                    updateShortContent(
                        shortId = short.id,
                        hook = hook,
                        scriptBody = body,
                        cta = cta,
                        youtubeTitle = short.youtubeTitle,
                        thumbnailHook = short.thumbnailHook,
                        preset = short.presetEnum,
                        captions = rebuilt
                    )
                    _toastMessage.value = "AI Hook & Screenplay boosted in ${language.label}!"
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "AI rewrite failed."
                }
            } finally {
                _isRewritingScript.value = false
            }
        }
    }

    fun updateAutoPilotConfig(config: AutoPilotScheduleConfig) {
        _autoPilotConfig.value = config
        workspaceStore.saveAutoPilotConfig(config)
        _toastMessage.value = if (config.enabled) {
            "Auto-Pilot enabled: ${config.frequency} at ${config.timeLabel}"
        } else {
            "Auto-Pilot paused"
        }
    }

    fun selectMultiAiPersona(persona: String) {
        _multiAiPersona.value = persona
    }

    fun sendMultiAiChatMessage(short: ShortProject?, message: String) {
        val clean = message.trim()
        if (clean.isBlank() || _isSendingAiChat.value) return
        val persona = _multiAiPersona.value
        val userMsg = AiHubChatMessage(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            persona = persona,
            text = clean
        )
        _multiAiMessages.value = _multiAiMessages.value + userMsg
        viewModelScope.launch {
            _isSendingAiChat.value = true
            try {
                aiService.chatWithPersona(
                    personaName = persona,
                    userPrompt = clean,
                    activeHeadline = short?.sourceHeadline?.ifBlank { short.title }.orEmpty(),
                    outputLanguage = short?.languageEnum ?: _selectedLanguage.value
                ).onSuccess { reply ->
                    val botMsg = AiHubChatMessage(
                        id = "a_${System.currentTimeMillis()}",
                        isUser = false,
                        persona = persona,
                        text = reply
                    )
                    _multiAiMessages.value = _multiAiMessages.value + botMsg
                }.onFailure { err ->
                    _toastMessage.value = err.localizedMessage ?: "AI chat failed."
                }
            } finally {
                _isSendingAiChat.value = false
            }
        }
    }

    fun applyAiChatReplyToScript(short: ShortProject, replyText: String) {
        val clean = replyText.trim()
        if (clean.isBlank()) return
        val firstLine = clean.lineSequence().firstOrNull { it.isNotBlank() }?.take(140) ?: short.hook
        val updatedBody = buildString {
            append(short.scriptBody.trim())
            if (isNotEmpty()) append("\n\n")
            append(clean)
        }.take(24_000)
        updateShortContent(
            shortId = short.id,
            hook = if (short.hook.isBlank()) firstLine else short.hook,
            scriptBody = updatedBody,
            cta = short.cta,
            youtubeTitle = short.youtubeTitle,
            thumbnailHook = short.thumbnailHook,
            preset = short.presetEnum,
            captions = short.captions
        )
        _toastMessage.value = "Sent AI reply directly into your video script!"
    }

    override fun onCleared() {
        super.onCleared()
        youTubeAccessToken = null
        ampJob?.cancel()
        musicPreviewJob?.cancel()
        audioHelper.release()
    }
}
