package com.example.data.repository

import android.content.Context
import com.example.R
import com.example.data.firebase.OperationType
import com.example.data.firebase.handleFirestoreError
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyNote
import com.example.data.model.StudyReminder
import com.example.data.model.StudySession
import com.example.data.model.StudyTask
import com.example.data.model.SubjectItem
import com.example.data.model.UserProfile
import com.example.data.model.todayDateKey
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

class StudyRepository(private val db: FirebaseFirestore) {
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

    private fun <T> observeCollection(
        uid: String,
        collectionName: String,
        orderField: String = "createdAt",
        descending: Boolean = true,
        clazz: Class<T>,
    ): Flow<List<T>> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid/$collectionName"
        emitAll(
            userDoc(uid).collection(collectionName)
                .orderBy(orderField, if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreErr == null && error is CancellationException) throw error
                    val toLog = firestoreErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.LIST, path)
                    }
                    throw error
                },
        )
    }

    fun observeProfile(uid: String): Flow<UserProfile?> = flow {
        require(uid.isNotBlank()) { "User ID must not be blank" }
        val path = "users/$uid"
        emitAll(
            userDoc(uid).snapshots()
                .map { snap ->
                    if (!snap.exists()) null
                    else snap.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreErr = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreErr == null && error is CancellationException) throw error
                    val toLog = firestoreErr ?: (error as? Exception)
                    if (toLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(toLog, OperationType.GET, path)
                    }
                    throw error
                },
        )
    }

    suspend fun ensureProfileExists(uid: String, displayName: String, email: String): Result<Unit> {
        val path = "users/$uid"
        return try {
            require(auth.currentUser?.uid == uid) { "Session mismatch" }
            val ref = userDoc(uid)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val safeName = displayName.trim().ifBlank { "Student" }.take(80)
                val safeEmail = email.trim().take(160)
                val payload = mapOf<String, Any?>(
                    "userId" to uid,
                    "displayName" to safeName,
                    "email" to safeEmail.ifBlank { null },
                    "dailyGoalMinutes" to 120,
                    "pomodoroMinutes" to 25,
                    "shortBreakMinutes" to 5,
                    "longBreakMinutes" to 15,
                    "streakCount" to 0,
                    "focusPoints" to 0,
                    "selectedPlan" to "FREE",
                    "preferredModel" to "gemini-4-hydrogen",
                    "preferredLanguage" to "English",
                    "soundEnabled" to true,
                    "notificationsEnabled" to true,
                    "darkThemeMode" to "SYSTEM",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null }
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(updates: Map<String, Any?>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val clean = updates.toMutableMap().apply {
                remove("id")
                remove("userId")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            userDoc(uid).update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeSessions(uid: String): Flow<List<StudySession>> =
        observeCollection(uid, "sessions", "createdAt", true, StudySession::class.java)

    suspend fun recordSession(
        subject: String,
        mode: String,
        durationSeconds: Long,
        lapCount: Int = 0,
        pointsEarned: Int,
        previousStreak: Int,
        lastStudyDate: String,
    ): Result<Unit> {
        var path = "users/unknown/sessions"
        return try {
            val uid = requireUserId()
            val cleanSeconds = durationSeconds.coerceIn(1L, 86400L)
            val cleanPoints = pointsEarned.coerceIn(0, 5000)
            val cleanSubject = subject.trim().ifBlank { "General" }.take(80)
            val today = todayDateKey()
            val docRef = userDoc(uid).collection("sessions").document()
            path = docRef.path
            val payload = mapOf(
                "subject" to cleanSubject,
                "mode" to mode,
                "durationSeconds" to cleanSeconds,
                "completed" to true,
                "lapCount" to lapCount.coerceIn(0, 500),
                "dateKey" to today,
                "pointsEarned" to cleanPoints,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val batch = db.batch()
            batch.set(docRef, payload)
            val isFocusStudy = mode == "POMODORO" || mode == "STOPWATCH"
            if (isFocusStudy) {
                val yesterday = com.example.data.model.dateKeyDaysAgo(1)
                val newStreak = when (lastStudyDate) {
                    today -> previousStreak.coerceAtLeast(1)
                    yesterday -> (previousStreak + 1).coerceAtMost(10000)
                    else -> 1
                }
                batch.update(
                    userDoc(uid),
                    mapOf(
                        "focusPoints" to FieldValue.increment(cleanPoints.toLong()),
                        "streakCount" to newStreak,
                        "lastStudyDate" to today,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    ),
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observeSubjects(uid: String): Flow<List<SubjectItem>> =
        observeCollection(uid, "subjects", "createdAt", false, SubjectItem::class.java)

    suspend fun addSubject(name: String, colorHex: String, weeklyTargetHours: Int, examDate: String): Result<Unit> {
        var path = "users/unknown/subjects"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Subject name is required." }
            val ref = userDoc(uid).collection("subjects").document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "name" to cleanName,
                "colorHex" to colorHex.trim().ifBlank { "#5B21B6" }.take(10),
                "weeklyTargetHours" to weeklyTargetHours.coerceIn(1, 100),
                "examDate" to examDate.trim().take(20).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteSubject(subjectId: String): Result<Unit> =
        deleteDoc("subjects", subjectId)

    fun observeTasks(uid: String): Flow<List<StudyTask>> =
        observeCollection(uid, "tasks", "createdAt", true, StudyTask::class.java)

    suspend fun addTask(
        title: String,
        subject: String,
        chapter: String,
        priority: String,
        scheduledDate: String,
        plannedMinutes: Int,
        dueDate: String,
    ): Result<Unit> {
        var path = "users/unknown/tasks"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Task title is required." }
            val ref = userDoc(uid).collection("tasks").document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "title" to cleanTitle,
                "subject" to subject.trim().ifBlank { "General" }.take(60),
                "chapter" to chapter.trim().take(100).ifBlank { null },
                "priority" to priority,
                "scheduledDate" to scheduledDate.ifBlank { todayDateKey() }.take(16),
                "plannedMinutes" to plannedMinutes.coerceIn(5, 600),
                "completed" to false,
                "dueDate" to dueDate.trim().take(20).ifBlank { null },
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTask(taskId: String, updates: Map<String, Any?>): Result<Unit> =
        updateDoc("tasks", taskId, updates)

    suspend fun deleteTask(taskId: String): Result<Unit> =
        deleteDoc("tasks", taskId)

    fun observeNotes(uid: String): Flow<List<StudyNote>> =
        observeCollection(uid, "notes", "updatedAt", true, StudyNote::class.java)

    suspend fun addNote(title: String, content: String, subject: String, source: String, pinned: Boolean = false): Result<Unit> {
        var path = "users/unknown/notes"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().ifBlank { "Untitled Note" }.take(140)
            val ref = userDoc(uid).collection("notes").document()
            path = ref.path
            val payload = mapOf(
                "title" to cleanTitle,
                "content" to content.take(20000),
                "subject" to subject.trim().ifBlank { "General" }.take(60),
                "source" to source,
                "pinned" to pinned,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateNote(noteId: String, updates: Map<String, Any?>): Result<Unit> =
        updateDoc("notes", noteId, updates)

    suspend fun deleteNote(noteId: String): Result<Unit> =
        deleteDoc("notes", noteId)

    fun observeFlashcards(uid: String): Flow<List<FlashcardItem>> =
        observeCollection(uid, "flashcards", "createdAt", true, FlashcardItem::class.java)

    suspend fun addFlashcard(front: String, back: String, subject: String): Result<Unit> {
        var path = "users/unknown/flashcards"
        return try {
            val uid = requireUserId()
            val cleanFront = front.trim().take(500)
            val cleanBack = back.trim().take(2000)
            require(cleanFront.isNotEmpty() && cleanBack.isNotEmpty()) { "Front and back text are required." }
            val ref = userDoc(uid).collection("flashcards").document()
            path = ref.path
            val payload = mapOf(
                "front" to cleanFront,
                "back" to cleanBack,
                "subject" to subject.trim().ifBlank { "General" }.take(60),
                "mastered" to false,
                "reviewCount" to 0,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateFlashcard(cardId: String, mastered: Boolean, reviewCount: Long): Result<Unit> =
        updateDoc("flashcards", cardId, mapOf("mastered" to mastered, "reviewCount" to reviewCount.coerceIn(0L, 10000L)))

    suspend fun deleteFlashcard(cardId: String): Result<Unit> =
        deleteDoc("flashcards", cardId)

    fun observeReminders(uid: String): Flow<List<StudyReminder>> =
        observeCollection(uid, "reminders", "createdAt", true, StudyReminder::class.java)

    suspend fun addReminder(
        title: String,
        category: String,
        timeLabel: String,
        dateKey: String,
        repeatDaily: Boolean,
    ): Result<Unit> {
        var path = "users/unknown/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Reminder title is required." }
            val ref = userDoc(uid).collection("reminders").document()
            path = ref.path
            val payload = mapOf<String, Any?>(
                "title" to cleanTitle,
                "category" to category,
                "timeLabel" to timeLabel.trim().ifBlank { "08:00" }.take(20),
                "dateKey" to dateKey.trim().take(20).ifBlank { null },
                "repeatDaily" to repeatDaily,
                "enabled" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            ).filterValues { it != null }
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit> =
        updateDoc("reminders", reminderId, mapOf("enabled" to enabled))

    suspend fun deleteReminder(reminderId: String): Result<Unit> =
        deleteDoc("reminders", reminderId)

    private suspend fun updateDoc(collection: String, docId: String, updates: Map<String, Any?>): Result<Unit> {
        var path = "users/unknown/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID required" }
            val ref = userDoc(uid).collection(collection).document(docId)
            path = ref.path
            val clean = updates.toMutableMap().apply {
                remove("id")
                remove("createdAt")
                put("updatedAt", FieldValue.serverTimestamp())
            }.filterValues { it != null }
            ref.update(clean).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteDoc(collection: String, docId: String): Result<Unit> {
        var path = "users/unknown/$collection/$docId"
        return try {
            val uid = requireUserId()
            require(docId.isNotBlank()) { "Document ID required" }
            val ref = userDoc(uid).collection(collection).document(docId)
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
