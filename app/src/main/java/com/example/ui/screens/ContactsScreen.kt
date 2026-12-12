package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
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
import com.example.model.ChannelType
import com.example.model.Contact
import com.example.ui.components.ContactAvatar
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.StatusPill
import com.example.ui.strings.AppCopy
import com.example.ui.theme.BrandBlue
import com.example.ui.theme.StatusActiveGreen
import com.example.ui.theme.StatusPausedAmber

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun ContactsScreen(
    contacts: List<Contact>,
    isKhmer: Boolean,
    onCreateContact: (String, String, ChannelType, List<String>, String) -> Unit,
    onUpdateContact: (String, String, String, ChannelType, Boolean, List<String>, String) -> Unit,
    onDeleteContact: (String) -> Unit,
    onOpenLiveChat: (Contact) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var searchQuery by remember { mutableStateOf("") }
    var channelFilter by remember { mutableStateOf<ChannelType?>(null) }
    var showAddDialog by remember { mutableStateOf(false) }
    var selectedContact by remember { mutableStateOf<Contact?>(null) }

    val filtered = remember(contacts, searchQuery, channelFilter) {
        val q = searchQuery.trim()
        contacts.filter { c ->
            val matchChannel = channelFilter == null || c.channel == channelFilter!!.code
            val matchQuery = q.isEmpty() ||
                c.name.contains(q, ignoreCase = true) ||
                c.handle.contains(q, ignoreCase = true) ||
                c.tags.any { it.contains(q, ignoreCase = true) }
            matchChannel && matchQuery
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 96.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = copy.t("អតិថិជន CRM (Contacts)", "Audience Contacts"),
                        style = MaterialTheme.typography.headlineSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = searchQuery,
                        onValueChange = { searchQuery = it },
                        placeholder = { Text(copy.searchContacts) },
                        leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                        singleLine = true,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("contacts_search_input")
                    )
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item {
                            FilterChip(
                                selected = channelFilter == null,
                                onClick = { channelFilter = null },
                                label = { Text("${copy.t("ទាំងអស់", "All")} (${contacts.size})") }
                            )
                        }
                        items(ChannelType.contactChannels, key = { it.code }) { ch ->
                            FilterChip(
                                selected = channelFilter == ch,
                                onClick = { channelFilter = if (channelFilter == ch) null else ch },
                                label = { Text(ch.labelEn) }
                            )
                        }
                    }
                }
            }

            if (filtered.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Filled.People,
                        title = copy.t("មិនទាន់មានអតិថិជនទេ", "No contacts yet"),
                        subtitle = copy.t(
                            "បន្ថែមអតិថិជន ដើម្បីគ្រប់គ្រង Tags, សាកល្បង Live Chat និងផ្ញើ Broadcast។",
                            "Add contacts to organize audience tags, launch Live Chat threads, and send targeted broadcasts."
                        ),
                        actionLabel = copy.addContact,
                        onAction = { showAddDialog = true }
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
                            .clickable { selectedContact = contact }
                            .testTag("contact_card_${contact.id}")
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                ContactAvatar(name = contact.name, channel = ch)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = contact.name,
                                        style = MaterialTheme.typography.titleMedium,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = contact.handle,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                StatusPill(
                                    text = if (contact.subscribed) copy.t("បានជាវ", "Subscribed") else copy.t("ឈប់ជាវ", "Opted out"),
                                    color = if (contact.subscribed) StatusActiveGreen else StatusPausedAmber
                                )
                                IconButton(
                                    onClick = { onOpenLiveChat(contact) },
                                    modifier = Modifier
                                        .size(44.dp)
                                        .testTag("contact_open_chat_${contact.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Forum,
                                        contentDescription = copy.navLiveChat,
                                        tint = BrandBlue
                                    )
                                }
                            }

                            if (contact.tags.isNotEmpty()) {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    contact.tags.forEach { tag ->
                                        Surface(
                                            shape = RoundedCornerShape(999.dp),
                                            color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f)
                                        ) {
                                            Text(
                                                text = "#$tag",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }

        FloatingActionButton(
            onClick = { showAddDialog = true },
            containerColor = BrandBlue,
            contentColor = Color.White,
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .testTag("add_contact_fab")
        ) {
            Icon(imageVector = Icons.Filled.Add, contentDescription = copy.addContact)
        }
    }

    if (showAddDialog) {
        AddContactDialog(
            isKhmer = isKhmer,
            onDismiss = { showAddDialog = false },
            onCreate = { name, handle, channel, tags, notes ->
                onCreateContact(name, handle, channel, tags, notes)
                showAddDialog = false
            }
        )
    }

    val activeContact = selectedContact
    if (activeContact != null) {
        ModalBottomSheet(onDismissRequest = { selectedContact = null }) {
            ContactDetailSheet(
                contact = activeContact,
                isKhmer = isKhmer,
                onSave = { name, handle, ch, subscribed, tags, notes ->
                    onUpdateContact(activeContact.id, name, handle, ch, subscribed, tags, notes)
                    selectedContact = null
                },
                onOpenChat = {
                    selectedContact = null
                    onOpenLiveChat(activeContact)
                },
                onDelete = {
                    onDeleteContact(activeContact.id)
                    selectedContact = null
                }
            )
        }
    }
}

