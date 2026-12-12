package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.AiCopilotRepository
import com.example.data.FlowChatRepository
import com.example.data.GeneratedFlowDraft
import com.example.model.AutomationFlow
import com.example.model.BroadcastCampaign
import com.example.model.ChannelType
import com.example.model.ChatMessage
import com.example.model.Contact
import com.example.model.FlowStep
import com.example.model.FlowTemplate
import com.example.model.StepType
import com.example.model.TriggerType
import com.example.model.UiState
import com.example.model.UserWorkspace
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "FlowChatVM"
private const val STOP_TIMEOUT_MS = 5000L

data class SimMessage(
    val id: String,
    val fromBot: Boolean,
    val text: String,
    val badge: String? = null,
    val quickReply: String? = null
)

sealed interface AiTaskState<out T> {
    data object Idle : AiTaskState<Nothing>
    data object Loading : AiTaskState<Nothing>
    data class Success<T>(val data: T) : AiTaskState<T>
    data class Error(val message: String) : AiTaskState<Nothing>
}

@OptIn(ExperimentalCoroutinesApi::class)
class FlowChatViewModel(
    private val repository: FlowChatRepository,
    private val aiRepository: AiCopilotRepository,
    val currentUserId: String,
    private val userDisplayName: String
) : ViewModel() {

    private val _isKhmer = MutableStateFlow(true)
    val isKhmer: StateFlow<Boolean> = _isKhmer.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    private val _selectedContactId = MutableStateFlow<String?>(null)
    val selectedContactId: StateFlow<String?> = _selectedContactId.asStateFlow()

    private val _retryTick = MutableStateFlow(0)

    // --- REAL-TIME FIRESTORE STREAMS WITH TWO-TIER ERROR UNWRAPPING ---
    val workspaceState: StateFlow<UiState<UserWorkspace?>> =
        _retryTick.flatMapLatest { repository.observeWorkspace(currentUserId) }.asUiState("workspace")

    val flowsState: StateFlow<UiState<List<AutomationFlow>>> =
        _retryTick.flatMapLatest { repository.observeFlows(currentUserId) }.asUiState("flows")

    val contactsState: StateFlow<UiState<List<Contact>>> =
        _retryTick.flatMapLatest { repository.observeContacts(currentUserId) }.asUiState("contacts")

    val broadcastsState: StateFlow<UiState<List<BroadcastCampaign>>> =
        _retryTick.flatMapLatest { repository.observeBroadcasts(currentUserId) }.asUiState("broadcasts")

    val activeMessagesState: StateFlow<UiState<List<ChatMessage>>> =
        _selectedContactId.flatMapLatest { contactId ->
            if (contactId.isNullOrBlank()) {
                flowOf(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(currentUserId, contactId)
                    .map<List<ChatMessage>, UiState<List<ChatMessage>>> { UiState.Success(it) }
                    .catch { error -> emit(unwrapFlowError(error, "messages")) }
            }
        }.stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
            initialValue = UiState.Loading
        )

    // --- AI COPILOT STATES ---
    private val _aiFlowState = MutableStateFlow<AiTaskState<GeneratedFlowDraft>>(AiTaskState.Idle)
    val aiFlowState: StateFlow<AiTaskState<GeneratedFlowDraft>> = _aiFlowState.asStateFlow()

    private val _aiRepliesState = MutableStateFlow<AiTaskState<List<String>>>(AiTaskState.Idle)
    val aiRepliesState: StateFlow<AiTaskState<List<String>>> = _aiRepliesState.asStateFlow()

    // --- FLOW SIMULATOR STATE ---
    private val _simMessages = MutableStateFlow<List<SimMessage>>(emptyList())
    val simMessages: StateFlow<List<SimMessage>> = _simMessages.asStateFlow()

    private val _simRunning = MutableStateFlow(false)
    val simRunning: StateFlow<Boolean> = _simRunning.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureWorkspaceInitialized(userDisplayName)
        }
    }

    private fun <T> Flow<T>.asUiState(label: String): StateFlow<UiState<T>> =
        this.map<T, UiState<T>> { UiState.Success(it) }
            .catch { error -> emit(unwrapFlowError(error, label)) }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MS),
                initialValue = UiState.Loading
            )

    private fun unwrapFlowError(error: Throwable, label: String): UiState.Error {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val root = firestoreError ?: error
        Log.w(TAG, "Error observing $label", root)
        return UiState.Error(root.message ?: "Failed to load $label")
    }

    fun toggleLanguage() {
        _isKhmer.value = !_isKhmer.value
    }

    fun clearSnackbar() {
        _snackbarMessage.value = null
    }

    private fun notifyUser(km: String, en: String) {
        _snackbarMessage.value = if (_isKhmer.value) km else en
    }

    fun retrySync() {
        _retryTick.value += 1
        viewModelScope.launch {
            repository.ensureWorkspaceInitialized(userDisplayName)
        }
    }

    // --- WORKSPACE ACTIONS ---
    fun toggleChannelConnection(channel: ChannelType) {
        val current = (workspaceState.value as? UiState.Success)?.data?.channels ?: emptyList()
        val updated = if (channel.code in current) {
            current.filterNot { it == channel.code }
        } else {
            (current + channel.code).distinct().take(6)
        }
        viewModelScope.launch {
            val result = repository.updateWorkspaceChannels(updated, userDisplayName)
            result.onFailure {
                notifyUser("មិនអាចកែប្រែបណ្តាញបានទេ៖ ${it.localizedMessage}", "Failed to update channels: ${it.localizedMessage}")
            }
        }
    }

    fun updateWorkspaceName(displayName: String, workspaceName: String) {
        viewModelScope.launch {
            repository.updateWorkspaceName(displayName, workspaceName)
                .onSuccess { notifyUser("បានរក្សាទុកឈ្មោះ Workspace", "Workspace updated") }
                .onFailure { notifyUser("បរាជ័យក្នុងការរក្សាទុក៖ ${it.localizedMessage}", "Update failed: ${it.localizedMessage}") }
        }
    }

    // --- AUTOMATION FLOW ACTIONS ---
    fun createFlowFromTemplate(template: FlowTemplate, onCreated: (String) -> Unit = {}) {
        viewModelScope.launch {
            val title = if (_isKhmer.value) template.nameKm else template.nameEn
            repository.createFlow(
                name = title,
                channel = template.channel,
                triggerType = template.triggerType,
                triggerKeyword = template.triggerKeyword,
                steps = template.steps,
                active = true
            ).onSuccess { newId ->
                notifyUser("បានបង្កើត Flow ពីគំរូដោយជោគជ័យ", "Flow created from template")
                onCreated(newId)
            }.onFailure {
                notifyUser("មិនអាចបង្កើត Flow បានទេ៖ ${it.localizedMessage}", "Failed to create flow: ${it.localizedMessage}")
            }
        }
    }

    fun createNewFlow(
        name: String,
        channel: ChannelType,
        triggerType: TriggerType,
        triggerKeyword: String,
        steps: List<FlowStep>,
        onCreated: (String) -> Unit = {}
    ) {
        viewModelScope.launch {
            repository.createFlow(
                name = name,
                channel = channel,
                triggerType = triggerType,
                triggerKeyword = triggerKeyword,
                steps = steps,
                active = true
            ).onSuccess { newId ->
                notifyUser("បានបង្កើត Automation ថ្មី", "Automation created")
                onCreated(newId)
            }.onFailure {
                notifyUser("បរាជ័យ៖ ${it.localizedMessage}", "Error: ${it.localizedMessage}")
            }
        }
    }

    fun saveFlowChanges(
        flowId: String,
        name: String,
        channel: ChannelType,
        triggerType: TriggerType,
        triggerKeyword: String,
        active: Boolean,
        steps: List<FlowStep>
    ) {
        viewModelScope.launch {
            repository.updateFlow(
                flowId = flowId,
                name = name,
                channel = channel,
                triggerType = triggerType,
                triggerKeyword = triggerKeyword,
                active = active,
                steps = steps
            ).onSuccess {
                notifyUser("បានរក្សាទុកការកែប្រែ Flow", "Flow saved")
            }.onFailure {
                notifyUser("រក្សាទុកបរាជ័យ៖ ${it.localizedMessage}", "Save failed: ${it.localizedMessage}")
            }
        }
    }

    fun toggleFlowActive(flow: AutomationFlow) {
        viewModelScope.launch {
            repository.toggleFlowActive(flow.id, !flow.active)
                .onFailure {
                    notifyUser("មិនអាចប្តូរស្ថានភាពបានទេ៖ ${it.localizedMessage}", "Toggle failed: ${it.localizedMessage}")
                }
        }
    }

    fun deleteFlow(flowId: String, onDeleted: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteFlow(flowId)
                .onSuccess {
                    notifyUser("បានលុប Automation", "Automation deleted")
                    onDeleted()
                }
                .onFailure {
                    notifyUser("លុបបរាជ័យ៖ ${it.localizedMessage}", "Delete failed: ${it.localizedMessage}")
                }
        }
    }

    // --- AI FLOW GENERATOR ---
    fun generateAiFlow(prompt: String) {
        if (prompt.isBlank()) return
        viewModelScope.launch {
            _aiFlowState.value = AiTaskState.Loading
            try {
                val draft = aiRepository.generateFlowFromPrompt(prompt.trim(), _isKhmer.value)
                _aiFlowState.value = AiTaskState.Success(draft)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI flow generation timed out", e)
                _aiFlowState.value = AiTaskState.Error(
                    if (_isKhmer.value) "អស់ពេលរង់ចាំ AI សូមព្យាយាមម្តងទៀត។" else "AI generation timed out. Please try again."
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI flow generation failed", e)
                _aiFlowState.value = AiTaskState.Error(e.localizedMessage ?: "AI generation failed.")
            }
        }
    }

    fun resetAiFlowState() {
        _aiFlowState.value = AiTaskState.Idle
    }

    // --- FLOW SIMULATOR ---
    fun resetSimulator(flow: AutomationFlow) {
        val triggerLabel = TriggerType.fromCode(flow.triggerType).let {
            if (_isKhmer.value) it.labelKm else it.labelEn
        }
        val hint = if (flow.triggerKeyword.isNotBlank()) {
            if (_isKhmer.value) {
                "សាកល្បងវាយពាក្យ \"${flow.triggerKeyword}\" ឬចុចប៊ូតុងខាងក្រោម ដើម្បីដំណើរការ $triggerLabel។"
            } else {
                "Type \"${flow.triggerKeyword}\" or tap below to test $triggerLabel."
            }
        } else {
            if (_isKhmer.value) "វាយសារណាមួយ ដើម្បីសាកល្បង Flow នេះ។" else "Send any message to test this flow."
        }
        _simMessages.value = listOf(
            SimMessage(
                id = "sys_init",
                fromBot = true,
                text = hint,
                badge = "Simulator",
                quickReply = flow.triggerKeyword.ifBlank { if (_isKhmer.value) "សួស្តី" else "Hello" }
            )
        )
    }

    fun runSimulatorInput(flow: AutomationFlow, userInput: String) {
        val trimmed = userInput.trim()
        if (trimmed.isEmpty() || _simRunning.value) return
        val userMsg = SimMessage(id = "u_${System.currentTimeMillis()}", fromBot = false, text = trimmed)
        _simMessages.value = _simMessages.value + userMsg

        viewModelScope.launch {
            _simRunning.value = true
            try {
                val keyword = flow.triggerKeyword.trim()
                val matches = keyword.isEmpty() ||
                    trimmed.contains(keyword, ignoreCase = true) ||
                    flow.triggerType == TriggerType.WELCOME.code

                if (!matches) {
                    _simMessages.value = _simMessages.value + SimMessage(
                        id = "nomatch_${System.currentTimeMillis()}",
                        fromBot = true,
                        text = if (_isKhmer.value) {
                            "មិនទាន់ត្រូវនឹងពាក្យគន្លឹះ \"$keyword\" ទេ។ សូមសាកល្បងវាយ \"$keyword\"។"
                        } else {
                            "Did not match keyword \"$keyword\". Try typing \"$keyword\"."
                        },
                        badge = "Trigger Check",
                        quickReply = keyword
                    )
                    return@launch
                }

                val steps = flow.parsedSteps()
                for ((idx, step) in steps.withIndex()) {
                    val stepType = StepType.fromCode(step.type)
                    when (stepType) {
                        StepType.MESSAGE -> {
                            _simMessages.value = _simMessages.value + SimMessage(
                                id = "b_${idx}_${System.currentTimeMillis()}",
                                fromBot = true,
                                text = step.content.ifBlank { step.title },
                                badge = step.title.ifBlank { "Message" },
                                quickReply = step.actionValue.ifBlank { null }
                            )
                        }
                        StepType.TAG -> {
                            val tagLabel = step.actionValue.ifBlank { "Tagged" }
                            _simMessages.value = _simMessages.value + SimMessage(
                                id = "t_${idx}_${System.currentTimeMillis()}",
                                fromBot = true,
                                text = if (_isKhmer.value) "បានបន្ថែម Tag [$tagLabel] លើអតិថិជន" else "Applied tag [$tagLabel] to contact",
                                badge = "Action · Tag"
                            )
                        }
                        StepType.DELAY -> {
                            val delayText = step.actionValue.ifBlank { "5 min" }
                            _simMessages.value = _simMessages.value + SimMessage(
                                id = "d_${idx}_${System.currentTimeMillis()}",
                                fromBot = true,
                                text = if (_isKhmer.value) "រង់ចាំ $delayText (រំលងលឿនក្នុង Simulator)" else "Smart Delay: $delayText (fast-forwarded in Simulator)",
                                badge = "Delay"
                            )
                        }
                        StepType.CONDITION -> {
                            _simMessages.value = _simMessages.value + SimMessage(
                                id = "c_${idx}_${System.currentTimeMillis()}",
                                fromBot = true,
                                text = if (_isKhmer.value) {
                                    "ពិនិត្យលក្ខខណ្ឌ (${step.actionValue.ifBlank { step.content }}) → ពិត (True)"
                                } else {
                                    "Condition (${step.actionValue.ifBlank { step.content }}) → Matched"
                                },
                                badge = "Condition"
                            )
                        }
                        StepType.AI_REPLY -> {
                            val aiReply = try {
                                aiRepository.runAiBotStep(
                                    instruction = step.content.ifBlank { "Be a helpful business assistant." },
                                    customerMessage = trimmed,
                                    contactName = "Test Customer",
                                    preferKhmer = _isKhmer.value
                                )
                            } catch (e: CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                Log.e(TAG, "AI step failed in simulator", e)
                                "AI Error: ${e.localizedMessage ?: "Failed to generate reply"}"
                            }
                            _simMessages.value = _simMessages.value + SimMessage(
                                id = "ai_${idx}_${System.currentTimeMillis()}",
                                fromBot = true,
                                text = aiReply,
                                badge = "AI Step · Gemini"
                            )
                        }
                    }
                }
                if (flow.id.isNotBlank()) {
                    repository.recordFlowRun(flow.id, flow.runsCount)
                }
            } finally {
                _simRunning.value = false
            }
        }
    }

    // --- CONTACTS & LIVE CHAT ACTIONS ---
    fun selectContactForChat(contact: Contact?) {
        _selectedContactId.value = contact?.id
        _aiRepliesState.value = AiTaskState.Idle
        if (contact != null && contact.unreadCount > 0L) {
            viewModelScope.launch {
                repository.updateContactHandoff(
                    contactId = contact.id,
                    automationPaused = contact.automationPaused,
                    conversationStatus = contact.conversationStatus,
                    unreadCount = 0L
                )
            }
        }
    }

    fun createContact(
        name: String,
        handle: String,
        channel: ChannelType,
        tags: List<String>,
        notes: String
    ) {
        viewModelScope.launch {
            repository.createContact(name, handle, channel, tags, notes)
                .onSuccess { notifyUser("បានបន្ថែមអតិថិជនថ្មី", "Contact added") }
                .onFailure { notifyUser("បរាជ័យ៖ ${it.localizedMessage}", "Failed: ${it.localizedMessage}") }
        }
    }

    fun updateContactProfile(
        contactId: String,
        name: String,
        handle: String,
        channel: ChannelType,
        subscribed: Boolean,
        tags: List<String>,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateContactProfile(contactId, name, handle, channel, subscribed, tags, notes)
                .onSuccess { notifyUser("បានកែប្រែព័ត៌មានអតិថិជន", "Contact updated") }
                .onFailure { notifyUser("បរាជ័យ៖ ${it.localizedMessage}", "Update failed: ${it.localizedMessage}") }
        }
    }

    fun toggleContactAutomationPaused(contact: Contact) {
        viewModelScope.launch {
            val nextPaused = !contact.automationPaused
            repository.updateContactHandoff(
                contactId = contact.id,
                automationPaused = nextPaused,
                conversationStatus = contact.conversationStatus,
                unreadCount = 0L
            ).onSuccess {
                notifyUser(
                    if (nextPaused) "បានផ្អាក Bot (គ្រប់គ្រងដោយបុគ្គលិក)" else "បានបើក Bot ស្វ័យប្រវត្តិឡើងវិញ",
                    if (nextPaused) "Bot paused (Human takeover)" else "Bot automation resumed"
                )
            }
        }
    }

    fun toggleConversationStatus(contact: Contact) {
        viewModelScope.launch {
            val nextStatus = if (contact.conversationStatus == "OPEN") "CLOSED" else "OPEN"
            repository.updateContactHandoff(
                contactId = contact.id,
                automationPaused = contact.automationPaused,
                conversationStatus = nextStatus,
                unreadCount = 0L
            )
        }
    }

    fun deleteContact(contactId: String) {
        viewModelScope.launch {
            if (_selectedContactId.value == contactId) {
                _selectedContactId.value = null
            }
            repository.deleteContact(contactId)
                .onSuccess { notifyUser("បានលុបអតិថិជន", "Contact deleted") }
        }
    }

    fun sendAgentMessage(contact: Contact, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.sendMessage(contact = contact, senderType = "AGENT", text = clean)
                .onFailure { notifyUser("ផ្ញើសារបរាជ័យ៖ ${it.localizedMessage}", "Send failed: ${it.localizedMessage}") }
        }
    }

    fun simulateCustomerIncomingMessage(contact: Contact, text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            val sendRes = repository.sendMessage(contact = contact, senderType = "CUSTOMER", text = clean)
            if (sendRes.isFailure) return@launch

            // Auto-trigger matching active automation flow if bot is NOT paused!
            if (!contact.automationPaused) {
                val activeFlows = (flowsState.value as? UiState.Success)?.data.orEmpty().filter { it.active }
                val matchedFlow = activeFlows.firstOrNull { flow ->
                    val channelMatch = flow.channel == ChannelType.OMNICHANNEL.code || flow.channel == contact.channel
                    val kw = flow.triggerKeyword.trim()
                    val kwMatch = kw.isNotEmpty() && clean.contains(kw, ignoreCase = true)
                    channelMatch && kwMatch
                }
                if (matchedFlow != null) {
                    triggerFlowForContact(contact, matchedFlow, incomingCustomerText = clean)
                }
            }
        }
    }

    fun triggerFlowForContact(
        contact: Contact,
        flow: AutomationFlow,
        incomingCustomerText: String = ""
    ) {
        viewModelScope.launch {
            val steps = flow.parsedSteps()
            var appliedTag: String? = null
            var latestContact = contact
            for (step in steps) {
                when (StepType.fromCode(step.type)) {
                    StepType.TAG -> {
                        val tag = step.actionValue.trim()
                        if (tag.isNotEmpty()) {
                            appliedTag = tag
                            latestContact = latestContact.copy(tags = (latestContact.tags + tag).distinct().take(10))
                        }
                    }
                    StepType.MESSAGE -> {
                        val body = step.content.ifBlank { step.title }
                        if (body.isNotBlank()) {
                            repository.sendMessage(
                                contact = latestContact,
                                senderType = "BOT",
                                text = body,
                                flowName = flow.name,
                                extraTag = appliedTag
                            )
                            appliedTag = null
                        }
                    }
                    StepType.AI_REPLY -> {
                        try {
                            val aiText = aiRepository.runAiBotStep(
                                instruction = step.content.ifBlank { "Help the customer." },
                                customerMessage = incomingCustomerText.ifBlank { latestContact.lastMessage.ifBlank { "Hello" } },
                                contactName = latestContact.name,
                                preferKhmer = _isKhmer.value
                            )
                            repository.sendMessage(
                                contact = latestContact,
                                senderType = "BOT",
                                text = aiText,
                                flowName = "${flow.name} · AI",
                                extraTag = appliedTag
                            )
                            appliedTag = null
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            Log.e(TAG, "AI step failed during live chat flow", e)
                        }
                    }
                    StepType.DELAY, StepType.CONDITION -> Unit
                }
            }
            if (flow.id.isNotBlank()) {
                repository.recordFlowRun(flow.id, flow.runsCount)
            }
            notifyUser("បានផ្ញើ Flow '${flow.name}'", "Triggered flow '${flow.name}'")
        }
    }

    fun loadSmartRepliesForChat(contact: Contact) {
        val messages = (activeMessagesState.value as? UiState.Success)?.data.orEmpty()
        viewModelScope.launch {
            _aiRepliesState.value = AiTaskState.Loading
            try {
                val suggestions = aiRepository.generateSmartReplies(
                    contactName = contact.name,
                    recentMessages = messages,
                    preferKhmer = _isKhmer.value
                )
                if (suggestions.isEmpty()) {
                    _aiRepliesState.value = AiTaskState.Error("No suggestions returned.")
                } else {
                    _aiRepliesState.value = AiTaskState.Success(suggestions)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Smart reply timed out", e)
                _aiRepliesState.value = AiTaskState.Error(
                    if (_isKhmer.value) "អស់ពេលរង់ចាំ AI" else "AI timed out"
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Smart reply failed", e)
                _aiRepliesState.value = AiTaskState.Error(e.localizedMessage ?: "Failed to generate replies")
            }
        }
    }

    // --- BROADCAST ACTIONS ---
    fun matchingContactsForBroadcast(channel: ChannelType, targetTag: String): List<Contact> {
        val contacts = (contactsState.value as? UiState.Success)?.data.orEmpty()
        val tagFilter = targetTag.trim()
        return contacts.filter { contact ->
            contact.subscribed &&
                (channel == ChannelType.OMNICHANNEL || contact.channel == channel.code) &&
                (tagFilter.isEmpty() || contact.tags.any { it.equals(tagFilter, ignoreCase = true) })
        }
    }

    fun createBroadcast(
        title: String,
        channel: ChannelType,
        targetTag: String,
        messageBody: String,
        sendNow: Boolean
    ) {
        val matched = matchingContactsForBroadcast(channel, targetTag)
        viewModelScope.launch {
            repository.createBroadcast(
                title = title,
                channel = channel,
                targetTag = targetTag,
                messageBody = messageBody,
                sendNow = sendNow,
                matchingContacts = matched
            ).onSuccess {
                notifyUser(
                    if (sendNow) "បានផ្ញើ Broadcast ទៅកាន់ ${matched.size} នាក់" else "បានរក្សាទុក Broadcast ព្រាង",
                    if (sendNow) "Broadcast sent to ${matched.size} contacts" else "Broadcast draft saved"
                )
            }.onFailure {
                notifyUser("បរាជ័យ៖ ${it.localizedMessage}", "Failed: ${it.localizedMessage}")
            }
        }
    }

    fun sendDraftBroadcast(campaign: BroadcastCampaign) {
        val channel = ChannelType.fromCode(campaign.channel)
        val matched = matchingContactsForBroadcast(channel, campaign.targetTag)
        viewModelScope.launch {
            repository.sendDraftBroadcast(campaign, matched)
                .onSuccess {
                    notifyUser(
                        "បានផ្ញើ Broadcast ទៅកាន់ ${matched.size} នាក់",
                        "Broadcast sent to ${matched.size} contacts"
                    )
                }
                .onFailure {
                    notifyUser("ផ្ញើបរាជ័យ៖ ${it.localizedMessage}", "Send failed: ${it.localizedMessage}")
                }
        }
    }

    fun deleteBroadcast(broadcastId: String) {
        viewModelScope.launch {
            repository.deleteBroadcast(broadcastId)
                .onSuccess { notifyUser("បានលុប Broadcast", "Broadcast deleted") }
        }
    }
}
