package com.example.ui.screens

import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.TaskPriority
import com.example.data.model.UiState
import com.example.data.model.todayDateKey
import com.example.ui.AiViewModel
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlannerScreen(
    studyVm: StudyMateViewModel,
    aiVm: AiViewModel,
) {
    val subjectsState by studyVm.subjectsState.collectAsStateWithLifecycle()
    val tasksState by studyVm.tasksState.collectAsStateWithLifecycle()
    val timetableState by aiVm.timetableState.collectAsStateWithLifecycle()

    val subjects = (subjectsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    var showAddSubject by remember { mutableStateOf(false) }
    var showAddTask by remember { mutableStateOf(false) }
    var showAiPlanner by remember { mutableStateOf(false) }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 860.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Button(
                        onClick = { showAddTask = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("add_task_button"),
                    ) {
                        Icon(Icons.Rounded.Add, null)
                        Spacer(Modifier.width(6.dp))
                        Text("Add Task")
                    }
                    OutlinedButton(
                        onClick = { showAiPlanner = true },
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f).height(48.dp).testTag("ai_timetable_button"),
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, null)
                        Spacer(Modifier.width(6.dp))
                        Text("AI Timetable")
                    }
                }
            }

            // Subjects section
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Subjects & Exams",
                            subtitle = "${subjects.size} subject(s) tracked",
                            trailing = {
                                TextButton(onClick = { showAddSubject = true }) {
                                    Text("+ Subject")
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        if (subjects.isEmpty()) {
                            Text(
                                "Add your subjects and exam dates to unlock tailored AI timetables.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        } else {
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                subjects.forEach { subj ->
                                    FilterChip(
                                        selected = false,
                                        onClick = { studyVm.deleteSubject(subj.id) },
                                        label = {
                                            Text(
                                                if (subj.examDate.isNotBlank()) "${subj.name} • ${subj.examDate}"
                                                else "${subj.name} (${subj.weeklyTargetHours}h/w)",
                                            )
                                        },
                                        trailingIcon = {
                                            Icon(
                                                Icons.Rounded.DeleteOutline,
                                                contentDescription = "Remove ${subj.name}",
                                                modifier = Modifier.size(16.dp),
                                            )
                                        },
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // AI generated timetable preview
            when (val tt = timetableState) {
                is UiState.Loading -> {
                    item {
                        SaaSCard(modifier = Modifier.fillMaxWidth()) {
                            Row(
                                modifier = Modifier.padding(16.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                                Spacer(Modifier.width(12.dp))
                                Text("Generating your personalized study timetable...")
                            }
                        }
                    }
                }
                is UiState.Success -> {
                    item {
                        SaaSCard(
                            containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(16.dp)) {
                                SectionHeader(
                                    title = "AI-Generated Schedule",
                                    subtitle = "${tt.data.size} balanced sessions",
                                    trailing = {
                                        TextButton(onClick = { aiVm.clearTimetablePreview() }) { Text("Dismiss") }
                                    },
                                )
                                Spacer(Modifier.height(8.dp))
                                tt.data.forEach { item ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically,
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text("${item.day}: ${item.subject}", style = MaterialTheme.typography.titleSmall)
                                            Text(
                                                "${item.topic} • ${item.minutes}m",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                        StatusBadge(
                                            text = item.priority,
                                            containerColor = MaterialTheme.colorScheme.surface,
                                            contentColor = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                }
                                Spacer(Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        tt.data.forEach { g ->
                                            studyVm.addTask(
                                                title = g.topic,
                                                subject = g.subject,
                                                chapter = g.day,
                                                priority = g.priority,
                                                scheduledDate = todayDateKey(),
                                                plannedMinutes = g.minutes,
                                                dueDate = "",
                                            )
                                        }
                                        aiVm.clearTimetablePreview()
                                    },
                                    modifier = Modifier.fillMaxWidth(),
                                    shape = RoundedCornerShape(12.dp),
                                ) {
                                    Text("Import All into Planner")
                                }
                            }
                        }
                    }
                }
                is UiState.Error -> {
                    item {
                        Text(tt.message, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                    }
                }
                null -> {}
            }

            item {
                SectionHeader(
                    title = "Study Schedule",
                    subtitle = "${tasks.count { !it.completed }} pending • ${tasks.count { it.completed }} done",
                )
            }

            if (tasks.isEmpty()) {
                item {
                    EmptyStatePanel(
                        icon = Icons.Rounded.CalendarMonth,
                        title = "Your study planner is clear",
                        message = "Add chapters and targets, or tap AI Timetable to build a smart weekly plan.",
                    )
                }
            } else {
                items(tasks, key = { it.id }) { task ->
                    SaaSCard(modifier = Modifier.fillMaxWidth()) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { studyVm.toggleTaskCompleted(task) }
                                .padding(14.dp),
                        ) {
                            Icon(
                                imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                contentDescription = "Toggle task",
                                tint = if (task.completed) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp),
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = task.title,
                                    style = MaterialTheme.typography.titleSmall.copy(
                                        textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                    ),
                                )
                                Text(
                                    text = "${task.subject} • ${task.plannedMinutes}m • ${task.scheduledDate}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            StatusBadge(
                                text = task.priority,
                                containerColor = when (task.priority) {
                                    "HIGH" -> Color(0xFFFFE4E6)
                                    "LOW" -> EmeraldContainer
                                    else -> AmberContainer
                                },
                                contentColor = when (task.priority) {
                                    "HIGH" -> Color(0xFFE11D48)
                                    "LOW" -> EmeraldSuccess
                                    else -> AmberStreak
                                },
                            )
                            if (!task.completed) {
                                IconButton(onClick = { studyVm.rescheduleTaskToTomorrow(task) }) {
                                    Icon(Icons.Rounded.Schedule, contentDescription = "Reschedule to tomorrow")
                                }
                            }
                            IconButton(onClick = { studyVm.deleteTask(task.id) }) {
                                Icon(
                                    Icons.Rounded.DeleteOutline,
                                    contentDescription = "Delete task",
                                    tint = MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddSubject) {
        var name by remember { mutableStateOf("") }
        var weeklyHrs by remember { mutableStateOf("6") }
        var examDate by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAddSubject = false },
            title = { Text("Add Subject") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(value = name, onValueChange = { name = it }, label = { Text("Subject Name") }, singleLine = true)
                    OutlinedTextField(value = weeklyHrs, onValueChange = { weeklyHrs = it.filter(Char::isDigit).take(2) }, label = { Text("Weekly Target Hours") }, singleLine = true)
                    OutlinedTextField(value = examDate, onValueChange = { examDate = it }, label = { Text("Exam Date (optional, YYYY-MM-DD)") }, singleLine = true)
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (name.isNotBlank()) {
                            studyVm.addSubject(name, "#5B21B6", weeklyHrs.toIntOrNull() ?: 5, examDate)
                            showAddSubject = false
                        }
                    },
                ) { Text("Add") }
            },
            dismissButton = { TextButton(onClick = { showAddSubject = false }) { Text("Cancel") } },
        )
    }

    if (showAddTask) {
        var title by remember { mutableStateOf("") }
        var subject by remember { mutableStateOf(subjects.firstOrNull()?.name ?: "General") }
        var chapter by remember { mutableStateOf("") }
        var minutes by remember { mutableStateOf("45") }
        var priority by remember { mutableStateOf(TaskPriority.MEDIUM) }
        AlertDialog(
            onDismissRequest = { showAddTask = false },
            title = { Text("Add Study Task") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(value = title, onValueChange = { title = it }, label = { Text("Topic / Task") }, singleLine = true)
                    OutlinedTextField(value = subject, onValueChange = { subject = it }, label = { Text("Subject") }, singleLine = true)
                    OutlinedTextField(value = chapter, onValueChange = { chapter = it }, label = { Text("Chapter (optional)") }, singleLine = true)
                    OutlinedTextField(value = minutes, onValueChange = { minutes = it.filter(Char::isDigit).take(3) }, label = { Text("Planned Minutes") }, singleLine = true)
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        TaskPriority.entries.forEach { p ->
                            FilterChip(
                                selected = priority == p,
                                onClick = { priority = p },
                                label = { Text(p.label) },
                            )
                        }
                    }
                }
            },
            confirmButton = {
                Button(onClick = {
                    if (title.isNotBlank()) {
                        studyVm.addTask(title, subject, chapter, priority.wire, todayDateKey(), minutes.toIntOrNull() ?: 45, "")
                        showAddTask = false
                    }
                }) { Text("Save") }
            },
            dismissButton = { TextButton(onClick = { showAddTask = false }) { Text("Cancel") } },
        )
    }

    if (showAiPlanner) {
        var dailyHours by remember { mutableStateOf("3") }
        var goals by remember { mutableStateOf("") }
        AlertDialog(
            onDismissRequest = { showAiPlanner = false },
            title = { Text("AI Study Timetable") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        "Gemini will build a balanced 7-day plan using your subjects.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    OutlinedTextField(value = dailyHours, onValueChange = { dailyHours = it.filter(Char::isDigit).take(2) }, label = { Text("Hours available per day") }, singleLine = true)
                    OutlinedTextField(value = goals, onValueChange = { goals = it }, label = { Text("Exam dates or weak areas") }, minLines = 2)
                }
            },
            confirmButton = {
                Button(onClick = {
                    aiVm.generateStudyTimetable(
                        subjects = subjects.map { it.name },
                        dailyHours = (dailyHours.toIntOrNull() ?: 3).coerceIn(1, 14),
                        goalNotes = goals,
                    )
                    showAiPlanner = false
                }) { Text("Generate") }
            },
            dismissButton = { TextButton(onClick = { showAiPlanner = false }) { Text("Cancel") } },
        )
    }
}
