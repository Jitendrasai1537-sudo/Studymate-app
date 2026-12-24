package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Style
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NoteSource
import com.example.data.model.StudyNote
import com.example.data.model.UiState
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.StatusBadge
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess

@Composable
fun NotesScreen(studyVm: StudyMateViewModel) {
    val notesState by studyVm.notesState.collectAsStateWithLifecycle()
    val cardsState by studyVm.flashcardsState.collectAsStateWithLifecycle()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val cards = (cardsState as? UiState.Success)?.data.orEmpty()

    var tabIndex by remember { mutableIntStateOf(0) }
    var searchQuery by remember { mutableStateOf("") }
    var showNoteDialog by remember { mutableStateOf(false) }
    var editingNote by remember { mutableStateOf<StudyNote?>(null) }
    var showCardDialog by remember { mutableStateOf(false) }
    var revisionIndex by remember { mutableIntStateOf(0) }
    var flipped by remember { mutableStateOf(false) }

    val filteredNotes = remember(notes, searchQuery) {
        val q = searchQuery.trim().lowercase()
        val list = if (q.isEmpty()) notes else notes.filter {
            it.title.lowercase().contains(q) ||
                it.content.lowercase().contains(q) ||
                it.subject.lowercase().contains(q)
        }
        list.sortedByDescending { it.pinned }
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        Column(modifier = Modifier.fillMaxSize().widthIn(max = 860.dp)) {
            TabRow(selectedTabIndex = tabIndex) {
                Tab(
                    selected = tabIndex == 0,
                    onClick = { tabIndex = 0 },
                    text = { Text("Notes (${notes.size})") },
                    icon = { Icon(Icons.Rounded.MenuBook, null, modifier = Modifier.size(18.dp)) },
                )
                Tab(
                    selected = tabIndex == 1,
                    onClick = { tabIndex = 1 },
                    text = { Text("Flashcards (${cards.size})") },
                    icon = { Icon(Icons.Rounded.Style, null, modifier = Modifier.size(18.dp)) },
                )
            }

            if (tabIndex == 0) {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    item {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            OutlinedTextField(
                                value = searchQuery,
                                onValueChange = { searchQuery = it },
                                placeholder = { Text("Search notes or subjects...") },
                                leadingIcon = { Icon(Icons.Rounded.Search, null) },
                                singleLine = true,
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.weight(1f).testTag("notes_search_input"),
                            )
                            Button(
                                onClick = {
                                    editingNote = null
                                    showNoteDialog = true
                                },
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.height(54.dp).testTag("add_note_button"),
                            ) {
                                Icon(Icons.Rounded.Add, contentDescription = "New note")
                            }
                        }
                    }

                    if (filteredNotes.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.MenuBook,
                                title = "No notes found",
                                message = "Create a personal note or save answers directly from AI Tutor and Document AI.",
                            )
                        }
                    } else {
                        items(filteredNotes, key = { it.id }) { note ->
                            SaaSCard(modifier = Modifier.fillMaxWidth()) {
                                Column(modifier = Modifier.padding(14.dp)) {
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                note.title,
                                                style = MaterialTheme.typography.titleMedium,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis,
                                            )
                                            Spacer(Modifier.height(2.dp))
                                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                                StatusBadge(
                                                    text = note.subject,
                                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                    contentColor = MaterialTheme.colorScheme.primary,
                                                )
                                                StatusBadge(
                                                    text = NoteSource.fromWire(note.source).label,
                                                    containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                                    contentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                        IconButton(onClick = { studyVm.toggleNotePinned(note) }) {
                                            Icon(
                                                Icons.Rounded.PushPin,
                                                contentDescription = "Pin note",
                                                tint = if (note.pinned) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                                            )
                                        }
                                        IconButton(onClick = {
                                            editingNote = note
                                            showNoteDialog = true
                                        }) {
                                            Icon(Icons.Rounded.Edit, contentDescription = "Edit note")
                                        }
                                        IconButton(onClick = { studyVm.deleteNote(note.id) }) {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Delete note",
                                                tint = MaterialTheme.colorScheme.error,
                                            )
                                        }
                                    }
                                    Spacer(Modifier.height(8.dp))
                                    Text(
                                        note.content,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 5,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                            }
                        }
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp),
                ) {
                    item {
                        Button(
                            onClick = { showCardDialog = true },
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("add_flashcard_button"),
                        ) {
                            Icon(Icons.Rounded.Add, null)
                            Spacer(Modifier.width(6.dp))
                            Text("Create Flashcard")
                        }
                    }

                    if (cards.isEmpty()) {
                        item {
                            EmptyStatePanel(
                                icon = Icons.Rounded.Style,
                                title = "No flashcards yet",
                                message = "Add Q&A flashcards for fast active-recall revision before exams.",
                            )
                        }
                    } else {
                        val safeIdx = revisionIndex.coerceIn(0, cards.lastIndex)
                        val activeCard = cards[safeIdx]
                        item {
                            SaaSCard(
                                containerColor = if (flipped) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surface,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(210.dp)
                                    .clickable { flipped = !flipped }
                                    .testTag("flashcard_flip_area"),
                            ) {
                                Box(
                                    modifier = Modifier.fillMaxSize().padding(24.dp),
                                    contentAlignment = Alignment.Center,
                                ) {
                                    AnimatedContent(targetState = flipped, label = "card_flip") { isBack ->
                                        Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                            StatusBadge(
                                                text = "${activeCard.subject} • ${if (isBack) "ANSWER" else "QUESTION"} (${safeIdx + 1}/${cards.size})",
                                                containerColor = MaterialTheme.colorScheme.surface,
                                                contentColor = MaterialTheme.colorScheme.primary,
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            Text(
                                                text = if (isBack) activeCard.back else activeCard.front,
                                                style = MaterialTheme.typography.titleMedium,
                                                textAlign = TextAlign.Center,
                                            )
                                            Spacer(Modifier.height(14.dp))
                                            Row(verticalAlignment = Alignment.CenterVertically) {
                                                Icon(Icons.Rounded.Flip, null, modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.primary)
                                                Spacer(Modifier.width(4.dp))
                                                Text(
                                                    "Tap card to flip",
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                OutlinedButton(
                                    onClick = {
                                        studyVm.markFlashcardReviewed(activeCard, mastered = false)
                                        flipped = false
                                        revisionIndex = (safeIdx + 1) % cards.size
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) { Text("Review Again") }
                                Button(
                                    onClick = {
                                        studyVm.markFlashcardReviewed(activeCard, mastered = true)
                                        flipped = false
                                        revisionIndex = (safeIdx + 1) % cards.size
                                    },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                ) {
                                    Icon(Icons.Rounded.CheckCircle, null, modifier = Modifier.size(18.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Mastered")
                                }
                            }
                        }

                        items(cards, key = { it.id }) { card ->
                            SaaSCard(modifier = Modifier.fillMaxWidth()) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(card.front, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                        Text(
                                            "${card.subject} • Reviewed ${card.reviewCount}x",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (card.mastered) {
                                        StatusBadge("Mastered", EmeraldContainer, EmeraldSuccess)
                                    }
                                    IconButton(onClick = { studyVm.deleteFlashcard(card.id) }) {
                                        Icon(Icons.Rounded.DeleteOutline, "Delete card", tint = MaterialTheme.colorScheme.error)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showNoteDialog) {
        var title by remember { mutableStateOf(editingNote?.title.orEmpty()) }
        var subject by remember { mutableStateOf(editingNote?.subject ?: "General") }
        var content by remember { mutableStateOf(editingNote?.content.orEmpty()) }
        AlertDialog(
            onDismissRequest = { showNoteDialog = false },
            title = { Text(if (editingNote == null) "New Note" else "Edit Note") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Title") }, singleLine = true)
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = content, onValueChange = { content = it }, label = { Text("Content") }, minLines = 4, maxLines = 8)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        val existing = editingNote
                        if (existing == null) {
                            studyVm.addNote(title, content, subject, NoteSource.MANUAL.wire)
                        } else {
                            studyVm.updateNote(existing.id, title, content, subject, existing.pinned)
                        }
                        showNoteDialog = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showNoteDialog = false }) { Text("Cancel") } },
        )
    }

    if (showCardDialog) {
        var front by remember { mutableStateOf("") }
        var back by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf("General") }
        AlertDialog(
            onDismissRequest = { showCardDialog = false },
            title = { Text("New Flashcard") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = front, onValueChange = { front = it }, label = { Text("Front (Question)") }, minLines = 2)
                    OutlinedTextField(value = back, onValueChange = { back = it }, label = { Text("Back (Answer)") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (front.isNotBlank() && back.isNotBlank()) {
                        studyVm.addFlashcard(front, back, subject)
                        showCardDialog = false
                    }
                }) { Text("Create") }
            },
            dismissButton = { TextButton(onClick = { showCardDialog = false }) { Text("Cancel") } },
        )
    }
}
