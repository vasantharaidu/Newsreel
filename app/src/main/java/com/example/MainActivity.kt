package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AccessApprovalRepository
import com.example.data.AccessGateState
import com.example.data.AccessStatus
import com.example.data.CrashReporter
import com.example.data.StudioRepository
import com.example.data.UiState
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.findActivity
import com.example.data.signOutUser
import com.example.ui.components.AnimatedLauncherSplash
import com.example.ui.components.InAppUpdateDialog
import com.example.ui.screens.AccessApprovalGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExportHubScreen
import com.example.ui.screens.NewsDeskScreen
import com.example.ui.screens.ShortEditorScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.NewsReelStudioTheme
import com.example.ui.viewmodel.StudioViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

private data class StudioTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
)

private val STUDIO_TABS = listOf(
    StudioTab("Desk", Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_tab_desk"),
    StudioTab("Editor", Icons.Filled.Edit, Icons.Outlined.Edit, "nav_tab_editor"),
    StudioTab("Voice", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_tab_voice"),
    StudioTab("Publish", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_tab_publish")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Install global crash handler immediately so even startup exceptions are saved & uploaded.
        CrashReporter.install(applicationContext)
        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        setContent {
            NewsReelStudioTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NewsReelAppRoot()
                }
            }
        }
    }
}

@Composable
private fun NewsReelAppRoot() {
    var showIntroSplash by rememberSaveable { mutableStateOf(true) }
    val auth = remember { Firebase.auth }
    val currentUser by auth.authStateFlow().collectAsStateWithLifecycle(initialValue = auth.currentUser)
    val user = currentUser

    if (showIntroSplash) {
        AnimatedLauncherSplash(onFinished = { showIntroSplash = false })
    } else if (user == null) {
        AuthScreen(onAuthSuccess = {})
    } else {
        key(user.uid) {
            val context = LocalContext.current
            val scope = rememberCoroutineScope()
            val credentialManager = remember(context) { CredentialManager.create(context) }
            val db = remember(context) {
                FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
            }
            val approvalRepo = remember(db) { AccessApprovalRepository(db = db) }
            val gateState by remember(user.uid, approvalRepo) {
                approvalRepo.observeAccessGate(user)
            }.collectAsStateWithLifecycle(
                initialValue = if (AccessApprovalRepository.isAdminUser(user)) {
                    AccessGateState.Approved(isAdmin = true)
                } else {
                    AccessGateState.Loading
                }
            )
            var manualGateState by remember(user.uid) { mutableStateOf<AccessGateState?>(null) }
            var isSubmittingRequest by remember(user.uid) { mutableStateOf(false) }
            var gateFeedback by remember(user.uid) { mutableStateOf<String?>(null) }

            val effectiveGateState = if (gateState is AccessGateState.Approved) gateState else (manualGateState ?: gateState)

            if (effectiveGateState is AccessGateState.Approved) {
                val viewModel: StudioViewModel = viewModel(
                    key = user.uid,
                    factory = viewModelFactory {
                        initializer {
                            val app = checkNotNull(this[APPLICATION_KEY]) {
                                "APPLICATION_KEY missing from CreationExtras"
                            }
                            val databaseId = app.getString(R.string.firestore_database_id)
                            val vmDb = FirebaseFirestore.getInstance(databaseId)
                            StudioViewModel(
                                appContext = app,
                                repository = StudioRepository(db = vmDb, context = app),
                                currentUserId = user.uid
                            )
                        }
                    }
                )
                StudioMainShell(viewModel = viewModel)
            } else {
                AccessApprovalGateScreen(
                    userEmail = user.email.orEmpty(),
                    userDisplayName = user.displayName.orEmpty(),
                    gateState = effectiveGateState,
                    isSubmitting = isSubmittingRequest,
                    feedbackMessage = gateFeedback,
                    onRequestAccess = { note ->
                        scope.launch {
                            isSubmittingRequest = true
                            gateFeedback = null
                            approvalRepo.submitAccessRequest(user, note)
                                .onSuccess {
                                    manualGateState = null
                                    gateFeedback = "Approval request sent! You will unlock automatically once approved."
                                }
                                .onFailure { err ->
                                    gateFeedback = err.localizedMessage ?: "Failed to send request. Try again."
                                }
                            isSubmittingRequest = false
                        }
                    },
                    onRefreshStatus = {
                        scope.launch {
                            isSubmittingRequest = true
                            gateFeedback = null
                            val refreshed = approvalRepo.refreshAccessGateOnce(user)
                            manualGateState = refreshed
                            gateFeedback = when (refreshed) {
                                is AccessGateState.Approved -> "Approved! Opening NewsReel Studio…"
                                is AccessGateState.Pending -> "Still pending owner approval."
                                is AccessGateState.Rejected -> "Access is currently declined."
                                is AccessGateState.NeedsRequest -> "No request submitted yet. Tap Request Approval."
                                is AccessGateState.Error -> refreshed.message
                                AccessGateState.Loading -> null
                            }
                            isSubmittingRequest = false
                        }
                    },
                    onSignOut = {
                        signOutUser(credentialManager, scope)
                    }
                )
            }
        }
    }
}

