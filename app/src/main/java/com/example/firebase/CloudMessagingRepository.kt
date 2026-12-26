package com.example.firebase

import android.content.Context
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

sealed class CloudUiState<out T> {
    data object Loading : CloudUiState<Nothing>()
    data class Success<T>(val data: T) : CloudUiState<T>()
    data class Error(val message: String) : CloudUiState<Nothing>()
}

@Keep
@IgnoreExtraProperties
data class CloudUserProfile(
    val userId: String = "",
    val displayName: String = "",
    val personalId: String = "",
    val bio: String = "",
    val email: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class DirectoryEntry(
    val userId: String = "",
    val personalId: String = "",
    val displayName: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudConversation(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val title: String = "",
    val createdByUid: String = "",
    val creatorName: String = "",
    val memberUids: List<String> = emptyList(),
    val lastMessagePreview: String = "",
    val lastMessageSenderUid: String = "",
    @ServerTimestamp val lastMessageAt: Timestamp? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun displayTitleFor(currentUserId: String): String {
        return if (createdByUid == currentUserId || creatorName.isBlank()) {
            title.ifBlank { "Cloud Chat" }
        } else {
            creatorName
        }
    }
}

@Keep
@IgnoreExtraProperties
data class CloudMessage(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val senderUid: String = "",
    val senderName: String = "",
    val text: String = "",
    val memberUids: List<String> = emptyList(),
    val mediaType: String = "TEXT",
    val readByUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CloudCall(
    @com.google.firebase.firestore.DocumentId val id: String = "",
    val callerUid: String = "",
    val callerName: String = "",
    val calleeUid: String = "",
    val calleeName: String = "",
    val conversationId: String = "",
    val callType: String = "VIDEO",
    val status: String = "RINGING",
    val memberUids: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

class CloudMessagingRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before using cloud messaging.")

    private fun sanitizeId(raw: String): String =
        raw.trim().uppercase().replace(Regex("[^A-Z0-9_\\-]"), "")

    suspend fun syncUserProfileAndDirectory(
        displayName: String,
        personalId: String,
        bio: String = "",
        email: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val safeName = displayName.trim().ifBlank { "Member" }.take(60)
        val safePersonalId = sanitizeId(personalId).take(40)
        val safeBio = bio.trim().take(200)
        val safeEmail = email?.trim()?.take(160)?.takeIf { it.isNotEmpty() }
        if (safePersonalId.length < 3) {
            return Result.failure(IllegalArgumentException("Personal ID must be at least 3 characters"))
        }

        val userPath = "users/$uid"
        val dirPath = "directory/$safePersonalId"
        return try {
            val userRef = db.collection("users").document(uid)
            val existingUser = userRef.get().await()
            if (!existingUser.exists()) {
                val createPayload = mapOf(
                    "userId" to uid,
                    "displayName" to safeName,
                    "personalId" to safePersonalId,
                    "bio" to safeBio,
                    "email" to safeEmail,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.set(createPayload).await()
            } else {
                val updatePayload = mapOf(
                    "displayName" to safeName,
                    "personalId" to safePersonalId,
                    "bio" to safeBio,
                    "email" to safeEmail,
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                userRef.update(updatePayload).await()
            }

            val dirRef = db.collection("directory").document(safePersonalId)
            val existingDir = dirRef.get().await()
            if (!existingDir.exists()) {
                dirRef.set(
                    mapOf(
                        "userId" to uid,
                        "personalId" to safePersonalId,
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else if (existingDir.getString("userId") == uid) {
                dirRef.update(
                    mapOf(
                        "displayName" to safeName,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "$userPath / $dirPath")
            Result.failure(e)
        }
    }

    suspend fun findUserByPersonalId(rawCode: String): Result<DirectoryEntry?> {
        val code = sanitizeId(rawCode)
        if (code.length < 3 || code.length > 40) {
            return Result.failure(IllegalArgumentException("Enter a valid Personal ID (3-40 letters/digits)"))
        }
        val path = "directory/$code"
        return try {
            requireUserId()
            val snap = db.collection("directory").document(code).get().await()
            if (!snap.exists()) {
                Result.success(null)
            } else {
                Result.success(
                    snap.toObject(DirectoryEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    fun observeConversations(userId: String): Flow<List<CloudConversation>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudConversation::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending {
                        it.lastMessageAt?.toDate()?.time ?: it.updatedAt?.toDate()?.time ?: 0L
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeMessages(conversationId: String, userId: String): Flow<List<CloudMessage>> = flow {
        if (conversationId.isBlank() || userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "conversations/$conversationId/messages"
        emitAll(
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudMessage::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedBy {
                        it.createdAt?.toDate()?.time ?: Long.MAX_VALUE
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeUserCalls(userId: String): Flow<List<CloudCall>> = flow {
        if (userId.isBlank()) {
            emit(emptyList())
            return@flow
        }
        val path = "calls"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", userId)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        CloudCall::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    ).sortedByDescending {
                        it.updatedAt?.toDate()?.time ?: it.createdAt?.toDate()?.time ?: 0L
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val loggable = firestoreError ?: (error as? Exception)
                    if (loggable != null && auth.currentUser?.uid == userId) {
                        handleFirestoreError(loggable, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun createOrOpenDirectCloudChat(
        targetEntry: DirectoryEntry,
        myDisplayName: String
    ): Result<String> {
        val path = "conversations"
        return try {
            val uid = requireUserId()
            val members = listOf(uid, targetEntry.userId).distinct().sorted().take(20)
            val convId = "c_" + members.joinToString("_").take(96)
            val docRef = db.collection("conversations").document(convId)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val safeMyName = myDisplayName.trim().ifBlank { "Member" }.take(60)
                val title = if (targetEntry.userId == uid) {
                    "$safeMyName (Saved Notes)"
                } else {
                    targetEntry.displayName.ifBlank { targetEntry.personalId }.take(80)
                }
                val payload = mapOf(
                    "title" to title,
                    "createdByUid" to uid,
                    "creatorName" to safeMyName,
                    "memberUids" to members,
                    "lastMessagePreview" to "Cloud chat started",
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun sendCloudMessage(
        conversationId: String,
        memberUids: List<String>,
        senderName: String,
        text: String,
        mediaType: String = "TEXT"
    ): Result<Unit> {
        val trimmed = text.trim()
        if (trimmed.isEmpty() || trimmed.length > 2000) {
            return Result.failure(IllegalArgumentException("Message must be 1-2000 characters"))
        }
        val safeMedia = if (mediaType in setOf("TEXT", "IMAGE", "VOICE", "CALL_VIDEO", "CALL_VOICE")) {
            mediaType
        } else {
            "TEXT"
        }
        val messageId = "m_" + UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            // Always resolve full participant list from conversation doc if cache hasn't delivered it yet
            val resolvedMembers = if (memberUids.distinct().size >= 2) {
                (memberUids + uid).distinct().take(20)
            } else {
                val convSnap = db.collection("conversations").document(conversationId).get().await()
                val stored = (convSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                (stored + memberUids + uid).distinct().take(20)
            }
            val msgRef = db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
            val payload = mapOf(
                "senderUid" to uid,
                "senderName" to senderName.trim().ifBlank { "Member" }.take(60),
                "text" to trimmed,
                "memberUids" to resolvedMembers,
                "mediaType" to safeMedia,
                "readByUids" to listOf(uid),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            msgRef.set(payload).await()
            db.collection("conversations").document(conversationId).update(
                mapOf(
                    "lastMessagePreview" to trimmed.take(200),
                    "lastMessageSenderUid" to uid,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun createCloudCall(
        conversationId: String,
        memberUids: List<String>,
        callerName: String,
        calleeName: String,
        callType: String
    ): Result<CloudCall> {
        val safeType = if (callType == "VIDEO") "VIDEO" else "VOICE"
        val callId = "call_" + UUID.randomUUID().toString().replace("-", "").take(20)
        val path = "calls/$callId"
        return try {
            val uid = requireUserId()
            val resolvedMembers = if (memberUids.distinct().size >= 2) {
                memberUids.distinct()
            } else {
                val convSnap = db.collection("conversations").document(conversationId).get().await()
                (convSnap.get("memberUids") as? List<*>)
                    ?.filterIsInstance<String>()
                    .orEmpty()
                    .distinct()
            }
            val calleeUid = resolvedMembers.firstOrNull { it != uid }
                ?: return Result.failure(IllegalStateException("Add a friend's Personal ID to place a live call."))

            val safeCaller = callerName.trim().ifBlank { "Member" }.take(60)
            val safeCallee = calleeName.trim().ifBlank { "Friend" }.take(60)
            val sortedMembers = listOf(uid, calleeUid).sorted()
            val payload = mapOf(
                "callerUid" to uid,
                "callerName" to safeCaller,
                "calleeUid" to calleeUid,
                "calleeName" to safeCallee,
                "conversationId" to conversationId,
                "callType" to safeType,
                "status" to "RINGING",
                "memberUids" to sortedMembers,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("calls").document(callId).set(payload).await()
            val callLabel = if (safeType == "VIDEO") "Video" else "Voice"
            runCatching {
                sendCloudMessage(
                    conversationId = conversationId,
                    memberUids = sortedMembers,
                    senderName = safeCaller,
                    text = "$callLabel call started",
                    mediaType = if (safeType == "VIDEO") "CALL_VIDEO" else "CALL_VOICE"
                )
            }
            Result.success(
                CloudCall(
                    id = callId,
                    callerUid = uid,
                    callerName = safeCaller,
                    calleeUid = calleeUid,
                    calleeName = safeCallee,
                    conversationId = conversationId,
                    callType = safeType,
                    status = "RINGING",
                    memberUids = sortedMembers
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCloudCallStatus(callId: String, status: String): Result<Unit> {
        if (status !in setOf("ACCEPTED", "DECLINED", "ENDED")) {
            return Result.failure(IllegalArgumentException("Invalid call status"))
        }
        val path = "calls/$callId"
        return try {
            requireUserId()
            db.collection("calls").document(callId).update(
                mapOf(
                    "status" to status,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markMessageRead(
        conversationId: String,
        messageId: String,
        existingReadBy: List<String>
    ): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            val uid = requireUserId()
            if (uid in existingReadBy) return Result.success(Unit)
            val updated = (existingReadBy + uid).distinct().take(20)
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .update(
                    mapOf(
                        "readByUids" to updated,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCloudMessage(conversationId: String, messageId: String): Result<Unit> {
        val path = "conversations/$conversationId/messages/$messageId"
        return try {
            requireUserId()
            db.collection("conversations")
                .document(conversationId)
                .collection("messages")
                .document(messageId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
