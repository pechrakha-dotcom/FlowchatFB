package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Chat
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDownward
import androidx.compose.material.icons.filled.ArrowUpward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CallSplit
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.LocalOffer
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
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
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.AutomationFlow
import com.example.model.ChannelType
import com.example.model.FlowStep
import com.example.model.StepType
import com.example.model.TriggerType
import com.example.ui.components.ChannelBadge
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusAiPurple
import com.example.ui.theme.StatusPausedAmber
import com.example.viewmodel.SimMessage
import java.util.UUID

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun FlowBuilderScreen(
    flow: AutomationFlow,
    isKhmer: Boolean,
    simMessages: List<SimMessage>,
    simRunning: Boolean,
    onBack: () -> Unit,
    onSave: (String, ChannelType, TriggerType, String, Boolean, List<FlowStep>) -> Unit,
    onOpenSimulator: (AutomationFlow) -> Unit,
    onRunSimulatorInput: (AutomationFlow, String) -> Unit
) {
    BackHandler(onBack = onBack)

    val copy = AppCopy(isKhmer)
    var name by remember(flow.id) { mutableStateOf(flow.name) }
    var channel by remember(flow.id) { mutableStateOf(ChannelType.fromCode(flow.channel)) }
    var triggerType by remember(flow.id) { mutableStateOf(TriggerType.fromCode(flow.triggerType)) }
    var triggerKeyword by remember(flow.id) { mutableStateOf(flow.triggerKeyword) }
    var active by remember(flow.id) { mutableStateOf(flow.active) }
    var steps by remember(flow.id) { mutableStateOf(flow.parsedSteps()) }

    var showTriggerEditor by remember { mutableStateOf(false) }
    var editingStepIndex by remember { mutableStateOf<Int?>(null) }
    var showAddStepDialog by remember { mutableStateOf(false) }
    var showSimulatorSheet by remember { mutableStateOf(false) }

    val draftFlow = remember(flow, name, channel, triggerType, triggerKeyword, active, steps) {
        flow.copy(
            name = name,
            channel = channel.code,
            triggerType = triggerType.code,
            triggerKeyword = triggerKeyword,
            active = active,
            steps = steps.map { it.toFirestoreMap() }
        )
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            text = name.ifBlank { "Untitled Flow" },
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1
                        )
                        Text(
                            text = copy.t("Visual Flow Builder", "Visual Flow Builder"),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("flow_builder_back")) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    IconButton(
                        onClick = {
                            onOpenSimulator(draftFlow)
                            showSimulatorSheet = true
                        },
                        modifier = Modifier.testTag("flow_preview_simulator_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.PlayArrow,
                            contentDescription = copy.testFlow,
                            tint = StatusActiveGreen
                        )
                    }
                    Button(
                        onClick = { onSave(name, channel, triggerType, triggerKeyword, active, steps) },
                        enabled = name.isNotBlank(),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                        modifier = Modifier
                            .padding(end = 8.dp)
                            .testTag("save_flow_button")
                    ) {
                        Icon(imageVector = Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(copy.saveChanges)
                    }
                }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .background(MaterialTheme.colorScheme.background)
        ) {
            // Subtle dot-grid canvas backdrop like ManyChat Flow Builder
            val dotColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.45f)
            Canvas(modifier = Modifier.fillMaxSize()) {
                val spacing = 26.dp.toPx()
                var x = spacing / 2f
                while (x < size.width) {
                    var y = spacing / 2f
                    while (y < size.height) {
                        drawCircle(color = dotColor, radius = 1.4.dp.toPx(), center = Offset(x, y))
                        y += spacing
                    }
                    x += spacing
                }
            }

            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(horizontal = 20.dp, vertical = 18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                // Header Status Bar
                item {
                    Surface(
                        shape = RoundedCornerShape(16.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                ChannelBadge(channel = channel, isKhmer = isKhmer)
                                Text(
                                    text = if (active) copy.activeLabel else copy.pausedLabel,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (active) StatusActiveGreen else StatusPausedAmber,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                            Switch(checked = active, onCheckedChange = { active = it })
                        }
                    }
                    Spacer(modifier = Modifier.height(14.dp))
                }

                // STARTING TRIGGER NODE
                item {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = MaterialTheme.colorScheme.surface,
                        border = BorderStroke(2.dp, BrandBlue),
                        tonalElevation = 2.dp,
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(20.dp))
                            .clickable { showTriggerEditor = true }
                            .testTag("trigger_node_card")
                    ) {
                        Column(
                            modifier = Modifier.padding(16.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(BrandBlue.copy(alpha = 0.16f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Bolt,
                                        contentDescription = null,
                                        tint = BrandBlue,
                                        modifier = Modifier.size(20.dp)
                                    )
                                }
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = copy.t("ចំណុចចាប់ផ្តើម (Trigger)", "Starting Step · Trigger"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = BrandBlue,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = if (isKhmer) triggerType.labelKm else triggerType.labelEn,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold
                                    )
                                }
                                Text(
                                    text = copy.t("កែប្រែ", "Edit"),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = BrandBlue
                                )
                            }
                            if (triggerKeyword.isNotBlank()) {
                                Surface(
                                    shape = RoundedCornerShape(10.dp),
                                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.55f)
                                ) {
                                    Text(
                                        text = "${copy.t("ពាក្យគន្លឹះ", "Keyword")}: \"$triggerKeyword\"",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                                    )
                                }
                            }
                        }
                    }
                }

                // VISUAL STEP NODES WITH BEZIER CONNECTORS
                itemsIndexed(steps, key = { idx, step -> "${step.id}_$idx" }) { index, step ->
                    FlowConnectorPipe()
                    FlowStepNodeCard(
                        index = index,
                        total = steps.size,
                        step = step,
                        isKhmer = isKhmer,
                        onEdit = { editingStepIndex = index },
                        onMoveUp = {
                            if (index > 0) {
                                val mutable = steps.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index - 1, item)
                                steps = mutable
                            }
                        },
                        onMoveDown = {
                            if (index < steps.lastIndex) {
                                val mutable = steps.toMutableList()
                                val item = mutable.removeAt(index)
                                mutable.add(index + 1, item)
                                steps = mutable
                            }
                        },
                        onDelete = {
                            steps = steps.filterIndexed { i, _ -> i != index }
                        }
                    )
                }

                // ADD NEXT STEP NODE
                item {
                    FlowConnectorPipe()
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showAddStepDialog = true },
                            enabled = steps.size < 25,
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("add_flow_step_button")
                        ) {
                            Icon(imageVector = Icons.Filled.Add, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(copy.addStep)
                        }
                        Button(
                            onClick = {
                                onOpenSimulator(draftFlow)
                                showSimulatorSheet = true
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = StatusActiveGreen),
                            shape = RoundedCornerShape(16.dp),
                            modifier = Modifier
                                .weight(1f)
                                .defaultMinSize(minHeight = 50.dp)
                                .testTag("test_flow_bottom_button")
                        ) {
                            Icon(imageVector = Icons.Filled.PlayArrow, contentDescription = null)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(copy.testFlow)
                        }
                    }
                    Spacer(modifier = Modifier.height(28.dp))
                }
            }
        }
    }

    if (showTriggerEditor) {
        AlertDialog(
            onDismissRequest = { showTriggerEditor = false },
            title = { Text(copy.t("កែប្រែ Trigger & ឈ្មោះ Flow", "Edit Flow Trigger")) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = name,
                        onValueChange = { name = it.take(100) },
                        label = { Text(copy.t("ឈ្មោះ Flow", "Flow Name")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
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
                                selected = triggerType == item,
                                onClick = { triggerType = item },
                                label = { Text(if (isKhmer) item.labelKm else item.labelEn) }
                            )
                        }
                    }
                    OutlinedTextField(
                        value = triggerKeyword,
                        onValueChange = { triggerKeyword = it.take(100) },
                        label = { Text(copy.t("ពាក្យគន្លឹះ", "Keyword")) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(onClick = { showTriggerEditor = false }) { Text(copy.t("រួចរាល់", "Done")) }
            }
        )
    }

    if (showAddStepDialog) {
        StepEditorDialog(
            initialStep = null,
            isKhmer = isKhmer,
            onDismiss = { showAddStepDialog = false },
            onSave = { newStep ->
                steps = (steps + newStep).take(25)
                showAddStepDialog = false
            }
        )
    }

    val editIdx = editingStepIndex
    if (editIdx != null && editIdx in steps.indices) {
        StepEditorDialog(
            initialStep = steps[editIdx],
            isKhmer = isKhmer,
            onDismiss = { editingStepIndex = null },
            onSave = { updated ->
                steps = steps.mapIndexed { i, old -> if (i == editIdx) updated else old }
                editingStepIndex = null
            }
        )
    }

    if (showSimulatorSheet) {
        ModalBottomSheet(onDismissRequest = { showSimulatorSheet = false }) {
            FlowSimulatorSheet(
                flow = draftFlow,
                isKhmer = isKhmer,
                messages = simMessages,
                isRunning = simRunning,
                onSendInput = { input -> onRunSimulatorInput(draftFlow, input) }
            )
        }
    }
}