@Composable
private fun StudioMainShell(viewModel: StudioViewModel) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }

    LaunchedEffect(selectedTab) {
        STUDIO_TABS.getOrNull(selectedTab)?.let { CrashReporter.setLastScreen(it.label) }
    }

    // Return to News Desk on back press from secondary tabs
    BackHandler(enabled = selectedTab != 0) {
        selectedTab = 0
    }

    val shortsState by viewModel.shortsState.collectAsStateWithLifecycle()
    val voiceProfilesState by viewModel.voiceProfilesState.collectAsStateWithLifecycle()
    val exportsState by viewModel.exportsState.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val channelHandle by viewModel.channelHandle.collectAsStateWithLifecycle()
    val activeShortId by viewModel.activeShortId.collectAsStateWithLifecycle()
    val isGeneratingScript by viewModel.isGeneratingScript.collectAsStateWithLifecycle()
    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isCloning by viewModel.isCloningVoice.collectAsStateWithLifecycle()
    val isSynthesizing by viewModel.isSynthesizingVoice.collectAsStateWithLifecycle()
    val isPreviewingMusic by viewModel.isPreviewingMusic.collectAsStateWithLifecycle()
    val amplitude by viewModel.micAmplitude.collectAsStateWithLifecycle()
    val lastSample by viewModel.lastPickedSample.collectAsStateWithLifecycle()
    val isExporting by viewModel.isExporting.collectAsStateWithLifecycle()
    val exportProgress by viewModel.exportProgress.collectAsStateWithLifecycle()
    val recentBundles by viewModel.recentBundles.collectAsStateWithLifecycle()
    val copyrightReport by viewModel.copyrightReport.collectAsStateWithLifecycle()
    val isCheckingCopyright by viewModel.isCheckingCopyright.collectAsStateWithLifecycle()
    val safePhotosState by viewModel.safePhotosState.collectAsStateWithLifecycle()
    val isApplyingSafePhoto by viewModel.isApplyingSafePhoto.collectAsStateWithLifecycle()
    val isGeneratingFreeTts by viewModel.isGeneratingFreeTts.collectAsStateWithLifecycle()
    val isBuildingSlideshow by viewModel.isBuildingSlideshow.collectAsStateWithLifecycle()
    val brandKit by viewModel.brandKit.collectAsStateWithLifecycle()
    val youTubeChannel by viewModel.youTubeChannel.collectAsStateWithLifecycle()
    val isUploadingToYouTube by viewModel.isUploadingToYouTube.collectAsStateWithLifecycle()
    val youTubeUploadProgress by viewModel.youTubeUploadProgress.collectAsStateWithLifecycle()
    val lastYouTubeUpload by viewModel.lastYouTubeUpload.collectAsStateWithLifecycle()
    val youTubeError by viewModel.youTubeError.collectAsStateWithLifecycle()
    val showUpdateDialog by viewModel.showUpdateDialog.collectAsStateWithLifecycle()
    val isCheckingUpdate by viewModel.isCheckingUpdate.collectAsStateWithLifecycle()
    val updateReleaseInfo by viewModel.updateReleaseInfo.collectAsStateWithLifecycle()
    val updateError by viewModel.updateError.collectAsStateWithLifecycle()
    val updateInstallStatus by viewModel.updateInstallStatus.collectAsStateWithLifecycle()
    val syncAccountState by viewModel.syncAccountState.collectAsStateWithLifecycle()
    val autoCastEnabled by viewModel.autoCastEnabled.collectAsStateWithLifecycle()
    val voiceOverridesBySpeaker by viewModel.voiceOverridesBySpeaker.collectAsStateWithLifecycle()
    val customSkitText by viewModel.customSkitText.collectAsStateWithLifecycle()
    val useCustomSkit by viewModel.useCustomSkit.collectAsStateWithLifecycle()
    val dialoguePace by viewModel.dialoguePace.collectAsStateWithLifecycle()
    val turnPauseMs by viewModel.turnPauseMs.collectAsStateWithLifecycle()
    val broadcastMixConfig by viewModel.broadcastMixConfig.collectAsStateWithLifecycle()
    val isPreviewingVoiceId by viewModel.isPreviewingVoiceId.collectAsStateWithLifecycle()
    val isRenderingMasterBroadcast by viewModel.isRenderingMasterBroadcast.collectAsStateWithLifecycle()
    val masterRenderProgress by viewModel.masterRenderProgress.collectAsStateWithLifecycle()
    val masterRenderStatus by viewModel.masterRenderStatus.collectAsStateWithLifecycle()
    val lastStitchedResult by viewModel.lastStitchedResult.collectAsStateWithLifecycle()
    val lastBroadcastMixResult by viewModel.lastBroadcastMixResult.collectAsStateWithLifecycle()
    val voiceSignature by viewModel.voiceSignature.collectAsStateWithLifecycle()
    val useMatchedVoiceSignature by viewModel.useMatchedVoiceSignature.collectAsStateWithLifecycle()
    val isRecordingMatcherSample by viewModel.isRecordingMatcherSample.collectAsStateWithLifecycle()
    val isAnalyzingSample by viewModel.isAnalyzingSample.collectAsStateWithLifecycle()
    val isPolishingMicAudio by viewModel.isPolishingMicAudio.collectAsStateWithLifecycle()
    val cloneServerConfig by viewModel.cloneServerConfig.collectAsStateWithLifecycle()
    val isTestingCloneServer by viewModel.isTestingCloneServer.collectAsStateWithLifecycle()
    val crashLogs by viewModel.crashLogsState.collectAsStateWithLifecycle()
    val pendingCrashCount by viewModel.pendingCrashCount.collectAsStateWithLifecycle()
    val isUploadingCrashes by viewModel.isUploadingCrashes.collectAsStateWithLifecycle()
    val accessRequests by viewModel.accessRequestsState.collectAsStateWithLifecycle()
    val pendingApprovalCount = remember(accessRequests) {
        accessRequests.count { it.statusEnum == AccessStatus.PENDING }
    }
    val voiceEngineStatus = remember(cloneServerConfig, voiceSignature) { viewModel.getVoiceEngineStatus() }
    val toastMessage by viewModel.toastMessage.collectAsStateWithLifecycle()

    LaunchedEffect(toastMessage) {
        val msg = toastMessage
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearToast()
        }
    }

    val shortsList = (shortsState as? UiState.Success)?.data.orEmpty()
    val activeShort = remember(shortsList, activeShortId) {
        shortsList.firstOrNull { it.id == activeShortId } ?: shortsList.firstOrNull()
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        windowInsets = WindowInsets.navigationBars
                    ) {
                        STUDIO_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationBarItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    if (idx == 3 && viewModel.isAdminUser && pendingApprovalCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = CaptionAmber) {
                                                    Text("$pendingApprovalCount")
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                    indicatorColor = MaterialTheme.colorScheme.primary
                                ),
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        STUDIO_TABS.forEachIndexed { idx, tab ->
                            val selected = selectedTab == idx
                            NavigationRailItem(
                                selected = selected,
                                onClick = { selectedTab = idx },
                                icon = {
                                    if (idx == 3 && viewModel.isAdminUser && pendingApprovalCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge(containerColor = CaptionAmber) {
                                                    Text("$pendingApprovalCount")
                                                }
                                            }
                                        ) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tab.label
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.label
                                        )
                                    }
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when (selectedTab) {
                        0 -> NewsDeskScreen(
                            newsState = newsState,
                            selectedLanguage = selectedLanguage,
                            isGenerating = isGeneratingScript,
                            channelHandle = channelHandle,
                            onLanguageChange = viewModel::setFeedLanguage,
                            onRefresh = { viewModel.refreshNews() },
                            onCheckForUpdate = { viewModel.checkForAppUpdate(openDialogEvenIfUpToDate = true) },
                            onGenerateShort = { headline, summary, sourceName, sourceUrl, category, outputLanguage, targetSeconds, hookStyle, formatMode, sourceAuthor, sourcePublishedLabel, sourceImageUrl, sourceImageCredit ->
                                viewModel.generateShortFromArticle(
                                    headline = headline,
                                    summary = summary,
                                    sourceName = sourceName,
                                    sourceUrl = sourceUrl,
                                    category = category,
                                    outputLanguage = outputLanguage,
                                    targetSeconds = targetSeconds,
                                    hookStyle = hookStyle,
                                    formatMode = formatMode,
                                    sourceAuthor = sourceAuthor,
                                    sourcePublishedLabel = sourcePublishedLabel,
                                    sourceImageUrl = sourceImageUrl,
                                    sourceImageCredit = sourceImageCredit,
                                    onCreated = { selectedTab = 1 }
                                )
                            },
                            onGenerateNewsline = { articles, outputLanguage, targetSeconds, hookStyle ->
                                viewModel.generateNewslineBulletin(
                                    articles = articles,
                                    outputLanguage = outputLanguage,
                                    targetSeconds = targetSeconds,
                                    hookStyle = hookStyle,
                                    onCreated = { selectedTab = 1 }
                                )
                            }
                        )

                        1 -> ShortEditorScreen(
                            activeShort = activeShort,
                            channelHandle = channelHandle,
                            isPreviewingMusic = isPreviewingMusic,
                            safePhotosState = safePhotosState,
                            isApplyingSafePhoto = isApplyingSafePhoto,
                            onUpdateEditConfig = viewModel::updateShortEditConfig,
                            onSaveContent = viewModel::updateShortContent,
                            onToggleMusicPreview = viewModel::toggleMusicPreview,
                            onImportCustomMusic = viewModel::importCustomMusicFromUri,
                            onImportCustomImage = viewModel::importCustomImageFromUri,
                            onSearchSafePhotos = viewModel::searchSafeRealPhotos,
                            onApplySafePhoto = viewModel::applySafeRealPhoto,
                            isBuildingSlideshow = isBuildingSlideshow,
                            onAutoBuildSlideshow = viewModel::autoBuildRealPhotoSlideshow,
                            onAddPhotoToSlideshow = viewModel::addPhotoToSlideshow,
                            onRemoveSlideshowImage = viewModel::removeSlideshowImage,
                            onApplyBrandKit = viewModel::applyBrandKitToShort,
                            onOpenVoiceStudio = { selectedTab = 2 },
                            onOpenExportHub = { selectedTab = 3 }
                        )

                        2 -> VoiceStudioScreen(
                            activeShort = activeShort,
                            isRecording = isRecording,
                            isGeneratingFreeTts = isGeneratingFreeTts,
                            amplitude = amplitude,
                            engineStatus = voiceEngineStatus,
                            autoCastEnabled = autoCastEnabled,
                            voiceOverridesBySpeaker = voiceOverridesBySpeaker,
                            customSkitText = customSkitText,
                            useCustomSkit = useCustomSkit,
                            dialoguePace = dialoguePace,
                            turnPauseMs = turnPauseMs,
                            mixConfig = broadcastMixConfig,
                            isPreviewingVoiceId = isPreviewingVoiceId,
                            isRenderingMaster = isRenderingMasterBroadcast,
                            renderProgress = masterRenderProgress,
                            renderStatusText = masterRenderStatus,
                            lastStitchedResult = lastStitchedResult,
                            lastMixResult = lastBroadcastMixResult,
                            onToggleAutoCast = viewModel::toggleAutoCast,
                            onOverrideSpeakerVoice = viewModel::overrideSpeakerVoice,
                            onPreviewCastVoice = viewModel::previewCastVoice,
                            onUseCustomSkitChange = viewModel::setUseCustomSkit,
                            onCustomSkitTextChange = viewModel::updateCustomSkitText,
                            onLoadSampleSkit = viewModel::loadSampleTeaShopSkit,
                            onApplyComedyPack = viewModel::applyComedyPack,
                            onDialoguePaceChange = viewModel::setDialoguePace,
                            onTurnPauseMsChange = viewModel::setTurnPauseMs,
                            onMixConfigChange = viewModel::updateBroadcastMixConfig,
                            onRenderMasterBroadcast = viewModel::renderSmartBroadcastVoiceover,
                            voiceSignature = voiceSignature,
                            useMatchedVoiceSignature = useMatchedVoiceSignature,
                            isRecordingMatcherSample = isRecordingMatcherSample,
                            isAnalyzingSample = isAnalyzingSample,
                            isPolishingMicAudio = isPolishingMicAudio,
                            onToggleUseMatchedSignature = viewModel::toggleUseMatchedVoiceSignature,
                            onStartMatcherRecord = viewModel::startMatcherSampleRecording,
                            onStopMatcherRecord = viewModel::stopAndAnalyzeMatcherSample,
                            onImportMatcherSample = viewModel::importAndAnalyzeVoiceSampleUri,
                            onClearVoiceSignature = viewModel::clearVoiceSignature,
                            onPolishMicAudio = viewModel::polishActiveVoiceoverWithBroadcastMix,
                            cloneServerConfig = cloneServerConfig,
                            isTestingCloneServer = isTestingCloneServer,
                            onSaveCloneServer = viewModel::saveCloneServerConfig,
                            onTestCloneServer = viewModel::testAndSaveCloneServer,
                            onGenerateFreeVoiceover = viewModel::generateFreeOnDeviceVoiceover,
                            onImportVoiceoverAudio = viewModel::importVoiceoverAudioFromUri,
                            onStartShortRecording = viewModel::startVoiceRecording,
                            onStopShortRecording = viewModel::stopShortVoiceoverRecording,
                            onPreviewShortVoice = viewModel::playShortVoiceover,
                            onNotify = viewModel::showToast
                        )

                        3 -> ExportHubScreen(
                            shortsState = shortsState,
                            exportsState = exportsState,
                            activeShort = activeShort,
                            channelHandle = channelHandle,
                            isExporting = isExporting,
                            exportProgress = exportProgress,
                            recentBundles = recentBundles,
                            copyrightReport = copyrightReport,
                            isCheckingCopyright = isCheckingCopyright,
                            onSelectShort = { id ->
                                viewModel.selectActiveShort(id)
                            },
                            onDeleteShort = viewModel::deleteShort,
                            onExportFormats = viewModel::exportFormats,
                            onRunCopyrightCheck = viewModel::runCopyrightCheck,
                            onApplyCopyrightRewrite = viewModel::applyCopyrightRewrite,
                            onSwitchToRoyaltyFreeMusic = viewModel::switchToRoyaltyFreeMusic,
                            onApplyTrendOptimization = viewModel::applyTrendOptimization,
                            onEditScriptManually = { id ->
                                viewModel.selectActiveShort(id)
                                selectedTab = 1
                            },
                            brandKit = brandKit,
                            onSaveBrandKit = viewModel::saveBrandKit,
                            onImportBrandLogo = viewModel::importBrandLogoFromUri,
                            youTubeUploadService = viewModel.youTubeUploadService,
                            youTubeChannel = youTubeChannel,
                            isUploadingToYouTube = isUploadingToYouTube,
                            youTubeUploadProgress = youTubeUploadProgress,
                            lastYouTubeUpload = lastYouTubeUpload,
                            youTubeError = youTubeError,
                            onYouTubeAuthorized = viewModel::onYouTubeAuthorized,
                            onYouTubeAuthError = viewModel::reportYouTubeAuthError,
                            onDisconnectYouTube = viewModel::disconnectYouTube,
                            onUploadToYouTube = viewModel::uploadShortToYouTube,
                            onSaveChannelHandle = viewModel::saveChannelHandle,
                            syncAccountState = syncAccountState,
                            onConnectSeparateSyncAccount = {
                                val activity = context.findActivity()
                                if (activity != null) {
                                    viewModel.connectSeparateSyncAccount(activity, credentialManager)
                                } else {
                                    viewModel.showToast("Unable to launch Google account picker right now.")
                                }
                            },
                            onUseSameSyncAccount = viewModel::useSameGoogleAccountForSync,
                            onSyncAllProjectsNow = viewModel::syncAllProjectsNow,
                            onCheckForUpdate = { viewModel.checkForAppUpdate(openDialogEvenIfUpToDate = true) },
                            crashLogs = crashLogs,
                            pendingCrashCount = pendingCrashCount,
                            isUploadingCrashes = isUploadingCrashes,
                            onUploadPendingCrashes = { viewModel.syncPendingCrashLogs(silent = false) },
                            onClearCrashLogs = viewModel::clearAllCrashLogs,
                            isAdminUser = viewModel.isAdminUser,
                            accessRequests = accessRequests,
                            onApproveAccessRequest = viewModel::approveAccessRequest,
                            onRejectAccessRequest = viewModel::rejectAccessRequest,
                            onDeleteAccessRequest = viewModel::deleteAccessRequest,
                            onSignOut = {
                                viewModel.stopAllAudio()
                                signOutUser(credentialManager, scope)
                            },
                            onNotify = viewModel::showToast
                        )
                    }
                }
            }
        }

        if (showUpdateDialog) {
            InAppUpdateDialog(
                isChecking = isCheckingUpdate,
                releaseInfo = updateReleaseInfo,
                errorMessage = updateError,
                installStatus = updateInstallStatus,
                onStartUpdate = viewModel::startInAppUpdate,
                onCancelUpdate = viewModel::cancelInAppUpdate,
                onClearInstallStatus = viewModel::resetUpdateInstallStatus,
                onCheckAgain = { viewModel.checkForAppUpdate(openDialogEvenIfUpToDate = true) },
                onDismiss = viewModel::dismissUpdateDialog,
                onNotify = viewModel::showToast
            )
        }
    }
}
