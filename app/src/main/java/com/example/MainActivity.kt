package com.example

import android.graphics.Color as AndroidColor
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.TrendingUp
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.ViewQuilt
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.GraphicEq
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.TrendingUp
import androidx.compose.material.icons.outlined.ViewQuilt
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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
import com.example.data.ShortProject
import com.example.data.StudioRepository
import com.example.data.StudioWorkspaceStore
import com.example.data.UiState
import com.example.data.YouTubeFormat
import com.example.data.YouTubeTrendEngine
import com.example.data.authStateFlow
import com.example.data.configureAppCheck
import com.example.data.findActivity
import com.example.data.signOutUser
import com.example.ui.components.AnimatedLauncherSplash
import com.example.ui.components.ExportPublishModal
import com.example.ui.components.InAppUpdateDialog
import com.example.ui.components.ProLayoutsLibraryScreen
import com.example.ui.screens.AccessApprovalGateScreen
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.ExportHubScreen
import com.example.ui.screens.MultiAiChatScreen
import com.example.ui.screens.NewsDeskScreen
import com.example.ui.screens.ProjectsManagerScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.ShortEditorScreen
import com.example.ui.screens.VoiceStudioScreen
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.NewsReelStudioTheme
import com.example.ui.theme.StudioBorder
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioSurface
import com.example.ui.theme.StudioViolet
import com.example.ui.theme.VoiceCyan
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
    StudioTab("News", Icons.Filled.Newspaper, Icons.Outlined.Newspaper, "nav_tab_news"),
    StudioTab("Script", Icons.Filled.Edit, Icons.Outlined.Edit, "nav_tab_script"),
    StudioTab("Layouts", Icons.Filled.ViewQuilt, Icons.Outlined.ViewQuilt, "nav_tab_layouts"),
    StudioTab("Audio", Icons.Filled.GraphicEq, Icons.Outlined.GraphicEq, "nav_tab_audio"),
    StudioTab("Thumb", Icons.Filled.Palette, Icons.Outlined.Palette, "nav_tab_thumb"),
    StudioTab("SEO", Icons.Filled.TrendingUp, Icons.Outlined.TrendingUp, "nav_tab_seo"),
    StudioTab("AI Chat", Icons.Filled.AutoAwesome, Icons.Outlined.AutoAwesome, "nav_tab_ai_chat")
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        CrashReporter.install(applicationContext)
        configureAppCheck(this, intent)
        val initialSettings = StudioWorkspaceStore(applicationContext).loadSettings()
        enableEdgeToEdge(
            statusBarStyle = if (initialSettings.darkThemeEnabled) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            },
            navigationBarStyle = if (initialSettings.darkThemeEnabled) {
                SystemBarStyle.dark(AndroidColor.TRANSPARENT)
            } else {
                SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
            }
        )

        setContent {
            var darkThemeEnabled by rememberSaveable { mutableStateOf(initialSettings.darkThemeEnabled) }
            SideEffect {
                enableEdgeToEdge(
                    statusBarStyle = if (darkThemeEnabled) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    },
                    navigationBarStyle = if (darkThemeEnabled) {
                        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                    } else {
                        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                    }
                )
            }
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
    var showSettings by rememberSaveable { mutableStateOf(false) }
    var showProjects by rememberSaveable { mutableStateOf(false) }
    var showExportModal by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }

    val workspaceSettings by viewModel.workspaceSettings.collectAsStateWithLifecycle()
    LaunchedEffect(workspaceSettings.darkThemeEnabled) {
        onThemeChanged(workspaceSettings.darkThemeEnabled)
    }

    LaunchedEffect(selectedTab, showSettings, showProjects) {
        val screenLabel = when {
            showSettings -> "Settings"
            showProjects -> "Projects"
            else -> STUDIO_TABS.getOrNull(selectedTab)?.label ?: "News"
        }
        CrashReporter.setLastScreen(screenLabel)
    }

    BackHandler(enabled = showSettings || showProjects || selectedTab != 0) {
        when {
            showSettings -> showSettings = false
            showProjects -> showProjects = false
            else -> selectedTab = 0
        }
    }

    val shortsState by viewModel.shortsState.collectAsStateWithLifecycle()
    val exportsState by viewModel.exportsState.collectAsStateWithLifecycle()
    val newsState by viewModel.newsState.collectAsStateWithLifecycle()
    val selectedLanguage by viewModel.selectedLanguage.collectAsStateWithLifecycle()
    val selectedCategoryFilter by viewModel.selectedCategoryFilter.collectAsStateWithLifecycle()
    val selectedSourceFilter by viewModel.selectedSourceFilter.collectAsStateWithLifecycle()
    val activeFormat by viewModel.activeFormat.collectAsStateWithLifecycle()
    val channelHandle by viewModel.channelHandle.collectAsStateWithLifecycle()
    val activeShortId by viewModel.activeShortId.collectAsStateWithLifecycle()
    val isGeneratingScript by viewModel.isGeneratingScript.collectAsStateWithLifecycle()
    val isRewritingScript by viewModel.isRewritingScript.collectAsStateWithLifecycle()
    val isAiGeneratingThumbnail by viewModel.isAiGeneratingThumbnail.collectAsStateWithLifecycle()
    val sarvamUserKey by viewModel.sarvamUserKey.collectAsStateWithLifecycle()
    val sarvamKeyConfigured by viewModel.sarvamKeyConfigured.collectAsStateWithLifecycle()
    val autoPilotConfig by viewModel.autoPilotConfig.collectAsStateWithLifecycle()
    val multiAiPersona by viewModel.multiAiPersona.collectAsStateWithLifecycle()
    val multiAiMessages by viewModel.multiAiMessages.collectAsStateWithLifecycle()
    val isSendingAiChat by viewModel.isSendingAiChat.collectAsStateWithLifecycle()
    val isResearching by viewModel.isResearching.collectAsStateWithLifecycle()
    val isImportingSource by viewModel.isImportingSource.collectAsStateWithLifecycle()
    val researchBrief by viewModel.researchBrief.collectAsStateWithLifecycle()
    val customStyles by viewModel.customStyles.collectAsStateWithLifecycle()
    val workspaceById by viewModel.workspaceById.collectAsStateWithLifecycle()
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
    val activeWorkspace = remember(activeShort?.id, workspaceById) {
        activeShort?.let { workspaceById[it.id] ?: ProjectWorkspaceData(shortId = it.id) }
            ?: ProjectWorkspaceData(shortId = "")
    }

    val layoutFullPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri: Uri? ->
        val s = activeShort
        if (uri != null && s != null) {
            viewModel.importCustomImageFromUri(s.id, s.editConfig, uri)
            selectedTab = 1
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            snackbarHost = { SnackbarHost(snackbarHostState) },
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            topBar = {
                if (!showSettings && !showProjects) {
                    StudioProTopBar(
                        activeShort = activeShort,
                        activeFormat = activeFormat,
                        copyrightReport = copyrightReport,
                        onEditTitle = {
                            if (activeShort != null) showRenameDialog = true
                            else selectedTab = 0
                        },
                        onToggleAspect = {
                            val next = if (activeFormat == YouTubeFormat.SHORTS_9_16) {
                                YouTubeFormat.LANDSCAPE_16_9
                            } else {
                                YouTubeFormat.SHORTS_9_16
                            }
                            viewModel.setActiveFormat(next)
                        },
                        onOpenSeoStatus = { selectedTab = 5 },
                        onOpenThumbnailShortcut = { selectedTab = 4 },
                        onOpenProjects = { showProjects = true },
                        onOpenSettings = { showSettings = true },
                        onOpenExportModal = { showExportModal = true }
                    )
                }
            },
            bottomBar = {
                if (!useRail && !showSettings && !showProjects) {
                    StudioMobileBottomDock(
                        selectedTab = selectedTab,
                        showAdminBadge = viewModel.isAdminUser && pendingApprovalCount > 0,
                        pendingApprovalCount = pendingApprovalCount,
                        onSelectTab = { selectedTab = it }
                    )
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail && !showSettings && !showProjects) {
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
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                    when {
                        showSettings -> {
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
                                onNotify = viewModel::showToast,
                                sarvamUserKey = sarvamUserKey,
                                sarvamKeyConfigured = sarvamKeyConfigured,
                                onSaveSarvamKey = viewModel::saveSarvamApiKey
                            )
                        }

                        showProjects -> {
                            Column(modifier = Modifier.fillMaxSize()) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 8.dp, vertical = 6.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    IconButton(
                                        onClick = { showProjects = false },
                                        modifier = Modifier.testTag("projects_back_button")
                                    ) {
                                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back to Studio", tint = InkPrimary)
                                    }
                                    Text(
                                        text = "Projects & Drafts",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = InkPrimary
                                    )
                                }
                                Box(modifier = Modifier.weight(1f)) {
                                    ProjectsManagerScreen(
                                        shortsState = shortsState,
                                        activeShortId = activeShort?.id,
                                        workspaceById = workspaceById,
                                        onSelectAndOpenEditor = { id ->
                                            viewModel.selectActiveShort(id)
                                            showProjects = false
                                            selectedTab = 1
                                        },
                                        onDuplicateProject = viewModel::duplicateProject,
                                        onRenameProject = viewModel::renameProject,
                                        onDeleteProject = viewModel::deleteShort,
                                        onSaveVersionSnapshot = viewModel::saveVersionSnapshot,
                                        onRestoreVersionSnapshot = viewModel::restoreVersionSnapshot,
                                        onExportProjectBundle = viewModel::exportProjectBundle,
                                        onSwitchToSibling = { siblingId ->
                                            viewModel.selectActiveShort(siblingId)
                                            showProjects = false
                                            selectedTab = 1
                                        },
                                        onNotify = viewModel::showToast
                                    )
                                }
                            }
                        }

                        else -> when (selectedTab) {
                            0 -> NewsDeskScreen(
                                newsState = newsState,
                                selectedLanguage = selectedLanguage,
                                selectedCategoryFilter = selectedCategoryFilter,
                                selectedSourceFilter = selectedSourceFilter,
                                isGenerating = isGeneratingScript,
                                isResearching = isResearching,
                                isImportingSource = isImportingSource,
                                researchBrief = researchBrief,
                                customStyles = customStyles,
                                defaultTamilRegister = workspaceSettings.defaultTamilRegister,
                                channelHandle = channelHandle,
                                onLanguageChange = viewModel::setFeedLanguage,
                                onSelectCategoryFilter = { cat -> viewModel.refreshNews(selectedLanguage, cat, selectedSourceFilter) },
                                onSelectSourceFilter = viewModel::setSourceFilter,
                                onSearchNews = { q -> viewModel.searchNews(q, selectedLanguage) },
                                onImportUrl = { url -> viewModel.importArticleFromUrl(url) },
                                onImportDocument = { uri -> viewModel.importDocumentFromUri(uri) },
                                onResearchSources = viewModel::researchSelectedSources,
                                onClearResearchBrief = viewModel::clearResearchBrief,
                                onSaveCustomStyle = viewModel::saveCustomPresentationStyle,
                                onRefresh = { viewModel.refreshNews(selectedLanguage, selectedCategoryFilter, selectedSourceFilter) },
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
                                        onCreated = { selectedTab = 1 }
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
                                onOpenVoiceStudio = { selectedTab = 3 },
                                onOpenExportHub = { showExportModal = true },
                                initialEditorTab = 1,
                                externalFormat = activeFormat,
                                onExternalFormatChange = viewModel::setActiveFormat,
                                isRewritingScript = isRewritingScript,
                                onAiRewriteScript = viewModel::aiRewriteAndBoostScript,
                                onAutoCutGaps = viewModel::autoCutSilentGaps
                            )

                            2 -> ProLayoutsLibraryScreen(
                                activeShort = activeShort,
                                onApplyLayout = { layout ->
                                    val s = activeShort
                                    if (s != null) {
                                        viewModel.applyProLayout(s.id, layout)
                                        selectedTab = 1
                                    } else {
                                        viewModel.showToast("Select a story on News first.")
                                    }
                                },
                                onAddFullPhoto = {
                                    if (activeShort == null) {
                                        viewModel.showToast("Pick a story on News first.")
                                    } else {
                                        layoutFullPhotoPicker.launch(
                                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                        )
                                    }
                                }
                            )

                            3 -> VoiceStudioScreen(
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
                                onNotify = viewModel::showToast,
                                sarvamKeyConfigured = sarvamKeyConfigured,
                                sarvamUserKey = sarvamUserKey,
                                onSaveSarvamKey = viewModel::saveSarvamApiKey,
                                onGenerateSarvamVoice = viewModel::generateSarvamVoiceover,
                                onShareVoiceWav = { short -> viewModel.shareVoiceWavFile(context, short) },
                                onUpdateEditConfig = viewModel::updateShortEditConfig
                            )

                            4, 5 -> ExportHubScreen(
                                exportsState = exportsState,
                                activeShort = activeShort,
                                channelHandle = channelHandle,
                                isExporting = isExporting,
                                exportProgress = exportProgress,
                                recentBundles = recentBundles,
                                copyrightReport = copyrightReport,
                                isCheckingCopyright = isCheckingCopyright,
                                onExportFormats = viewModel::exportFormats,
                                onRunCopyrightCheck = viewModel::runCopyrightCheck,
                                onApplyCopyrightRewrite = viewModel::applyCopyrightRewrite,
                                onSwitchToRoyaltyFreeMusic = viewModel::switchToRoyaltyFreeMusic,
                                onApplyTrendOptimization = viewModel::applyTrendOptimization,
                                onEditScriptManually = { id ->
                                    viewModel.selectActiveShort(id)
                                    selectedTab = 1
                                },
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
                                workspaceSettings = workspaceSettings,
                                activeWorkspace = activeWorkspace,
                                isGeneratingThumbnail = isGeneratingThumbnail,
                                lastThumbnailFile = lastThumbnailFile,
                                onUpdateThumbnailConfig = viewModel::updateThumbnailConfig,
                                onImportThumbnailSubject = viewModel::importThumbnailSubjectFromUri,
                                onImportThumbnailForeground = viewModel::importThumbnailForegroundFromUri,
                                isAiGeneratingThumbnail = isAiGeneratingThumbnail,
                                onAiAutoGenerateThumbnail = viewModel::aiGenerateThumbnailConcept,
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
                                autoPilotConfig = autoPilotConfig,
                                onUpdateAutoPilotConfig = viewModel::updateAutoPilotConfig,
                                forcedSubTab = if (selectedTab == 4) 1 else 2,
                                onOpenSettings = { showSettings = true },
                                onNotify = viewModel::showToast
                            )

                            6 -> MultiAiChatScreen(
                                activeShort = activeShort,
                                selectedPersona = multiAiPersona,
                                messages = multiAiMessages,
                                isSending = isSendingAiChat,
                                onSelectPersona = viewModel::selectMultiAiPersona,
                                onSendMessage = { msg -> viewModel.sendMultiAiChatMessage(activeShort, msg) },
                                onSendReplyToScript = { reply ->
                                    val s = activeShort
                                    if (s != null) {
                                        viewModel.applyAiChatReplyToScript(s, reply)
                                        selectedTab = 1
                                    } else {
                                        viewModel.showToast("Create or select a story on News first.")
                                    }
                                }
                            )
                        }
                    }
                }
            }
        }

        if (showExportModal) {
            ExportPublishModal(
                short = activeShort,
                thumbnailConfig = activeWorkspace.thumbnailConfig,
                workspaceSettings = workspaceSettings,
                activeFormat = activeFormat,
                isExporting = isExporting,
                onDismiss = { showExportModal = false },
                onRenderVideo = { short, fmt ->
                    viewModel.exportFormats(short, listOf(fmt))
                    showExportModal = false
                    selectedTab = 5
                },
                onOpenYouTubeUploadTab = {
                    showExportModal = false
                    selectedTab = 5
                }
            )
        }

        if (showRenameDialog && activeShort != null) {
            var draftTitle by remember(activeShort.id, activeShort.title) {
                mutableStateOf(activeShort.title)
            }
            AlertDialog(
                onDismissRequest = { showRenameDialog = false },
                title = { Text("Rename Studio Project") },
                text = {
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it },
                        label = { Text("Project Title") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("rename_project_input")
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            if (draftTitle.isNotBlank()) {
                                viewModel.renameProject(activeShort, draftTitle.trim())
                            }
                            showRenameDialog = false
                        }
                    ) { Text("Save") }
                },
                dismissButton = {
                    TextButton(onClick = { showRenameDialog = false }) { Text("Cancel") }
                }
            )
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

