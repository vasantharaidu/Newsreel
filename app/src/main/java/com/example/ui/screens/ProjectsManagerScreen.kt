package com.example.ui.screens

import android.content.Intent
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.IosShare
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Translate
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import com.example.data.ProjectVersionSnapshot
import com.example.data.ProjectWorkspaceData
import com.example.data.ShortProject
import com.example.data.UiState
import com.example.ui.components.StudioEmptyState
import com.example.ui.components.StudioSectionHeader
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun ProjectsManagerScreen(
    shortsState: UiState<List<ShortProject>>,
    activeShortId: String?,
    workspaceById: Map<String, ProjectWorkspaceData>,
    onSelectAndOpenEditor: (String) -> Unit,
    onDuplicateProject: (ShortProject) -> Unit,
    onRenameProject: (ShortProject, String) -> Unit,
    onDeleteProject: (String) -> Unit,
    onSaveVersionSnapshot: (ShortProject, String) -> Unit,
    onRestoreVersionSnapshot: (ShortProject, ProjectVersionSnapshot) -> Unit,
    onExportProjectBundle: (ShortProject) -> File?,
    onSwitchToSibling: (String) -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var renameTarget by remember { mutableStateOf<ShortProject?>(null) }
    var renameInput by remember { mutableStateOf("") }
    var deleteTarget by remember { mutableStateOf<ShortProject?>(null) }
    var historyTarget by remember { mutableStateOf<ShortProject?>(null) }

    val projects = (shortsState as? UiState.Success)?.data.orEmpty()
    val filtered = remember(projects, query) {
        val q = query.trim()
        if (q.isBlank()) projects
        else projects.filter {
            it.title.contains(q, ignoreCase = true) ||
                it.category.contains(q, ignoreCase = true) ||
                it.sourceName.contains(q, ignoreCase = true)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 100.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            StudioSectionHeader(
                title = "My Projects",
                subtitle = "Autosaved scripts, bilingual siblings, duplicate, version history & bundle export"
            )
        }

        item {
            OutlinedTextField(
                value = query,
                onValueChange = { query = it },
                leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                label = { Text("Search projects by title, category or source") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth().testTag("projects_search_input")
            )
        }

        if (filtered.isEmpty()) {
            item {
                StudioEmptyState(
                    icon = Icons.Filled.FolderOpen,
                    title = if (projects.isEmpty()) "No projects yet" else "No matching projects",
                    subtitle = "Create a video from Discover News to save and manage projects here."
                )
            }
        } else {
            items(filtered, key = { it.id }) { proj ->
                val ws = workspaceById[proj.id]
                val isSelected = proj.id == activeShortId
                val versions = ws?.versions.orEmpty()
                val autosaveText = ws?.lastAutosaveMs?.let {
                    SimpleDateFormat("HH:mm", Locale.getDefault()).format(Date(it))
                } ?: "Synced"

                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = if (isSelected) MaterialTheme.colorScheme.secondaryContainer
                        else MaterialTheme.colorScheme.surfaceContainer
                    ),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onSelectAndOpenEditor(proj.id) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = proj.title,
                                    style = MaterialTheme.typography.titleMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${proj.languageEnum.shortLabel} • ${proj.videoFormatMode} • ${ws?.presentationStyle?.label ?: "Bulletin"} • Autosaved $autosaveText",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = VoiceCyan,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            Surface(
                                color = StudioGreen.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    text = proj.statusEnum.label,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StudioGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }

                        if (!ws?.bilingualSiblingId.isNullOrBlank()) {
                            OutlinedButton(
                                onClick = { onSwitchToSibling(ws!!.bilingualSiblingId) },
                                modifier = Modifier.fillMaxWidth().height(48.dp)
                            ) {
                                Icon(Icons.Filled.Translate, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Open Linked ${if (ws?.bilingualRole == "TAMIL") "English" else "Tamil"} Version")
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Button(
                                onClick = { onSelectAndOpenEditor(proj.id) },
                                modifier = Modifier.weight(1f).height(48.dp)
                            ) {
                                Icon(Icons.Filled.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(4.dp))
                                Text("Edit")
                            }
                            IconButton(onClick = { onDuplicateProject(proj) }) {
                                Icon(Icons.Filled.ContentCopy, contentDescription = "Duplicate project", tint = CaptionAmber)
                            }
                            IconButton(onClick = {
                                renameTarget = proj
                                renameInput = proj.title
                            }) {
                                Icon(Icons.Filled.Save, contentDescription = "Rename project", tint = VoiceCyan)
                            }
                            IconButton(onClick = { historyTarget = proj }) {
                                Icon(Icons.Filled.History, contentDescription = "Version history", tint = MaterialTheme.colorScheme.onSurface)
                            }
                            IconButton(onClick = {
                                val file = onExportProjectBundle(proj)
                                if (file != null) {
                                    runCatching {
                                        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
                                        val share = Intent(Intent.ACTION_SEND).apply {
                                            type = "application/json"
                                            putExtra(Intent.EXTRA_STREAM, uri)
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
                                        }
                                        context.startActivity(Intent.createChooser(share, "Export Project Bundle"))
                                    }.onFailure {
                                        onNotify("Share failed: ${it.localizedMessage}")
                                    }
                                }
                            }) {
                                Icon(Icons.Filled.IosShare, contentDescription = "Export project JSON", tint = StudioGreen)
                            }
                            IconButton(onClick = { deleteTarget = proj }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete project", tint = BroadcastRed)
                            }
                        }

                        if (versions.isNotEmpty()) {
                            Text(
                                text = "${versions.size} saved version snapshot(s) • Tap History icon to restore",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Project") },
            text = {
                OutlinedTextField(
                    value = renameInput,
                    onValueChange = { renameInput = it },
                    label = { Text("Project Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    if (renameInput.isNotBlank()) onRenameProject(target, renameInput.trim())
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            }
        )
    }

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Delete Project?") },
            text = { Text("Delete '${target.title}'? This removes it from your cloud projects and local workspace.") },
            confirmButton = {
                TextButton(onClick = {
                    onDeleteProject(target.id)
                    deleteTarget = null
                }) { Text("Delete", color = BroadcastRed) }
            },
            dismissButton = {
                TextButton(onClick = { deleteTarget = null }) { Text("Cancel") }
            }
        )
    }

    historyTarget?.let { target ->
        val versions = workspaceById[target.id]?.versions.orEmpty().reversed()
        AlertDialog(
            onDismissRequest = { historyTarget = null },
            title = { Text("Version History") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Button(
                        onClick = {
                            val stamp = SimpleDateFormat("MMM d HH:mm", Locale.getDefault()).format(Date())
                            onSaveVersionSnapshot(target, "Manual Snapshot ($stamp)")
                        },
                        modifier = Modifier.fillMaxWidth().height(48.dp)
                    ) {
                        Text("Save Current Snapshot")
                    }
                    if (versions.isEmpty()) {
                        Text("No snapshots saved yet for this project.", style = MaterialTheme.typography.bodySmall)
                    } else {
                        versions.take(6).forEach { snap ->
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(snap.label, style = MaterialTheme.typography.labelLarge)
                                        Text("${snap.captionsCount} captions • ${snap.youtubeTitle.take(36)}", style = MaterialTheme.typography.labelSmall)
                                    }
                                    TextButton(onClick = {
                                        onRestoreVersionSnapshot(target, snap)
                                        historyTarget = null
                                    }) {
                                        Text("Restore")
                                    }
                                }
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { historyTarget = null }) { Text("Close") }
            }
        )
    }
}
