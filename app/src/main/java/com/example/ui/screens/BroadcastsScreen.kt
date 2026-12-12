package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.defaultMinSize
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.BroadcastCampaign
import com.example.model.ChannelType
import com.example.model.UserWorkspace
import com.example.ui.components.ChannelBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPausedAmber

@Composable
fun BroadcastsScreen(
    broadcasts: List<BroadcastCampaign>,
    isKhmer: Boolean,
    countMatchingContacts: (ChannelType, String) -> Int,
    onCreateBroadcast: (String, ChannelType, String, String, Boolean) -> Unit,
    onSendDraft: (BroadcastCampaign) -> Unit,
    onDeleteBroadcast: (String) -> Unit,
    onOpenSettings: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    var showComposer by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = copy.t("ផ្សព្វផ្សាយ Broadcasts", "Broadcast Campaigns"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = copy.t(
                                "ផ្ញើសារប្រូម៉ូសិនទៅកាន់អតិថិជនតាមបណ្តាញ ឬ Tag",
                                "Send targeted campaigns to subscribed segments by channel or tag"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(onClick = onOpenSettings, modifier = Modifier.size(48.dp)) {
                        Icon(Icons.Filled.Settings, contentDescription = copy.workspaceSettings)
                    }
                }
            }

            if (broadcasts.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.Campaign,
                        title = copy.t("មិនទាន់មានយុទ្ធនាការ Broadcast ទេ", "No broadcast campaigns yet"),
                        subtitle = copy.t(
                            "បង្កើត Broadcast ដំបូងរបស់អ្នក ដើម្បីផ្ញើប្រូម៉ូសិន ឬព័ត៌មានថ្មីៗទៅកាន់អតិថិជនក្នុងពេលតែមួយ។",
                            "Launch your first broadcast to reach segmented subscribers across Messenger, Instagram, Telegram, and WhatsApp."
                        ),
                        actionLabel = copy.newBroadcast,
                        onAction = { showComposer = true }
                    )
                }
            } else {
                items(broadcasts, key = { it.id }) { campaign ->
                    val isSent = campaign.status == "SENT"
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("broadcast_card_${campaign.id}")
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
                                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                    ChannelBadge(
                                        channel = ChannelType.fromCode(campaign.channel),
                                        isKhmer = isKhmer
                                    )
                                    StatusPill(
                                        text = if (isSent) copy.t("បានផ្ញើ", "Sent") else copy.t("ព្រាង", "Draft"),
                                        color = if (isSent) StatusActiveGreen else StatusPausedAmber
                                    )
                                }
                                IconButton(
                                    onClick = { onDeleteBroadcast(campaign.id) },
                                    modifier = Modifier.size(40.dp)
                                ) {
                                    Icon(
                                        Icons.Filled.DeleteOutline,
                                        contentDescription = "Delete broadcast",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                }
                            }

                            Text(
                                text = campaign.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = campaign.messageBody,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis
                            )

                            val targetLabel = if (campaign.targetTag.isBlank()) {
                                copy.t("អតិថិជនទាំងអស់", "All Subscribed")
                            } else {
                                "#${campaign.targetTag}"
                            }
                            Text(
                                text = "${copy.t("គោលដៅ", "Target")}: $targetLabel · ${campaign.recipientCount} ${copy.t("នាក់", "contacts")}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )

                            if (isSent) {
                                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = copy.t("អត្រាបើកអាន (Open Rate)", "Open Rate"),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                        Text(
                                            text = "${campaign.openRatePercent}%",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = StatusActiveGreen
                                        )
                                    }
                                    LinearProgressIndicator(
                                        progress = { (campaign.openRatePercent.coerceIn(0L, 100L) / 100f) },
                                        modifier = Modifier.fillMaxWidth(),
                                        color = StatusActiveGreen
                                    )
                                }
                            } else {
                                Button(
                                    onClick = { onSendDraft(campaign) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 46.dp)
                                        .testTag("send_draft_broadcast_${campaign.id}")
                                ) {
                                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(copy.sendNow)
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showComposer = true },
            containerColor = BrandBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_broadcast_fab")
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = copy.newBroadcast)
        }
    }

    if (showComposer) {
        CreateBroadcastDialog(
            isKhmer = isKhmer,
            countMatchingContacts = countMatchingContacts,
            onDismiss = { showComposer = false },
            onSubmit = { title, channel, tag, body, sendNow ->
                onCreateBroadcast(title, channel, tag, body, sendNow)
                showComposer = false
            }
        )
    }
}