@Composable
private fun AddContactDialog(
    isKhmer: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, String, ChannelType, List<String>, String) -> Unit
) {
    val copy = AppCopy(isKhmer)
    var name by remember { mutableStateOf("") }
    var handle by remember { mutableStateOf("") }
    var channel by remember { mutableStateOf(ChannelType.MESSENGER) }
    var tagsRaw by remember { mutableStateOf("VIP, NewLead") }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(copy.addContact, fontWeight = FontWeight.Bold) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it.take(80) },
                    label = { Text(copy.t("ឈ្មោះអតិថិជន", "Full Name")) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("new_contact_name_input")
                )
                OutlinedTextField(
                    value = handle,
                    onValueChange = { handle = it.take(80) },
                    label = { Text(copy.t("Username / លេខទូរស័ព្ទ", "Handle or Phone")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(ChannelType.contactChannels, key = { it.code }) { item ->
                        FilterChip(
                            selected = channel == item,
                            onClick = { channel = item },
                            label = { Text(item.labelEn) }
                        )
                    }
                }
                OutlinedTextField(
                    value = tagsRaw,
                    onValueChange = { tagsRaw = it.take(160) },
                    label = { Text(copy.t("Tags (បំបែកដោយក្បៀស)", "Tags (comma-separated)")) },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it.take(500) },
                    label = { Text(copy.t("កំណត់សម្គាល់ CRM", "CRM Notes")) },
                    minLines = 2,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    onCreate(name, handle, channel, tags, notes)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier.testTag("confirm_add_contact_button")
            ) {
                Text(copy.t("បន្ថែម", "Add"))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(copy.t("បោះបង់", "Cancel")) }
        }
    )
}

@Composable
private fun ContactDetailSheet(
    contact: Contact,
    isKhmer: Boolean,
    onSave: (String, String, ChannelType, Boolean, List<String>, String) -> Unit,
    onOpenChat: () -> Unit,
    onDelete: () -> Unit
) {
    val copy = AppCopy(isKhmer)
    var name by remember(contact.id) { mutableStateOf(contact.name) }
    var handle by remember(contact.id) { mutableStateOf(contact.handle) }
    var channel by remember(contact.id) { mutableStateOf(ChannelType.fromCode(contact.channel)) }
    var subscribed by remember(contact.id) { mutableStateOf(contact.subscribed) }
    var tagsRaw by remember(contact.id) { mutableStateOf(contact.tags.joinToString(", ")) }
    var notes by remember(contact.id) { mutableStateOf(contact.notes) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 10.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = copy.t("ព័ត៌មានអតិថិជន CRM", "Contact CRM Profile"),
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold
            )
            IconButton(onClick = onDelete) {
                Icon(Icons.Filled.DeleteOutline, contentDescription = "Delete", tint = MaterialTheme.colorScheme.error)
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it.take(80) },
            label = { Text(copy.t("ឈ្មោះ", "Name")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = handle,
            onValueChange = { handle = it.take(80) },
            label = { Text(copy.t("Handle / Phone", "Handle / Phone")) },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = tagsRaw,
            onValueChange = { tagsRaw = it.take(160) },
            label = { Text("Tags") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth()
        )
        OutlinedTextField(
            value = notes,
            onValueChange = { notes = it.take(1000) },
            label = { Text(copy.t("កំណត់សម្គាល់", "Notes")) },
            minLines = 2,
            modifier = Modifier.fillMaxWidth()
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(copy.t("ទទួលសារផ្សព្វផ្សាយ (Opt-in)", "Marketing Opt-in"))
            Switch(checked = subscribed, onCheckedChange = { subscribed = it })
        }
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            OutlinedButton(
                onClick = onOpenChat,
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Icon(Icons.Filled.Forum, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(6.dp))
                Text(copy.navLiveChat)
            }
            Button(
                onClick = {
                    val tags = tagsRaw.split(",").map { it.trim() }.filter { it.isNotEmpty() }.take(10)
                    onSave(name, handle, channel, subscribed, tags, notes)
                },
                enabled = name.isNotBlank(),
                modifier = Modifier
                    .weight(1f)
                    .defaultMinSize(minHeight = 48.dp)
            ) {
                Text(copy.saveChanges)
            }
        }
        Spacer(modifier = Modifier.height(18.dp))
    }
}