@Composable
private fun FlowConnectorPipe() {
    val strokeColor = MaterialTheme.colorScheme.primary.copy(alpha = 0.55f)
    Canvas(
        modifier = Modifier
            .width(36.dp)
            .height(34.dp)
    ) {
        val midX = size.width / 2f
        val path = Path().apply {
            moveTo(midX, 0f)
            cubicTo(midX, size.height * 0.4f, midX, size.height * 0.6f, midX, size.height)
        }
        drawPath(
            path = path,
            color = strokeColor,
            style = Stroke(
                width = 2.5.dp.toPx(),
                pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
            )
        )
        drawCircle(color = strokeColor, radius = 4.dp.toPx(), center = Offset(midX, size.height - 4.dp.toPx()))
    }
}

private fun stepAccent(type: StepType): Color = when (type) {
    StepType.MESSAGE -> BrandBlue
    StepType.DELAY -> StatusPausedAmber
    StepType.TAG -> StatusActiveGreen
    StepType.CONDITION -> Color(0xFF0EA5E9)
    StepType.AI_REPLY -> StatusAiPurple
}

private fun stepIcon(type: StepType): ImageVector = when (type) {
    StepType.MESSAGE -> Icons.AutoMirrored.Filled.Chat
    StepType.DELAY -> Icons.Filled.Schedule
    StepType.TAG -> Icons.Filled.LocalOffer
    StepType.CONDITION -> Icons.Filled.CallSplit
    StepType.AI_REPLY -> Icons.Filled.AutoAwesome
}

