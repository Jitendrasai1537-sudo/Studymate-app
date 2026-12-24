package com.example.data.repository

import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatThread
import com.example.data.model.FlashcardItem
import com.example.data.model.StudyDocument
import com.example.data.model.StudyNote
import com.example.data.model.StudyReminder
import com.example.data.model.StudySession
import com.example.data.model.StudyTask
import com.example.data.model.SubjectItem
import com.example.data.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface StudyDataSource {
    val isCloudBacked: Boolean
    fun observeProfile(uid: String): Flow<UserProfile?>
    suspend fun ensureProfileExists(uid: String, displayName: String, email: String): Result<Unit>
    suspend fun updateProfile(updates: Map<String, Any?>): Result<Unit>
    fun observeSessions(uid: String): Flow<List<StudySession>>
    suspend fun recordSession(
        subject: String,
        mode: String,
        durationSeconds: Long,
        lapCount: Int = 0,
        pointsEarned: Int,
        previousStreak: Int,
        lastStudyDate: String,
    ): Result<Unit>
    fun observeSubjects(uid: String): Flow<List<SubjectItem>>
    suspend fun addSubject(name: String, colorHex: String, weeklyTargetHours: Int, examDate: String): Result<Unit>
    suspend fun deleteSubject(subjectId: String): Result<Unit>
    fun observeTasks(uid: String): Flow<List<StudyTask>>
    suspend fun addTask(
        title: String,
        subject: String,
        chapter: String,
        priority: String,
        scheduledDate: String,
        plannedMinutes: Int,
        dueDate: String,
    ): Result<Unit>
    suspend fun updateTask(taskId: String, updates: Map<String, Any?>): Result<Unit>
    suspend fun deleteTask(taskId: String): Result<Unit>
    fun observeNotes(uid: String): Flow<List<StudyNote>>
    suspend fun addNote(title: String, content: String, subject: String, source: String, pinned: Boolean = false): Result<Unit>
    suspend fun updateNote(noteId: String, updates: Map<String, Any?>): Result<Unit>
    suspend fun deleteNote(noteId: String): Result<Unit>
    fun observeFlashcards(uid: String): Flow<List<FlashcardItem>>
    suspend fun addFlashcard(front: String, back: String, subject: String): Result<Unit>
    suspend fun updateFlashcard(cardId: String, mastered: Boolean, reviewCount: Long): Result<Unit>
    suspend fun deleteFlashcard(cardId: String): Result<Unit>
    fun observeReminders(uid: String): Flow<List<StudyReminder>>
    suspend fun addReminder(title: String, category: String, timeLabel: String, dateKey: String, repeatDaily: Boolean): Result<Unit>
    suspend fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit>
    suspend fun deleteReminder(reminderId: String): Result<Unit>
}

interface AiChatDataSource {
    fun observeChats(uid: String): Flow<List<AiChatThread>>
    fun observeMessages(uid: String, chatId: String): Flow<List<AiChatMessage>>
    suspend fun createChat(title: String, modelName: String, language: String): Result<String>
    suspend fun appendMessage(
        chatId: String,
        role: String,
        text: String,
        modeTag: String,
        updateTitleIfFirst: String? = null,
    ): Result<Unit>
    suspend fun deleteChat(chatId: String): Result<Unit>
    fun observeDocuments(uid: String): Flow<List<StudyDocument>>
    suspend fun saveDocument(
        fileName: String,
        mimeType: String,
        extractedText: String,
        summary: String,
        sizeBytes: Long,
    ): Result<String>
    suspend fun deleteDocument(docId: String): Result<Unit>
}

