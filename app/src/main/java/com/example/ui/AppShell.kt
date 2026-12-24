package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.AccessAlarm
import androidx.compose.material.icons.outlined.AutoAwesome
import androidx.compose.material.icons.outlined.BarChart
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.EmojiEvents
import androidx.compose.material.icons.outlined.MenuBook
import androidx.compose.material.icons.outlined.NotificationsActive
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Timer
import androidx.compose.material.icons.outlined.WorkspacePremium
import androidx.compose.material.icons.rounded.AccessAlarm
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.MenuBook
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Timer
import androidx.compose.material.icons.rounded.WorkspacePremium
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.model.NavSection
import com.example.data.model.PlanTier
import com.example.data.model.UiState
import com.example.ui.screens.AchievementsScreen
import com.example.ui.screens.AiAssistantScreen
import com.example.ui.screens.AnalyticsScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.DocumentAiScreen
import com.example.ui.screens.FocusTimerScreen
import com.example.ui.screens.NotesScreen
import com.example.ui.screens.PlannerScreen
import com.example.ui.screens.RemindersScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.StopwatchScreen
import com.example.ui.screens.SubscriptionScreen
import kotlinx.coroutines.launch

private data class NavMeta(
    val section: NavSection,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
)

private val allNavItems = listOf(
    NavMeta(NavSection.DASHBOARD, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavMeta(NavSection.FOCUS_TIMER, Icons.Rounded.Timer, Icons.Outlined.Timer),
    NavMeta(NavSection.STOPWATCH, Icons.Rounded.AccessAlarm, Icons.Outlined.AccessAlarm),
    NavMeta(NavSection.AI_ASSISTANT, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavMeta(NavSection.DOCUMENT_AI, Icons.Rounded.Description, Icons.Outlined.Description),
    NavMeta(NavSection.PLANNER, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavMeta(NavSection.NOTES, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
    NavMeta(NavSection.REMINDERS, Icons.Rounded.NotificationsActive, Icons.Outlined.NotificationsActive),
    NavMeta(NavSection.ANALYTICS, Icons.Rounded.BarChart, Icons.Outlined.BarChart),
    NavMeta(NavSection.ACHIEVEMENTS, Icons.Rounded.EmojiEvents, Icons.Outlined.EmojiEvents),
    NavMeta(NavSection.SUBSCRIPTION, Icons.Rounded.WorkspacePremium, Icons.Outlined.WorkspacePremium),
    NavMeta(NavSection.SETTINGS, Icons.Rounded.Settings, Icons.Outlined.Settings),
)

private val primaryBottomTabs = listOf(
    NavMeta(NavSection.DASHBOARD, Icons.Rounded.Dashboard, Icons.Outlined.Dashboard),
    NavMeta(NavSection.FOCUS_TIMER, Icons.Rounded.Timer, Icons.Outlined.Timer),
    NavMeta(NavSection.AI_ASSISTANT, Icons.Rounded.AutoAwesome, Icons.Outlined.AutoAwesome),
    NavMeta(NavSection.PLANNER, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    NavMeta(NavSection.NOTES, Icons.Rounded.MenuBook, Icons.Outlined.MenuBook),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppShell(
    studyVm: StudyMateViewModel,
    aiVm: AiViewModel,
    userDisplayName: String,
    userEmail: String,
) {
    val currentSection by studyVm.currentSection.collectAsStateWithLifecycle()
    val profileState by studyVm.profileState.collectAsStateWithLifecycle()
    val profile = (profileState as? UiState.Success)?.data
    val planTier = PlanTier.fromWire(profile?.selectedPlan)

    val snackbarHostState = remember { SnackbarHostState() }
    val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        studyVm.toastMessage.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    // Back from any secondary section returns cleanly to Dashboard.
    BackHandler(enabled = currentSection != NavSection.DASHBOARD) {
        studyVm.navigateTo(NavSection.DASHBOARD)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isWide = maxWidth >= 840.dp

        if (isWide) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MaterialTheme.colorScheme.background)
                    .windowInsetsPadding(WindowInsets.safeDrawing),
            ) {
                // Permanent SaaS sidebar for tablets/landscape/foldables
                Surface(
                    color = MaterialTheme.colorScheme.surface,
                    tonalElevation = 1.dp,
                    modifier = Modifier
                        .width(248.dp)
                        .fillMaxHeight(),
                ) {
                    SidebarContent(
                        currentSection = currentSection,
                        userDisplayName = profile?.displayName ?: userDisplayName,
                        userEmail = if (studyVm.isCloudBacked) userEmail else "On-device • No login",
                        planLabel = planTier.title,
                        onSelect = { studyVm.navigateTo(it) },
                    )
                }
                Box(modifier = Modifier.weight(1f).fillMaxHeight()) {
                    Scaffold(
                        snackbarHost = { SnackbarHost(snackbarHostState) },
                        containerColor = MaterialTheme.colorScheme.background,
                        contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    ) { innerPadding ->
                        Box(modifier = Modifier.padding(innerPadding).fillMaxSize()) {
                            SectionContent(
                                section = currentSection,
                                studyVm = studyVm,
                                aiVm = aiVm,
                                userDisplayName = profile?.displayName ?: userDisplayName,
                                userEmail = userEmail,
                            )
                        }
                    }
                }
            }
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.width(292.dp),
                    ) {
                        SidebarContent(
                            currentSection = currentSection,
                            userDisplayName = profile?.displayName ?: userDisplayName,
                            userEmail = if (studyVm.isCloudBacked) userEmail else "On-device • No login",
                            planLabel = planTier.title,
                            onSelect = { section ->
                                studyVm.navigateTo(section)
                                scope.launch { drawerState.close() }
                            },
                        )
                    }
                },
            ) {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        TopAppBar(
                            title = {
                                Text(
                                    text = currentSection.label,
                                    style = MaterialTheme.typography.titleLarge,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                )
                            },
                            navigationIcon = {
                                IconButton(
                                    onClick = { scope.launch { drawerState.open() } },
                                    modifier = Modifier.testTag("open_menu_button"),
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Menu,
                                        contentDescription = "Open navigation menu",
                                    )
                                }
                            },
                            actions = {
                                Box(
                                    modifier = Modifier
                                        .padding(end = 12.dp)
                                        .size(36.dp)
                                        .clip(CircleShape)
                                        .background(MaterialTheme.colorScheme.primaryContainer)
                                        .clickable { studyVm.navigateTo(NavSection.SETTINGS) },
                                    contentAlignment = Alignment.Center,
                                ) {
                                    val initials = (profile?.displayName ?: userDisplayName)
                                        .trim()
                                        .take(1)
                                        .uppercase()
                                    Text(
                                        text = initials.ifEmpty { "S" },
                                        style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                        color = MaterialTheme.colorScheme.primary,
                                    )
                                }
                            },
                            colors = TopAppBarDefaults.topAppBarColors(
                                containerColor = MaterialTheme.colorScheme.background,
                                titleContentColor = MaterialTheme.colorScheme.onBackground,
                            ),
                        )
                    },
                    bottomBar = {
                        NavigationBar(
                            containerColor = MaterialTheme.colorScheme.surface,
                            tonalElevation = 2.dp,
                            windowInsets = WindowInsets.navigationBars,
                        ) {
                            primaryBottomTabs.forEach { tab ->
                                val selected = currentSection == tab.section
                                NavigationBarItem(
                                    selected = selected,
                                    onClick = { studyVm.navigateTo(tab.section) },
                                    icon = {
                                        Icon(
                                            imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                            contentDescription = tab.section.label,
                                        )
                                    },
                                    label = {
                                        Text(
                                            text = tab.section.shortLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            maxLines = 1,
                                        )
                                    },
                                    colors = NavigationBarItemDefaults.colors(
                                        selectedIconColor = MaterialTheme.colorScheme.primary,
                                        selectedTextColor = MaterialTheme.colorScheme.primary,
                                        indicatorColor = MaterialTheme.colorScheme.primaryContainer,
                                        unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                        unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    ),
                                    modifier = Modifier.testTag("nav_${tab.section.name.lowercase()}"),
                                )
                            }
                        }
                    },
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .padding(innerPadding)
                            .fillMaxSize(),
                    ) {
                        SectionContent(
                            section = currentSection,
                            studyVm = studyVm,
                            aiVm = aiVm,
                            userDisplayName = profile?.displayName ?: userDisplayName,
                            userEmail = userEmail,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SidebarContent(
    currentSection: NavSection,
    userDisplayName: String,
    userEmail: String,
    planLabel: String,
    onSelect: (NavSection) -> Unit,
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(vertical = 18.dp, horizontal = 12.dp),
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 6.dp),
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(RoundedCornerShape(12.dp))
                    .background(MaterialTheme.colorScheme.primary),
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.size(22.dp),
                )
            }
            Spacer(Modifier.width(10.dp))
            Column {
                Text(
                    text = "StudyMate AI",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    text = planLabel,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }

        Spacer(Modifier.height(14.dp))
        HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
        Spacer(Modifier.height(10.dp))

        allNavItems.forEach { item ->
            val selected = currentSection == item.section
            NavigationDrawerItem(
                selected = selected,
                onClick = { onSelect(item.section) },
                icon = {
                    Icon(
                        imageVector = if (selected) item.selectedIcon else item.unselectedIcon,
                        contentDescription = null,
                        modifier = Modifier.size(20.dp),
                    )
                },
                label = {
                    Text(
                        text = item.section.label,
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                colors = NavigationDrawerItemDefaults.colors(
                    selectedContainerColor = MaterialTheme.colorScheme.primaryContainer,
                    selectedIconColor = MaterialTheme.colorScheme.primary,
                    selectedTextColor = MaterialTheme.colorScheme.primary,
                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    unselectedTextColor = MaterialTheme.colorScheme.onSurface,
                ),
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier
                    .padding(vertical = 2.dp)
                    .height(48.dp)
                    .testTag("drawer_${item.section.name.lowercase()}"),
            )
        }

        Spacer(Modifier.height(18.dp))
        Surface(
            color = MaterialTheme.colorScheme.surfaceVariant,
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                modifier = Modifier.padding(12.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.primary),
                    contentAlignment = Alignment.Center,
                ) {
                    Text(
                        text = userDisplayName.trim().take(1).uppercase().ifEmpty { "S" },
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onPrimary,
                    )
                }
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = userDisplayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (userEmail.isNotBlank()) {
                        Text(
                            text = userEmail,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun SectionContent(
    section: NavSection,
    studyVm: StudyMateViewModel,
    aiVm: AiViewModel,
    userDisplayName: String,
    userEmail: String,
) {
    Crossfade(targetState = section, label = "section_crossfade") { target ->
        when (target) {
            NavSection.DASHBOARD -> DashboardScreen(studyVm, userDisplayName)
            NavSection.FOCUS_TIMER -> FocusTimerScreen(studyVm)
            NavSection.STOPWATCH -> StopwatchScreen(studyVm)
            NavSection.AI_ASSISTANT -> AiAssistantScreen(studyVm, aiVm)
            NavSection.DOCUMENT_AI -> DocumentAiScreen(studyVm, aiVm)
            NavSection.PLANNER -> PlannerScreen(studyVm, aiVm)
            NavSection.NOTES -> NotesScreen(studyVm)
            NavSection.REMINDERS -> RemindersScreen(studyVm)
            NavSection.ANALYTICS -> AnalyticsScreen(studyVm)
            NavSection.ACHIEVEMENTS -> AchievementsScreen(studyVm)
            NavSection.SUBSCRIPTION -> SubscriptionScreen(studyVm)
            NavSection.SETTINGS -> SettingsScreen(studyVm, userDisplayName, userEmail)
        }
    }
}
