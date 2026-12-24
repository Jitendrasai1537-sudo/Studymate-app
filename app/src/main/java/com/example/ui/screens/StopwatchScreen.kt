package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Save
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.SessionMode
import com.example.data.model.UiState
import com.example.data.model.formatDurationHms
import com.example.ui.StudyMateViewModel
import com.example.ui.components.EmptyStatePanel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader
import com.example.ui.theme.JetBrainsMonoFamily
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun StopwatchScreen(studyVm: StudyMateViewModel) {
    val sw by studyVm.stopwatch.collectAsStateWithLifecycle()
    val subjectsState by studyVm.subjectsState.collectAsStateWithLifecycle()
    val sessionsState by studyVm.sessionsState.collectAsStateWithLifecycle()

    val subjectNames = remember(subjectsState) {
        val loaded = (subjectsState as? UiState.Success)?.data?.map { it.name }.orEmpty()
        (listOf("General", "Mathematics", "Physics", "Chemistry", "English") + loaded).distinct()
    }
    val savedStopwatchSessions = remember(sessionsState) {
        (sessionsState as? UiState.Success)?.data.orEmpty()
            .filter { it.mode == SessionMode.STOPWATCH.wire }
            .take(10)
    }

    val elapsedSeconds = sw.elapsedMillis / 1000L
    val hrs = elapsedSeconds / 3600L
    val mins = (elapsedSeconds % 3600L) / 60L
    val secs = elapsedSeconds % 60L
    val tenths = (sw.elapsedMillis % 1000L) / 100L
    val formatted = String.format(Locale.US, "%02d:%02d:%02d.%d", hrs, mins, secs, tenths)

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 720.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.fillMaxWidth().padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        Text(
                            text = "ELAPSED STUDY TIME",
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Spacer(Modifier.height(10.dp))
                        Text(
                            text = formatted,
                            style = MaterialTheme.typography.displayLarge.copy(
                                fontFamily = JetBrainsMonoFamily,
                                fontWeight = FontWeight.Bold,
                            ),
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.testTag("stopwatch_display"),
                        )
                        Spacer(Modifier.height(4.dp))
                        Text(
                            text = "Subject: ${sw.selectedSubject}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Spacer(Modifier.height(22.dp))

                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            FilledTonalIconButton(
                                onClick = { studyVm.resetStopwatch() },
                                modifier = Modifier.height(50.dp).width(50.dp).testTag("stopwatch_reset_button"),
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Reset stopwatch")
                            }

                            Button(
                                onClick = { studyVm.startOrPauseStopwatch() },
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(52.dp).testTag("stopwatch_play_pause_button"),
                                contentPadding = PaddingValues(horizontal = 24.dp),
                            ) {
                                Icon(
                                    imageVector = if (sw.running) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                    contentDescription = if (sw.running) "Pause" else "Start",
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(if (sw.running) "Pause" else if (sw.elapsedMillis > 0L) "Resume" else "Start")
                            }

                            OutlinedButton(
                                onClick = { studyVm.recordLap() },
                                enabled = sw.elapsedMillis > 0L,
                                shape = RoundedCornerShape(16.dp),
                                modifier = Modifier.height(52.dp).testTag("stopwatch_lap_button"),
                            ) {
                                Icon(Icons.Rounded.Flag, contentDescription = null)
                                Spacer(Modifier.width(6.dp))
                                Text("Lap")
                            }
                        }

                        Spacer(Modifier.height(14.dp))

                        FilledTonalButton(
                            onClick = { studyVm.saveStopwatchSession() },
                            enabled = sw.elapsedMillis >= 10_000L,
                            shape = RoundedCornerShape(14.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("stopwatch_save_button"),
                        ) {
                            Icon(Icons.Rounded.Save, contentDescription = null)
                            Spacer(Modifier.width(8.dp))
                            Text("Save Completed Session")
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Study Subject")
                        Spacer(Modifier.height(8.dp))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            subjectNames.forEach { name ->
                                FilterChip(
                                    selected = sw.selectedSubject == name,
                                    onClick = { studyVm.selectStopwatchSubject(name) },
                                    label = { Text(name) },
                                )
                            }
                        }
                    }
                }
            }

            if (sw.laps.isNotEmpty()) {
                item {
                    SaaSCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            SectionHeader(title = "Recorded Laps", subtitle = "${sw.laps.size} lap(s)")
                            Spacer(Modifier.height(8.dp))
                            sw.laps.forEachIndexed { idx, lapMs ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                ) {
                                    Text("Lap ${sw.laps.size - idx}", style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        formatDurationHms(lapMs / 1000L),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                                if (idx < sw.laps.lastIndex) {
                                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                                }
                            }
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(16.dp)) {
                        SectionHeader(title = "Saved Stopwatch Sessions")
                        Spacer(Modifier.height(8.dp))
                        if (savedStopwatchSessions.isEmpty()) {
                            EmptyStatePanel(
                                icon = Icons.Rounded.History,
                                title = "No saved sessions yet",
                                message = "Time your self-study or revision and tap Save Completed Session.",
                            )
                        } else {
                            savedStopwatchSessions.forEach { s ->
                                Row(
                                    modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically,
                                ) {
                                    Column {
                                        Text(s.subject, style = MaterialTheme.typography.titleSmall)
                                        Text(
                                            "${s.dateKey} • ${s.lapCount} lap(s)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    Text(
                                        formatDurationHms(s.durationSeconds),
                                        style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFamily),
                                        color = MaterialTheme.colorScheme.primary,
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
