package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Send
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BookmarkAdd
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.AiChatMessage
import com.example.data.model.AiGenState
import com.example.data.model.AiModelOption
import com.example.data.model.NoteSource
import com.example.data.model.TutorLanguage
import com.example.data.model.TutorPromptMode
import com.example.data.model.UiState
import com.example.ui.AiViewModel
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.StatusBadge

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AiAssistantScreen(
    studyVm: StudyMateViewModel,
    aiVm: AiViewModel,
) {
    val selectedModel by aiVm.selectedModel.collectAsStateWithLifecycle()
    val selectedLang by aiVm.selectedLanguage.collectAsStateWithLifecycle()
    val selectedMode by aiVm.selectedMode.collectAsStateWithLifecycle()
    val chatsState by aiVm.chatsState.collectAsStateWithLifecycle()
    val messagesState by aiVm.messagesState.collectAsStateWithLifecycle()
    val genState by aiVm.chatGenState.collectAsStateWithLifecycle()
    val activeChatId by aiVm.activeChatId.collectAsStateWithLifecycle()

    val chats = (chatsState as? UiState.Success)?.data.orEmpty()
    val messages = (messagesState as? UiState.Success)?.data.orEmpty()

    var input by remember { mutableStateOf("") }
    var showModelMenu by remember { mutableStateOf(false) }
    var showHistorySheet by remember { mutableStateOf(false) }
    val listState = rememberLazyListState()

    val isBusy = genState is AiGenState.Loading || genState is AiGenState.Streaming

    LaunchedEffect(messages.size, genState) {
        val count = messages.size + if (genState is AiGenState.Streaming || genState is AiGenState.Loading) 1 else 0
        if (count > 0) {
            listState.animateScrollToItem(count - 1)
        }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 860.dp)
                .imePadding()
                .padding(horizontal = 12.dp, vertical = 8.dp),
        ) {
            // Controls row: Model + History + New Chat
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween,
            ) {
                Box {
                    Surface(
                        color = MaterialTheme.colorScheme.primaryContainer,
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier
                            .height(48.dp)
                            .clickable { showModelMenu = true }
                            .testTag("ai_model_selector"),
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 12.dp),
                        ) {
                            Icon(
                                Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = selectedModel.displayName,
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.primary,
                                maxLines = 1,
                            )
                        }
                    }
                    DropdownMenu(
                        expanded = showModelMenu,
                        onDismissRequest = { showModelMenu = false },
                    ) {
                        AiModelOption.entries.forEach { option ->
                            DropdownMenuItem(
                                text = {
                                    Column {
                                        Text(option.displayName, fontWeight = FontWeight.SemiBold)
                                        Text(
                                            option.badge,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                },
                                onClick = {
                                    aiVm.setModel(option)
                                    showModelMenu = false
                                },
                            )
                        }
                    }
                }

                Row {
                    IconButton(
                        onClick = { showHistorySheet = true },
                        modifier = Modifier.testTag("ai_history_button"),
                    ) {
                        Icon(Icons.Rounded.History, contentDescription = "Chat history")
                    }
                    IconButton(
                        onClick = { aiVm.startNewChat() },
                        modifier = Modifier.testTag("ai_new_chat_button"),
                    ) {
                        Icon(Icons.Rounded.Add, contentDescription = "New chat")
                    }
                }
            }

            // Language & mode chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState())
                    .padding(vertical = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TutorLanguage.entries.forEach { lang ->
                    FilterChip(
                        selected = selectedLang == lang,
                        onClick = { aiVm.setLanguage(lang) },
                        label = { Text(lang.label) },
                    )
                }
                TutorPromptMode.entries.forEach { mode ->
                    FilterChip(
                        selected = selectedMode == mode,
                        onClick = { aiVm.setPromptMode(mode) },
                        label = { Text(mode.label) },
                    )
                }
            }

            // Chat area
            LazyColumn(
                state = listState,
                modifier = Modifier.weight(1f).fillMaxWidth(),
                contentPadding = PaddingValues(vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                if (messages.isEmpty() && genState is AiGenState.Idle) {
                    item {
                        EmptyStatePanel(
                            icon = Icons.Rounded.AutoAwesome,
                            title = "Ask StudyMate AI Anything",
                            message = "Switch between English, Telugu, or Bilingual explanations, or generate short notes, 5-mark/10-mark exam answers, and MCQs.",
                        )
                    }
                    item {
                        Column(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.padding(horizontal = 8.dp),
                        ) {
                            listOf(
                                "Explain Newton's 3 laws with daily life examples",
                                "Give 5-mark answer on Photosynthesis in simple points",
                                "Generate 5 MCQs on Quadratic Equations",
                            ).forEach { suggestion ->
                                SaaSCard(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { aiVm.sendMessage(suggestion) },
                                ) {
                                    Text(
                                        text = suggestion,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.padding(14.dp),
                                    )
                                }
                            }
                        }
                    }
                }

                items(messages, key = { it.id.ifEmpty { it.hashCode().toString() } }) { msg ->
                    ChatBubble(
                        message = msg,
                        onSaveToNotes = {
                            studyVm.addNote(
                                title = "AI Answer • ${msg.modeTag.ifBlank { "Tutor" }}",
                                content = msg.text,
                                subject = "AI Study",
                                source = NoteSource.AI_TUTOR.wire,
                            )
                        },
                    )
                }

                if (genState is AiGenState.Loading) {
                    item {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = "Thinking with ${selectedModel.displayName}...",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                } else if (genState is AiGenState.Streaming) {
                    item {
                        ChatBubble(
                            message = AiChatMessage(
                                role = "model",
                                text = (genState as AiGenState.Streaming).text,
                                modeTag = "Streaming...",
                            ),
                            onSaveToNotes = {},
                            showSave = false,
                        )
                    }
                }

                if (genState is AiGenState.Error) {
                    item {
                        Surface(
                            color = MaterialTheme.colorScheme.errorContainer,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().padding(4.dp),
                        ) {
                            Text(
                                text = (genState as AiGenState.Error).message,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onErrorContainer,
                                modifier = Modifier.padding(12.dp),
                            )
                        }
                    }
                }
            }

            // Input bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 6.dp, bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    placeholder = { Text("Ask a question (${selectedMode.label})...") },
                    shape = RoundedCornerShape(20.dp),
                    maxLines = 4,
                    modifier = Modifier.weight(1f).testTag("ai_chat_input"),
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    color = if (input.isNotBlank() && !isBusy) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainerHigh,
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.size(50.dp),
                ) {
                    IconButton(
                        onClick = {
                            val q = input
                            input = ""
                            aiVm.sendMessage(q)
                        },
                        enabled = input.isNotBlank() && !isBusy,
                        modifier = Modifier.testTag("ai_send_button"),
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.Send,
                            contentDescription = "Send question",
                            tint = if (input.isNotBlank() && !isBusy) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }

    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text("Chat History", style = MaterialTheme.typography.titleLarge)
                    TextButton(onClick = {
                        aiVm.startNewChat()
                        showHistorySheet = false
                    }) {
                        Text("New Chat")
                    }
                }
                Spacer(Modifier.height(8.dp))
                if (chats.isEmpty()) {
                    EmptyStatePanel(
                        icon = Icons.Rounded.History,
                        title = "No saved conversations",
                        message = "Your AI study chats will appear here automatically.",
                    )
                } else {
                    chats.forEach { thread ->
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    if (thread.id == activeChatId) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.5f)
                                    else MaterialTheme.colorScheme.surface,
                                )
                                .clickable {
                                    aiVm.selectChat(thread.id)
                                    showHistorySheet = false
                                }
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    thread.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                                Text(
                                    "${thread.language} • ${thread.messageCount} msgs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            IconButton(onClick = { aiVm.deleteChat(thread.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete chat",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
private fun ChatBubble(
    message: AiChatMessage,
    onSaveToNotes: () -> Unit,
    showSave: Boolean = true,
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
    ) {
        Surface(
            color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surface,
            shape = RoundedCornerShape(
                topStart = 18.dp,
                topEnd = 18.dp,
                bottomStart = if (isUser) 18.dp else 4.dp,
                bottomEnd = if (isUser) 4.dp else 18.dp,
            ),
            tonalElevation = if (isUser) 0.dp else 1.dp,
            modifier = Modifier.widthIn(max = 320.dp),
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                if (message.modeTag.isNotBlank() && !isUser) {
                    StatusBadge(
                        text = message.modeTag,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        contentColor = MaterialTheme.colorScheme.primary,
                    )
                    Spacer(Modifier.height(6.dp))
                }
                Text(
                    text = message.text,
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (isUser) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurface,
                )
                if (!isUser && showSave) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        TextButton(
                            onClick = onSaveToNotes,
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 0.dp),
                            modifier = Modifier.height(36.dp),
                        ) {
                            Icon(
                                Icons.Rounded.BookmarkAdd,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp),
                            )
                            Spacer(Modifier.width(4.dp))
                            Text("Save Note", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }
    }
}
