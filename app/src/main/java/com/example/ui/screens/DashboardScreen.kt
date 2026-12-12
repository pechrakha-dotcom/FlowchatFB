package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.model.AutomationFlow
import com.example.model.ChannelType
import com.example.model.Contact
import com.example.model.FlowTemplate
import com.example.model.StarterTemplates
import com.example.model.UserWorkspace
import com.example.ui.components.ChannelBadge
import com.example.ui.components.KpiMetricCard
import com.example.ui.components.LanguageToggleChip
import com.example.ui.components.channelAccentColor
import com.example.ui.components.channelIcon
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.BrandCyan
import com.example.ui.theme.BrandMidnight
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusAiPurple
import com.example.ui.theme.StatusPausedAmber

@Composable
fun DashboardScreen(
    workspace: UserWorkspace?,
    flows: List<AutomationFlow>,
    contacts: List<Contact>,
    isKhmer: Boolean,
    onToggleLanguage: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleChannel: (ChannelType) -> Unit,
    onOpenAiBuilder: () -> Unit,
    onUseTemplate: (FlowTemplate) -> Unit,
    onOpenFlow: (AutomationFlow) -> Unit,
    onNavigateToFlows: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    val connectedChannels = workspace?.channels ?: listOf("MESSENGER", "INSTAGRAM", "TELEGRAM")
    val activeFlowsCount = flows.count { it.active }
    val totalRuns = flows.sumOf { it.runsCount }
    val openChatsCount = contacts.count { it.conversationStatus == "OPEN" }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Top Brand Bar
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = workspace?.workspaceName?.ifBlank { "FlowChat Studio" } ?: "FlowChat Studio",
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = copy.t("ប្រព័ន្ធគ្រប់គ្រង Chat Automation", "Chat Marketing Automation Hub"),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LanguageToggleChip(isKhmer = isKhmer, onToggle = onToggleLanguage)
                    IconButton(
                        onClick = onOpenSettings,
                        modifier = Modifier
                            .size(48.dp)
                            .testTag("workspace_settings_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Settings,
                            contentDescription = copy.workspaceSettings,
                            tint = MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            }
        }

        // Hero Studio Banner + AI Flow Builder CTA
        item {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(176.dp)
                    .clip(RoundedCornerShape(22.dp))
                    .clickable(onClick = onOpenAiBuilder)
                    .testTag("dashboard_ai_hero_card")
            ) {
                Image(
                    painter = painterResource(id = R.drawable.img_studio_hero_1797064999690),
                    contentDescription = "AI Flow Studio banner",
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(
                            Brush.horizontalGradient(
                                colors = listOf(
                                    BrandMidnight.copy(alpha = 0.92f),
                                    BrandMidnight.copy(alpha = 0.55f),
                                    BrandMidnight.copy(alpha = 0.18f)
                                )
                            )
                        )
                )
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(18.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Surface(
                        shape = RoundedCornerShape(999.dp),
                        color = StatusAiPurple.copy(alpha = 0.35f),
                        border = BorderStroke(1.dp, BrandCyan.copy(alpha = 0.45f))
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = BrandCyan,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = copy.aiBuilderTitle,
                                style = MaterialTheme.typography.labelSmall,
                                color = Color.White,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(
                            text = copy.aiBuilderSubtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = Color(0xFFD8E4FA),
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        Button(
                            onClick = onOpenAiBuilder,
                            colors = ButtonDefaults.buttonColors(
                                containerColor = BrandBlue,
                                contentColor = Color.White
                            ),
                            shape = RoundedCornerShape(12.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 42.dp)
                                .testTag("dashboard_generate_ai_flow_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(copy.generateWithAi, style = MaterialTheme.typography.labelLarge)
                        }
                    }
                }
            }
        }

        // KPI Grid (2x2)
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        label = copy.totalContacts,
                        value = contacts.size.toString(),
                        icon = Icons.Filled.People,
                        accent = BrandBlue,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = copy.activeFlows,
                        value = "$activeFlowsCount/${flows.size}",
                        icon = Icons.Filled.AccountTree,
                        accent = StatusActiveGreen,
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    KpiMetricCard(
                        label = copy.totalRuns,
                        value = totalRuns.toString(),
                        icon = Icons.Filled.Bolt,
                        accent = StatusAiPurple,
                        modifier = Modifier.weight(1f)
                    )
                    KpiMetricCard(
                        label = copy.openChats,
                        value = openChatsCount.toString(),
                        icon = Icons.Filled.Forum,
                        accent = StatusPausedAmber,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }

        // Connected Channels Toggle Row
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = copy.connectedChannels,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ChannelType.contactChannels, key = { it.code }) { channel ->
                        val connected = channel.code in connectedChannels
                        val accent = channelAccentColor(channel)
                        Surface(
                            shape = RoundedCornerShape(16.dp),
                            color = if (connected) accent.copy(alpha = 0.14f) else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(
                                1.2.dp,
                                if (connected) accent else MaterialTheme.colorScheme.outline
                            ),
                            modifier = Modifier
                                .defaultMinSize(minHeight = 48.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onToggleChannel(channel) }
                                .testTag("channel_toggle_${channel.code.lowercase()}")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(28.dp)
                                        .clip(CircleShape)
                                        .background(accent.copy(alpha = 0.18f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = channelIcon(channel),
                                        contentDescription = channel.labelEn,
                                        tint = accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                                Column {
                                    Text(
                                        text = channel.labelEn,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (connected) copy.t("បានភ្ជាប់", "Connected") else copy.t("ចុចដើម្បីភ្ជាប់", "Tap to connect"),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (connected) accent else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                if (connected) {
                                    Icon(
                                        imageVector = Icons.Filled.CheckCircle,
                                        contentDescription = null,
                                        tint = accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Quick-Start Templates Carousel
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = copy.quickTemplates,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onBackground
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    items(StarterTemplates.all, key = { it.id }) { tpl ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = MaterialTheme.colorScheme.surface,
                            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.7f)),
                            modifier = Modifier
                                .width(264.dp)
                                .testTag("template_card_${tpl.id}")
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
                                    ChannelBadge(channel = tpl.channel, isKhmer = isKhmer)
                                    Text(
                                        text = "${tpl.steps.size} ${copy.t("ជំហាន", "steps")}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Text(
                                    text = if (isKhmer) tpl.nameKm else tpl.nameEn,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = if (isKhmer) tpl.descKm else tpl.descEn,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    minLines = 2,
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Button(
                                    onClick = { onUseTemplate(tpl) },
                                    shape = RoundedCornerShape(12.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .defaultMinSize(minHeight = 44.dp)
                                        .testTag("use_template_${tpl.id}")
                                ) {
                                    Text(copy.useTemplate, style = MaterialTheme.typography.labelLarge)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Recent Flows Preview
        if (flows.isNotEmpty()) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = copy.t("Flows ថ្មីៗរបស់អ្នក", "Recent Automations"),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = copy.t("មើលទាំងអស់", "View all"),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .clickable(onClick = onNavigateToFlows)
                            .padding(horizontal = 8.dp, vertical = 6.dp)
                    )
                }
            }
            items(flows.take(3), key = { it.id }) { flow ->
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline.copy(alpha = 0.65f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(MaterialTheme.shapes.medium)
                        .clickable { onOpenFlow(flow) }
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        val channel = ChannelType.fromCode(flow.channel)
                        val accent = channelAccentColor(channel)
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(accent.copy(alpha = 0.14f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AccountTree,
                                contentDescription = null,
                                tint = accent,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = flow.name,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "${flow.steps.size} ${copy.t("ជំហាន", "steps")} · ${flow.runsCount} ${copy.t("ដង", "runs")}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        ChannelBadge(channel = channel, isKhmer = isKhmer)
                    }
                }
            }
        }
    }
}