@Composable
private fun StudioProTopBar(
    activeShort: ShortProject?,
    activeFormat: YouTubeFormat,
    copyrightReport: com.example.data.CopyrightReport?,
    onEditTitle: () -> Unit,
    onToggleAspect: () -> Unit,
    onOpenSeoStatus: () -> Unit,
    onOpenThumbnailShortcut: () -> Unit,
    onOpenProjects: () -> Unit,
    onOpenSettings: () -> Unit,
    onOpenExportModal: () -> Unit
) {
    val scorecard = remember(
        activeShort?.id,
        activeShort?.youtubeTitle,
        activeShort?.hook,
        activeShort?.hashtags,
        activeShort?.captions,
        activeShort?.audioDurationMs,
        activeShort?.editConfig
    ) {
        activeShort?.let { YouTubeTrendEngine.evaluateShortRetention(it) }
    }
    val activeReport = copyrightReport?.takeIf { it.shortId == activeShort?.id }
    val isCopyrightSafe = when {
        activeReport != null -> activeReport.riskLevel == "LOW" || !activeReport.hasCustomMusicWarning
        activeShort != null -> activeShort.editConfig.customMusicFileName.isBlank()
        else -> true
    }

    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)
                    )
                    .padding(horizontal = 12.dp, vertical = 6.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier
                            .weight(1f)
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onEditTitle)
                            .testTag("top_bar_project_title")
                    ) {
                        Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)) {
                            Text(
                                text = activeShort?.title?.ifBlank { "Untitled Studio Project" } ?: "NewsReel Studio PRO",
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = InkPrimary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (activeShort != null) "Tap to rename • ${activeFormat.targetWidth}×${activeFormat.targetHeight}" else "Pick a story on News",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = VoiceCyan,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }

                    Surface(
                        color = StudioViolet.copy(alpha = 0.22f),
                        border = BorderStroke(1.dp, StudioViolet),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .clickable(onClick = onToggleAspect)
                            .testTag("top_bar_aspect_toggle")
                    ) {
                        Text(
                            text = activeFormat.ratioLabel,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = InkPrimary,
                            maxLines = 1,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)
                        )
                    }

                    Button(
                        onClick = onOpenExportModal,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoiceCyan,
                            contentColor = Color(0xFF04141A)
                        ),
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 0.dp),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .heightIn(min = 38.dp)
                            .testTag("top_bar_export_button")
                    ) {
                        Icon(Icons.Filled.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Export", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Surface(
                            color = (if (isCopyrightSafe) StudioGreen else CaptionAmber).copy(alpha = 0.16f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenSeoStatus)
                                .testTag("top_bar_copyright_pill")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    Icons.Filled.VerifiedUser,
                                    contentDescription = "Copyright status",
                                    tint = if (isCopyrightSafe) StudioGreen else CaptionAmber,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = if (isCopyrightSafe) "Copyright-Safe" else "Review Track",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    maxLines = 1,
                                    color = if (isCopyrightSafe) StudioGreen else CaptionAmber
                                )
                            }
                        }

                        Surface(
                            color = VoiceCyan.copy(alpha = 0.14f),
                            shape = RoundedCornerShape(999.dp),
                            modifier = Modifier
                                .minimumInteractiveComponentSize()
                                .clickable(onClick = onOpenSeoStatus)
                                .testTag("top_bar_seo_pill")
                        ) {
                            Text(
                                text = "SEO ${scorecard?.totalScore ?: 0}%",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                color = VoiceCyan,
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                            )
                        }
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(0.dp)
                    ) {
                        IconButton(
                            onClick = onOpenThumbnailShortcut,
                            modifier = Modifier.testTag("top_bar_thumb_shortcut")
                        ) {
                            Icon(Icons.Filled.Palette, contentDescription = "AI Thumbnail Studio", tint = CaptionAmber, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = onOpenProjects,
                            modifier = Modifier.testTag("top_bar_projects_button")
                        ) {
                            Icon(Icons.Filled.FolderOpen, contentDescription = "Saved Projects", tint = InkPrimary, modifier = Modifier.size(19.dp))
                        }

                        IconButton(
                            onClick = onOpenSettings,
                            modifier = Modifier.testTag("top_bar_settings_button")
                        ) {
                            Icon(Icons.Filled.Settings, contentDescription = "Studio Settings", tint = InkPrimary, modifier = Modifier.size(19.dp))
                        }
                    }
                }
            }
            HorizontalDivider(thickness = 1.dp, color = StudioBorder)
        }
    }
}

