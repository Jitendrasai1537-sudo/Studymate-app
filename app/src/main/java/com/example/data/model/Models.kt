package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

sealed interface AiGenState {
    data object Idle : AiGenState
    data object Loading : AiGenState
    data class Streaming(val text: String) : AiGenState
    data class Success(val text: String) : AiGenState
    data class Error(val message: String) : AiGenState
}

enum class NavSection(val label: String, val shortLabel: String) {
    DASHBOARD("Dashboard", "Home"),
    FOCUS_TIMER("Focus Timer", "Focus"),
    STOPWATCH("Stopwatch", "Watch"),
    AI_ASSISTANT("AI Assistant", "AI Tutor"),
    DOCUMENT_AI("Document AI", "Docs AI"),
    PLANNER("Study Planner", "Planner"),
    NOTES("My Notes", "Notes"),
    REMINDERS("Reminders", "Alerts"),
    ANALYTICS("Analytics", "Stats"),
    ACHIEVEMENTS("Achievements", "Badges"),
    SUBSCRIPTION("Subscription", "Plans"),
    SETTINGS("Settings", "Settings"),
}

enum class SessionMode(val wire: String, val label: String) {
    POMODORO("POMODORO", "Focus"),
    SHORT_BREAK("SHORT_BREAK", "Short Break"),
    LONG_BREAK("LONG_BREAK", "Long Break"),
    STOPWATCH("STOPWATCH", "Stopwatch"),
    ;

    companion object {
        fun fromWire(value: String?): SessionMode =
            entries.firstOrNull { it.wire == value } ?: POMODORO
    }
}

enum class TaskPriority(val wire: String, val label: String) {
    LOW("LOW", "Low"),
    MEDIUM("MEDIUM", "Medium"),
    HIGH("HIGH", "High"),
    ;

    companion object {
        fun fromWire(value: String?): TaskPriority =
            entries.firstOrNull { it.wire == value } ?: MEDIUM
    }
}

enum class NoteSource(val wire: String, val label: String) {
    MANUAL("MANUAL", "Note"),
    AI_TUTOR("AI_TUTOR", "AI Tutor"),
    DOCUMENT_AI("DOCUMENT_AI", "Document AI"),
    ;

    companion object {
        fun fromWire(value: String?): NoteSource =
            entries.firstOrNull { it.wire == value } ?: MANUAL
    }
}

enum class ReminderCategory(val wire: String, val label: String) {
    STUDY("STUDY", "Study"),
    BREAK("BREAK", "Break"),
    EXAM("EXAM", "Exam"),
    ASSIGNMENT("ASSIGNMENT", "Assignment"),
    CUSTOM("CUSTOM", "Custom"),
    ;

    companion object {
        fun fromWire(value: String?): ReminderCategory =
            entries.firstOrNull { it.wire == value } ?: STUDY
    }
}

enum class PlanTier(val wire: String, val title: String, val priceLabel: String) {
    FREE("FREE", "Free Plan", "₹0 / month"),
    PRO("PRO", "Student Pro", "₹199 / month"),
    PLUS("PLUS", "Student Plus", "₹399 / month"),
    ;

    companion object {
        fun fromWire(value: String?): PlanTier =
            entries.firstOrNull { it.wire == value } ?: FREE
    }
}

enum class ThemeMode(val wire: String, val label: String) {
    SYSTEM("SYSTEM", "System"),
    LIGHT("LIGHT", "Light"),
    DARK("DARK", "Dark"),
    ;

    companion object {
        fun fromWire(value: String?): ThemeMode =
            entries.firstOrNull { it.wire == value } ?: SYSTEM
    }
}

enum class AiModelOption(val modelId: String, val displayName: String, val badge: String) {
    HYDROGEN("gemini-4-hydrogen", "Gemini 4 Hydrogen", "Balanced"),
    FLASH_LITE("gemini-3.5-flash-lite", "Gemini 3.5 Flash-Lite", "Ultra Fast"),
    FLASH_38("gemini-3.8-flash", "Gemini 3.8 Flash", "Smart"),
    ;

    companion object {
        fun fromId(id: String?): AiModelOption =
            entries.firstOrNull { it.modelId == id } ?: HYDROGEN
    }
}

enum class TutorLanguage(val wire: String, val label: String) {
    ENGLISH("English", "English"),
    TELUGU("Telugu", "తెలుగు"),
    BILINGUAL("Bilingual", "EN + తెలుగు"),
    ;

    companion object {
        fun fromWire(value: String?): TutorLanguage =
            entries.firstOrNull { it.wire == value } ?: ENGLISH
    }
}

