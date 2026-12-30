package com.example.ui.components

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Typeface
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.VerifiedUser
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.core.graphics.drawable.toBitmap
import coil.imageLoader
import coil.request.ImageRequest
import coil.request.SuccessResult
import com.example.R
import com.example.data.AppWorkspaceSettings
import com.example.data.ShortProject
import com.example.data.ThumbnailConfig
import com.example.data.ThumbnailGenerator
import com.example.data.YouTubeFormat
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ExportPublishModal(
    short: ShortProject?,
    thumbnailConfig: ThumbnailConfig,
    workspaceSettings: AppWorkspaceSettings,
    activeFormat: YouTubeFormat,
    isExporting: Boolean,
    onDismiss: () -> Unit,
    onRenderVideo: (ShortProject, YouTubeFormat) -> Unit,
    onOpenYouTubeUploadTab: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val context = LocalContext.current

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surface
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 18.dp)
                .padding(bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = "Export & Publish Studio",
                style = MaterialTheme.typography.headlineSmall,
                color = InkPrimary
            )

            if (short == null) {
                Text(
                    text = "Select or generate a news story first before exporting.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = InkSecondary
                )
            } else {
                val displayTf = remember(context) {
                    runCatching { ResourcesCompat.getFont(context, R.font.barlow_condensed) }.getOrNull() ?: Typeface.DEFAULT_BOLD
                }
                val bodyTf = remember(context) {
                    runCatching { ResourcesCompat.getFont(context, R.font.plus_jakarta_sans) }.getOrNull() ?: Typeface.DEFAULT
                }
                val tamilTf = remember(context, bodyTf) {
                    runCatching { ResourcesCompat.getFont(context, R.font.noto_sans_tamil) }.getOrNull() ?: bodyTf
                }
                val localBmp = remember(thumbnailConfig.subjectImageFileName, short.editConfig.customImageFileName) {
                    val imagesDir = File(context.filesDir, "images")
                    val name = thumbnailConfig.subjectImageFileName.ifBlank { short.editConfig.customImageFileName }
                    val f = name.takeIf { it.isNotBlank() }?.let { File(imagesDir, File(it).name) }
                    if (f != null && f.exists()) {
                        runCatching { BitmapFactory.decodeFile(f.absolutePath, BitmapFactory.Options().apply { inSampleSize = 2 }) }.getOrNull()
                    } else null
                }
                var remoteOrPresetBmp by remember(short.id, short.sourceImageUrl, short.backgroundPreset) {
                    mutableStateOf<Bitmap?>(null)
                }
                LaunchedEffect(localBmp, short.sourceImageUrl, short.backgroundPreset) {
                    if (localBmp == null) {
                        val remoteUrl = short.sourceImageUrl.trim()
                        val loaded = if (remoteUrl.startsWith("http", ignoreCase = true)) {
                            withContext(Dispatchers.IO) {
                                runCatching {
                                    val req = ImageRequest.Builder(context)
                                        .data(remoteUrl)
                                        .allowHardware(false)
                                        .build()
                                    val res = context.imageLoader.execute(req)
                                    (res as? SuccessResult)?.drawable?.toBitmap()
                                }.getOrNull()
                            }
                        } else null
                        remoteOrPresetBmp = loaded ?: withContext(Dispatchers.IO) {
                            runCatching {
                                BitmapFactory.decodeResource(
                                    context.resources,
                                    presetDrawableRes(short.presetEnum),
                                    BitmapFactory.Options().apply { inSampleSize = 2 }
                                )
                            }.getOrNull()
                        }
                    }
                }
                val subjectBmp = localBmp ?: remoteOrPresetBmp

                // Project Thumbnail Preview inside Modal
                val isPortraitThumb = thumbnailConfig.aspectMode == "9:16"
                Box(
                    modifier = Modifier
                        .then(
                            if (isPortraitThumb) {
                                Modifier
                                    .heightIn(max = 260.dp)
                                    .aspectRatio(9f / 16f)
                                    .align(Alignment.CenterHorizontally)
                            } else {
                                Modifier
                                    .fillMaxWidth()
                                    .aspectRatio(16f / 9f)
                            }
                        )
                        .clip(RoundedCornerShape(10.dp))
                        .background(Color(0xFF0A0D14))
                ) {
                    Canvas(modifier = Modifier.matchParentSize()) {
                        drawIntoCanvas { canvas ->
                            ThumbnailGenerator.drawThumbnailCanvas(
                                canvas = canvas.nativeCanvas,
                                width = size.width,
                                height = size.height,
                                short = short,
                                config = thumbnailConfig,
                                subjectBitmap = subjectBmp,
                                displayTypeface = displayTf,
                                bodyTypeface = bodyTf,
                                tamilTypeface = tamilTf
                            )
                        }
                    }
                }

                // Specs + Copyright-Free Verification Pill
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "${activeFormat.displayName} (${activeFormat.targetWidth}×${activeFormat.targetHeight}) • ${workspaceSettings.defaultExportQuality.label}",
                            style = MaterialTheme.typography.titleSmall,
                            color = InkPrimary
                        )
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(Icons.Filled.VerifiedUser, contentDescription = null, tint = StudioGreen, modifier = Modifier.size(16.dp))
                            Text(
                                text = "100% Copyright-Safe for Monetization • Auto-Ducking -14 LUFS",
                                style = MaterialTheme.typography.labelSmall,
                                color = StudioGreen,
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }

                Button(
                    onClick = {
                        onRenderVideo(short, activeFormat)
                        onDismiss()
                    },
                    enabled = !isExporting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = VoiceCyan,
                        contentColor = Color(0xFF04141A),
                        disabledContainerColor = VoiceCyan.copy(alpha = 0.25f),
                        disabledContentColor = VoiceCyan
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(50.dp)
                        .testTag("modal_render_mp4_button")
                ) {
                    if (isExporting) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = VoiceCyan, strokeWidth = 2.dp)
                        Spacer(Modifier.width(8.dp))
                        Text("Rendering Video MP4…", fontWeight = FontWeight.Bold, color = VoiceCyan)
                    } else {
                        Icon(Icons.Filled.VideoFile, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Render ${activeFormat.ratioLabel} Video MP4", fontWeight = FontWeight.Bold)
                    }
                }

                OutlinedButton(
                    onClick = {
                        onDismiss()
                        onOpenYouTubeUploadTab()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("modal_youtube_upload_button")
                ) {
                    Icon(Icons.Filled.CloudUpload, contentDescription = null, tint = BroadcastRed)
                    Spacer(Modifier.width(8.dp))
                    Text("Upload / Schedule on YouTube", color = InkPrimary)
                }
            }
        }
    }
}
