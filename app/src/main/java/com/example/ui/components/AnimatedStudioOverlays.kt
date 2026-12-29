package com.example.ui.components

import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.SystemUpdate
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.BuildConfig
import com.example.data.AppReleaseInfo
import com.example.data.AppUpdateInstallStatus
import com.example.data.AppUpdateService
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.VoiceCyan
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

@Composable
fun AnimatedLauncherSplash(
    onFinished: () -> Unit
) {
    val revealScale = remember { Animatable(0.72f) }
    val revealAlpha = remember { Animatable(0f) }
    var showSubtitle by remember { mutableStateOf(false) }

    val infinite = rememberInfiniteTransition(label = "launcher_motion")
    val ringProgress by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1900, easing = LinearEasing), RepeatMode.Restart),
        label = "radar_ring"
    )
    val sweepAngle by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "reel_spin"
    )
    val eqPhase by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 6.283f,
        animationSpec = infiniteRepeatable(tween(900, easing = LinearEasing), RepeatMode.Restart),
        label = "eq_wave"
    )

    LaunchedEffect(Unit) {
        revealAlpha.animateTo(1f, animationSpec = tween(420, easing = FastOutSlowInEasing))
        revealScale.animateTo(1f, animationSpec = spring(dampingRatio = 0.65f, stiffness = 260f))
        showSubtitle = true
        delay(1650L)
        onFinished()
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(Color(0xFF1F1218), StudioObsidian, Color(0xFF06080D)),
                    radius = 900f
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding()
    ) {
        // Fullscreen broadcast radar + rotating aperture reel
        Canvas(modifier = Modifier.fillMaxSize()) {
            val center = Offset(size.width / 2f, size.height * 0.44f)
            val baseRadius = minOf(size.width, size.height) * 0.16f

            for (i in 0..2) {
                val p = (ringProgress + i * 0.33f) % 1f
                drawCircle(
                    color = BroadcastRed.copy(alpha = (1f - p) * 0.32f),
                    radius = baseRadius * (0.9f + p * 2.1f),
                    center = center,
                    style = Stroke(width = 3f)
                )
            }

            // Rotating newsreel arc segments
            val arcRadius = baseRadius * 1.05f
            val arcTopLeft = Offset(center.x - arcRadius, center.y - arcRadius)
            val arcSize = Size(arcRadius * 2f, arcRadius * 2f)
            drawArc(
                color = CaptionAmber,
                startAngle = sweepAngle,
                sweepAngle = 72f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 8f, cap = StrokeCap.Round)
            )
            drawArc(
                color = VoiceCyan,
                startAngle = sweepAngle + 140f,
                sweepAngle = 60f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 6f, cap = StrokeCap.Round)
            )
            drawArc(
                color = BroadcastRed,
                startAngle = sweepAngle + 250f,
                sweepAngle = 55f,
                useCenter = false,
                topLeft = arcTopLeft,
                size = arcSize,
                style = Stroke(width = 8f, cap = StrokeCap.Round)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 48.dp)
                .scale(revealScale.value)
                .alpha(revealAlpha.value),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(86.dp)
                    .clip(CircleShape)
                    .background(BroadcastRed.copy(alpha = 0.2f))
                    .border(2.dp, BroadcastRed.copy(alpha = 0.85f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.PlayArrow,
                    contentDescription = "NewsReel Studio logo",
                    tint = InkPrimary,
                    modifier = Modifier.size(46.dp)
                )
            }

            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Text(
                    text = "NEWSREEL STUDIO",
                    style = MaterialTheme.typography.displaySmall.copy(
                        fontWeight = FontWeight.ExtraBold,
                        letterSpacing = 2.sp
                    ),
                    color = InkPrimary,
                    textAlign = TextAlign.Center
                )
                Spacer(Modifier.height(6.dp))
                AnimatedVisibility(
                    visible = showSubtitle,
                    enter = fadeIn(tween(350)) + scaleIn(initialScale = 0.9f)
                ) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            text = "தமிழ் • ENGLISH • LIVE AI NEWSROOM",
                            style = MaterialTheme.typography.labelLarge,
                            color = CaptionAmber,
                            letterSpacing = 1.2.sp
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "v${BuildConfig.VERSION_NAME} • Broadcast Edition",
                            style = MaterialTheme.typography.labelSmall,
                            color = InkSecondary
                        )
                    }
                }
            }
        }

        // Animated audio equalizer bars at bottom
        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 36.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Canvas(
                modifier = Modifier
                    .width(180.dp)
                    .height(28.dp)
            ) {
                val count = 18
                val step = size.width / count
                for (i in 0 until count) {
                    val hRatio = (0.2f + 0.8f * abs(sin(eqPhase + i * 0.55f))).coerceIn(0.18f, 1f)
                    val barH = size.height * hRatio
                    val color = when {
                        i % 3 == 0 -> BroadcastRed
                        i % 3 == 1 -> CaptionAmber
                        else -> VoiceCyan
                    }
                    drawRoundRect(
                        color = color,
                        topLeft = Offset(i * step + 2f, (size.height - barH) / 2f),
                        size = Size(step * 0.55f, barH),
                        cornerRadius = androidx.compose.ui.geometry.CornerRadius(6f, 6f)
                    )
                }
            }

            TextButton(
                onClick = onFinished,
                modifier = Modifier.testTag("skip_intro_splash_button")
            ) {
                Text("Skip Intro", color = InkSecondary)
            }
        }
    }
}

