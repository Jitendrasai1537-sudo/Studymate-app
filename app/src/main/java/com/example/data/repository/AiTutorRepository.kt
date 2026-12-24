package com.example.data.repository

import android.util.Log
import com.example.data.model.AiChatMessage
import com.example.data.model.AiModelOption
import com.example.data.model.GeneratedTimetableItem
import com.example.data.model.TutorLanguage
import com.example.data.model.TutorPromptMode
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

private const val TAG = "AiTutorRepository"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

private const val SYSTEM_INSTRUCTION_TEXT =
    "You are StudyMate AI, a warm, crystal-clear personal academic tutor for students. " +
        "Structure answers cleanly using short headings and bullet points. Stay accurate, encouraging, and exam-focused."

class AiTutorRepository {

    private fun thinkingLevelFor(modelName: String): ThinkingLevel =
        if (modelName == "gemini-3.5-flash-lite") ThinkingLevel.MINIMAL else ThinkingLevel.LOW

    private fun createChatModel(modelName: String): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = content { text(SYSTEM_INSTRUCTION_TEXT) },
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = thinkingLevelFor(modelName)
                }
            },
        )

    private val fallbackChatModel by lazy {
        createChatModel("gemini-3.5-flash-lite")
    }

    private val timetableSchema = Schema.obj(
        properties = mapOf(
            "items" to Schema.array(
                items = Schema.obj(
                    properties = mapOf(
                        "day" to Schema.string(description = "Day name e.g. Mon, Tue, Wed"),
                        "subject" to Schema.string(description = "Subject name"),
                        "topic" to Schema.string(description = "Specific chapter or topic to study"),
                        "minutes" to Schema.integer(description = "Recommended session length in minutes"),
                        "priority" to Schema.enumeration(listOf("LOW", "MEDIUM", "HIGH")),
                    ),
                ),
                description = "Balanced weekly study timetable sessions",
            ),
        ),
    )

    private fun timetableConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = timetableSchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTimetableModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-4-hydrogen",
            generationConfig = timetableConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTimetableModel by lazy {
        Firebase.ai.generativeModel(
            modelName = "gemini-3.5-flash-lite",
            generationConfig = timetableConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) return true
        if (e is ServerException) {
            val msg = e.message.orEmpty().lowercase()
            if ("app check" in msg || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg)) return false
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(msg) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { it in msg }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        if (primary === fallback) {
            return withTimeout(FALLBACK_TIMEOUT_MS) { block(primary) }
        }
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) throw e
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamChatReply(
        selectedModel: AiModelOption,
        language: TutorLanguage,
        promptMode: TutorPromptMode,
        history: List<AiChatMessage>,
        userQuestion: String,
        onChunk: (String) -> Unit,
    ): String {
        val primary = if (selectedModel == AiModelOption.FLASH_LITE) {
            fallbackChatModel
        } else {
            createChatModel(selectedModel.modelId)
        }
        val langInstruction = when (language) {
            TutorLanguage.ENGLISH -> "Respond clearly in English."
            TutorLanguage.TELUGU -> "Respond clearly in Telugu (తెలుగు) using natural student-friendly phrasing."
            TutorLanguage.BILINGUAL -> "Respond in both simple English and Telugu (తెలుగు) side-by-side so it is effortless to understand."
        }
        val decoratedPrompt = buildString {
            appendLine(langInstruction)
            appendLine("Format mode: ${promptMode.instruction}")
            appendLine()
            append(userQuestion.trim())
        }

        val chatHistory: List<Content> = history.takeLast(12).map { msg ->
            content(role = if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        return runWithFallback(primary, fallbackChatModel) { model ->
            val chat = model.startChat(history = chatHistory)
            val sb = StringBuilder()
            chat.sendMessageStream(decoratedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun analyzeDocumentStream(
        selectedModel: AiModelOption,
        fileName: String,
        mimeType: String,
        rawBytes: ByteArray?,
        extractedText: String,
        taskPrompt: String,
        onChunk: (String) -> Unit,
    ): String {
        val primary = if (selectedModel == AiModelOption.FLASH_LITE) {
            fallbackChatModel
        } else {
            createChatModel(selectedModel.modelId)
        }
        val requestContent = content {
            if (rawBytes != null && rawBytes.isNotEmpty() && rawBytes.size <= 15 * 1024 * 1024 && mimeType == "application/pdf") {
                inlineData(rawBytes, "application/pdf")
            }
            val header = buildString {
                appendLine("Document file: $fileName")
                appendLine("Task: $taskPrompt")
                if (extractedText.isNotBlank()) {
                    appendLine()
                    appendLine("Document content excerpt:")
                    append(extractedText.take(18000))
                }
            }
            text(header)
        }
        return runWithFallback(primary, fallbackChatModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(requestContent).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    sb.append(delta)
                    onChunk(sb.toString())
                }
            }
            sb.toString()
        }
    }

    suspend fun generateTimetable(
        subjects: List<String>,
        dailyHours: Int,
        goalNotes: String,
    ): List<GeneratedTimetableItem> {
        val subjectList = if (subjects.isEmpty()) "Mathematics, Physics, English" else subjects.joinToString(", ")
        val prompt = """
            Create a realistic 7-day student study timetable (Mon to Sun) using these subjects: $subjectList.
            Available daily study time: $dailyHours hours per day.
            Exam / goal context: ${goalNotes.ifBlank { "Stay consistent and balance weak and strong topics." }}
            Generate 7 to 12 focused study sessions distributed across the week.
        """.trimIndent()

        val jsonStr = runWithFallback(primaryTimetableModel, fallbackTimetableModel) { model ->
            val sb = StringBuilder()
            model.generateContentStream(prompt).collect { chunk ->
                sb.append(chunk.text.orEmpty())
            }
            sb.toString()
        }
        if (jsonStr.isBlank()) throw IllegalStateException("AI returned an empty timetable.")
        val root = JSONObject(jsonStr)
        val arr = root.getJSONArray("items")
        return (0 until arr.length()).map { idx ->
            val obj = arr.getJSONObject(idx)
            GeneratedTimetableItem(
                day = obj.optString("day", "Mon"),
                subject = obj.optString("subject", "General"),
                topic = obj.optString("topic", "Focused Revision"),
                minutes = obj.optInt("minutes", 45).coerceIn(15, 240),
                priority = obj.optString("priority", "MEDIUM").uppercase(),
            )
        }
    }
}
