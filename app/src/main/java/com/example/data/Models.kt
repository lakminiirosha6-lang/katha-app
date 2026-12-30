package com.example.data

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class UserPrivateProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val username: String = "",
    val phoneNumber: String = "",
    val photoUrl: String = "",
    val about: String = "",
    val language: String = "si",
    val onboardingCompleted: Boolean = false,
    val readReceiptsEnabled: Boolean = true,
    val pinnedChatIds: List<String> = emptyList(),
    val mutedChatIds: List<String> = emptyList(),
    val archivedChatIds: List<String> = emptyList(),
    val blockedUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val username: String = "",
    val photoUrl: String = "",
    val about: String = "",
    val online: Boolean = false,
    val banned: Boolean = false,
    @ServerTimestamp val lastSeen: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ChatInvite(
    @DocumentId val id: String = "",
    val fromUid: String = "",
    val fromName: String = "",
    val fromUsername: String = "",
    val fromPhotoUrl: String = "",
    val toUid: String = "",
    val toName: String = "",
    val toUsername: String = "",
    val toPhotoUrl: String = "",
    val memberUids: List<String> = emptyList(),
    val source: String = "username",
    val status: String = "pending",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isPending(): Boolean = status == "pending"
    fun isAccepted(): Boolean = status == "accepted"
    fun isDeclined(): Boolean = status == "declined"
}

@Keep
@IgnoreExtraProperties
data class Chat(
    @DocumentId val id: String = "",
    val memberUids: List<String> = emptyList(),
    val chatType: String = "direct",
    val title: String = "",
    val inviteId: String = "",
    val createdBy: String = "",
    val memberNames: Map<String, String> = emptyMap(),
    val memberPhotos: Map<String, String> = emptyMap(),
    val lastMessageText: String = "",
    val lastMessageSenderId: String = "",
    val lastMessageAt: Timestamp? = null,
    val lastReadBy: Map<String, Timestamp> = emptyMap(),
    val typingBy: Map<String, Boolean> = emptyMap(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isSelfChat(): Boolean = chatType == "self"
    fun isGroupChat(): Boolean = chatType == "group"

    fun otherMemberUid(currentUid: String): String? =
        memberUids.firstOrNull { it != currentUid }

    fun displayTitle(currentUid: String, savedFallback: String, groupFallback: String): String = when {
        isSelfChat() -> title.ifBlank { savedFallback }
        isGroupChat() -> title.ifBlank { groupFallback }
        else -> {
            val other = otherMemberUid(currentUid)
            if (other != null) memberNames[other].orEmpty().ifBlank { "User" }
            else title.ifBlank { savedFallback }
        }
    }

    fun displayPhoto(currentUid: String): String {
        if (isSelfChat() || isGroupChat()) return ""
        val other = otherMemberUid(currentUid) ?: return ""
        return memberPhotos[other].orEmpty()
    }

    fun hasUnreadFor(currentUid: String): Boolean {
        val lastMsgAt = lastMessageAt ?: return false
        if (lastMessageSenderId.isBlank() || lastMessageSenderId == currentUid) return false
        val readAt = lastReadBy[currentUid] ?: return true
        return lastMsgAt.compareTo(readAt) > 0
    }

    fun otherTypingNames(currentUid: String): List<String> =
        typingBy.entries
            .filter { it.key != currentUid && it.value }
            .map { memberNames[it.key].orEmpty().ifBlank { "..." } }
}

@Keep
@IgnoreExtraProperties
data class Message(
    @DocumentId val id: String = "",
    val chatId: String = "",
    val senderId: String = "",
    val senderName: String = "",
    val text: String = "",
    val imageData: String = "",
    val audioData: String = "",
    val audioDurationSec: Int = 0,
    val pollQuestion: String = "",
    val pollOptions: List<String> = emptyList(),
    val pollVotes: Map<String, Int> = emptyMap(),
    val starredBy: List<String> = emptyList(),
    val forwarded: Boolean = false,
    val messageType: String = "text",
    val memberUids: List<String> = emptyList(),
    val replyToMessageId: String = "",
    val replyToText: String = "",
    val replyToSender: String = "",
    val reactions: Map<String, String> = emptyMap(),
    val seenBy: List<String> = emptyList(),
    val deleted: Boolean = false,
    val edited: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun isSeenByOthers(currentUid: String): Boolean =
        seenBy.any { it != currentUid }

    fun hasImage(): Boolean = imageData.isNotBlank() && !deleted
    fun hasAudio(): Boolean = audioData.isNotBlank() && !deleted
    fun isPoll(): Boolean = messageType == "poll" && pollQuestion.isNotBlank() && !deleted
    fun isStarredBy(uid: String): Boolean = starredBy.contains(uid)
}

@Keep
@IgnoreExtraProperties
data class StatusUpdate(
    @DocumentId val id: String = "",
    val userId: String = "",
    val authorName: String = "",
    val authorPhotoUrl: String = "",
    val text: String = "",
    val backgroundColorHex: String = "#076C5A",
    val viewedBy: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    val expiresAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BannedUser(
    @DocumentId val id: String = "",
    val userId: String = "",
    val username: String = "",
    val reason: String = "",
    val bannedBy: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class UserReport(
    @DocumentId val id: String = "",
    val reporterUid: String = "",
    val reporterName: String = "",
    val reporterUsername: String = "",
    val reportedUserId: String = "",
    val reportedName: String = "",
    val reportedUsername: String = "",
    val reportedAbout: String = "",
    val chatId: String = "",
    val reason: String = "",
    val status: String = "open",
    val chatMessagesSnapshot: List<Map<String, Any>> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AppVersionConfig(
    @DocumentId val id: String = "",
    val latestVersionCode: Int = 1,
    val latestVersionName: String = "1.0",
    val minRequiredVersionCode: Int = 1,
    val updateTitle: String = "",
    val releaseNotes: String = "",
    val downloadUrl: String = "",
    val updatedBy: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

