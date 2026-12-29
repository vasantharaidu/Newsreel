package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.VideoLibrary
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import androidx.compose.ui.graphics.Color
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
import com.example.data.AppWorkspaceSettings
import com.example.data.CrashReporter
import com.example.data.ProjectWorkspaceData
import com.example.data.StudioRepository
import com.example.data.StudioWorkspaceStore
import com.example.data.UiState
import com.example.data.YouTubeFormat
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.findActivity
import com.example.data.signOutUser
import com.example.ui.components.AnimatedLauncherSplash
import com.example.ui.components.InAppUpdateDialog
import com.example.ui.screens.AccessApprovalGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExportHubScreen
import com.example.ui.screens.HomeDashboardScreen
import com.example.ui.screens.NewsDeskScreen
import com.example.ui.screens.ProjectsManagerScreen
import com.example.ui.screens.SettingsScreen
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
    StudioTab("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_tab_home"),
    StudioTab("Discover", Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_tab_discover"),
    StudioTab("Studio", Icons.Filled.Edit, Icons.Outlined.Edit, "nav_tab_studio"),
    StudioTab("Projects", Icons.Filled.FolderOpen, Icons.Outlined.FolderOpen, "nav_tab_projects"),
    StudioTab("Publish", Icons.Filled.VideoLibrary, Icons.Outlined.VideoLibrary, "nav_tab_publish")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        configureAppCheck(this, intent)
        enableEdgeToEdge()

        val initialSettings = StudioWorkspaceStore(applicationContext).loadSettings()

        setContent {
            var darkThemeEnabled by rememberSaveable { mutableStateOf(initialSettings.darkThemeEnabled) }
            NewsReelStudioTheme(darkTheme = darkThemeEnabled) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NewsReelAppRoot(
                        onThemeChanged = { darkThemeEnabled = it }
                    )
                }
            }
        }
    }
}