enum class TutorPromptMode(val label: String, val instruction: String) {
    EXPLAIN("Simple Explain", "Give a clear, beginner-friendly explanation with an everyday analogy."),
    SHORT_NOTES("Short Notes", "Generate crisp bullet-point short notes suitable for quick revision."),
    FIVE_MARK("5-Mark Answer", "Write a well-structured 5-mark exam answer with key headings and bullet points."),
    TEN_MARK("10-Mark Answer", "Write a comprehensive 10-mark exam answer with introduction, structured headings, examples, and conclusion."),
    MCQS("MCQs & Quiz", "Generate 5 exam-style multiple-choice questions with options A-D, followed by an answer key with brief explanations."),
    SUMMARIZE("Summarize", "Summarize the following study concept concisely with the top 5 takeaways."),
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Student",
    val email: String = "",
    val dailyGoalMinutes: Long = 120L,
    val pomodoroMinutes: Long = 25L,
    val shortBreakMinutes: Long = 5L,
    val longBreakMinutes: Long = 15L,
    val streakCount: Long = 0L,
    val focusPoints: Long = 0L,
    val lastStudyDate: String = "",
    val selectedPlan: String = "FREE",
    val preferredModel: String = "gemini-4-hydrogen",
    val preferredLanguage: String = "English",
    val soundEnabled: Boolean = true,
    val notificationsEnabled: Boolean = true,
    val darkThemeMode: String = "SYSTEM",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudySession(
    @DocumentId val id: String = "",
    val subject: String = "General",
    val mode: String = "POMODORO",
    val durationSeconds: Long = 0L,
    val completed: Boolean = true,
    val lapCount: Long = 0L,
    val dateKey: String = todayDateKey(),
    val pointsEarned: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class SubjectItem(
    @DocumentId val id: String = "",
    val name: String = "",
    val colorHex: String = "#5B21B6",
    val weeklyTargetHours: Long = 5L,
    val examDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyTask(
    @DocumentId val id: String = "",
    val title: String = "",
    val subject: String = "General",
    val chapter: String = "",
    val priority: String = "MEDIUM",
    val scheduledDate: String = todayDateKey(),
    val plannedMinutes: Long = 45L,
    val completed: Boolean = false,
    val dueDate: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyNote(
    @DocumentId val id: String = "",
    val title: String = "",
    val content: String = "",
    val subject: String = "General",
    val source: String = "MANUAL",
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class FlashcardItem(
    @DocumentId val id: String = "",
    val front: String = "",
    val back: String = "",
    val subject: String = "General",
    val mastered: Boolean = false,
    val reviewCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyReminder(
    @DocumentId val id: String = "",
    val title: String = "",
    val category: String = "STUDY",
    val timeLabel: String = "08:00",
    val dateKey: String = "",
    val repeatDaily: Boolean = true,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiChatThread(
    @DocumentId val id: String = "",
    val title: String = "New Study Chat",
    val modelName: String = "gemini-4-hydrogen",
    val language: String = "English",
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class AiChatMessage(
    @DocumentId val id: String = "",
    val role: String = "user",
    val text: String = "",
    val modeTag: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
)

@Keep
@IgnoreExtraProperties
data class StudyDocument(
    @DocumentId val id: String = "",
    val fileName: String = "",
    val mimeType: String = "text/plain",
    val extractedText: String = "",
    val summary: String = "",
    val sizeBytes: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null,
)

data class GeneratedTimetableItem(
    val day: String,
    val subject: String,
    val topic: String,
    val minutes: Int,
    val priority: String,
)

fun todayDateKey(): String =
    SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

fun dateKeyDaysAgo(daysAgo: Int): String {
    val cal = java.util.Calendar.getInstance()
    cal.add(java.util.Calendar.DAY_OF_YEAR, -daysAgo)
    return SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)
}

fun shortDayLabel(dateKey: String): String {
    return try {
        val parsed = SimpleDateFormat("yyyy-MM-dd", Locale.US).parse(dateKey) ?: return dateKey
        SimpleDateFormat("EEE", Locale.US).format(parsed)
    } catch (_: Exception) {
        dateKey
    }
}

fun formatDurationHms(totalSeconds: Long): String {
    val s = totalSeconds.coerceAtLeast(0L)
    val hrs = s / 3600L
    val mins = (s % 3600L) / 60L
    val secs = s % 60L
    return if (hrs > 0) {
        String.format(Locale.US, "%02d:%02d:%02d", hrs, mins, secs)
    } else {
        String.format(Locale.US, "%02d:%02d", mins, secs)
    }
}

fun formatHoursCompact(totalSeconds: Long): String {
    val hrs = totalSeconds / 3600.0
    return if (hrs < 1.0) {
        "${(totalSeconds / 60L).coerceAtLeast(0L)}m"
    } else {
        String.format(Locale.US, "%.1fh", hrs)
    }
}

fun computeLevel(points: Long): Pair<Int, Float> {
    val level = ((points / 250L) + 1L).toInt().coerceAtLeast(1)
    val progress = ((points % 250L) / 250f).coerceIn(0f, 1f)
    return level to progress
}
