package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Send
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.example.data.AccessGateState
import com.example.data.OWNER_ADMIN_EMAIL
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioObsidian
import com.example.ui.theme.VoiceCyan

@Composable
fun AccessApprovalGateScreen(
    userEmail: String,
    userDisplayName: String,
    gateState: AccessGateState,
    isSubmitting: Boolean,
    feedbackMessage: String?,
    onRequestAccess: (String) -> Unit,
    onRefreshStatus: () -> Unit,
    onSignOut: () -> Unit
) {
    var noteInput by remember {
        mutableStateOf(
            when (gateState) {
                is AccessGateState.Pending -> gateState.request.note
                is AccessGateState.Rejected -> gateState.request.note
                else -> ""
            }
        )
    }

    val isLoading = gateState is AccessGateState.Loading
    val isPending = gateState is AccessGateState.Pending
    val isRejected = gateState is AccessGateState.Rejected
    val isNeedsRequest = gateState is AccessGateState.NeedsRequest
    val isError = gateState is AccessGateState.Error

    val accentColor = when {
        isRejected || isError -> BroadcastRed
        isPending -> CaptionAmber
        else -> VoiceCyan
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xFF151924), StudioObsidian, StudioObsidian)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 480.dp)
                .verticalScroll(rememberScrollState())
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(76.dp)
                    .clip(CircleShape)
                    .background(accentColor.copy(alpha = 0.16f)),
                contentAlignment = Alignment.Center
            ) {
                if (isLoading) {
                    CircularProgressIndicator(
                        color = VoiceCyan,
                        modifier = Modifier.size(34.dp),
                        strokeWidth = 3.dp
                    )
                } else {
                    Icon(
                        imageVector = when {
                            isRejected -> Icons.Filled.Block
                            isPending -> Icons.Filled.HourglassTop
                            else -> Icons.Filled.Lock
                        },
                        contentDescription = "Access approval status",
                        tint = accentColor,
                        modifier = Modifier.size(38.dp)
                    )
                }
            }

            Text(
                text = when {
                    isLoading -> "Checking Access…"
                    isPending -> "Approval Pending"
                    isRejected -> "Access Declined"
                    isError -> "Verification Issue"
                    else -> "Owner Approval Required"
                },
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = InkPrimary,
                textAlign = TextAlign.Center
            )

            Text(
                text = when {
                    isLoading -> "Verifying your account with NewsReel Studio admin…"
                    isPending -> "Your request has been sent to the app owner ($OWNER_ADMIN_EMAIL). This screen unlocks automatically as soon as you are approved."
                    isRejected -> "The owner ($OWNER_ADMIN_EMAIL) has not approved this account yet. You can update your note and send a new request."
                    isError -> (gateState as AccessGateState.Error).message
                    else -> "NewsReel Studio is a private studio app. Request access below so the owner ($OWNER_ADMIN_EMAIL) can approve your Google account."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = InkSecondary,
                textAlign = TextAlign.Center
            )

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
                        Icon(
                            imageVector = Icons.Filled.AdminPanelSettings,
                            contentDescription = null,
                            tint = accentColor
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = userDisplayName.ifBlank { "Google User" },
                                style = MaterialTheme.typography.titleMedium,
                                color = InkPrimary
                            )
                            Text(
                                text = userEmail.ifBlank { "Signed-in account" },
                                style = MaterialTheme.typography.bodySmall,
                                color = VoiceCyan
                            )
                        }
                        if (isPending || isRejected) {
                            Surface(
                                color = accentColor.copy(alpha = 0.18f),
                                shape = RoundedCornerShape(999.dp)
                            ) {
                                Text(
                                    text = if (isPending) "PENDING" else "DECLINED",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accentColor,
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    if (isPending) {
                        val req = (gateState as AccessGateState.Pending).request
                        Text(
                            text = "Requested: ${req.formattedDate()}",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        if (req.note.isNotBlank()) {
                            Text(
                                text = "Your note: \"${req.note}\"",
                                style = MaterialTheme.typography.bodySmall,
                                color = InkSecondary
                            )
                        }
                    }

                    if (isRejected) {
                        val adminNote = (gateState as AccessGateState.Rejected).request.adminNote
                        if (adminNote.isNotBlank()) {
                            Surface(
                                color = BroadcastRed.copy(alpha = 0.12f),
                                shape = RoundedCornerShape(10.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Text(
                                    text = "Admin note: $adminNote",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = InkPrimary,
                                    modifier = Modifier.padding(10.dp)
                                )
                            }
                        }
                    }

                    if (isNeedsRequest || isRejected) {
                        OutlinedTextField(
                            value = noteInput,
                            onValueChange = { noteInput = it.take(300) },
                            label = { Text("Short note for owner (optional)") },
                            placeholder = { Text("e.g., Creating Tamil news Shorts") },
                            minLines = 2,
                            maxLines = 4,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("access_request_note_input")
                        )
                    }
                }
            }

            if (!feedbackMessage.isNullOrBlank()) {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = feedbackMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = InkPrimary,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(12.dp)
                    )
                }
            }

            if (isNeedsRequest || isRejected) {
                Button(
                    onClick = { onRequestAccess(noteInput) },
                    enabled = !isSubmitting,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(54.dp)
                        .testTag("request_access_button")
                ) {
                    if (isSubmitting) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = MaterialTheme.colorScheme.onPrimary,
                            strokeWidth = 2.dp
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Sending Request…")
                    } else {
                        Icon(Icons.Filled.Send, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text(if (isRejected) "Re-Submit Approval Request" else "Request Approval")
                    }
                }
            }

            if (!isLoading) {
                OutlinedButton(
                    onClick = onRefreshStatus,
                    enabled = !isSubmitting,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("check_approval_status_button")
                ) {
                    Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Check Approval Status")
                }
            }

            OutlinedButton(
                onClick = onSignOut,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("gate_sign_out_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(8.dp))
                Text("Sign Out / Switch Account")
            }
        }
    }
}