@Composable
fun InAppUpdateDialog(
    isChecking: Boolean,
    releaseInfo: AppReleaseInfo?,
    errorMessage: String?,
    installStatus: AppUpdateInstallStatus,
    onStartUpdate: (AppReleaseInfo) -> Unit,
    onCancelUpdate: () -> Unit,
    onClearInstallStatus: () -> Unit,
    onCheckAgain: () -> Unit,
    onDismiss: () -> Unit,
    onNotify: (String) -> Unit
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    // When returning from Settings after enabling "Install unknown apps", clear the prompt cleanly.
    DisposableEffect(lifecycleOwner, installStatus) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME &&
                installStatus is AppUpdateInstallStatus.NeedsInstallPermission &&
                AppUpdateService.canRequestPackageInstalls(context)
            ) {
                onClearInstallStatus()
                onNotify("Update permission enabled — tap Update App Now.")
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val infinite = rememberInfiniteTransition(label = "update_anim")
    val pulse by infinite.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(1500, easing = LinearEasing), RepeatMode.Restart),
        label = "update_pulse"
    )
    val floatOffset by infinite.animateFloat(
        initialValue = -4f,
        targetValue = 4f,
        animationSpec = infiniteRepeatable(tween(850, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "icon_float"
    )

    Dialog(
        onDismissRequest = {
            if (!installStatus.isBusy) onDismiss()
        },
        properties = DialogProperties(
            usePlatformDefaultWidth = false,
            dismissOnBackPress = !installStatus.isBusy,
            dismissOnClickOutside = !installStatus.isBusy
        )
    ) {
        Surface(
            color = MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(26.dp),
            tonalElevation = 8.dp,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 20.dp)
                .border(1.dp, BroadcastRed.copy(alpha = 0.35f), RoundedCornerShape(26.dp))
        ) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Animated Hero Header Banner
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(148.dp)
                        .background(
                            Brush.verticalGradient(
                                listOf(Color(0xFF2B1218), Color(0xFF141824))
                            )
                        )
                ) {
                    Canvas(modifier = Modifier.fillMaxSize()) {
                        val center = Offset(size.width / 2f, size.height * 0.52f)
                        for (i in 0..2) {
                            val p = (pulse + i * 0.33f) % 1f
                            drawCircle(
                                color = (if (releaseInfo?.hasUpdate == true) StudioGreen else VoiceCyan)
                                    .copy(alpha = (1f - p) * 0.38f),
                                radius = 42f + p * 115f,
                                center = center,
                                style = Stroke(width = 3f)
                            )
                        }
                    }

                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .padding(6.dp)
                            .testTag("update_dialog_close_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = "Close update window", tint = InkPrimary)
                    }

                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .padding(top = (8f + floatOffset).dp)
                            .size(66.dp)
                            .clip(CircleShape)
                            .background(
                                if (releaseInfo?.hasUpdate == true) StudioGreen.copy(alpha = 0.22f)
                                else VoiceCyan.copy(alpha = 0.2f)
                            )
                            .border(
                                2.dp,
                                if (releaseInfo?.hasUpdate == true) StudioGreen else VoiceCyan,
                                CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = if (releaseInfo?.hasUpdate == true) Icons.Filled.SystemUpdate
                            else if (errorMessage != null) Icons.Filled.Refresh
                            else Icons.Filled.CheckCircle,
                            contentDescription = "App update status",
                            tint = InkPrimary,
                            modifier = Modifier.size(34.dp)
                        )
                    }
                }

                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp, vertical = 18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = when {
                            isChecking -> "Checking for Updates…"
                            installStatus is AppUpdateInstallStatus.Streaming -> "Updating App…"
                            installStatus is AppUpdateInstallStatus.Committing ||
                                installStatus is AppUpdateInstallStatus.AwaitingUserConfirmation -> "Opening Installer…"
                            installStatus is AppUpdateInstallStatus.Success -> "Update Installed!"
                            installStatus is AppUpdateInstallStatus.NeedsInstallPermission -> "Allow App Updates"
                            errorMessage != null -> "Update Check Unavailable"
                            releaseInfo?.hasUpdate == true -> "New Update Available!"
                            else -> "You're Up to Date"
                        },
                        style = MaterialTheme.typography.headlineSmall,
                        color = InkPrimary,
                        textAlign = TextAlign.Center
                    )

                    if (isChecking) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(999.dp)),
                            color = BroadcastRed,
                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                        )
                        Text(
                            text = "Contacting GitHub Releases for NewsReel Studio…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                    } else if (errorMessage != null) {
                        Text(
                            text = errorMessage,
                            style = MaterialTheme.typography.bodyMedium,
                            color = InkSecondary,
                            textAlign = TextAlign.Center
                        )
                        OutlinedButton(
                            onClick = onCheckAgain,
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(48.dp)
                                .testTag("update_retry_button")
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text("Check Again")
                        }
                    } else if (releaseInfo != null) {
                        Surface(
                            color = MaterialTheme.colorScheme.surfaceContainer,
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
                                Column {
                                    Text("Installed", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                    Text("v${releaseInfo.currentVersion}", style = MaterialTheme.typography.titleMedium, color = InkPrimary)
                                }
                                Text("→", color = CaptionAmber, style = MaterialTheme.typography.titleLarge)
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Latest", style = MaterialTheme.typography.labelSmall, color = InkSecondary)
                                    Text(
                                        text = releaseInfo.latestTag,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = if (releaseInfo.hasUpdate) StudioGreen else VoiceCyan
                                    )
                                }
                            }
                        }

                        if (releaseInfo.publishedDate.isNotBlank() || releaseInfo.apkSizeMb > 0.0) {
                            val meta = buildList {
                                if (releaseInfo.publishedDate.isNotBlank()) add("Released ${releaseInfo.publishedDate}")
                                if (releaseInfo.apkSizeMb > 0.0) add("${String.format("%.1f", releaseInfo.apkSizeMb)} MB APK")
                            }.joinToString(" • ")
                            Text(meta, style = MaterialTheme.typography.labelMedium, color = CaptionAmber)
                        }

                        AnimatedVisibility(visible = releaseInfo.releaseNotes.isNotBlank(), enter = fadeIn()) {
                            Surface(
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(max = 150.dp)
                            ) {
                                Text(
                                    text = releaseInfo.releaseNotes,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkSecondary,
                                    modifier = Modifier
                                        .verticalScroll(rememberScrollState())
                                        .padding(12.dp)
                                )
                            }
                        }

                        if (releaseInfo.hasUpdate) {
                            when (installStatus) {
                                is AppUpdateInstallStatus.Streaming -> {
                                    val downloadedMb = installStatus.bytesDownloaded / (1024.0 * 1024.0)
                                    val totalMb = installStatus.totalBytes / (1024.0 * 1024.0)
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        if (installStatus.percent in 0..100 && installStatus.totalBytes > 0L) {
                                            LinearProgressIndicator(
                                                progress = { installStatus.percent / 100f },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                                color = StudioGreen,
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                            Text(
                                                text = "Streaming directly: ${String.format("%.1f", downloadedMb)} / ${String.format("%.1f", totalMb)} MB (${installStatus.percent}%)",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = StudioGreen,
                                                textAlign = TextAlign.Center
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(8.dp)
                                                    .clip(RoundedCornerShape(999.dp)),
                                                color = StudioGreen,
                                                trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                            )
                                            Text(
                                                text = "Streaming directly: ${String.format("%.1f", downloadedMb)} MB…",
                                                style = MaterialTheme.typography.labelMedium,
                                                color = StudioGreen,
                                                textAlign = TextAlign.Center
                                            )
                                        }
                                        Text(
                                            text = "No APK file is saved to your Downloads or Files.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                        OutlinedButton(
                                            onClick = onCancelUpdate,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(48.dp)
                                                .testTag("cancel_update_button")
                                        ) {
                                            Text("Cancel Update")
                                        }
                                    }
                                }

                                is AppUpdateInstallStatus.Committing,
                                is AppUpdateInstallStatus.AwaitingUserConfirmation -> {
                                    Column(
                                        modifier = Modifier.fillMaxWidth(),
                                        verticalArrangement = Arrangement.spacedBy(8.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally
                                    ) {
                                        LinearProgressIndicator(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(8.dp)
                                                .clip(RoundedCornerShape(999.dp)),
                                            color = VoiceCyan,
                                            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest
                                        )
                                        Text(
                                            text = "Tap Update when Android asks for confirmation.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }

                                is AppUpdateInstallStatus.NeedsInstallPermission -> {
                                    Surface(
                                        color = CaptionAmber.copy(alpha = 0.14f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Allow NewsReel Studio to install updates once so updates apply directly without saving APK files.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                    Button(
                                        onClick = {
                                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                                runCatching {
                                                    val intent = Intent(
                                                        Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                                                        Uri.parse("package:${context.packageName}")
                                                    )
                                                    context.startActivity(intent)
                                                }.onFailure {
                                                    onNotify("Open Settings > Install unknown apps for NewsReel Studio.")
                                                }
                                            } else {
                                                onStartUpdate(releaseInfo)
                                            }
                                        },
                                        colors = ButtonDefaults.buttonColors(containerColor = CaptionAmber, contentColor = Color(0xFF141006)),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(50.dp)
                                            .testTag("grant_update_permission_button")
                                    ) {
                                        Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(Modifier.width(8.dp))
                                        Text("Allow App Updates")
                                    }
                                }

                                is AppUpdateInstallStatus.Success -> {
                                    Surface(
                                        color = StudioGreen.copy(alpha = 0.18f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "NewsReel Studio updated successfully!",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = StudioGreen,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                }

                                is AppUpdateInstallStatus.Failed -> {
                                    Surface(
                                        color = BroadcastRed.copy(alpha = 0.15f),
                                        shape = RoundedCornerShape(12.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = installStatus.message,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkPrimary,
                                            textAlign = TextAlign.Center,
                                            modifier = Modifier.padding(12.dp)
                                        )
                                    }
                                    if (releaseInfo.hasDirectApk) {
                                        Button(
                                            onClick = { onStartUpdate(releaseInfo) },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = Color(0xFF061009)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("download_update_button")
                                        ) {
                                            Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Retry Update")
                                        }
                                    }
                                }

                                AppUpdateInstallStatus.Idle -> {
                                    if (releaseInfo.hasDirectApk) {
                                        Button(
                                            onClick = { onStartUpdate(releaseInfo) },
                                            colors = ButtonDefaults.buttonColors(containerColor = StudioGreen, contentColor = Color(0xFF061009)),
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("download_update_button")
                                        ) {
                                            Icon(Icons.Filled.SystemUpdate, contentDescription = null, modifier = Modifier.size(18.dp))
                                            Spacer(Modifier.width(8.dp))
                                            Text("Update App Now")
                                        }
                                        Text(
                                            text = "Updates directly inside Android — no APK saved in Files.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = InkSecondary,
                                            textAlign = TextAlign.Center
                                        )
                                    } else {
                                        Text(
                                            text = "No direct app update package is attached to this release yet.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = CaptionAmber,
                                            textAlign = TextAlign.Center
                                        )
                                    }
                                }
                            }
                        }

                        if (!installStatus.isBusy) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        if (releaseInfo.releasePageUrl.startsWith("https://")) {
                                            runCatching {
                                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(releaseInfo.releasePageUrl)))
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Releases")
                                }
                                OutlinedButton(
                                    onClick = onCheckAgain,
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(48.dp)
                                        .testTag("check_update_again_button")
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Recheck")
                                }
                            }
                        }
                    }

                    if (installStatus !is AppUpdateInstallStatus.Streaming) {
                        TextButton(
                            onClick = onDismiss,
                            modifier = Modifier.testTag("update_dialog_dismiss_button")
                        ) {
                            Text(
                                when {
                                    installStatus.isBusy -> "Cancel"
                                    releaseInfo?.hasUpdate == true -> "Later"
                                    else -> "Close"
                                },
                                color = InkSecondary
                            )
                        }
                    }
                }
            }
        }
    }
}