@Composable
private fun CreateBroadcastDialog(
    isKhmer: Boolean,
    countMatchingContacts: (ChannelType, String) -> Int,
    onDismiss: () -> Unit,
    onSubmit: (String, ChannelType, String, String, Boolean) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var title by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(ChannelType.OMNICHANNEL) }
    var targetTag by remember { mutableStateOf("") }
    var body by remember { mutableStateOf("") }
    val matchedCount = countMatchingContacts(channel, targetTag)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.newBroadcast, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(120) },
                    label = { Text(copy.t("ចំណងជើងយុទ្ធនាការ", "Campaign Title")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("broadcast_title_input")
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ChannelType.entries, key = { it.code }) { item ->
                        FilterChip(
                            selected = channel == item,
                            onClick = { channel = item },
                            label = { Text(if (isKhmer) item.labelKm else item.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = targetTag,
                    onValueChange = { targetTag = it.take(60) },
                    label = { Text(copy.t("ច្រោះតាម Tag (ទុកទទេ=ទាំងអស់)", "Filter by Tag (blank = all)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = body,
                    onValueChange = { body = it.take(2000) },
                    label = { Text(copy.t("ខ្លឹមសារសារផ្សព្វផ្សាយ", "Broadcast Message")) },
                    minLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("broadcast_body_input")
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text(
                        text = copy.t(
                            "អតិថិជនដែលត្រូវនឹងលក្ខខណ្ឌ៖ $matchedCount នាក់",
                            "Matched subscribed audience: $matchedCount contacts"
                        ),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                    )
                }
            }
        },
        confirmButton = {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = { onSubmit(title, channel, targetTag, body, false) },
                    enabled = title.isNotBlank() && body.isNotBlank()
                ) {
                    Text(copy.saveDraft)
                }
                Button(
                    onClick = { onSubmit(title, channel, targetTag, body, true) },
                    enabled = title.isNotBlank() && body.isNotBlank(),
                    modifier = Modifier.testTag("broadcast_send_now_button")
                ) {
                    Text(copy.sendNow)
                }
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.t("បោះបង់", "Cancel")) }
        }
    )
}

@Composable
fun WorkspaceSettingsSheetContent(
    workspace: UserWorkspace?,
    userEmail: String?,
    isKhmer: Boolean,
    onSaveWorkspaceName: (String, String) -> Unit,
    onSignOut: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    var displayName by remember(workspace?.displayName) { mutableStateOf(workspace?.displayName ?: "Creator") }
    var workspaceName by remember(workspace?.workspaceName) { mutableStateOf(workspace?.workspaceName ?: "FlowChat Studio") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Text(
            text = copy.workspaceSettings,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold
        )
        if (!userEmail.isNullOrBlank()) {
            Text(
                text = userEmail,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        OutlinedTextField(
            value = workspaceName,
            onValueChange = { workspaceName = it.take(80) },
            label = { Text(copy.t("ឈ្មោះ Workspace", "Workspace Name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it.take(80) },
            label = { Text(copy.t("ឈ្មោះម្ចាស់គណនី", "Owner Display Name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        Button(
            onClick = { onSaveWorkspaceName(displayName, workspaceName) },
            enabled = workspaceName.isNotBlank() && displayName.isNotBlank(),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("save_workspace_settings_button")
        ) {
            Text(copy.saveChanges)
        }
        OutlinedButton(
            onClick = onSignOut,
            colors = ButtonDefaults.outlinedButtonColors(contentColor = MaterialTheme.colorScheme.error),
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.error.copy(alpha = 0.6f)),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 48.dp)
                .testTag("sign_out_button")
        ) {
            Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = copy.signOut, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(copy.signOut)
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
