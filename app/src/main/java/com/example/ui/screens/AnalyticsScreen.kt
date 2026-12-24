package com.example.ui.screens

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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.TrendingUp
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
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
import com.example.ui.components.TrendLineChart
import com.example.ui.components.WeeklyBarChart
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily
import com.example.ui.theme.SkyContainer
import com.example.ui.theme.SkyInfo

@Composable
fun AnalyticsScreen(studyVm: StudyMateViewModel) {
    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val sessionsState by studyVm.sessionsState.collectAsStateWithLifecycle()
    val tasksState by studyVm.tasksState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    val focusSessions = remember(sessions) {
        sessions.filter { it.mode == SessionMode.POMODORO.wire || it.mode == SessionMode.STOPWATCH.wire }
    }
    val today = remember { todayDateKey() }
    val todaySec = remember(focusSessions, today) { focusSessions.filter { it.dateKey == today }.sumOf { it.durationSeconds } }
    val last7Keys = remember { (6 downTo 0).map { dateKeyDaysAgo(it) } }
    val last30Keys = remember { (29 downTo 0).map { dateKeyDaysAgo(it) }.toSet() }
    val weekSec = remember(focusSessions, last7Keys) { focusSessions.filter { it.dateKey in last7Keys }.sumOf { it.durationSeconds } }
    val monthSec = remember(focusSessions, last30Keys) { focusSessions.filter { it.dateKey in last30Keys }.sumOf { it.durationSeconds } }

    val weekLabels = remember(last7Keys) { last7Keys.map { shortDayLabel(it) } }
    val weekMinutes = remember(focusSessions, last7Keys) {
        last7Keys.map { dk -> focusSessions.filter { it.dateKey == dk }.sumOf { it.durationSeconds } / 60f }
    }

    val plannedMin = remember(tasks) { tasks.sumOf { it.plannedMinutes }.coerceAtLeast(1L) }
    val actualMin = remember(focusSessions) { focusSessions.sumOf { it.durationSeconds } / 60L }

    val subjectBreakdown = remember(focusSessions) {
        focusSessions.groupBy { it.subject }
            .mapValues { (_, list) -> list.sumOf { it.durationSeconds } }
            .entries
            .sortedByDescending { it.value }
    }
    val maxSubjectSec = (subjectBreakdown.firstOrNull()?.value ?: 60L).coerceAtLeast(60L)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 900.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MetricStatCard(
                            title = "Today",
                            value = formatHoursCompact(todaySec),
                            subtitle = "Goal: ${profile?.dailyGoalMinutes ?: 120L}m",
                            icon = Icons.Rounded.Timer,
                            iconTint = MaterialTheme.colorScheme.primary,
                            iconBg = MaterialTheme.colorScheme.primaryContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "This Week",
                            value = formatHoursCompact(weekSec),
                            subtitle = "Last 7 days",
                            icon = Icons.Rounded.TrendingUp,
                            iconTint = EmeraldSuccess,
                            iconBg = EmeraldContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        MetricStatCard(
                            title = "This Month",
                            value = formatHoursCompact(monthSec),
                            subtitle = "Last 30 days",
                            icon = Icons.Rounded.CalendarMonth,
                            iconTint = SkyInfo,
                            iconBg = SkyContainer,
                            modifier = Modifier.weight(1f),
                        )
                        MetricStatCard(
                            title = "Streak",
                            value = "${profile?.streakCount ?: 0L}d",
                            subtitle = "${focusSessions.count { it.mode == SessionMode.POMODORO.wire }} Pomodoros",
                            icon = Icons.Rounded.LocalFireDepartment,
                            iconTint = AmberStreak,
                            iconBg = AmberContainer,
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Weekly Study Bar Chart", subtitle = "Minutes focused per day")
                        Spacer(Modifier.height(12.dp))
                        WeeklyBarChart(labels = weekLabels, valuesMinutes = weekMinutes)
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Consistency Trend", subtitle = "7-day focus momentum")
                        Spacer(Modifier.height(12.dp))
                        TrendLineChart(labels = weekLabels, values = weekMinutes)
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(
                            title = "Planned vs Actual",
                            subtitle = "$actualMin min studied vs $plannedMin min planned",
                        )
                        Spacer(Modifier.height(12.dp))
                        val ratio = (actualMin.toFloat() / plannedMin.toFloat()).coerceIn(0f, 1f)
                        LinearProgressIndicator(
                            progress = { ratio },
                            modifier = Modifier.fillMaxWidth().height(12.dp).clip(RoundedCornerShape(50)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = "${(ratio * 100).toInt()}% of planned study time completed",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Subject-wise Duration")
                        Spacer(Modifier.height(10.dp))
                        if (subjectBreakdown.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.BarChart,
                                title = "No subject stats yet",
                                message = "Complete Pomodoro or Stopwatch sessions to see your time distribution.",
                            )
                        } else {
                            subjectBreakdown.forEach { (subject, sec) ->
                                Column(modifier = Modifier.padding(vertical = 6.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                    ) {
                                        Text(subject, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            formatHoursCompact(sec),
                                            style = MaterialTheme.typography.labelLarge.copy(fontFamily = JetBrainsMonoFamily),
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                    }
                                    Spacer(Modifier.height(4.dp))
                                    LinearProgressIndicator(
                                        progress = { (sec.toFloat() / maxSubjectSec.toFloat()).coerceIn(0.05f, 1f) },
                                        modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(50)),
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
