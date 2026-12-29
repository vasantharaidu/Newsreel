package com.example.ui.components

import android.app.Activity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.IntentSenderRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Analytics
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Science
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.AbExperiment
import com.example.data.ContentCalendarEntry
import com.example.data.ShortProject
import com.example.data.YOUTUBE_READONLY_SCOPE
import com.example.data.YouTubeChannelAnalytics
import com.example.data.YouTubeUploadService
import com.example.data.findActivity
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun ChannelAnalyticsAndYppCard(
    uploadService: YouTubeUploadService,
    analytics: YouTubeChannelAnalytics?,
    isLoading: Boolean,
    onAnalyticsAuthorized: (String) -> Unit,
    onRefreshAnalytics: () -> Unit,
    onAuthError: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current

    val analyticsLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartIntentSenderForResult()
    ) { result ->
        if (result.resultCode == Activity.RESULT_OK && result.data != null) {
            try {
                val res = uploadService.authorizationClient(context)
                    .getAuthorizationResultFromIntent(result.data)
                val token = res.accessToken
                val scopes = res.grantedScopes.orEmpty()
                if (token.isNullOrBlank()) {
                    onAuthError("YouTube Analytics returned no token.")
                } else if (scopes.isNotEmpty() && scopes.none { it.equals(YOUTUBE_READONLY_SCOPE, ignoreCase = true) }) {
                    onAuthError("YouTube read permission was not granted.")
                } else {
                    onAnalyticsAuthorized(token)
                }
            } catch (e: Exception) {
                onAuthError(e.localizedMessage ?: "YouTube Analytics sign-in failed.")
            }
        } else {
            onNotify("YouTube Analytics connection cancelled.")
        }
    }

    fun startAnalyticsConnect() {
        val act = context.findActivity()
        if (act == null) {
            onAuthError("Unable to open Google sign-in right now.")
            return
        }
        uploadService.authorizationClient(act)
            .authorize(uploadService.buildAnalyticsAuthorizationRequest())
            .addOnSuccessListener { res ->
                val pending = res.pendingIntent
                if (res.hasResolution() && pending != null) {
                    analyticsLauncher.launch(IntentSenderRequest.Builder(pending.intentSender).build())
                } else if (!res.accessToken.isNullOrBlank()) {
                    onAnalyticsAuthorized(res.accessToken!!)
                }
            }
            .addOnFailureListener { err ->
                onAuthError(err.localizedMessage ?: "Analytics OAuth request failed.")
            }
    }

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
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    modifier = Modifier.weight(1f)
                ) {
                    Icon(Icons.Filled.Analytics, contentDescription = "Channel analytics", tint = VoiceCyan)
                    Column {
                        Text(
                            text = analytics?.title ?: "YouTube Channel Analytics",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = analytics?.customHandle?.ifBlank { "Live YouTube Data API v3 stats" }
                                ?: "Connect read-only analytics for real subscribers, views & recent videos",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
                if (analytics != null) {
                    IconButton(
                        onClick = onRefreshAnalytics,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_youtube_analytics_button")
                    ) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Refresh analytics", tint = VoiceCyan)
                    }
                }
            }

            if (analytics == null) {
                Button(
                    onClick = ::startAnalyticsConnect,
                    enabled = !isLoading,
                    colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF04141A)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("connect_youtube_analytics_button")
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = Color(0xFF04141A), strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Loading Live Channel Stats…")
                    } else {
                        Icon(Icons.Filled.Analytics, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Connect YouTube Analytics (Read-Only)")
                    }
                }
            } else {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    AnalyticsStatPill("Subscribers", analytics.subscriberCount.toString(), StudioGreen, Modifier.weight(1f))
                    AnalyticsStatPill("Total Views", analytics.totalViews.toString(), VoiceCyan, Modifier.weight(1f))
                    AnalyticsStatPill("Videos", analytics.videoCount.toString(), CaptionAmber, Modifier.weight(1f))
                }

                // Honest YPP Milestone Tracker
                val yppSubPct = (analytics.subscriberCount.toFloat() / 1000f).coerceIn(0f, 1f)
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "YouTube Partner Eligibility Milestone",
                            style = MaterialTheme.typography.labelLarge,
                            color = CaptionAmber
                        )
                        Text(
                            text = "Subscribers: ${analytics.subscriberCount} / 1,000 (${(yppSubPct * 100).toInt()}%)",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        LinearProgressIndicator(
                            progress = { yppSubPct },
                            color = if (yppSubPct >= 1f) StudioGreen else CaptionAmber,
                            modifier = Modifier.fillMaxWidth()
                        )
                        Text(
                            text = "Plus 4,000 public watch hours (12 mos) or 10M public Shorts views (90 days) tracked in YouTube Studio.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                if (analytics.recentVideos.isNotEmpty()) {
                    Text(
                        text = "Recent Published Videos (${analytics.recentVideos.size})",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    analytics.recentVideos.take(5).forEach { vid ->
                        Surface(
                            color = MaterialTheme.colorScheme.surface,
                            shape = RoundedCornerShape(10.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(
                                modifier = Modifier.padding(10.dp),
                                verticalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Text(
                                    text = vid.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2
                                )
                                Text(
                                    text = "${vid.publishedAt} • ${vid.viewCount} views • ${vid.likeCount} likes • ${vid.commentCount} comments",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoiceCyan
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsStatPill(label: String, value: String, color: Color, modifier: Modifier) {
    Surface(
        color = color.copy(alpha = 0.14f),
        shape = RoundedCornerShape(12.dp),
        modifier = modifier
    ) {
        Column(
            modifier = Modifier.padding(10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = color)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
fun ContentCalendarAndAbCard(
    activeShort: ShortProject?,
    calendarEntries: List<ContentCalendarEntry>,
    abExperiments: List<AbExperiment>,
    onAddCalendarEntry: (String, String, String, String) -> Unit,
    onToggleCalendarStatus: (String) -> Unit,
    onDeleteCalendarEntry: (String) -> Unit,
    onAddAbExperiment: (String, String, String, String) -> Unit,
    onSetAbWinner: (String, String) -> Unit
) {
    var calTitle by remember(activeShort?.id) {
        mutableStateOf(activeShort?.youtubeTitle?.ifBlank { activeShort.title } ?: "")
    }
    var calDate by remember { mutableStateOf("Tomorrow 19:00 IST") }
    var varA by remember(activeShort?.id) { mutableStateOf(activeShort?.youtubeTitle.orEmpty()) }
    var varB by remember(activeShort?.id) { mutableStateOf(activeShort?.hook?.take(72).orEmpty()) }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Content Calendar
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.CalendarMonth, contentDescription = "Content calendar", tint = CaptionAmber)
                    Text("Upload & Release Planner", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }

                OutlinedTextField(
                    value = calTitle,
                    onValueChange = { calTitle = it },
                    label = { Text("Planned Episode Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = calDate,
                        onValueChange = { calDate = it },
                        label = { Text("Target Slot") },
                        singleLine = true,
                        modifier = Modifier.weight(1f)
                    )
                    Button(
                        onClick = {
                            if (calTitle.isNotBlank()) {
                                onAddCalendarEntry(
                                    calTitle.trim(),
                                    activeShort?.languageEnum?.shortLabel ?: "TA",
                                    calDate.trim(),
                                    activeShort?.id.orEmpty()
                                )
                            }
                        },
                        modifier = Modifier
                            .height(52.dp)
                            .testTag("add_calendar_entry_button")
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = "Schedule item")
                    }
                }

                calendarEntries.forEach { entry ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(entry.title, style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface, maxLines = 1)
                                Text(
                                    text = "${entry.languageLabel} • ${entry.scheduledDateLabel} • ${entry.statusLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (entry.statusLabel == "Published") StudioGreen else CaptionAmber
                                )
                            }
                            Row {
                                IconButton(onClick = { onToggleCalendarStatus(entry.id) }) {
                                    Icon(
                                        Icons.Filled.CheckCircle,
                                        contentDescription = "Cycle status",
                                        tint = if (entry.statusLabel == "Published") StudioGreen else VoiceCyan
                                    )
                                }
                                IconButton(onClick = { onDeleteCalendarEntry(entry.id) }) {
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete planner entry", tint = BroadcastRed)
                                }
                            }
                        }
                    }
                }
            }
        }

        // A/B Title Experiment Log
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
            shape = MaterialTheme.shapes.large,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Filled.Science, contentDescription = "A/B title test", tint = StudioGreen)
                    Text("A/B Title & Hook Tracker", style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurface)
                }

                OutlinedTextField(
                    value = varA,
                    onValueChange = { varA = it },
                    label = { Text("Title Variant A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = varB,
                    onValueChange = { varB = it },
                    label = { Text("Title Variant B") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = {
                        if (varA.isNotBlank() && varB.isNotBlank()) {
                            onAddAbExperiment(
                                activeShort?.id.orEmpty(),
                                varA.trim(),
                                varB.trim(),
                                "Track CTR after 24h in YouTube Studio"
                            )
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("add_ab_experiment_button")
                ) {
                    Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Log A/B Title Test")
                }

                abExperiments.forEach { exp ->
                    Surface(
                        color = MaterialTheme.colorScheme.surface,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(10.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("A: ${exp.variantATitle}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Text("B: ${exp.variantBTitle}", style = MaterialTheme.typography.labelMedium, color = VoiceCyan)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                listOf("Pending", "Winner A", "Winner B").forEach { w ->
                                    FilterChip(
                                        selected = exp.winnerLabel == w,
                                        onClick = { onSetAbWinner(exp.id, w) },
                                        label = { Text(w) }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
