package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatThread
import com.example.data.model.StudyDocument
import com.google.firebase.Firebase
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

class AiStorageRepository(private val db: FirebaseFirestore) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id),
        ),
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before accessing cloud data.")

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    fun observeChats(uid: String): Flow<List<AiChatThread>> = flow {
        val path = "users/$uid/chats"
        emitAll(
            userDoc(uid).collection("chats")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(AiChatThread::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeMessages(uid: String, chatId: String): Flow<List<AiChatMessage>> = flow {
        val path = "users/$uid/chats/$chatId/messages"
        emitAll(
            userDoc(uid).collection("chats").document(chatId).collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(AiChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun createChat(title: String, modelName: String, language: String): Result<String> {
        var path = "users/unknown/chats"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("chats").document()
            path = ref.path
            val payload = mapOf(
                "title" to title.trim().ifBlank { "New Study Chat" }.take(120),
                "modelName" to modelName.take(60),
                "language" to language,
                "lastMessagePreview" to "",
                "messageCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(
        chatId: String,
        role: String,
        text: String,
        modeTag: String,
        updateTitleIfFirst: String? = null,
    ): Result<Unit> {
        var path = "users/unknown/chats/$chatId/messages"
        return try {
            val uid = requireUserId()
            val chatRef = userDoc(uid).collection("chats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            path = msgRef.path
            val cleanText = text.trim().take(24000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
            val msgPayload = mapOf<String, Any?>(
                "role" to role,
                "text" to cleanText,
                "modeTag" to modeTag.trim().take(40).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            val threadUpdates = mutableMapOf<String, Any>(
                "lastMessagePreview" to cleanText.replace("\n", " ").take(180),
                "messageCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (!updateTitleIfFirst.isNullOrBlank()) {
                threadUpdates["title"] = updateTitleIfFirst.trim().take(120)
            }
            val batch = db.batch()
            batch.set(msgRef, msgPayload)
            batch.update(chatRef, threadUpdates)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteChat(chatId: String): Result<Unit> {
        var path = "users/unknown/chats/$chatId"
        return try {
            val uid = requireUserId()
            val chatRef = userDoc(uid).collection("chats").document(chatId)
            path = chatRef.path
            val msgs = chatRef.collection("messages").get().await()
            val batch = db.batch()
            msgs.documents.forEach { batch.delete(it.reference) }
            batch.delete(chatRef)
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDocuments(uid: String): Flow<List<StudyDocument>> = flow {
        val path = "users/$uid/documents"
        emitAll(
            userDoc(uid).collection("documents")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(StudyDocument::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    val toLog = fe ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    suspend fun saveDocument(
        fileName: String,
        mimeType: String,
        extractedText: String,
        summary: String,
        sizeBytes: Long,
    ): Result<String> {
        var path = "users/unknown/documents"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document()
            path = ref.path
            val payload = mapOf(
                "fileName" to fileName.trim().ifBlank { "document.txt" }.take(160),
                "mimeType" to mimeType.trim().ifBlank { "text/plain" }.take(80),
                "extractedText" to extractedText.take(40000),
                "summary" to summary.take(12000),
                "sizeBytes" to sizeBytes.coerceIn(0L, 25000000L),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateDocumentSummary(docId: String, summary: String): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            ref.update(
                mapOf(
                    "summary" to summary.take(12000),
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

    suspend fun deleteDocument(docId: String): Result<Unit> {
        var path = "users/unknown/documents/$docId"
        return try {
            val uid = requireUserId()
            val ref = userDoc(uid).collection("documents").document(docId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }
}
