package com.example.data.repository

import android.content.Context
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
import com.example.data.model.dateKeyDaysAgo
import com.example.data.model.todayDateKey
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

/**
 * Persistent on-device store for sign-in-free usage.
 * All data stays private on the device in SharedPreferences.
 */
class LocalStudyStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    private val _profile = MutableStateFlow(loadProfile())
    private val _sessions = MutableStateFlow(loadList(KEY_SESSIONS, ::sessionFromJson))
    private val _subjects = MutableStateFlow(loadList(KEY_SUBJECTS, ::subjectFromJson))
    private val _tasks = MutableStateFlow(loadList(KEY_TASKS, ::taskFromJson))
    private val _notes = MutableStateFlow(loadList(KEY_NOTES, ::noteFromJson))
    private val _flashcards = MutableStateFlow(loadList(KEY_FLASHCARDS, ::flashcardFromJson))
    private val _reminders = MutableStateFlow(loadList(KEY_REMINDERS, ::reminderFromJson))
    private val _chats = MutableStateFlow(loadList(KEY_CHATS, ::chatFromJson))
    private val _messages = MutableStateFlow(loadMessagesMap())
    private val _documents = MutableStateFlow(loadList(KEY_DOCUMENTS, ::docFromJson))

    fun observeProfile(): Flow<UserProfile?> = _profile.asStateFlow()
    fun observeSessions(): Flow<List<StudySession>> = _sessions.asStateFlow()
    fun observeSubjects(): Flow<List<SubjectItem>> = _subjects.asStateFlow()
    fun observeTasks(): Flow<List<StudyTask>> = _tasks.asStateFlow()
    fun observeNotes(): Flow<List<StudyNote>> = _notes.asStateFlow()
    fun observeFlashcards(): Flow<List<FlashcardItem>> = _flashcards.asStateFlow()
    fun observeReminders(): Flow<List<StudyReminder>> = _reminders.asStateFlow()
    fun observeChats(): Flow<List<AiChatThread>> = _chats.asStateFlow()
    fun observeMessages(chatId: String): Flow<List<AiChatMessage>> =
        _messages.map { it[chatId].orEmpty() }
    fun observeDocuments(): Flow<List<StudyDocument>> = _documents.asStateFlow()

    fun updateProfile(updates: Map<String, Any?>): Result<Unit> {
        val cur = _profile.value
        val next = cur.copy(
            displayName = (updates["displayName"] as? String)?.trim()?.take(80) ?: cur.displayName,
            dailyGoalMinutes = (updates["dailyGoalMinutes"] as? Number)?.toLong()?.coerceIn(15L, 720L) ?: cur.dailyGoalMinutes,
            pomodoroMinutes = (updates["pomodoroMinutes"] as? Number)?.toLong()?.coerceIn(5L, 120L) ?: cur.pomodoroMinutes,
            shortBreakMinutes = (updates["shortBreakMinutes"] as? Number)?.toLong()?.coerceIn(1L, 60L) ?: cur.shortBreakMinutes,
            longBreakMinutes = (updates["longBreakMinutes"] as? Number)?.toLong()?.coerceIn(5L, 90L) ?: cur.longBreakMinutes,
            streakCount = (updates["streakCount"] as? Number)?.toLong()?.coerceIn(0L, 10000L) ?: cur.streakCount,
            focusPoints = (updates["focusPoints"] as? Number)?.toLong()?.coerceIn(0L, 10000000L) ?: cur.focusPoints,
            lastStudyDate = (updates["lastStudyDate"] as? String) ?: cur.lastStudyDate,
            selectedPlan = (updates["selectedPlan"] as? String) ?: cur.selectedPlan,
            preferredModel = (updates["preferredModel"] as? String) ?: cur.preferredModel,
            preferredLanguage = (updates["preferredLanguage"] as? String) ?: cur.preferredLanguage,
            soundEnabled = (updates["soundEnabled"] as? Boolean) ?: cur.soundEnabled,
            notificationsEnabled = (updates["notificationsEnabled"] as? Boolean) ?: cur.notificationsEnabled,
            darkThemeMode = (updates["darkThemeMode"] as? String) ?: cur.darkThemeMode,
        )
        _profile.value = next
        saveProfile(next)
        return Result.success(Unit)
    }

    fun recordSession(
        subject: String,
        mode: String,
        durationSeconds: Long,
        lapCount: Int,
        pointsEarned: Int,
        previousStreak: Int,
        lastStudyDate: String,
    ): Result<Unit> {
        val today = todayDateKey()
        val item = StudySession(
            id = newId(),
            subject = subject.trim().ifBlank { "General" }.take(80),
            mode = mode,
            durationSeconds = durationSeconds.coerceIn(1L, 86400L),
            completed = true,
            lapCount = lapCount.coerceIn(0, 500).toLong(),
            dateKey = today,
            pointsEarned = pointsEarned.coerceIn(0, 5000).toLong(),
        )
        val nextSessions = listOf(item) + _sessions.value
        _sessions.value = nextSessions
        saveList(KEY_SESSIONS, nextSessions, ::sessionToJson)

        if (mode == "POMODORO" || mode == "STOPWATCH") {
            val yesterday = dateKeyDaysAgo(1)
            val newStreak = when (lastStudyDate) {
                today -> previousStreak.coerceAtLeast(1)
                yesterday -> (previousStreak + 1).coerceAtMost(10000)
                else -> 1
            }
            val cur = _profile.value
            val updated = cur.copy(
                focusPoints = cur.focusPoints + pointsEarned.coerceIn(0, 5000).toLong(),
                streakCount = newStreak.toLong(),
                lastStudyDate = today,
            )
            _profile.value = updated
            saveProfile(updated)
        }
        return Result.success(Unit)
    }

    fun addSubject(name: String, colorHex: String, weeklyTargetHours: Int, examDate: String): Result<Unit> {
        val clean = name.trim().take(60)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Subject name is required."))
        val item = SubjectItem(
            id = newId(),
            name = clean,
            colorHex = colorHex.trim().ifBlank { "#5B21B6" }.take(10),
            weeklyTargetHours = weeklyTargetHours.coerceIn(1, 100).toLong(),
            examDate = examDate.trim().take(20),
        )
        val next = _subjects.value + item
        _subjects.value = next
        saveList(KEY_SUBJECTS, next, ::subjectToJson)
        return Result.success(Unit)
    }

    fun deleteSubject(id: String): Result<Unit> {
        val next = _subjects.value.filterNot { it.id == id }
        _subjects.value = next
        saveList(KEY_SUBJECTS, next, ::subjectToJson)
        return Result.success(Unit)
    }

    fun addTask(
        title: String,
        subject: String,
        chapter: String,
        priority: String,
        scheduledDate: String,
        plannedMinutes: Int,
        dueDate: String,
    ): Result<Unit> {
        val clean = title.trim().take(120)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Task title is required."))
        val item = StudyTask(
            id = newId(),
            title = clean,
            subject = subject.trim().ifBlank { "General" }.take(60),
            chapter = chapter.trim().take(100),
            priority = priority,
            scheduledDate = scheduledDate.ifBlank { todayDateKey() }.take(16),
            plannedMinutes = plannedMinutes.coerceIn(5, 600).toLong(),
            completed = false,
            dueDate = dueDate.trim().take(20),
        )
        val next = listOf(item) + _tasks.value
        _tasks.value = next
        saveList(KEY_TASKS, next, ::taskToJson)
        return Result.success(Unit)
    }

    fun updateTask(taskId: String, updates: Map<String, Any?>): Result<Unit> {
        val next = _tasks.value.map { t ->
            if (t.id != taskId) t else t.copy(
                title = (updates["title"] as? String) ?: t.title,
                subject = (updates["subject"] as? String) ?: t.subject,
                chapter = (updates["chapter"] as? String) ?: t.chapter,
                priority = (updates["priority"] as? String) ?: t.priority,
                scheduledDate = (updates["scheduledDate"] as? String) ?: t.scheduledDate,
                plannedMinutes = (updates["plannedMinutes"] as? Number)?.toLong() ?: t.plannedMinutes,
                completed = (updates["completed"] as? Boolean) ?: t.completed,
                dueDate = (updates["dueDate"] as? String) ?: t.dueDate,
            )
        }
        _tasks.value = next
        saveList(KEY_TASKS, next, ::taskToJson)
        return Result.success(Unit)
    }

    fun deleteTask(id: String): Result<Unit> {
        val next = _tasks.value.filterNot { it.id == id }
        _tasks.value = next
        saveList(KEY_TASKS, next, ::taskToJson)
        return Result.success(Unit)
    }

    fun addNote(title: String, content: String, subject: String, source: String, pinned: Boolean): Result<Unit> {
        val item = StudyNote(
            id = newId(),
            title = title.trim().ifBlank { "Untitled Note" }.take(140),
            content = content.take(20000),
            subject = subject.trim().ifBlank { "General" }.take(60),
            source = source,
            pinned = pinned,
        )
        val next = listOf(item) + _notes.value
        _notes.value = next
        saveList(KEY_NOTES, next, ::noteToJson)
        return Result.success(Unit)
    }

    fun updateNote(noteId: String, updates: Map<String, Any?>): Result<Unit> {
        val next = _notes.value.map { n ->
            if (n.id != noteId) n else n.copy(
                title = (updates["title"] as? String) ?: n.title,
                content = (updates["content"] as? String) ?: n.content,
                subject = (updates["subject"] as? String) ?: n.subject,
                pinned = (updates["pinned"] as? Boolean) ?: n.pinned,
            )
        }
        _notes.value = next
        saveList(KEY_NOTES, next, ::noteToJson)
        return Result.success(Unit)
    }

    fun deleteNote(id: String): Result<Unit> {
        val next = _notes.value.filterNot { it.id == id }
        _notes.value = next
        saveList(KEY_NOTES, next, ::noteToJson)
        return Result.success(Unit)
    }

    fun addFlashcard(front: String, back: String, subject: String): Result<Unit> {
        val cleanF = front.trim().take(500)
        val cleanB = back.trim().take(2000)
        if (cleanF.isEmpty() || cleanB.isEmpty()) {
            return Result.failure(IllegalArgumentException("Front and back text are required."))
        }
        val item = FlashcardItem(
            id = newId(),
            front = cleanF,
            back = cleanB,
            subject = subject.trim().ifBlank { "General" }.take(60),
            mastered = false,
            reviewCount = 0L,
        )
        val next = listOf(item) + _flashcards.value
        _flashcards.value = next
        saveList(KEY_FLASHCARDS, next, ::flashcardToJson)
        return Result.success(Unit)
    }

    fun updateFlashcard(cardId: String, mastered: Boolean, reviewCount: Long): Result<Unit> {
        val next = _flashcards.value.map { c ->
            if (c.id != cardId) c else c.copy(mastered = mastered, reviewCount = reviewCount.coerceIn(0L, 10000L))
        }
        _flashcards.value = next
        saveList(KEY_FLASHCARDS, next, ::flashcardToJson)
        return Result.success(Unit)
    }

    fun deleteFlashcard(id: String): Result<Unit> {
        val next = _flashcards.value.filterNot { it.id == id }
        _flashcards.value = next
        saveList(KEY_FLASHCARDS, next, ::flashcardToJson)
        return Result.success(Unit)
    }

    fun addReminder(title: String, category: String, timeLabel: String, dateKey: String, repeatDaily: Boolean): Result<Unit> {
        val clean = title.trim().take(120)
        if (clean.isEmpty()) return Result.failure(IllegalArgumentException("Reminder title is required."))
        val item = StudyReminder(
            id = newId(),
            title = clean,
            category = category,
            timeLabel = timeLabel.trim().ifBlank { "08:00" }.take(20),
            dateKey = dateKey.trim().take(20),
            repeatDaily = repeatDaily,
            enabled = true,
        )
        val next = listOf(item) + _reminders.value
        _reminders.value = next
        saveList(KEY_REMINDERS, next, ::reminderToJson)
        return Result.success(Unit)
    }

    fun toggleReminder(reminderId: String, enabled: Boolean): Result<Unit> {
        val next = _reminders.value.map { if (it.id == reminderId) it.copy(enabled = enabled) else it }
        _reminders.value = next
        saveList(KEY_REMINDERS, next, ::reminderToJson)
        return Result.success(Unit)
    }

    fun deleteReminder(id: String): Result<Unit> {
        val next = _reminders.value.filterNot { it.id == id }
        _reminders.value = next
        saveList(KEY_REMINDERS, next, ::reminderToJson)
        return Result.success(Unit)
    }

    fun createChat(title: String, modelName: String, language: String): Result<String> {
        val id = newId()
        val thread = AiChatThread(
            id = id,
            title = title.trim().ifBlank { "New Study Chat" }.take(120),
            modelName = modelName.take(60),
            language = language,
            lastMessagePreview = "",
            messageCount = 0L,
        )
        val next = listOf(thread) + _chats.value
        _chats.value = next
        saveList(KEY_CHATS, next, ::chatToJson)
        return Result.success(id)
    }

    fun appendMessage(
        chatId: String,
        role: String,
        text: String,
        modeTag: String,
        updateTitleIfFirst: String?,
    ): Result<Unit> {
        val cleanText = text.trim().take(24000)
        if (cleanText.isEmpty()) return Result.failure(IllegalArgumentException("Message text cannot be empty"))
        val msg = AiChatMessage(id = newId(), role = role, text = cleanText, modeTag = modeTag.trim().take(40))
        val map = _messages.value.toMutableMap()
        val list = (map[chatId].orEmpty() + msg).takeLast(100)
        map[chatId] = list
        _messages.value = map
        saveMessagesMap(map)

        val preview = cleanText.replace("\n", " ").take(180)
        val updatedChats = _chats.value.map { c ->
            if (c.id != chatId) c else c.copy(
                title = if (!updateTitleIfFirst.isNullOrBlank()) updateTitleIfFirst.trim().take(120) else c.title,
                lastMessagePreview = preview,
                messageCount = c.messageCount + 1L,
            )
        }
        val moved = updatedChats.sortedByDescending { it.id == chatId }
        _chats.value = moved
        saveList(KEY_CHATS, moved, ::chatToJson)
        return Result.success(Unit)
    }

    fun deleteChat(chatId: String): Result<Unit> {
        val next = _chats.value.filterNot { it.id == chatId }
        _chats.value = next
        saveList(KEY_CHATS, next, ::chatToJson)
        val map = _messages.value.toMutableMap()
        map.remove(chatId)
        _messages.value = map
        saveMessagesMap(map)
        return Result.success(Unit)
    }

    fun saveDocument(
        fileName: String,
        mimeType: String,
        extractedText: String,
        summary: String,
        sizeBytes: Long,
    ): Result<String> {
        val id = newId()
        val doc = StudyDocument(
            id = id,
            fileName = fileName.trim().ifBlank { "document.txt" }.take(160),
            mimeType = mimeType.trim().ifBlank { "text/plain" }.take(80),
            extractedText = extractedText.take(20000),
            summary = summary.take(12000),
            sizeBytes = sizeBytes.coerceIn(0L, 25000000L),
        )
        val next = (listOf(doc) + _documents.value).take(25)
        _documents.value = next
        saveList(KEY_DOCUMENTS, next, ::docToJson)
        return Result.success(id)
    }

    fun deleteDocument(docId: String): Result<Unit> {
        val next = _documents.value.filterNot { it.id == docId }
        _documents.value = next
        saveList(KEY_DOCUMENTS, next, ::docToJson)
        return Result.success(Unit)
    }

    private fun newId(): String = UUID.randomUUID().toString().replace("-", "").take(20)

    private fun loadProfile(): UserProfile {
        val raw = prefs.getString(KEY_PROFILE, null) ?: return UserProfile(
            id = "local",
            userId = "local",
            displayName = "Student",
        )
        return try {
            val o = JSONObject(raw)
            UserProfile(
                id = "local",
                userId = "local",
                displayName = o.optString("displayName", "Student"),
                email = o.optString("email", ""),
                dailyGoalMinutes = o.optLong("dailyGoalMinutes", 120L),
                pomodoroMinutes = o.optLong("pomodoroMinutes", 25L),
                shortBreakMinutes = o.optLong("shortBreakMinutes", 5L),
                longBreakMinutes = o.optLong("longBreakMinutes", 15L),
                streakCount = o.optLong("streakCount", 0L),
                focusPoints = o.optLong("focusPoints", 0L),
                lastStudyDate = o.optString("lastStudyDate", ""),
                selectedPlan = o.optString("selectedPlan", "FREE"),
                preferredModel = o.optString("preferredModel", "gemini-4-hydrogen"),
                preferredLanguage = o.optString("preferredLanguage", "English"),
                soundEnabled = o.optBoolean("soundEnabled", true),
                notificationsEnabled = o.optBoolean("notificationsEnabled", true),
                darkThemeMode = o.optString("darkThemeMode", "SYSTEM"),
            )
        } catch (_: Exception) {
            UserProfile(id = "local", userId = "local", displayName = "Student")
        }
    }

    private fun saveProfile(p: UserProfile) {
        val o = JSONObject().apply {
            put("displayName", p.displayName)
            put("email", p.email)
            put("dailyGoalMinutes", p.dailyGoalMinutes)
            put("pomodoroMinutes", p.pomodoroMinutes)
            put("shortBreakMinutes", p.shortBreakMinutes)
            put("longBreakMinutes", p.longBreakMinutes)
            put("streakCount", p.streakCount)
            put("focusPoints", p.focusPoints)
            put("lastStudyDate", p.lastStudyDate)
            put("selectedPlan", p.selectedPlan)
            put("preferredModel", p.preferredModel)
            put("preferredLanguage", p.preferredLanguage)
            put("soundEnabled", p.soundEnabled)
            put("notificationsEnabled", p.notificationsEnabled)
            put("darkThemeMode", p.darkThemeMode)
        }
        prefs.edit().putString(KEY_PROFILE, o.toString()).apply()
    }

    private fun <T> loadList(key: String, parser: (JSONObject) -> T): List<T> {
        val raw = prefs.getString(key, null) ?: return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { parser(arr.getJSONObject(it)) }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun <T> saveList(key: String, list: List<T>, writer: (T) -> JSONObject) {
        val arr = JSONArray()
        list.forEach { arr.put(writer(it)) }
        prefs.edit().putString(key, arr.toString()).apply()
    }

    private fun loadMessagesMap(): Map<String, List<AiChatMessage>> {
        val raw = prefs.getString(KEY_MESSAGES, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, List<AiChatMessage>>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val k = keys.next()
                val arr = obj.getJSONArray(k)
                result[k] = (0 until arr.length()).map { msgFromJson(arr.getJSONObject(it)) }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun saveMessagesMap(map: Map<String, List<AiChatMessage>>) {
        val obj = JSONObject()
        map.forEach { (k, list) ->
            val arr = JSONArray()
            list.forEach { arr.put(msgToJson(it)) }
            obj.put(k, arr)
        }
        prefs.edit().putString(KEY_MESSAGES, obj.toString()).apply()
    }

    private fun sessionToJson(s: StudySession) = JSONObject().apply {
        put("id", s.id); put("subject", s.subject); put("mode", s.mode)
        put("durationSeconds", s.durationSeconds); put("completed", s.completed)
        put("lapCount", s.lapCount); put("dateKey", s.dateKey); put("pointsEarned", s.pointsEarned)
    }

    private fun sessionFromJson(o: JSONObject) = StudySession(
        id = o.optString("id"), subject = o.optString("subject", "General"),
        mode = o.optString("mode", "POMODORO"), durationSeconds = o.optLong("durationSeconds"),
        completed = o.optBoolean("completed", true), lapCount = o.optLong("lapCount"),
        dateKey = o.optString("dateKey", todayDateKey()), pointsEarned = o.optLong("pointsEarned"),
    )

    private fun subjectToJson(s: SubjectItem) = JSONObject().apply {
        put("id", s.id); put("name", s.name); put("colorHex", s.colorHex)
        put("weeklyTargetHours", s.weeklyTargetHours); put("examDate", s.examDate)
    }

    private fun subjectFromJson(o: JSONObject) = SubjectItem(
        id = o.optString("id"), name = o.optString("name"),
        colorHex = o.optString("colorHex", "#5B21B6"),
        weeklyTargetHours = o.optLong("weeklyTargetHours", 5L), examDate = o.optString("examDate"),
    )

    private fun taskToJson(t: StudyTask) = JSONObject().apply {
        put("id", t.id); put("title", t.title); put("subject", t.subject)
        put("chapter", t.chapter); put("priority", t.priority)
        put("scheduledDate", t.scheduledDate); put("plannedMinutes", t.plannedMinutes)
        put("completed", t.completed); put("dueDate", t.dueDate)
    }

    private fun taskFromJson(o: JSONObject) = StudyTask(
        id = o.optString("id"), title = o.optString("title"),
        subject = o.optString("subject", "General"), chapter = o.optString("chapter"),
        priority = o.optString("priority", "MEDIUM"),
        scheduledDate = o.optString("scheduledDate", todayDateKey()),
        plannedMinutes = o.optLong("plannedMinutes", 45L),
        completed = o.optBoolean("completed", false), dueDate = o.optString("dueDate"),
    )

    private fun noteToJson(n: StudyNote) = JSONObject().apply {
        put("id", n.id); put("title", n.title); put("content", n.content)
        put("subject", n.subject); put("source", n.source); put("pinned", n.pinned)
    }

    private fun noteFromJson(o: JSONObject) = StudyNote(
        id = o.optString("id"), title = o.optString("title"), content = o.optString("content"),
        subject = o.optString("subject", "General"), source = o.optString("source", "MANUAL"),
        pinned = o.optBoolean("pinned", false),
    )

    private fun flashcardToJson(c: FlashcardItem) = JSONObject().apply {
        put("id", c.id); put("front", c.front); put("back", c.back)
        put("subject", c.subject); put("mastered", c.mastered); put("reviewCount", c.reviewCount)
    }

    private fun flashcardFromJson(o: JSONObject) = FlashcardItem(
        id = o.optString("id"), front = o.optString("front"), back = o.optString("back"),
        subject = o.optString("subject", "General"), mastered = o.optBoolean("mastered", false),
        reviewCount = o.optLong("reviewCount", 0L),
    )

    private fun reminderToJson(r: StudyReminder) = JSONObject().apply {
        put("id", r.id); put("title", r.title); put("category", r.category)
        put("timeLabel", r.timeLabel); put("dateKey", r.dateKey)
        put("repeatDaily", r.repeatDaily); put("enabled", r.enabled)
    }

    private fun reminderFromJson(o: JSONObject) = StudyReminder(
        id = o.optString("id"), title = o.optString("title"),
        category = o.optString("category", "STUDY"), timeLabel = o.optString("timeLabel", "08:00"),
        dateKey = o.optString("dateKey"), repeatDaily = o.optBoolean("repeatDaily", true),
        enabled = o.optBoolean("enabled", true),
    )

    private fun chatToJson(c: AiChatThread) = JSONObject().apply {
        put("id", c.id); put("title", c.title); put("modelName", c.modelName)
        put("language", c.language); put("lastMessagePreview", c.lastMessagePreview)
        put("messageCount", c.messageCount)
    }

    private fun chatFromJson(o: JSONObject) = AiChatThread(
        id = o.optString("id"), title = o.optString("title", "New Study Chat"),
        modelName = o.optString("modelName", "gemini-4-hydrogen"),
        language = o.optString("language", "English"),
        lastMessagePreview = o.optString("lastMessagePreview"),
        messageCount = o.optLong("messageCount", 0L),
    )

    private fun msgToJson(m: AiChatMessage) = JSONObject().apply {
        put("id", m.id); put("role", m.role); put("text", m.text); put("modeTag", m.modeTag)
    }

    private fun msgFromJson(o: JSONObject) = AiChatMessage(
        id = o.optString("id"), role = o.optString("role", "user"),
        text = o.optString("text"), modeTag = o.optString("modeTag"),
    )

    private fun docToJson(d: StudyDocument) = JSONObject().apply {
        put("id", d.id); put("fileName", d.fileName); put("mimeType", d.mimeType)
        put("extractedText", d.extractedText); put("summary", d.summary); put("sizeBytes", d.sizeBytes)
    }

    private fun docFromJson(o: JSONObject) = StudyDocument(
        id = o.optString("id"), fileName = o.optString("fileName"),
        mimeType = o.optString("mimeType", "text/plain"),
        extractedText = o.optString("extractedText"), summary = o.optString("summary"),
        sizeBytes = o.optLong("sizeBytes", 0L),
    )

    companion object {
        private const val PREFS_NAME = "studymate_local_store"
        private const val KEY_PROFILE = "profile"
        private const val KEY_SESSIONS = "sessions"
        private const val KEY_SUBJECTS = "subjects"
        private const val KEY_TASKS = "tasks"
        private const val KEY_NOTES = "notes"
        private const val KEY_FLASHCARDS = "flashcards"
        private const val KEY_REMINDERS = "reminders"
        private const val KEY_CHATS = "chats"
        private const val KEY_MESSAGES = "messages"
        private const val KEY_DOCUMENTS = "documents"
    }
}
