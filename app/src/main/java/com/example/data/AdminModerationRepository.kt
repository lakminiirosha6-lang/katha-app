package com.example.data

import com.example.core.MediaHelper
import com.example.core.OperationType
import com.example.core.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class AdminModerationRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("Must be signed in with Google.")

    fun isCurrentUserAdmin(): Boolean {
        val user = auth.currentUser ?: return false
        return user.email.equals(MediaHelper.ADMIN_EMAIL, ignoreCase = true) && user.isEmailVerified
    }

    private fun <T> Flow<T>.logModErrors(uid: String, op: OperationType, path: String): Flow<T> =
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

    // --- User Reporting ---

    suspend fun submitReport(
        reporterName: String,
        reporterUsername: String,
        reportedUserId: String,
        reportedName: String,
        reportedUsername: String,
        reportedAbout: String,
        chatId: String,
        reason: String,
        chatMessages: List<Message>
    ): Result<Unit> {
        return try {
            val activeUid = requireUserId()
            val cleanReason = reason.trim().take(500)
            require(cleanReason.isNotEmpty())
            val snapshotList = chatMessages.takeLast(30).map { msg ->
                mapOf(
                    "senderId" to msg.senderId,
                    "senderName" to msg.senderName.take(80),
                    "text" to (if (msg.deleted) "[deleted]" else msg.text.take(300)),
                    "hasImage" to msg.hasImage(),
                    "createdAtMs" to (msg.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                )
            }
            val payload = buildMap<String, Any> {
                put("reporterUid", activeUid)
                put("reporterName", reporterName.ifBlank { "User" }.take(80))
                if (reporterUsername.isNotBlank()) put("reporterUsername", reporterUsername.take(24))
                put("reportedUserId", reportedUserId)
                put("reportedName", reportedName.ifBlank { "User" }.take(80))
                if (reportedUsername.isNotBlank()) put("reportedUsername", reportedUsername.take(24))
                if (reportedAbout.isNotBlank()) put("reportedAbout", reportedAbout.take(200))
                if (chatId.isNotBlank()) put("chatId", chatId.take(128))
                put("reason", cleanReason)
                put("status", "open")
                put("chatMessagesSnapshot", snapshotList)
                put("createdAt", FieldValue.serverTimestamp())
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("reports").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "reports")
            Result.failure(e)
        }
    }

    // --- Admin Only ---

    fun observeAllReports(adminUid: String): Flow<List<UserReport>> = flow {
        requireUserId()
        emitAll(
            db.collection("reports")
                .snapshots()
                .map { snap ->
                    snap.toObjects(UserReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logModErrors(adminUid, OperationType.LIST, "reports")
        )
    }

    fun observeAllBans(adminUid: String): Flow<List<BannedUser>> = flow {
        requireUserId()
        emitAll(
            db.collection("banned")
                .snapshots()
                .map { snap ->
                    snap.toObjects(BannedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                }
                .logModErrors(adminUid, OperationType.LIST, "banned")
        )
    }

    suspend fun banUserByUsername(rawUsername: String, reason: String): Result<String> {
        return try {
            requireUserId()
            val cleanUsername = MediaHelper.normalizeUsername(rawUsername)
            require(MediaHelper.isValidUsername(cleanUsername)) { "INVALID_USERNAME" }
            val usernameSnap = db.collection("usernames").document(cleanUsername).get().await()
            if (!usernameSnap.exists()) {
                return Result.failure(NoSuchElementException("USER_NOT_FOUND"))
            }
            val targetUid = usernameSnap.getString("userId").orEmpty()
            if (targetUid.isBlank()) {
                return Result.failure(NoSuchElementException("USER_NOT_FOUND"))
            }
            val cleanReason = reason.trim().ifBlank { "Violation of rules" }.take(300)
            banUserById(targetUid, cleanUsername, cleanReason).getOrThrow()
            Result.success(cleanUsername)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "banned")
            Result.failure(e)
        }
    }

    suspend fun banUserById(targetUid: String, username: String, reason: String): Result<Unit> {
        return try {
            requireUserId()
            val payload = mapOf(
                "userId" to targetUid,
                "username" to username.ifBlank { targetUid.take(20) }.take(40),
                "reason" to reason.trim().ifBlank { "Violation of rules" }.take(300),
                "bannedBy" to MediaHelper.ADMIN_EMAIL,
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("banned").document(targetUid).set(payload).await()
            val dirRef = db.collection("directory").document(targetUid)
            if (dirRef.get().await().exists()) {
                dirRef.update(
                    mapOf(
                        "banned" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "banned/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun unbanUser(targetUid: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("banned").document(targetUid).delete().await()
            val dirRef = db.collection("directory").document(targetUid)
            if (dirRef.get().await().exists()) {
                dirRef.update(
                    mapOf(
                        "banned" to false,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "banned/$targetUid")
            Result.failure(e)
        }
    }

    suspend fun markReportStatus(reportId: String, status: String): Result<Unit> {
        return try {
            requireUserId()
            require(status in listOf("open", "reviewed", "banned"))
            db.collection("reports").document(reportId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "reports/$reportId")
            Result.failure(e)
        }
    }

    suspend fun loadUserPrivateDetails(userId: String): Result<UserPrivateProfile?> {
        return try {
            requireUserId()
            val snap = db.collection("users").document(userId).get().await()
            Result.success(snap.toObject(UserPrivateProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "users/$userId")
            Result.failure(e)
        }
    }

    suspend fun loadAllMessagesSentByUser(userId: String): Result<List<Message>> {
        return try {
            requireUserId()
            val snap = db.collectionGroup("messages")
                .whereEqualTo("senderId", userId)
                .get()
                .await()
            val msgs = snap.toObjects(Message::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                .sortedByDescending { it.createdAt ?: Timestamp(0, 0) }
                .take(80)
            Result.success(msgs)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.LIST, "collectionGroup/messages")
            Result.failure(e)
        }
    }

    suspend fun publishAppUpdate(
        latestVersionCode: Int,
        latestVersionName: String,
        minRequiredVersionCode: Int,
        updateTitle: String,
        releaseNotes: String,
        downloadUrl: String
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = latestVersionName.trim().take(32)
            val cleanUrl = downloadUrl.trim().take(500)
            require(latestVersionCode in 1..1_000_000) { "INVALID_VERSION" }
            require(cleanName.isNotEmpty()) { "INVALID_VERSION" }
            require(minRequiredVersionCode in 1..latestVersionCode) { "INVALID_VERSION" }
            if (cleanUrl.isNotEmpty()) {
                val safeScheme = cleanUrl.startsWith("https://", ignoreCase = true) ||
                    cleanUrl.startsWith("http://", ignoreCase = true) ||
                    cleanUrl.startsWith("market://", ignoreCase = true)
                require(safeScheme) { "INVALID_VERSION" }
            }
            val payload = buildMap<String, Any> {
                put("latestVersionCode", latestVersionCode)
                put("latestVersionName", cleanName)
                put("minRequiredVersionCode", minRequiredVersionCode)
                if (updateTitle.isNotBlank()) put("updateTitle", updateTitle.trim().take(100))
                put("releaseNotes", releaseNotes.trim().take(500))
                put("downloadUrl", cleanUrl)
                put("updatedBy", MediaHelper.ADMIN_EMAIL)
                put("updatedAt", FieldValue.serverTimestamp())
            }
            db.collection("app_config").document("version").set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "app_config/version")
            Result.failure(e)
        }
    }
}

