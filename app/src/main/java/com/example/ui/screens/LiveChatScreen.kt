package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.SmartToy
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AutomationFlow
import com.example.model.ChannelType
import com.example.model.ChatMessage
import com.example.model.Contact
import com.example.ui.components.ChannelBadge
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusAiPurple
import com.example.ui.theme.StatusPausedAmber
import com.example.viewmodel.AiTaskState

@Composable
fun LiveChatInboxScreen(
    contacts: List<Contact>,
    isKhmer: Boolean,
    onOpenThread: (Contact) -> Unit,
    onNavigateToContacts: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    var statusFilter by remember { mutableStateOf("OPEN") }

    val filtered = remember(contacts, statusFilter) {
        when (statusFilter) {
            "OPEN" -> contacts.filter { it.conversationStatus == "OPEN" }
            "CLOSED" -> contacts.filter { it.conversationStatus == "CLOSED" }
            else -> contacts
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = copy.t("ប្រអប់សារ Live Chat", "Live Chat Inbox"),
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = statusFilter == "OPEN",
                        onClick = { statusFilter = "OPEN" },
                        label = {
                            Text("${copy.t("កំពុងបើក", "Open")} (${contacts.count { it.conversationStatus == "OPEN" }})")
                        }
                    )
                    FilterChip(
                        selected = statusFilter == "CLOSED",
                        onClick = { statusFilter = "CLOSED" },
                        label = {
                            Text("${copy.t("បានបិទ", "Closed")} (${contacts.count { it.conversationStatus == "CLOSED" }})")
                        }
                    )
                    FilterChip(
                        selected = statusFilter == "ALL",
                        onClick = { statusFilter = "ALL" },
                        label = { Text(copy.t("ទាំងអស់", "All")) }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStatePanel(
                    icon = Icons.Filled.Forum,
                    title = copy.t("មិនទាន់មានការសន្ទនាទេ", "No conversations here"),
                    subtitle = copy.t(
                        "បន្ថែមអតិថិជនក្នុងផ្ទាំង Contacts ដើម្បីចាប់ផ្តើមជជែក និងសាកល្បង Bot ផ្ទាល់។",
                        "Add a contact in the Contacts tab to start live chats, test automation triggers, and use AI Smart Replies."
                    ),
                    actionLabel = copy.t("ទៅកាន់ Contacts", "Go to Contacts"),
                    onAction = onNavigateToContacts
                )
            }
        } else {
            items(filtered, key = { it.id }) { contact ->
                val ch = ChannelType.fromCode(contact.channel)
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenThread(contact) }
                        .testTag("inbox_thread_${contact.id}")
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        ContactAvatar(name = contact.name, channel = ch)
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = contact.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                StatusPill(
                                    text = if (contact.automationPaused) copy.humanTakeover else copy.botActive,
                                    color = if (contact.automationPaused) StatusPausedAmber else StatusActiveGreen
                                )
                            }
                            Text(
                                text = contact.lastMessage.ifBlank {
                                    copy.t("ចុចដើម្បីចាប់ផ្តើមជជែក...", "Tap to start chatting...")
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        if (contact.unreadCount > 0L) {
                            Box(
                                modifier = Modifier
                                    .size(24.dp)
                                    .clip(CircleShape)
                                    .background(BrandBlue),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = contact.unreadCount.coerceAtMost(99L).toString(),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatThreadScreen(
    contact: Contact,
    messages: List<ChatMessage>,
    flows: List<AutomationFlow>,
    isKhmer: Boolean,
    aiRepliesState: AiTaskState<List<String>>,
    onBack: () -> Unit,
    onSendAgentMessage: (String) -> Unit,
    onSimulateCustomerMessage: (String) -> Unit,
    onTriggerFlow: (AutomationFlow) -> Unit,
    onToggleAutomationPaused: () -> Unit,
    onToggleConversationStatus: () -> Unit,
    onRequestSmartReplies: () -> Unit
) {
    BackHandler(onBack = onBack)

    val copy = AppCopy(isKhmer)
    var messageInput by remember { mutableStateOf("") }
    var showFlowPicker by remember { mutableStateOf(false) }
    var showSimulateDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        ContactAvatar(
                            name = contact.name,
                            channel = ChannelType.fromCode(contact.channel),
                            modifier = Modifier.size(36.dp)
                        )
                        Column {
                            Text(
                                text = contact.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (contact.automationPaused) copy.humanTakeover else copy.botActive,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (contact.automationPaused) StatusPausedAmber else StatusActiveGreen
                            )
                        }
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("chat_thread_back")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                actions = {
                    IconButton(
                        onClick = onToggleAutomationPaused,
                        modifier = Modifier.testTag("toggle_bot_handoff_button")
                    ) {
                        Icon(
                            imageVector = if (contact.automationPaused) Icons.Filled.Person else Icons.Filled.SmartToy,
                            contentDescription = copy.t("ប្តូរ Bot / បុគ្គលិក", "Toggle bot handoff"),
                            tint = if (contact.automationPaused) StatusPausedAmber else StatusActiveGreen
                        )
                    }
                    IconButton(
                        onClick = onToggleConversationStatus,
                        modifier = Modifier.testTag("toggle_ticket_status_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = copy.t("បិទ/បើកសារ", "Toggle conversation status"),
                            tint = if (contact.conversationStatus == "CLOSED") StatusActiveGreen else MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // Quick ManyChat Action Strip: AI Smart Reply, Trigger Flow, Simulate Customer
            LazyRow(
                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    AssistChip(
                        onClick = onRequestSmartReplies,
                        label = { Text(copy.aiSmartReply) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = StatusAiPurple,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("chat_ai_smart_reply_button")
                    )
                }
                item {
                    AssistChip(
                        onClick = { showFlowPicker = true },
                        label = { Text(copy.triggerFlow) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.AccountTree,
                                contentDescription = null,
                                tint = BrandBlue,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("chat_trigger_flow_button")
                    )
                }
                item {
                    AssistChip(
                        onClick = { showSimulateDialog = true },
                        label = { Text(copy.simulateIncoming) },
                        leadingIcon = {
                            Icon(
                                Icons.Filled.Person,
                                contentDescription = null,
                                tint = StatusActiveGreen,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("chat_simulate_customer_button")
                    )
                }
            }

            // Messages List
            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.background),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (messages.isEmpty()) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Filled.Forum,
                            title = copy.t("ចាប់ផ្តើមការសន្ទនាជាមួយ ${contact.name}", "Start chatting with ${contact.name}"),
                            subtitle = copy.t(
                                "សាកល្បងផ្ញើសារ ផ្ញើ Automation Flow ឬសាកសារអតិថិជនដើម្បីមើល Bot ឆ្លើយតបស្វ័យប្រវត្តិ។",
                                "Send a live reply, trigger any saved flow, or simulate an incoming customer message to watch active keyword triggers fire."
                            )
                        )
                    }
                } else {
                    items(messages, key = { it.id }) { msg ->
                        val isCustomer = msg.senderType == "CUSTOMER"
                        val isBot = msg.senderType == "BOT"
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = if (isCustomer) Alignment.Start else Alignment.End
                        ) {
                            val badgeText = when {
                                isCustomer -> contact.name
                                isBot -> msg.flowName?.let { "Bot · $it" } ?: "Automation Bot"
                                else -> copy.t("បុគ្គលិក", "Agent")
                            }
                            Text(
                                text = badgeText,
                                style = MaterialTheme.typography.labelSmall,
                                color = if (isBot) StatusAiPurple else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 3.dp, start = 4.dp, end = 4.dp)
                            )
                            Surface(
                                shape = RoundedCornerShape(
                                    topStart = 16.dp,
                                    topEnd = 16.dp,
                                    bottomStart = if (isCustomer) 4.dp else 16.dp,
                                    bottomEnd = if (isCustomer) 16.dp else 4.dp
                                ),
                                color = when {
                                    isCustomer -> MaterialTheme.colorScheme.surface
                                    isBot -> StatusAiPurple
                                    else -> BrandBlue
                                },
                                border = if (isCustomer) {
                                    BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.6f))
                                } else null
                            ) {
                                Text(
                                    text = msg.text,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = if (isCustomer) MaterialTheme.colorScheme.onSurface else Color.White,
                                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)
                                )
                            }
                        }
                    }
                }
            }

            // AI Smart Reply Suggestion Bar
            when (aiRepliesState) {
                is AiTaskState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = copy.t("Gemini AI កំពុងណែនាំចម្លើយ...", "Gemini AI is drafting replies..."),
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusAiPurple
                        )
                    }
                }
                is AiTaskState.Success -> {
                    LazyRow(
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(aiRepliesState.data) { suggestion ->
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = StatusAiPurple.copy(alpha = 0.12f),
                                border = BorderStroke(1.dp, StatusAiPurple.copy(alpha = 0.35f)),
                                modifier = Modifier
                                    .clip(RoundedCornerShape(14.dp))
                                    .clickable { messageInput = suggestion }
                            ) {
                                Text(
                                    text = suggestion,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                                )
                            }
                        }
                    }
                }
                is AiTaskState.Error -> {
                    Text(
                        text = aiRepliesState.message,
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.labelSmall,
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 4.dp)
                    )
                }
                AiTaskState.Idle -> Unit
            }

            // Message Composer
            Surface(
                tonalElevation = 3.dp,
                color = MaterialTheme.colorScheme.surface,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedTextField(
                        value = messageInput,
                        onValueChange = { messageInput = it.take(2000) },
                        placeholder = { Text(copy.t("សរសេរសារឆ្លើយតប...", "Reply as live agent...")) },
                        maxLines = 3,
                        shape = RoundedCornerShape(16.dp),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("chat_composer_input")
                    )
                    Button(
                        onClick = {
                            val clean = messageInput.trim()
                            if (clean.isNotEmpty()) {
                                messageInput = ""
                                onSendAgentMessage(clean)
                            }
                        },
                        enabled = messageInput.isNotBlank(),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .defaultMinSize(minWidth = 52.dp, minHeight = 52.dp)
                            .testTag("chat_send_button")
                    ) {
                        Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
                    }
                }
            }
        }
    }

    if (showFlowPicker) {
        ModalBottomSheet(onDismissRequest = { showFlowPicker = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 10.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text(
                    text = copy.t("ជ្រើសរើស Flow ដើម្បីផ្ញើទៅ ${contact.name}", "Send Automation Flow to ${contact.name}"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                if (flows.isEmpty()) {
                    Text(
                        text = copy.t("មិនទាន់មាន Flow ទេ សូមបង្កើតក្នុងផ្ទាំង Flows ជាមុន។", "No flows yet. Create one in the Flows tab first."),
                        style = MaterialTheme.typography.bodySmall
                    )
                } else {
                    flows.forEach { flow ->
                        Surface(
                            shape = RoundedCornerShape(14.dp),
                            color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(14.dp))
                                .clickable {
                                    showFlowPicker = false
                                    onTriggerFlow(flow)
                                }
                        ) {
                            Row(
                                modifier = Modifier.padding(14.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(flow.name, fontWeight = FontWeight.Bold)
                                    Text(
                                        text = "${flow.steps.size} steps",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                ChannelBadge(channel = ChannelType.fromCode(flow.channel), isKhmer = isKhmer)
                            }
                        }
                    }
                }
                Spacer(modifier = Modifier.height(18.dp))
            }
        }
    }

    if (showSimulateDialog) {
        var customerText by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showSimulateDialog = false },
            title = { Text(copy.t("សាកល្បងសារពីអតិថិជន", "Simulate Customer Message")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = copy.t(
                            "ប្រសិនបើសារមានពាក្យគន្លឹះត្រូវនឹង Active Flow នោះ Bot នឹងឆ្លើយតបស្វ័យប្រវត្តិភ្លាមៗ!",
                            "If this text matches an active flow's keyword (and Bot is active), your automation will reply automatically!"
                        ),
                        style = MaterialTheme.typography.bodySmall
                    )
                    OutlinedTextField(
                        value = customerText,
                        onValueChange = { customerText = it.take(500) },
                        label = { Text(copy.t("សារអតិថិជន (ឧ. menu, promo)", "Customer text (e.g. menu, promo)")) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        onSimulateCustomerMessage(customerText)
                        showSimulateDialog = false
                    },
                    enabled = customerText.isNotBlank()
                ) {
                    Text(copy.t("ផ្ញើជាអតិថិជន", "Simulate"))
                }
            },
            dismissButton = {
                TextButton(onClick = { showSimulateDialog = false }) { Text(copy.t("បោះបង់", "Cancel")) }
            }
        )
    }
}
