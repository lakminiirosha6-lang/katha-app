package com.example.ui.state

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLang
import com.example.core.UiState
import com.example.data.Chat
import com.example.data.ChatInvite
import com.example.data.DirectoryUser
import com.example.data.Message
import com.example.data.StatusUpdate
import com.example.data.UserPrivateProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.util.Date
import java.util.UUID

/**
 * In-memory local sandbox ViewModel for Guest testing.
 * Never calls Firebase Auth anonymous sign-in or touches Firestore.
 */
class GuestKathaViewModel(initialLang: AppLang) : ViewModel() {

    val guestUid = "guest_local_user"

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 8)
    val events = _events.asSharedFlow()

    private val _activeTab = MutableStateFlow(HomeTab.CHATS)
    val activeTab: StateFlow<HomeTab> = _activeTab.asStateFlow()

    private val _selectedChatId = MutableStateFlow<String?>(null)
    val selectedChatId: StateFlow<String?> = _selectedChatId.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _chatFilter = MutableStateFlow(ChatFilter.ALL)
    val chatFilter: StateFlow<ChatFilter> = _chatFilter.asStateFlow()

    private val _showContactsSheet = MutableStateFlow(false)
    val showContactsSheet: StateFlow<Boolean> = _showContactsSheet.asStateFlow()

    private val _isDarkModeOverride = MutableStateFlow<Boolean?>(null)
    val isDarkModeOverride: StateFlow<Boolean?> = _isDarkModeOverride.asStateFlow()

    private val _appLanguage = MutableStateFlow(initialLang)
    val appLanguage: StateFlow<AppLang> = _appLanguage.asStateFlow()

    private val _myProfile = MutableStateFlow(
        UserPrivateProfile(
            id = guestUid,
            userId = guestUid,
            email = "Local Guest Test Mode",
            displayName = if (initialLang == AppLang.SI) "Guest (ආගන්තුක)" else "Guest Tester",
            username = "guest_tester",
            phoneNumber = "",
            about = if (initialLang == AppLang.SI) "ඇප් එක පරීක්ෂා කරමින්..." else "Testing Katha app",
            language = initialLang.code,
            onboardingCompleted = true,
            createdAt = Timestamp.now(),
            updatedAt = Timestamp.now()
        )
    )
    val myProfile: StateFlow<UserPrivateProfile?> = _myProfile.asStateFlow()

    private val demoFriend1 = DirectoryUser(
        id = "demo_nimal",
        userId = "demo_nimal",
        displayName = "Nimal (Test)",
        username = "nimal_test",
        about = "Local test contact",
        online = true,
        lastSeen = Timestamp.now()
    )

    private val demoFriend2 = DirectoryUser(
        id = "demo_amaya",
        userId = "demo_amaya",
        displayName = "Amaya (Test)",
        username = "amaya_demo",
        about = "Online for testing",
        online = true,
        lastSeen = Timestamp.now()
    )

    private val _directory = MutableStateFlow(listOf(demoFriend1, demoFriend2))
    val directory: StateFlow<List<DirectoryUser>> = _directory.asStateFlow()

    private val _invites = MutableStateFlow(
        listOf(
            ChatInvite(
                id = "guest_inv_nimal",
                fromUid = demoFriend1.userId,
                fromName = demoFriend1.displayName,
                fromUsername = demoFriend1.username,
                toUid = guestUid,
                toName = _myProfile.value.displayName,
                toUsername = _myProfile.value.username,
                memberUids = listOf(demoFriend1.userId, guestUid),
                source = "username",
                status = "accepted",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
        )
    )
    val invites: StateFlow<List<ChatInvite>> = _invites.asStateFlow()

    private val initialMessages = mapOf(
        "guest_chat_nimal" to listOf(
            Message(
                id = "gm_1",
                chatId = "guest_chat_nimal",
                senderId = demoFriend1.userId,
                senderName = demoFriend1.displayName,
                text = if (initialLang == AppLang.SI) {
                    "ආයුබෝවන්! මේ Guest Test කතාබහක්. Photo එකක්, reply, edit හෝ emoji reaction එකක් දීලා බලන්න! 😊"
                } else {
                    "Hey! This is a local Guest test chat. Try sharing a photo, replying, editing, or reacting! 😊"
                },
                memberUids = listOf(guestUid, demoFriend1.userId),
                seenBy = listOf(demoFriend1.userId),
                createdAt = Timestamp(Date(System.currentTimeMillis() - 120_000L)),
                updatedAt = Timestamp(Date(System.currentTimeMillis() - 120_000L))
            )
        )
    )

    private val _messagesByChat = MutableStateFlow<Map<String, List<Message>>>(initialMessages)
    private val _activeMessagesState = MutableStateFlow<UiState<List<Message>>>(UiState.Success(emptyList()))
    val activeMessagesState: StateFlow<UiState<List<Message>>> = _activeMessagesState.asStateFlow()

    private val _chats = MutableStateFlow(
        listOf(
            Chat(
                id = "guest_chat_nimal",
                memberUids = listOf(guestUid, demoFriend1.userId),
                chatType = "direct",
                createdBy = guestUid,
                memberNames = mapOf(
                    guestUid to _myProfile.value.displayName,
                    demoFriend1.userId to demoFriend1.displayName
                ),
                lastMessageText = initialMessages.getValue("guest_chat_nimal").last().text,
                lastMessageSenderId = demoFriend1.userId,
                lastMessageAt = Timestamp(Date(System.currentTimeMillis() - 120_000L)),
                createdAt = Timestamp(Date(System.currentTimeMillis() - 120_000L)),
                updatedAt = Timestamp(Date(System.currentTimeMillis() - 120_000L))
            )
        )
    )
    val chats: StateFlow<List<Chat>> = _chats.asStateFlow()

    private val _statuses = MutableStateFlow(
        listOf(
            StatusUpdate(
                id = "gs_1",
                userId = demoFriend2.userId,
                authorName = demoFriend2.displayName,
                text = if (initialLang == AppLang.SI) {
                    "සුභ දවසක්! Katha ඇප් එකේ ස්ටේටස් එකක් පළ කරලා බලන්න ✨"
                } else {
                    "Have a great day! Try posting your own status update ✨"
                },
                backgroundColorHex = "#076C5A",
                viewedBy = listOf(demoFriend2.userId),
                createdAt = Timestamp(Date(System.currentTimeMillis() - 300_000L)),
                expiresAt = Timestamp(Date(System.currentTimeMillis() + 86_400_000L))
            )
        )
    )
    val statuses: StateFlow<List<StatusUpdate>> = _statuses.asStateFlow()

    private val _replyTarget = MutableStateFlow<Message?>(null)
    val replyTarget: StateFlow<Message?> = _replyTarget.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingImageData = MutableStateFlow("")
    val pendingImageData: StateFlow<String> = _pendingImageData.asStateFlow()

    private var replyJob: Job? = null

    fun myDisplayName(): String = _myProfile.value.displayName

    fun setTab(tab: HomeTab) {
        if (tab == HomeTab.ADMIN) return
        _activeTab.value = tab
    }

    fun setSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun setChatFilter(filter: ChatFilter) {
        _chatFilter.value = filter
    }

    fun openContactsSheet() {
        _showContactsSheet.value = true
    }

    fun closeContactsSheet() {
        _showContactsSheet.value = false
    }

    fun toggleDarkMode(isDark: Boolean) {
        _isDarkModeOverride.value = isDark
    }

    fun setLanguage(lang: AppLang) {
        _appLanguage.value = lang
        _myProfile.value = _myProfile.value.copy(language = lang.code)
    }

    fun openChat(chatId: String) {
        _selectedChatId.value = chatId
        _replyTarget.value = null
        _editingMessage.value = null
        _composerText.value = ""
        _pendingImageData.value = ""
        _activeMessagesState.value = UiState.Success(_messagesByChat.value[chatId].orEmpty())
    }

    fun closeChat() {
        _selectedChatId.value = null
        _replyTarget.value = null
        _editingMessage.value = null
        _composerText.value = ""
        _pendingImageData.value = ""
    }

    fun openSavedMessages(savedTitle: String) {
        val chatId = "guest_self"
        if (_chats.value.none { it.id == chatId }) {
            val now = Timestamp.now()
            val newChat = Chat(
                id = chatId,
                memberUids = listOf(guestUid),
                chatType = "self",
                title = savedTitle,
                createdBy = guestUid,
                memberNames = mapOf(guestUid to myDisplayName()),
                createdAt = now,
                updatedAt = now
            )
            _chats.value = listOf(newChat) + _chats.value
        }
        _showContactsSheet.value = false
        openChat(chatId)
    }

    fun sendDemoInvite(peer: DirectoryUser, sentToast: String) {
        val existing = _invites.value.firstOrNull { it.memberUids.contains(peer.userId) }
        if (existing == null) {
            val inv = ChatInvite(
                id = "guest_inv_${peer.userId}",
                fromUid = guestUid,
                fromName = myDisplayName(),
                fromUsername = _myProfile.value.username,
                toUid = peer.userId,
                toName = peer.displayName,
                toUsername = peer.username,
                memberUids = listOf(guestUid, peer.userId),
                source = "username",
                status = "accepted",
                createdAt = Timestamp.now(),
                updatedAt = Timestamp.now()
            )
            _invites.value = listOf(inv) + _invites.value
        }
        _events.tryEmit(sentToast)
        startDirectChat(peer)
    }

    fun startDirectChat(peer: DirectoryUser) {
        val chatId = "guest_chat_${peer.userId}"
        if (_chats.value.none { it.id == chatId }) {
            val now = Timestamp.now()
            val newChat = Chat(
                id = chatId,
                memberUids = listOf(guestUid, peer.userId),
                chatType = "direct",
                createdBy = guestUid,
                memberNames = mapOf(
                    guestUid to myDisplayName(),
                    peer.userId to peer.displayName
                ),
                createdAt = now,
                updatedAt = now
            )
            _chats.value = listOf(newChat) + _chats.value
        }
        _showContactsSheet.value = false
        openChat(chatId)
    }

    fun createGroupChat(title: String, members: List<DirectoryUser>) {
        if (title.isBlank()) return
        val now = Timestamp.now()
        val chatId = "guest_group_${UUID.randomUUID().toString().take(8)}"
        val memberUids = (listOf(guestUid) + members.map { it.userId }).distinct()
        val names = buildMap {
            put(guestUid, myDisplayName())
            members.forEach { put(it.userId, it.displayName) }
        }
        val group = Chat(
            id = chatId,
            memberUids = memberUids,
            chatType = "group",
            title = title.trim().take(60),
            createdBy = guestUid,
            memberNames = names,
            createdAt = now,
            updatedAt = now
        )
        _chats.value = listOf(group) + _chats.value
        _showContactsSheet.value = false
        openChat(chatId)
    }

    fun deleteChat(chatId: String) {
        _chats.value = _chats.value.filterNot { it.id == chatId }
        _messagesByChat.value = _messagesByChat.value - chatId
        if (_selectedChatId.value == chatId) closeChat()
    }

    fun onComposerTextChanged(newText: String) {
        _composerText.value = newText
    }

    fun setPendingImageData(dataUri: String) {
        _editingMessage.value = null
        _pendingImageData.value = dataUri
    }

    fun clearPendingImageData() {
        _pendingImageData.value = ""
    }

    fun startReply(message: Message) {
        _editingMessage.value = null
        _replyTarget.value = message
    }

    fun clearReply() {
        _replyTarget.value = null
    }

    fun startEdit(message: Message) {
        _replyTarget.value = null
        _pendingImageData.value = ""
        _editingMessage.value = message
        _composerText.value = message.text
    }

    fun cancelEdit() {
        _editingMessage.value = null
        _composerText.value = ""
    }

    fun sendCurrentMessage(chat: Chat, tooLongError: String, autoReplyText: String) {
        val text = _composerText.value.trim()
        val imageData = _pendingImageData.value
        if (text.isEmpty() && imageData.isBlank()) return
        if (text.length > 2000) {
            _events.tryEmit(tooLongError)
            return
        }

        val editing = _editingMessage.value
        val replying = _replyTarget.value
        _composerText.value = ""
        _pendingImageData.value = ""
        _editingMessage.value = null
        _replyTarget.value = null

        val now = Timestamp.now()
        if (editing != null) {
            val updated = _messagesByChat.value[chat.id].orEmpty().map {
                if (it.id == editing.id) it.copy(text = text, edited = true, updatedAt = now) else it
            }
            updateMessages(chat.id, updated)
            return
        }

        val msg = Message(
            id = "gm_${UUID.randomUUID().toString().take(8)}",
            chatId = chat.id,
            senderId = guestUid,
            senderName = myDisplayName(),
            text = text,
            imageData = imageData,
            messageType = if (imageData.isNotBlank()) "image" else "text",
            memberUids = chat.memberUids,
            replyToMessageId = replying?.id.orEmpty(),
            replyToText = replying?.text?.ifBlank { "Photo" }?.take(160).orEmpty(),
            replyToSender = replying?.senderName.orEmpty(),
            seenBy = listOf(guestUid),
            createdAt = now,
            updatedAt = now
        )
        val preview = if (imageData.isNotBlank() && text.isBlank()) "📷 Photo" else text
        val currentList = _messagesByChat.value[chat.id].orEmpty() + msg
        updateMessages(chat.id, currentList)
        updateChatPreview(chat.id, preview, guestUid, now)

        val peerUid = chat.otherMemberUid(guestUid)
        if (!chat.isSelfChat() && peerUid != null) {
            val peerName = chat.memberNames[peerUid] ?: "Test"
            replyJob?.cancel()
            replyJob = viewModelScope.launch {
                setChatTyping(chat.id, peerUid, true)
                delay(1100L)
                setChatTyping(chat.id, peerUid, false)
                val replyNow = Timestamp.now()
                val seenList = _messagesByChat.value[chat.id].orEmpty().map { m ->
                    if (m.senderId == guestUid && !m.seenBy.contains(peerUid)) {
                        m.copy(seenBy = m.seenBy + peerUid)
                    } else m
                }
                val replyMsg = Message(
                    id = "gm_${UUID.randomUUID().toString().take(8)}",
                    chatId = chat.id,
                    senderId = peerUid,
                    senderName = peerName,
                    text = autoReplyText,
                    memberUids = chat.memberUids,
                    seenBy = listOf(peerUid),
                    createdAt = replyNow,
                    updatedAt = replyNow
                )
                updateMessages(chat.id, seenList + replyMsg)
                updateChatPreview(chat.id, autoReplyText, peerUid, replyNow)
            }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        val now = Timestamp.now()
        val updated = _messagesByChat.value[chatId].orEmpty().map {
            if (it.id == messageId) it.copy(text = "", imageData = "", deleted = true, updatedAt = now) else it
        }
        updateMessages(chatId, updated)
    }

    fun toggleReaction(chatId: String, message: Message, emoji: String) {
        val updated = _messagesByChat.value[chatId].orEmpty().map { msg ->
            if (msg.id == message.id) {
                val map = msg.reactions.toMutableMap()
                if (map[guestUid] == emoji) map.remove(guestUid) else map[guestUid] = emoji
                msg.copy(reactions = map)
            } else msg
        }
        updateMessages(chatId, updated)
    }

    fun markChatRead(chat: Chat) {
        val now = Timestamp.now()
        _chats.value = _chats.value.map { c ->
            if (c.id == chat.id) c.copy(lastReadBy = c.lastReadBy + (guestUid to now)) else c
        }
    }

    fun showLocalToast(message: String) {
        _events.tryEmit(message)
    }

    fun postStatus(text: String, bgHex: String, onSuccess: () -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        val status = StatusUpdate(
            id = "gs_${UUID.randomUUID().toString().take(8)}",
            userId = guestUid,
            authorName = myDisplayName(),
            text = clean,
            backgroundColorHex = bgHex,
            viewedBy = listOf(guestUid),
            createdAt = Timestamp.now(),
            expiresAt = Timestamp(Date(System.currentTimeMillis() + 86_400_000L))
        )
        _statuses.value = listOf(status) + _statuses.value
        onSuccess()
    }

    fun markStatusViewed(status: StatusUpdate) {
        if (status.viewedBy.contains(guestUid)) return
        _statuses.value = _statuses.value.map {
            if (it.id == status.id) it.copy(viewedBy = it.viewedBy + guestUid) else it
        }
    }

    fun deleteStatus(statusId: String) {
        _statuses.value = _statuses.value.filterNot { it.id == statusId }
    }

    fun updateProfile(displayName: String, about: String, language: AppLang, savedToast: String) {
        val cleanName = displayName.trim().take(80).ifBlank { "Guest Tester" }
        _appLanguage.value = language
        _myProfile.value = _myProfile.value.copy(
            displayName = cleanName,
            about = about.trim().take(200),
            language = language.code,
            updatedAt = Timestamp.now()
        )
        _events.tryEmit(savedToast)
    }

    private fun updateMessages(chatId: String, messages: List<Message>) {
        _messagesByChat.value = _messagesByChat.value + (chatId to messages)
        if (_selectedChatId.value == chatId) {
            _activeMessagesState.value = UiState.Success(messages)
        }
    }

    private fun updateChatPreview(chatId: String, text: String, senderId: String, timestamp: Timestamp) {
        val updated = _chats.value.map { c ->
            if (c.id == chatId) {
                val readBy = if (senderId == guestUid) c.lastReadBy + (guestUid to timestamp) else c.lastReadBy
                c.copy(
                    lastMessageText = text.take(200),
                    lastMessageSenderId = senderId,
                    lastMessageAt = timestamp,
                    lastReadBy = readBy,
                    updatedAt = timestamp
                )
            } else c
        }.sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
        _chats.value = updated
    }

    private fun setChatTyping(chatId: String, uid: String, typing: Boolean) {
        _chats.value = _chats.value.map { c ->
            if (c.id == chatId) c.copy(typingBy = c.typingBy + (uid to typing)) else c
        }
    }

    override fun onCleared() {
        replyJob?.cancel()
        super.onCleared()
    }
}
