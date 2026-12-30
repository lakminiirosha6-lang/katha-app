package com.example.ui.components

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Poll
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.core.LocalKathaStrings
import com.example.core.MediaHelper
import com.example.core.TimeFormatter
import com.example.core.VoiceNotePlayer
import com.example.data.Chat
import com.example.data.Message

@Composable
fun VoiceNoteBubbleContent(
    message: Message,
    textColor: Color,
    isPlaying: Boolean,
    onTogglePlay: () -> Unit
) {
    val strings = LocalKathaStrings.current
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Surface(
            onClick = onTogglePlay,
            shape = CircleShape,
            color = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(48.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = if (isPlaying) Icons.Filled.Stop else Icons.Filled.PlayArrow,
                    contentDescription = strings.voiceMessageLabel,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp)
                )
            }
        }
        Spacer(Modifier.width(10.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(
                    imageVector = Icons.Filled.GraphicEq,
                    contentDescription = null,
                    tint = textColor.copy(alpha = 0.78f),
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(6.dp))
                Text(
                    text = strings.voiceMessageLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = textColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = VoiceNotePlayer.formatDuration(message.audioDurationSec),
                style = MaterialTheme.typography.labelSmall,
                color = textColor.copy(alpha = 0.7f)
            )
        }
    }
}

@Composable
fun PollBubbleContent(
    message: Message,
    currentUserId: String,
    textColor: Color,
    onVote: (Int) -> Unit
) {
    val strings = LocalKathaStrings.current
    val totalVotes = message.pollVotes.size
    val myVote = message.pollVotes[currentUserId]

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(
                imageVector = Icons.Filled.Poll,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(6.dp))
            Text(
                text = message.pollQuestion,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Bold,
                color = textColor
            )
        }
        message.pollOptions.forEachIndexed { idx, option ->
            val count = message.pollVotes.values.count { it == idx }
            val fraction = if (totalVotes > 0) count.toFloat() / totalVotes.toFloat() else 0f
            val animatedFraction by animateFloatAsState(targetValue = fraction, label = "pollBar")
            val isMineSelected = myVote == idx

            Surface(
                onClick = { onVote(idx) },
                shape = RoundedCornerShape(10.dp),
                color = MaterialTheme.colorScheme.surface.copy(alpha = if (isMineSelected) 0.92f else 0.55f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Box(modifier = Modifier.fillMaxWidth()) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(animatedFraction.coerceIn(0f, 1f))
                            .height(48.dp)
                            .background(MaterialTheme.colorScheme.primary.copy(alpha = 0.22f))
                    )
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        if (isMineSelected) {
                            Icon(
                                imageVector = Icons.Filled.CheckCircle,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(
                            text = option,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = if (isMineSelected) FontWeight.Bold else FontWeight.Normal,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            text = count.toString(),
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }
        }
        Text(
            text = strings.pollVotesLabel(totalVotes),
            style = MaterialTheme.typography.labelSmall,
            color = textColor.copy(alpha = 0.72f)
        )
    }
}

@Composable
fun CreatePollDialog(
    onDismiss: () -> Unit,
    onCreate: (question: String, options: List<String>) -> Unit
) {
    val strings = LocalKathaStrings.current
    var question by remember { mutableStateOf("") }
    val options = remember { mutableStateListOf("", "") }
    val cleanOptions = options.map { it.trim() }.filter { it.isNotEmpty() }.distinct()
    val canSubmit = question.isNotBlank() && cleanOptions.size >= 2

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.createPollTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = question,
                    onValueChange = { if (it.length <= 200) question = it },
                    label = { Text(strings.pollQuestionHint) },
                    singleLine = false,
                    maxLines = 2,
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("poll_question_input")
                )
                options.forEachIndexed { idx, value ->
                    OutlinedTextField(
                        value = value,
                        onValueChange = { if (it.length <= 80) options[idx] = it },
                        label = { Text(strings.pollOptionHint(idx + 1)) },
                        singleLine = true,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    )
                }
                if (options.size < 6) {
                    TextButton(onClick = { options.add("") }) {
                        Icon(Icons.Filled.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(4.dp))
                        Text(strings.addOptionButton)
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onCreate(question.trim(), cleanOptions) },
                enabled = canSubmit,
                modifier = Modifier.testTag("poll_send_button")
            ) {
                Text(strings.sendPollButton)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        }
    )
}

