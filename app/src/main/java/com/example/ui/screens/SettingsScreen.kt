package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.data.AccessRequest
import com.example.data.AppWorkspaceSettings
import com.example.data.BrandKitDefaults
import com.example.data.CaptionFontStyle
import com.example.data.CaptionPosition
import com.example.data.CrashLogEntry
import com.example.data.ExportFpsPreset
import com.example.data.ExportQualityPreset
import com.example.data.SyncAccountState
import com.example.data.TamilRegister
import com.example.ui.components.AccessApprovalAdminCard
import com.example.ui.components.CrashDiagnosticsCard
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun SettingsScreen(
    settings: AppWorkspaceSettings,
    brandKit: BrandKitDefaults,
    syncAccountState: SyncAccountState,
    crashLogs: List<CrashLogEntry>,
    pendingCrashCount: Int,
    isUploadingCrashes: Boolean,
    isAdminUser: Boolean,
    accessRequests: List<AccessRequest>,
    onBack: () -> Unit,
    onUpdateSettings: (AppWorkspaceSettings) -> Unit,
    onSaveBrandKit: (BrandKitDefaults) -> Unit,
    onImportBrandLogo: (Uri, (String) -> Unit) -> Unit,
    onConnectSeparateSyncAccount: () -> Unit,
    onUseSameSyncAccount: () -> Unit,
    onSyncAllProjectsNow: () -> Unit,
    onCheckForUpdate: () -> Unit,
    onUploadPendingCrashes: () -> Unit,
    onClearCrashLogs: () -> Unit,
    onApproveAccessRequest: (AccessRequest) -> Unit,
    onRejectAccessRequest: (AccessRequest) -> Unit,
    onDeleteAccessRequest: (AccessRequest) -> Unit,
    onSignOut: () -> Unit,
    onNotify: (String) -> Unit,
    sarvamUserKey: String = "",
    sarvamKeyConfigured: Boolean = false,
    onSaveSarvamKey: (String) -> Unit = {}
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    var handleInput by remember(brandKit.channelHandle) { mutableStateOf(brandKit.channelHandle) }
    var badgeInput by remember(brandKit.defaultBadgeText) { mutableStateOf(brandKit.defaultBadgeText) }
    var sarvamKeyInput by remember(sarvamUserKey) { mutableStateOf(sarvamUserKey) }

    val logoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onImportBrandLogo(uri) {}
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("settings_back_button")) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                StudioSectionHeader(
                    title = "Studio Settings",
                    subtitle = "Appearance, defaults, local storage & crash diagnostics",
                    modifier = Modifier.weight(1f)
                )
            }
        }

        // Theme, Guided Mode & Export Preferences
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Dark Broadcast Theme", style = MaterialTheme.typography.titleMedium)
                            Text("Switch between Obsidian Dark and Daylight Light studio UI", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.darkThemeEnabled,
                            onCheckedChange = { onUpdateSettings(settings.copy(darkThemeEnabled = it)) },
                            modifier = Modifier.testTag("settings_dark_theme_switch")
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Guided Beginner Mode", style = MaterialTheme.typography.titleMedium)
                            Text("Show step-by-step checklist and workflow hints on Home", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        Switch(
                            checked = settings.guidedBeginnerMode,
                            onCheckedChange = { onUpdateSettings(settings.copy(guidedBeginnerMode = it)) }
                        )
                    }

                    Text("Default Export Resolution", style = MaterialTheme.typography.labelLarge, color = CaptionAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        ExportQualityPreset.entries.forEach { q ->
                            FilterChip(
                                selected = settings.defaultExportQuality == q,
                                onClick = { onUpdateSettings(settings.copy(defaultExportQuality = q)) },
                                label = { Text(q.label) }
                            )
                        }
                    }

                    Text("Default Frame Rate", style = MaterialTheme.typography.labelLarge, color = CaptionAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        ExportFpsPreset.entries.forEach { fps ->
                            FilterChip(
                                selected = settings.defaultExportFps == fps,
                                onClick = { onUpdateSettings(settings.copy(defaultExportFps = fps)) },
                                label = { Text(fps.label) }
                            )
                        }
                    }

                    Text("Default Tamil Script Style", style = MaterialTheme.typography.labelLarge, color = CaptionAmber)
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        TamilRegister.entries.forEach { reg ->
                            FilterChip(
                                selected = settings.defaultTamilRegister == reg,
                                onClick = { onUpdateSettings(settings.copy(defaultTamilRegister = reg)) },
                                label = { Text(reg.label) }
                            )
                        }
                    }

                    Text("Default Caption Position & Font", style = MaterialTheme.typography.labelLarge, color = CaptionAmber)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        CaptionPosition.entries.forEach { pos ->
                            FilterChip(
                                selected = settings.defaultCaptionPosition == pos,
                                onClick = { onUpdateSettings(settings.copy(defaultCaptionPosition = pos)) },
                                label = { Text(pos.label) }
                            )
                        }
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CaptionFontStyle.entries.forEach { fnt ->
                            FilterChip(
                                selected = settings.defaultCaptionFont == fnt,
                                onClick = { onUpdateSettings(settings.copy(defaultCaptionFont = fnt)) },
                                label = { Text(fnt.label) }
                            )
                        }
                    }
                }
            }
        }

        // Brand Kit Card
        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Channel Brand Kit", style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(
                        value = handleInput,
                        onValueChange = { handleInput = it },
                        label = { Text("Channel Handle") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = badgeInput,
                        onValueChange = { badgeInput = it },
                        label = { Text("Default Top Badge") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = { logoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Icon(Icons.Filled.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (brandKit.logoFileName.isBlank()) "Pick Logo" else "Change Logo")
                        }
                        Button(
                            onClick = {
                                onSaveBrandKit(
                                    brandKit.copy(
                                        channelHandle = handleInput.trim(),
                                        defaultBadgeText = badgeInput.trim()
                                    )
                                )
                            },
                            modifier = Modifier.weight(1f).height(48.dp)
                        ) {
                            Text("Save Brand Kit")
                        }
                    }
                }
            }
        }

        if (isAdminUser) {
            item {
                AccessApprovalAdminCard(
                    requests = accessRequests,
                    onApprove = onApproveAccessRequest,
                    onReject = onRejectAccessRequest,
                    onDelete = onDeleteAccessRequest
                )
            }
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text("Sarvam AI Bulbul v4 Voice Key", style = MaterialTheme.typography.titleMedium)
                    Text(
                        text = if (sarvamKeyConfigured) {
                            "Configured for Tamil & Indian English bulbul:v4-flash 48kHz broadcast voices"
                        } else {
                            "Optional override key stored privately on this device (also reads SARVAM_API_KEY secret)"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = if (sarvamKeyConfigured) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = sarvamKeyInput,
                        onValueChange = { sarvamKeyInput = it },
                        label = { Text("Sarvam AI Subscription Key") },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("settings_sarvam_key_input")
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        OutlinedButton(
                            onClick = {
                                sarvamKeyInput = ""
                                onSaveSarvamKey("")
                            },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                        ) {
                            Text("Clear Key")
                        }
                        Button(
                            onClick = { onSaveSarvamKey(sarvamKeyInput.trim()) },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("settings_save_sarvam_key_button")
                        ) {
                            Text("Save Sarvam Key")
                        }
                    }
                }
            }
        }

        item {
            LocalStorageStatusCard(
                syncState = syncAccountState,
                onVerifyLocalStorage = onSyncAllProjectsNow
            )
        }

        item {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
                shape = MaterialTheme.shapes.large,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text("App Updates • v${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.titleMedium)
                        Text("Stream updates from GitHub Releases without saving APK files", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    Button(
                        onClick = onCheckForUpdate,
                        colors = ButtonDefaults.buttonColors(containerColor = CaptionAmber, contentColor = Color(0xFF0B0E14)),
                        modifier = Modifier.height(48.dp)
                    ) {
                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Check")
                    }
                }
            }
        }

        item {
            CrashDiagnosticsCard(
                crashLogs = crashLogs,
                pendingCount = pendingCrashCount,
                isUploading = isUploadingCrashes,
                onUploadNow = onUploadPendingCrashes,
                onCopyLog = { entry ->
                    val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                    cm.setPrimaryClip(ClipData.newPlainText("Crash Report", entry.toShareableReport()))
                    onNotify("Copied crash report")
                },
                onClearAll = onClearCrashLogs
            )
        }

        item {
            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier.fillMaxWidth().height(50.dp)
            ) {
                Icon(Icons.Filled.Logout, contentDescription = null, tint = BroadcastRed)
                Spacer(Modifier.width(8.dp))
                Text("Sign Out", color = BroadcastRed)
            }
        }
    }
}

