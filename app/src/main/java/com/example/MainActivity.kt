package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountTree
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.People
import androidx.compose.material.icons.outlined.AccountTree
import androidx.compose.material.icons.outlined.Campaign
import androidx.compose.material.icons.outlined.Forum
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.People
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.AiCopilotRepository
import com.example.data.FlowChatRepository
import com.example.firebase.attemptAutoSignIn
import com.example.firebase.configureAppCheck
import com.example.firebase.signOutGoogle
import com.example.model.UiState
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.AutomationsScreen
import com.example.ui.screens.BroadcastsScreen
import com.example.ui.screens.ChatThreadScreen
import com.example.ui.screens.ContactsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.FlowBuilderScreen
import com.example.ui.screens.LiveChatInboxScreen
import com.example.ui.screens.WorkspaceSettingsSheetContent
import com.example.ui.strings.AppCopy
import com.example.ui.theme.FlowChatTheme
import com.example.viewmodel.FlowChatViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class MainTab(
    val route: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    HOME("home", Icons.Filled.Home, Icons.Outlined.Home),
    FLOWS("flows", Icons.Filled.AccountTree, Icons.Outlined.AccountTree),
    CONTACTS("contacts", Icons.Filled.People, Icons.Outlined.People),
    LIVE_CHAT("live_chat", Icons.Filled.Forum, Icons.Outlined.Forum),
    BROADCASTS("broadcasts", Icons.Filled.Campaign, Icons.Outlined.Campaign)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // STEP 1: Configure App Check with launch intent before any UI, ViewModels, or Firebase operations.
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            AppRoot()
        }
    }
}

