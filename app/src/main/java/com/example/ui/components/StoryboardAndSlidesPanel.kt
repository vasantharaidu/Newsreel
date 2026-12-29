package com.example.ui.components

import android.graphics.RectF
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Movie
import androidx.compose.material.icons.filled.RotateRight
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material.icons.filled.ViewCarousel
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
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.nativeCanvas
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.core.content.res.ResourcesCompat
import com.example.R
import com.example.data.ImagePositionMode
import com.example.data.PresentationSlide
import com.example.data.PresentationSlideEngine
import com.example.data.ProjectWorkspaceData
import com.example.data.SceneMotion
import com.example.data.SlideType
import com.example.data.StoryboardScene
import com.example.data.StoryboardVisualType
import com.example.data.StructuredEightPartScript
import com.example.data.TransitionStyle
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import com.example.ui.theme.scriptFontFamilyFor

@Composable
fun EightPartScriptEditorSection(
    shortId: String,
    eightPart: StructuredEightPartScript,
    onSaveEightPart: (StructuredEightPartScript) -> Unit,
    onSaveSnapshot: (String) -> Unit
) {
    var openingHook by remember(shortId, eightPart.openingHook) { mutableStateOf(eightPart.openingHook) }
    var introduction by remember(shortId, eightPart.introduction) { mutableStateOf(eightPart.introduction) }
    var whatHappened by remember(shortId, eightPart.whatHappened) { mutableStateOf(eightPart.whatHappened) }
    var whyItHappened by remember(shortId, eightPart.whyItHappened) { mutableStateOf(eightPart.whyItHappened) }
    var howItHappened by remember(shortId, eightPart.howItHappened) { mutableStateOf(eightPart.howItHappened) }
    var deepExplanation by remember(shortId, eightPart.deepExplanation) { mutableStateOf(eightPart.deepExplanation) }
    var whatHappensNext by remember(shortId, eightPart.whatHappensNext) { mutableStateOf(eightPart.whatHappensNext) }
    var conclusion by remember(shortId, eightPart.conclusion) { mutableStateOf(eightPart.conclusion) }

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Text(
            text = "8-Part Investigative Documentary Script",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Edit each broadcast chapter individually. Saving updates the master narration body and captions.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        val parts = listOf(
            Triple("A. Opening Hook (5–15s Curiosity)", openingHook) { v: String -> openingHook = v },
            Triple("B. Introduction (People, Place, Stakes)", introduction) { v: String -> introduction = v },
            Triple("C. What Happened? (Chronological Facts)", whatHappened) { v: String -> whatHappened = v },
            Triple("D. Why Did It Happen? (Causes & Context)", whyItHappened) { v: String -> whyItHappened = v },
            Triple("E. How Did It Happen? (Sequence & Examples)", howItHappened) { v: String -> howItHappened = v },
            Triple("F. Deep Explanation (Impact & Perspectives)", deepExplanation) { v: String -> deepExplanation = v },
            Triple("G. What Happens Next? (Confirmed vs Open)", whatHappensNext) { v: String -> whatHappensNext = v },
            Triple("H. Conclusion (Takeaway & Viewer Question)", conclusion) { v: String -> conclusion = v }
        )

        parts.forEachIndexed { idx, (label, value, onChange) ->
            OutlinedTextField(
                value = value,
                onValueChange = onChange,
                label = { Text(label) },
                minLines = 2,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(value)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("eight_part_field_$idx")
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = { onSaveSnapshot("8-Part Manual Edit") },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_eight_part_snapshot_button")
            ) {
                Icon(Icons.Filled.History, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Snapshot")
            }
            Button(
                onClick = {
                    onSaveEightPart(
                        StructuredEightPartScript(
                            openingHook = openingHook.trim(),
                            introduction = introduction.trim(),
                            whatHappened = whatHappened.trim(),
                            whyItHappened = whyItHappened.trim(),
                            howItHappened = howItHappened.trim(),
                            deepExplanation = deepExplanation.trim(),
                            whatHappensNext = whatHappensNext.trim(),
                            conclusion = conclusion.trim()
                        )
                    )
                },
                modifier = Modifier
                    .weight(1.3f)
                    .height(48.dp)
                    .testTag("save_eight_part_script_button")
            ) {
                Icon(Icons.Filled.Save, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save 8-Part Script")
            }
        }
    }
}

@Composable
fun StoryboardDirectorSection(
    workspace: ProjectWorkspaceData,
    isGenerating: Boolean,
    onGenerateStoryboard: () -> Unit,
    onApproveStoryboard: (Boolean) -> Unit,
    onUpdateScene: (StoryboardScene) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "AI Visual Storyboard (${workspace.storyboard.size} scenes)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Assign photos, 2D motion, 3D radar maps, or PowerPoint slides per beat.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        Button(
            onClick = onGenerateStoryboard,
            enabled = !isGenerating,
            colors = ButtonDefaults.buttonColors(containerColor = VoiceCyan, contentColor = Color(0xFF06161C)),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("generate_storyboard_button")
        ) {
            if (isGenerating) {
                CircularProgressIndicator(
                    modifier = Modifier.size(18.dp),
                    color = Color(0xFF06161C),
                    strokeWidth = 2.dp
                )
                Spacer(Modifier.width(8.dp))
                Text("Directing Scenes & Slides…")
            } else {
                Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text(if (workspace.storyboard.isEmpty()) "AI Auto-Build Storyboard & Slides" else "Regenerate AI Storyboard")
            }
        }

        if (workspace.storyboard.isNotEmpty()) {
            Surface(
                color = if (workspace.storyboardApproved) StudioGreen.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            Icons.Filled.CheckCircle,
                            contentDescription = null,
                            tint = if (workspace.storyboardApproved) StudioGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = if (workspace.storyboardApproved) "Storyboard Approved for Export" else "Approve Storyboard Before Render",
                            style = MaterialTheme.typography.labelLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    }
                    Switch(
                        checked = workspace.storyboardApproved,
                        onCheckedChange = onApproveStoryboard,
                        modifier = Modifier.testTag("approve_storyboard_switch")
                    )
                }
            }

            workspace.storyboard.forEachIndexed { idx, scene ->
                var localNarration by remember(scene.id, scene.narrationText) { mutableStateOf(scene.narrationText) }
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "SCENE ${scene.sceneNumber} • ${(scene.durationMs / 1000f).let { String.format("%.1fs", it) }}",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = CaptionAmber
                            )
                            Text(
                                text = scene.visualType.label,
                                style = MaterialTheme.typography.labelSmall,
                                color = VoiceCyan
                            )
                        }

                        OutlinedTextField(
                            value = localNarration,
                            onValueChange = {
                                localNarration = it
                                onUpdateScene(scene.copy(narrationText = it))
                            },
                            label = { Text("Scene Narration") },
                            minLines = 2,
                            maxLines = 4,
                            textStyle = MaterialTheme.typography.bodySmall.copy(fontFamily = scriptFontFamilyFor(localNarration)),
                            modifier = Modifier.fillMaxWidth()
                        )

                        Text(
                            text = "Duration: ${(scene.durationMs / 1000f).let { String.format("%.1fs", it) }}",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Slider(
                            value = (scene.durationMs / 1000f).coerceIn(2f, 25f),
                            onValueChange = { sec ->
                                onUpdateScene(scene.copy(durationMs = (sec * 1000f).toLong()))
                            },
                            valueRange = 2f..25f
                        )

                        Text("Visual Type", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            StoryboardVisualType.entries.forEach { vt ->
                                FilterChip(
                                    selected = scene.visualType == vt,
                                    onClick = { onUpdateScene(scene.copy(visualType = vt)) },
                                    label = { Text(vt.label) }
                                )
                            }
                        }

                        Text("Image Position", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            ImagePositionMode.entries.forEach { pos ->
                                FilterChip(
                                    selected = scene.imagePosition == pos,
                                    onClick = { onUpdateScene(scene.copy(imagePosition = pos)) },
                                    label = { Text(pos.label) }
                                )
                            }
                        }

                        Text("Camera Motion & Transition", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            SceneMotion.entries.forEach { cm ->
                                FilterChip(
                                    selected = scene.cameraMotion == cm,
                                    onClick = { onUpdateScene(scene.copy(cameraMotion = cm)) },
                                    label = { Text(cm.label) }
                                )
                            }
                            TransitionStyle.entries.forEach { tr ->
                                FilterChip(
                                    selected = scene.transition == tr,
                                    onClick = { onUpdateScene(scene.copy(transition = tr)) },
                                    label = { Text("Trans: ${tr.label}") }
                                )
                            }
                        }

                        if (workspace.slides.isNotEmpty()) {
                            Text("Link Presentation Slide", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurface)
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                FilterChip(
                                    selected = scene.slideId.isBlank(),
                                    onClick = { onUpdateScene(scene.copy(slideId = "")) },
                                    label = { Text("None") }
                                )
                                workspace.slides.forEachIndexed { sIdx, slide ->
                                    FilterChip(
                                        selected = scene.slideId == slide.id,
                                        onClick = { onUpdateScene(scene.copy(slideId = slide.id)) },
                                        label = { Text("S${sIdx + 1}: ${slide.title.take(14)}") }
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Show 'AI Reconstruction' badge",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.weight(1f)
                            )
                            Switch(
                                checked = scene.isAiReconstruction,
                                onCheckedChange = { onUpdateScene(scene.copy(isAiReconstruction = it)) },
                                modifier = Modifier.testTag("scene_ai_badge_switch_$idx")
                            )
                        }
                    }
                }
            }
        } else {
            StudioEmptyState(
                icon = Icons.Filled.Movie,
                title = "No storyboard generated yet",
                subtitle = "Tap AI Auto-Build Storyboard above to break your script into timed camera shots and animated info cards."
            )
        }
    }
}

