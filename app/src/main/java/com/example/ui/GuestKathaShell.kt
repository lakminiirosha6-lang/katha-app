package com.example.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Chat
import androidx.compose.material.icons.filled.DonutLarge
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Science
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.ChatBubbleOutline
import androidx.compose.material.icons.outlined.DonutLarge
import androidx.compose.material.icons.outlined.Settings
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
import androidx.compose.material3.TextButton
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.R
import com.example.core.AppLang
import com.example.core.LocalKathaStrings
import com.example.core.UiState
import com.example.core.stringsFor
import com.example.ui.screens.ChatRoomScreen
import com.example.ui.screens.ChatsTab
import com.example.ui.screens.ContactsSheet
import com.example.ui.screens.SettingsTab
import com.example.ui.screens.StatusTab
import com.example.ui.state.GuestKathaViewModel
import com.example.ui.state.HomeTab
import com.example.ui.theme.KathaTheme
import kotlinx.coroutines.launch

@Composable
fun GuestKathaShell(
    initialLang: AppLang,
    onExitGuest: (AppLang) -> Unit
) {
    val viewModel: GuestKathaViewModel = viewModel(
        key = "guest_sandbox",
        factory = viewModelFactory {
            initializer { GuestKathaViewModel(initialLang) }
        }
    )

    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    val activeTab by viewModel.activeTab.collectAsStateWithLifecycle()
    val selectedChatId by viewModel.selectedChatId.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val chatFilter by viewModel.chatFilter.collectAsStateWithLifecycle()
    val showContactsSheet by viewModel.showContactsSheet.collectAsStateWithLifecycle()
    val isDarkOverride by viewModel.isDarkModeOverride.collectAsStateWithLifecycle()
    val appLanguage by viewModel.appLanguage.collectAsStateWithLifecycle()
    val myProfile by viewModel.myProfile.collectAsStateWithLifecycle()
    val chats by viewModel.chats.collectAsStateWithLifecycle()
    val directory by viewModel.directory.collectAsStateWithLifecycle()
    val invites by viewModel.invites.collectAsStateWithLifecycle()
    val statuses by viewModel.statuses.collectAsStateWithLifecycle()
    val activeMessagesState by viewModel.activeMessagesState.collectAsStateWithLifecycle()
    val composerText by viewModel.composerText.collectAsStateWithLifecycle()
    val pendingImageData by viewModel.pendingImageData.collectAsStateWithLifecycle()
    val replyTarget by viewModel.replyTarget.collectAsStateWithLifecycle()
    val editingMessage by viewModel.editingMessage.collectAsStateWithLifecycle()

    var showStatusComposer by remember { mutableStateOf(false) }

    val guestTabs = remember { listOf(HomeTab.CHATS, HomeTab.UPDATES, HomeTab.SETTINGS) }
    val darkTheme = isDarkOverride ?: isSystemInDarkTheme()
    val strings = stringsFor(appLanguage)
    val activeChat = remember(chats, selectedChatId) {
        chats.firstOrNull { it.id == selectedChatId }
    }

    LaunchedEffect(Unit) {
        viewModel.events.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    KathaTheme(darkTheme = darkTheme, isSinhala = appLanguage == AppLang.SI) {
        CompositionLocalProvider(LocalKathaStrings provides strings) {
            BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
                val isExpanded = maxWidth >= 700.dp

                val guestTopBar: @Composable () -> Unit = {
                    GuestTopHeader(
                        title = when (activeTab) {
                            HomeTab.CHATS -> strings.appName
                            HomeTab.UPDATES -> strings.tabUpdates
                            HomeTab.SETTINGS, HomeTab.ADMIN -> strings.tabSettings
                        },
                        bannerText = strings.guestBannerText,
                        actionText = strings.guestExitToGoogle,
                        onActionClick = { onExitGuest(appLanguage) }
                    )
                }

                val guestFab: @Composable () -> Unit = {
                    when (activeTab) {
                        HomeTab.CHATS -> FloatingActionButton(
                            onClick = viewModel::openContactsSheet,
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_new_chat")
                        ) {
                            Icon(Icons.Filled.AddComment, contentDescription = stringResource(R.string.cd_new_chat))
                        }
                        HomeTab.UPDATES -> FloatingActionButton(
                            onClick = { showStatusComposer = true },
                            containerColor = MaterialTheme.colorScheme.primary,
                            contentColor = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.testTag("fab_new_status")
                        ) {
                            Icon(Icons.Filled.Edit, contentDescription = stringResource(R.string.cd_new_status))
                        }
                        HomeTab.SETTINGS, HomeTab.ADMIN -> Unit
                    }
                }

                val guestTabBody: @Composable (Modifier) -> Unit = { bodyMod ->
                    when (activeTab) {
                        HomeTab.CHATS -> ChatsTab(
                            currentUserId = viewModel.guestUid,
                            chatsState = UiState.Success(chats),
                            directoryUsers = directory,
                            selectedChatId = selectedChatId,
                            searchQuery = searchQuery,
                            activeFilter = chatFilter,
                            onSearchChange = viewModel::setSearchQuery,
                            onFilterChange = viewModel::setChatFilter,
                            onChatClick = { chat -> viewModel.openChat(chat.id) },
                            onStartNewChat = viewModel::openContactsSheet,
                            onOpenSavedMessages = { viewModel.openSavedMessages(strings.savedMessagesTitle) },
                            modifier = bodyMod
                        )
                        HomeTab.UPDATES -> StatusTab(
                            currentUserId = viewModel.guestUid,
                            myName = viewModel.myDisplayName(),
                            myPhotoUrl = "",
                            statusesState = UiState.Success(statuses),
                            onPostStatus = viewModel::postStatus,
                            onMarkViewed = viewModel::markStatusViewed,
                            onDeleteStatus = viewModel::deleteStatus,
                            showComposer = showStatusComposer,
                            onOpenComposer = { showStatusComposer = true },
                            onCloseComposer = { showStatusComposer = false },
                            modifier = bodyMod
                        )
                        HomeTab.SETTINGS, HomeTab.ADMIN -> SettingsTab(
                            profile = myProfile,
                            fallbackName = strings.guestProfileName,
                            fallbackEmail = strings.guestBannerText,
                            fallbackPhoto = "",
                            currentLang = appLanguage,
                            isDarkMode = darkTheme,
                            onSaveProfile = { name, about, lang ->
                                viewModel.updateProfile(name, about, lang, strings.savedToast)
                            },
                            onLanguageChange = viewModel::setLanguage,
                            onDarkModeChange = viewModel::toggleDarkMode,
                            onSignOutClick = { onExitGuest(appLanguage) },
                            signOutLabelOverride = strings.guestSignOutLabel,
                            modifier = bodyMod
                        )
                    }
                }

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
                            guestTabs.forEach { tab ->
                                val selected = activeTab == tab
                                val label = when (tab) {
                                    HomeTab.CHATS -> strings.tabChats
                                    HomeTab.UPDATES -> strings.tabUpdates
                                    HomeTab.SETTINGS, HomeTab.ADMIN -> strings.tabSettings
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.setTab(tab) },
                                    icon = { Icon(guestTabIcon(tab, selected), contentDescription = label) },
                                    label = { Text(label) }
                                )
                            }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Box(modifier = Modifier.width(360.dp).fillMaxHeight()) {
                            Scaffold(
                                snackbarHost = { SnackbarHost(snackbarHostState) },
                                topBar = guestTopBar,
                                floatingActionButton = guestFab
                            ) { padding -> guestTabBody(Modifier.padding(padding)) }
                        }
                        VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                        Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                            if (activeChat != null) {
                                ChatRoomScreen(
                                    chat = activeChat,
                                    currentUserId = viewModel.guestUid,
                                    directoryUsers = directory,
                                    messagesState = activeMessagesState,
                                    composerText = composerText,
                                    pendingImageData = pendingImageData,
                                    replyTarget = replyTarget,
                                    editingMessage = editingMessage,
                                    isSending = false,
                                    showBackButton = false,
                                    onBack = viewModel::closeChat,
                                    onComposerChange = viewModel::onComposerTextChanged,
                                    onPickImageData = viewModel::setPendingImageData,
                                    onClearPendingImage = viewModel::clearPendingImageData,
                                    onSend = {
                                        viewModel.sendCurrentMessage(
                                            activeChat,
                                            strings.messageTooLong,
                                            strings.guestDemoAutoReply
                                        )
                                    },
                                    onReply = viewModel::startReply,
                                    onClearReply = viewModel::clearReply,
                                    onStartEdit = viewModel::startEdit,
                                    onCancelEdit = viewModel::cancelEdit,
                                    onDeleteMessage = { msgId -> viewModel.deleteMessage(activeChat.id, msgId) },
                                    onToggleReaction = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                                    onMarkRead = { viewModel.markChatRead(activeChat) },
                                    onDeleteChat = { viewModel.deleteChat(activeChat.id) },
                                    onReportUser = { _, _, _ -> viewModel.showLocalToast(strings.reportSubmittedToast) },
                                    onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                                )
                            } else {
                                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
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
                        ChatRoomScreen(
                            chat = activeChat,
                            currentUserId = viewModel.guestUid,
                            directoryUsers = directory,
                            messagesState = activeMessagesState,
                            composerText = composerText,
                            pendingImageData = pendingImageData,
                            replyTarget = replyTarget,
                            editingMessage = editingMessage,
                            isSending = false,
                            showBackButton = true,
                            onBack = viewModel::closeChat,
                            onComposerChange = viewModel::onComposerTextChanged,
                            onPickImageData = viewModel::setPendingImageData,
                            onClearPendingImage = viewModel::clearPendingImageData,
                            onSend = {
                                viewModel.sendCurrentMessage(
                                    activeChat,
                                    strings.messageTooLong,
                                    strings.guestDemoAutoReply
                                )
                            },
                            onReply = viewModel::startReply,
                            onClearReply = viewModel::clearReply,
                            onStartEdit = viewModel::startEdit,
                            onCancelEdit = viewModel::cancelEdit,
                            onDeleteMessage = { msgId -> viewModel.deleteMessage(activeChat.id, msgId) },
                            onToggleReaction = { msg, emoji -> viewModel.toggleReaction(activeChat.id, msg, emoji) },
                            onMarkRead = { viewModel.markChatRead(activeChat) },
                            onDeleteChat = { viewModel.deleteChat(activeChat.id) },
                            onReportUser = { _, _, _ -> viewModel.showLocalToast(strings.reportSubmittedToast) },
                            onShowToast = { msg -> scope.launch { snackbarHostState.showSnackbar(msg) } }
                        )
                    } else {
                        Scaffold(
                            snackbarHost = { SnackbarHost(snackbarHostState) },
                            topBar = guestTopBar,
                            bottomBar = {
                                NavigationBar(
                                    containerColor = MaterialTheme.colorScheme.surface,
                                    tonalElevation = 4.dp,
                                    modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                                ) {
                                    guestTabs.forEach { tab ->
                                        val selected = activeTab == tab
                                        val label = when (tab) {
                                            HomeTab.CHATS -> strings.tabChats
                                            HomeTab.UPDATES -> strings.tabUpdates
                                            HomeTab.SETTINGS, HomeTab.ADMIN -> strings.tabSettings
                                        }
                                        NavigationBarItem(
                                            selected = selected,
                                            onClick = { viewModel.setTab(tab) },
                                            icon = { Icon(guestTabIcon(tab, selected), contentDescription = label) },
                                            label = { Text(label) },
                                            modifier = Modifier.testTag("nav_tab_${tab.name.lowercase()}")
                                        )
                                    }
                                }
                            },
                            floatingActionButton = guestFab
                        ) { padding -> guestTabBody(Modifier.padding(padding)) }
                    }
                }
            }

            if (showContactsSheet) {
                ContactsSheet(
                    currentUserId = viewModel.guestUid,
                    directoryUsers = directory,
                    invites = invites,
                    onSendInvite = { peer -> viewModel.sendDemoInvite(peer, strings.inviteSentToast) },
                    onOpenAcceptedChat = { _, peer -> viewModel.startDirectChat(peer) },
                    onRespondInvite = { _, accept ->
                        if (accept) viewModel.showLocalToast(strings.inviteAcceptedToast)
                    },
                    onSavePhoneAndInvite = { viewModel.showLocalToast(strings.inviteSentToast) },
                    onOpenSavedMessages = { viewModel.openSavedMessages(strings.savedMessagesTitle) },
                    onCreateGroup = viewModel::createGroupChat,
                    onDismiss = viewModel::closeContactsSheet
                )
            }
        }
    }
}

@Composable
private fun GuestTopHeader(
    title: String,
    bannerText: String,
    actionText: String,
    onActionClick: () -> Unit
) {
    Surface(
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 1.dp,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.statusBarsPadding()) {
            Surface(
                color = MaterialTheme.colorScheme.secondaryContainer,
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 6.dp, top = 2.dp, bottom = 2.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Science,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSecondaryContainer,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = bannerText,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    TextButton(
                        onClick = onActionClick,
                        modifier = Modifier.testTag("guest_exit_to_signin_button")
                    ) {
                        Text(
                            text = actionText,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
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

private fun guestTabIcon(tab: HomeTab, selected: Boolean) = when (tab) {
    HomeTab.CHATS -> if (selected) Icons.Filled.Chat else Icons.Outlined.ChatBubbleOutline
    HomeTab.UPDATES -> if (selected) Icons.Filled.DonutLarge else Icons.Outlined.DonutLarge
    HomeTab.SETTINGS, HomeTab.ADMIN -> if (selected) Icons.Filled.Settings else Icons.Outlined.Settings
}