@Composable
private fun AppRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }
    var isKhmerPreAuth by remember { mutableStateOf(true) }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    LaunchedEffect(Unit) {
        if (Firebase.auth.currentUser == null) {
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = { currentUser = Firebase.auth.currentUser },
                onUnauthenticated = {},
                scope = scope
            )
        }
    }

    val signedInUser = currentUser
    if (signedInUser == null) {
        FlowChatTheme(useKhmerFont = isKhmerPreAuth) {
            AuthScreen(
                isKhmer = isKhmerPreAuth,
                onToggleLanguage = { isKhmerPreAuth = !isKhmerPreAuth },
                onAuthSuccess = { currentUser = Firebase.auth.currentUser }
            )
        }
    } else {
        val uid = signedInUser.uid
        val displayName = signedInUser.displayName ?: signedInUser.email?.substringBefore("@") ?: "Creator"
        key(uid) {
            val viewModel: FlowChatViewModel = viewModel(
                key = uid,
                factory = viewModelFactory {
                    initializer {
                        val app = checkNotNull(this[APPLICATION_KEY]) {
                            "APPLICATION_KEY missing from CreationExtras"
                        }
                        val databaseId = app.getString(R.string.firestore_database_id)
                        val db = FirebaseFirestore.getInstance(databaseId)
                        FlowChatViewModel(
                            repository = FlowChatRepository(db),
                            aiRepository = AiCopilotRepository(),
                            currentUserId = uid,
                            userDisplayName = displayName
                        )
                    }
                }
            )
            val isKhmer by viewModel.isKhmer.collectAsStateWithLifecycle()
            FlowChatTheme(useKhmerFont = isKhmer) {
                AuthenticatedStudioApp(
                    viewModel = viewModel,
                    userEmail = signedInUser.email,
                    onSignOut = {
                        signOutGoogle(credentialManager, scope)
                    }
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AuthenticatedStudioApp(
    viewModel: FlowChatViewModel,
    userEmail: String?,
    onSignOut: () -> Unit
) {
    val isKhmer by viewModel.isKhmer.collectAsStateWithLifecycle()
    val workspaceState by viewModel.workspaceState.collectAsStateWithLifecycle()
    val flowsState by viewModel.flowsState.collectAsStateWithLifecycle()
    val contactsState by viewModel.contactsState.collectAsStateWithLifecycle()
    val broadcastsState by viewModel.broadcastsState.collectAsStateWithLifecycle()
    val messagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val aiFlowState by viewModel.aiFlowState.collectAsStateWithLifecycle()
    val aiRepliesState by viewModel.aiRepliesState.collectAsStateWithLifecycle()
    val simMessages by viewModel.simMessages.collectAsStateWithLifecycle()
    val simRunning by viewModel.simRunning.collectAsStateWithLifecycle()
    val snackbarMessage by viewModel.snackbarMessage.collectAsStateWithLifecycle()

    val copy = AppCopy(isKhmer)
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTab by remember { mutableStateOf(MainTab.HOME) }
    var editingFlowId by remember { mutableStateOf<String?>(null) }
    var activeChatContactId by remember { mutableStateOf<String?>(null) }
    var showAiFlowSheet by remember { mutableStateOf(false) }
    var showSettingsSheet by remember { mutableStateOf(false) }

    LaunchedEffect(snackbarMessage) {
        val msg = snackbarMessage
        if (msg != null) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearSnackbar()
        }
    }

    val workspace = (workspaceState as? UiState.Success)?.data
    val flows = (flowsState as? UiState.Success)?.data.orEmpty()
    val contacts = (contactsState as? UiState.Success)?.data.orEmpty()
    val broadcasts = (broadcastsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()
    val totalUnread = contacts.sumOf { it.unreadCount }.coerceAtMost(99L)

    // Sub-screen 1: Visual Flow Builder
    val activeEditingFlow = editingFlowId?.let { id -> flows.firstOrNull { it.id == id } }
    if (activeEditingFlow != null) {
        FlowBuilderScreen(
            flow = activeEditingFlow,
            isKhmer = isKhmer,
            simMessages = simMessages,
            simRunning = simRunning,
            onBack = { editingFlowId = null },
            onSave = { name, ch, trig, kw, active, steps ->
                viewModel.saveFlowChanges(activeEditingFlow.id, name, ch, trig, kw, active, steps)
            },
            onOpenSimulator = { draft -> viewModel.resetSimulator(draft) },
            onRunSimulatorInput = { draft, input -> viewModel.runSimulatorInput(draft, input) }
        )
        return
    }

    // Sub-screen 2: Live Chat Thread
    val activeChatContact = activeChatContactId?.let { id -> contacts.firstOrNull { it.id == id } }
    if (activeChatContact != null) {
        ChatThreadScreen(
            contact = activeChatContact,
            messages = messages,
            flows = flows,
            isKhmer = isKhmer,
            aiRepliesState = aiRepliesState,
            onBack = {
                activeChatContactId = null
                viewModel.selectContactForChat(null)
            },
            onSendAgentMessage = { text -> viewModel.sendAgentMessage(activeChatContact, text) },
            onSimulateCustomerMessage = { text -> viewModel.simulateCustomerIncomingMessage(activeChatContact, text) },
            onTriggerFlow = { flow -> viewModel.triggerFlowForContact(activeChatContact, flow) },
            onToggleAutomationPaused = { viewModel.toggleContactAutomationPaused(activeChatContact) },
            onToggleConversationStatus = { viewModel.toggleConversationStatus(activeChatContact) },
            onRequestSmartReplies = { viewModel.loadSmartRepliesForChat(activeChatContact) }
        )
        return
    }

    fun tabLabel(tab: MainTab): String = when (tab) {
        MainTab.HOME -> copy.navHome
        MainTab.FLOWS -> copy.navFlows
        MainTab.CONTACTS -> copy.navContacts
        MainTab.LIVE_CHAT -> copy.navLiveChat
        MainTab.BROADCASTS -> copy.navBroadcasts
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 680.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_tab_${tab.route}"),
                                icon = {
                                    if (tab == MainTab.LIVE_CHAT && totalUnread > 0L) {
                                        BadgedBox(badge = { Badge { Text(totalUnread.toString()) } }) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel(tab)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel(tab)
                                        )
                                    }
                                },
                                label = {
                                    Text(
                                        text = tabLabel(tab),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail {
                        MainTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                modifier = Modifier.testTag("nav_rail_${tab.route}"),
                                icon = {
                                    if (tab == MainTab.LIVE_CHAT && totalUnread > 0L) {
                                        BadgedBox(badge = { Badge { Text(totalUnread.toString()) } }) {
                                            Icon(
                                                imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                                contentDescription = tabLabel(tab)
                                            )
                                        }
                                    } else {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tabLabel(tab)
                                        )
                                    }
                                },
                                label = { Text(tabLabel(tab), maxLines = 1, overflow = TextOverflow.Ellipsis) }
                            )
                        }
                    }
                }

                Surface(
                    color = MaterialTheme.colorScheme.background,
                    modifier = Modifier.weight(1f).fillMaxSize()
                ) {
                    Box(
                        modifier = Modifier.fillMaxSize(),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        Box(modifier = Modifier.widthIn(max = 860.dp).fillMaxSize()) {
                            val isSyncing =
                                flowsState is UiState.Loading || contactsState is UiState.Loading
                            val syncError = listOf(workspaceState, flowsState, contactsState, broadcastsState)
                                .filterIsInstance<UiState.Error>()
                                .firstOrNull()
                                ?.message

                            Column(modifier = Modifier.fillMaxSize()) {
                                if (isSyncing) {
                                    LinearProgressIndicator(
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                                if (syncError != null) {
                                    Surface(
                                        color = MaterialTheme.colorScheme.errorContainer,
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = syncError,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onErrorContainer,
                                                modifier = Modifier.weight(1f)
                                            )
                                            TextButton(
                                                onClick = { viewModel.retrySync() }
                                            ) {
                                                Text(copy.t("ព្យាយាមម្តងទៀត", "Retry"))
                                            }
                                        }
                                    }
                                }
                                Box(modifier = Modifier.weight(1f).fillMaxSize()) {
                                    when (currentTab) {
                                    MainTab.HOME -> DashboardScreen(
                                        workspace = workspace,
                                        flows = flows,
                                        contacts = contacts,
                                        isKhmer = isKhmer,
                                        onToggleLanguage = { viewModel.toggleLanguage() },
                                        onOpenSettings = { showSettingsSheet = true },
                                        onToggleChannel = { viewModel.toggleChannelConnection(it) },
                                        onOpenAiBuilder = {
                                            viewModel.resetAiFlowState()
                                            currentTab = MainTab.FLOWS
                                            showAiFlowSheet = true
                                        },
                                        onUseTemplate = { tpl ->
                                            viewModel.createFlowFromTemplate(tpl) { newId ->
                                                editingFlowId = newId
                                            }
                                        },
                                        onOpenFlow = { editingFlowId = it.id },
                                        onNavigateToFlows = { currentTab = MainTab.FLOWS }
                                    )

                                    MainTab.FLOWS -> AutomationsScreen(
                                        flows = flows,
                                        isKhmer = isKhmer,
                                        aiFlowState = aiFlowState,
                                        showAiSheetExternally = showAiFlowSheet,
                                        onDismissAiSheet = { showAiFlowSheet = false },
                                        onOpenAiSheet = {
                                            viewModel.resetAiFlowState()
                                            showAiFlowSheet = true
                                        },
                                        onGenerateAiFlow = { prompt -> viewModel.generateAiFlow(prompt) },
                                        onSaveAiDraft = { draft ->
                                            viewModel.createNewFlow(
                                                name = draft.name,
                                                channel = draft.channel,
                                                triggerType = draft.triggerType,
                                                triggerKeyword = draft.triggerKeyword,
                                                steps = draft.steps
                                            ) { newId ->
                                                editingFlowId = newId
                                            }
                                        },
                                        onCreateFlow = { name, ch, trig, kw, steps ->
                                            viewModel.createNewFlow(name, ch, trig, kw, steps) { newId ->
                                                editingFlowId = newId
                                            }
                                        },
                                        onToggleFlowActive = { viewModel.toggleFlowActive(it) },
                                        onOpenFlowBuilder = { editingFlowId = it.id },
                                        onDeleteFlow = { viewModel.deleteFlow(it) }
                                    )

                                    MainTab.CONTACTS -> ContactsScreen(
                                        contacts = contacts,
                                        isKhmer = isKhmer,
                                        onCreateContact = { n, h, c, t, notes ->
                                            viewModel.createContact(n, h, c, t, notes)
                                        },
                                        onUpdateContact = { id, n, h, c, sub, t, notes ->
                                            viewModel.updateContactProfile(id, n, h, c, sub, t, notes)
                                        },
                                        onDeleteContact = { viewModel.deleteContact(it) },
                                        onOpenLiveChat = { contact ->
                                            viewModel.selectContactForChat(contact)
                                            activeChatContactId = contact.id
                                        }
                                    )

                                    MainTab.LIVE_CHAT -> LiveChatInboxScreen(
                                        contacts = contacts,
                                        isKhmer = isKhmer,
                                        onOpenThread = { contact ->
                                            viewModel.selectContactForChat(contact)
                                            activeChatContactId = contact.id
                                        },
                                        onNavigateToContacts = { currentTab = MainTab.CONTACTS }
                                    )

                                    MainTab.BROADCASTS -> BroadcastsScreen(
                                        broadcasts = broadcasts,
                                        isKhmer = isKhmer,
                                        countMatchingContacts = { ch, tag ->
                                            viewModel.matchingContactsForBroadcast(ch, tag).size
                                        },
                                        onCreateBroadcast = { title, ch, tag, body, sendNow ->
                                            viewModel.createBroadcast(title, ch, tag, body, sendNow)
                                        },
                                        onSendDraft = { viewModel.sendDraftBroadcast(it) },
                                        onDeleteBroadcast = { viewModel.deleteBroadcast(it) },
                                        onOpenSettings = { showSettingsSheet = true }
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

    if (showSettingsSheet) {
        ModalBottomSheet(onDismissRequest = { showSettingsSheet = false }) {
            WorkspaceSettingsSheetContent(
                workspace = workspace,
                userEmail = userEmail,
                isKhmer = isKhmer,
                onSaveWorkspaceName = { displayName, wsName ->
                    viewModel.updateWorkspaceName(displayName, wsName)
                    showSettingsSheet = false
                },
                onSignOut = {
                    showSettingsSheet = false
                    onSignOut()
                }
            )
        }
    }
}
