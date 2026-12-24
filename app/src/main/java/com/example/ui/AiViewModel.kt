package com.example.ui

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.firebase.friendlyFirestoreMessage
import com.example.data.model.AiChatMessage
import com.example.data.model.AiChatThread
import com.example.data.model.AiGenState
import com.example.data.model.AiModelOption
import com.example.data.model.GeneratedTimetableItem
import com.example.data.model.StudyDocument
import com.example.data.model.TutorLanguage
import com.example.data.model.TutorPromptMode
import com.example.data.model.UiState
import com.example.data.repository.AiChatDataSource
import com.example.data.repository.AiTutorRepository
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AiViewModel"

class AiViewModel(
    private val userId: String,
    private val storageRepo: AiChatDataSource,
    private val tutorRepo: AiTutorRepository = AiTutorRepository(),
) : ViewModel() {

    private val _selectedModel = MutableStateFlow(AiModelOption.HYDROGEN)
    val selectedModel: StateFlow<AiModelOption> = _selectedModel.asStateFlow()

    private val _selectedLanguage = MutableStateFlow(TutorLanguage.ENGLISH)
    val selectedLanguage: StateFlow<TutorLanguage> = _selectedLanguage.asStateFlow()

    private val _selectedMode = MutableStateFlow(TutorPromptMode.EXPLAIN)
    val selectedMode: StateFlow<TutorPromptMode> = _selectedMode.asStateFlow()

    private val _activeChatId = MutableStateFlow<String?>(null)
    val activeChatId: StateFlow<String?> = _activeChatId.asStateFlow()

    private val _chatGenState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val chatGenState: StateFlow<AiGenState> = _chatGenState.asStateFlow()

    private val _docGenState = MutableStateFlow<AiGenState>(AiGenState.Idle)
    val docGenState: StateFlow<AiGenState> = _docGenState.asStateFlow()

    private val _timetableState = MutableStateFlow<UiState<List<GeneratedTimetableItem>>?>(null)
    val timetableState: StateFlow<UiState<List<GeneratedTimetableItem>>?> = _timetableState.asStateFlow()

    val chatsState: StateFlow<UiState<List<AiChatThread>>> = storageRepo.observeChats(userId)
        .map<List<AiChatThread>, UiState<List<AiChatThread>>> { UiState.Success(it) }
        .catch { err ->
            val fe = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && err is CancellationException) throw err
            emit(UiState.Error(friendlyFirestoreMessage(fe ?: err)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    @OptIn(ExperimentalCoroutinesApi::class)
    val messagesState: StateFlow<UiState<List<AiChatMessage>>> = _activeChatId
        .flatMapLatest { chatId ->
            if (chatId.isNullOrBlank()) {
                flowOf<UiState<List<AiChatMessage>>>(UiState.Success(emptyList()))
            } else {
                storageRepo.observeMessages(userId, chatId)
                    .map<List<AiChatMessage>, UiState<List<AiChatMessage>>> { UiState.Success(it) }
                    .catch { err ->
                        val fe = generateSequence(err) { it.cause }
                            .filterIsInstance<FirebaseFirestoreException>()
                            .firstOrNull()
                        if (fe == null && err is CancellationException) throw err
                        emit(UiState.Error(friendlyFirestoreMessage(fe ?: err)))
                    }
            }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Success(emptyList()))

    val documentsState: StateFlow<UiState<List<StudyDocument>>> = storageRepo.observeDocuments(userId)
        .map<List<StudyDocument>, UiState<List<StudyDocument>>> { UiState.Success(it) }
        .catch { err ->
            val fe = generateSequence(err) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (fe == null && err is CancellationException) throw err
            emit(UiState.Error(friendlyFirestoreMessage(fe ?: err)))
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)

    fun setModel(model: AiModelOption) {
        _selectedModel.value = model
    }

    fun setLanguage(lang: TutorLanguage) {
        _selectedLanguage.value = lang
    }

    fun setPromptMode(mode: TutorPromptMode) {
        _selectedMode.value = mode
    }

    fun selectChat(chatId: String?) {
        _activeChatId.value = chatId
        _chatGenState.value = AiGenState.Idle
    }

    fun startNewChat() {
        _activeChatId.value = null
        _chatGenState.value = AiGenState.Idle
    }

    fun deleteChat(chatId: String) {
        viewModelScope.launch {
            if (_activeChatId.value == chatId) {
                _activeChatId.value = null
            }
            storageRepo.deleteChat(chatId)
        }
    }

    fun sendMessage(question: String) {
        val trimmed = question.trim()
        if (trimmed.isEmpty()) return
        val model = _selectedModel.value
        val lang = _selectedLanguage.value
        val mode = _selectedMode.value
        val priorMessages = (messagesState.value as? UiState.Success)?.data.orEmpty()

        viewModelScope.launch {
            _chatGenState.value = AiGenState.Loading
            try {
                var chatId = _activeChatId.value
                var isFirstMessage = false
                if (chatId.isNullOrBlank()) {
                    val created = storageRepo.createChat(
                        title = trimmed.take(48),
                        modelName = model.modelId,
                        language = lang.wire,
                    )
                    chatId = created.getOrThrow()
                    _activeChatId.value = chatId
                    isFirstMessage = true
                }
                storageRepo.appendMessage(
                    chatId = chatId,
                    role = "user",
                    text = trimmed,
                    modeTag = mode.label,
                    updateTitleIfFirst = if (isFirstMessage) trimmed.take(48) else null,
                )

                val reply = tutorRepo.streamChatReply(
                    selectedModel = model,
                    language = lang,
                    promptMode = mode,
                    history = priorMessages,
                    userQuestion = trimmed,
                    onChunk = { partial ->
                        _chatGenState.value = AiGenState.Streaming(partial)
                    },
                )
                if (reply.isNotBlank()) {
                    storageRepo.appendMessage(
                        chatId = chatId,
                        role = "model",
                        text = reply,
                        modeTag = model.badge,
                    )
                    _chatGenState.value = AiGenState.Success(reply)
                } else {
                    _chatGenState.value = AiGenState.Error("The AI model returned an empty response. Please retry.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "AI chat timed out", e)
                _chatGenState.value = AiGenState.Error("Response timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "AI chat failed", e)
                _chatGenState.value = AiGenState.Error(e.localizedMessage ?: "Failed to get AI response.")
            }
        }
    }

    fun analyzeUploadedDocument(
        fileName: String,
        mimeType: String,
        rawBytes: ByteArray?,
        extractedText: String,
        taskPrompt: String,
        saveToLibrary: Boolean,
    ) {
        val model = _selectedModel.value
        viewModelScope.launch {
            _docGenState.value = AiGenState.Loading
            try {
                val resultText = tutorRepo.analyzeDocumentStream(
                    selectedModel = model,
                    fileName = fileName,
                    mimeType = mimeType,
                    rawBytes = rawBytes,
                    extractedText = extractedText,
                    taskPrompt = taskPrompt,
                    onChunk = { partial ->
                        _docGenState.value = AiGenState.Streaming(partial)
                    },
                )
                if (resultText.isNotBlank()) {
                    _docGenState.value = AiGenState.Success(resultText)
                    if (saveToLibrary) {
                        storageRepo.saveDocument(
                            fileName = fileName,
                            mimeType = mimeType,
                            extractedText = extractedText.ifBlank { "PDF document analyzed via Gemini AI." },
                            summary = resultText,
                            sizeBytes = rawBytes?.size?.toLong() ?: extractedText.length.toLong(),
                        )
                    }
                } else {
                    _docGenState.value = AiGenState.Error("No text could be generated from this document.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Document AI timed out", e)
                _docGenState.value = AiGenState.Error("Document analysis timed out. Try a shorter excerpt.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Document AI failed", e)
                _docGenState.value = AiGenState.Error(e.localizedMessage ?: "Document analysis failed.")
            }
        }
    }

    fun deleteDocument(docId: String) {
        viewModelScope.launch {
            storageRepo.deleteDocument(docId)
        }
    }

    fun clearDocState() {
        _docGenState.value = AiGenState.Idle
    }

    fun generateStudyTimetable(subjects: List<String>, dailyHours: Int, goalNotes: String) {
        viewModelScope.launch {
            _timetableState.value = UiState.Loading
            try {
                val items = tutorRepo.generateTimetable(subjects, dailyHours, goalNotes)
                _timetableState.value = UiState.Success(items)
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Timetable generation timed out", e)
                _timetableState.value = UiState.Error("Timetable generation timed out. Please try again.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Timetable generation failed", e)
                _timetableState.value = UiState.Error(e.localizedMessage ?: "Could not generate timetable.")
            }
        }
    }

    fun clearTimetablePreview() {
        _timetableState.value = null
    }
}
