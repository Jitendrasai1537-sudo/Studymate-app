package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SessionMode
import com.example.data.model.UiState
import com.example.data.model.computeLevel
import com.example.ui.StudyMateViewModel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.components.StatusBadge
import com.example.ui.theme.AmberContainer
import com.example.ui.theme.AmberStreak
import com.example.ui.theme.EmeraldContainer
import com.example.ui.theme.EmeraldSuccess
import com.example.ui.theme.JetBrainsMonoFamily

private data class BadgeSpec(
    val title: String,
    val subtitle: String,
    val icon: ImageVector,
    val unlocked: Boolean,
)

@Composable
fun AchievementsScreen(studyVm: StudyMateViewModel) {
    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val sessionsState by studyVm.sessionsState.collectAsStateWithLifecycle()
    val notesState by studyVm.notesState.collectAsStateWithLifecycle()
    val tasksState by studyVm.tasksState.collectAsStateWithLifecycle()

    val profile = (profileState as? UiState.Success)?.data
    val sessions = (sessionsState as? UiState.Success)?.data.orEmpty()
    val notes = (notesState as? UiState.Success)?.data.orEmpty()
    val tasks = (tasksState as? UiState.Success)?.data.orEmpty()

    val points = profile?.focusPoints ?: 0L
    val streak = profile?.streakCount ?: 0L
    val (level, levelProgress) = computeLevel(points)
    val pomoCount = sessions.count { it.mode == SessionMode.POMODORO.wire }
    val completedTasks = tasks.count { it.completed }

    val badges = listOf(
        BadgeSpec("First Focus", "Complete 1 Pomodoro session", Icons.Rounded.Timer, pomoCount >= 1),
        BadgeSpec("Consistency Spark", "Reach a 3-day study streak", Icons.Rounded.LocalFireDepartment, streak >= 3),
        BadgeSpec("Deep Scholar", "Complete 10 focus sessions", Icons.Rounded.EmojiEvents, pomoCount >= 10),
        BadgeSpec("Note Collector", "Save 5 study notes", Icons.Rounded.MenuBook, notes.size >= 5),
        BadgeSpec("Task Finisher", "Complete 5 planner tasks", Icons.Rounded.CheckCircle, completedTasks >= 5),
        BadgeSpec("Century Club", "Earn 100+ Focus Points", Icons.Rounded.AutoAwesome, points >= 100),
    )

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 820.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SaaSCard(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(20.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Column {
                                Text(
                                    "LEVEL $level",
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.primary,
                                )
                                Text(
                                    "$points Focus Points",
                                    style = MaterialTheme.typography.headlineMedium.copy(fontFamily = JetBrainsMonoFamily),
                                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                                )
                            }
                            StatusBadge(
                                text = "🔥 ${streak}d streak",
                                containerColor = AmberContainer,
                                contentColor = AmberStreak,
                            )
                        }
                        Spacer(Modifier.height(12.dp))
                        LinearProgressIndicator(
                            progress = { levelProgress },
                            modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(50)),
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            "${250 - (points % 250)} pts to Level ${level + 1} • Consistency beats cramming!",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                        )
                    }
                }
            }

            item {
                SectionHeader(
                    title = "Achievement Badges",
                    subtitle = "${badges.count { it.unlocked }} of ${badges.size} unlocked",
                )
            }

            items(badges) { b ->
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(if (b.unlocked) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = if (b.unlocked) b.icon else Icons.Rounded.Lock,
                                contentDescription = null,
                                tint = if (b.unlocked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        Spacer(Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(b.title, style = MaterialTheme.typography.titleSmall)
                            Text(b.subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (b.unlocked) {
                            StatusBadge("Unlocked", EmeraldContainer, EmeraldSuccess)
                        }
                    }
                }
            }
        }
    }
}