@Composable
fun ForwardMessageDialog(
    chats: List<Chat>,
    currentUserId: String,
    onDismiss: () -> Unit,
    onSelectChat: (Chat) -> Unit
) {
    val strings = LocalKathaStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.forwardToTitle) },
        text = {
            LazyColumn(modifier = Modifier.heightIn(max = 320.dp)) {
                items(chats, key = { it.id }) { target ->
                    val title = target.displayTitle(currentUserId, strings.savedMessagesTitle, strings.groupChatLabel)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { onSelectChat(target) }
                            .padding(vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        KathaAvatar(
                            name = title,
                            photoUrl = target.displayPhoto(currentUserId),
                            size = 40.dp,
                            isGroup = target.isGroupChat(),
                            isSelf = target.isSelfChat()
                        )
                        Spacer(Modifier.width(12.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.bodyLarge,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(strings.cancelButton)
            }
        }
    )
}

@Composable
fun MessageInfoDialog(
    message: Message,
    chat: Chat,
    currentUserId: String,
    onDismiss: () -> Unit
) {
    val strings = LocalKathaStrings.current
    val othersWhoRead = message.seenBy.filter { it != currentUserId && it != message.senderId }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.actionMessageInfo) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = message.text.ifBlank {
                        when {
                            message.hasAudio() -> "🎤 ${strings.voiceMessageLabel}"
                            message.isPoll() -> "📊 ${message.pollQuestion}"
                            message.hasImage() -> strings.photoPreviewLabel
                            else -> ""
                        }
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis
                )
                HorizontalDivider()
                Text(
                    text = "${strings.sentAtLabel}: ${TimeFormatter.formatClock(message.createdAt)}",
                    style = MaterialTheme.typography.labelLarge
                )
                Text(
                    text = strings.seenByLabel,
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary
                )
                if (othersWhoRead.isEmpty()) {
                    Text(
                        text = strings.notSeenYetLabel,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    othersWhoRead.forEach { uid ->
                        Text(
                            text = "• ${chat.memberNames[uid] ?: uid}",
                            style = MaterialTheme.typography.bodyMedium
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelButton) }
        }
    )
}

@Composable
fun StarredMessagesDialog(
    starred: List<Message>,
    onDismiss: () -> Unit,
    onUnstar: (Message) -> Unit
) {
    val strings = LocalKathaStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(strings.starredMessagesTitle) },
        text = {
            if (starred.isEmpty()) {
                Text(strings.noStarredMessages, style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier.heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(starred, key = { it.id }) { msg ->
                        Surface(
                            shape = RoundedCornerShape(12.dp),
                            color = MaterialTheme.colorScheme.surfaceContainerHigh,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(10.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = msg.senderName,
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        fontWeight = FontWeight.Bold
                                    )
                                    Text(
                                        text = msg.text.ifBlank {
                                            when {
                                                msg.isPoll() -> "📊 ${msg.pollQuestion}"
                                                msg.hasAudio() -> "🎤 ${strings.voiceMessageLabel}"
                                                msg.hasImage() -> strings.photoPreviewLabel
                                                else -> ""
                                            }
                                        },
                                        style = MaterialTheme.typography.bodySmall,
                                        maxLines = 2,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                IconButton(onClick = { onUnstar(msg) }) {
                                    Icon(
                                        imageVector = Icons.Filled.Star,
                                        contentDescription = strings.actionUnstar,
                                        tint = MaterialTheme.colorScheme.primary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelButton) }
        }
    )
}

@Composable
fun ChatMediaGalleryDialog(
    photoMessages: List<Message>,
    onDismiss: () -> Unit,
    onOpenPhoto: (String) -> Unit
) {
    val strings = LocalKathaStrings.current
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("${strings.mediaTabLabel} (${photoMessages.size})") },
        text = {
            if (photoMessages.isEmpty()) {
                Text(strings.noMessagesYet, style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyVerticalGrid(
                    columns = GridCells.Fixed(3),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                    modifier = Modifier.heightIn(max = 320.dp)
                ) {
                    items(photoMessages, key = { it.id }) { msg ->
                        val bmp = remember(msg.imageData) { MediaHelper.decodeDataUriToBitmap(msg.imageData) }
                        if (bmp != null) {
                            Image(
                                bitmap = bmp.asImageBitmap(),
                                contentDescription = strings.photoLabel,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .aspectRatio(1f)
                                    .clip(RoundedCornerShape(8.dp))
                                    .clickable { onOpenPhoto(msg.imageData) }
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(strings.cancelButton) }
        }
    )
}
