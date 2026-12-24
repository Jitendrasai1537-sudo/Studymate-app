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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.firebase.onGoogleSignInClicked
import com.example.data.firebase.signOutUser
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.ui.StudyMateViewModel
import com.example.ui.components.SaaSCard
import com.example.ui.components.SectionHeader

@Composable
fun SettingsScreen(
    studyVm: StudyMateViewModel,
    fallbackName: String,
    email: String,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val currentTheme = ThemeMode.fromWire(profile?.darkThemeMode)
    val isSignedIn = studyVm.isCloudBacked

    var signInLoading by remember { mutableStateOf(false) }
    var nameText by remember(profile?.displayName) {
        mutableStateOf(profile?.displayName ?: fallbackName)
    }
    var goalText by remember(profile?.dailyGoalMinutes) {
        mutableStateOf((profile?.dailyGoalMinutes ?: 120L).toString())
    }
    var pomoText by remember(profile?.pomodoroMinutes) {
        mutableStateOf((profile?.pomodoroMinutes ?: 25L).toString())
    }
    var shortText by remember(profile?.shortBreakMinutes) {
        mutableStateOf((profile?.shortBreakMinutes ?: 5L).toString())
    }
    var longText by remember(profile?.longBreakMinutes) {
        mutableStateOf((profile?.longBreakMinutes ?: 15L).toString())
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.fillMaxSize().widthIn(max = 760.dp),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Box(
                                modifier = Modifier
                                    .size(54.dp)
                                    .clip(CircleShape)
                                    .background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Text(
                                    (profile?.displayName ?: fallbackName).trim().take(1).uppercase().ifEmpty { "S" },
                                    style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onPrimary,
                                )
                            }
                            Spacer(Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(profile?.displayName ?: fallbackName, style = MaterialTheme.typography.titleLarge)
                                Text(
                                    text = if (isSignedIn) {
                                        email.ifBlank { "Google Cloud Sync active" }
                                    } else {
                                        "Using on-device mode (no login needed)"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                            Icon(
                                imageVector = if (isSignedIn) Icons.Rounded.CloudDone else Icons.Rounded.CloudSync,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (!isSignedIn) {
                            Spacer(Modifier.height(14.dp))
                            Text(
                                "Your study data is saved on this device. Optionally sign in with Google to back up and sync across devices.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            Spacer(Modifier.height(10.dp))
                            Button(
                                onClick = {
                                    signInLoading = true
                                    onGoogleSignInClicked(
                                        context = context,
                                        credentialManager = credentialManager,
                                        onAuthSuccess = {
                                            signInLoading = false
                                            studyVm.emitNotice("Signed in! Cloud sync enabled.")
                                        },
                                        onAuthError = { msg ->
                                            signInLoading = false
                                            studyVm.emitNotice(msg)
                                        },
                                        scope = scope,
                                        onAuthCancelled = { signInLoading = false },
                                    )
                                },
                                enabled = !signInLoading,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_google_sign_in_button"),
                            ) {
                                if (signInLoading) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(18.dp),
                                        strokeWidth = 2.dp,
                                        color = MaterialTheme.colorScheme.onPrimary,
                                    )
                                    Spacer(Modifier.width(8.dp))
                                    Text("Signing in...")
                                } else {
                                    Text("Sign in with Google to Sync")
                                }
                            }
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        SectionHeader(title = "Appearance", subtitle = "Choose light, dark, or system theme")
                        Spacer(Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            ThemeMode.entries.forEach { mode ->
                                FilterChip(
                                    selected = currentTheme == mode,
                                    onClick = { studyVm.setThemeMode(mode) },
                                    label = { Text(mode.label) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                        }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        SectionHeader(title = "Profile, Goals & Timer Defaults")
                        OutlinedTextField(
                            value = nameText,
                            onValueChange = { nameText = it.take(80) },
                            label = { Text("Display Name") },
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth(),
                        )
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = goalText,
                                onValueChange = { goalText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Daily Goal (min)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = pomoText,
                                onValueChange = { pomoText = it.filter(Char::isDigit).take(3) },
                                label = { Text("Focus (min)") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            OutlinedTextField(
                                value = shortText,
                                onValueChange = { shortText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Short Break") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                            OutlinedTextField(
                                value = longText,
                                onValueChange = { longText = it.filter(Char::isDigit).take(2) },
                                label = { Text("Long Break") },
                                singleLine = true,
                                modifier = Modifier.weight(1f),
                            )
                        }
                        Button(
                            onClick = {
                                studyVm.updateProfileSettings(
                                    mapOf(
                                        "displayName" to nameText.trim().ifBlank { "Student" },
                                        "dailyGoalMinutes" to (goalText.toIntOrNull() ?: 120).coerceIn(15, 720),
                                        "pomodoroMinutes" to (pomoText.toIntOrNull() ?: 25).coerceIn(5, 120),
                                        "shortBreakMinutes" to (shortText.toIntOrNull() ?: 5).coerceIn(1, 60),
                                        "longBreakMinutes" to (longText.toIntOrNull() ?: 15).coerceIn(5, 90),
                                    ),
                                )
                            },
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_settings_button"),
                        ) { Text("Save Settings") }
                    }
                }
            }

            item {
                SaaSCard(modifier = Modifier.fillMaxWidth()) {
                    Column(modifier = Modifier.padding(18.dp)) {
                        SectionHeader(title = "Alerts & Sound")
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Completion sound chime", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = profile?.soundEnabled ?: true,
                                onCheckedChange = { studyVm.updateProfileSettings(mapOf("soundEnabled" to it)) },
                            )
                        }
                        Spacer(Modifier.height(8.dp))
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Study & break notifications", style = MaterialTheme.typography.bodyLarge)
                            Switch(
                                checked = profile?.notificationsEnabled ?: true,
                                onCheckedChange = { studyVm.updateProfileSettings(mapOf("notificationsEnabled" to it)) },
                            )
                        }
                    }
                }
            }

            if (isSignedIn) {
                item {
                    Button(
                        onClick = { signOutUser(credentialManager, scope) },
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.errorContainer,
                            contentColor = MaterialTheme.colorScheme.onErrorContainer,
                        ),
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null)
                        Spacer(Modifier.width(8.dp))
                        Text("Sign Out (Switch to On-Device Mode)", style = MaterialTheme.typography.titleSmall)
                    }
                }
            }
        }
    }
}
