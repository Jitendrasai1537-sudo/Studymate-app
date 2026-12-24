package com.example.ui.screens

import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SessionMode
import com.example.data.model.UiState
import com.example.data.model.formatDurationHms
import com.example.data.model.todayDateKey
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.JetBrainsMonoFamily

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun FocusTimerScreen(studyVm: StudyMateViewModel) {
    val pomodoro by studyVm.pomodoro.collectAsStateWithLifecycle()
    val subjectsState by studyVm.subjectsState.collectAsStateWithLifecycle()
    val sessionsState by studyVm.sessionsState.collectAsStateWithLifecycle()

    val subjectNames = remember(subjectsState) {
        val loaded = (subjectsState as? UiState.Success)?.data?.map { it.name }.orEmpty()
        (listOf("General", "Mathematics", "Physics", "Chemistry", "English") + loaded).distinct()
    }
    val todaySessions = remember(sessionsState) {
        val today = todayDateKey()
        (sessionsState as? UiState.Success)?.data.orEmpty()
            .filter { it.dateKey == today && it.mode != SessionMode.STOPWATCH.wire }
    }

    var showCustomDialog by remember { mutableStateOf(false) }
    var customMinutesText by remember { mutableStateOf((pomodoro.totalSeconds / 60L).toString()) }

    val progress = if (pomodoro.totalSeconds > 0) {
        1f - (pomodoro.remainingSeconds.toFloat() / pomodoro.totalSeconds.toFloat())
    } else 0f

    val primaryColor = MaterialTheme.colorScheme.primary
    val secondaryColor = MaterialTheme.colorScheme.secondary
    val trackColor = MaterialTheme.colorScheme.surfaceContainerHigh

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(20.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            listOf(
                                SessionMode.POMODORO to "Focus",
                                SessionMode.SHORT_BREAK to "Short",
                                SessionMode.LONG_BREAK to "Long",
                            ).forEach { (mode, label) ->
                                FilterChip(
                                    selected = pomodoro.mode == mode,
                                    onClick = { studyVm.selectPomodoroMode(mode) },
                                    label = { Text(label) },
                                    modifier = Modifier.weight(1f).height(48.dp),
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Box(
                            contentAlignment = Alignment.Center,
                            modifier = Modifier.size(236.dp),
                        ) {
                            Canvas(modifier = Modifier.fillMaxSize()) {
                                val strokeWidth = 16.dp.toPx()
                                drawArc(
                                    color = trackColor,
                                    startAngle = -90f,
                                    sweepAngle = 360f,
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                )
                                drawArc(
                                    brush = Brush.sweepGradient(listOf(primaryColor, secondaryColor, primaryColor)),
                                    startAngle = -90f,
                                    sweepAngle = (progress * 360f).coerceIn(0f, 360f),
                                    useCenter = false,
                                    style = Stroke(width = strokeWidth, cap = StrokeCap.Round),
                                )
                            }
                            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                StatusBadge(
                                    text = pomodoro.mode.label.uppercase(),
                                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                                    contentColor = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.height(8.dp))
                                Text(
                                    text = formatDurationHms(pomodoro.remainingSeconds),
                                    style = MaterialTheme.typography.displayLarge.copy(
                                        fontFamily = JetBrainsMonoFamily,
                                        fontWeight = FontWeight.Bold,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface,
                                    modifier = Modifier.testTag("pomodoro_countdown"),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = pomodoro.selectedSubject,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }

                        Spacer(Modifier.height(24.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(
                                onClick = { studyVm.resetPomodoro() },
                                modifier = Modifier.size(52.dp).testTag("pomodoro_reset_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset timer")
                            }

                            Button(
                                onClick = { studyVm.startOrPausePomodoro() },
                                shape = RoundedCornerShape(18.dp),
                                contentPadding = PaddingValues(horizontal = 28.dp, vertical = 14.dp),
                                modifier = Modifier.height(54.dp).testTag("pomodoro_play_pause_button"),
                            ) {
                                Icon(
                                    imageVector = if (pomodoro.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (pomodoro.running) "Pause" else "Start",
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(
                                    text = if (pomodoro.running) "Pause" else "Start Focus",
                                    style = MaterialTheme.typography.titleMedium,
                                )
                            }

                            FilledTonalIconButton(
                                onClick = {
                                    customMinutesText = (pomodoro.totalSeconds / 60L).toString()
                                    showCustomDialog = true
                                },
                                modifier = Modifier.size(52.dp).testTag("pomodoro_custom_button"),
                            ) {
                                Icon(Icons.Rounded.Tune, contentDescription = "Custom timer length")
                            }
                        }

                        Spacer(Modifier.height(16.dp))

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text("Auto-transition", style = MaterialTheme.typography.titleSmall)
                                Text(
                                    "Switch automatically between focus & breaks",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Switch(
                                checked = pomodoro.autoTransition,
                                onCheckedChange = { studyVm.toggleAutoTransition(it) },
                            )
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Select Subject", subtitle = "Tag this session for accurate analytics")
                        Spacer(Modifier.height(10.dp))
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(4.dp),
                        ) {
                            subjectNames.forEach { name ->
                                FilterChip(
                                    selected = pomodoro.selectedSubject == name,
                                    onClick = { studyVm.selectPomodoroSubject(name) },
                                    label = { Text(name) },
                                )
                            }
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Today's Focus History",
                            subtitle = "${todaySessions.count { it.mode == SessionMode.POMODORO.wire }} focus sessions completed today",
                        )
                        Spacer(Modifier.height(8.dp))
                        if (todaySessions.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.History,
                                title = "No focus sessions yet today",
                                message = "Complete your first Pomodoro session to earn Focus Points and build your streak.",
                            )
                        } else {
                            todaySessions.forEach { s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(s.subject, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            SessionMode.fromWire(s.mode).label,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Row(verticalAlignment = Alignment.CenterVertically) {
                                        Text(
                                            formatDurationHms(s.durationSeconds),
                                            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        )
                                        if (s.pointsEarned > 0) {
                                            Spacer(Modifier.width(8.dp))
                                            StatusBadge(
                                                text = "+${s.pointsEarned} pts",
                                                containerColor = MaterialTheme.colorScheme.primaryContainer,
                                                contentColor = MaterialTheme.colorScheme.primary,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showCustomDialog) {
        AlertDialog(
            onDismissRequest = { showCustomDialog = false },
            title = { Text("Custom Focus Duration") },
            text = {
                OutlinedTextField(
                    value = customMinutesText,
                    onValueChange = { customMinutesText = it.filter(Char::isDigit).take(3) },
                    label = { Text("Minutes (5 – 120)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                )
            },
            confirmButton = {
                Button(onClick = {
                    val mins = customMinutesText.toIntOrNull() ?: 25
                    studyVm.setCustomPomodoroMinutes(mins)
                    showCustomDialog = false
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { showCustomDialog = false }) { Text("Cancel") }
            },
        )
    }
}