@Composable
private fun LocalStorageStatusCard(
    syncState: SyncAccountState,
    onVerifyLocalStorage: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Storage, contentDescription = "Local device storage", tint = StudioGreen)
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Private On-Device Storage",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Scripts, audio, videos & exports stay on your device (never uploaded to DB)",
                        style = MaterialTheme.typography.labelSmall,
                        color = StudioGreen
                    )
                }
            }

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(10.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = "Signed-in Account: ${syncState.loginEmail.ifBlank { "Google Account" }}",
                        style = MaterialTheme.typography.labelMedium,
                        color = InkPrimary,
                        maxLines = 1
                    )
                    Text(
                        text = "Database policy: Crash diagnostics only (auto-fixed by triggers)",
                        style = MaterialTheme.typography.labelSmall,
                        color = VoiceCyan
                    )
                    if (syncState.lastSyncLabel.isNotBlank()) {
                        Text(
                            text = "Last verified: ${syncState.lastSyncLabel}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StudioGreen
                        )
                    }
                }
            }

            Button(
                onClick = onVerifyLocalStorage,
                enabled = !syncState.isSyncing,
                colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF04141A)),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("sync_all_projects_now_button")
            ) {
                if (syncState.isSyncing) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF04141A), strokeWidth = 2.dp)
                    Spacer(Modifier.width(8.dp))
                    Text("Checking Local Files…")
                } else {
                    Icon(Icons.Filled.CheckCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Verify Local Projects & Repair Storage")
                }
            }
        }
    }
}
