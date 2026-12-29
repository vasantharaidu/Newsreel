package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.HelpOutline
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.CustomPresentationStyle
import com.example.data.ResearchBrief
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ResearchBriefModalSheet(
    brief: ResearchBrief,
    isGenerating: Boolean,
    onDismiss: () -> Unit,
    onBuildSingleScript: () -> Unit,
    onBuildBilingualTwin: () -> Unit
) {
    val context = LocalContext.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp)
                .padding(bottom = 28.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(Icons.Filled.Verified, contentDescription = null, tint = StudioGreen)
                Text(
                    text = "9-W/H Verified Fact Brief",
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            Text(
                text = brief.topic,
                style = MaterialTheme.typography.titleMedium,
                color = CaptionAmber
            )

            // 9 Investigation Answers
            Surface(
                color = MaterialTheme.colorScheme.surfaceContainer,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    ResearchFieldRow("What happened", brief.whatHappened)
                    ResearchFieldRow("Where", brief.whereHappened)
                    ResearchFieldRow("When", brief.whenHappened)
                    ResearchFieldRow("Who involved", brief.whoInvolved)
                    ResearchFieldRow("Why it happened", brief.whyHappened)
                    ResearchFieldRow("How it happened", brief.howItHappened)
                    ResearchFieldRow("Background", brief.background)
                    ResearchFieldRow("Consequences", brief.consequences)
                    ResearchFieldRow("What happens next", brief.whatHappensNext)
                }
            }

            if (brief.verifiedFacts.isNotEmpty()) {
                FactBucketCard(
                    title = "Verified Facts (${brief.verifiedFacts.size})",
                    items = brief.verifiedFacts,
                    accent = StudioGreen,
                    icon = Icons.Filled.CheckCircle
                )
            }
            if (brief.disputedClaims.isNotEmpty()) {
                FactBucketCard(
                    title = "Disputed / Unconfirmed Claims (${brief.disputedClaims.size})",
                    items = brief.disputedClaims,
                    accent = CaptionAmber,
                    icon = Icons.Filled.Warning
                )
            }
            if (brief.unknownInfo.isNotEmpty()) {
                FactBucketCard(
                    title = "Unknown / Not Specified in Sources (${brief.unknownInfo.size})",
                    items = brief.unknownInfo,
                    accent = BroadcastRed,
                    icon = Icons.Filled.HelpOutline
                )
            }

            if (brief.sources.isNotEmpty()) {
                Text(
                    text = "Checked Sources (${brief.sources.size})",
                    style = MaterialTheme.typography.labelLarge,
                    color = VoiceCyan
                )
                brief.sources.forEach { src ->
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceVariant,
                        shape = RoundedCornerShape(10.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = src.title,
                                    style = MaterialTheme.typography.labelLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${src.publisher} • ${src.publishedLabel}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (src.url.startsWith("https://")) {
                                IconButton(
                                    onClick = {
                                        runCatching {
                                            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(src.url)))
                                        }
                                    }
                                ) {
                                    Icon(
                                        Icons.AutoMirrored.Filled.OpenInNew,
                                        contentDescription = "Open source link",
                                        tint = VoiceCyan
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Button(
                onClick = onBuildSingleScript,
                enabled = !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("build_script_from_research_button")
            ) {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Build 8-Part Script from Research")
            }

            OutlinedButton(
                onClick = onBuildBilingualTwin,
                enabled = !isGenerating,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("build_bilingual_from_research_button")
            ) {
                Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Generate Tamil + English Bilingual Twins")
            }
        }
    }
}

@Composable
private fun ResearchFieldRow(label: String, value: String) {
    if (value.isBlank()) return
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = VoiceCyan,
            fontWeight = FontWeight.SemiBold
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurface
        )
    }
}

@Composable
private fun FactBucketCard(
    title: String,
    items: List<String>,
    accent: Color,
    icon: androidx.compose.ui.graphics.vector.ImageVector
) {
    Surface(
        color = accent.copy(alpha = 0.12f),
        shape = RoundedCornerShape(12.dp),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(16.dp))
                Text(title, style = MaterialTheme.typography.labelLarge, color = accent)
            }
            items.forEach { line ->
                Text("• $line", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
            }
        }
    }
}

@Composable
fun ImportUrlDialog(
    isLoading: Boolean,
    onDismiss: () -> Unit,
    onImport: (String) -> Unit
) {
    var urlInput by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Filled.Link, contentDescription = null, tint = VoiceCyan)
                Text("Import News Article URL")
            }
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    "Paste an HTTPS article link to extract its headline, text, and source credit for research or scripting.",
                    style = MaterialTheme.typography.bodySmall
                )
                OutlinedTextField(
                    value = urlInput,
                    onValueChange = { urlInput = it },
                    label = { Text("https://...") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("import_url_field")
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    if (urlInput.isNotBlank()) onImport(urlInput.trim())
                },
                enabled = urlInput.isNotBlank() && !isLoading
            ) { Text("Fetch Article") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
fun CustomStyleEditorDialog(
    existing: CustomPresentationStyle?,
    onDismiss: () -> Unit,
    onSave: (CustomPresentationStyle) -> Unit
) {
    var name by remember { mutableStateOf(existing?.name ?: "My Creator Style") }
    var tone by remember {
        mutableStateOf(
            existing?.toneDirective
                ?: "Warm investigative Tamil storyteller using simple everyday comparisons and clear viewer takeaways."
        )
    }
    var hookApproach by remember { mutableStateOf(existing?.hookApproach ?: "Curiosity Question") }
    var wpm by remember { mutableFloatStateOf((existing?.pacingWpm ?: 145).toFloat()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Custom Presentation Style") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Style Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = tone,
                    onValueChange = { tone = it },
                    label = { Text("Voice, Tone & Storytelling Notes") },
                    minLines = 3,
                    maxLines = 4,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = hookApproach,
                    onValueChange = { hookApproach = it },
                    label = { Text("Preferred Hook Approach") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Text("Target Pacing: ${wpm.toInt()} words/min", style = MaterialTheme.typography.labelMedium)
                Slider(
                    value = wpm,
                    onValueChange = { wpm = it },
                    valueRange = 115f..180f
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        CustomPresentationStyle(
                            id = existing?.id ?: "custom_${System.currentTimeMillis()}",
                            name = name.trim().ifBlank { "My Creator Style" },
                            toneDirective = tone.trim(),
                            hookApproach = hookApproach.trim(),
                            pacingWpm = wpm.toInt()
                        )
                    )
                    onDismiss()
                },
                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary)
            ) { Text("Save Style") }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
