package com.example.ui.screens

import android.net.Uri
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiGenState
import com.example.data.model.NoteSource
import com.example.data.model.UiState
import com.example.ui.AiViewModel
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader

private enum class DocAction(val label: String, val prompt: String) {
    SUMMARY("Chapter Summary", "Generate a clear, structured chapter summary with key headings and bullet points."),
    QUESTIONS("Important Qs", "List the 8 most important exam questions from this document with brief answer hints."),
    REVISION("Revision Notes", "Create crisp last-minute revision notes highlighting definitions, formulas, and key dates/terms."),
    MCQS("Generate MCQs", "Create 6 multiple-choice questions (A-D) from this document with an answer key at the end."),
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DocumentAiScreen(
    studyVm: StudyMateViewModel,
    aiVm: AiViewModel,
) {
    val context = LocalContext.current
    val docsState by aiVm.documentsState.collectAsStateWithLifecycle()
    val docGenState by aiVm.docGenState.collectAsStateWithLifecycle()
    val docs = (docsState as? UiState.Success)?.data.orEmpty()

    var pickedName by remember { mutableStateOf("") }
    var pickedMime by remember { mutableStateOf("text/plain") }
    var pickedBytes by remember { mutableStateOf<ByteArray?>(null) }
    var extractedText by remember { mutableStateOf("") }
    var selectedAction by remember { mutableStateOf(DocAction.SUMMARY) }
    var customQuestion by remember { mutableStateOf("") }

    // Zero-permission SAF document picker (Play Policy compliant)
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri: Uri? ->
        if (uri == null) return@rememberLauncherForActivityResult
        try {
            val mime = context.contentResolver.getType(uri) ?: "application/octet-stream"
            var name = "document"
            context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
                if (c.moveToFirst()) {
                    name = c.getString(0) ?: name
                }
            }
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
            if (bytes != null && bytes.size > 15 * 1024 * 1024) {
                studyVm.emitNotice("File is larger than 15 MB. Choose a smaller PDF or text file.")
                return@rememberLauncherForActivityResult
            }
            pickedName = name
            pickedMime = mime
            pickedBytes = bytes
            extractedText = if (mime.startsWith("text/") || name.endsWith(".txt", true) || name.endsWith(".md", true)) {
                bytes?.toString(Charsets.UTF_8).orEmpty().take(35000)
            } else {
                ""
            }
            aiVm.clearDocState()
            studyVm.emitNotice("Loaded $name")
        } catch (e: Exception) {
            studyVm.emitNotice("Could not read file: ${e.localizedMessage}")
        }
    }

    val isAnalyzing = docGenState is AiGenState.Loading || docGenState is AiGenState.Streaming

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        SectionHeader(
                            title = "Upload PDF or Text Document",
                            subtitle = "Zero-permission file picker • Analyzed securely via Gemini AI",
                        )
                        Spacer(Modifier.height(14.dp))
                        OutlinedButton(
                            onClick = { picker.launch(arrayOf("application/pdf", "text/plain", "text/*")) },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("doc_upload_button"),
                        ) {
                            Icon(Icons.Rounded.UploadFile, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text(if (pickedName.isBlank()) "Choose PDF or Text File" else "Change: $pickedName")
                        }

                        if (pickedName.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(
                                text = "Selected: $pickedName (${((pickedBytes?.size ?: 0) / 1024).coerceAtLeast(1)} KB)",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }

                        Spacer(Modifier.height(14.dp))
                        Text("Or paste study material directly:", style = MaterialTheme.typography.labelLarge)
                        Spacer(Modifier.height(6.dp))
                        OutlinedTextField(
                            value = extractedText,
                            onValueChange = { extractedText = it },
                            placeholder = { Text("Paste a chapter excerpt or lecture notes here...") },
                            minLines = 3,
                            maxLines = 6,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().testTag("doc_text_input"),
                        )

                        Spacer(Modifier.height(12.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            DocAction.entries.forEach { act ->
                                FilterChip(
                                    selected = selectedAction == act,
                                    onClick = { selectedAction = act },
                                    label = { Text(act.label) },
                                )
                            }
                        }

                        Spacer(Modifier.height(8.dp))
                        OutlinedTextField(
                            value = customQuestion,
                            onValueChange = { customQuestion = it },
                            label = { Text("Optional: Ask a specific question about it") },
                            singleLine = true,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        )

                        Spacer(Modifier.height(14.dp))
                        Button(
                            onClick = {
                                val task = if (customQuestion.isNotBlank()) {
                                    "Answer this question accurately from the document: $customQuestion"
                                } else {
                                    selectedAction.prompt
                                }
                                aiVm.analyzeUploadedDocument(
                                    fileName = pickedName.ifBlank { "Pasted Study Notes" },
                                    mimeType = if (pickedName.isNotBlank()) pickedMime else "text/plain",
                                    rawBytes = pickedBytes,
                                    extractedText = extractedText,
                                    taskPrompt = task,
                                    saveToLibrary = true,
                                )
                            },
                            enabled = (pickedBytes != null || extractedText.isNotBlank()) && !isAnalyzing,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("doc_analyze_button"),
                        ) {
                            if (isAnalyzing) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(18.dp),
                                    strokeWidth = 2.dp,
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text("Processing with Gemini...")
                            } else {
                                Icon(Icons.Rounded.AutoAwesome, contentDescription = null)
                                Spacer(Modifier.width(8.dp))
                                Text("Analyze Document")
                            }
                        }
                    }
                }
            }

            // Streaming / Completed result
            when (val state = docGenState) {
                is AiGenState.Streaming, is AiGenState.Success -> {
                    val text = if (state is AiGenState.Streaming) state.text else (state as AiGenState.Success).text
                    item {
                        SaaSCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.35f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                SectionHeader(
                                    title = if (state is AiGenState.Streaming) "Generating..." else "AI Output",
                                    trailing = {
                                        if (state is AiGenState.Success) {
                                            OutlinedButton(
                                                onClick = {
                                                    studyVm.addNote(
                                                        title = "Doc AI • ${pickedName.ifBlank { selectedAction.label }}",
                                                        content = text,
                                                        subject = "Document AI",
                                                        source = NoteSource.DOCUMENT_AI.wire,
                                                    )
                                                },
                                                modifier = Modifier.height(40.dp),
                                            ) {
                                                Icon(Icons.Rounded.BookmarkAdd, null, modifier = Modifier.size(16.dp))
                                                Spacer(Modifier.width(4.dp))
                                                Text("Save Note", style = MaterialTheme.typography.labelMedium)
                                            }
                                        }
                                    },
                                )
                                Spacer(Modifier.height(10.dp))
                                Text(text = text, style = MaterialTheme.typography.bodyMedium)
                            }
                        }
                    }
                }
                is AiGenState.Error -> {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Text(
                                state.message,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                style = MaterialTheme.typography.bodySmall,
                                modifier = Modifier.padding(14.dp),
                            )
                        }
                    }
                }
                else -> {}
            }

            item {
                SectionHeader(title = "Saved Document Library", subtitle = "${docs.size} analyzed file(s)")
            }

            if (docs.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.Description,
                        title = "No analyzed documents yet",
                        message = "Upload a PDF or paste lecture notes above to generate summaries and MCQs.",
                    )
                }
            } else {
                items(docs, key = { it.id }) { doc ->
                    SaaSCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.Top,
                        ) {
                            Icon(
                                Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(top = 2.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    doc.fileName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    doc.summary,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 4,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            }
                            IconButton(onClick = { aiVm.deleteDocument(doc.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete document",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