@Composable
private fun FlowStepNodeCard(
    index: Int,
    total: Int,
    step: FlowStep,
    isKhmer: Boolean,
    onEdit: () -> Unit,
    onMoveUp: () -> Unit,
    onMoveDown: () -> Unit,
    onDelete: () -> Unit
) {
    val type = StepType.fromCode(step.type)
    val accent = stepAccent(type)

    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.5.dp, accent.copy(alpha = 0.55f)),
        tonalElevation = 1.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onEdit)
            .testTag("flow_step_node_$index")
    ) {
        Column(
            modifier = Modifier.padding(15.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(34.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(accent.copy(alpha = 0.15f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = stepIcon(type),
                        contentDescription = type.labelEn,
                        tint = accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "#${index + 1} · ${if (isKhmer) type.labelKm else type.labelEn}",
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = step.title.ifBlank { if (isKhmer) type.labelKm else type.labelEn },
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                }
                Row {
                    if (index > 0) {
                        IconButton(onClick = onMoveUp, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.ArrowUpward, contentDescription = "Move up", modifier = Modifier.size(18.dp))
                        }
                    }
                    if (index < total - 1) {
                        IconButton(onClick = onMoveDown, modifier = Modifier.size(36.dp)) {
                            Icon(Icons.Filled.ArrowDownward, contentDescription = "Move down", modifier = Modifier.size(18.dp))
                        }
                    }
                    IconButton(onClick = onDelete, modifier = Modifier.size(36.dp)) {
                        Icon(
                            Icons.Filled.DeleteOutline,
                            contentDescription = "Delete step",
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            if (step.content.isNotBlank()) {
                Text(
                    text = step.content,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
            if (step.actionValue.isNotBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = accent.copy(alpha = 0.12f)
                ) {
                    Text(
                        text = step.actionValue,
                        style = MaterialTheme.typography.labelSmall,
                        color = accent,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StepEditorDialog(
    initialStep: FlowStep?,
    isKhmer: Boolean,
    onDismiss: () -> Unit,
    onSave: (FlowStep) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var type by remember { mutableStateOf(StepType.fromCode(initialStep?.type)) }
    var title by remember { mutableStateOf(initialStep?.title.orEmpty()) }
    var content by remember { mutableStateOf(initialStep?.content.orEmpty()) }
    var actionValue by remember { mutableStateOf(initialStep?.actionValue.orEmpty()) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text(
                if (initialStep == null) copy.addStep else copy.t("កែប្រែជំហាន", "Edit Step"),
                fontWeight = FontWeight.Bold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(StepType.entries, key = { it.code }) { item ->
                        FilterChip(
                            selected = type == item,
                            onClick = { type = item },
                            label = { Text(if (isKhmer) item.labelKm else item.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it.take(80) },
                    label = { Text(copy.t("ចំណងជើងជំហាន", "Step Title")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = content,
                    onValueChange = { content = it.take(1000) },
                    label = {
                        Text(
                            when (type) {
                                StepType.MESSAGE -> copy.t("ខ្លឹមសារសារ Bot", "Bot Message Text")
                                StepType.AI_REPLY -> copy.t("ការណែនាំសម្រាប់ AI", "AI Agent Instructions")
                                StepType.CONDITION -> copy.t("ការពិពណ៌នាលក្ខខណ្ឌ", "Condition Details")
                                StepType.DELAY -> copy.t("កំណត់សម្គាល់ការរង់ចាំ", "Delay Note")
                                StepType.TAG -> copy.t("កំណត់សម្គាល់ Tag", "Tag Description")
                            }
                        )
                    },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = actionValue,
                    onValueChange = { actionValue = it.take(100) },
                    label = {
                        Text(
                            when (type) {
                                StepType.MESSAGE -> copy.t("ប៊ូតុង Quick Reply (ស្រេចចិត្ត)", "Quick Reply Button (optional)")
                                StepType.TAG -> copy.t("ឈ្មោះ Tag (ឧ. VIP)", "Tag Name (e.g. VIP)")
                                StepType.DELAY -> copy.t("រយៈពេល (ឧ. 10 min)", "Duration (e.g. 10 min)")
                                StepType.CONDITION -> copy.t("លក្ខខណ្ឌ (ឧ. has_tag:VIP)", "Rule (e.g. has_tag:VIP)")
                                StepType.AI_REPLY -> copy.t("សម្លេងឆ្លើយតប (ឧ. Friendly)", "Tone (e.g. Friendly)")
                            }
                        )
                    },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onSave(
                        FlowStep(
                            id = initialStep?.id ?: UUID.randomUUID().toString().take(8),
                            type = type.code,
                            title = title.ifBlank { if (isKhmer) type.labelKm else type.labelEn },
                            content = content,
                            actionValue = actionValue
                        )
                    )
                }
            ) {
                Text(copy.saveChanges)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.t("បោះបង់", "Cancel")) }
        }
    )
}

@Composable
private fun FlowSimulatorSheet(
    flow: AutomationFlow,
    isKhmer: Boolean,
    messages: List<SimMessage>,
    isRunning: Boolean,
    onSendInput: (String) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var input by remember { mutableStateOf("") }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = copy.t("សាកល្បង Bot ផ្ទាល់ (Preview)", "Live Bot Simulator"),
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = flow.name,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            ChannelBadge(channel = ChannelType.fromCode(flow.channel), isKhmer = isKhmer)
        }

        LazyColumn(
            modifier = Modifier
                .fillMaxWidth()
                .height(300.dp)
                .clip(RoundedCornerShape(16.dp))
                .background(MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.4f))
                .padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.id }) { msg ->
                Column(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalAlignment = if (msg.fromBot) Alignment.Start else Alignment.End
                ) {
                    if (msg.badge != null) {
                        Text(
                            text = msg.badge,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.padding(bottom = 2.dp)
                        )
                    }
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = if (msg.fromBot) MaterialTheme.colorScheme.surface else BrandBlue
                    ) {
                        Text(
                            text = msg.text,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (msg.fromBot) MaterialTheme.colorScheme.onSurface else Color.White,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp)
                        )
                    }
                    if (msg.quickReply != null) {
                        AssistChip(
                            onClick = { onSendInput(msg.quickReply) },
                            label = { Text(msg.quickReply) },
                            modifier = Modifier.padding(top = 4.dp)
                        )
                    }
                }
            }
            if (isRunning) {
                item {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        Text(
                            text = copy.t("Bot កំពុងឆ្លើយតប...", "Bot is replying..."),
                            style = MaterialTheme.typography.labelSmall
                        )
                    }
                }
            }
        }

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 16.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedTextField(
                value = input,
                onValueChange = { input = it },
                placeholder = { Text(copy.t("វាយសារសាកល្បង...", "Type test message...")) },
                singleLine = true,
                modifier = Modifier
                    .weight(1f)
                    .testTag("simulator_message_input")
            )
            Button(
                onClick = {
                    val toSend = input.trim()
                    if (toSend.isNotEmpty()) {
                        input = ""
                        onSendInput(toSend)
                    }
                },
                enabled = input.isNotBlank() && !isRunning,
                modifier = Modifier
                    .defaultMinSize(minHeight = 52.dp)
                    .testTag("simulator_send_button")
            ) {
                Icon(imageVector = Icons.AutoMirrored.Filled.Send, contentDescription = "Send")
            }
        }
    }
}
