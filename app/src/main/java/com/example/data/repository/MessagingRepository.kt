package com.example.data.repository

import com.example.data.firebase.OperationType
import com.example.data.firebase.extractFirestoreError
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.ConversationStatus
import com.example.data.model.MessageType
import com.example.data.model.NotificationType
import com.example.data.model.Profession
import com.google.firebase.Firebase
import com.google.firebase.Timestamp
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class MessagingRepository(
    private val db: FirebaseFirestore,
    private val userRepo: UserProfileDataSource,
    private val auth: FirebaseAuth = Firebase.auth,
) : MessagingDataSource {
    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun buildConversationId(uidA: String, uidB: String): String =
        listOf(uidA, uidB).sorted().joinToString("_")

    override fun observeConversations(profession: Profession, userId: String): Flow<List<Conversation>> {
        val path = "professions/${profession.name}/conversations"
        return db.collection("professions").document(profession.name)
            .collection("conversations")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.lastMessageAt ?: it.updatedAt ?: Timestamp(0, 0) }
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override fun observeMessages(profession: Profession, convId: String, userId: String): Flow<List<ChatMessage>> {
        val path = "professions/${profession.name}/conversations/$convId/messages"
        return db.collection("professions").document(profession.name)
            .collection("conversations").document(convId)
            .collection("messages")
            .whereArrayContains("participantIds", userId)
            .snapshots()
            .map { snapshot ->
                snapshot.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(
                        compareBy(
                            { it.createdAt?.seconds ?: Long.MAX_VALUE },
                            { it.createdAt?.nanoseconds ?: 0 },
                        ),
                    )
            }
            .catch { error ->
                val fsError = error.extractFirestoreError()
                if (fsError == null && error is CancellationException) throw error
                if (auth.currentUser?.uid == userId) {
                    handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                }
                throw error
            }
    }

    override suspend fun startMessageRequest(
        profession: Profession,
        senderName: String,
        receiverId: String,
        receiverName: String,
        openingMessage: String,
        messageType: MessageType,
        attachmentName: String,
    ): Result<String> {
        var path = "professions/${profession.name}/conversations"
        return try {
            val uid = requireUserId()
            require(receiverId.isNotBlank() && receiverId != uid) { "Invalid message recipient." }
            val cleanText = openingMessage.trim()
            require(cleanText.length in 1..1000) { "Message must be between 1 and 1000 characters." }

            val convId = buildConversationId(uid, receiverId)
            val convRef = db.collection("professions").document(profession.name)
                .collection("conversations").document(convId)
            path = convRef.path
            val existing = convRef.get().await()
            val participants = listOf(uid, receiverId).sorted()

            if (!existing.exists()) {
                val msgRef = convRef.collection("messages").document()
                val batch = db.batch()
                batch.set(
                    convRef,
                    mapOf(
                        "participantIds" to participants,
                        "requesterId" to uid,
                        "requesterName" to senderName.trim().take(80).ifEmpty { "Member" },
                        "receiverId" to receiverId,
                        "receiverName" to receiverName.trim().take(80).ifEmpty { "Member" },
                        "profession" to profession.name,
                        "status" to ConversationStatus.REQUESTED.name,
                        "starredBy" to emptyList<String>(),
                        "lastMessage" to cleanText.take(500),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
                val msgPayload = mutableMapOf<String, Any>(
                    "senderId" to uid,
                    "senderName" to senderName.trim().take(80).ifEmpty { "Member" },
                    "participantIds" to participants,
                    "profession" to profession.name,
                    "messageType" to messageType.name,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
                if (attachmentName.isNotBlank()) {
                    msgPayload["attachmentName"] = attachmentName.trim().take(120)
                }
                batch.set(msgRef, msgPayload)
                batch.commit().await()

                userRepo.sendNotification(
                    recipientId = receiverId,
                    actorName = senderName,
                    profession = profession,
                    type = NotificationType.MESSAGE_REQUEST,
                    message = "$senderName sent you a message request.",
                    targetId = convId,
                )
            } else {
                val existingStatus = ConversationStatus.fromRaw(existing.getString("status"))
                if (existingStatus == ConversationStatus.DECLINED) {
                    return Result.failure(IllegalStateException("This message request was declined."))
                }
                sendMessage(
                    profession = profession,
                    convId = convId,
                    participantIds = participants,
                    senderName = senderName,
                    text = cleanText,
                    messageType = messageType,
                    attachmentName = attachmentName,
                ).getOrThrow()
            }
            Result.success(convId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun sendMessage(
        profession: Profession,
        convId: String,
        participantIds: List<String>,
        senderName: String,
        text: String,
        messageType: MessageType,
        attachmentName: String,
    ): Result<Unit> {
        val path = "professions/${profession.name}/conversations/$convId/messages"
        return try {
            val uid = requireUserId()
            val cleanText = text.trim()
            require(cleanText.length in 1..1000) { "Message must be between 1 and 1000 characters." }

            val convRef = db.collection("professions").document(profession.name)
                .collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()

            val msgPayload = mutableMapOf<String, Any>(
                "senderId" to uid,
                "senderName" to senderName.trim().take(80).ifEmpty { "Member" },
                "participantIds" to participantIds,
                "profession" to profession.name,
                "messageType" to messageType.name,
                "text" to cleanText,
                "createdAt" to FieldValue.serverTimestamp(),
            )
            if (attachmentName.isNotBlank()) {
                msgPayload["attachmentName"] = attachmentName.trim().take(120)
            }

            val preview = when (messageType) {
                MessageType.PHOTO -> "Photo: ${attachmentName.ifBlank { cleanText }}"
                MessageType.DOCUMENT -> "Doc: ${attachmentName.ifBlank { cleanText }}"
                MessageType.TEXT -> cleanText
            }.take(500)

            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(
                convRef,
                mapOf(
                    "lastMessage" to preview,
                    "lastMessageAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ),
            )
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun respondToRequest(
        profession: Profession,
        convId: String,
        accept: Boolean,
    ): Result<Unit> {
        val path = "professions/${profession.name}/conversations/$convId"
        return try {
            requireUserId()
            val status = if (accept) ConversationStatus.ACCEPTED else ConversationStatus.DECLINED
            db.collection("professions").document(profession.name)
                .collection("conversations").document(convId)
                .update(
                    mapOf(
                        "status" to status.name,
                        "updatedAt" to FieldValue.serverTimestamp(),
                        "lastMessageAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleStar(
        profession: Profession,
        conversation: Conversation,
    ): Result<Unit> {
        val path = "professions/${profession.name}/conversations/${conversation.id}"
        return try {
            val uid = requireUserId()
            val updatedStars = if (uid in conversation.starredBy) {
                conversation.starredBy.filterNot { it == uid }
            } else {
                (conversation.starredBy + uid).distinct().take(2)
            }
            db.collection("professions").document(profession.name)
                .collection("conversations").document(conversation.id)
                .update(
                    mapOf(
                        "starredBy" to updatedStars,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
