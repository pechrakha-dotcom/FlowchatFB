package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.data.GeneratedFlowDraft
import com.example.model.AutomationFlow
import com.example.model.ChannelType
import com.example.model.FlowStep
import com.example.model.StepType
import com.example.model.TriggerType
import com.example.ui.components.ChannelBadge
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusAiPurple
import com.example.ui.theme.StatusPausedAmber
import com.example.viewmodel.AiTaskState

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AutomationsScreen(
    flows: List<AutomationFlow>,
    isKhmer: Boolean,
    aiFlowState: AiTaskState<GeneratedFlowDraft>,
    showAiSheetExternally: Boolean,
    onDismissAiSheet: () -> Unit,
    onOpenAiSheet: () -> Unit,
    onGenerateAiFlow: (String) -> Unit,
    onSaveAiDraft: (GeneratedFlowDraft) -> Unit,
    onCreateFlow: (String, ChannelType, TriggerType, String, List<FlowStep>) -> Unit,
    onToggleFlowActive: (AutomationFlow) -> Unit,
    onOpenFlowBuilder: (AutomationFlow) -> Unit,
    onDeleteFlow: (String) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var selectedChannelFilter by remember { mutableStateOf<ChannelType?>(null) }
    var showCreateDialog by remember { mutableStateOf(false) }

    val filteredFlows = remember(flows, selectedChannelFilter) {
        if (selectedChannelFilter == null) flows
        else flows.filter { it.channel == selectedChannelFilter!!.code }
    }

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
                            text = copy.t("Automation Flows", "Automation Flows"),
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = copy.t(
                                "${flows.size} Flows · ${flows.count { it.active }} កំពុងដំណើរការ",
                                "${flows.size} flows · ${flows.count { it.active }} active"
                            ),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Button(
                        onClick = onOpenAiSheet,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusAiPurple,
                            contentColor = Color.White
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .defaultMinSize(minHeight = 44.dp)
                            .testTag("open_ai_flow_generator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.AutoAwesome,
                            contentDescription = copy.aiBuilderTitle,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text(copy.t("AI បង្កើត", "AI Build"), style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Channel Filter Chips
            item {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = selectedChannelFilter == null,
                            onClick = { selectedChannelFilter = null },
                            label = { Text(copy.t("ទាំងអស់", "All")) }
                        )
                    }
                    items(ChannelType.entries, key = { it.code }) { channel ->
                        FilterChip(
                            selected = selectedChannelFilter == channel,
                            onClick = {
                                selectedChannelFilter = if (selectedChannelFilter == channel) null else channel
                            },
                            label = { Text(if (isKhmer) channel.labelKm else channel.labelEn) }
                        )
                    }
                }
            }

            if (filteredFlows.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.AccountTree,
                        title = copy.t("មិនទាន់មាន Automation Flow ទេ", "No automation flows yet"),
                        subtitle = copy.t(
                            "បង្កើត Flow ថ្មីដោយខ្លួនឯង ឬប្រើ AI បង្កើត Flow ឆ្លើយតបអតិថិជនដោយស្វ័យប្រវត្តិ។",
                            "Create your first chat workflow manually or let Gemini AI design one in seconds."
                        ),
                        actionLabel = copy.newFlow,
                        onAction = { showCreateDialog = true }
                    )
                }
            } else {
                items(filteredFlows, key = { it.id }) { flow ->
                    AutomationFlowCard(
                        flow = flow,
                        isKhmer = isKhmer,
                        onOpen = { onOpenFlowBuilder(flow) },
                        onToggle = { onToggleFlowActive(flow) },
                        onDelete = { onDeleteFlow(flow.id) }
                    )
                }
            }
        }

        FloatingActionButton(
            onClick = { showCreateDialog = true },
            containerColor = BrandBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("create_flow_fab")
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = copy.newFlow)
        }
    }

    if (showCreateDialog) {
        CreateFlowDialog(
            isKhmer = isKhmer,
            onDismiss = { showCreateDialog = false },
            onCreate = { name, channel, trigger, keyword, firstMsg ->
                val defaultSteps = listOf(
                    FlowStep(
                        type = StepType.MESSAGE.code,
                        title = if (isKhmer) "សារស្វាគមន៍" else "Welcome Message",
                        content = firstMsg.ifBlank {
                            if (isKhmer) "សួស្តី! តើយើងអាចជួយអ្នកអ្វីបានដែរ?" else "Hi there! How can we help you today?"
                        },
                        actionValue = if (isKhmer) "មើលព័ត៌មានបន្ថែម" else "Learn More"
                    )
                )
                onCreateFlow(name, channel, trigger, keyword, defaultSteps)
                showCreateDialog = false
            }
        )
    }

    if (showAiSheetExternally) {
        ModalBottomSheet(onDismissRequest = onDismissAiSheet) {
            AiFlowGeneratorSheetContent(
                isKhmer = isKhmer,
                aiFlowState = aiFlowState,
                onGenerate = onGenerateAiFlow,
                onSaveDraft = { draft ->
                    onSaveAiDraft(draft)
                    onDismissAiSheet()
                }
            )
        }
    }
}

