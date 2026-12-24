package com.example.ui

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.FlashcardItem
import com.example.data.model.NavSection
import com.example.data.model.PlanTier
import com.example.data.model.SessionMode
import com.example.data.model.StudyNote
import com.example.data.model.StudyReminder
import com.example.data.model.StudySession
import com.example.data.model.StudyTask
import com.example.data.model.SubjectItem
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.model.UserProfile
import com.example.data.model.dateKeyDaysAgo
import com.example.data.repository.StudyDataSource
import com.example.data.util.NotificationHelper
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class PomodoroState(
    val mode: SessionMode = SessionMode.POMODORO,
    val selectedSubject: String = "General",
    val totalSeconds: Long = 25 * 60L,
    val remainingSeconds: Long = 25 * 60L,
    val running: Boolean = false,
    val completedFocusInCycle: Int = 0,
    val autoTransition: Boolean = true,
)

data class StopwatchState(
    val elapsedMillis: Long = 0L,
    val running: Boolean = false,
    val selectedSubject: String = "General",
    val laps: List<Long> = emptyList(),
)

class StudyMateViewModel(
    private val userId: String,
    userName: String,
    userEmail: String,
    private val repository: StudyDataSource,
    private val appContext: Context,
) : ViewModel() {

    val isCloudBacked: Boolean get() = repository.isCloudBacked

    private val _currentSection = MutableStateFlow(NavSection.DASHBOARD)
    val currentSection: StateFlow<NavSection> = _currentSection.asStateFlow()

    private val _toastMessage = MutableSharedFlow<String>(extraBufferCapacity = 4)
    val toastMessage: SharedFlow<String> = _toastMessage.asSharedFlow()

    val profileState: StateFlow<UiState<UserProfile?>> = repository.observeProfile(userId)
        .map<UserProfile?, UiState<UserProfile?>> { UiState.Success(it) }
        .catch { err ->
            val fe = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && err is CancellationException) throw err
            emit(UiState.Error(friendlyFirestoreMessage(fe ?: err)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    val sessionsState: StateFlow<UiState<List<StudySession>>> =
        wrapListFlow(repository.observeSessions(userId))

    val subjectsState: StateFlow<UiState<List<SubjectItem>>> =
        wrapListFlow(repository.observeSubjects(userId))

    val tasksState: StateFlow<UiState<List<StudyTask>>> =
        wrapListFlow(repository.observeTasks(userId))

    val notesState: StateFlow<UiState<List<StudyNote>>> =
        wrapListFlow(repository.observeNotes(userId))

    val flashcardsState: StateFlow<UiState<List<FlashcardItem>>> =
        wrapListFlow(repository.observeFlashcards(userId))

    val remindersState: StateFlow<UiState<List<StudyReminder>>> =
        wrapListFlow(repository.observeReminders(userId))

    private val _pomodoro = MutableStateFlow(PomodoroState())
    val pomodoro: StateFlow<PomodoroState> = _pomodoro.asStateFlow()
    private var pomodoroJob: Job? = null

    private val _stopwatch = MutableStateFlow(StopwatchState())
    val stopwatch: StateFlow<StopwatchState> = _stopwatch.asStateFlow()
    private var stopwatchJob: Job? = null
    private var stopwatchLastTickMs: Long = 0L

    init {
        NotificationHelper.ensureChannel(appContext)
        viewModelScope.launch {
            repository.ensureProfileExists(userId, userName, userEmail)
        }
    }

    private fun <T> wrapListFlow(source: kotlinx.coroutines.flow.Flow<List<T>>): StateFlow<UiState<List<T>>> =
        source
            .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { err ->
                val fe = generateSequence(err) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (fe == null && err is CancellationException) throw err
                emit(UiState.Error(friendlyFirestoreMessage(fe ?: err)))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun navigateTo(section: NavSection) {
        _currentSection.value = section
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? UiState.Success)?.data

    fun emitNotice(message: String) {
        _toastMessage.tryEmit(message)
    }

    // --- Pomodoro Timer ---
    fun selectPomodoroMode(mode: SessionMode) {
        pomodoroJob?.cancel()
        val p = currentProfile()
        val mins = when (mode) {
            SessionMode.POMODORO -> (p?.pomodoroMinutes ?: 25L).coerceIn(5L, 120L)
            SessionMode.SHORT_BREAK -> (p?.shortBreakMinutes ?: 5L).coerceIn(1L, 60L)
            SessionMode.LONG_BREAK -> (p?.longBreakMinutes ?: 15L).coerceIn(5L, 90L)
            SessionMode.STOPWATCH -> 25L
        }
        val secs = mins * 60L
        _pomodoro.value = _pomodoro.value.copy(
            mode = mode,
            totalSeconds = secs,
            remainingSeconds = secs,
            running = false,
        )
    }

    fun selectPomodoroSubject(subject: String) {
        _pomodoro.value = _pomodoro.value.copy(selectedSubject = subject)
    }

    fun setCustomPomodoroMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(5, 120)
        pomodoroJob?.cancel()
        val secs = clamped * 60L
        _pomodoro.value = _pomodoro.value.copy(
            mode = SessionMode.POMODORO,
            totalSeconds = secs,
            remainingSeconds = secs,
            running = false,
        )
        updateProfileSettings(mapOf("pomodoroMinutes" to clamped))
    }

    fun toggleAutoTransition(enabled: Boolean) {
        _pomodoro.value = _pomodoro.value.copy(autoTransition = enabled)
    }

    fun startOrPausePomodoro() {
        val state = _pomodoro.value
        if (state.running) {
            pomodoroJob?.cancel()
            _pomodoro.value = state.copy(running = false)
            return
        }
        _pomodoro.value = state.copy(running = true)
        pomodoroJob?.cancel()
        pomodoroJob = viewModelScope.launch {
            while (_pomodoro.value.running && _pomodoro.value.remainingSeconds > 0L) {
                delay(1000L)
                val next = (_pomodoro.value.remainingSeconds - 1L).coerceAtLeast(0L)
                _pomodoro.value = _pomodoro.value.copy(remainingSeconds = next)
            }
            if (_pomodoro.value.running && _pomodoro.value.remainingSeconds == 0L) {
                onPomodoroFinished()
            }
        }
    }

    fun resetPomodoro() {
        pomodoroJob?.cancel()
        _pomodoro.value = _pomodoro.value.copy(
            remainingSeconds = _pomodoro.value.totalSeconds,
            running = false,
        )
    }

    private fun onPomodoroFinished() {
        val finished = _pomodoro.value
        val profile = currentProfile()
        if (profile?.soundEnabled != false) {
            NotificationHelper.playCompletionChime()
        }
        if (profile?.notificationsEnabled != false) {
            val title = if (finished.mode == SessionMode.POMODORO) "Focus session complete!" else "Break is over!"
            val body = if (finished.mode == SessionMode.POMODORO) {
                "Great work on ${finished.selectedSubject}. Time for a recharge."
            } else {
                "Ready to jump back into focused studying?"
            }
            NotificationHelper.showStudyAlert(appContext, title, body, 2001)
        }
        viewModelScope.launch {
            val pts = if (finished.mode == SessionMode.POMODORO) {
                ((finished.totalSeconds / 60L).toInt()).coerceIn(5, 200)
            } else {
                0
            }
            val result = repository.recordSession(
                subject = finished.selectedSubject,
                mode = finished.mode.wire,
                durationSeconds = finished.totalSeconds,
                pointsEarned = pts,
                previousStreak = (profile?.streakCount ?: 0L).toInt(),
                lastStudyDate = profile?.lastStudyDate.orEmpty(),
            )
            if (result.isSuccess && finished.mode == SessionMode.POMODORO) {
                _toastMessage.emit("Saved focus session (+$pts Focus Points)")
            } else if (result.isFailure) {
                _toastMessage.emit(friendlyFirestoreMessage(result.exceptionOrNull()!!))
            }
        }

        val nextCount = if (finished.mode == SessionMode.POMODORO) finished.completedFocusInCycle + 1 else finished.completedFocusInCycle
        val nextMode = if (finished.mode == SessionMode.POMODORO) {
            if (nextCount % 4 == 0) SessionMode.LONG_BREAK else SessionMode.SHORT_BREAK
        } else {
            SessionMode.POMODORO
        }
        _pomodoro.value = finished.copy(completedFocusInCycle = nextCount, running = false)
        selectPomodoroMode(nextMode)
        if (finished.autoTransition) {
            startOrPausePomodoro()
        }
    }

    // --- Stopwatch ---
    fun selectStopwatchSubject(subject: String) {
        _stopwatch.value = _stopwatch.value.copy(selectedSubject = subject)
    }

    fun startOrPauseStopwatch() {
        val st = _stopwatch.value
        if (st.running) {
            stopwatchJob?.cancel()
            _stopwatch.value = st.copy(running = false)
            return
        }
        stopwatchLastTickMs = System.currentTimeMillis()
        _stopwatch.value = st.copy(running = true)
        stopwatchJob?.cancel()
        stopwatchJob = viewModelScope.launch {
            while (_stopwatch.value.running) {
                delay(100L)
                val now = System.currentTimeMillis()
                val delta = (now - stopwatchLastTickMs).coerceAtLeast(0L)
                stopwatchLastTickMs = now
                _stopwatch.value = _stopwatch.value.copy(
                    elapsedMillis = _stopwatch.value.elapsedMillis + delta,
                )
            }
        }
    }

    fun recordLap() {
        val st = _stopwatch.value
        if (st.elapsedMillis <= 0L) return
        _stopwatch.value = st.copy(laps = listOf(st.elapsedMillis) + st.laps)
    }

    fun resetStopwatch() {
        stopwatchJob?.cancel()
        _stopwatch.value = _stopwatch.value.copy(elapsedMillis = 0L, running = false, laps = emptyList())
    }

    fun saveStopwatchSession() {
        val st = _stopwatch.value
        val seconds = (st.elapsedMillis / 1000L).coerceAtLeast(0L)
        if (seconds < 10L) {
            emitNotice("Study at least 10 seconds before saving.")
            return
        }
        val profile = currentProfile()
        val points = ((seconds / 60L).toInt().coerceAtLeast(1) * 1).coerceAtMost(200)
        viewModelScope.launch {
            val res = repository.recordSession(
                subject = st.selectedSubject,
                mode = SessionMode.STOPWATCH.wire,
                durationSeconds = seconds,
                lapCount = st.laps.size,
                pointsEarned = points,
                previousStreak = (profile?.streakCount ?: 0L).toInt(),
                lastStudyDate = profile?.lastStudyDate.orEmpty(),
            )
            if (res.isSuccess) {
                resetStopwatch()
                _toastMessage.emit("Stopwatch session saved (+$points pts)")
            } else {
                _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
            }
        }
    }

    // --- Subjects & Tasks ---
    fun addSubject(name: String, colorHex: String, weeklyHours: Int, examDate: String) {
        viewModelScope.launch {
            val res = repository.addSubject(name, colorHex, weeklyHours, examDate)
            if (res.isSuccess) _toastMessage.emit("Subject added")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun deleteSubject(id: String) {
        viewModelScope.launch {
            val res = repository.deleteSubject(id)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun addTask(
        title: String,
        subject: String,
        chapter: String,
        priority: String,
        scheduledDate: String,
        plannedMinutes: Int,
        dueDate: String,
    ) {
        viewModelScope.launch {
            val res = repository.addTask(title, subject, chapter, priority, scheduledDate, plannedMinutes, dueDate)
            if (res.isSuccess) _toastMessage.emit("Task added to planner")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun toggleTaskCompleted(task: StudyTask) {
        viewModelScope.launch {
            val res = repository.updateTask(task.id, mapOf("completed" to !task.completed))
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun rescheduleTaskToTomorrow(task: StudyTask) {
        viewModelScope.launch {
            val tomorrow = dateKeyDaysAgo(-1)
            val res = repository.updateTask(task.id, mapOf("scheduledDate" to tomorrow))
            if (res.isSuccess) _toastMessage.emit("Rescheduled to $tomorrow")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            val res = repository.deleteTask(taskId)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    // --- Notes & Flashcards ---
    fun addNote(title: String, content: String, subject: String, source: String = "MANUAL") {
        viewModelScope.launch {
            val res = repository.addNote(title, content, subject, source)
            if (res.isSuccess) _toastMessage.emit("Saved to My Notes")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun updateNote(noteId: String, title: String, content: String, subject: String, pinned: Boolean) {
        viewModelScope.launch {
            val res = repository.updateNote(
                noteId,
                mapOf("title" to title.trim().take(140), "content" to content.take(20000), "subject" to subject, "pinned" to pinned),
            )
            if (res.isSuccess) _toastMessage.emit("Note updated")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun toggleNotePinned(note: StudyNote) {
        viewModelScope.launch {
            val res = repository.updateNote(note.id, mapOf("pinned" to !note.pinned))
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun deleteNote(noteId: String) {
        viewModelScope.launch {
            val res = repository.deleteNote(noteId)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun addFlashcard(front: String, back: String, subject: String) {
        viewModelScope.launch {
            val res = repository.addFlashcard(front, back, subject)
            if (res.isSuccess) _toastMessage.emit("Flashcard created")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun markFlashcardReviewed(card: FlashcardItem, mastered: Boolean) {
        viewModelScope.launch {
            val res = repository.updateFlashcard(card.id, mastered, card.reviewCount + 1L)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun deleteFlashcard(cardId: String) {
        viewModelScope.launch {
            val res = repository.deleteFlashcard(cardId)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    // --- Reminders ---
    fun addReminder(title: String, category: String, timeLabel: String, dateKey: String, repeatDaily: Boolean) {
        viewModelScope.launch {
            val res = repository.addReminder(title, category, timeLabel, dateKey, repeatDaily)
            if (res.isSuccess) _toastMessage.emit("Reminder scheduled")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun toggleReminder(reminder: StudyReminder) {
        viewModelScope.launch {
            val res = repository.toggleReminder(reminder.id, !reminder.enabled)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun deleteReminder(reminderId: String) {
        viewModelScope.launch {
            val res = repository.deleteReminder(reminderId)
            if (res.isFailure) _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun triggerTestNotification() {
        NotificationHelper.playCompletionChime()
        NotificationHelper.showStudyAlert(
            appContext,
            "StudyMate AI Reminder",
            "Time for a focused 25-minute study session!",
            3001,
        )
        emitNotice("Test alert sent")
    }

    // --- Settings & Subscription ---
    fun updateProfileSettings(updates: Map<String, Any?>) {
        viewModelScope.launch {
            val res = repository.updateProfile(updates)
            if (res.isSuccess) _toastMessage.emit("Preferences updated")
            else _toastMessage.emit(friendlyFirestoreMessage(res.exceptionOrNull()!!))
        }
    }

    fun selectPlanPreview(plan: PlanTier) {
        updateProfileSettings(mapOf("selectedPlan" to plan.wire))
    }

    fun setThemeMode(mode: ThemeMode) {
        updateProfileSettings(mapOf("darkThemeMode" to mode.wire))
    }

    override fun onCleared() {
        pomodoroJob?.cancel()
        stopwatchJob?.cancel()
        super.onCleared()
    }
}
