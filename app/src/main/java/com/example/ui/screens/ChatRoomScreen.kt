package com.example.ui.screens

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
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Report
import androidx.compose.material.icons.filled.SentimentSatisfiedAlt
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
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import coil.compose.AsyncImage
import com.example.R
import com.example.core.LocalKathaStrings
import com.example.core.MediaHelper
import com.example.core.TimeFormatter
import com.example.core.UiState
import com.example.data.Chat
import com.example.data.DirectoryUser
import com.example.data.Message
import com.example.ui.components.KathaAvatar
import com.example.ui.components.MessageStatusTick
import com.example.ui.components.TypingDots
import com.example.ui.theme.LocalKathaColors
import kotlinx.coroutines.launch

private val QuickReactions = listOf("❤️", "👍", "😂", "😮", "😢", "🙏")
private val QuickEmojiTray = listOf("😊", "😂", "❤️", "👍", "🙏", "🔥", "🎉", "👋", "😍", "🥳", "✨", "☕", "🌺", "💪")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ChatRoomScreen(
    chat: Chat,
    currentUserId: String,
    directoryUsers: List<DirectoryUser>,
    messagesState: UiState<List<Message>>,
    composerText: String,
    pendingImageData: String,
    replyTarget: Message?,
    editingMessage: Message?,
    isSending: Boolean,
    showBackButton: Boolean,
    onBack: () -> Unit,
    onComposerChange: (String) -> Unit,
    onPickImageData: (String) -> Unit,
    onClearPendingImage: () -> Unit,
    onSend: () -> Unit,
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
    LaunchedEffect(chat.id, successMessages?.size) {
        if (!successMessages.isNullOrEmpty()) {
            onMarkRead(successMessages)
            listState.animateScrollToItem(successMessages.lastIndex)
        }
    }

    val wallpaperPreview = if (LocalInspectionMode.current) {
        painterResource(R.drawable.img_chat_pattern)
    } else null

    val canSend = (composerText.isNotBlank() || pendingImageData.isNotBlank()) && !isSending && !isCompressingPhoto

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
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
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
                    val messages = messagesState.data
                    if (messages.isEmpty()) {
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
                                        text = strings.noMessagesYet,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(Modifier.height(4.dp))
                                    Text(
                                        text = strings.noMessagesHint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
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
                            items(messages.size, key = { messages[it].id }) { index ->
                                val msg = messages[index]
                                val prevMsg = messages.getOrNull(index - 1)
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
        AnimatedVisibility(visible = showEmojiTray) {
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
        AnimatedVisibility(visible = pendingImageData.isNotBlank()) {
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
        AnimatedVisibility(visible = replyTarget != null || editingMessage != null) {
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
                                if (m.text.isNotBlank()) m.text else strings.photoPreviewLabel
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

        // Composer Row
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
                if (target.text.isNotBlank()) {
                    ActionSheetItem(Icons.Filled.ContentCopy, strings.actionCopy) {
                        clipboard.setText(AnnotatedString(target.text))
                        onShowToast(strings.copiedToast)
                        selectedMessage = null
                    }
                }
                if (isMine) {
                    if (target.text.isNotBlank()) {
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

    // Chat Info Sheet (with Report User button for 1-on-1 chats)
    if (showInfoSheet) {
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
                Spacer(Modifier.height(18.dp))
                if (chat.isGroupChat()) {
                    Text(
                        text = strings.membersCount(chat.memberUids.size),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.align(Alignment.Start)
                    )
                    Spacer(Modifier.height(8.dp))
                    chat.memberUids.forEach { uid ->
                        val memberName = if (uid == currentUserId) {
                            "${chat.memberNames[uid] ?: strings.youLabel} (${strings.youLabel})"
                        } else {
                            chat.memberNames[uid] ?: directoryById[uid]?.displayName ?: "User"
                        }
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            KathaAvatar(
                                name = memberName,
                                photoUrl = chat.memberPhotos[uid].orEmpty(),
                                size = 38.dp
                            )
                            Spacer(Modifier.width(12.dp))
                            Text(text = memberName, style = MaterialTheme.typography.bodyLarge)
                        }
                    }
                    Spacer(Modifier.height(12.dp))
                }
                if (!chat.isSelfChat() && !chat.isGroupChat() && peerUser != null && onReportUser != null) {
                    TextButton(
                        onClick = {
                            showInfoSheet = false
                            reportReason = ""
                            showReportDialog = true
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                        modifier = Modifier.testTag("chat_report_user_button")
                    ) {
                        Icon(Icons.Filled.Report, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.reportUserButton)
                    }
                }
                if ((chat.isGroupChat() || chat.isSelfChat()) && chat.createdBy == currentUserId) {
                    TextButton(
                        onClick = {
                            showInfoSheet = false
                            confirmDeleteChat = true
                        },
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error)
                    ) {
                        Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(strings.deleteGroupButton)
                    }
                }
            }
        }
    }

    // Report User Dialog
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
                .widthIn(min = 76.dp, max = 310.dp)
                .clip(bubbleShape)
                .combinedClickable(
                    onClick = {
                        if (photoBitmap != null) onPhotoClick(message.imageData)
                    },
                    onLongClick = onLongClick
                )
        ) {
            Column(modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp)) {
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

                if (message.deleted) {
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
                } else {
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

                Spacer(Modifier.height(2.dp))
                Row(
                    modifier = Modifier.align(Alignment.End),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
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
            .clickable(onClick = onClick)
            .padding(vertical = 14.dp, horizontal = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Spacer(Modifier.width(16.dp))
        Text(text = label, style = MaterialTheme.typography.bodyLarge, color = tint)
    }
}
