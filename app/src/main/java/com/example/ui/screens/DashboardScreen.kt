package com.example.ui.screens

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.RadioButtonUnchecked
import androidx.compose.material.icons.rounded.Schedule
import androidx.compose.material.icons.rounded.Stars
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.model.NavSection
import com.example.data.model.SessionMode
import com.example.data.model.UiState
import com.example.data.model.dateKeyDaysAgo
import com.example.data.model.formatHoursCompact
import com.example.data.model.shortDayLabel
import com.example.data.model.todayDateKey
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.MetricStatCard
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyInfo
import kotlinx.coroutines.delay
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@Composable
fun DashboardScreen(
    studyVm: StudyMateViewModel,
    fallbackName: String,
) {
    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val sessionsState by studyVm.sessionsState.collectAsStateWithLifecycle()
    val tasksState by studyVm.tasksState.collectAsStateWithLifecycle()
    val remindersState by studyVm.remindersState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()
    val reminders = (remindersState as? UiState.Success)?.data.orEmpty()

    var nowText by remember { mutableStateOf("") }
    var dateText by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        val timeFmt = SimpleDateFormat("hh:mm a", Locale.US)
        val dateFmt = SimpleDateFormat("EEEE, MMM d", Locale.US)
        while (true) {
            val now = Date()
            nowText = timeFmt.format(now)
            dateText = dateFmt.format(now)
            delay(30_000L)
        }
    }

    val today = remember { todayDateKey() }
    val focusSessions = remember(sessions) {
        sessions.filter { it.mode == SessionMode.POMODORO.wire || it.mode == SessionMode.STOPWATCH.wire }
    }
    val todaySeconds = remember(focusSessions, today) {
        focusSessions.filter { it.dateKey == today }.sumOf { it.durationSeconds }
    }
    val totalSeconds = remember(focusSessions) { focusSessions.sumOf { it.durationSeconds } }
    val pomodoroCount = remember(sessions) { sessions.count { it.mode == SessionMode.POMODORO.wire } }
    val dailyGoalMin = (profile?.dailyGoalMinutes ?: 120L).coerceAtLeast(15L)
    val goalProgress = ((todaySeconds / 60f) / dailyGoalMin.toFloat()).coerceIn(0f, 1f)

    val weekDays = remember { (6 downTo 0).map { dateKeyDaysAgo(it) } }
    val weekLabels = remember(weekDays) { weekDays.map { shortDayLabel(it) } }
    val weekMinutes = remember(focusSessions, weekDays) {
        weekDays.map { dk ->
            focusSessions.filter { it.dateKey == dk }.sumOf { it.durationSeconds } / 60f
        }
    }

    val todayTasks = remember(tasks, today) {
        tasks.filter { it.scheduledDate == today || !it.completed }.take(4)
    }
    val upcomingReminders = remember(reminders) {
        reminders.filter { it.enabled }.take(3)
    }

    val firstName = (profile?.displayName ?: fallbackName).trim().substringBefore(" ").ifBlank { "Student" }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 960.dp),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            // Hero welcome banner with generated illustration
            item {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    shadowElevation = 2.dp,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Box(modifier = Modifier.fillMaxWidth().height(198.dp)) {
                        Image(
                            painter = painterResource(id = R.drawable.img_study_hero_1798088982241),
                            contentDescription = "Study desk hero banner",
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                        )
                        Box(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(
                                    Brush.horizontalGradient(
                                        listOf(
                                            Color(0xFF2E1065).copy(alpha = 0.88f),
                                            Color(0xFF5B21B6).copy(alpha = 0.60f),
                                            Color.Transparent,
                                        ),
                                    ),
                                ),
                        )
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(20.dp),
                            verticalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column {
                                Text(
                                    text = "$dateText • $nowText",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = Color(0xFFDDD6FE),
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "Welcome back, $firstName",
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = Color.White,
                                )
                                Spacer(Modifier.height(4.dp))
                                Text(
                                    text = "${todaySeconds / 60L} / $dailyGoalMin min studied today",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = Color(0xFFEDE9FE),
                                )
                            }

                            Column {
                                LinearProgressIndicator(
                                    progress = { goalProgress },
                                    color = Color(0xFFFDE68A),
                                    trackColor = Color.White.copy(alpha = 0.28f),
                                    modifier = Modifier
                                        .fillMaxWidth(0.7f)
                                        .height(6.dp)
                                        .clip(RoundedCornerShape(50)),
                                )
                                Spacer(Modifier.height(12.dp))
                                Button(
                                    onClick = { studyVm.navigateTo(NavSection.FOCUS_TIMER) },
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = Color.White,
                                        contentColor = Color(0xFF4C1D95),
                                    ),
                                    contentPadding = PaddingValues(horizontal = 18.dp, vertical = 10.dp),
                                    modifier = Modifier.height(48.dp).testTag("start_studying_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PlayArrow,
                                        contentDescription = null,
                                        modifier = Modifier.size(20.dp),
                                    )
                                    Spacer(Modifier.width(6.dp))
                                    Text(
                                        text = "Start Studying",
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // 2x2 Metrics Grid
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricStatCard(
                            title = "Total Study",
                            value = formatHoursCompact(totalSeconds),
                            subtitle = "${todaySeconds / 60L}m today",
                            icon = Icons.Rounded.Schedule,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Pomodoros",
                            value = "$pomodoroCount",
                            subtitle = "Completed sessions",
                            icon = Icons.Rounded.Timer,
                            iconTint = SkyInfo,
                            iconBg = SkyContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.fillMaxWidth()) {
                        MetricStatCard(
                            title = "Study Streak",
                            value = "${profile?.streakCount ?: 0L}d",
                            subtitle = "Keep consistency!",
                            icon = Icons.Rounded.LocalFireDepartment,
                            iconTint = AmberStreak,
                            iconBg = AmberContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Focus Points",
                            value = "${profile?.focusPoints ?: 0L}",
                            subtitle = "Earn via focus",
                            icon = Icons.Rounded.Stars,
                            iconTint = EmeraldSuccess,
                            iconBg = EmeraldContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // Quick AI shortcuts
            item {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    SaaSCard(
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        modifier = Modifier
                            .weight(1f)
                            .clickable { studyVm.navigateTo(NavSection.AI_ASSISTANT) }
                            .testTag("quick_ai_assistant_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "AI Tutor",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                                Text(
                                    text = "EN & తెలుగు help",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                )
                            }
                        }
                    }

                    SaaSCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { studyVm.navigateTo(NavSection.DOCUMENT_AI) }
                            .testTag("quick_doc_ai_card"),
                    ) {
                        Row(
                            modifier = Modifier.padding(14.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Description,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.secondary,
                                modifier = Modifier.size(22.dp),
                            )
                            Spacer(Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = "Document AI",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Text(
                                    text = "PDF summaries & MCQs",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                }
            }

            // Weekly Study Progress Chart
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Weekly Study Progress",
                            subtitle = "Actual focused minutes over the last 7 days",
                            trailing = {
                                TextButton(onClick = { studyVm.navigateTo(NavSection.ANALYTICS) }) {
                                    Text("Analytics")
                                }
                            },
                        )
                        Spacer(Modifier.height(12.dp))
                        if (sessionsState is UiState.Loading) {
                            Box(
                                modifier = Modifier.fillMaxWidth().height(120.dp),
                                contentAlignment = Alignment.Center,
                            ) {
                                CircularProgressIndicator(modifier = Modifier.size(28.dp))
                            }
                        } else {
                            WeeklyBarChart(labels = weekLabels, valuesMinutes = weekMinutes)
                        }
                    }
                }
            }

            // Today's Tasks
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Today's Tasks",
                            subtitle = "${tasks.count { it.completed }} of ${tasks.size} completed",
                            trailing = {
                                TextButton(onClick = { studyVm.navigateTo(NavSection.PLANNER) }) {
                                    Text("Open Planner")
                                }
                            },
                        )
                        Spacer(Modifier.height(8.dp))
                        if (todayTasks.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.CheckCircle,
                                title = "No tasks scheduled yet",
                                message = "Plan your subjects and chapters in Study Planner or generate one with AI.",
                            )
                        } else {
                            todayTasks.forEach { task ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .clickable { studyVm.toggleTaskCompleted(task) }
                                        .padding(vertical = 8.dp),
                                ) {
                                    Icon(
                                        imageVector = if (task.completed) Icons.Rounded.CheckCircle else Icons.Rounded.RadioButtonUnchecked,
                                        contentDescription = if (task.completed) "Completed" else "Pending",
                                        tint = if (task.completed) EmeraldSuccess else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(22.dp),
                                    )
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = task.title,
                                            style = MaterialTheme.typography.bodyMedium.copy(
                                                textDecoration = if (task.completed) TextDecoration.LineThrough else TextDecoration.None,
                                            ),
                                            color = if (task.completed) MaterialTheme.colorScheme.onSurfaceVariant else MaterialTheme.colorScheme.onSurface,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                        )
                                        Text(
                                            text = "${task.subject} • ${task.plannedMinutes}m",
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
                                }
                            }
                        }
                    }
                }
            }

            // Upcoming Reminders
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Upcoming Reminders",
                            trailing = {
                                TextButton(onClick = { studyVm.navigateTo(NavSection.REMINDERS) }) {
                                    Text("Manage")
                                }
                            },
                        )
                        Spacer(Modifier.height(6.dp))
                        if (upcomingReminders.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.NotificationsActive,
                                title = "No active reminders",
                                message = "Schedule daily study alerts, exam countdowns, and break nudges.",
                            )
                        } else {
                            upcomingReminders.forEach { reminder ->
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .size(36.dp)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(MaterialTheme.colorScheme.primaryContainer),
                                        contentAlignment = Alignment.Center,
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.NotificationsActive,
                                            contentDescription = null,
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp),
                                        )
                                    }
                                    Spacer(Modifier.width(10.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = reminder.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = MaterialTheme.colorScheme.onSurface,
                                        )
                                        Text(
                                            text = "${reminder.category} • ${if (reminder.repeatDaily) "Daily" else reminder.dateKey.ifBlank { "Once" }}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        text = reminder.timeLabel,
                                        style = MaterialTheme.typography.titleSmall.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item { Spacer(Modifier.height(12.dp)) }
        }
    }
}