@Composable
private fun AutomationFlowCard(
    flow: AutomationFlow,
    isKhmer: Boolean,
    onOpen: () -> Unit,
    onToggle: () -> Unit,
    onDelete: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    val channel = ChannelType.fromCode(flow.channel)
    val trigger = TriggerType.fromCode(flow.triggerType)

    Surface(
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
        modifier = Modifier
            .fillMaxWidth()
            .clip(MaterialTheme.shapes.medium)
            .clickable(onClick = onOpen)
            .testTag("flow_card_${flow.id}")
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
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    ChannelBadge(channel = channel, isKhmer = isKhmer)
                    StatusPill(
                        text = if (flow.active) copy.activeLabel else copy.pausedLabel,
                        color = if (flow.active) StatusActiveGreen else StatusPausedAmber
                    )
                }
                Switch(
                    checked = flow.active,
                    onCheckedChange = { onToggle() },
                    modifier = Modifier.testTag("flow_switch_${flow.id}")
                )
            }

            Text(
                text = flow.name,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(16.dp)
                )
                Text(
                    text = buildString {
                        append(if (isKhmer) trigger.labelKm else trigger.labelEn)
                        if (flow.triggerKeyword.isNotBlank()) {
                            append(": \"${flow.triggerKeyword}\"")
                        }
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "${flow.steps.size} ${copy.t("ជំហាន", "steps")} · ${flow.runsCount} ${copy.t("ដង", "runs")} · ${flow.ctrPercent}% CTR",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(verticalAlignment = Alignment.CenterVertically) {
                    TextButton(onClick = onOpen) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(copy.t("បើក Builder", "Open Builder"))
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier.size(44.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Filled.DeleteOutline,
                            contentDescription = copy.t("លុប Flow", "Delete flow"),
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun CreateFlowDialog(
    isKhmer: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, ChannelType, TriggerType, String, String) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var name by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(ChannelType.MESSENGER) }
    var trigger by remember { mutableStateOf(TriggerType.KEYWORD) }
    var keyword by remember { mutableStateOf("") }
    var firstMsg by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.newFlow, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(100) },
                    label = { Text(copy.t("ឈ្មោះ Flow", "Flow Name")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_flow_name_input")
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
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(TriggerType.entries, key = { it.code }) { item ->
                        FilterChip(
                            selected = trigger == item,
                            onClick = { trigger = item },
                            label = { Text(if (isKhmer) item.labelKm else item.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = keyword,
                    onValueChange = { keyword = it.take(100) },
                    label = { Text(copy.t("ពាក្យគន្លឹះ (ឧ. menu, promo)", "Trigger Keyword (e.g. menu, promo)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = firstMsg,
                    onValueChange = { firstMsg = it.take(500) },
                    label = { Text(copy.t("សារឆ្លើយតបដំបូង", "First Bot Message")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(name, channel, trigger, keyword, firstMsg) },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_create_flow_button")
            ) {
                Text(copy.t("បង្កើត", "Create"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.t("បោះបង់", "Cancel")) }
        }
    )
}

@Composable
private fun AiFlowGeneratorSheetContent(
    isKhmer: Boolean,
    aiFlowState: AiTaskState<GeneratedFlowDraft>,
    onGenerate: (String) -> Unit,
    onSaveDraft: (GeneratedFlowDraft) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var prompt by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.AutoAwesome,
                contentDescription = null,
                tint = StatusAiPurple,
                modifier = Modifier.size(24.dp)
            )
            Column {
                Text(
                    text = copy.aiBuilderTitle,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = copy.t("ប្រើ Gemini AI សង់ Flow ទាំងមូលដោយស្វ័យប្រវត្តិ", "Powered by Gemini AI"),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        OutlinedTextField(
            value = prompt,
            onValueChange = { prompt = it },
            label = {
                Text(
                    copy.t(
                        "ឧ. បង្កើត Bot លក់កាហ្វេលើ Messenger ឆ្លើយតបម៉ឺនុយ និងផ្តល់ប្រូម៉ូសិន",
                        "e.g. Build an Instagram comment-to-DM bot for a coffee shop promo"
                    )
                )
            },
            minLines = 3,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("ai_flow_prompt_input")
        )

        Button(
            onClick = { onGenerate(prompt) },
            enabled = prompt.isNotBlank() && aiFlowState !is AiTaskState.Loading,
            colors = ButtonDefaults.buttonColors(containerColor = StatusAiPurple),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .defaultMinSize(minHeight = 50.dp)
                .testTag("ai_flow_generate_submit_button")
        ) {
            if (aiFlowState is AiTaskState.Loading) {
                CircularProgressIndicator(
                    modifier = Modifier.size(20.dp),
                    color = Color.White,
                    strokeWidth = 2.dp
                )
                Spacer(modifier = Modifier.width(10.dp))
                Text(copy.t("AI កំពុងសង់ Flow...", "Generating Flow..."))
            } else {
                Icon(imageVector = Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(modifier = Modifier.width(8.dp))
                Text(copy.generateWithAi)
            }
        }

        when (aiFlowState) {
            is AiTaskState.Error -> {
                Text(
                    text = aiFlowState.message,
                    color = MaterialTheme.colorScheme.error,
                    style = MaterialTheme.typography.bodySmall
                )
            }
            is AiTaskState.Success -> {
                val draft = aiFlowState.data
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, StatusAiPurple.copy(alpha = 0.4f)),
                    modifier = Modifier.fillMaxWidth()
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
                            Text(
                                text = draft.name,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.weight(1f)
                            )
                            ChannelBadge(channel = draft.channel, isKhmer = isKhmer)
                        }
                        Text(
                            text = "${draft.triggerType.code}: \"${draft.triggerKeyword}\" · ${draft.steps.size} steps",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary
                        )
                        draft.steps.forEachIndexed { idx, step ->
                            Text(
                                text = "${idx + 1}. [${step.type}] ${step.title} — ${step.content}",
                                style = MaterialTheme.typography.bodySmall,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        OutlinedButton(
                            onClick = { onSaveDraft(draft) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .defaultMinSize(minHeight = 48.dp)
                                .testTag("save_ai_generated_flow_button")
                        ) {
                            Text(copy.t("រក្សាទុក និងបើកក្នុង Visual Builder", "Save & Open in Visual Builder"))
                        }
                    }
                }
            }
            else -> Unit
        }
        Spacer(modifier = Modifier.height(20.dp))
    }
}
