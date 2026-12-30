package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalKathaStrings
import com.example.core.TimeFormatter
import com.example.core.UiState
import com.example.data.Chat
import com.example.data.DirectoryUser
import com.example.ui.components.KathaAvatar
import com.example.ui.state.ChatFilter
import com.example.ui.theme.LocalKathaColors

@Composable
fun ChatsTab(
    currentUserId: String,
    chatsState: UiState<List<Chat>>,
    directoryUsers: List<DirectoryUser>,
    selectedChatId: String?,
    searchQuery: String,
    activeFilter: ChatFilter,
    onSearchChange: (String) -> Unit,
    onFilterChange: (ChatFilter) -> Unit,
    onChatClick: (Chat) -> Unit,
    onStartNewChat: () -> Unit,
    onOpenSavedMessages: () -> Unit,
    pendingInvitesCount: Int = 0,
    pinnedChatIds: List<String> = emptyList(),
    mutedChatIds: List<String> = emptyList(),
    archivedChatIds: List<String> = emptyList(),
    onTogglePin: (String) -> Unit = {},
    onToggleMute: (String) -> Unit = {},
    onToggleArchive: (String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val strings = LocalKathaStrings.current
    val kathaColors = LocalKathaColors.current
    val directoryById = remember(directoryUsers) { directoryUsers.associateBy { it.userId } }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        // Search Bar
        Surface(
            shape = RoundedCornerShape(28.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
        ) {
            TextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                placeholder = {
                    Text(
                        text = strings.searchChatsPlaceholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Search,
                        contentDescription = stringResource(R.string.cd_search),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                },
                trailingIcon = {
                    AnimatedVisibility(visible = searchQuery.isNotEmpty()) {
                        IconButton(
                            onClick = { onSearchChange("") },
                            modifier = Modifier.testTag("clear_search_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Close,
                                contentDescription = stringResource(R.string.cd_close)
                            )
                        }
                    }
                },
                singleLine = true,
                colors = TextFieldDefaults.colors(
                    focusedContainerColor = Color.Transparent,
                    unfocusedContainerColor = Color.Transparent,
                    focusedIndicatorColor = Color.Transparent,
                    unfocusedIndicatorColor = Color.Transparent
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("chat_search_input")
            )
        }

        // Filter Chips
        LazyRow(
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 4.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val archivedCount = (chatsState as? UiState.Success)?.data
                ?.count { archivedChatIds.contains(it.id) } ?: 0
            val filters = listOf(
                ChatFilter.ALL to strings.filterAll,
                ChatFilter.UNREAD to strings.filterUnread,
                ChatFilter.GROUPS to strings.filterGroups,
                ChatFilter.ARCHIVED to if (archivedCount > 0) strings.archivedCountLabel(archivedCount) else strings.filterArchived
            )
            items(filters) { (filter, label) ->
                FilterChip(
                    selected = activeFilter == filter,
                    onClick = { onFilterChange(filter) },
                    label = { Text(label, style = MaterialTheme.typography.labelLarge) },
                    shape = RoundedCornerShape(20.dp),
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                        selectedLabelColor = MaterialTheme.colorScheme.onPrimaryContainer
                    ),
                    modifier = Modifier.testTag("filter_chip_${filter.name.lowercase()}")
                )
            }
        }

        if (pendingInvitesCount > 0) {
            Surface(
                onClick = onStartNewChat,
                shape = RoundedCornerShape(16.dp),
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 6.dp)
                    .testTag("pending_invites_banner")
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Mail,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(Modifier.width(10.dp))
                    Text(
                        text = "${strings.pendingInvitesTitle} ($pendingInvitesCount)",
                        style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = strings.acceptButton,
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        Spacer(Modifier.height(4.dp))

        when (chatsState) {
            is UiState.Loading -> {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator(color = MaterialTheme.colorScheme.primary)
                }
            }
            is UiState.Error -> {
                Box(
                    Modifier
                        .fillMaxSize()
                        .padding(24.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = chatsState.message.ifBlank { strings.errorGeneric },
                        color = MaterialTheme.colorScheme.error,
                        style = MaterialTheme.typography.bodyLarge,
                        textAlign = TextAlign.Center
                    )
                }
            }
            is UiState.Success -> {
                val allChats = chatsState.data
                val filtered = remember(allChats, searchQuery, activeFilter, currentUserId, pinnedChatIds, archivedChatIds) {
                    allChats.filter { chat ->
                        val isArchived = archivedChatIds.contains(chat.id)
                        val matchesFilter = when (activeFilter) {
                            ChatFilter.ALL -> !isArchived
                            ChatFilter.UNREAD -> !isArchived && chat.hasUnreadFor(currentUserId)
                            ChatFilter.GROUPS -> !isArchived && chat.isGroupChat()
                            ChatFilter.ARCHIVED -> isArchived
                        }
                        val title = chat.displayTitle(
                            currentUserId,
                            strings.savedMessagesTitle,
                            strings.groupChatLabel
                        )
                        val q = searchQuery.trim().lowercase()
                        val matchesSearch = q.isEmpty() ||
                            title.lowercase().contains(q) ||
                            chat.lastMessageText.lowercase().contains(q)
                        matchesFilter && matchesSearch
                    }.sortedByDescending { if (pinnedChatIds.contains(it.id)) 1 else 0 }
                }

                if (allChats.isEmpty()) {
                    EmptyChatsState(
                        onStartNewChat = onStartNewChat,
                        onOpenSavedMessages = onOpenSavedMessages
                    )
                } else if (filtered.isEmpty()) {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(32.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = strings.emptySearchResults,
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                    }
                } else {
                    LazyColumn(
                        contentPadding = PaddingValues(bottom = 96.dp),
                        modifier = Modifier.fillMaxSize()
                    ) {
                        items(filtered, key = { it.id }) { chat ->
                            val peerUid = chat.otherMemberUid(currentUserId)
                            val peerOnline = peerUid != null && directoryById[peerUid]?.online == true
                            val title = chat.displayTitle(
                                currentUserId,
                                strings.savedMessagesTitle,
                                strings.groupChatLabel
                            )
                            val photo = chat.displayPhoto(currentUserId).ifBlank {
                                if (peerUid != null) directoryById[peerUid]?.photoUrl.orEmpty() else ""
                            }
                            val unread = chat.hasUnreadFor(currentUserId)
                            val typingNames = chat.otherTypingNames(currentUserId)
                            val isSelected = selectedChatId == chat.id
                            val isPinned = pinnedChatIds.contains(chat.id)
                            val isMuted = mutedChatIds.contains(chat.id)
                            val isArchived = archivedChatIds.contains(chat.id)

                            ChatRowItem(
                                chat = chat,
                                title = title,
                                photoUrl = photo,
                                currentUserId = currentUserId,
                                isOnline = peerOnline,
                                isUnread = unread,
                                isSelected = isSelected,
                                isTyping = typingNames.isNotEmpty(),
                                isPinned = isPinned,
                                isMuted = isMuted,
                                isArchived = isArchived,
                                onClick = { onChatClick(chat) },
                                onTogglePin = { onTogglePin(chat.id) },
                                onToggleMute = { onToggleMute(chat.id) },
                                onToggleArchive = { onToggleArchive(chat.id) }
                            )
                            HorizontalDivider(
                                color = MaterialTheme.colorScheme.outlineVariant,
                                thickness = 0.7.dp,
                                modifier = Modifier.padding(start = 80.dp, end = 16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ChatRowItem(
    chat: Chat,
    title: String,
    photoUrl: String,
    currentUserId: String,
    isOnline: Boolean,
    isUnread: Boolean,
    isSelected: Boolean,
    isTyping: Boolean,
    isPinned: Boolean,
    isMuted: Boolean,
    isArchived: Boolean,
    onClick: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleMute: () -> Unit,
    onToggleArchive: () -> Unit
) {
    val strings = LocalKathaStrings.current
    val kathaColors = LocalKathaColors.current
    var showMenu by remember { mutableStateOf(false) }
    val rowBg = if (isSelected) {
        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
    } else {
        Color.Transparent
    }

    Box {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(rowBg)
                .combinedClickable(
                    onClick = onClick,
                    onLongClick = { showMenu = true }
                )
                .padding(horizontal = 16.dp, vertical = 12.dp)
                .testTag("chat_item_${chat.id}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            KathaAvatar(
                name = title,
                photoUrl = photoUrl,
                size = 52.dp,
                isGroup = chat.isGroupChat(),
                isSelf = chat.isSelfChat(),
                online = isOnline
            )
            Spacer(Modifier.width(14.dp))
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.SemiBold,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    val timeText = TimeFormatter.formatChatListTime(
                        chat.lastMessageAt ?: chat.updatedAt,
                        strings
                    )
                    Text(
                        text = timeText,
                        style = MaterialTheme.typography.labelMedium,
                        color = if (isUnread && !isMuted) kathaColors.unreadBadge else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = if (isUnread) FontWeight.Bold else FontWeight.Normal
                    )
                }
                Spacer(Modifier.height(3.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isTyping) {
                        Text(
                            text = strings.typingStatus,
                            style = MaterialTheme.typography.bodyMedium,
                            color = kathaColors.unreadBadge,
                            fontWeight = FontWeight.Medium,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        if (chat.lastMessageSenderId == currentUserId && chat.lastMessageText.isNotBlank()) {
                            Icon(
                                imageVector = Icons.Filled.DoneAll,
                                contentDescription = null,
                                tint = kathaColors.metaText,
                                modifier = Modifier
                                    .size(16.dp)
                                    .padding(end = 4.dp)
                            )
                        }
                        val previewText = when {
                            chat.lastMessageText.isNotBlank() -> chat.lastMessageText
                            chat.isSelfChat() -> strings.savedMessagesSubtitle
                            else -> strings.noMessagesHint
                        }
                        Text(
                            text = previewText,
                            style = MaterialTheme.typography.bodyMedium,
                            color = if (isUnread) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
                            fontWeight = if (isUnread) FontWeight.SemiBold else FontWeight.Normal,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (isMuted) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.NotificationsOff,
                            contentDescription = strings.actionMute,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isPinned) {
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.Filled.PushPin,
                            contentDescription = strings.actionPin,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                    if (isUnread) {
                        Spacer(Modifier.width(8.dp))
                        Box(
                            modifier = Modifier
                                .size(12.dp)
                                .clip(CircleShape)
                                .background(if (isMuted) MaterialTheme.colorScheme.outline else kathaColors.unreadBadge)
                        )
                    } else if (chat.isSelfChat()) {
                        Spacer(Modifier.width(8.dp))
                        Surface(
                            shape = RoundedCornerShape(8.dp),
                            color = MaterialTheme.colorScheme.primaryContainer
                        ) {
                            Text(
                                text = strings.selfBadge,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                            )
                        }
                    }
                }
            }
        }

        DropdownMenu(
            expanded = showMenu,
            onDismissRequest = { showMenu = false }
        ) {
            DropdownMenuItem(
                text = { Text(if (isPinned) strings.actionUnpin else strings.actionPin) },
                leadingIcon = { Icon(Icons.Filled.PushPin, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onTogglePin()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isMuted) strings.actionUnmute else strings.actionMute) },
                leadingIcon = { Icon(Icons.Filled.NotificationsOff, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onToggleMute()
                }
            )
            DropdownMenuItem(
                text = { Text(if (isArchived) strings.actionUnarchive else strings.actionArchive) },
                leadingIcon = { Icon(Icons.Filled.Archive, contentDescription = null) },
                onClick = {
                    showMenu = false
                    onToggleArchive()
                }
            )
        }
    }
}

@Composable
private fun EmptyChatsState(
    onStartNewChat: () -> Unit,
    onOpenSavedMessages: () -> Unit
) {
    val strings = LocalKathaStrings.current
    val previewPainter = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_empty_chats)
    } else null

    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 28.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AsyncImage(
            model = R.drawable.img_empty_chats,
            contentDescription = stringResource(R.string.cd_empty_chats),
            placeholder = previewPainter,
            error = previewPainter,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .size(176.dp)
                .clip(CircleShape)
        )
        Spacer(Modifier.height(20.dp))
        Text(
            text = strings.emptyChatsTitle,
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onBackground,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(8.dp))
        Text(
            text = strings.emptyChatsBody,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(24.dp))
        Button(
            onClick = onStartNewChat,
            shape = RoundedCornerShape(16.dp),
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.primary),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp)
                .testTag("empty_start_chat_button")
        ) {
            Text(text = strings.startNewChat, style = MaterialTheme.typography.labelLarge)
        }
        Spacer(Modifier.height(10.dp))
        OutlinedButton(
            onClick = onOpenSavedMessages,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("empty_saved_messages_button")
        ) {
            Icon(
                imageVector = Icons.Filled.Bookmark,
                contentDescription = null,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text(text = strings.savedMessagesTitle, style = MaterialTheme.typography.labelLarge)
        }
    }
}
