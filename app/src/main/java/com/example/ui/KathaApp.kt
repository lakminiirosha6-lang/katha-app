package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.AdminPanelSettings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.BuildConfig
import com.example.R
import com.example.core.AccountLimitManager
import com.example.core.AppLang
import com.example.core.LocalKathaStrings
import com.example.core.UiState
import com.example.core.signOut
import com.example.core.stringsFor
import com.example.data.AdminModerationRepository
import com.example.data.AppVersionConfig
import com.example.data.KathaRepository
import com.example.ui.components.UpdatePromptDialog
import com.example.ui.screens.AdminTab
import com.example.ui.screens.AuthScreen
import com.example.ui.screens.BannedScreen
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsTab
import com.example.ui.screens.ContactsSheet
import com.example.ui.screens.OnboardingScreen
import com.example.ui.screens.SettingsTab
import com.example.ui.screens.StatusTab
import com.example.ui.state.HomeTab
import com.example.ui.state.KathaViewModel
import com.example.ui.theme.KathaTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch

@Composable
fun KathaApp() {
    val context = LocalContext.current
    val firebaseAuth = remember {
        try {
            Firebase.auth
        } catch (_: Exception) {
            null
        }
    }
    var currentUser by remember { mutableStateOf(firebaseAuth?.currentUser) }
    var selectedLang by remember { mutableStateOf(AppLang.SI) }

    DisposableEffect(firebaseAuth) {
        if (firebaseAuth == null) return@DisposableEffect onDispose {}
        val listener = FirebaseAuth.AuthStateListener { auth ->
            val u = auth.currentUser
            if (u != null && AccountLimitManager.isAccountAllowed(context, u.uid)) {
                AccountLimitManager.tryRegisterAccount(context, u.uid)
                currentUser = u
            } else if (u == null) {
                currentUser = null
            }
        }
        firebaseAuth.addAuthStateListener(listener)
        onDispose { firebaseAuth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    when {
        user != null -> {
            key(user.uid) {
                AuthenticatedKathaShell(
                    firebaseUser = user,
                    onSignedOut = { currentUser = null }
                )
            }
        }
        else -> {
            val strings = stringsFor(selectedLang)
            KathaTheme(isSinhala = selectedLang == AppLang.SI) {
                CompositionLocalProvider(LocalKathaStrings provides strings) {
                    AuthScreen(
                        selectedLang = selectedLang,
                        onLanguageChange = { selectedLang = it },
                        onAuthSuccess = {
                            currentUser = firebaseAuth?.currentUser
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedKathaShell(
    firebaseUser: FirebaseUser,
    onSignedOut: () -> Unit
) {
    val uid = firebaseUser.uid
    val viewModel: KathaViewModel = viewModel(
        key = uid,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                KathaViewModel(
                    repository = KathaRepository(db),
                    adminRepository = AdminModerationRepository(db),
                    currentUserId = uid,
                    firebaseUser = firebaseUser
                )
            }
        }
    )

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val showContactsSheet by viewModel.showContactsSheet.collectAsStateWithLifecycle()
    val isDarkOverride by viewModel.isDarkModeOverride.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val profileLoaded by viewModel.profileLoaded.collectAsStateWithLifecycle()
    val myBan by viewModel.myBan.collectAsStateWithLifecycle()
    val isCompletingOnboarding by viewModel.isCompletingOnboarding.collectAsStateWithLifecycle()
    val isPhoneLookupBusy by viewModel.isPhoneLookupBusy.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val chatsState by viewModel.chatsState.collectAsStateWithLifecycle()
    val invitesState by viewModel.invitesState.collectAsStateWithLifecycle()
    val directoryState by viewModel.directoryState.collectAsStateWithLifecycle()
    val statusesState by viewModel.statusesState.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingImageData by viewModel.pendingImageData.collectAsStateWithLifecycle()
    val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()
    val isSending by viewModel.isSending.collectAsStateWithLifecycle()

    val allReportsState by viewModel.allReportsState.collectAsStateWithLifecycle()
    val allBansState by viewModel.allBansState.collectAsStateWithLifecycle()
    val appVersionConfig by viewModel.appVersionConfig.collectAsStateWithLifecycle()
    val dismissedUpdateVersionCode by viewModel.dismissedUpdateVersionCode.collectAsStateWithLifecycle()
    val inspectedTargetUid by viewModel.inspectedTargetUid.collectAsStateWithLifecycle()
    val inspectedUserDetails by viewModel.inspectedUserDetails.collectAsStateWithLifecycle()
    val inspectedUserMessages by viewModel.inspectedUserMessages.collectAsStateWithLifecycle()
    val isInspecting by viewModel.isInspecting.collectAsStateWithLifecycle()

    var showStatusComposer by remember { mutableStateOf(false) }

    val darkTheme = isDarkOverride ?: isSystemInDarkTheme()
    val strings = stringsFor(appLanguage)

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val doSignOut: () -> Unit = {
        signOut(
            credentialManager = credentialManager,
            scope = scope,
            onBeforeSignOut = { viewModel.prepareSignOut() },
            onSignOutComplete = onSignedOut
        )
    }

    val visibleTabs = remember(viewModel.isAdmin) {
        HomeTab.entries.filter { it != HomeTab.ADMIN || viewModel.isAdmin }
    }

    val directoryUsers = (directoryState as? UiState.Success)?.data.orEmpty()
    val allChats = (chatsState as? UiState.Success)?.data.orEmpty()
    val allInvites = (invitesState as? UiState.Success)?.data.orEmpty()
    val pendingIncomingCount = remember(allInvites, uid) {
        allInvites.count { it.toUid == uid && it.isPending() }
    }
    val activeChat = remember(allChats, selectedChatId) {
        allChats.firstOrNull { it.id == selectedChatId }
    }

    KathaTheme(darkTheme = darkTheme, isSinhala = appLanguage == AppLang.SI) {
        CompositionLocalProvider(LocalKathaStrings provides strings) {
            when {
                myBan != null -> {
                    BannedScreen(ban = myBan!!, onSignOut = doSignOut)
                }
                !profileLoaded -> {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(MaterialTheme.colorScheme.background),
                        contentAlignment = Alignment.Center
                    ) {
                        CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                    }
                }
                myProfile == null || myProfile?.onboardingCompleted != true -> {
                    OnboardingScreen(
                        initialDisplayName = myProfile?.displayName?.ifBlank { null }
                            ?: firebaseUser.displayName.orEmpty(),
                        userEmail = firebaseUser.email.orEmpty(),
                        isSubmitting = isCompletingOnboarding,
                        onSubmit = { name, username, phone, onError ->
                            viewModel.completeOnboarding(name, username, phone, onError)
                        },
                        onSignOut = doSignOut
                    )
                }
                else -> {
                    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                        val isExpanded = maxWidth >= 700.dp

                        if (isExpanded) {
                            Row(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.background)
                            ) {
                                NavigationRail(
                                    modifier = Modifier
                                        .fillMaxHeight()
                                        .statusBarsPadding()
                                        .windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    visibleTabs.forEach { tab ->
                                        val selected = activeTab == tab
                                        val label = tabLabel(tab, strings)
                                        NavigationRailItem(
                                            selected = selected,
                                            onClick = { viewModel.setTab(tab) },
                                            icon = {
                                                Icon(
                                                    imageVector = tabIcon(tab, selected),
                                                    contentDescription = label
                                                )
                                            },
                                            label = { Text(label) }
                                        )
                                    }
                                }

                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                                    Scaffold(
                                        snackbarHost = { SnackbarHost(snackbarHostState) },
                                        topBar = { KathaHomeTopBar(title = tabTopTitle(activeTab, strings)) },
                                        floatingActionButton = {
                                            HomeFab(
                                                activeTab = activeTab,
                                                onNewChat = viewModel::openContactsSheet,
                                                onNewStatus = { showStatusComposer = true }
                                            )
                                        }
                                    ) { padding ->
                                        HomeTabBody(
                                            activeTab = activeTab,
                                            viewModel = viewModel,
                                            firebaseUser = firebaseUser,
                                            darkTheme = darkTheme,
                                            appLanguage = appLanguage,
                                            selectedChatId = selectedChatId,
                                            chatsState = chatsState,
                                            directoryUsers = directoryUsers,
                                            pendingInvitesCount = pendingIncomingCount,
                                            statusesState = statusesState,
                                            myProfile = myProfile,
                                            searchQuery = searchQuery,
                                            chatFilter = chatFilter,
                                            showStatusComposer = showStatusComposer,
                                            allReportsState = allReportsState,
                                            allBansState = allBansState,
                                            appVersionConfig = appVersionConfig,
                                            inspectedTargetUid = inspectedTargetUid,
                                            inspectedUserDetails = inspectedUserDetails,
                                            inspectedUserMessages = inspectedUserMessages,
                                            isInspecting = isInspecting,
                                            onOpenStatusComposer = { showStatusComposer = true },
                                            onCloseStatusComposer = { showStatusComposer = false },
                                            onSignOut = doSignOut,
                                            modifier = Modifier.padding(padding)
                                        )
                                    }
                                }

                                VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)

                                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                                    if (activeChat != null) {
                                        val peerUid = activeChat.otherMemberUid(uid)
                                        val pinnedIds = myProfile?.pinnedChatIds.orEmpty()
                                        val mutedIds = myProfile?.mutedChatIds.orEmpty()
                                        val archivedIds = myProfile?.archivedChatIds.orEmpty()
                                        val blockedIds = myProfile?.blockedUids.orEmpty()
                                        ChatRoomScreen(
                                            chat = activeChat,
                                            allChats = allChats,
                                            currentUserId = uid,
                                            directoryUsers = directoryUsers,
                                            messagesState = activeMessagesState,
                                            composerText = composerText,
                                            pendingImageData = pendingImageData,
                                            replyTarget = replyTarget,
                                            editingMessage = editingMessage,
                                            isSending = isSending,
                                            showBackButton = false,
                                            isPinned = pinnedIds.contains(activeChat.id),
                                            isMuted = mutedIds.contains(activeChat.id),
                                            isArchived = archivedIds.contains(activeChat.id),
                                            isPeerBlocked = peerUid != null && blockedIds.contains(peerUid),
                                            onBack = viewModel::closeChat,
                                            onComposerChange = viewModel::onComposerTextChanged,
                                            onPickImageData = viewModel::setPendingImageData,
                                            onClearPendingImage = viewModel::clearPendingImageData,
                                            onSend = { viewModel.sendCurrentMessage(activeChat, strings.messageTooLong) },
                                            onSendVoice = { uri, dur -> viewModel.sendVoiceMessage(activeChat, uri, dur) },
                                            onSendPoll = { q, opts -> viewModel.sendPoll(activeChat, q, opts) },
                                            onVotePoll = { msg, idx -> viewModel.votePoll(activeChat.id, msg, idx) },
                                            onToggleStar = { msg -> viewModel.toggleStar(activeChat.id, msg) },
                                            onForwardMessage = { target, msg -> viewModel.forwardMessage(target, msg, strings.forwardedToast) },
                                            onTogglePin = { viewModel.togglePinChat(activeChat.id) },
                                            onToggleMute = { viewModel.toggleMuteChat(activeChat.id) },
                                            onToggleArchive = { viewModel.toggleArchiveChat(activeChat.id) },
                                            onToggleBlockPeer = viewModel::toggleBlockUser,
                                            onRenameGroup = { newTitle -> viewModel.renameGroup(activeChat.id, newTitle) },
                                            onLeaveGroup = { viewModel.leaveGroup(activeChat) },
                                            onReply = viewModel::startReply,
                                            onClearReply = viewModel::clearReply,
                                            onStartEdit = viewModel::startEdit,
                                            onCancelEdit = viewModel::cancelEdit,
                                            onDeleteMessage = { msgId -> viewModel.deleteMessage(activeChat.id, msgId) },
                                            onToggleReaction = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                                            onMarkRead = { msgs -> viewModel.markChatRead(activeChat, msgs) },
                                            onDeleteChat = { viewModel.deleteChat(activeChat.id) },
                                            onReportUser = { reportedUser, reason, msgs ->
                                                viewModel.submitReport(activeChat, reportedUser, reason, msgs, strings.reportSubmittedToast)
                                            },
                                            onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                        )
                                    } else {
                                        Box(
                                            modifier = Modifier.fillMaxSize(),
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Text(
                                                text = strings.selectChatPrompt,
                                                style = MaterialTheme.typography.bodyLarge,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            if (activeChat != null) {
                                val peerUid = activeChat.otherMemberUid(uid)
                                val pinnedIds = myProfile?.pinnedChatIds.orEmpty()
                                val mutedIds = myProfile?.mutedChatIds.orEmpty()
                                val archivedIds = myProfile?.archivedChatIds.orEmpty()
                                val blockedIds = myProfile?.blockedUids.orEmpty()
                                ChatRoomScreen(
                                    chat = activeChat,
                                    allChats = allChats,
                                    currentUserId = uid,
                                    directoryUsers = directoryUsers,
                                    messagesState = activeMessagesState,
                                    composerText = composerText,
                                    pendingImageData = pendingImageData,
                                    replyTarget = replyTarget,
                                    editingMessage = editingMessage,
                                    isSending = isSending,
                                    showBackButton = true,
                                    isPinned = pinnedIds.contains(activeChat.id),
                                    isMuted = mutedIds.contains(activeChat.id),
                                    isArchived = archivedIds.contains(activeChat.id),
                                    isPeerBlocked = peerUid != null && blockedIds.contains(peerUid),
                                    onBack = viewModel::closeChat,
                                    onComposerChange = viewModel::onComposerTextChanged,
                                    onPickImageData = viewModel::setPendingImageData,
                                    onClearPendingImage = viewModel::clearPendingImageData,
                                    onSend = { viewModel.sendCurrentMessage(activeChat, strings.messageTooLong) },
                                    onSendVoice = { uri, dur -> viewModel.sendVoiceMessage(activeChat, uri, dur) },
                                    onSendPoll = { q, opts -> viewModel.sendPoll(activeChat, q, opts) },
                                    onVotePoll = { msg, idx -> viewModel.votePoll(activeChat.id, msg, idx) },
                                    onToggleStar = { msg -> viewModel.toggleStar(activeChat.id, msg) },
                                    onForwardMessage = { target, msg -> viewModel.forwardMessage(target, msg, strings.forwardedToast) },
                                    onTogglePin = { viewModel.togglePinChat(activeChat.id) },
                                    onToggleMute = { viewModel.toggleMuteChat(activeChat.id) },
                                    onToggleArchive = { viewModel.toggleArchiveChat(activeChat.id) },
                                    onToggleBlockPeer = viewModel::toggleBlockUser,
                                    onRenameGroup = { newTitle -> viewModel.renameGroup(activeChat.id, newTitle) },
                                    onLeaveGroup = { viewModel.leaveGroup(activeChat) },
                                    onReply = viewModel::startReply,
                                    onClearReply = viewModel::clearReply,
                                    onStartEdit = viewModel::startEdit,
                                    onCancelEdit = viewModel::cancelEdit,
                                    onDeleteMessage = { msgId -> viewModel.deleteMessage(activeChat.id, msgId) },
                                    onToggleReaction = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                                    onMarkRead = { msgs -> viewModel.markChatRead(activeChat, msgs) },
                                    onDeleteChat = { viewModel.deleteChat(activeChat.id) },
                                    onReportUser = { reportedUser, reason, msgs ->
                                        viewModel.submitReport(activeChat, reportedUser, reason, msgs, strings.reportSubmittedToast)
                                    },
                                    onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            } else {
                                Scaffold(
                                    snackbarHost = { SnackbarHost(snackbarHostState) },
                                    topBar = { KathaHomeTopBar(title = tabTopTitle(activeTab, strings)) },
                                    bottomBar = {
                                        NavigationBar(
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            tonalElevation = 4.dp,
                                            modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                        ) {
                                            visibleTabs.forEach { tab ->
                                                val selected = activeTab == tab
                                                val label = tabLabel(tab, strings)
                                                NavigationBarItem(
                                                    selected = selected,
                                                    onClick = { viewModel.setTab(tab) },
                                                    icon = {
                                                        Icon(
                                                            imageVector = tabIcon(tab, selected),
                                                            contentDescription = label
                                                        )
                                                    },
                                                    label = { Text(label) },
                                                    modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                                )
                                            }
                                        }
                                    },
                                    floatingActionButton = {
                                        HomeFab(
                                            activeTab = activeTab,
                                            onNewChat = viewModel::openContactsSheet,
                                            onNewStatus = { showStatusComposer = true }
                                        )
                                    }
                                ) { innerPadding ->
                                    HomeTabBody(
                                        activeTab = activeTab,
                                        viewModel = viewModel,
                                        firebaseUser = firebaseUser,
                                        darkTheme = darkTheme,
                                        appLanguage = appLanguage,
                                        selectedChatId = selectedChatId,
                                        chatsState = chatsState,
                                        directoryUsers = directoryUsers,
                                        pendingInvitesCount = pendingIncomingCount,
                                        statusesState = statusesState,
                                        myProfile = myProfile,
                                        searchQuery = searchQuery,
                                        chatFilter = chatFilter,
                                        showStatusComposer = showStatusComposer,
                                        allReportsState = allReportsState,
                                        allBansState = allBansState,
                                        appVersionConfig = appVersionConfig,
                                        inspectedTargetUid = inspectedTargetUid,
                                        inspectedUserDetails = inspectedUserDetails,
                                        inspectedUserMessages = inspectedUserMessages,
                                        isInspecting = isInspecting,
                                        onOpenStatusComposer = { showStatusComposer = true },
                                        onCloseStatusComposer = { showStatusComposer = false },
                                        onSignOut = doSignOut,
                                        modifier = Modifier.padding(innerPadding)
                                    )
                                }
                            }
                        }
                    }

                    if (showContactsSheet) {
                        ContactsSheet(
                            currentUserId = uid,
                            directoryUsers = directoryUsers,
                            invites = allInvites,
                            isPhoneLookupBusy = isPhoneLookupBusy,
                            onSendInvite = { peer -> viewModel.sendInvite(peer, strings.inviteSentToast) },
                            onOpenAcceptedChat = { inv, peer -> viewModel.openDirectChatFromAccepted(inv, peer) },
                            onRespondInvite = { inv, accept -> viewModel.respondToInvite(inv, accept, strings.inviteAcceptedToast) },
                            onSavePhoneAndInvite = { rawPhone ->
                                viewModel.saveContactAndInviteByPhone(
                                    rawPhone = rawPhone,
                                    sentToast = strings.inviteSentToast,
                                    notFoundToast = strings.phoneNotFoundToast,
                                    invalidToast = strings.phoneInvalid
                                )
                            },
                            onOpenSavedMessages = { viewModel.openSavedMessages(strings.savedMessagesTitle) },
                            onCreateGroup = viewModel::createGroupChat,
                            onDismiss = viewModel::closeContactsSheet
                        )
                    }
                }
            }

            // Real-time App Update Prompt Dialog (shown immediately when Admin publishes a newer version)
            val updateCfg = appVersionConfig
            val hasNewerVersion = updateCfg != null && BuildConfig.VERSION_CODE < updateCfg.latestVersionCode
            val isForcedUpdate = updateCfg != null && BuildConfig.VERSION_CODE < updateCfg.minRequiredVersionCode
            if (updateCfg != null && hasNewerVersion && (isForcedUpdate || dismissedUpdateVersionCode < updateCfg.latestVersionCode)) {
                UpdatePromptDialog(
                    config = updateCfg,
                    isForced = isForcedUpdate,
                    onDismissOptional = { viewModel.dismissOptionalUpdate(updateCfg.latestVersionCode) },
                    onNoLinkMessage = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                )
            }
        }
    }
}

@Composable
private fun KathaHomeTopBar(title: String) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 14.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = title,
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}

@Composable
private fun HomeFab(
    activeTab: HomeTab,
    onNewChat: () -> Unit,
    onNewStatus: () -> Unit
) {
    when (activeTab) {
        HomeTab.CHATS -> FloatingActionButton(
            onClick = onNewChat,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("fab_new_chat")
        ) {
            Icon(
                imageVector = Icons.Filled.AddComment,
                contentDescription = stringResource(R.string.cd_new_chat)
            )
        }
        HomeTab.UPDATES -> FloatingActionButton(
            onClick = onNewStatus,
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary,
            modifier = Modifier.testTag("fab_new_status")
        ) {
            Icon(
                imageVector = Icons.Filled.Edit,
                contentDescription = stringResource(R.string.cd_new_status)
            )
        }
        HomeTab.SETTINGS, HomeTab.ADMIN -> Unit
    }
}

@Composable
private fun HomeTabBody(
    activeTab: HomeTab,
    viewModel: KathaViewModel,
    firebaseUser: FirebaseUser,
    darkTheme: Boolean,
    appLanguage: AppLang,
    selectedChatId: String?,
    chatsState: UiState<List<com.example.data.Chat>>,
    directoryUsers: List<com.example.data.DirectoryUser>,
    pendingInvitesCount: Int,
    statusesState: UiState<List<com.example.data.StatusUpdate>>,
    myProfile: com.example.data.UserPrivateProfile?,
    searchQuery: String,
    chatFilter: com.example.ui.state.ChatFilter,
    showStatusComposer: Boolean,
    allReportsState: UiState<List<com.example.data.UserReport>>,
    allBansState: UiState<List<com.example.data.BannedUser>>,
    appVersionConfig: AppVersionConfig?,
    inspectedTargetUid: String?,
    inspectedUserDetails: com.example.data.UserPrivateProfile?,
    inspectedUserMessages: List<com.example.data.Message>,
    isInspecting: Boolean,
    onOpenStatusComposer: () -> Unit,
    onCloseStatusComposer: () -> Unit,
    onSignOut: () -> Unit,
    modifier: Modifier = Modifier
) {
    val strings = LocalKathaStrings.current
    when (activeTab) {
        HomeTab.CHATS -> ChatsTab(
            currentUserId = viewModel.currentUserId,
            chatsState = chatsState,
            directoryUsers = directoryUsers,
            selectedChatId = selectedChatId,
            searchQuery = searchQuery,
            activeFilter = chatFilter,
            onSearchChange = viewModel::setSearchQuery,
            onFilterChange = viewModel::setChatFilter,
            onChatClick = { chat -> viewModel.openChat(chat.id) },
            onStartNewChat = viewModel::openContactsSheet,
            onOpenSavedMessages = { viewModel.openSavedMessages(strings.savedMessagesTitle) },
            pendingInvitesCount = pendingInvitesCount,
            pinnedChatIds = myProfile?.pinnedChatIds.orEmpty(),
            mutedChatIds = myProfile?.mutedChatIds.orEmpty(),
            archivedChatIds = myProfile?.archivedChatIds.orEmpty(),
            onTogglePin = viewModel::togglePinChat,
            onToggleMute = viewModel::toggleMuteChat,
            onToggleArchive = viewModel::toggleArchiveChat,
            modifier = modifier
        )
        HomeTab.UPDATES -> StatusTab(
            currentUserId = viewModel.currentUserId,
            myName = viewModel.myDisplayName(),
            myPhotoUrl = viewModel.myPhotoUrl(),
            statusesState = statusesState,
            onPostStatus = viewModel::postStatus,
            onMarkViewed = viewModel::markStatusViewed,
            onDeleteStatus = viewModel::deleteStatus,
            showComposer = showStatusComposer,
            onOpenComposer = onOpenStatusComposer,
            onCloseComposer = onCloseStatusComposer,
            modifier = modifier
        )
        HomeTab.SETTINGS -> SettingsTab(
            profile = myProfile,
            fallbackName = firebaseUser.displayName.orEmpty().ifBlank { "Katha User" },
            fallbackEmail = firebaseUser.email.orEmpty(),
            fallbackPhoto = firebaseUser.photoUrl?.toString().orEmpty(),
            currentLang = appLanguage,
            isDarkMode = darkTheme,
            onSaveProfile = { name, about, lang ->
                viewModel.updateProfile(name, about, lang, strings.savedToast)
            },
            onLanguageChange = viewModel::setLanguage,
            onDarkModeChange = viewModel::toggleDarkMode,
            onReadReceiptsChange = viewModel::setReadReceiptsEnabled,
            onSignOutClick = onSignOut,
            modifier = modifier
        )
        HomeTab.ADMIN -> AdminTab(
            reportsState = allReportsState,
            bansState = allBansState,
            appVersionConfig = appVersionConfig,
            inspectedTargetUid = inspectedTargetUid,
            inspectedUserDetails = inspectedUserDetails,
            inspectedUserMessages = inspectedUserMessages,
            isInspecting = isInspecting,
            onBanByUsername = { username, reason ->
                viewModel.banByUsername(
                    rawUsername = username,
                    reason = reason,
                    bannedToast = strings.userBannedToast,
                    notFoundToast = strings.userNotFoundToast,
                    invalidToast = strings.usernameInvalid
                )
            },
            onBanFromReport = { report, reason ->
                viewModel.banUserFromReport(report, reason, strings.userBannedToast)
            },
            onUnbanUser = { targetUid ->
                viewModel.unbanUser(targetUid, strings.userUnbannedToast)
            },
            onMarkReportReviewed = viewModel::markReportReviewed,
            onInspectUser = viewModel::inspectUserDetailsAndMessages,
            onPublishUpdate = { code, name, forced, notes, url ->
                viewModel.publishAppUpdate(
                    versionCode = code,
                    versionName = name,
                    forceUpdate = forced,
                    releaseNotes = notes,
                    downloadUrl = url,
                    successToast = strings.adminUpdatePublishedToast,
                    errorToast = strings.adminInvalidVersionError
                )
            },
            modifier = modifier
        )
    }
}

private fun tabLabel(tab: HomeTab, strings: com.example.core.KathaStrings) = when (tab) {
    HomeTab.CHATS -> strings.tabChats
    HomeTab.UPDATES -> strings.tabUpdates
    HomeTab.SETTINGS -> strings.tabSettings
    HomeTab.ADMIN -> strings.tabAdmin
}

private fun tabTopTitle(tab: HomeTab, strings: com.example.core.KathaStrings) = when (tab) {
    HomeTab.CHATS -> strings.appName
    HomeTab.UPDATES -> strings.tabUpdates
    HomeTab.SETTINGS -> strings.tabSettings
    HomeTab.ADMIN -> strings.adminTitle
}

private fun tabIcon(tab: HomeTab, selected: Boolean) = when (tab) {
    HomeTab.CHATS -> if (selected) Icons.Filled.Chat else Icons.Outlined.ChatBubbleOutline
    HomeTab.UPDATES -> if (selected) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge
    HomeTab.SETTINGS -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
    HomeTab.ADMIN -> if (selected) Icons.Filled.AdminPanelSettings else Icons.Outlined.AdminPanelSettings
}
