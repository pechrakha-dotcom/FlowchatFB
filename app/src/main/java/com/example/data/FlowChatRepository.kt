package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.example.model.AutomationFlow
import com.example.model.BroadcastCampaign
import com.example.model.ChannelType
import com.example.model.ChatMessage
import com.example.model.Contact
import com.example.model.FlowStep
import com.example.model.TriggerType
import com.example.model.UserWorkspace
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class FlowChatRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    // --- SAFE, CRASH-FREE SNAPSHOT MAPPERS ---
    private fun DocumentSnapshot.toUserWorkspace(): UserWorkspace {
        val rawChannels = (get("channels") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.take(6)
            ?: listOf(ChannelType.MESSENGER.code, ChannelType.INSTAGRAM.code, ChannelType.TELEGRAM.code)
        return UserWorkspace(
            id = id,
            userId = getString("userId").orEmpty(),
            displayName = getString("displayName").orEmpty(),
            workspaceName = getString("workspaceName").orEmpty().ifBlank { "FlowChat Studio" },
            channels = rawChannels,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toAutomationFlow(): AutomationFlow {
        val rawSteps = (get("steps") as? List<*>)
            ?.mapNotNull { item -> (item as? Map<*, *>)?.let { FlowStep.fromRawMap(it) } }
            ?: emptyList()
        return AutomationFlow(
            id = id,
            userId = getString("userId").orEmpty(),
            name = getString("name").orEmpty(),
            channel = ChannelType.fromCode(getString("channel")).code,
            triggerType = TriggerType.fromCode(getString("triggerType")).code,
            triggerKeyword = getString("triggerKeyword").orEmpty(),
            active = getBoolean("active") ?: true,
            runsCount = (get("runsCount") as? Number)?.toLong() ?: 0L,
            ctrPercent = (get("ctrPercent") as? Number)?.toLong() ?: 0L,
            steps = rawSteps,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toContact(): Contact {
        val rawTags = (get("tags") as? List<*>)
            ?.mapNotNull { it as? String }
            ?.take(10)
            ?: emptyList()
        return Contact(
            id = id,
            userId = getString("userId").orEmpty(),
            name = getString("name").orEmpty(),
            handle = getString("handle").orEmpty(),
            channel = ChannelType.fromCode(getString("channel")).code,
            subscribed = getBoolean("subscribed") ?: true,
            automationPaused = getBoolean("automationPaused") ?: false,
            conversationStatus = getString("conversationStatus").orEmpty().ifBlank { "OPEN" },
            tags = rawTags,
            notes = getString("notes").orEmpty(),
            lastMessage = getString("lastMessage").orEmpty(),
            unreadCount = (get("unreadCount") as? Number)?.toLong() ?: 0L,
            createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
            updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
        )
    }

    private fun DocumentSnapshot.toChatMessage(): ChatMessage = ChatMessage(
        id = id,
        userId = getString("userId").orEmpty(),
        contactId = getString("contactId").orEmpty(),
        senderType = getString("senderType").orEmpty().ifBlank { "AGENT" },
        text = getString("text").orEmpty(),
        flowName = getString("flowName"),
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    private fun DocumentSnapshot.toBroadcastCampaign(): BroadcastCampaign = BroadcastCampaign(
        id = id,
        userId = getString("userId").orEmpty(),
        title = getString("title").orEmpty(),
        channel = ChannelType.fromCode(getString("channel")).code,
        targetTag = getString("targetTag").orEmpty(),
        messageBody = getString("messageBody").orEmpty(),
        status = getString("status").orEmpty().ifBlank { "DRAFT" },
        recipientCount = (get("recipientCount") as? Number)?.toLong() ?: 0L,
        openRatePercent = (get("openRatePercent") as? Number)?.toLong() ?: 0L,
        createdAt = getTimestamp("createdAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE),
        updatedAt = getTimestamp("updatedAt", DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
    )

    // --- WORKSPACE ---
    fun observeWorkspace(userId: String): Flow<UserWorkspace?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) snapshot.toUserWorkspace() else null
                }
                .catch { error ->
                    handleFlowError(error, OperationType.GET, path, uid)
                    throw error
                }
        )
    }

    suspend fun ensureWorkspaceInitialized(displayName: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Creator" }.take(80)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "workspaceName" to "$safeName Studio".take(80),
                    "channels" to listOf(
                        ChannelType.MESSENGER.code,
                        ChannelType.INSTAGRAM.code,
                        ChannelType.TELEGRAM.code
                    ),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceChannels(channels: List<String>, fallbackDisplayName: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeChannels = channels.distinct().take(6)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = fallbackDisplayName.trim().ifBlank { "Creator" }.take(80)
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeName,
                        "workspaceName" to "$safeName Studio".take(80),
                        "channels" to safeChannels,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "channels" to safeChannels,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceName(displayName: String, workspaceName: String): Result<Unit> {
        var path = "users/unauthenticated"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid)
            path = ref.path
            val safeDisplay = displayName.trim().ifBlank { "Creator" }.take(80)
            val safeWorkspace = workspaceName.trim().ifBlank { "FlowChat Studio" }.take(80)
            val snap = ref.get().await()
            if (!snap.exists()) {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "displayName" to safeDisplay,
                        "workspaceName" to safeWorkspace,
                        "channels" to listOf(
                            ChannelType.MESSENGER.code,
                            ChannelType.INSTAGRAM.code,
                            ChannelType.TELEGRAM.code
                        ),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                ref.update(
                    mapOf(
                        "displayName" to safeDisplay,
                        "workspaceName" to safeWorkspace,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- AUTOMATION FLOWS ---
    fun observeFlows(userId: String): Flow<List<AutomationFlow>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/flows"
        emitAll(
            userDoc(uid).collection("flows").snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toAutomationFlow() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createFlow(
        name: String,
        channel: ChannelType,
        triggerType: TriggerType,
        triggerKeyword: String,
        steps: List<FlowStep>,
        active: Boolean = true
    ): Result<String> {
        var path = "users/unauthenticated/flows"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(100)
            require(safeName.isNotEmpty()) { "Flow name cannot be empty" }
            val docRef = userDoc(uid).collection("flows").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "channel" to channel.code,
                "triggerType" to triggerType.code,
                "triggerKeyword" to triggerKeyword.trim().take(100),
                "active" to active,
                "runsCount" to 0L,
                "ctrPercent" to 0L,
                "steps" to steps.take(25).map { it.toFirestoreMap() },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFlow(
        flowId: String,
        name: String,
        channel: ChannelType,
        triggerType: TriggerType,
        triggerKeyword: String,
        active: Boolean,
        steps: List<FlowStep>
    ): Result<Unit> {
        var path = "users/unauthenticated/flows/$flowId"
        return try {
            val uid = requireUserId()
            require(flowId.isNotBlank()) { "Flow ID must not be blank" }
            val safeName = name.trim().take(100)
            require(safeName.isNotEmpty()) { "Flow name cannot be empty" }
            val docRef = userDoc(uid).collection("flows").document(flowId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to safeName,
                    "channel" to channel.code,
                    "triggerType" to triggerType.code,
                    "triggerKeyword" to triggerKeyword.trim().take(100),
                    "active" to active,
                    "steps" to steps.take(25).map { it.toFirestoreMap() },
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleFlowActive(flowId: String, active: Boolean): Result<Unit> {
        var path = "users/unauthenticated/flows/$flowId"
        return try {
            val uid = requireUserId()
            require(flowId.isNotBlank())
            val docRef = userDoc(uid).collection("flows").document(flowId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "active" to active,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordFlowRun(flowId: String, currentRuns: Long): Result<Unit> {
        var path = "users/unauthenticated/flows/$flowId"
        return try {
            val uid = requireUserId()
            require(flowId.isNotBlank())
            val docRef = userDoc(uid).collection("flows").document(flowId)
            path = docRef.path
            val nextRuns = (currentRuns + 1L).coerceAtMost(100_000_000L)
            val computedCtr = ((nextRuns * 7 + 68) % 28 + 65).coerceIn(0L, 100L)
            docRef.update(
                mapOf(
                    "runsCount" to nextRuns,
                    "ctrPercent" to computedCtr,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteFlow(flowId: String): Result<Unit> {
        var path = "users/unauthenticated/flows/$flowId"
        return try {
            val uid = requireUserId()
            require(flowId.isNotBlank())
            val docRef = userDoc(uid).collection("flows").document(flowId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- CONTACTS & LIVE CHAT ---
    fun observeContacts(userId: String): Flow<List<Contact>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/contacts"
        emitAll(
            userDoc(uid).collection("contacts").snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toContact() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createContact(
        name: String,
        handle: String,
        channel: ChannelType,
        tags: List<String>,
        notes: String
    ): Result<String> {
        var path = "users/unauthenticated/contacts"
        return try {
            val uid = requireUserId()
            val safeName = name.trim().take(80)
            val safeHandle = handle.trim().ifBlank { "@${safeName.lowercase().replace(" ", "_")}" }.take(80)
            require(safeName.isNotEmpty()) { "Contact name cannot be empty" }
            val safeChannel = if (channel == ChannelType.OMNICHANNEL) ChannelType.MESSENGER else channel
            val docRef = userDoc(uid).collection("contacts").document()
            path = docRef.path
            val payload = mapOf(
                "userId" to uid,
                "name" to safeName,
                "handle" to safeHandle,
                "channel" to safeChannel.code,
                "subscribed" to true,
                "automationPaused" to false,
                "conversationStatus" to "OPEN",
                "tags" to tags.map { it.trim().take(30) }.filter { it.isNotEmpty() }.distinct().take(10),
                "notes" to notes.trim().take(1000),
                "lastMessage" to "",
                "unreadCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContactProfile(
        contactId: String,
        name: String,
        handle: String,
        channel: ChannelType,
        subscribed: Boolean,
        tags: List<String>,
        notes: String
    ): Result<Unit> {
        var path = "users/unauthenticated/contacts/$contactId"
        return try {
            val uid = requireUserId()
            require(contactId.isNotBlank())
            val safeName = name.trim().take(80)
            val safeHandle = handle.trim().ifBlank { "@contact" }.take(80)
            require(safeName.isNotEmpty())
            val safeChannel = if (channel == ChannelType.OMNICHANNEL) ChannelType.MESSENGER else channel
            val docRef = userDoc(uid).collection("contacts").document(contactId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "name" to safeName,
                    "handle" to safeHandle,
                    "channel" to safeChannel.code,
                    "subscribed" to subscribed,
                    "tags" to tags.map { it.trim().take(30) }.filter { it.isNotEmpty() }.distinct().take(10),
                    "notes" to notes.trim().take(1000),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateContactHandoff(
        contactId: String,
        automationPaused: Boolean,
        conversationStatus: String,
        unreadCount: Long
    ): Result<Unit> {
        var path = "users/unauthenticated/contacts/$contactId"
        return try {
            val uid = requireUserId()
            require(contactId.isNotBlank())
            val safeStatus = if (conversationStatus == "CLOSED") "CLOSED" else "OPEN"
            val docRef = userDoc(uid).collection("contacts").document(contactId)
            path = docRef.path
            docRef.update(
                mapOf(
                    "automationPaused" to automationPaused,
                    "conversationStatus" to safeStatus,
                    "unreadCount" to unreadCount.coerceIn(0L, 100_000L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteContact(contactId: String): Result<Unit> {
        var path = "users/unauthenticated/contacts/$contactId"
        return try {
            val uid = requireUserId()
            require(contactId.isNotBlank())
            val docRef = userDoc(uid).collection("contacts").document(contactId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeMessages(userId: String, contactId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/contacts/$contactId/messages"
        emitAll(
            userDoc(uid).collection("contacts").document(contactId).collection("messages")
                .snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toChatMessage() }
                        .sortedBy { it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun sendMessage(
        contact: Contact,
        senderType: String,
        text: String,
        flowName: String? = null,
        extraTag: String? = null
    ): Result<Unit> {
        var path = "users/unauthenticated/contacts/${contact.id}/messages"
        return try {
            val uid = requireUserId()
            require(contact.id.isNotBlank())
            val safeText = text.trim().take(2000)
            require(safeText.isNotEmpty()) { "Message text cannot be empty" }
            val safeSender = when (senderType) {
                "CUSTOMER", "AGENT", "BOT" -> senderType
                else -> "AGENT"
            }

            val contactRef = userDoc(uid).collection("contacts").document(contact.id)
            val msgRef = contactRef.collection("messages").document()
            path = msgRef.path

            val msgPayload: Map<String, Any> = mapOf(
                "userId" to uid,
                "contactId" to contact.id,
                "senderType" to safeSender,
                "text" to safeText,
                "flowName" to flowName?.trim()?.take(100)?.ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }.mapValues { it.value as Any }

            msgRef.set(msgPayload).await()

            val updatedTags = if (!extraTag.isNullOrBlank()) {
                (contact.tags + extraTag.trim().take(30)).distinct().take(10)
            } else {
                contact.tags.take(10)
            }
            val nextUnread = if (safeSender == "CUSTOMER") {
                (contact.unreadCount + 1L).coerceAtMost(100_000L)
            } else {
                0L
            }

            contactRef.update(
                mapOf(
                    "lastMessage" to safeText.take(500),
                    "unreadCount" to nextUnread,
                    "conversationStatus" to "OPEN",
                    "tags" to updatedTags,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    // --- BROADCAST CAMPAIGNS ---
    fun observeBroadcasts(userId: String): Flow<List<BroadcastCampaign>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/broadcasts"
        emitAll(
            userDoc(uid).collection("broadcasts").snapshots()
                .map { snapshot ->
                    snapshot.documents
                        .map { it.toBroadcastCampaign() }
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .catch { error ->
                    handleFlowError(error, OperationType.LIST, path, uid)
                    throw error
                }
        )
    }

    suspend fun createBroadcast(
        title: String,
        channel: ChannelType,
        targetTag: String,
        messageBody: String,
        sendNow: Boolean,
        matchingContacts: List<Contact>
    ): Result<Unit> {
        var path = "users/unauthenticated/broadcasts"
        return try {
            val uid = requireUserId()
            val safeTitle = title.trim().take(120)
            val safeBody = messageBody.trim().take(2000)
            require(safeTitle.isNotEmpty()) { "Broadcast title cannot be empty" }
            require(safeBody.isNotEmpty()) { "Broadcast message cannot be empty" }

            val docRef = userDoc(uid).collection("broadcasts").document()
            path = docRef.path

            val count = matchingContacts.size.toLong()
            val status = if (sendNow) "SENT" else "DRAFT"
            val openRate = if (sendNow && count > 0L) 82L else 0L

            val payload = mapOf(
                "userId" to uid,
                "title" to safeTitle,
                "channel" to channel.code,
                "targetTag" to targetTag.trim().take(60),
                "messageBody" to safeBody,
                "status" to status,
                "recipientCount" to count,
                "openRatePercent" to openRate,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()

            if (sendNow) {
                matchingContacts.forEach { contact ->
                    sendMessage(
                        contact = contact,
                        senderType = "BOT",
                        text = safeBody,
                        flowName = "Broadcast: $safeTitle".take(100)
                    )
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendDraftBroadcast(
        campaign: BroadcastCampaign,
        matchingContacts: List<Contact>
    ): Result<Unit> {
        var path = "users/unauthenticated/broadcasts/${campaign.id}"
        return try {
            val uid = requireUserId()
            require(campaign.id.isNotBlank())
            require(campaign.status != "SENT") { "Campaign already sent" }
            val docRef = userDoc(uid).collection("broadcasts").document(campaign.id)
            path = docRef.path
            val count = matchingContacts.size.toLong()
            val openRate = if (count > 0L) 84L else 0L
            docRef.update(
                mapOf(
                    "status" to "SENT",
                    "recipientCount" to count,
                    "openRatePercent" to openRate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()

            matchingContacts.forEach { contact ->
                sendMessage(
                    contact = contact,
                    senderType = "BOT",
                    text = campaign.messageBody,
                    flowName = "Broadcast: ${campaign.title}".take(100)
                )
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteBroadcast(broadcastId: String): Result<Unit> {
        var path = "users/unauthenticated/broadcasts/$broadcastId"
        return try {
            val uid = requireUserId()
            require(broadcastId.isNotBlank())
            val docRef = userDoc(uid).collection("broadcasts").document(broadcastId)
            path = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun handleFlowError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
    }
}