@Composable
private fun NewsReelAppRoot(onThemeChanged: (Boolean) -> Unit) {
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
                StudioMainShell(viewModel = viewModel, onThemeChanged = onThemeChanged)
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
private fun StudioMainShell(
    viewModel: StudioViewModel,
    onThemeChanged: (Boolean) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    var selectedTab by rememberSaveable { mutableIntStateOf(0) }
    var studioSubTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Editor, 1 = Voice
    var showSettings by rememberSaveable { mutableStateOf(false) }

    val workspaceSettings by viewModel.workspaceSettings.collectAsStateWithLifecycle()
    LaunchedEffect(workspaceSettings.darkThemeEnabled) {
        onThemeChanged(workspaceSettings.darkThemeEnabled)
    }

    LaunchedEffect(selectedTab, studioSubTab, showSettings) {
        val screenLabel = when {
            showSettings -> "Settings"
            selectedTab == 2 -> if (studioSubTab == 0) "Studio-Editor" else "Studio-Voice"
            else -> STUDIO_TABS.getOrNull(selectedTab)?.label ?: "Home"
        }
        CrashReporter.setLastScreen(screenLabel)
    }

    BackHandler(enabled = showSettings || selectedTab != 0) {
        if (showSettings) showSettings = false
        else selectedTab = 0
    }

    val shortsState by viewModel.shortsState.collectAsStateWithLifecycle()
    val exportsState by viewModel.exportsState.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val channelHandle by viewModel.channelHandle.collectAsStateWithLifecycle()
    val activeShortId by viewModel.activeShortId.collectAsStateWithLifecycle()
    val isGeneratingScript by viewModel.isGeneratingScript.collectAsStateWithLifecycle()
    val isResearching by viewModel.isResearching.collectAsStateWithLifecycle()
    val isImportingSource by viewModel.isImportingSource.collectAsStateWithLifecycle()
    val researchBrief by viewModel.researchBrief.collectAsStateWithLifecycle()
    val customStyles by viewModel.customStyles.collectAsStateWithLifecycle()
    val workspaceById by viewModel.workspaceById.collectAsStateWithLifecycle()
    val renderCheckpoint by viewModel.renderCheckpoint.collectAsStateWithLifecycle()
    val isGeneratingStoryboard by viewModel.isGeneratingStoryboard.collectAsStateWithLifecycle()
    val isAnalyzingVideo by viewModel.isAnalyzingVideo.collectAsStateWithLifecycle()
    val isRegeneratingLineIdx by viewModel.isRegeneratingLineIdx.collectAsStateWithLifecycle()
    val isGeneratingThumbnail by viewModel.isGeneratingThumbnail.collectAsStateWithLifecycle()
    val lastThumbnailFile by viewModel.lastThumbnailFile.collectAsStateWithLifecycle()
    val youTubeAnalytics by viewModel.youTubeAnalytics.collectAsStateWithLifecycle()
    val isLoadingYouTubeAnalytics by viewModel.isLoadingYouTubeAnalytics.collectAsStateWithLifecycle()
    val calendarEntries by viewModel.calendarEntries.collectAsStateWithLifecycle()
    val abExperiments by viewModel.abExperiments.collectAsStateWithLifecycle()

    val isRecording by viewModel.isRecording.collectAsStateWithLifecycle()
    val isPreviewingMusic by viewModel.isPreviewingMusic.collectAsStateWithLifecycle()
    val amplitude by viewModel.micAmplitude.collectAsStateWithLifecycle()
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
                if (!useRail && !showSettings) {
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
                                    if (idx == 4 && viewModel.isAdminUser && pendingApprovalCount > 0) {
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
                if (useRail && !showSettings) {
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
                                    if (idx == 4 && viewModel.isAdminUser && pendingApprovalCount > 0) {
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
                    if (showSettings) {
                        SettingsScreen(
                            settings = workspaceSettings,
                            brandKit = brandKit,
                            syncAccountState = syncAccountState,
                            crashLogs = crashLogs,
                            pendingCrashCount = pendingCrashCount,
                            isUploadingCrashes = isUploadingCrashes,
                            isAdminUser = viewModel.isAdminUser,
                            accessRequests = accessRequests,
                            onBack = { showSettings = false },
                            onUpdateSettings = { updated: AppWorkspaceSettings ->
                                viewModel.updateWorkspaceSettings(updated)
                                onThemeChanged(updated.darkThemeEnabled)
                            },
                            onSaveBrandKit = viewModel::saveBrandKit,
                            onImportBrandLogo = viewModel::importBrandLogoFromUri,
                            onConnectSeparateSyncAccount = {
                                val activity = context.findActivity()
                                if (activity != null) viewModel.connectSeparateSyncAccount(activity, credentialManager)
                                else viewModel.showToast("Unable to launch Google account picker right now.")
                            },
                            onUseSameSyncAccount = viewModel::useSameGoogleAccountForSync,
                            onSyncAllProjectsNow = viewModel::syncAllProjectsNow,
                            onCheckForUpdate = { viewModel.checkForAppUpdate(openDialogEvenIfUpToDate = true) },
                            onUploadPendingCrashes = { viewModel.syncPendingCrashLogs(silent = false) },
                            onClearCrashLogs = viewModel::clearAllCrashLogs,
                            onApproveAccessRequest = viewModel::approveAccessRequest,
                            onRejectAccessRequest = viewModel::rejectAccessRequest,
                            onDeleteAccessRequest = viewModel::deleteAccessRequest,
                            onSignOut = {
                                viewModel.stopAllAudio()
                                signOutUser(credentialManager, scope)
                            },
                            onNotify = viewModel::showToast
                        )
                    } else {
                        when (selectedTab) {
                            0 -> HomeDashboardScreen(
                                channelHandle = channelHandle,
                                shortsState = shortsState,
                                activeShort = activeShort,
                                settings = workspaceSettings,
                                youTubeChannel = youTubeChannel,
                                renderCheckpoint = renderCheckpoint,
                                onOpenDiscover = { selectedTab = 1 },
                                onOpenStudio = {
                                    selectedTab = 2
                                    studioSubTab = 0
                                },
                                onOpenVoice = {
                                    selectedTab = 2
                                    studioSubTab = 1
                                },
                                onOpenProjects = { selectedTab = 3 },
                                onOpenYouTubeStudio = { selectedTab = 4 },
                                onOpenSettings = { showSettings = true },
                                onSelectProject = { id -> viewModel.selectActiveShort(id) },
                                onResumeInterruptedRender = { cp ->
                                    val target = shortsList.firstOrNull { it.id == cp.shortId }
                                    viewModel.dismissRenderCheckpoint()
                                    if (target != null) {
                                        viewModel.selectActiveShort(target.id)
                                        val fmt = YouTubeFormat.entries.firstOrNull { it.name == cp.formatName }
                                            ?: YouTubeFormat.SHORTS_9_16
                                        viewModel.exportFormats(target, listOf(fmt))
                                        selectedTab = 4
                                    }
                                },
                                onDismissCheckpoint = viewModel::dismissRenderCheckpoint
                            )

                            1 -> NewsDeskScreen(
                                newsState = newsState,
                                selectedLanguage = selectedLanguage,
                                selectedCategoryFilter = selectedCategoryFilter,
                                isGenerating = isGeneratingScript,
                                isResearching = isResearching,
                                isImportingSource = isImportingSource,
                                researchBrief = researchBrief,
                                customStyles = customStyles,
                                defaultTamilRegister = workspaceSettings.defaultTamilRegister,
                                channelHandle = channelHandle,
                                onLanguageChange = viewModel::setFeedLanguage,
                                onSelectCategoryFilter = { cat -> viewModel.refreshNews(selectedLanguage, cat) },
                                onSearchNews = { q -> viewModel.searchNews(q, selectedLanguage) },
                                onImportUrl = { url -> viewModel.importArticleFromUrl(url) },
                                onImportDocument = { uri -> viewModel.importDocumentFromUri(uri) },
                                onResearchSources = viewModel::researchSelectedSources,
                                onClearResearchBrief = viewModel::clearResearchBrief,
                                onSaveCustomStyle = viewModel::saveCustomPresentationStyle,
                                onRefresh = { viewModel.refreshNews(selectedLanguage, selectedCategoryFilter) },
                                onCheckForUpdate = { viewModel.checkForAppUpdate(openDialogEvenIfUpToDate = true) },
                                onGenerateProScript = { headline, summary, sourceName, sourceUrl, category, outputLanguage, presentationStyle, customStyle, tamilRegister, targetSeconds, formatMode, brief, sourceAuthor, sourcePublishedLabel, sourceImageUrl, sourceImageCredit ->
                                    viewModel.generateProScript(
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
                                        researchBrief = brief,
                                        sourceAuthor = sourceAuthor,
                                        sourcePublishedLabel = sourcePublishedLabel,
                                        sourceImageUrl = sourceImageUrl,
                                        sourceImageCredit = sourceImageCredit,
                                        onCreated = {
                                            selectedTab = 2
                                            studioSubTab = 0
                                        }
                                    )
                                },
                                onGenerateBilingualTwin = { headline, summary, sourceName, sourceUrl, category, presentationStyle, customStyle, tamilRegister, targetSeconds, formatMode, brief, sourceAuthor, sourcePublishedLabel, sourceImageUrl, sourceImageCredit ->
                                    viewModel.generateBilingualTwinProjects(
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
                                        researchBrief = brief,
                                        sourceAuthor = sourceAuthor,
                                        sourcePublishedLabel = sourcePublishedLabel,
                                        sourceImageUrl = sourceImageUrl,
                                        sourceImageCredit = sourceImageCredit,
                                        onCreated = {
                                            selectedTab = 2
                                            studioSubTab = 0
                                        }
                                    )
                                },
                                onGenerateNewsline = { articles, outputLanguage, targetSeconds, hookStyle ->
                                    viewModel.generateNewslineBulletin(
                                        articles = articles,
                                        outputLanguage = outputLanguage,
                                        targetSeconds = targetSeconds,
                                        hookStyle = hookStyle,
                                        onCreated = {
                                            selectedTab = 2
                                            studioSubTab = 0
                                        }
                                    )
                                }
                            )

                            2 -> Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 16.dp, vertical = 6.dp),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    FilterChip(
                                        selected = studioSubTab == 0,
                                        onClick = { studioSubTab = 0 },
                                        label = { Text("Script, Storyboard & Editor") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("studio_subtab_editor")
                                    )
                                    FilterChip(
                                        selected = studioSubTab == 1,
                                        onClick = { studioSubTab = 1 },
                                        label = { Text("AI Voice Studio") },
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                                            selectedLabelColor = Color.White
                                        ),
                                        modifier = Modifier.testTag("studio_subtab_voice")
                                    )
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                                    val activeWorkspace = remember(activeShort?.id, workspaceById) {
                                        activeShort?.let { workspaceById[it.id] ?: ProjectWorkspaceData(shortId = it.id) }
                                            ?: ProjectWorkspaceData(shortId = "")
                                    }
                                    if (studioSubTab == 0) {
                                        ShortEditorScreen(
                                            activeShort = activeShort,
                                            workspace = activeWorkspace,
                                            channelHandle = channelHandle,
                                            isPreviewingMusic = isPreviewingMusic,
                                            safePhotosState = safePhotosState,
                                            isApplyingSafePhoto = isApplyingSafePhoto,
                                            isGeneratingStoryboard = isGeneratingStoryboard,
                                            isAnalyzingVideo = isAnalyzingVideo,
                                            onUpdateEditConfig = viewModel::updateShortEditConfig,
                                            onSaveContent = viewModel::updateShortContent,
                                            onUpdateCaptionStyling = viewModel::updateCaptionStyling,
                                            onSaveEightPartScript = viewModel::updateEightPartScript,
                                            onSaveVersionSnapshot = viewModel::saveVersionSnapshot,
                                            onGenerateStoryboard = viewModel::generateStoryboardAndSlides,
                                            onApproveStoryboard = viewModel::approveStoryboard,
                                            onUpdateStoryboardScene = viewModel::updateStoryboardScene,
                                            onUpsertSlide = viewModel::upsertPresentationSlide,
                                            onDeleteSlide = viewModel::deletePresentationSlide,
                                            onImportUserVideo = viewModel::importUserVideoFromUri,
                                            onUpdateImportedVideoEdits = viewModel::updateImportedVideoEdits,
                                            onAnalyzeImportedVideo = viewModel::analyzeImportedVideo,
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
                                            onOpenVoiceStudio = { studioSubTab = 1 },
                                            onOpenExportHub = { selectedTab = 4 }
                                        )
                                    } else {
                                        VoiceStudioScreen(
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
                                            isRegeneratingLineIdx = isRegeneratingLineIdx,
                                            onRegenerateSentenceLine = viewModel::regenerateSentenceVoiceLine,
                                            onNotify = viewModel::showToast
                                        )
                                    }
                                }
                            }

                            3 -> ProjectsManagerScreen(
                                shortsState = shortsState,
                                activeShortId = activeShort?.id,
                                workspaceById = workspaceById,
                                onSelectAndOpenEditor = { id ->
                                    viewModel.selectActiveShort(id)
                                    selectedTab = 2
                                    studioSubTab = 0
                                },
                                onDuplicateProject = viewModel::duplicateProject,
                                onRenameProject = viewModel::renameProject,
                                onDeleteProject = viewModel::deleteShort,
                                onSaveVersionSnapshot = viewModel::saveVersionSnapshot,
                                onRestoreVersionSnapshot = viewModel::restoreVersionSnapshot,
                                onExportProjectBundle = viewModel::exportProjectBundle,
                                onSwitchToSibling = { siblingId ->
                                    viewModel.selectActiveShort(siblingId)
                                    selectedTab = 2
                                    studioSubTab = 0
                                },
                                onNotify = viewModel::showToast
                            )

                            4 -> {
                                val hubWorkspace = remember(activeShort?.id, workspaceById) {
                                    activeShort?.let { workspaceById[it.id] ?: ProjectWorkspaceData(shortId = it.id) }
                                        ?: ProjectWorkspaceData(shortId = "")
                                }
                                ExportHubScreen(
                                    shortsState = shortsState,
                                    exportsState = exportsState,
                                    activeShort = activeShort,
                                    channelHandle = channelHandle,
                                    isExporting = isExporting,
                                    exportProgress = exportProgress,
                                    recentBundles = recentBundles,
                                    copyrightReport = copyrightReport,
                                    isCheckingCopyright = isCheckingCopyright,
                                    onSelectShort = { id -> viewModel.selectActiveShort(id) },
                                    onDeleteShort = viewModel::deleteShort,
                                    onExportFormats = viewModel::exportFormats,
                                    onRunCopyrightCheck = viewModel::runCopyrightCheck,
                                    onApplyCopyrightRewrite = viewModel::applyCopyrightRewrite,
                                    onSwitchToRoyaltyFreeMusic = viewModel::switchToRoyaltyFreeMusic,
                                    onApplyTrendOptimization = viewModel::applyTrendOptimization,
                                    onEditScriptManually = { id ->
                                        viewModel.selectActiveShort(id)
                                        selectedTab = 2
                                        studioSubTab = 0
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
                                    workspaceSettings = workspaceSettings,
                                    activeWorkspace = hubWorkspace,
                                    isGeneratingThumbnail = isGeneratingThumbnail,
                                    lastThumbnailFile = lastThumbnailFile,
                                    onUpdateThumbnailConfig = viewModel::updateThumbnailConfig,
                                    onImportThumbnailSubject = viewModel::importThumbnailSubjectFromUri,
                                    onGenerateThumbnailPng = viewModel::generateThumbnailPng,
                                    youTubeAnalytics = youTubeAnalytics,
                                    isLoadingAnalytics = isLoadingYouTubeAnalytics,
                                    onAnalyticsAuthorized = viewModel::onYouTubeAnalyticsAuthorized,
                                    onRefreshAnalytics = viewModel::refreshYouTubeAnalytics,
                                    calendarEntries = calendarEntries,
                                    abExperiments = abExperiments,
                                    onAddCalendarEntry = viewModel::addCalendarEntry,
                                    onToggleCalendarStatus = viewModel::toggleCalendarStatus,
                                    onDeleteCalendarEntry = viewModel::deleteCalendarEntry,
                                    onAddAbExperiment = viewModel::addAbExperiment,
                                    onSetAbWinner = viewModel::setAbExperimentWinner,
                                    syncAccountState = syncAccountState,
                                    onConnectSeparateSyncAccount = {
                                        val activity = context.findActivity()
                                        if (activity != null) viewModel.connectSeparateSyncAccount(activity, credentialManager)
                                        else viewModel.showToast("Unable to launch Google account picker right now.")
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
