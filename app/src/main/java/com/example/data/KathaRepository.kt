package com.example.data

import com.example.core.MediaHelper
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.Date

class KathaRepository(
    val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun <T> Flow<T>.logFirestoreErrors(uid: String, op: OperationType, path: String): Flow<T> =
        catch { error ->
            val fsError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fsError == null && error is CancellationException) throw error
            val toLog = fsError ?: (error as? Exception)
            if (toLog != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- Profile, Onboarding & Directory ---

    suspend fun ensureUserProfile(user: FirebaseUser): Result<Unit> {
        val uid = user.uid
        return try {
            val activeUid = requireUserId()
            check(activeUid == uid)

            val safeName = user.displayName?.trim()?.take(80)?.ifBlank { null }
                ?: user.email?.substringBefore("@")?.take(80)?.ifBlank { null }
                ?: "Katha User"
            val safePhoto = user.photoUrl?.toString()?.take(500).orEmpty()
            val safeEmail = user.email?.take(254).orEmpty()

            val userRef = db.collection("users").document(uid)
            if (!userRef.get().await().exists()) {
                val payload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("language", "si")
                    put("about", "Hey there! I am using Katha.")
                    put("onboardingCompleted", false)
                    if (safeEmail.isNotBlank()) put("email", safeEmail)
                    if (safePhoto.isNotBlank()) put("photoUrl", safePhoto)
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                userRef.set(payload).await()
            }

            val dirRef = db.collection("directory").document(uid)
            if (!dirRef.get().await().exists()) {
                val dirPayload = buildMap<String, Any> {
                    put("userId", uid)
                    put("displayName", safeName)
                    put("about", "Hey there! I am using Katha.")
                    if (safePhoto.isNotBlank()) put("photoUrl", safePhoto)
                    put("online", true)
                    put("banned", false)
                    put("lastSeen", FieldValue.serverTimestamp())
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                dirRef.set(dirPayload).await()
            } else {
                dirRef.update(
                    mapOf(
                        "online" to true,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun completeOnboarding(
        displayName: String,
        rawUsername: String,
        rawPhone: String,
        fallbackPhoto: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val activeUid = requireUserId()
            val cleanName = displayName.trim().take(80).ifBlank { "Katha User" }
            val username = MediaHelper.normalizeUsername(rawUsername)
            require(MediaHelper.isValidUsername(username)) { "INVALID_USERNAME" }
            val normalizedPhone = MediaHelper.normalizePhoneDigits(rawPhone)
            require(MediaHelper.isValidPhone(rawPhone)) { "INVALID_PHONE" }
            val phoneHash = MediaHelper.sha256Hex(normalizedPhone)

            // Reserve unique username
            val usernameRef = db.collection("usernames").document(username)
            val existingUserSnap = usernameRef.get().await()
            if (existingUserSnap.exists() && existingUserSnap.getString("userId") != activeUid) {
                return Result.failure(IllegalStateException("USERNAME_TAKEN"))
            }
            if (!existingUserSnap.exists()) {
                usernameRef.set(
                    mapOf(
                        "userId" to activeUid,
                        "username" to username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            // Upsert SHA-256 phone lookup index (no raw phone exposed publicly)
            val phoneRef = db.collection("phone_index").document(phoneHash)
            val existingPhone = phoneRef.get().await()
            if (!existingPhone.exists()) {
                phoneRef.set(
                    mapOf(
                        "userId" to activeUid,
                        "displayName" to cleanName,
                        "username" to username,
                        "createdAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (existingPhone.getString("userId") == activeUid) {
                phoneRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "username" to username
                    )
                ).await()
            }

            // Update private profile & public directory
            val userUpdates = mapOf(
                "displayName" to cleanName,
                "username" to username,
                "phoneNumber" to normalizedPhone,
                "onboardingCompleted" to true,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("users").document(activeUid).update(userUpdates).await()

            val dirUpdates = buildMap<String, Any> {
                put("displayName", cleanName)
                put("username", username)
                if (fallbackPhoto.isNotBlank()) put("photoUrl", fallbackPhoto.take(500))
                put("online", true)
                put("lastSeen", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("directory").document(activeUid).update(dirUpdates).await()

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "onboarding/$uid")
            Result.failure(e)
        }
    }

    fun observeMyBan(uid: String): Flow<BannedUser?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        emitAll(
            db.collection("banned").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(BannedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.GET, "banned/$uid")
        )
    }

    suspend fun setPresence(online: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.success(Unit)
        return try {
            val docRef = db.collection("directory").document(uid)
            if (docRef.get().await().exists()) {
                docRef.update(
                    mapOf(
                        "online" to online,
                        "lastSeen" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "directory/$uid")
            Result.failure(e)
        }
    }

    fun observeMyProfile(uid: String): Flow<UserPrivateProfile?> = flow {
        val activeUid = requireUserId()
        check(activeUid == uid)
        emitAll(
            db.collection("users").document(uid)
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(uid, OperationType.GET, "users/$uid")
        )
    }

    fun observeDirectory(currentUid: String): Flow<List<DirectoryUser>> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("directory")
                .limit(50)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectoryUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.username.ifBlank { it.displayName }.lowercase() }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "directory")
        )
    }

    suspend fun updateProfile(displayName: String, about: String, language: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val activeUid = requireUserId()
            val cleanName = displayName.trim().take(80)
            require(cleanName.isNotEmpty())
            val cleanAbout = about.trim().take(200)
            val cleanLang = if (language == "en") "en" else "si"
            db.collection("users").document(activeUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "language" to cleanLang,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            db.collection("directory").document(activeUid).update(
                mapOf(
                    "displayName" to cleanName,
                    "about" to cleanAbout,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateLanguage(language: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val activeUid = requireUserId()
            val cleanLang = if (language == "en") "en" else "si"
            db.collection("users").document(activeUid).update(
                mapOf("language" to cleanLang, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setReadReceiptsEnabled(enabled: Boolean): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val activeUid = requireUserId()
            db.collection("users").document(activeUid).update(
                mapOf("readReceiptsEnabled" to enabled, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun toggleUserListField(field: String, targetId: String, currentList: List<String>, maxItems: Int = 100): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val activeUid = requireUserId()
            require(field in setOf("pinnedChatIds", "mutedChatIds", "archivedChatIds", "blockedUids"))
            val updated = if (currentList.contains(targetId)) {
                currentList - targetId
            } else {
                (currentList + targetId).distinct().take(maxItems)
            }
            db.collection("users").document(activeUid).update(
                mapOf(field to updated, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    // --- Invites & Phone Contact Lookup ---

    fun observeInvites(currentUid: String): Flow<List<ChatInvite>> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("invites")
                .whereArrayContains("memberUids", currentUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(ChatInvite::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "invites")
        )
    }

    suspend fun sendInvite(
        myName: String,
        myUsername: String,
        myPhoto: String,
        peer: DirectoryUser,
        source: String = "username"
    ): Result<String> {
        return try {
            val activeUid = requireUserId()
            require(peer.userId != activeUid)
            val ordered = listOf(activeUid, peer.userId).sorted()
            val inviteId = "inv_${ordered[0]}_${ordered[1]}"
            val docRef = db.collection("invites").document(inviteId)
            val existing = try {
                docRef.get().await()
            } catch (_: FirebaseFirestoreException) {
                null
            }
            if (existing != null && existing.exists()) {
                val status = existing.getString("status").orEmpty()
                if (status == "accepted") {
                    return ensureDirectChatFromInvite(inviteId, myName, myPhoto, peer)
                }
                if (status == "declined" && existing.getString("fromUid") == activeUid) {
                    docRef.update(
                        mapOf(
                            "status" to "pending",
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
                return Result.success(inviteId)
            }
            val payload = buildMap<String, Any> {
                put("fromUid", activeUid)
                put("fromName", myName.ifBlank { "User" }.take(80))
                if (myUsername.isNotBlank()) put("fromUsername", myUsername.take(24))
                if (myPhoto.isNotBlank()) put("fromPhotoUrl", myPhoto.take(500))
                put("toUid", peer.userId)
                put("toName", peer.displayName.ifBlank { "User" }.take(80))
                if (peer.username.isNotBlank()) put("toUsername", peer.username.take(24))
                if (peer.photoUrl.isNotBlank()) put("toPhotoUrl", peer.photoUrl.take(500))
                put("memberUids", ordered)
                put("source", if (source == "phone") "phone" else "username")
                put("status", "pending")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(inviteId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "invites")
            Result.failure(e)
        }
    }

    suspend fun saveContactAndInviteByPhone(
        rawPhone: String,
        myName: String,
        myUsername: String,
        myPhoto: String
    ): Result<DirectoryUser> {
        return try {
            val activeUid = requireUserId()
            if (!MediaHelper.isValidPhone(rawPhone)) {
                return Result.failure(IllegalArgumentException("INVALID_PHONE"))
            }
            val hash = MediaHelper.phoneHash(rawPhone)
            val snap = db.collection("phone_index").document(hash).get().await()
            if (!snap.exists()) {
                return Result.failure(NoSuchElementException("PHONE_NOT_FOUND"))
            }
            val peerUid = snap.getString("userId").orEmpty()
            if (peerUid.isBlank() || peerUid == activeUid) {
                return Result.failure(IllegalArgumentException("PHONE_NOT_FOUND"))
            }
            val dirSnap = db.collection("directory").document(peerUid).get().await()
            val peer = dirSnap.toObject(DirectoryUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: DirectoryUser(
                    id = peerUid,
                    userId = peerUid,
                    displayName = snap.getString("displayName").orEmpty().ifBlank { "User" },
                    username = snap.getString("username").orEmpty()
                )
            sendInvite(myName, myUsername, myPhoto, peer, source = "phone").getOrThrow()
            Result.success(peer)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "phone_index")
            Result.failure(e)
        }
    }

    suspend fun respondToInvite(
        invite: ChatInvite,
        accept: Boolean,
        myName: String,
        myPhoto: String
    ): Result<String?> {
        return try {
            val activeUid = requireUserId()
            val newStatus = if (accept) "accepted" else "declined"
            db.collection("invites").document(invite.id).update(
                mapOf(
                    "status" to newStatus,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (!accept) return Result.success(null)
            val peerUid = invite.memberUids.firstOrNull { it != activeUid } ?: return Result.success(null)
            val peer = DirectoryUser(
                id = peerUid,
                userId = peerUid,
                displayName = if (invite.fromUid == peerUid) invite.fromName else invite.toName,
                username = if (invite.fromUid == peerUid) invite.fromUsername else invite.toUsername,
                photoUrl = if (invite.fromUid == peerUid) invite.fromPhotoUrl else invite.toPhotoUrl
            )
            val chatId = ensureDirectChatFromInvite(invite.id, myName, myPhoto, peer).getOrThrow()
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "invites/${invite.id}")
            Result.failure(e)
        }
    }

    suspend fun ensureDirectChatFromInvite(
        inviteId: String,
        myName: String,
        myPhoto: String,
        peer: DirectoryUser
    ): Result<String> {
        return try {
            val activeUid = requireUserId()
            val ordered = listOf(activeUid, peer.userId).sorted()
            val chatId = "direct_${ordered[0]}_${ordered[1]}"
            val docRef = db.collection("chats").document(chatId)
            val existing = try {
                docRef.get().await()
            } catch (_: FirebaseFirestoreException) {
                null
            }
            if (existing == null || !existing.exists()) {
                val names = mapOf(
                    activeUid to myName.ifBlank { "User" }.take(80),
                    peer.userId to peer.displayName.ifBlank { "User" }.take(80)
                )
                val photos = buildMap<String, String> {
                    if (myPhoto.isNotBlank()) put(activeUid, myPhoto.take(500))
                    if (peer.photoUrl.isNotBlank()) put(peer.userId, peer.photoUrl.take(500))
                }
                val payload = buildMap<String, Any> {
                    put("memberUids", ordered)
                    put("chatType", "direct")
                    put("inviteId", inviteId)
                    put("createdBy", activeUid)
                    put("memberNames", names)
                    if (photos.isNotEmpty()) put("memberPhotos", photos)
                    put("lastMessageText", "")
                    put("lastMessageSenderId", "")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success(chatId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/direct")
            Result.failure(e)
        }
    }

    // --- Chats ---

    fun observeChats(currentUid: String): Flow<List<Chat>> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("chats")
                .whereArrayContains("memberUids", currentUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Chat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: it.createdAt ?: Timestamp(0, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "chats")
        )
    }

    suspend fun getOrCreateSelfChat(myName: String, myPhoto: String, title: String): Result<String> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val chatId = "self_$uid"
        return try {
            val activeUid = requireUserId()
            val docRef = db.collection("chats").document("self_$activeUid")
            if (!docRef.get().await().exists()) {
                val payload = buildMap<String, Any> {
                    put("memberUids", listOf(activeUid))
                    put("chatType", "self")
                    put("title", title.trim().take(60))
                    put("createdBy", activeUid)
                    put("memberNames", mapOf(activeUid to myName.take(80)))
                    if (myPhoto.isNotBlank()) put("memberPhotos", mapOf(activeUid to myPhoto.take(500)))
                    put("lastMessageText", "")
                    put("lastMessageSenderId", "")
                    put("createdAt", FieldValue.serverTimestamp())
                    put("updatedAt", FieldValue.serverTimestamp())
                }
                docRef.set(payload).await()
            }
            Result.success("self_$activeUid")
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun createGroupChat(
        title: String,
        myName: String,
        myPhoto: String,
        selectedMembers: List<DirectoryUser>
    ): Result<String> {
        return try {
            val activeUid = requireUserId()
            val cleanTitle = title.trim().take(60)
            require(cleanTitle.isNotEmpty())
            val uniquePeers = selectedMembers.filter { it.userId != activeUid }.distinctBy { it.userId }.take(19)
            val memberUids = (listOf(activeUid) + uniquePeers.map { it.userId }).distinct()
            val names = buildMap<String, String> {
                put(activeUid, myName.ifBlank { "User" }.take(80))
                uniquePeers.forEach { put(it.userId, it.displayName.ifBlank { "User" }.take(80)) }
            }
            val photos = buildMap<String, String> {
                if (myPhoto.isNotBlank()) put(activeUid, myPhoto.take(500))
                uniquePeers.forEach { if (it.photoUrl.isNotBlank()) put(it.userId, it.photoUrl.take(500)) }
            }
            val docRef = db.collection("chats").document("group_${db.collection("chats").document().id}")
            val payload = buildMap<String, Any> {
                put("memberUids", memberUids)
                put("chatType", "group")
                put("title", cleanTitle)
                put("createdBy", activeUid)
                put("memberNames", names)
                if (photos.isNotEmpty()) put("memberPhotos", photos)
                put("lastMessageText", "")
                put("lastMessageSenderId", "")
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/group")
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun renameGroupChat(chatId: String, newTitle: String): Result<Unit> {
        return try {
            requireUserId()
            val clean = newTitle.trim().take(60)
            require(clean.isNotEmpty())
            db.collection("chats").document(chatId).update(
                mapOf("title" to clean, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    suspend fun leaveGroupChat(chat: Chat): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val remaining = chat.memberUids.filter { it != activeUid }
            db.collection("chats").document(chat.id).update(
                mapOf("memberUids" to remaining, "updatedAt" to FieldValue.serverTimestamp())
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    // --- Messages (Text & Photo) ---

    fun observeMessages(chatId: String, currentUid: String): Flow<List<Message>> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("chats").document(chatId)
                .collection("messages")
                .whereArrayContains("memberUids", currentUid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt ?: Timestamp(Long.MAX_VALUE / 2, 0) }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "chats/$chatId/messages")
        )
    }

    suspend fun sendMessage(
        chat: Chat,
        senderName: String,
        text: String,
        replyTo: Message? = null,
        imageData: String = ""
    ): Result<Unit> {
        val chatPath = "chats/${chat.id}"
        return try {
            val activeUid = requireUserId()
            val cleanText = text.trim()
            val hasImg = imageData.isNotBlank()
            require((cleanText.isNotEmpty() || hasImg) && cleanText.length <= 2000)
            require(imageData.length <= 400_000)
            val msgRef = db.collection("chats").document(chat.id)
                .collection("messages").document()

            val payload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderId", activeUid)
                put("senderName", senderName.ifBlank { "User" }.take(80))
                put("text", cleanText)
                if (hasImg) {
                    put("imageData", imageData)
                    put("messageType", "image")
                } else {
                    put("messageType", "text")
                }
                put("memberUids", chat.memberUids)
                if (replyTo != null && replyTo.id.isNotBlank()) {
                    put("replyToMessageId", replyTo.id.take(128))
                    put("replyToText", replyTo.text.ifBlank { "Photo" }.take(160))
                    put("replyToSender", replyTo.senderName.ifBlank { "User" }.take(80))
                }
                put("seenBy", listOf(activeUid))
                put("deleted", false)
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(payload).await()

            val preview = if (hasImg && cleanText.isBlank()) "📷 Photo" else cleanText.take(200)
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderId" to activeUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastReadBy.$activeUid" to FieldValue.serverTimestamp(),
                    "typingBy.$activeUid" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "$chatPath/messages")
            Result.failure(e)
        }
    }

    suspend fun editMessage(chatId: String, messageId: String, newText: String): Result<Unit> {
        return try {
            requireUserId()
            val cleanText = newText.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 2000)
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to cleanText,
                        "edited" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun softDeleteMessage(chatId: String, messageId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("chats").document(chatId)
                .collection("messages").document(messageId)
                .update(
                    mapOf(
                        "text" to "",
                        "imageData" to "",
                        "deleted" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/$messageId")
            Result.failure(e)
        }
    }

    suspend fun toggleReaction(chatId: String, message: Message, emoji: String): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val updated = message.reactions.toMutableMap()
            if (updated[activeUid] == emoji) updated.remove(activeUid) else updated[activeUid] = emoji
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "reactions" to updated.takeIf { it.size <= 20 }.orEmpty(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun sendVoiceMessage(
        chat: Chat,
        senderName: String,
        audioDataUri: String,
        durationSec: Int,
        replyTo: Message? = null
    ): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            require(audioDataUri.isNotBlank() && audioDataUri.length <= 400_000)
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            val payload = buildMap<String, Any> {
                put("chatId", chat.id)
                put("senderId", activeUid)
                put("senderName", senderName.ifBlank { "User" }.take(80))
                put("text", "")
                put("audioData", audioDataUri)
                put("audioDurationSec", durationSec.coerceIn(1, 120))
                put("messageType", "audio")
                put("memberUids", chat.memberUids)
                if (replyTo != null && replyTo.id.isNotBlank()) {
                    put("replyToMessageId", replyTo.id.take(128))
                    put("replyToText", replyTo.text.ifBlank { if (replyTo.hasAudio()) "Voice" else "Photo" }.take(160))
                    put("replyToSender", replyTo.senderName.ifBlank { "User" }.take(80))
                }
                put("seenBy", listOf(activeUid))
                put("deleted", false)
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(payload).await()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to "🎤 Voice (${durationSec}s)",
                    "lastMessageSenderId" to activeUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastReadBy.$activeUid" to FieldValue.serverTimestamp(),
                    "typingBy.$activeUid" to false,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/${chat.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun sendPollMessage(
        chat: Chat,
        senderName: String,
        question: String,
        options: List<String>
    ): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val cleanQ = question.trim().take(200)
            val cleanOpts = options.map { it.trim().take(80) }.filter { it.isNotEmpty() }.distinct().take(6)
            require(cleanQ.isNotEmpty() && cleanOpts.size >= 2)
            val msgRef = db.collection("chats").document(chat.id).collection("messages").document()
            val payload = mapOf<String, Any>(
                "chatId" to chat.id,
                "senderId" to activeUid,
                "senderName" to senderName.ifBlank { "User" }.take(80),
                "text" to cleanQ,
                "pollQuestion" to cleanQ,
                "pollOptions" to cleanOpts,
                "pollVotes" to emptyMap<String, Int>(),
                "messageType" to "poll",
                "memberUids" to chat.memberUids,
                "seenBy" to listOf(activeUid),
                "deleted" to false,
                "edited" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastMessageText" to "📊 $cleanQ".take(200),
                    "lastMessageSenderId" to activeUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastReadBy.$activeUid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/${chat.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun votePoll(chatId: String, message: Message, optionIndex: Int): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val updated = message.pollVotes.toMutableMap()
            if (updated[activeUid] == optionIndex) updated.remove(activeUid) else updated[activeUid] = optionIndex
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "pollVotes" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun toggleStarMessage(chatId: String, message: Message): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val updated = if (message.starredBy.contains(activeUid)) {
                message.starredBy - activeUid
            } else {
                (message.starredBy + activeUid).distinct().take(50)
            }
            db.collection("chats").document(chatId)
                .collection("messages").document(message.id)
                .update(
                    mapOf(
                        "starredBy" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId/messages/${message.id}")
            Result.failure(e)
        }
    }

    suspend fun forwardMessage(
        targetChat: Chat,
        senderName: String,
        original: Message
    ): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val msgRef = db.collection("chats").document(targetChat.id).collection("messages").document()
            val payload = buildMap<String, Any> {
                put("chatId", targetChat.id)
                put("senderId", activeUid)
                put("senderName", senderName.ifBlank { "User" }.take(80))
                put("text", original.text.take(2000))
                if (original.imageData.isNotBlank()) put("imageData", original.imageData)
                if (original.audioData.isNotBlank()) {
                    put("audioData", original.audioData)
                    put("audioDurationSec", original.audioDurationSec)
                }
                if (original.isPoll()) {
                    put("pollQuestion", original.pollQuestion)
                    put("pollOptions", original.pollOptions)
                    put("pollVotes", emptyMap<String, Int>())
                }
                put("messageType", original.messageType.ifBlank { "text" })
                put("forwarded", true)
                put("memberUids", targetChat.memberUids)
                put("seenBy", listOf(activeUid))
                put("deleted", false)
                put("edited", false)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            msgRef.set(payload).await()
            val preview = when {
                original.isPoll() -> "📊 ${original.pollQuestion}"
                original.hasAudio() -> "🎤 Voice (${original.audioDurationSec}s)"
                original.hasImage() && original.text.isBlank() -> "📷 Photo"
                else -> original.text
            }.take(200)
            db.collection("chats").document(targetChat.id).update(
                mapOf(
                    "lastMessageText" to preview,
                    "lastMessageSenderId" to activeUid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "lastReadBy.$activeUid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "chats/${targetChat.id}/messages")
            Result.failure(e)
        }
    }

    suspend fun markMessagesAndChatRead(
        chat: Chat,
        unreadMessages: List<Message>,
        sendReadReceipts: Boolean = true
    ): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            db.collection("chats").document(chat.id).update(
                mapOf(
                    "lastReadBy.$activeUid" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            if (sendReadReceipts) {
                unreadMessages.take(15).forEach { msg ->
                    if (!msg.seenBy.contains(activeUid) && msg.id.isNotBlank()) {
                        db.collection("chats").document(chat.id)
                            .collection("messages").document(msg.id)
                            .update(
                                mapOf(
                                    "seenBy" to (msg.seenBy + activeUid).distinct().take(20),
                                    "updatedAt" to FieldValue.serverTimestamp()
                                )
                            ).await()
                    }
                }
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/${chat.id}")
            Result.failure(e)
        }
    }

    suspend fun setTyping(chatId: String, typing: Boolean): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            db.collection("chats").document(chatId).update(
                mapOf(
                    "typingBy.$activeUid" to typing,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "chats/$chatId")
            Result.failure(e)
        }
    }

    // --- Statuses ---

    fun observeStatuses(currentUid: String): Flow<List<StatusUpdate>> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("statuses")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(50)
                .snapshots()
                .map { snap ->
                    val nowMillis = System.currentTimeMillis()
                    snap.toObjects(StatusUpdate::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .filter { (it.expiresAt?.toDate()?.time ?: Long.MAX_VALUE) > nowMillis }
                }
                .logFirestoreErrors(currentUid, OperationType.LIST, "statuses")
        )
    }

    suspend fun postStatus(authorName: String, authorPhotoUrl: String, text: String, bgHex: String): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.isNotEmpty() && cleanText.length <= 400)
            val safeHex = if (Regex("^#[0-9A-Fa-f]{6}$").matches(bgHex)) bgHex else "#076C5A"
            val expiresAt = Timestamp(Date(System.currentTimeMillis() + 24L * 60L * 60L * 1000L))
            val docRef = db.collection("statuses").document()
            val payload = buildMap<String, Any> {
                put("userId", activeUid)
                put("authorName", authorName.ifBlank { "User" }.take(80))
                if (authorPhotoUrl.isNotBlank()) put("authorPhotoUrl", authorPhotoUrl.take(500))
                put("text", cleanText)
                put("backgroundColorHex", safeHex)
                put("viewedBy", listOf(activeUid))
                put("createdAt", FieldValue.serverTimestamp())
                put("expiresAt", expiresAt)
            }
            docRef.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "statuses")
            Result.failure(e)
        }
    }

    suspend fun markStatusViewed(status: StatusUpdate): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            if (status.viewedBy.contains(activeUid) || status.viewedBy.size >= 50) return Result.success(Unit)
            db.collection("statuses").document(status.id).update(
                mapOf("viewedBy" to (status.viewedBy + activeUid).distinct().take(50))
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "statuses/${status.id}")
            Result.failure(e)
        }
    }

    suspend fun deleteStatus(statusId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("statuses").document(statusId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "statuses/$statusId")
            Result.failure(e)
        }
    }

    // --- App Version Config (Real-time update alerts) ---

    fun observeAppVersion(currentUid: String): Flow<AppVersionConfig?> = flow {
        val activeUid = requireUserId()
        check(activeUid == currentUid)
        emitAll(
            db.collection("app_config").document("version")
                .snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(AppVersionConfig::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .logFirestoreErrors(currentUid, OperationType.GET, "app_config/version")
        )
    }
}

