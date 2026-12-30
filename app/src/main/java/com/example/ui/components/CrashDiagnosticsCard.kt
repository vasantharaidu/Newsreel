package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.BugReport
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.ExpandLess
import androidx.compose.material.icons.filled.ExpandMore
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.CrashLogEntry
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun CrashDiagnosticsCard(
    crashLogs: List<CrashLogEntry>,
    pendingCount: Int,
    isUploading: Boolean,
    onUploadNow: () -> Unit,
    onCopyLog: (CrashLogEntry) -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    var showStackTrace by remember { mutableStateOf(false) }
    var showAllEntries by remember { mutableStateOf(false) }
    val latest = crashLogs.firstOrNull()

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("crash_diagnostics_card")
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(
                        imageVector = if (latest == null) Icons.Filled.CheckCircle else Icons.Filled.BugReport,
                        contentDescription = "Crash diagnostics status",
                        tint = if (latest == null) StudioGreen else BroadcastRed
                    )
                    Column {
                        Text(
                            text = "Crash Logs & Diagnostics",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = if (latest == null) {
                                "Only crash diagnostics sync to DB • Auto-rectified by triggers"
                            } else {
                                val fixedCount = crashLogs.count { it.autoRectified }
                                "${crashLogs.size} diagnostic(s) • $fixedCount auto-rectified" +
                                    if (pendingCount > 0) " • $pendingCount pending sync" else " • Synced to DB"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = when {
                        latest == null -> StudioGreen.copy(alpha = 0.16f)
                        pendingCount > 0 -> CaptionAmber.copy(alpha = 0.2f)
                        crashLogs.all { it.autoRectified } -> StudioGreen.copy(alpha = 0.18f)
                        else -> BroadcastRed.copy(alpha = 0.18f)
                    },
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = when {
                            latest == null -> "Healthy"
                            pendingCount > 0 -> "$pendingCount Pending"
                            crashLogs.all { it.autoRectified } -> "Auto-Fixed"
                            else -> "${crashLogs.size} Saved"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            latest == null -> StudioGreen
                            pendingCount > 0 -> CaptionAmber
                            crashLogs.all { it.autoRectified } -> StudioGreen
                            else -> BroadcastRed
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (latest == null) {
                Text(
                    text = "User files stay strictly on your device. Only crash diagnostics are synced to the database, and auto-triggers diagnose and repair local state automatically.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                CrashEntrySummaryBox(
                    entry = latest,
                    expanded = showStackTrace,
                    onToggleExpand = { showStackTrace = !showStackTrace }
                )

                if (crashLogs.size > 1) {
                    TextButton(
                        onClick = { showAllEntries = !showAllEntries },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("crash_toggle_more_button")
                    ) {
                        Icon(
                            imageVector = if (showAllEntries) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            if (showAllEntries) "Hide older reports"
                            else "Show ${crashLogs.size - 1} older report(s)"
                        )
                    }

                    if (showAllEntries) {
                        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            crashLogs.drop(1).take(5).forEach { entry ->
                                CrashEntryMiniRow(
                                    entry = entry,
                                    onCopy = { onCopyLog(entry) }
                                )
                            }
                        }
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Button(
                        onClick = onUploadNow,
                        enabled = !isUploading,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = VoiceCyan,
                            contentColor = Color(0xFF04141A)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("crash_upload_now_button")
                    ) {
                        if (isUploading) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(16.dp),
                                color = Color(0xFF04141A),
                                strokeWidth = 2.dp
                            )
                        } else {
                            Icon(Icons.Filled.CloudUpload, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(6.dp))
                        Text(if (isUploading) "Fixing & Syncing" else "Diagnose & Sync", maxLines = 1)
                    }

                    OutlinedButton(
                        onClick = { onCopyLog(latest) },
                        modifier = Modifier
                            .height(48.dp)
                            .testTag("crash_copy_log_button")
                    ) {
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy full crash log", modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(6.dp))
                        Text("Copy Log", maxLines = 1)
                    }
                }

                OutlinedButton(
                    onClick = onClearAll,
                    enabled = !isUploading,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("crash_clear_logs_button")
                ) {
                    Icon(
                        Icons.Filled.DeleteOutline,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(6.dp))
                    Text("Clear Crash Logs", color = MaterialTheme.colorScheme.error)
                }
            }
        }
    }
}

@Composable
private fun CrashEntrySummaryBox(
    entry: CrashLogEntry,
    expanded: Boolean,
    onToggleExpand: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = entry.exceptionType.substringAfterLast('.').ifBlank { "Exception" },
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = if (entry.isFatal) BroadcastRed else CaptionAmber,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Surface(
                    color = if (entry.autoRectified) StudioGreen.copy(alpha = 0.16f) else CaptionAmber.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(6.dp)
                ) {
                    Text(
                        text = if (entry.autoRectified) "AUTO-RECTIFIED" else "PENDING",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (entry.autoRectified) StudioGreen else CaptionAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }

            if (entry.diagnosisSummary.isNotBlank() || entry.rectificationAction.isNotBlank()) {
                Surface(
                    color = StudioGreen.copy(alpha = 0.08f),
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Text(
                            text = "${entry.diagnosisCategory.ifBlank { "GENERAL" }} • ${entry.autoTriggerSource.ifBlank { "AUTO_TRIGGER" }}",
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.Bold,
                            color = StudioGreen
                        )
                        if (entry.diagnosisSummary.isNotBlank()) {
                            Text(
                                text = entry.diagnosisSummary,
                                style = MaterialTheme.typography.bodySmall,
                                color = InkPrimary
                            )
                        }
                        if (entry.rectificationAction.isNotBlank()) {
                            Text(
                                text = "Auto-fix: ${entry.rectificationAction}",
                                style = MaterialTheme.typography.labelSmall,
                                color = VoiceCyan
                            )
                        }
                    }
                }
            }

            Text(
                text = entry.message.ifBlank { "No message provided" },
                style = MaterialTheme.typography.bodySmall,
                color = InkPrimary,
                maxLines = if (expanded) 10 else 2,
                overflow = TextOverflow.Ellipsis
            )

            Text(
                text = buildString {
                    append("v${entry.appVersionName.ifBlank { "?" }}")
                    append(" • ${entry.deviceModel.ifBlank { "Android" }}")
                    append(" • Android ${entry.androidRelease.ifBlank { "?" }}")
                    append(" • ${entry.lastScreen.ifBlank { "Launch" }}")
                    append(if (entry.uploadedToCloud) " • DB Synced" else " • Local Queue")
                },
                style = MaterialTheme.typography.labelSmall,
                color = VoiceCyan,
                maxLines = 2
            )

            Text(
                text = "${entry.formattedTimestamp()} • Thread: ${entry.threadName.ifBlank { "main" }}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            TextButton(
                onClick = onToggleExpand,
                modifier = Modifier
                    .height(48.dp)
                    .testTag("crash_expand_stack_button")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Filled.ExpandLess else Icons.Filled.ExpandMore,
                    contentDescription = null,
                    modifier = Modifier.size(18.dp)
                )
                Spacer(Modifier.width(4.dp))
                Text(if (expanded) "Hide Stack Trace" else "View Stack Trace")
            }

            if (expanded) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 200.dp)
                        .background(Color(0xFF0B0E14), RoundedCornerShape(8.dp))
                        .padding(10.dp)
                        .verticalScroll(rememberScrollState())
                        .horizontalScroll(rememberScrollState())
                ) {
                    Text(
                        text = entry.stackTrace.ifBlank { "No stack trace captured." },
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp,
                        lineHeight = 15.sp,
                        color = Color(0xFFE5EAF5)
                    )
                }
            }
        }
    }
}

@Composable
private fun CrashEntryMiniRow(
    entry: CrashLogEntry,
    onCopy: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(10.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "${entry.exceptionType.substringAfterLast('.')} • ${entry.diagnosisCategory.ifBlank { "GENERAL" }}",
                    style = MaterialTheme.typography.labelMedium,
                    color = InkPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${entry.formattedTimestamp()} • ${if (entry.autoRectified) "Auto-Fixed" else "Pending"} • ${if (entry.uploadedToCloud) "DB" else "Local"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            TextButton(
                onClick = onCopy,
                modifier = Modifier.height(48.dp)
            ) {
                Text("Copy")
            }
        }
    }
}