@Composable
private fun StudioMobileBottomDock(
    selectedTab: Int,
    showAdminBadge: Boolean,
    pendingApprovalCount: Int,
    onSelectTab: (Int) -> Unit
) {
    Surface(
        color = StudioSurface,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            HorizontalDivider(thickness = 1.dp, color = StudioBorder)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.navigationBars.union(
                            WindowInsets.displayCutout.only(WindowInsetsSides.Horizontal)
                        )
                    )
                    .padding(horizontal = 4.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                STUDIO_TABS.forEachIndexed { idx, tab ->
                    val selected = selectedTab == idx
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .defaultMinSize(minHeight = 52.dp)
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onSelectTab(idx) }
                            .padding(vertical = 4.dp)
                            .testTag(tab.testTag),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .width(36.dp)
                                .height(24.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(if (selected) VoiceCyan else Color.Transparent),
                            contentAlignment = Alignment.Center
                        ) {
                            if (idx == 5 && showAdminBadge) {
                                BadgedBox(
                                    badge = {
                                        Badge(containerColor = CaptionAmber) {
                                            Text("$pendingApprovalCount", fontSize = 9.sp)
                                        }
                                    }
                                ) {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label,
                                        tint = if (selected) Color(0xFF04141A) else InkSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            } else {
                                Icon(
                                    imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                    contentDescription = tab.label,
                                    tint = if (selected) Color(0xFF04141A) else InkSecondary,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        Text(
                            text = tab.label,
                            fontSize = 10.sp,
                            lineHeight = 12.sp,
                            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                            color = if (selected) VoiceCyan else InkSecondary,
                            maxLines = 1,
                            softWrap = false,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }
    }
}

