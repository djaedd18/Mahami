package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.CalendarMonth
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.Insights
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Insights
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.TaskRepository
import com.example.model.AppThemeMode
import com.example.model.TaskItem
import com.example.notification.SmartNotificationHelper
import com.example.ui.auth.AuthScreen
import com.example.ui.auth.signOutUser
import com.example.ui.components.TaskComposerSheet
import com.example.ui.screens.AlertsScreen
import com.example.ui.screens.InsightsScreen
import com.example.ui.screens.ScheduleScreen
import com.example.ui.screens.TodayScreen
import com.example.ui.theme.InjazTheme
import com.example.util.ArabicDateUtils
import com.example.util.ThemePreferences
import com.example.viewmodel.TaskViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.FirebaseFirestore

private enum class AppDestination(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    TODAY("today", R.string.nav_today, Icons.Rounded.CheckCircle, Icons.Outlined.CheckCircle),
    SCHEDULE("schedule", R.string.nav_schedule, Icons.Rounded.CalendarMonth, Icons.Outlined.CalendarMonth),
    ALERTS("alerts", R.string.nav_alerts, Icons.Rounded.NotificationsActive, Icons.Outlined.Notifications),
    INSIGHTS("insights", R.string.nav_insights, Icons.Rounded.Insights, Icons.Outlined.Insights)
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        SmartNotificationHelper.ensureChannels(this)

        val themePrefs = ThemePreferences(this)

        setContent {
            var themeMode by remember { mutableStateOf(themePrefs.loadThemeMode()) }

            val updateThemeMode: (AppThemeMode) -> Unit = { newMode ->
                themeMode = newMode
                themePrefs.saveThemeMode(newMode)
            }
            val cycleThemeMode: () -> Unit = {
                val next = when (themeMode) {
                    AppThemeMode.SYSTEM -> AppThemeMode.LIGHT
                    AppThemeMode.LIGHT -> AppThemeMode.DARK
                    AppThemeMode.DARK -> AppThemeMode.SYSTEM
                }
                updateThemeMode(next)
            }

            InjazTheme(themeMode = themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    AppRoot(
                        themeMode = themeMode,
                        onSelectThemeMode = updateThemeMode,
                        onCycleThemeMode = cycleThemeMode
                    )
                }
            }
        }
    }
}

@Composable
private fun AppRoot(
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCycleThemeMode: () -> Unit
) {
    var currentUser by remember { mutableStateOf(Firebase.auth.currentUser) }

    DisposableEffect(Unit) {
        val listener = FirebaseAuth.AuthStateListener { auth ->
            currentUser = auth.currentUser
        }
        Firebase.auth.addAuthStateListener(listener)
        onDispose { Firebase.auth.removeAuthStateListener(listener) }
    }

    val user = currentUser
    if (user == null) {
        AuthScreen(
            themeMode = themeMode,
            onCycleTheme = onCycleThemeMode,
            onAuthSuccess = { currentUser = Firebase.auth.currentUser }
        )
    } else {
        key(user.uid) {
            AuthenticatedAppShell(
                currentUserId = user.uid,
                displayName = user.displayName ?: "",
                email = user.email ?: "",
                themeMode = themeMode,
                onSelectThemeMode = onSelectThemeMode,
                onCycleThemeMode = onCycleThemeMode
            )
        }
    }
}