class LocalStudyDataSource(private val store: LocalStudyStore) : StudyDataSource {
    override val isCloudBacked: Boolean = false
    override fun observeProfile(uid: String) = store.observeProfile()
    override suspend fun ensureProfileExists(uid: String, displayName: String, email: String) = Result.success(Unit)
    override suspend fun updateProfile(updates: Map<String, Any?>) = store.updateProfile(updates)
    override fun observeSessions(uid: String) = store.observeSessions()
    override suspend fun recordSession(
        subject: String, mode: String, durationSeconds: Long, lapCount: Int,
        pointsEarned: Int, previousStreak: Int, lastStudyDate: String,
    ) = store.recordSession(subject, mode, durationSeconds, lapCount, pointsEarned, previousStreak, lastStudyDate)
    override fun observeSubjects(uid: String) = store.observeSubjects()
    override suspend fun addSubject(name: String, colorHex: String, weeklyTargetHours: Int, examDate: String) =
        store.addSubject(name, colorHex, weeklyTargetHours, examDate)
    override suspend fun deleteSubject(subjectId: String) = store.deleteSubject(subjectId)
    override fun observeTasks(uid: String) = store.observeTasks()
    override suspend fun addTask(
        title: String, subject: String, chapter: String, priority: String,
        scheduledDate: String, plannedMinutes: Int, dueDate: String,
    ) = store.addTask(title, subject, chapter, priority, scheduledDate, plannedMinutes, dueDate)
    override suspend fun updateTask(taskId: String, updates: Map<String, Any?>) = store.updateTask(taskId, updates)
    override suspend fun deleteTask(taskId: String) = store.deleteTask(taskId)
    override fun observeNotes(uid: String) = store.observeNotes()
    override suspend fun addNote(title: String, content: String, subject: String, source: String, pinned: Boolean) =
        store.addNote(title, content, subject, source, pinned)
    override suspend fun updateNote(noteId: String, updates: Map<String, Any?>) = store.updateNote(noteId, updates)
    override suspend fun deleteNote(noteId: String) = store.deleteNote(noteId)
    override fun observeFlashcards(uid: String) = store.observeFlashcards()
    override suspend fun addFlashcard(front: String, back: String, subject: String) = store.addFlashcard(front, back, subject)
    override suspend fun updateFlashcard(cardId: String, mastered: Boolean, reviewCount: Long) =
        store.updateFlashcard(cardId, mastered, reviewCount)
    override suspend fun deleteFlashcard(cardId: String) = store.deleteFlashcard(cardId)
    override fun observeReminders(uid: String) = store.observeReminders()
    override suspend fun addReminder(title: String, category: String, timeLabel: String, dateKey: String, repeatDaily: Boolean) =
        store.addReminder(title, category, timeLabel, dateKey, repeatDaily)
    override suspend fun toggleReminder(reminderId: String, enabled: Boolean) = store.toggleReminder(reminderId, enabled)
    override suspend fun deleteReminder(reminderId: String) = store.deleteReminder(reminderId)
}

