package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.firebase.configureAppCheck
import com.example.data.model.ThemeMode
import com.example.data.model.UiState
import com.example.data.repository.AiStorageRepository
import com.example.data.repository.FirestoreAiChatDataSource
import com.example.data.repository.FirestoreStudyDataSource
import com.example.data.repository.LocalAiChatDataSource
import com.example.data.repository.LocalStudyDataSource
import com.example.data.repository.LocalStudyStore
import com.example.data.repository.StudyRepository
import com.example.ui.AiViewModel
import com.example.ui.AppShell
import com.example.ui.StudyMateViewModel
import com.example.ui.theme.StudyMateTheme
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Configure Firebase App Check with launch intent before UI, ViewModels, or Firebase calls.
        configureAppCheck(this, intent)
        enableEdgeToEdge()
        setContent {
            StudyMateRoot()
        }
    }
}

@Composable
private fun StudyMateRoot() {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    val sessionKey = user?.uid ?: "local_guest"
    val displayName = user?.displayName ?: user?.email?.substringBefore("@") ?: "Student"
    val email = user?.email.orEmpty()
    val appContext = LocalContext.current.applicationContext

    // Always enter the full app immediately without forcing login.
    // Firestore is strictly only instantiated when signed in with Google.
    val localStore = remember(appContext) { LocalStudyStore(appContext) }
    key(sessionKey) {
        val studyVm: StudyMateViewModel = viewModel(
            key = "study_$sessionKey",
            factory = viewModelFactory {
                initializer {
                    val dataSource = if (user != null) {
                        FirestoreStudyDataSource(StudyRepository(appContext))
                    } else {
                        LocalStudyDataSource(localStore)
                    }
                    StudyMateViewModel(
                        userId = sessionKey,
                        userName = displayName,
                        userEmail = email,
                        repository = dataSource,
                        appContext = appContext,
                    )
                }
            },
        )
        val aiVm: AiViewModel = viewModel(
            key = "ai_$sessionKey",
            factory = viewModelFactory {
                initializer {
                    val aiDataSource = if (user != null) {
                        FirestoreAiChatDataSource(AiStorageRepository(appContext))
                    } else {
                        LocalAiChatDataSource(localStore)
                    }
                    AiViewModel(
                        userId = sessionKey,
                        storageRepo = aiDataSource,
                    )
                }
            },
        )

        val profileState by studyVm.profileState.collectAsStateWithLifecycle()
        val themeMode = ThemeMode.fromWire((profileState as? UiState.Success)?.data?.darkThemeMode)
        val useDark = when (themeMode) {
            ThemeMode.LIGHT -> false
            ThemeMode.DARK -> true
            ThemeMode.SYSTEM -> isSystemInDarkTheme()
        }

        StudyMateTheme(darkTheme = useDark) {
            AppShell(
                studyVm = studyVm,
                aiVm = aiVm,
                userDisplayName = displayName,
                userEmail = email,
            )
        }
    }
}