@Composable
private fun AuthenticatedAppShell(
    currentUserId: String,
    displayName: String,
    email: String,
    themeMode: AppThemeMode,
    onSelectThemeMode: (AppThemeMode) -> Unit,
    onCycleThemeMode: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }

    val viewModel: TaskViewModel = viewModel(
        key = currentUserId,
        factory = viewModelFactory {
            initializer {
                val app = checkNotNull(this[APPLICATION_KEY]) {
                    "APPLICATION_KEY missing from CreationExtras"
                }
                val databaseId = app.getString(R.string.firestore_database_id)
                val db = FirebaseFirestore.getInstance(databaseId)
                TaskViewModel(
                    repository = TaskRepository(db),
                    currentUserId = currentUserId,
                    appContext = app.applicationContext
                )
            }
        }
    )

    val tasksState by viewModel.tasksState.collectAsStateWithLifecycle()
    val filteredTasks by viewModel.filteredTasks.collectAsStateWithLifecycle()
    val summary by viewModel.dailySummary.collectAsStateWithLifecycle()
    val settings by viewModel.settingsState.collectAsStateWithLifecycle()
    val upcomingReminders by viewModel.upcomingReminders.collectAsStateWithLifecycle()
    val selectedFilter by viewModel.selectedFilter.collectAsStateWithLifecycle()
    val selectedCategory by viewModel.selectedCategory.collectAsStateWithLifecycle()
    val searchQuery by viewModel.searchQuery.collectAsStateWithLifecycle()
    val selectedScheduleDay by viewModel.selectedScheduleDay.collectAsStateWithLifecycle()
    val weeklyActivity by viewModel.weeklyActivity.collectAsStateWithLifecycle()

    var currentDestination by rememberSaveable { mutableStateOf(AppDestination.TODAY) }
    var showComposer by remember { mutableStateOf(false) }
    var editingTask by remember { mutableStateOf<TaskItem?>(null) }
    var composerDefaultDay by remember { mutableStateOf(ArabicDateUtils.startOfDayMillis()) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(viewModel) {
        viewModel.snackbarEvents.collect { message ->
            snackbarHostState.showSnackbar(message)
        }
    }

    val openNewTask: (Long) -> Unit = { dayMillis ->
        editingTask = null
        composerDefaultDay = dayMillis
        showComposer = true
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useNavRail = maxWidth >= 600.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            containerColor = MaterialTheme.colorScheme.background,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            floatingActionButton = {
                if (currentDestination == AppDestination.TODAY || currentDestination == AppDestination.SCHEDULE) {
                    ExtendedFloatingActionButton(
                        onClick = {
                            openNewTask(
                                if (currentDestination == AppDestination.SCHEDULE) selectedScheduleDay
                                else ArabicDateUtils.startOfDayMillis()
                            )
                        },
                        icon = {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = stringResource(R.string.cd_add_task)
                            )
                        },
                        text = { Text("مهمة جديدة") },
                        containerColor = MaterialTheme.colorScheme.primary,
                        contentColor = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.testTag("add_task_fab")
                    )
                }
            },
            bottomBar = {
                if (!useNavRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 3.dp
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentDestination
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("nav_${dest.route}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.safeDrawing)
                    ) {
                        AppDestination.entries.forEach { dest ->
                            val selected = dest == currentDestination
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentDestination = dest },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) dest.selectedIcon else dest.unselectedIcon,
                                        contentDescription = stringResource(dest.labelRes)
                                    )
                                },
                                label = { Text(stringResource(dest.labelRes)) },
                                modifier = Modifier.testTag("rail_${dest.route}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 720.dp)
                    when (currentDestination) {
                        AppDestination.TODAY -> TodayScreen(
                            displayName = displayName,
                            tasksState = tasksState,
                            filteredTasks = filteredTasks,
                            summary = summary,
                            settings = settings,
                            selectedFilter = selectedFilter,
                            selectedCategory = selectedCategory,
                            searchQuery = searchQuery,
                            themeMode = themeMode,
                            onCycleTheme = onCycleThemeMode,
                            onSelectFilter = viewModel::setFilter,
                            onSelectCategory = viewModel::setCategoryFilter,
                            onSearchQueryChange = viewModel::setSearchQuery,
                            onToggleComplete = viewModel::toggleTaskCompleted,
                            onEditTask = { task ->
                                editingTask = task
                                composerDefaultDay = task.dueDateMillis.takeIf { it > 0L }
                                    ?: ArabicDateUtils.startOfDayMillis()
                                showComposer = true
                            },
                            onSnoozeTask = viewModel::snoozeTask,
                            onDeleteTask = viewModel::deleteTask,
                            onOpenNewTask = { openNewTask(ArabicDateUtils.startOfDayMillis()) },
                            onAddStarterTasks = viewModel::seedStarterTasksIfRequested,
                            onGoToAlerts = { currentDestination = AppDestination.ALERTS },
                            modifier = contentModifier
                        )

                        AppDestination.SCHEDULE -> ScheduleScreen(
                            tasksState = tasksState,
                            selectedDayMillis = selectedScheduleDay,
                            settings = settings,
                            themeMode = themeMode,
                            onCycleTheme = onCycleThemeMode,
                            onSelectDay = viewModel::selectScheduleDay,
                            onAddTaskForDay = openNewTask,
                            onToggleComplete = viewModel::toggleTaskCompleted,
                            onEditTask = { task ->
                                editingTask = task
                                composerDefaultDay = selectedScheduleDay
                                showComposer = true
                            },
                            onSnoozeTask = viewModel::snoozeTask,
                            onDeleteTask = viewModel::deleteTask,
                            modifier = contentModifier
                        )

                        AppDestination.ALERTS -> AlertsScreen(
                            settings = settings,
                            upcomingReminders = upcomingReminders,
                            themeMode = themeMode,
                            onCycleTheme = onCycleThemeMode,
                            onUpdateSettings = viewModel::updateSettings,
                            onShowMessage = { msg -> viewModel.showMessage(msg) },
                            modifier = contentModifier
                        )

                        AppDestination.INSIGHTS -> InsightsScreen(
                            displayName = displayName,
                            email = email,
                            tasksState = tasksState,
                            summary = summary,
                            weeklyActivity = weeklyActivity,
                            themeMode = themeMode,
                            onSelectThemeMode = onSelectThemeMode,
                            onSignOut = {
                                signOutUser(credentialManager, scope)
                            },
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    if (showComposer) {
        TaskComposerSheet(
            initialTask = editingTask,
            defaultDayMillis = composerDefaultDay,
            onDismiss = {
                showComposer = false
                editingTask = null
            },
            onSave = { task, isNew ->
                viewModel.saveTask(task, isNew)
                showComposer = false
                editingTask = null
            }
        )
    }
}