@Composable
fun PresentationSlidesSection(
    shortId: String,
    slides: List<PresentationSlide>,
    onUpsertSlide: (PresentationSlide) -> Unit,
    onDeleteSlide: (String) -> Unit
) {
    val context = LocalContext.current
    val displayTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull() ?: Typeface.DEFAULT_BOLD
    }
    val bodyTypeface = remember(context) {
        runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull() ?: Typeface.DEFAULT
    }
    val tamilTypeface = remember(context, bodyTypeface) {
        runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull() ?: bodyTypeface
    }

    var selectedIdx by remember(shortId, slides.size) { mutableIntStateOf(0) }
    val activeSlide = slides.getOrNull(selectedIdx) ?: PresentationSlide(
        id = "slide_${System.currentTimeMillis()}",
        slideType = SlideType.NEWS,
        title = "Key Headline Breakdown",
        points = listOf("Verified update point 1", "Verified update point 2"),
        dataLabels = listOf("2024", "2025", "2026"),
        dataValues = listOf(42f, 68f, 94f)
    )

    var editType by remember(activeSlide.id) { mutableStateOf(activeSlide.slideType) }
    var editTitle by remember(activeSlide.id) { mutableStateOf(activeSlide.title) }
    var editPointsText by remember(activeSlide.id) { mutableStateOf(activeSlide.points.joinToString("\n")) }
    var editLabelsText by remember(activeSlide.id) { mutableStateOf(activeSlide.dataLabels.joinToString(", ")) }
    var editValuesText by remember(activeSlide.id) { mutableStateOf(activeSlide.dataValues.joinToString(", ") { it.toInt().toString() }) }
    var editLeftLabel by remember(activeSlide.id) { mutableStateOf(activeSlide.leftLabel) }
    var editRightLabel by remember(activeSlide.id) { mutableStateOf(activeSlide.rightLabel) }
    var editLocation by remember(activeSlide.id) { mutableStateOf(activeSlide.locationLabel) }

    val draftSlide = remember(
        activeSlide.id, editType, editTitle, editPointsText,
        editLabelsText, editValuesText, editLeftLabel, editRightLabel, editLocation
    ) {
        PresentationSlide(
            id = activeSlide.id,
            slideType = editType,
            title = editTitle.ifBlank { "Untitled Slide" },
            points = editPointsText.lines().map { it.trim() }.filter { it.isNotBlank() },
            dataLabels = editLabelsText.split(",").map { it.trim() }.filter { it.isNotBlank() },
            dataValues = editValuesText.split(",").mapNotNull { it.trim().toFloatOrNull() },
            leftLabel = editLeftLabel.ifBlank { "Before" },
            rightLabel = editRightLabel.ifBlank { "After" },
            locationLabel = editLocation,
            accentHex = activeSlide.accentHex
        )
    }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "PowerPoint & Infographic Slides (${slides.size})",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Charts, comparisons, maps & timelines rendered directly into your MP4 video.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = {
                    val fresh = PresentationSlide(
                        id = "slide_${System.currentTimeMillis()}",
                        slideType = SlideType.KEY_POINTS,
                        title = "Key Takeaways",
                        points = listOf("Point 1", "Point 2", "Point 3"),
                        dataLabels = listOf("Q1", "Q2", "Q3"),
                        dataValues = listOf(40f, 70f, 90f)
                    )
                    onUpsertSlide(fresh)
                    selectedIdx = slides.size
                },
                modifier = Modifier
                    .height(48.dp)
                    .testTag("new_presentation_slide_button")
            ) {
                Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(4.dp))
                Text("New")
            }
        }

        if (slides.isNotEmpty()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                slides.forEachIndexed { idx, s ->
                    FilterChip(
                        selected = idx == selectedIdx,
                        onClick = { selectedIdx = idx },
                        label = { Text("S${idx + 1}: ${s.slideType.label}") }
                    )
                }
            }
        }

        // Live Miniature Canvas Preview using the exact PresentationSlideEngine!
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(16f / 9f)
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xFF0B0E14))
                .padding(8.dp)
        ) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawIntoCanvas { canvas ->
                    PresentationSlideEngine.drawSlide(
                        canvas = canvas.nativeCanvas,
                        bounds = RectF(0f, 0f, size.width, size.height),
                        slide = draftSlide,
                        progress = 1f,
                        displayTypeface = displayTypeface,
                        bodyTypeface = bodyTypeface,
                        tamilTypeface = tamilTypeface
                    )
                }
            }
        }

        Text("Slide Template", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurface)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            SlideType.entries.forEach { st ->
                FilterChip(
                    selected = editType == st,
                    onClick = { editType = st },
                    label = { Text(st.label) }
                )
            }
        }

        OutlinedTextField(
            value = editTitle,
            onValueChange = { editTitle = it },
            label = { Text("Slide Headline") },
            singleLine = true,
            textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(editTitle)),
            modifier = Modifier.fillMaxWidth()
        )

        if (editType == SlideType.BAR_CHART || editType == SlideType.PIE_CHART) {
            OutlinedTextField(
                value = editLabelsText,
                onValueChange = { editLabelsText = it },
                label = { Text("Chart Labels (comma-separated)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
            OutlinedTextField(
                value = editValuesText,
                onValueChange = { editValuesText = it },
                label = { Text("Chart Values (comma-separated numbers)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            OutlinedTextField(
                value = editPointsText,
                onValueChange = { editPointsText = it },
                label = { Text("Bullet Points / Timeline Steps (one per line)") },
                minLines = 3,
                maxLines = 5,
                textStyle = MaterialTheme.typography.bodyMedium.copy(fontFamily = scriptFontFamilyFor(editPointsText)),
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (editType == SlideType.COMPARISON || editType == SlideType.BEFORE_AFTER) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = editLeftLabel,
                    onValueChange = { editLeftLabel = it },
                    label = { Text("Left Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
                OutlinedTextField(
                    value = editRightLabel,
                    onValueChange = { editRightLabel = it },
                    label = { Text("Right Label") },
                    singleLine = true,
                    modifier = Modifier.weight(1f)
                )
            }
        }

        if (editType == SlideType.MAP_PIN) {
            OutlinedTextField(
                value = editLocation,
                onValueChange = { editLocation = it },
                label = { Text("Map Location Pin (e.g. Chennai, India)") },
                singleLine = true,
                modifier = Modifier.fillMaxWidth()
            )
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (slides.any { it.id == activeSlide.id }) {
                IconButton(
                    onClick = {
                        onDeleteSlide(activeSlide.id)
                        selectedIdx = (selectedIdx - 1).coerceAtLeast(0)
                    },
                    modifier = Modifier.testTag("delete_presentation_slide_button")
                ) {
                    Icon(Icons.Filled.Delete, contentDescription = "Delete slide", tint = MaterialTheme.colorScheme.error)
                }
            }
            Button(
                onClick = { onUpsertSlide(draftSlide) },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("save_presentation_slide_button")
            ) {
                Icon(Icons.Filled.ViewCarousel, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Save Slide to Project")
            }
        }
    }
}

@Composable
fun ImportedVideoSection(
    workspace: ProjectWorkspaceData,
    isAnalyzing: Boolean,
    onPickVideo: () -> Unit,
    onUpdateVideoEdits: (Long, Long, Int, String) -> Unit,
    onAnalyzeVideo: () -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(
            text = "Import & Edit Existing Video Clip",
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Your original clip is preserved safely — trim, rotate, crop and get AI editing & copyright suggestions non-destructively.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )

        OutlinedButton(
            onClick = onPickVideo,
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("pick_imported_video_button")
        ) {
            Icon(Icons.Filled.VideoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(Modifier.width(8.dp))
            Text(
                if (workspace.importedVideoFileName.isBlank()) "Pick Existing Video Clip (MP4)"
                else "Replace Imported Clip (${workspace.importedVideoFileName.take(22)})"
            )
        }

        if (workspace.importedVideoFileName.isNotBlank()) {
            val totalDur = (workspace.videoAudit?.durationMs ?: workspace.importedVideoTrimEndMs).coerceAtLeast(1000L)
            val dims = workspace.videoAudit?.let { "${it.width}×${it.height} • ${it.durationMs / 1000}s" } ?: "${totalDur / 1000}s"

            Surface(
                color = MaterialTheme.colorScheme.surface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = "Original Clip: $dims • Rotation ${workspace.importedVideoRotateDeg}° • Crop ${workspace.importedVideoCropMode}",
                        style = MaterialTheme.typography.labelLarge,
                        color = VoiceCyan
                    )

                    Text(
                        text = "Trim Start: ${workspace.importedVideoTrimStartMs / 1000}s  •  Trim End: ${workspace.importedVideoTrimEndMs.coerceAtLeast(workspace.importedVideoTrimStartMs + 300L) / 1000}s",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Slider(
                        value = workspace.importedVideoTrimStartMs.toFloat().coerceIn(0f, (totalDur - 500L).coerceAtLeast(100L).toFloat()),
                        onValueChange = { start ->
                            val s = start.toLong()
                            val e = workspace.importedVideoTrimEndMs.coerceAtLeast(s + 500L)
                            onUpdateVideoEdits(s, e, workspace.importedVideoRotateDeg, workspace.importedVideoCropMode)
                        },
                        valueRange = 0f..(totalDur - 500L).coerceAtLeast(500L).toFloat()
                    )
                    Slider(
                        value = workspace.importedVideoTrimEndMs.coerceAtLeast(500L).toFloat().coerceIn(500f, totalDur.toFloat()),
                        onValueChange = { end ->
                            val e = end.toLong().coerceAtLeast(workspace.importedVideoTrimStartMs + 500L)
                            onUpdateVideoEdits(workspace.importedVideoTrimStartMs, e, workspace.importedVideoRotateDeg, workspace.importedVideoCropMode)
                        },
                        valueRange = 500f..totalDur.toFloat().coerceAtLeast(1000f)
                    )

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        OutlinedButton(
                            onClick = {
                                onUpdateVideoEdits(
                                    workspace.importedVideoTrimStartMs,
                                    workspace.importedVideoTrimEndMs,
                                    (workspace.importedVideoRotateDeg + 90) % 360,
                                    workspace.importedVideoCropMode
                                )
                            },
                            modifier = Modifier
                                .height(48.dp)
                                .testTag("rotate_imported_video_button")
                        ) {
                            Icon(Icons.Filled.RotateRight, contentDescription = "Rotate 90 degrees")
                            Spacer(Modifier.width(4.dp))
                            Text("${workspace.importedVideoRotateDeg}°")
                        }

                        listOf("FILL", "FIT").forEach { mode ->
                            FilterChip(
                                selected = workspace.importedVideoCropMode == mode,
                                onClick = {
                                    onUpdateVideoEdits(
                                        workspace.importedVideoTrimStartMs,
                                        workspace.importedVideoTrimEndMs,
                                        workspace.importedVideoRotateDeg,
                                        mode
                                    )
                                },
                                label = { Text("Crop: $mode") }
                            )
                        }
                    }

                    Button(
                        onClick = onAnalyzeVideo,
                        enabled = !isAnalyzing,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("analyze_imported_video_button")
                    ) {
                        if (isAnalyzing) {
                            CircularProgressIndicator(
                                modifier = Modifier.size(18.dp),
                                color = MaterialTheme.colorScheme.onPrimary,
                                strokeWidth = 2.dp
                            )
                            Spacer(Modifier.width(8.dp))
                            Text("Analyzing Clip with Gemini…")
                        } else {
                            Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("AI Editorial & Copyright Review")
                        }
                    }
                }
            }

            workspace.videoAudit?.let { audit ->
                if (audit.suggestions.isNotEmpty() || audit.pacingNote.isNotBlank() || audit.copyrightConcern.isNotBlank()) {
                    Card(
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text("AI Video Review Suggestions", style = MaterialTheme.typography.titleSmall, color = CaptionAmber)
                            audit.suggestions.forEach { tip ->
                                Text("• $tip", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                            }
                            if (audit.trimRecommendation.isNotBlank()) {
                                Text("Trim: ${audit.trimRecommendation}", style = MaterialTheme.typography.labelMedium, color = VoiceCyan)
                            }
                            if (audit.pacingNote.isNotBlank()) {
                                Text("Pacing: ${audit.pacingNote}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (audit.subtitleFixes.isNotBlank()) {
                                Text("Subtitles: ${audit.subtitleFixes}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (audit.audioImprovement.isNotBlank()) {
                                Text("Audio: ${audit.audioImprovement}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            if (audit.copyrightConcern.isNotBlank()) {
                                Text("Copyright Note: ${audit.copyrightConcern}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
    }
}