class FirestoreStudyDataSource(private val repo: StudyRepository) : StudyDataSource {
    override val isCloudBacked: Boolean = true
    override fun observeProfile(uid: String) = repo.observeProfile(uid)
    override suspend fun ensureProfileExists(uid: String, displayName: String, email: String) =
        repo.ensureProfileExists(uid, displayName, email)
    override suspend fun updateProfile(updates: Map<String, Any?>) = repo.updateProfile(updates)
    override fun observeSessions(uid: String) = repo.observeSessions(uid)
    override suspend fun recordSession(
        subject: String, mode: String, durationSeconds: Long, lapCount: Int,
        pointsEarned: Int, previousStreak: Int, lastStudyDate: String,
    ) = repo.recordSession(subject, mode, durationSeconds, lapCount, pointsEarned, previousStreak, lastStudyDate)
    override fun observeSubjects(uid: String) = repo.observeSubjects(uid)
    override suspend fun addSubject(name: String, colorHex: String, weeklyTargetHours: Int, examDate: String) =
        repo.addSubject(name, colorHex, weeklyTargetHours, examDate)
    override suspend fun deleteSubject(subjectId: String) = repo.deleteSubject(subjectId)
    override fun observeTasks(uid: String) = repo.observeTasks(uid)
    override suspend fun addTask(
        title: String, subject: String, chapter: String, priority: String,
        scheduledDate: String, plannedMinutes: Int, dueDate: String,
    ) = repo.addTask(title, subject, chapter, priority, scheduledDate, plannedMinutes, dueDate)
    override suspend fun updateTask(taskId: String, updates: Map<String, Any?>) = repo.updateTask(taskId, updates)
    override suspend fun deleteTask(taskId: String) = repo.deleteTask(taskId)
    override fun observeNotes(uid: String) = repo.observeNotes(uid)
    override suspend fun addNote(title: String, content: String, subject: String, source: String, pinned: Boolean) =
        repo.addNote(title, content, subject, source, pinned)
    override suspend fun updateNote(noteId: String, updates: Map<String, Any?>) = repo.updateNote(noteId, updates)
    override suspend fun deleteNote(noteId: String) = repo.deleteNote(noteId)
    override fun observeFlashcards(uid: String) = repo.observeFlashcards(uid)
    override suspend fun addFlashcard(front: String, back: String, subject: String) = repo.addFlashcard(front, back, subject)
    override suspend fun updateFlashcard(cardId: String, mastered: Boolean, reviewCount: Long) =
        repo.updateFlashcard(cardId, mastered, reviewCount)
    override suspend fun deleteFlashcard(cardId: String) = repo.deleteFlashcard(cardId)
    override fun observeReminders(uid: String) = repo.observeReminders(uid)
    override suspend fun addReminder(title: String, category: String, timeLabel: String, dateKey: String, repeatDaily: Boolean) =
        repo.addReminder(title, category, timeLabel, dateKey, repeatDaily)
    override suspend fun toggleReminder(reminderId: String, enabled: Boolean) = repo.toggleReminder(reminderId, enabled)
    override suspend fun deleteReminder(reminderId: String) = repo.deleteReminder(reminderId)
}

class LocalAiChatDataSource(private val store: LocalStudyStore) : AiChatDataSource {
    override fun observeChats(uid: String) = store.observeChats()
    override fun observeMessages(uid: String, chatId: String) = store.observeMessages(chatId)
    override suspend fun createChat(title: String, modelName: String, language: String) =
        store.createChat(title, modelName, language)
    override suspend fun appendMessage(
        chatId: String, role: String, text: String, modeTag: String, updateTitleIfFirst: String?,
    ) = store.appendMessage(chatId, role, text, modeTag, updateTitleIfFirst)
    override suspend fun deleteChat(chatId: String) = store.deleteChat(chatId)
    override fun observeDocuments(uid: String) = store.observeDocuments()
    override suspend fun saveDocument(
        fileName: String, mimeType: String, extractedText: String, summary: String, sizeBytes: Long,
    ) = store.saveDocument(fileName, mimeType, extractedText, summary, sizeBytes)
    override suspend fun deleteDocument(docId: String) = store.deleteDocument(docId)
}

class FirestoreAiChatDataSource(private val repo: AiStorageRepository) : AiChatDataSource {
    override fun observeChats(uid: String) = repo.observeChats(uid)
    override fun observeMessages(uid: String, chatId: String) = repo.observeMessages(uid, chatId)
    override suspend fun createChat(title: String, modelName: String, language: String) =
        repo.createChat(title, modelName, language)
    override suspend fun appendMessage(
        chatId: String, role: String, text: String, modeTag: String, updateTitleIfFirst: String?,
    ) = repo.appendMessage(chatId, role, text, modeTag, updateTitleIfFirst)
    override suspend fun deleteChat(chatId: String) = repo.deleteChat(chatId)
    override fun observeDocuments(uid: String) = repo.observeDocuments(uid)
    override suspend fun saveDocument(
        fileName: String, mimeType: String, extractedText: String, summary: String, sizeBytes: Long,
    ) = repo.saveDocument(fileName, mimeType, extractedText, summary, sizeBytes)
    override suspend fun deleteDocument(docId: String) = repo.deleteDocument(docId)
}
