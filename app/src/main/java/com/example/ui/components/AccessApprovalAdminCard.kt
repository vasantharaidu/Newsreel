package com.example.ui.components

import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.AccessRequest
import com.example.data.AccessStatus
import com.example.ui.theme.BroadcastRed
import com.example.ui.theme.CaptionAmber
import com.example.ui.theme.InkPrimary
import com.example.ui.theme.InkSecondary
import com.example.ui.theme.StudioGreen
import com.example.ui.theme.VoiceCyan

@Composable
fun AccessApprovalAdminCard(
    requests: List<AccessRequest>,
    onApprove: (AccessRequest) -> Unit,
    onReject: (AccessRequest) -> Unit,
    onDelete: (AccessRequest) -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedFilter by remember { mutableStateOf<AccessStatus?>(null) }
    val pendingCount = remember(requests) { requests.count { it.statusEnum == AccessStatus.PENDING } }
    val filtered = remember(requests, selectedFilter) {
        if (selectedFilter == null) requests
        else requests.filter { it.statusEnum == selectedFilter }
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainer),
        shape = MaterialTheme.shapes.large,
        modifier = modifier
            .fillMaxWidth()
            .testTag("admin_access_approvals_card")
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
                        imageVector = Icons.Filled.AdminPanelSettings,
                        contentDescription = "Owner approval controls",
                        tint = if (pendingCount > 0) CaptionAmber else StudioGreen
                    )
                    Column {
                        Text(
                            text = "User Access Approvals",
                            style = MaterialTheme.typography.titleMedium,
                            color = InkPrimary
                        )
                        Text(
                            text = if (pendingCount > 0) {
                                "$pendingCount user(s) waiting for your approval"
                            } else {
                                "Only approved Google accounts can open this app"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Surface(
                    color = if (pendingCount > 0) CaptionAmber.copy(alpha = 0.2f) else StudioGreen.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = if (pendingCount > 0) "$pendingCount Pending" else "${requests.size} Total",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = if (pendingCount > 0) CaptionAmber else StudioGreen,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            if (requests.isEmpty()) {
                Text(
                    text = "No access requests yet. When someone new signs in with Google, their request appears here instantly for your approval.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    FilterChip(
                        selected = selectedFilter == null,
                        onClick = { selectedFilter = null },
                        label = { Text("All (${requests.size})") },
                        modifier = Modifier.testTag("approval_filter_all")
                    )
                    FilterChip(
                        selected = selectedFilter == AccessStatus.PENDING,
                        onClick = { selectedFilter = AccessStatus.PENDING },
                        label = { Text("Pending ($pendingCount)") },
                        modifier = Modifier.testTag("approval_filter_pending")
                    )
                    FilterChip(
                        selected = selectedFilter == AccessStatus.APPROVED,
                        onClick = { selectedFilter = AccessStatus.APPROVED },
                        label = { Text("Approved (${requests.count { it.statusEnum == AccessStatus.APPROVED }})") },
                        modifier = Modifier.testTag("approval_filter_approved")
                    )
                    FilterChip(
                        selected = selectedFilter == AccessStatus.REJECTED,
                        onClick = { selectedFilter = AccessStatus.REJECTED },
                        label = { Text("Rejected (${requests.count { it.statusEnum == AccessStatus.REJECTED }})") },
                        modifier = Modifier.testTag("approval_filter_rejected")
                    )
                }

                if (filtered.isEmpty()) {
                    Text(
                        text = "No users in this filter.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        filtered.forEach { req ->
                            AccessRequestRow(
                                request = req,
                                onApprove = { onApprove(req) },
                                onReject = { onReject(req) },
                                onDelete = { onDelete(req) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AccessRequestRow(
    request: AccessRequest,
    onApprove: () -> Unit,
    onReject: () -> Unit,
    onDelete: () -> Unit
) {
    val statusColor = when (request.statusEnum) {
        AccessStatus.PENDING -> CaptionAmber
        AccessStatus.APPROVED -> StudioGreen
        AccessStatus.REJECTED -> BroadcastRed
    }

    Surface(
        color = MaterialTheme.colorScheme.surface,
        shape = RoundedCornerShape(12.dp),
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
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = request.displayName.ifBlank { request.email.substringBefore("@") },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold,
                        color = InkPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = request.email,
                        style = MaterialTheme.typography.bodySmall,
                        color = VoiceCyan,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Surface(
                    color = statusColor.copy(alpha = 0.16f),
                    shape = RoundedCornerShape(999.dp)
                ) {
                    Text(
                        text = request.statusEnum.label,
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = statusColor,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
                IconButton(onClick = onDelete) {
                    Icon(
                        imageVector = Icons.Filled.DeleteOutline,
                        contentDescription = "Delete access request",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Text(
                text = "Requested: ${request.formattedDate()}",
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            if (request.note.isNotBlank()) {
                Text(
                    text = "\"${request.note}\"",
                    style = MaterialTheme.typography.bodySmall,
                    color = InkSecondary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (request.statusEnum != AccessStatus.APPROVED) {
                    Button(
                        onClick = onApprove,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StudioGreen,
                            contentColor = Color(0xFF04140B)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("approve_user_${request.userId}")
                    ) {
                        Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("Approve", maxLines = 1)
                    }
                }
                if (request.statusEnum != AccessStatus.REJECTED) {
                    OutlinedButton(
                        onClick = onReject,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .testTag("reject_user_${request.userId}")
                    ) {
                        Icon(
                            Icons.Filled.Close,
                            contentDescription = null,
                            tint = BroadcastRed,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = if (request.statusEnum == AccessStatus.APPROVED) "Revoke" else "Reject",
                            color = BroadcastRed,
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}
