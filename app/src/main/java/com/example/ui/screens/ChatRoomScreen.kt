package com.example.ui.screens

import android.Manifest
import android.content.pm.PackageManager
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.Forward
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.NotificationsOff
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.PushPin
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalKathaStrings
import com.example.core.MediaHelper
import com.example.core.TimeFormatter
import com.example.core.UiState
import com.example.core.VoiceNotePlayer
import com.example.core.VoiceNoteRecorder
import com.example.data.Chat
import com.example.data.DirectoryUser
import com.example.data.Message
import com.example.ui.components.ChatMediaGalleryDialog
import com.example.ui.components.CreatePollDialog
import com.example.ui.components.ForwardMessageDialog
import com.example.ui.components.KathaAvatar
import com.example.ui.components.MessageInfoDialog
import com.example.ui.components.MessageStatusTick
import com.example.ui.components.PollBubbleContent
import com.example.ui.components.StarredMessagesDialog
import com.example.ui.components.TypingDots
import com.example.ui.components.VoiceNoteBubbleContent
import com.example.ui.theme.LocalKathaColors
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private val QuickReactions = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")
private val QuickEmojiTray = listOf("😊", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "👋", "😍", "🥳", "✨", "☕", "🌺", "💪")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    chat: Chat,
    allChats: List<Chat> = emptyList(),
    currentUserId: String,
    directoryUsers: List<DirectoryUser>,
    messagesState: UiState<List<Message>>,
    composerText: String,
    pendingImageData: String,
    replyTarget: Message?,
    editingMessage: Message?,
    isSending: Boolean,
    showBackButton: Boolean,
    isPinned: Boolean = false,
    isMuted: Boolean = false,
    isArchived: Boolean = false,
    isPeerBlocked: Boolean = false,
    onBack: () -> Unit,
    onComposerChange: (String) -> Unit,
    onPickImageData: (String) -> Unit,
    onClearPendingImage: () -> Unit,
    onSend: () -> Unit,
    onSendVoice: (audioDataUri: String, durationSec: Int) -> Unit = { _, _ -> },
    onSendPoll: (question: String, options: List<String>) -> Unit = { _, _ -> },
    onVotePoll: (Message, Int) -> Unit = { _, _ -> },
    onToggleStar: (Message) -> Unit = {},
    onForwardMessage: (Chat, Message) -> Unit = { _, _ -> },
    onTogglePin: () -> Unit = {},
    onToggleMute: () -> Unit = {},
    onToggleArchive: () -> Unit = {},
    onToggleBlockPeer: (String) -> Unit = {},
    onRenameGroup: (String) -> Unit = {},
    onLeaveGroup: () -> Unit = {},
    onReply: (Message) -> Unit,
    onClearReply: () -> Unit,
    onStartEdit: (Message) -> Unit,
    onCancelEdit: () -> Unit,
    onDeleteMessage: (String) -> Unit,
    onToggleReaction: (Message, String) -> Unit,
    onMarkRead: (List<Message>) -> Unit,
    onDeleteChat: () -> Unit,
    onReportUser: ((reportedUser: DirectoryUser, reason: String, messages: List<Message>) -> Unit)? = null,
    onShowToast: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    if (showBackButton) {
        BackHandler(onBack = onBack)
    }

    val strings = LocalKathaStrings.current
    val kathaColors = LocalKathaColors.current
    val clipboard = LocalClipboardManager.current
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()

    var selectedMessage by remember { mutableStateOf<Message?>(null) }
    var showEmojiTray by remember { mutableStateOf(false) }
    var showInfoSheet by remember { mutableStateOf(false) }
    var confirmDeleteChat by remember { mutableStateOf(false) }
    var showReportDialog by remember { mutableStateOf(false) }
    var reportReason by remember { mutableStateOf("") }
    var fullscreenImageData by remember { mutableStateOf<String?>(null) }
    var isCompressingPhoto by remember { mutableStateOf(false) }

    // New WhatsApp-style state
    var showSearchBar by remember { mutableStateOf(false) }
    var chatSearchQuery by remember { mutableStateOf("") }
    var showPollDialog by remember { mutableStateOf(false) }
    var forwardingMessage by remember { mutableStateOf<Message?>(null) }
    var infoMessage by remember { mutableStateOf<Message?>(null) }
    var showStarredDialog by remember { mutableStateOf(false) }
    var showMediaDialog by remember { mutableStateOf(false) }
    var showRenameDialog by remember { mutableStateOf(false) }
    var renameText by remember(chat.title) { mutableStateOf(chat.title) }

    // Voice recorder & playback state
    val voiceRecorder = remember(context) { VoiceNoteRecorder(context) }
    var isRecording by remember { mutableStateOf(false) }
    var recordingSeconds by remember { mutableIntStateOf(0) }
    var playingMessageId by remember { mutableStateOf<String?>(null) }

    DisposableEffect(Unit) {
        onDispose {
            voiceRecorder.stopAndDiscard()
            VoiceNotePlayer.stop()
        }
    }

    LaunchedEffect(isRecording) {
        if (isRecording) {
            recordingSeconds = 0
            while (isRecording && recordingSeconds < VoiceNoteRecorder.MAX_DURATION_SEC) {
                delay(1000L)
                recordingSeconds += 1
            }
            if (isRecording && recordingSeconds >= VoiceNoteRecorder.MAX_DURATION_SEC) {
                isRecording = false
                voiceRecorder.stopAndEncode()
                    .onSuccess { (uri, dur) -> onSendVoice(uri, dur) }
                    .onFailure { onShowToast(strings.voiceNoteError) }
            }
        }
    }

    val startVoiceRecording: () -> Unit = {
        voiceRecorder.start()
            .onSuccess { isRecording = true }
            .onFailure { onShowToast(strings.voiceNoteError) }
    }

    val micPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) startVoiceRecording() else onShowToast(strings.micPermissionDenied)
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            isCompressingPhoto = true
            scope.launch {
                MediaHelper.compressUriToDataUri(context, uri)
                    .onSuccess { dataUri -> onPickImageData(dataUri) }
                    .onFailure { onShowToast(strings.pickPhotoError) }
                isCompressingPhoto = false
            }
        }
    }

    val directoryById = remember(directoryUsers) { directoryUsers.associateBy { it.userId } }
    val peerUid = chat.otherMemberUid(currentUserId)
    val peerUser = peerUid?.let { uid ->
        directoryById[uid] ?: DirectoryUser(
            id = uid,
            userId = uid,
            displayName = chat.memberNames[uid].orEmpty().ifBlank { "User" },
            photoUrl = chat.memberPhotos[uid].orEmpty()
        )
    }
    val peerOnline = peerUid != null && directoryById[peerUid]?.online == true
    val chatTitle = chat.displayTitle(currentUserId, strings.savedMessagesTitle, strings.groupChatLabel)
    val chatPhoto = chat.displayPhoto(currentUserId).ifBlank {
        if (peerUid != null) directoryById[peerUid]?.photoUrl.orEmpty() else ""
    }
    val typingNames = chat.otherTypingNames(currentUserId)

    val subtitleText = when {
        typingNames.isNotEmpty() -> strings.typingStatus
        chat.isSelfChat() -> strings.savedMessagesSubtitle
        chat.isGroupChat() -> strings.membersCount(chat.memberUids.size)
        peerOnline -> strings.onlineStatus
        else -> strings.offlineStatus
    }

    val successMessages = (messagesState as? UiState.Success)?.data
    val displayedMessages = remember(successMessages, chatSearchQuery, showSearchBar) {
        val list = successMessages.orEmpty()
        val q = if (showSearchBar) chatSearchQuery.trim().lowercase() else ""
        if (q.isEmpty()) list else list.filter {
            it.text.lowercase().contains(q) ||
                it.pollQuestion.lowercase().contains(q) ||
                it.senderName.lowercase().contains(q)
        }
    }

    LaunchedEffect(chat.id, successMessages?.size) {
        if (!successMessages.isNullOrEmpty()) {
            onMarkRead(successMessages)
            if (!showSearchBar || chatSearchQuery.isBlank()) {
                listState.animateScrollToItem(successMessages.lastIndex)
            }
        }
    }

    val wallpaperPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_chat_pattern)
    } else null

    val hasContentToSend = composerText.isNotBlank() || pendingImageData.isNotBlank()
    val canSend = hasContentToSend && !isSending && !isCompressingPhoto

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(kathaColors.chatCanvas)
            .imePadding()
    ) {
        // Chat Top Bar
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            shadowElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 4.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("chat_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.cd_back)
                            )
                        }
                    } else {
                        Spacer(Modifier.width(12.dp))
                    }
                    Row(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { showInfoSheet = true }
                            .padding(vertical = 4.dp, horizontal = 4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KathaAvatar(
                            name = chatTitle,
                            photoUrl = chatPhoto,
                            size = 40.dp,
                            isGroup = chat.isGroupChat(),
                            isSelf = chat.isSelfChat(),
                            online = peerOnline
                        )
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = chatTitle,
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(
                                    text = subtitleText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (typingNames.isNotEmpty() || peerOnline) {
                                        kathaColors.unreadBadge
                                    } else {
                                        MaterialTheme.colorScheme.onSurfaceVariant
                                    },
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (typingNames.isNotEmpty()) {
                                    TypingDots()
                                }
                            }
                        }
                    }
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) chatSearchQuery = ""
                        },
                        modifier = Modifier.testTag("chat_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Filled.Close else Icons.Filled.Search,
                            contentDescription = stringResource(R.string.cd_search),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = { showInfoSheet = true },
                        modifier = Modifier.testTag("chat_info_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Info,
                            contentDescription = stringResource(R.string.cd_more_options),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                AnimatedVisibility(visible = showSearchBar) {
                    TextField(
                        value = chatSearchQuery,
                        onValueChange = { chatSearchQuery = it },
                        placeholder = { Text(strings.searchInChatHint) },
                        singleLine = true,
                        colors = TextFieldDefaults.colors(
                            focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                            focusedIndicatorColor = Color.Transparent,
                            unfocusedIndicatorColor = Color.Transparent
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 6.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .testTag("in_chat_search_input")
                    )
                }
            }
        }

        // Messages Area with Wallpaper
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (!kathaColors.isDark) {
                AsyncImage(
                    model = R.drawable.img_chat_pattern,
                    contentDescription = stringResource(R.string.cd_chat_wallpaper),
                    placeholder = wallpaperPreview,
                    error = wallpaperPreview,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .alpha(0.65f)
                )
            }

            when (messagesState) {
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
                            text = messagesState.message,
                            color = MaterialTheme.colorScheme.error,
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
                is UiState.Success -> {
                    if (displayedMessages.isEmpty()) {
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(32.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Surface(
                                shape = RoundedCornerShape(20.dp),
                                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                tonalElevation = 2.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(horizontal = 24.dp, vertical = 18.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    Text(
                                        text = if (showSearchBar && chatSearchQuery.isNotBlank()) strings.emptySearchResults else strings.noMessagesYet,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    if (!showSearchBar || chatSearchQuery.isBlank()) {
                                        Spacer(Modifier.height(4.dp))
                                        Text(
                                            text = strings.noMessagesHint,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    } else {
                        LazyColumn(
                            state = listState,
                            contentPadding = PaddingValues(horizontal = 12.dp, vertical = 10.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                            modifier = Modifier.fillMaxSize()
                        ) {
                            items(displayedMessages.size, key = { displayedMessages[it].id }) { index ->
                                val msg = displayedMessages[index]
                                val prevMsg = displayedMessages.getOrNull(index - 1)
                                val showDateHeader = prevMsg == null ||
                                    TimeFormatter.dayBucketKey(prevMsg.createdAt) !=
                                    TimeFormatter.dayBucketKey(msg.createdAt)

                                if (showDateHeader) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(vertical = 8.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Surface(
                                            shape = RoundedCornerShape(12.dp),
                                            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.92f),
                                            tonalElevation = 1.dp
                                        ) {
                                            Text(
                                                text = TimeFormatter.formatDateDivider(msg.createdAt, strings),
                                                style = MaterialTheme.typography.labelMedium,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
                                            )
                                        }
                                    }
                                }

                                val isMine = msg.senderId == currentUserId
                                val showSenderLabel = chat.isGroupChat() && !isMine &&
                                    (prevMsg == null || prevMsg.senderId != msg.senderId || showDateHeader)

                                MessageBubble(
                                    message = msg,
                                    isMine = isMine,
                                    isSelfChat = chat.isSelfChat(),
                                    currentUserId = currentUserId,
                                    showSenderLabel = showSenderLabel,
                                    isPlayingVoice = playingMessageId == msg.id,
                                    onToggleVoicePlay = {
                                        if (playingMessageId == msg.id) {
                                            VoiceNotePlayer.stop()
                                            playingMessageId = null
                                        } else {
                                            playingMessageId = msg.id
                                            VoiceNotePlayer.play(
                                                context = context,
                                                key = msg.id,
                                                audioDataUri = msg.audioData,
                                                onComplete = { playingMessageId = null },
                                                onError = {
                                                    playingMessageId = null
                                                    onShowToast(strings.voiceNoteError)
                                                }
                                            )
                                        }
                                    },
                                    onVotePoll = { optIdx -> onVotePoll(msg, optIdx) },
                                    onPhotoClick = { dataUri -> fullscreenImageData = dataUri },
                                    onLongClick = { if (!msg.deleted) selectedMessage = msg }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Quick Emoji Strip
        AnimatedVisibility(visible = showEmojiTray && !isPeerBlocked) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 2.dp,
                modifier = Modifier.fillMaxWidth()
            ) {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 10.dp, vertical = 6.dp),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    items(QuickEmojiTray) { emoji ->
                        Text(
                            text = emoji,
                            fontSize = 24.sp,
                            modifier = Modifier
                                .clip(CircleShape)
                                .clickable { onComposerChange(composerText + emoji) }
                                .padding(8.dp)
                        )
                    }
                }
            }
        }

        // Pending Photo Preview Bar
        AnimatedVisibility(visible = pendingImageData.isNotBlank() && !isPeerBlocked) {
            val previewBmp = remember(pendingImageData) {
                MediaHelper.decodeDataUriToBitmap(pendingImageData)
            }
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (previewBmp != null) {
                        Image(
                            bitmap = previewBmp.asImageBitmap(),
                            contentDescription = strings.photoLabel,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(10.dp))
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Text(
                        text = strings.photoPreviewLabel,
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.weight(1f)
                    )
                    IconButton(
                        onClick = onClearPendingImage,
                        modifier = Modifier.testTag("clear_pending_photo_button")
                    ) {
                        Icon(Icons.Filled.Close, contentDescription = stringResource(R.string.cd_close))
                    }
                }
            }
        }

        // Reply / Edit Preview Bar
        AnimatedVisibility(visible = (replyTarget != null || editingMessage != null) && !isPeerBlocked) {
            Surface(
                color = MaterialTheme.colorScheme.surface,
                tonalElevation = 3.dp,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 4.dp),
                shape = RoundedCornerShape(14.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 10.dp, end = 4.dp, top = 6.dp, bottom = 6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .width(4.dp)
                            .height(34.dp)
                            .clip(RoundedCornerShape(2.dp))
                            .background(kathaColors.replyStripe)
                    )
                    Spacer(Modifier.width(10.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (editingMessage != null) {
                                strings.editingLabel
                            } else {
                                "${strings.replyingToLabel} ${replyTarget?.senderName.orEmpty()}"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            color = kathaColors.replyStripe,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = (editingMessage ?: replyTarget)?.let { m ->
                                when {
                                    m.text.isNotBlank() -> m.text
                                    m.hasAudio() -> "🎤 ${strings.voiceMessageLabel}"
                                    m.isPoll() -> "📊 ${m.pollQuestion}"
                                    else -> strings.photoPreviewLabel
                                }
                            }.orEmpty(),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    IconButton(
                        onClick = { if (editingMessage != null) onCancelEdit() else onClearReply() },
                        modifier = Modifier.testTag("clear_reply_button")
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.cd_clear_reply)
                        )
                    }
                }
            }
        }

        // Composer OR Blocked Banner OR Recording Bar
        when {
            isPeerBlocked && peerUid != null -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 2.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = strings.userBlockedBanner,
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.weight(1f)
                        )
                        OutlinedButton(onClick = { onToggleBlockPeer(peerUid) }) {
                            Text(strings.unblockUserButton)
                        }
                    }
                }
            }
            isRecording -> {
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 3.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = {
                                isRecording = false
                                voiceRecorder.stopAndDiscard()
                            },
                            modifier = Modifier.testTag("cancel_recording_button")
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Delete,
                                contentDescription = strings.cancelButton,
                                tint = MaterialTheme.colorScheme.error
                            )
                        }
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.error)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "${strings.recordingLabel}  ${VoiceNotePlayer.formatDuration(recordingSeconds)}",
                            style = MaterialTheme.typography.titleSmall,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Surface(
                            onClick = {
                                isRecording = false
                                scope.launch {
                                    voiceRecorder.stopAndEncode()
                                        .onSuccess { (uri, dur) -> onSendVoice(uri, dur) }
                                        .onFailure { onShowToast(strings.voiceNoteError) }
                                }
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(50.dp)
                                .testTag("send_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.Send,
                                    contentDescription = stringResource(R.string.cd_send),
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
            else -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .navigationBarsPadding()
                        .padding(horizontal = 8.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    Surface(
                        shape = RoundedCornerShape(28.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 2.dp,
                        modifier = Modifier.weight(1f)
                    ) {
                        Row(verticalAlignment = Alignment.Bottom) {
                            IconButton(
                                onClick = { showEmojiTray = !showEmojiTray },
                                modifier = Modifier.testTag("emoji_toggle_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Filled.SentimentSatisfiedAlt,
                                    contentDescription = stringResource(R.string.cd_emoji_toggle),
                                    tint = if (showEmojiTray) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            TextField(
                                value = composerText,
                                onValueChange = onComposerChange,
                                placeholder = {
                                    Text(
                                        text = strings.messageHint,
                                        style = MaterialTheme.typography.bodyLarge,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                },
                                maxLines = 5,
                                colors = TextFieldDefaults.colors(
                                    focusedContainerColor = Color.Transparent,
                                    unfocusedContainerColor = Color.Transparent,
                                    focusedIndicatorColor = Color.Transparent,
                                    unfocusedIndicatorColor = Color.Transparent
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("message_input")
                            )
                            if (editingMessage == null && composerText.isBlank()) {
                                IconButton(
                                    onClick = { showPollDialog = true },
                                    modifier = Modifier.testTag("open_poll_dialog_button")
                                ) {
                                    Icon(
                                        imageVector = Icons.Filled.Poll,
                                        contentDescription = strings.createPollTitle,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            IconButton(
                                onClick = {
                                    photoPicker.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                                    )
                                },
                                enabled = !isCompressingPhoto && editingMessage == null,
                                modifier = Modifier.testTag("pick_photo_button")
                            ) {
                                if (isCompressingPhoto) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Filled.PhotoLibrary,
                                        contentDescription = strings.photoLabel,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                    Spacer(Modifier.width(8.dp))
                    if (hasContentToSend || editingMessage != null) {
                        Surface(
                            onClick = onSend,
                            enabled = canSend,
                            shape = CircleShape,
                            color = if (canSend) MaterialTheme.colorScheme.primary
                            else MaterialTheme.colorScheme.surfaceVariant,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("send_message_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (isSending) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.AutoMirrored.Filled.Send,
                                        contentDescription = stringResource(R.string.cd_send),
                                        tint = if (canSend) MaterialTheme.colorScheme.onPrimary
                                        else MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    } else {
                        Surface(
                            onClick = {
                                val granted = ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.RECORD_AUDIO
                                ) == PackageManager.PERMISSION_GRANTED
                                if (granted) startVoiceRecording()
                                else micPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            },
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            shadowElevation = 3.dp,
                            modifier = Modifier
                                .size(52.dp)
                                .testTag("record_voice_button")
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Filled.Mic,
                                    contentDescription = strings.voiceMessageLabel,
                                    tint = MaterialTheme.colorScheme.onPrimary
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    // Fullscreen Photo Viewer Dialog
    fullscreenImageData?.let { imgData ->
        val bmp = remember(imgData) { MediaHelper.decodeDataUriToBitmap(imgData) }
        Dialog(
            onDismissRequest = { fullscreenImageData = null },
            properties = DialogProperties(usePlatformDefaultWidth = false)
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black.copy(alpha = 0.94f))
                    .clickable { fullscreenImageData = null },
                contentAlignment = Alignment.Center
            ) {
                if (bmp != null) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = strings.photoLabel,
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp)
                    )
                }
                IconButton(
                    onClick = { fullscreenImageData = null },
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .statusBarsPadding()
                        .padding(12.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.cd_close),
                        tint = Color.White
                    )
                }
            }
        }
    }

    // Long-press Message Action Sheet
    selectedMessage?.let { target ->
        val isMine = target.senderId == currentUserId
        val isStarred = target.isStarredBy(currentUserId)
        ModalBottomSheet(
            onDismissRequest = { selectedMessage = null },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp)
                    .padding(bottom = 28.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    QuickReactions.forEach { emoji ->
                        val active = target.reactions[currentUserId] == emoji
                        Surface(
                            onClick = {
                                onToggleReaction(target, emoji)
                                selectedMessage = null
                            },
                            shape = CircleShape,
                            color = if (active) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surfaceContainerLow,
                            modifier = Modifier.size(48.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Text(text = emoji, fontSize = 22.sp)
                            }
                        }
                    }
                }
                Spacer(Modifier.height(14.dp))
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Spacer(Modifier.height(6.dp))

                ActionSheetItem(Icons.AutoMirrored.Filled.Reply, strings.actionReply) {
                    onReply(target)
                    selectedMessage = null
                }
                ActionSheetItem(
                    if (isStarred) Icons.Filled.StarOutline else Icons.Filled.Star,
                    if (isStarred) strings.actionUnstar else strings.actionStar
                ) {
                    onToggleStar(target)
                    selectedMessage = null
                }
                if (allChats.isNotEmpty()) {
                    ActionSheetItem(Icons.AutoMirrored.Filled.Forward, strings.actionForward) {
                        forwardingMessage = target
                        selectedMessage = null
                    }
                }
                if (target.text.isNotBlank()) {
                    ActionSheetItem(Icons.Filled.ContentCopy, strings.actionCopy) {
                        clipboard.setText(AnnotatedString(target.text))
                        onShowToast(strings.copiedToast)
                        selectedMessage = null
                    }
                }
                ActionSheetItem(Icons.Filled.Info, strings.actionMessageInfo) {
                    infoMessage = target
                    selectedMessage = null
                }
                if (isMine) {
                    if (target.text.isNotBlank() && !target.isPoll() && !target.hasAudio()) {
                        ActionSheetItem(Icons.Filled.Edit, strings.actionEdit) {
                            onStartEdit(target)
                            selectedMessage = null
                        }
                    }
                    ActionSheetItem(
                        Icons.Filled.Delete,
                        strings.actionDelete,
                        tint = MaterialTheme.colorScheme.error
                    ) {
                        onDeleteMessage(target.id)
                        selectedMessage = null
                    }
                }
            }
        }
    }

    // Chat Info Sheet (with Pin, Mute, Archive, Media, Starred, Block, Report, Rename/Leave/Delete Group)
    if (showInfoSheet) {
        val starredList = remember(successMessages, currentUserId) {
            successMessages.orEmpty().filter { !it.deleted && it.isStarredBy(currentUserId) }
        }
        val mediaList = remember(successMessages) {
            successMessages.orEmpty().filter { it.hasImage() }
        }
        ModalBottomSheet(
            onDismissRequest = { showInfoSheet = false },
            sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 24.dp)
                    .padding(bottom = 28.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                KathaAvatar(
                    name = chatTitle,
                    photoUrl = chatPhoto,
                    size = 76.dp,
                    isGroup = chat.isGroupChat(),
                    isSelf = chat.isSelfChat(),
                    online = peerOnline
                )
                Spacer(Modifier.height(12.dp))
                Text(text = chatTitle, style = MaterialTheme.typography.titleLarge)
                if (!peerUser?.username.isNullOrBlank() && !chat.isGroupChat() && !chat.isSelfChat()) {
                    Text(
                        text = "@${peerUser?.username}",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Text(
                    text = subtitleText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Spacer(Modifier.height(14.dp))

                // Quick Chat Toggle Row
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    TextButton(onClick = { onTogglePin(); showInfoSheet = false }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.PushPin, contentDescription = null)
                            Text(if (isPinned) strings.actionUnpin else strings.actionPin, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    TextButton(onClick = { onToggleMute(); showInfoSheet = false }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.NotificationsOff, contentDescription = null)
                            Text(if (isMuted) strings.actionUnmute else strings.actionMute, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                    TextButton(onClick = { onToggleArchive(); showInfoSheet = false }) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                            Icon(Icons.Filled.Archive, contentDescription = null)
                            Text(if (isArchived) strings.actionUnarchive else strings.actionArchive, style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp))

                ActionSheetItem(Icons.Filled.Star, "${strings.starredMessagesTitle} (${starredList.size})") {
                    showInfoSheet = false
                    showStarredDialog = true
                }
                ActionSheetItem(Icons.Filled.PhotoLibrary, "${strings.mediaTabLabel} (${mediaList.size})") {
                    showInfoSheet = false
                    showMediaDialog = true
                }

                if (chat.isGroupChat()) {
                    if (chat.createdBy == currentUserId) {
                        ActionSheetItem(Icons.Filled.Edit, strings.renameGroupTitle) {
                            showInfoSheet = false
                            renameText = chat.title
                            showRenameDialog = true
                        }
                    }
                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = strings.membersCount(chat.memberUids.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(Modifier.height(6.dp))
                    chat.memberUids.forEach { uid ->
                        val memberName = if (uid == currentUserId) {
                            "${chat.memberNames[uid] ?: strings.youLabel} (${strings.youLabel})"
                        } else {
                            chat.memberNames[uid] ?: directoryById[uid]?.displayName ?: "User"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 5.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KathaAvatar(
                                name = memberName,
                                photoUrl = chat.memberPhotos[uid].orEmpty(),
                                size = 36.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(text = memberName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    if (chat.createdBy != currentUserId) {
                        ActionSheetItem(
                            Icons.AutoMirrored.Filled.ExitToApp,
                            strings.leaveGroupButton,
                            tint = MaterialTheme.colorScheme.error
                        ) {
                            showInfoSheet = false
                            onLeaveGroup()
                        }
                    }
                }

                if (!chat.isSelfChat() && !chat.isGroupChat() && peerUid != null) {
                    ActionSheetItem(
                        Icons.Filled.Block,
                        if (isPeerBlocked) strings.unblockUserButton else strings.blockUserButton,
                        tint = if (isPeerBlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.error
                    ) {
                        showInfoSheet = false
                        onToggleBlockPeer(peerUid)
                    }
                }

                if (!chat.isSelfChat() && !chat.isGroupChat() && peerUser != null && onReportUser != null) {
                    ActionSheetItem(
                        Icons.Filled.Report,
                        strings.reportUserButton,
                        tint = MaterialTheme.colorScheme.error
                    ) {
                        showInfoSheet = false
                        reportReason = ""
                        showReportDialog = true
                    }
                }

                if ((chat.isGroupChat() || chat.isSelfChat()) && chat.createdBy == currentUserId) {
                    ActionSheetItem(
                        Icons.Filled.Delete,
                        strings.deleteGroupButton,
                        tint = MaterialTheme.colorScheme.error
                    ) {
                        showInfoSheet = false
                        confirmDeleteChat = true
                    }
                }
            }
        }
    }

    if (showPollDialog) {
        CreatePollDialog(
            onDismiss = { showPollDialog = false },
            onCreate = { q, opts ->
                showPollDialog = false
                onSendPoll(q, opts)
            }
        )
    }

    forwardingMessage?.let { msgToFwd ->
        ForwardMessageDialog(
            chats = allChats,
            currentUserId = currentUserId,
            onDismiss = { forwardingMessage = null },
            onSelectChat = { targetChat ->
                forwardingMessage = null
                onForwardMessage(targetChat, msgToFwd)
            }
        )
    }

    infoMessage?.let { target ->
        MessageInfoDialog(
            message = target,
            chat = chat,
            currentUserId = currentUserId,
            onDismiss = { infoMessage = null }
        )
    }

    if (showStarredDialog) {
        StarredMessagesDialog(
            starred = successMessages.orEmpty().filter { !it.deleted && it.isStarredBy(currentUserId) },
            onDismiss = { showStarredDialog = false },
            onUnstar = onToggleStar
        )
    }

    if (showMediaDialog) {
        ChatMediaGalleryDialog(
            photoMessages = successMessages.orEmpty().filter { it.hasImage() },
            onDismiss = { showMediaDialog = false },
            onOpenPhoto = { dataUri ->
                showMediaDialog = false
                fullscreenImageData = dataUri
            }
        )
    }

    if (showRenameDialog) {
        AlertDialog(
            onDismissRequest = { showRenameDialog = false },
            title = { Text(strings.renameGroupTitle) },
            text = {
                OutlinedTextField(
                    value = renameText,
                    onValueChange = { if (it.length <= 60) renameText = it },
                    label = { Text(strings.groupNameHint) },
                    singleLine = true,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            },
            confirmButton = {
                Button(
                    onClick = {
                        showRenameDialog = false
                        onRenameGroup(renameText.trim())
                    },
                    enabled = renameText.isNotBlank()
                ) {
                    Text(strings.saveButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showRenameDialog = false }) { Text(strings.cancelButton) }
            }
        )
    }

    if (showReportDialog && peerUser != null && onReportUser != null) {
        AlertDialog(
            onDismissRequest = { showReportDialog = false },
            title = { Text(strings.reportDialogTitle) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(
                        text = if (peerUser.username.isNotBlank()) "${peerUser.displayName} (@${peerUser.username})" else peerUser.displayName,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    OutlinedTextField(
                        value = reportReason,
                        onValueChange = { if (it.length <= 400) reportReason = it },
                        label = { Text(strings.reportReasonHint) },
                        maxLines = 4,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("report_reason_input")
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        showReportDialog = false
                        onReportUser(peerUser, reportReason, successMessages.orEmpty())
                    },
                    enabled = reportReason.isNotBlank(),
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                    modifier = Modifier.testTag("report_submit_button")
                ) {
                    Text(strings.sendReportButton)
                }
            },
            dismissButton = {
                TextButton(onClick = { showReportDialog = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }

    if (confirmDeleteChat) {
        AlertDialog(
            onDismissRequest = { confirmDeleteChat = false },
            title = { Text(strings.deleteGroupButton) },
            text = { Text(chatTitle) },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmDeleteChat = false
                        onDeleteChat()
                    },
                    colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(strings.actionDelete)
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDeleteChat = false }) {
                    Text(strings.cancelButton)
                }
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MessageBubble(
    message: Message,
    isMine: Boolean,
    isSelfChat: Boolean,
    currentUserId: String,
    showSenderLabel: Boolean,
    isPlayingVoice: Boolean,
    onToggleVoicePlay: () -> Unit,
    onVotePoll: (Int) -> Unit,
    onPhotoClick: (String) -> Unit,
    onLongClick: () -> Unit
) {
    val strings = LocalKathaStrings.current
    val kathaColors = LocalKathaColors.current

    val bubbleColor = if (isMine) kathaColors.outgoingBubble else kathaColors.incomingBubble
    val textColor = if (isMine) kathaColors.onOutgoingBubble else kathaColors.onIncomingBubble
    val bubbleShape = RoundedCornerShape(
        topStart = 18.dp,
        topEnd = 18.dp,
        bottomStart = if (isMine) 18.dp else 4.dp,
        bottomEnd = if (isMine) 4.dp else 18.dp
    )

    val reactionCounts = remember(message.reactions) {
        message.reactions.values.groupingBy { it }.eachCount()
    }
    val photoBitmap = remember(message.imageData, message.deleted) {
        if (!message.deleted && message.imageData.isNotBlank()) {
            MediaHelper.decodeDataUriToBitmap(message.imageData)
        } else null
    }
    val isStarred = message.isStarredBy(currentUserId)

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 1.dp),
        horizontalAlignment = if (isMine) Alignment.End else Alignment.Start
    ) {
        Surface(
            shape = bubbleShape,
            color = bubbleColor,
            shadowElevation = 1.dp,
            modifier = Modifier
                .widthIn(min = 96.dp, max = 310.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (photoBitmap != null) onPhotoClick(message.imageData)
                    },
                    onLongClick = onLongClick
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
                if (message.forwarded && !message.deleted) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Forward,
                            contentDescription = null,
                            tint = kathaColors.metaText,
                            modifier = Modifier.size(13.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text(
                            text = strings.forwardedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = kathaColors.metaText
                        )
                    }
                    Spacer(Modifier.height(2.dp))
                }

                if (showSenderLabel) {
                    Text(
                        text = message.senderName,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.primary
                    )
                    Spacer(Modifier.height(2.dp))
                }

                if (message.replyToText.isNotBlank() && !message.deleted) {
                    Surface(
                        shape = RoundedCornerShape(8.dp),
                        color = kathaColors.quoteBackground,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 5.dp)
                    ) {
                        Row(modifier = Modifier.padding(6.dp)) {
                            Box(
                                modifier = Modifier
                                    .width(3.dp)
                                    .height(28.dp)
                                    .clip(RoundedCornerShape(2.dp))
                                    .background(kathaColors.replyStripe)
                            )
                            Spacer(Modifier.width(8.dp))
                            Column {
                                Text(
                                    text = message.replyToSender,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = kathaColors.replyStripe,
                                    fontWeight = FontWeight.Bold
                                )
                                Text(
                                    text = message.replyToText,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = textColor.copy(alpha = 0.8f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                when {
                    message.deleted -> {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = Icons.Filled.Block,
                                contentDescription = null,
                                tint = kathaColors.metaText,
                                modifier = Modifier.size(14.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = strings.messageDeleted,
                                style = MaterialTheme.typography.bodyMedium,
                                fontStyle = FontStyle.Italic,
                                color = kathaColors.metaText
                            )
                        }
                    }
                    message.isPoll() -> {
                        PollBubbleContent(
                            message = message,
                            currentUserId = currentUserId,
                            textColor = textColor,
                            onVote = onVotePoll
                        )
                    }
                    message.hasAudio() -> {
                        VoiceNoteBubbleContent(
                            message = message,
                            textColor = textColor,
                            isPlaying = isPlayingVoice,
                            onTogglePlay = onToggleVoicePlay
                        )
                    }
                    else -> {
                        if (photoBitmap != null) {
                            Image(
                                bitmap = photoBitmap.asImageBitmap(),
                                contentDescription = strings.photoLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 120.dp, max = 240.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onPhotoClick(message.imageData) }
                            )
                            if (message.text.isNotBlank()) {
                                Spacer(Modifier.height(6.dp))
                            }
                        }
                        if (message.text.isNotBlank()) {
                            Text(
                                text = message.text,
                                style = MaterialTheme.typography.bodyLarge,
                                color = textColor
                            )
                        }
                    }
                }

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    if (isStarred && !message.deleted) {
                        Icon(
                            imageVector = Icons.Filled.Star,
                            contentDescription = strings.actionStar,
                            tint = kathaColors.metaText,
                            modifier = Modifier.size(12.dp)
                        )
                    }
                    if (message.edited && !message.deleted) {
                        Text(
                            text = strings.editedLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontStyle = FontStyle.Italic,
                            color = kathaColors.metaText
                        )
                    }
                    Text(
                        text = TimeFormatter.formatClock(message.createdAt),
                        style = MaterialTheme.typography.labelSmall,
                        color = kathaColors.metaText
                    )
                    if (isMine && !message.deleted) {
                        MessageStatusTick(
                            isSeen = isSelfChat || message.isSeenByOthers(currentUserId),
                            isDelivered = message.createdAt != null
                        )
                    }
                }
            }
        }

        if (reactionCounts.isNotEmpty()) {
            Row(
                modifier = Modifier.padding(top = 2.dp, start = 6.dp, end = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                reactionCounts.forEach { (emoji, count) ->
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = MaterialTheme.colorScheme.surface,
                        shadowElevation = 1.dp
                    ) {
                        Text(
                            text = if (count > 1) "$emoji $count" else emoji,
                            style = MaterialTheme.typography.labelSmall,
                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun ActionSheetItem(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    tint: Color = MaterialTheme.colorScheme.onSurface,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .clickable(onClick = onClick)
            .padding(vertical = 12.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
