package com.example.ui.state

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.core.AppLang
import com.example.core.UiState
import com.example.data.AdminModerationRepository
import com.example.data.AppVersionConfig
import com.example.data.BannedUser
import com.example.data.Chat
import com.example.data.ChatInvite
import com.example.data.DirectoryUser
import com.example.data.KathaRepository
import com.example.data.Message
import com.example.data.StatusUpdate
import com.example.data.UserPrivateProfile
import com.example.data.UserReport
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

enum class HomeTab {
    CHATS,
    UPDATES,
    SETTINGS,
    ADMIN
}

enum class ChatFilter {
    ALL,
    UNREAD,
    GROUPS,
    ARCHIVED
}

@OptIn(ExperimentalCoroutinesApi::class)
class KathaViewModel(
    private val repository: KathaRepository,
    private val adminRepository: AdminModerationRepository,
    val currentUserId: String,
    private val firebaseUser: FirebaseUser
) : ViewModel() {

    val isAdmin: Boolean = adminRepository.isCurrentUserAdmin()

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 12)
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

    private val _replyTarget = MutableStateFlow<Message?>(null)
    val replyTarget: StateFlow<Message?> = _replyTarget.asStateFlow()

    private val _editingMessage = MutableStateFlow<Message?>(null)
    val editingMessage: StateFlow<Message?> = _editingMessage.asStateFlow()

    private val _composerText = MutableStateFlow("")
    val composerText: StateFlow<String> = _composerText.asStateFlow()

    private val _pendingImageData = MutableStateFlow("")
    val pendingImageData: StateFlow<String> = _pendingImageData.asStateFlow()

    private val _isSending = MutableStateFlow(false)
    val isSending: StateFlow<Boolean> = _isSending.asStateFlow()

    private val _profileLoaded = MutableStateFlow(false)
    val profileLoaded: StateFlow<Boolean> = _profileLoaded.asStateFlow()

    private val _isCompletingOnboarding = MutableStateFlow(false)
    val isCompletingOnboarding: StateFlow<Boolean> = _isCompletingOnboarding.asStateFlow()

    private val _isPhoneLookupBusy = MutableStateFlow(false)
    val isPhoneLookupBusy: StateFlow<Boolean> = _isPhoneLookupBusy.asStateFlow()

    // Admin inspection state
    private val _inspectedTargetUid = MutableStateFlow<String?>(null)
    val inspectedTargetUid: StateFlow<String?> = _inspectedTargetUid.asStateFlow()

    private val _inspectedUserDetails = MutableStateFlow<UserPrivateProfile?>(null)
    val inspectedUserDetails: StateFlow<UserPrivateProfile?> = _inspectedUserDetails.asStateFlow()

    private val _inspectedUserMessages = MutableStateFlow<List<Message>>(emptyList())
    val inspectedUserMessages: StateFlow<List<Message>> = _inspectedUserMessages.asStateFlow()

    private val _isInspecting = MutableStateFlow(false)
    val isInspecting: StateFlow<Boolean> = _isInspecting.asStateFlow()

    private var typingJob: Job? = null
    private var currentlyMarkedTyping = false

    val myProfile: StateFlow<UserPrivateProfile?> = repository.observeMyProfile(currentUserId)
        .onEach { _profileLoaded.value = true }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing profile", fsError ?: error)
            _profileLoaded.value = true
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val myBan: StateFlow<BannedUser?> = repository.observeMyBan(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing ban status", fsError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    val appVersionConfig: StateFlow<AppVersionConfig?> = repository.observeAppVersion(currentUserId)
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            Log.w(TAG, "Error observing app version config", fsError ?: error)
            emit(null)
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = null
        )

    private val _dismissedUpdateVersionCode = MutableStateFlow(0)
    val dismissedUpdateVersionCode: StateFlow<Int> = _dismissedUpdateVersionCode.asStateFlow()

    val appLanguage: StateFlow<AppLang> = myProfile
        .map { AppLang.fromCode(it?.language) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = AppLang.SI
        )

    val invitesState: StateFlow<UiState<List<ChatInvite>>> = repository.observeInvites(currentUserId)
        .map<List<ChatInvite>, UiState<List<ChatInvite>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing invites", root)
            emit(UiState.Error(root.message ?: "Failed to load invites"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val chatsState: StateFlow<UiState<List<Chat>>> = repository.observeChats(currentUserId)
        .map<List<Chat>, UiState<List<Chat>>> { UiState.Success(it) }
        .catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val root = fsError ?: error
            Log.w(TAG, "Error observing chats", root)
            emit(UiState.Error(root.message ?: "Failed to load chats"))
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    val directoryState: StateFlow<UiState<List<DirectoryUser>>> =
        repository.observeDirectory(currentUserId)
            .map<List<DirectoryUser>, UiState<List<DirectoryUser>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing directory", root)
                emit(UiState.Error(root.message ?: "Failed to load contacts"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val statusesState: StateFlow<UiState<List<StatusUpdate>>> =
        repository.observeStatuses(currentUserId)
            .map<List<StatusUpdate>, UiState<List<StatusUpdate>>> { UiState.Success(it) }
            .catch { error ->
                val fsError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fsError == null && error is CancellationException) throw error
                val root = fsError ?: error
                Log.w(TAG, "Error observing statuses", root)
                emit(UiState.Error(root.message ?: "Failed to load status updates"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    val allReportsState: StateFlow<UiState<List<UserReport>>> =
        if (!isAdmin) {
            MutableStateFlow<UiState<List<UserReport>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            adminRepository.observeAllReports(currentUserId)
                .map<List<UserReport>, UiState<List<UserReport>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load reports"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    val allBansState: StateFlow<UiState<List<BannedUser>>> =
        if (!isAdmin) {
            MutableStateFlow<UiState<List<BannedUser>>>(UiState.Success(emptyList())).asStateFlow()
        } else {
            adminRepository.observeAllBans(currentUserId)
                .map<List<BannedUser>, UiState<List<BannedUser>>> { UiState.Success(it) }
                .catch { error ->
                    val fsError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fsError == null && error is CancellationException) throw error
                    emit(UiState.Error((fsError ?: error).message ?: "Failed to load bans"))
                }
                .stateIn(
                    scope = viewModelScope,
                    started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                    initialValue = UiState.Loading
                )
        }

    val activeMessagesState: StateFlow<UiState<List<Message>>> = _selectedChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf<UiState<List<Message>>>(UiState.Success(emptyList()))
            } else {
                repository.observeMessages(chatId, currentUserId)
                    .map<List<Message>, UiState<List<Message>>> { UiState.Success(it) }
                    .catch { error ->
                        val fsError = generateSequence(error) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fsError == null && error is CancellationException) throw error
                        val root = fsError ?: error
                        Log.w(TAG, "Error observing messages for $chatId", root)
                        emit(UiState.Error(root.message ?: "Failed to load messages"))
                    }
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
            initialValue = UiState.Loading
        )

    init {
        viewModelScope.launch {
            repository.ensureUserProfile(firebaseUser)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Profile sync failed") }
        }
    }

    fun myDisplayName(): String =
        myProfile.value?.displayName?.ifBlank { null }
            ?: firebaseUser.displayName?.ifBlank { null }
            ?: firebaseUser.email?.substringBefore("@")?.ifBlank { null }
            ?: "Katha User"

    fun myUsername(): String = myProfile.value?.username.orEmpty()

    fun myPhotoUrl(): String =
        myProfile.value?.photoUrl?.ifBlank { null }
            ?: firebaseUser.photoUrl?.toString().orEmpty()

    fun completeOnboarding(
        displayName: String,
        rawUsername: String,
        rawPhone: String,
        onError: (String) -> Unit
    ) {
        if (_isCompletingOnboarding.value) return
        _isCompletingOnboarding.value = true
        viewModelScope.launch {
            repository.completeOnboarding(
                displayName = displayName,
                rawUsername = rawUsername,
                rawPhone = rawPhone,
                fallbackPhoto = firebaseUser.photoUrl?.toString().orEmpty()
            ).onFailure { err ->
                onError(err.message ?: "ERROR")
            }
            _isCompletingOnboarding.value = false
        }
    }

    fun setTab(tab: HomeTab) {
        if (tab == HomeTab.ADMIN && !isAdmin) return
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

    fun openChat(chatId: String) {
        if (_selectedChatId.value != chatId) {
            clearTypingIfNeeded()
            _replyTarget.value = null
            _editingMessage.value = null
            _composerText.value = ""
            _pendingImageData.value = ""
        }
        _selectedChatId.value = chatId
    }

    fun closeChat() {
        clearTypingIfNeeded()
        _selectedChatId.value = null
        _replyTarget.value = null
        _editingMessage.value = null
        _composerText.value = ""
        _pendingImageData.value = ""
    }

    fun openSavedMessages(savedTitle: String) {
        viewModelScope.launch {
            repository.getOrCreateSelfChat(myDisplayName(), myPhotoUrl(), savedTitle)
                .onSuccess { chatId ->
                    _showContactsSheet.value = false
                    openChat(chatId)
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not open Saved Messages")
                }
        }
    }

    fun sendInvite(peer: DirectoryUser, sentToast: String) {
        viewModelScope.launch {
            repository.sendInvite(myDisplayName(), myUsername(), myPhotoUrl(), peer, source = "username")
                .onSuccess { _events.tryEmit(sentToast) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not send invite") }
        }
    }

    fun openDirectChatFromAccepted(invite: ChatInvite, peer: DirectoryUser) {
        viewModelScope.launch {
            repository.ensureDirectChatFromInvite(invite.id, myDisplayName(), myPhotoUrl(), peer)
                .onSuccess { chatId ->
                    _showContactsSheet.value = false
                    openChat(chatId)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not open chat") }
        }
    }

    fun saveContactAndInviteByPhone(
        rawPhone: String,
        sentToast: String,
        notFoundToast: String,
        invalidToast: String
    ) {
        if (_isPhoneLookupBusy.value) return
        _isPhoneLookupBusy.value = true
        viewModelScope.launch {
            repository.saveContactAndInviteByPhone(rawPhone, myDisplayName(), myUsername(), myPhotoUrl())
                .onSuccess { peer ->
                    val label = if (peer.username.isNotBlank()) "@${peer.username}" else peer.displayName
                    _events.tryEmit("$sentToast ($label)")
                }
                .onFailure { err ->
                    val msg = when (err.message) {
                        "INVALID_PHONE" -> invalidToast
                        "PHONE_NOT_FOUND" -> notFoundToast
                        else -> err.localizedMessage ?: notFoundToast
                    }
                    _events.tryEmit(msg)
                }
            _isPhoneLookupBusy.value = false
        }
    }

    fun respondToInvite(invite: ChatInvite, accept: Boolean, acceptedToast: String) {
        viewModelScope.launch {
            repository.respondToInvite(invite, accept, myDisplayName(), myPhotoUrl())
                .onSuccess { chatId ->
                    if (accept) {
                        _events.tryEmit(acceptedToast)
                        if (!chatId.isNullOrBlank()) {
                            _showContactsSheet.value = false
                            openChat(chatId)
                        }
                    }
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update invite") }
        }
    }

    fun createGroupChat(title: String, members: List<DirectoryUser>) {
        if (title.isBlank()) return
        viewModelScope.launch {
            repository.createGroupChat(title, myDisplayName(), myPhotoUrl(), members)
                .onSuccess { chatId ->
                    _showContactsSheet.value = false
                    openChat(chatId)
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not create group")
                }
        }
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            repository.deleteChat(chatId)
                .onSuccess {
                    if (_selectedChatId.value == chatId) closeChat()
                }
                .onFailure {
                    _events.tryEmit(it.localizedMessage ?: "Could not delete chat")
                }
        }
    }

    fun onComposerTextChanged(newText: String) {
        _composerText.value = newText
        val chatId = _selectedChatId.value ?: return
        if (_editingMessage.value != null) return

        val shouldType = newText.isNotBlank()
        if (shouldType && !currentlyMarkedTyping) {
            currentlyMarkedTyping = true
            viewModelScope.launch { repository.setTyping(chatId, true) }
        }
        typingJob?.cancel()
        if (shouldType) {
            typingJob = viewModelScope.launch {
                delay(2800L)
                currentlyMarkedTyping = false
                repository.setTyping(chatId, false)
            }
        } else if (currentlyMarkedTyping) {
            currentlyMarkedTyping = false
            viewModelScope.launch { repository.setTyping(chatId, false) }
        }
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

    fun sendCurrentMessage(chat: Chat, tooLongError: String) {
        val text = _composerText.value.trim()
        val imageData = _pendingImageData.value
        if ((text.isEmpty() && imageData.isBlank()) || _isSending.value) return
        if (text.length > 2000) {
            _events.tryEmit(tooLongError)
            return
        }

        val editing = _editingMessage.value
        val replying = _replyTarget.value
        _isSending.value = true
        _composerText.value = ""
        _pendingImageData.value = ""
        _editingMessage.value = null
        _replyTarget.value = null
        typingJob?.cancel()
        currentlyMarkedTyping = false

        viewModelScope.launch {
            val result = if (editing != null) {
                repository.editMessage(chat.id, editing.id, text)
            } else {
                repository.sendMessage(chat, myDisplayName(), text, replying, imageData)
            }
            _isSending.value = false
            result.onFailure {
                _composerText.value = text
                _pendingImageData.value = imageData
                _events.tryEmit(it.localizedMessage ?: "Failed to send message")
            }
        }
    }

    fun deleteMessage(chatId: String, messageId: String) {
        viewModelScope.launch {
            repository.softDeleteMessage(chatId, messageId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete message") }
        }
    }

    fun toggleReaction(chatId: String, message: Message, emoji: String) {
        viewModelScope.launch {
            repository.toggleReaction(chatId, message, emoji)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to react") }
        }
    }

    fun sendVoiceMessage(chat: Chat, audioDataUri: String, durationSec: Int) {
        val replying = _replyTarget.value
        _replyTarget.value = null
        viewModelScope.launch {
            repository.sendVoiceMessage(chat, myDisplayName(), audioDataUri, durationSec, replying)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to send voice note") }
        }
    }

    fun sendPoll(chat: Chat, question: String, options: List<String>) {
        viewModelScope.launch {
            repository.sendPollMessage(chat, myDisplayName(), question, options)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to send poll") }
        }
    }

    fun votePoll(chatId: String, message: Message, optionIndex: Int) {
        viewModelScope.launch {
            repository.votePoll(chatId, message, optionIndex)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to vote") }
        }
    }

    fun toggleStar(chatId: String, message: Message) {
        viewModelScope.launch {
            repository.toggleStarMessage(chatId, message)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update star") }
        }
    }

    fun forwardMessage(targetChat: Chat, original: Message, successToast: String) {
        viewModelScope.launch {
            repository.forwardMessage(targetChat, myDisplayName(), original)
                .onSuccess { _events.tryEmit(successToast) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to forward message") }
        }
    }

    fun togglePinChat(chatId: String) {
        val current = myProfile.value?.pinnedChatIds.orEmpty()
        viewModelScope.launch {
            repository.toggleUserListField("pinnedChatIds", chatId, current, maxItems = 50)
        }
    }

    fun toggleMuteChat(chatId: String) {
        val current = myProfile.value?.mutedChatIds.orEmpty()
        viewModelScope.launch {
            repository.toggleUserListField("mutedChatIds", chatId, current, maxItems = 100)
        }
    }

    fun toggleArchiveChat(chatId: String) {
        val current = myProfile.value?.archivedChatIds.orEmpty()
        viewModelScope.launch {
            repository.toggleUserListField("archivedChatIds", chatId, current, maxItems = 100)
        }
    }

    fun toggleBlockUser(targetUid: String) {
        val current = myProfile.value?.blockedUids.orEmpty()
        viewModelScope.launch {
            repository.toggleUserListField("blockedUids", targetUid, current, maxItems = 100)
        }
    }

    fun setReadReceiptsEnabled(enabled: Boolean) {
        viewModelScope.launch {
            repository.setReadReceiptsEnabled(enabled)
        }
    }

    fun renameGroup(chatId: String, newTitle: String) {
        if (newTitle.isBlank()) return
        viewModelScope.launch {
            repository.renameGroupChat(chatId, newTitle)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not rename group") }
        }
    }

    fun leaveGroup(chat: Chat) {
        viewModelScope.launch {
            repository.leaveGroupChat(chat)
                .onSuccess { if (_selectedChatId.value == chat.id) closeChat() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Could not leave group") }
        }
    }

    fun markChatRead(chat: Chat, messages: List<Message>) {
        val unread = messages.filter { !it.deleted && it.senderId != currentUserId && !it.seenBy.contains(currentUserId) }
        val needsChatRead = chat.hasUnreadFor(currentUserId)
        if (unread.isEmpty() && !needsChatRead) return
        val sendReceipts = myProfile.value?.readReceiptsEnabled != false
        viewModelScope.launch {
            repository.markMessagesAndChatRead(chat, unread, sendReadReceipts = sendReceipts)
        }
    }

    fun submitReport(
        chat: Chat,
        reportedUser: DirectoryUser,
        reason: String,
        messages: List<Message>,
        submittedToast: String
    ) {
        viewModelScope.launch {
            adminRepository.submitReport(
                reporterName = myDisplayName(),
                reporterUsername = myUsername(),
                reportedUserId = reportedUser.userId,
                reportedName = reportedUser.displayName,
                reportedUsername = reportedUser.username,
                reportedAbout = reportedUser.about,
                chatId = chat.id,
                reason = reason,
                chatMessages = messages
            ).onSuccess {
                _events.tryEmit(submittedToast)
            }.onFailure {
                _events.tryEmit(it.localizedMessage ?: "Failed to submit report")
            }
        }
    }

    // --- Admin Actions ---

    fun banByUsername(rawUsername: String, reason: String, bannedToast: String, notFoundToast: String, invalidToast: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminRepository.banUserByUsername(rawUsername, reason)
                .onSuccess { uname -> _events.tryEmit("$bannedToast (@$uname)") }
                .onFailure { err ->
                    val msg = when (err.message) {
                        "USER_NOT_FOUND" -> notFoundToast
                        "INVALID_USERNAME" -> invalidToast
                        else -> err.localizedMessage ?: notFoundToast
                    }
                    _events.tryEmit(msg)
                }
        }
    }

    fun banUserFromReport(report: UserReport, reason: String, bannedToast: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminRepository.banUserById(report.reportedUserId, report.reportedUsername, reason)
                .onSuccess {
                    adminRepository.markReportStatus(report.id, "banned")
                    _events.tryEmit(bannedToast)
                }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to ban user") }
        }
    }

    fun unbanUser(targetUid: String, unbannedToast: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminRepository.unbanUser(targetUid)
                .onSuccess { _events.tryEmit(unbannedToast) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to unban user") }
        }
    }

    fun markReportReviewed(reportId: String) {
        if (!isAdmin) return
        viewModelScope.launch {
            adminRepository.markReportStatus(reportId, "reviewed")
        }
    }

    fun inspectUserDetailsAndMessages(userId: String) {
        if (!isAdmin) return
        _inspectedTargetUid.value = userId
        _isInspecting.value = true
        _inspectedUserDetails.value = null
        _inspectedUserMessages.value = emptyList()
        viewModelScope.launch {
            adminRepository.loadUserPrivateDetails(userId)
                .onSuccess { _inspectedUserDetails.value = it }
            adminRepository.loadAllMessagesSentByUser(userId)
                .onSuccess { _inspectedUserMessages.value = it }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to load user messages") }
            _isInspecting.value = false
        }
    }

    fun clearInspection() {
        _inspectedTargetUid.value = null
        _inspectedUserDetails.value = null
        _inspectedUserMessages.value = emptyList()
    }

    fun dismissOptionalUpdate(versionCode: Int) {
        _dismissedUpdateVersionCode.value = versionCode
    }

    fun publishAppUpdate(
        versionCode: Int,
        versionName: String,
        forceUpdate: Boolean,
        releaseNotes: String,
        downloadUrl: String,
        successToast: String,
        errorToast: String
    ) {
        if (!isAdmin) return
        val minRequired = if (forceUpdate) versionCode else 1
        viewModelScope.launch {
            adminRepository.publishAppUpdate(
                latestVersionCode = versionCode,
                latestVersionName = versionName,
                minRequiredVersionCode = minRequired,
                updateTitle = "",
                releaseNotes = releaseNotes,
                downloadUrl = downloadUrl
            ).onSuccess {
                _events.tryEmit(successToast)
            }.onFailure {
                _events.tryEmit(errorToast)
            }
        }
    }

    // --- Statuses & Profile ---

    fun postStatus(text: String, bgHex: String, onSuccess: () -> Unit) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        viewModelScope.launch {
            repository.postStatus(myDisplayName(), myPhotoUrl(), clean, bgHex)
                .onSuccess { onSuccess() }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to post status") }
        }
    }

    fun markStatusViewed(status: StatusUpdate) {
        viewModelScope.launch {
            repository.markStatusViewed(status)
        }
    }

    fun deleteStatus(statusId: String) {
        viewModelScope.launch {
            repository.deleteStatus(statusId)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to delete status") }
        }
    }

    fun updateProfile(displayName: String, about: String, language: AppLang, savedMessage: String) {
        viewModelScope.launch {
            repository.updateProfile(displayName, about, language.code)
                .onSuccess { _events.tryEmit(savedMessage) }
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to update profile") }
        }
    }

    fun setLanguage(language: AppLang) {
        viewModelScope.launch {
            repository.updateLanguage(language.code)
                .onFailure { _events.tryEmit(it.localizedMessage ?: "Failed to switch language") }
        }
    }

    fun setPresence(online: Boolean) {
        viewModelScope.launch {
            repository.setPresence(online)
        }
    }

    suspend fun prepareSignOut() {
        clearTypingImmediate()
        repository.setPresence(false)
    }

    private fun clearTypingIfNeeded() {
        val chatId = _selectedChatId.value ?: return
        typingJob?.cancel()
        if (currentlyMarkedTyping) {
            currentlyMarkedTyping = false
            viewModelScope.launch { repository.setTyping(chatId, false) }
        }
    }

    private suspend fun clearTypingImmediate() {
        val chatId = _selectedChatId.value ?: return
        typingJob?.cancel()
        if (currentlyMarkedTyping) {
            currentlyMarkedTyping = false
            repository.setTyping(chatId, false)
        }
    }

    override fun onCleared() {
        typingJob?.cancel()
        super.onCleared()
    }

    private companion object {
        const val TAG = "KathaVM"
        const val STOP_TIMEOUT_MILLIS = 5000L
    }
}
